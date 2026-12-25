package app.cycleoffline.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.cycleoffline.MainActivity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Local-only reminders. Exact alarms when the user has granted exact-alarm
 * access, otherwise inexact (setAndAllowWhileIdle). No FCM, no network:
 * AlarmReceiver posts the notification, BootCompletedReceiver reschedules
 * from the plan persisted in SharedPreferences.
 *
 * Discretion (Wave 2, Stream E): when discreet mode is on, notification
 * wording says nothing about periods or fertility — "A quiet note from
 * Selvane" — so a lock-screen glance reveals nothing. The flag is read from
 * the "settings" prefs MainActivity persists (not the plan), so it is honoured
 * after reboot and even if the plan was saved before the toggle changed.
 * The channel description is neutral always: it is visible in Android
 * Settings to anyone holding the phone.
 *
 * Crash safety: receivers and scheduling are fully guarded. A corrupt plan
 * (absurd epoch days, wrong types) degrades to "no reminder", never a
 * boot-time crash loop.
 */
object ReminderPlan {
    const val PREFS = "reminder_plan"
    const val TYPE_PERIOD = "period"
    const val TYPE_FERTILE = "fertile"
    const val TYPE_DAILY = "daily"

    fun save(
        context: Context,
        periodAhead: Boolean, fertile: Boolean, daily: Boolean,
        hour: Int, nextPeriodEpochDay: Long, fertileStartEpochDay: Long, cycleLength: Int,
    ) {
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean("period", periodAhead)
                .putBoolean("fertile", fertile)
                .putBoolean("daily", daily)
                .putInt("hour", hour)
                .putLong("nextPeriod", nextPeriodEpochDay)
                .putLong("fertileStart", fertileStartEpochDay)
                .putInt("cycleLength", cycleLength)
                .apply()
        }
    }
}

object ReminderScheduler {
    private const val CHANNEL = "selvane_reminders"
    private val codes = mapOf(
        ReminderPlan.TYPE_PERIOD to 4101,
        ReminderPlan.TYPE_FERTILE to 4102,
        ReminderPlan.TYPE_DAILY to 4103,
    )

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
    }

    /** Discreet mode as persisted by MainActivity; defaults off, never throws. */
    fun discreetMode(context: Context): Boolean = runCatching {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE)
            .getBoolean("discreetMode", false)
    }.getOrDefault(false)

    /** (Re)schedule everything from the persisted plan. Safe to call often. */
    fun rescheduleAll(context: Context) {
        runCatching {
            val p = context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE)
            val hour = p.getInt("hour", 9).coerceIn(0, 23)
            val cycle = p.getInt("cycleLength", 28).coerceIn(15, 60)
            val today = LocalDate.now()
            ensureChannel(context)
            if (p.getBoolean("period", false)) {
                // Remind 2 days before the predicted next period, rolling forward by cycles.
                var day = saneDay(p.getLong("nextPeriod", today.toEpochDay()), today).minusDays(2)
                while (!at(day, hour).isAfter(LocalDateTime.now())) day = day.plusDays(cycle.toLong())
                schedule(context, ReminderPlan.TYPE_PERIOD, at(day, hour))
            } else cancel(context, ReminderPlan.TYPE_PERIOD)
            if (p.getBoolean("fertile", false)) {
                var day = saneDay(p.getLong("fertileStart", today.toEpochDay()), today)
                while (!at(day, hour).isAfter(LocalDateTime.now())) day = day.plusDays(cycle.toLong())
                schedule(context, ReminderPlan.TYPE_FERTILE, at(day, hour))
            } else cancel(context, ReminderPlan.TYPE_FERTILE)
            if (p.getBoolean("daily", false)) {
                var when_ = at(today, hour)
                if (!when_.isAfter(LocalDateTime.now())) when_ = when_.plusDays(1)
                schedule(context, ReminderPlan.TYPE_DAILY, when_)
            } else cancel(context, ReminderPlan.TYPE_DAILY)
        }
    }

    /**
     * Clamp a persisted epoch day to a sane window around today. Guards the
     * roll-forward loops against corrupt values (epoch 0 would spin ~1,300
     * iterations; Long extremes would throw or hang in a boot receiver).
     */
    private fun saneDay(epochDay: Long, today: LocalDate): LocalDate {
        val clamped = epochDay.coerceIn(today.toEpochDay() - 400, today.toEpochDay() + 400)
        return LocalDate.ofEpochDay(clamped)
    }

    private fun at(day: LocalDate, hour: Int): LocalDateTime = day.atTime(hour, 0)

    private fun pendingIntent(context: Context, type: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).putExtra("type", type)
        return PendingIntent.getBroadcast(
            context, codes.getValue(type), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun schedule(context: Context, type: String, when_: LocalDateTime) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val trigger = when_.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = pendingIntent(context, type)
        try {
            if (canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            }
        } catch (_: SecurityException) {
            // Exact-alarm access revoked between check and set: inexact still lands.
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi) }
        } catch (_: Exception) {
            // A reminder must never take the app down with it.
        }
    }

    private fun cancel(context: Context, type: String) {
        runCatching {
            val am = context.getSystemService(AlarmManager::class.java) ?: return
            am.cancel(pendingIntent(context, type))
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL, "Selvane reminders", NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Gentle reminders, scheduled on this phone." }
            // Re-creating an existing channel only updates name/description,
            // which also retires the older, more revealing description.
            nm.createNotificationChannel(channel)
        }
    }

    fun post(context: Context, type: String) {
        runCatching {
            ensureChannel(context)
            val (title, body) = wording(context, type)
            val open = PendingIntent.getActivity(
                context, 4200,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(open)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .build()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                NotificationManagerCompat.from(context).notify(codes[type] ?: 4100, notification)
            }
        }
    }

    /**
     * Notification copy. Discreet mode: nothing a glance can decode, for any
     * reminder type. Otherwise data-aware: the period note counts from the
     * plan's predicted day instead of always claiming "about two days".
     */
    private fun wording(context: Context, type: String): Pair<String, String> {
        if (discreetMode(context)) {
            return "Selvane" to when (type) {
                ReminderPlan.TYPE_DAILY -> "A quiet note from Selvane, when you're ready."
                else -> "A quiet note from Selvane."
            }
        }
        return "Selvane" to when (type) {
            ReminderPlan.TYPE_PERIOD -> {
                val days = daysUntil(context, "nextPeriod")
                when {
                    days == null -> "A gentle heads-up: your period is expected soon."
                    days > 2 -> "A gentle heads-up: your period is expected in about $days days."
                    days == 2L -> "A gentle heads-up: your period is expected in about two days."
                    days == 1L -> "A gentle heads-up: your period is expected tomorrow."
                    days == 0L -> "Your period is expected around today."
                    else -> "Your period was expected a few days ago — bodies vary. Log it when it arrives, if you'd like."
                }
            }
            ReminderPlan.TYPE_FERTILE -> {
                val days = daysUntil(context, "fertileStart")
                when {
                    days == null || days == 0L -> "Your fertile window is estimated to start today."
                    days == 1L -> "Your fertile window is estimated to start tomorrow."
                    days > 1 -> "Your fertile window is estimated to start in about $days days."
                    else -> "You're in your estimated fertile window."
                }
            }
            else -> "Your daily insight is ready."
        }
    }

    /** Days from today to a plan date; null if the plan has no sane value. */
    private fun daysUntil(context: Context, key: String): Long? = runCatching {
        val p = context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE)
        if (!p.contains(key)) return null
        val today = LocalDate.now()
        ChronoUnit.DAYS.between(today, saneDay(p.getLong(key, today.toEpochDay()), today))
    }.getOrNull()
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Guarded end to end: a receiver crash here repeats on every alarm.
        runCatching {
            val type = intent.getStringExtra("type") ?: ReminderPlan.TYPE_DAILY
            ReminderScheduler.post(context, type)
            // Roll the plan forward (daily -> tomorrow; cycle reminders -> next cycle).
            ReminderScheduler.rescheduleAll(context)
        }
    }
}

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            ReminderScheduler.rescheduleAll(context)
        }
    }
}
