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

/**
 * Local-only reminders. Exact alarms when the user has granted exact-alarm
 * access, otherwise inexact (setAndAllowWhileIdle). No FCM, no network:
 * AlarmReceiver posts the notification, BootCompletedReceiver reschedules
 * from the plan persisted in SharedPreferences.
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
        return am.canScheduleExactAlarms()
    }

    /** (Re)schedule everything from the persisted plan. Safe to call often. */
    fun rescheduleAll(context: Context) {
        val p = context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE)
        val hour = p.getInt("hour", 9).coerceIn(0, 23)
        val cycle = p.getInt("cycleLength", 28).coerceIn(15, 60)
        ensureChannel(context)
        if (p.getBoolean("period", false)) {
            // Remind 2 days before the predicted next period, rolling forward by cycles.
            var day = LocalDate.ofEpochDay(p.getLong("nextPeriod", LocalDate.now().toEpochDay())).minusDays(2)
            while (!at(day, hour).isAfter(LocalDateTime.now())) day = day.plusDays(cycle.toLong())
            schedule(context, ReminderPlan.TYPE_PERIOD, at(day, hour))
        } else cancel(context, ReminderPlan.TYPE_PERIOD)
        if (p.getBoolean("fertile", false)) {
            var day = LocalDate.ofEpochDay(p.getLong("fertileStart", LocalDate.now().toEpochDay()))
            while (!at(day, hour).isAfter(LocalDateTime.now())) day = day.plusDays(cycle.toLong())
            schedule(context, ReminderPlan.TYPE_FERTILE, at(day, hour))
        } else cancel(context, ReminderPlan.TYPE_FERTILE)
        if (p.getBoolean("daily", false)) {
            var when_ = at(LocalDate.now(), hour)
            if (!when_.isAfter(LocalDateTime.now())) when_ = when_.plusDays(1)
            schedule(context, ReminderPlan.TYPE_DAILY, when_)
        } else cancel(context, ReminderPlan.TYPE_DAILY)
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
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
    }

    private fun cancel(context: Context, type: String) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(pendingIntent(context, type))
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Selvane reminders", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Period, fertile-window and daily insight reminders, scheduled on this phone." }
            )
        }
    }

    fun post(context: Context, type: String) {
        ensureChannel(context)
        // Discreet wording: nothing sensitive on the lock screen by default.
        val (title, body) = when (type) {
            ReminderPlan.TYPE_PERIOD -> "Selvane" to "A gentle heads-up: your period is expected in about two days."
            ReminderPlan.TYPE_FERTILE -> "Selvane" to "Your fertile window is estimated to start today."
            else -> "Selvane" to "Your daily insight is ready."
        }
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

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra("type") ?: ReminderPlan.TYPE_DAILY
        ReminderScheduler.post(context, type)
        // Roll the plan forward (daily -> tomorrow; cycle reminders -> next cycle).
        ReminderScheduler.rescheduleAll(context)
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
