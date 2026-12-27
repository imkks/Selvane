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
 * Types (10): period upcoming / fertile window / daily log note
 * (period + TTC modes), pregnancy weekly milestone / daily gentle note /
 * vitamin / appointment (Wave B), and since Wave C the mode-agnostic
 * wellbeing types — daily affirmation, habit nudge and evening check-in —
 * which keep firing in pregnancy too, because wellbeing does not pause
 * for pregnancy. The nine user-facing reminder kinds are period, fertile,
 * log, affirmation, habit, weekly pregnancy, vitamin, appointment and
 * evening check-in; the pregnancy daily note is the tenth type.
 * Pregnancy types only ever schedule while the persisted plan says pregnancy
 * mode is active with a due date, so leaving pregnancy mode (App.kt re-saves
 * the plan on every settings change) cancels them cleanly; the user's
 * per-type choices are kept for if she returns. Period/fertile/daily are
 * likewise paused while pregnancy is active — a "period expected" note in
 * pregnancy would be wrong, and the daily note would double up with the
 * pregnancy daily note.
 *
 * Preferences for Stream 4 (Profile): pregnancy reminder choices live in the
 * "reminder_plan" prefs, NOT in Settings, so they persist and reschedule
 * after reboot without MainActivity changes. Toggle them only through
 * [ReminderPreferences] (setEnabled / setTime / setAppointment /
 * clearAppointment); every setter persists and reschedules immediately.
 * Keys (all in [ReminderPlan.PREFS]):
 *   pregWeekly (Boolean, default true),  pregWeeklyHour/Minute (9:00)
 *   pregDaily (Boolean, default false),  pregDailyHour/Minute (9:00)
 *   pregVitamin (Boolean, default false), pregVitaminHour/Minute (9:00)
 *   appointmentEnabled (Boolean, default true once set),
 *   appointmentEpochDay (Long, absent = none),
 *   appointmentHour/Minute (the appointment's own time, default 9:00)
 *   affirmationDaily (Boolean, default false), affirmationDailyHour/Minute (8:00)
 *   habitReminder (Boolean, default false), habitReminderHour/Minute (18:00),
 *   habitLabel (String, optional habit name shown in the nudge)
 *   eveningCheckIn (Boolean, default false), eveningCheckInHour/Minute (20:00)
 *   affirmationSeenDays (String, comma-separated epoch days, capped)
 * Plan keys written by App.kt via [ReminderPlan.save]: period, fertile,
 * daily, hour, nextPeriod, fertileStart, cycleLength, planPregnancyActive,
 * planDueEpochDay.
 *
 * Discretion: notifications are VISIBILITY_PRIVATE with a generic public
 * version, so the lock screen never shows health details by default. When
 * discreet mode is on (the "settings" prefs MainActivity persists), the
 * shade wording is generic too — "A quiet note from Selvane". The channel
 * description is neutral always: it is visible in Android Settings.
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
    const val TYPE_PREG_WEEKLY = "preg_weekly"
    const val TYPE_PREG_DAILY = "preg_daily"
    const val TYPE_PREG_VITAMIN = "preg_vitamin"
    const val TYPE_APPOINTMENT = "appointment"
    const val TYPE_AFFIRMATION = "affirmation"
    const val TYPE_HABIT = "habit"
    const val TYPE_EVENING = "evening"

    /** The daily type is the log reminder; alias for callers that say so. */
    const val TYPE_LOG = TYPE_DAILY

    /** Every type the scheduler owns; anything not upcoming is cancelled. */
    val ALL_TYPES = listOf(
        TYPE_PERIOD, TYPE_FERTILE, TYPE_DAILY,
        TYPE_PREG_WEEKLY, TYPE_PREG_DAILY, TYPE_PREG_VITAMIN, TYPE_APPOINTMENT,
        TYPE_AFFIRMATION, TYPE_HABIT, TYPE_EVENING,
    )
    val PREGNANCY_TYPES = listOf(
        TYPE_PREG_WEEKLY, TYPE_PREG_DAILY, TYPE_PREG_VITAMIN, TYPE_APPOINTMENT,
    )

    /** Mode-agnostic types: these schedule in every mode, pregnancy included. */
    val WELLBEING_TYPES = listOf(TYPE_AFFIRMATION, TYPE_HABIT, TYPE_EVENING)

    fun save(
        context: Context,
        periodAhead: Boolean, fertile: Boolean, daily: Boolean,
        hour: Int, nextPeriodEpochDay: Long, fertileStartEpochDay: Long, cycleLength: Int,
        pregnancyActive: Boolean = false, dueEpochDay: Long? = null,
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
                .putBoolean("planPregnancyActive", pregnancyActive)
                .apply {
                    if (dueEpochDay != null) putLong("planDueEpochDay", dueEpochDay)
                    else remove("planDueEpochDay")
                }
                .apply()
        }
    }
}

/**
 * Reminder preferences beyond the plan App.kt saves — the API Profile
 * toggles. Defaults: weekly milestone on at 9:00 (it only fires in
 * pregnancy mode); daily gentle note, vitamin, affirmation, habit and
 * evening check-in off until she opts in; no appointment. Every setter
 * persists and reschedules immediately, and boot reschedule reads the
 * same prefs, so new types survive reboot with no extra wiring.
 */
object ReminderPreferences {
    const val KEY_WEEKLY = "pregWeekly"
    const val KEY_DAILY = "pregDaily"
    const val KEY_VITAMIN = "pregVitamin"
    const val KEY_APPOINTMENT_ENABLED = "appointmentEnabled"
    const val KEY_APPOINTMENT_DAY = "appointmentEpochDay"
    const val KEY_APPOINTMENT_HOUR = "appointmentHour"
    const val KEY_APPOINTMENT_MINUTE = "appointmentMinute"
    const val KEY_AFFIRMATION = "affirmationDaily"
    const val KEY_HABIT = "habitReminder"
    const val KEY_HABIT_LABEL = "habitLabel"
    const val KEY_EVENING = "eveningCheckIn"
    const val KEY_AFFIRMATION_SEEN = "affirmationSeenDays"

    data class State(
        val weeklyEnabled: Boolean = true,
        val weeklyHour: Int = 9,
        val weeklyMinute: Int = 0,
        val dailyEnabled: Boolean = false,
        val dailyHour: Int = 9,
        val dailyMinute: Int = 0,
        val vitaminEnabled: Boolean = false,
        val vitaminHour: Int = 9,
        val vitaminMinute: Int = 0,
        val appointmentEnabled: Boolean = true,
        /** The appointment itself (date + time she set), or null if none. */
        val appointment: LocalDateTime? = null,
        val affirmationEnabled: Boolean = false,
        val affirmationHour: Int = 8,
        val affirmationMinute: Int = 0,
        val habitEnabled: Boolean = false,
        val habitHour: Int = 18,
        val habitMinute: Int = 0,
        /** Optional habit name for the nudge copy; null = generic copy. */
        val habitLabel: String? = null,
        val eveningEnabled: Boolean = false,
        val eveningHour: Int = 20,
        val eveningMinute: Int = 0,
    )

    fun read(context: Context): State = runCatching {
        val p = context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE)
        val today = LocalDate.now()
        val apptDay = if (p.contains(KEY_APPOINTMENT_DAY)) {
            p.getLong(KEY_APPOINTMENT_DAY, Long.MIN_VALUE)
                .takeIf { it in (today.toEpochDay() - 400)..(today.toEpochDay() + 400) }
        } else null
        State(
            weeklyEnabled = p.getBoolean(KEY_WEEKLY, true),
            weeklyHour = p.getInt("pregWeeklyHour", 9).coerceIn(0, 23),
            weeklyMinute = p.getInt("pregWeeklyMinute", 0).coerceIn(0, 59),
            dailyEnabled = p.getBoolean(KEY_DAILY, false),
            dailyHour = p.getInt("pregDailyHour", 9).coerceIn(0, 23),
            dailyMinute = p.getInt("pregDailyMinute", 0).coerceIn(0, 59),
            vitaminEnabled = p.getBoolean(KEY_VITAMIN, false),
            vitaminHour = p.getInt("pregVitaminHour", 9).coerceIn(0, 23),
            vitaminMinute = p.getInt("pregVitaminMinute", 0).coerceIn(0, 59),
            appointmentEnabled = p.getBoolean(KEY_APPOINTMENT_ENABLED, true),
            appointment = apptDay?.let {
                LocalDate.ofEpochDay(it).atTime(
                    p.getInt(KEY_APPOINTMENT_HOUR, 9).coerceIn(0, 23),
                    p.getInt(KEY_APPOINTMENT_MINUTE, 0).coerceIn(0, 59),
                )
            },
            affirmationEnabled = p.getBoolean(KEY_AFFIRMATION, false),
            affirmationHour = p.getInt("affirmationDailyHour", 8).coerceIn(0, 23),
            affirmationMinute = p.getInt("affirmationDailyMinute", 0).coerceIn(0, 59),
            habitEnabled = p.getBoolean(KEY_HABIT, false),
            habitHour = p.getInt("habitReminderHour", 18).coerceIn(0, 23),
            habitMinute = p.getInt("habitReminderMinute", 0).coerceIn(0, 59),
            habitLabel = p.getString(KEY_HABIT_LABEL, null)?.trim()?.takeIf { it.isNotEmpty() },
            eveningEnabled = p.getBoolean(KEY_EVENING, false),
            eveningHour = p.getInt("eveningCheckInHour", 20).coerceIn(0, 23),
            eveningMinute = p.getInt("eveningCheckInMinute", 0).coerceIn(0, 59),
        )
    }.getOrDefault(State())

    /** Enable/disable one preference-backed type; persists + reschedules. Unknown types are ignored. */
    fun setEnabled(context: Context, type: String, enabled: Boolean) {
        val key = when (type) {
            ReminderPlan.TYPE_PREG_WEEKLY -> KEY_WEEKLY
            ReminderPlan.TYPE_PREG_DAILY -> KEY_DAILY
            ReminderPlan.TYPE_PREG_VITAMIN -> KEY_VITAMIN
            ReminderPlan.TYPE_APPOINTMENT -> KEY_APPOINTMENT_ENABLED
            ReminderPlan.TYPE_AFFIRMATION -> KEY_AFFIRMATION
            ReminderPlan.TYPE_HABIT -> KEY_HABIT
            ReminderPlan.TYPE_EVENING -> KEY_EVENING
            else -> return
        }
        runCatching {
            context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(key, enabled).apply()
        }
        ReminderScheduler.rescheduleAll(context)
    }

    /** Set the daily fire time for a preference-backed type; persists + reschedules. */
    fun setTime(context: Context, type: String, hour: Int, minute: Int) {
        val prefix = when (type) {
            ReminderPlan.TYPE_PREG_WEEKLY -> "pregWeekly"
            ReminderPlan.TYPE_PREG_DAILY -> "pregDaily"
            ReminderPlan.TYPE_PREG_VITAMIN -> "pregVitamin"
            ReminderPlan.TYPE_AFFIRMATION -> "affirmationDaily"
            ReminderPlan.TYPE_HABIT -> "habitReminder"
            ReminderPlan.TYPE_EVENING -> "eveningCheckIn"
            else -> return
        }
        runCatching {
            context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE).edit()
                .putInt(prefix + "Hour", hour.coerceIn(0, 23))
                .putInt(prefix + "Minute", minute.coerceIn(0, 59))
                .apply()
        }
        ReminderScheduler.rescheduleAll(context)
    }

    /**
     * Record the next appointment (its own date/time). The reminder fires
     * the day before at the same time, or two hours before if the day-before
     * moment has already passed. Setting one enables the reminder.
     */
    fun setAppointment(context: Context, date: LocalDate, hour: Int, minute: Int) {
        runCatching {
            context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE).edit()
                .putLong(KEY_APPOINTMENT_DAY, date.toEpochDay())
                .putInt(KEY_APPOINTMENT_HOUR, hour.coerceIn(0, 23))
                .putInt(KEY_APPOINTMENT_MINUTE, minute.coerceIn(0, 59))
                .putBoolean(KEY_APPOINTMENT_ENABLED, true)
                .apply()
        }
        ReminderScheduler.rescheduleAll(context)
    }

    fun clearAppointment(context: Context) {
        runCatching {
            context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_APPOINTMENT_DAY)
                .apply()
        }
        ReminderScheduler.rescheduleAll(context)
    }

    /**
     * Name the habit the daily nudge refers to (null/blank = generic
     * copy). The label is only ever shown in the notification shade,
     * never on the lock screen, and never in discreet mode.
     */
    fun setHabitLabel(context: Context, label: String?) {
        runCatching {
            val editor = context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE).edit()
            val clean = label?.trim()?.take(60)?.takeIf { it.isNotEmpty() }
            if (clean != null) editor.putString(KEY_HABIT_LABEL, clean)
            else editor.remove(KEY_HABIT_LABEL)
            editor.apply()
        }
    }

    /** Epoch days an affirmation was seen, for the gentle streak count. */
    fun affirmationSeenDays(context: Context): Set<Long> = runCatching {
        val raw = context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE)
            .getString(KEY_AFFIRMATION_SEEN, null) ?: return emptySet()
        ReminderMath.parseSeenDays(raw)
    }.getOrDefault(emptySet())

    /** Record that today's affirmation was seen. Capped, never throws. */
    fun recordAffirmationSeen(context: Context, day: LocalDate = LocalDate.now()) {
        runCatching {
            val updated = ReminderMath.withSeenDay(affirmationSeenDays(context), day)
            context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_AFFIRMATION_SEEN, ReminderMath.formatSeenDays(updated))
                .apply()
        }
    }
}

/**
 * Pure scheduling maths — no Android, unit-tested in RemindersTest.
 *
 * Pregnancy dating convention (same as core PregnancyMath): the estimated
 * due date is 280 days after the first day of the last period (LMP), so
 * LMP = due date − 280 days and week N starts at LMP + N×7 days. It is an
 * estimate; copy always says so.
 */
object ReminderMath {
    const val FULL_TERM_DAYS = 280
    const val LAST_WEEK = 42

    fun dueFromLmp(lmp: LocalDate): LocalDate = lmp.plusDays(FULL_TERM_DAYS.toLong())
    fun lmpFromDue(due: LocalDate): LocalDate = due.minusDays(FULL_TERM_DAYS.toLong())

    /** Date week [week] starts (completed weeks = [week]); week 0 is the LMP day. */
    fun weekStartDate(due: LocalDate, week: Int): LocalDate =
        lmpFromDue(due).plusDays(week.coerceIn(0, 45) * 7L)

    /** Completed weeks on [date]; negative before the estimated LMP. */
    fun completedWeeksOn(due: LocalDate, date: LocalDate): Int {
        val elapsed = ChronoUnit.DAYS.between(lmpFromDue(due), date)
        return Math.floorDiv(elapsed, 7L).toInt()
    }

    /** True when a new pregnancy week (1..42) starts on [date]. */
    fun isWeekStart(due: LocalDate, date: LocalDate): Boolean {
        val elapsed = ChronoUnit.DAYS.between(lmpFromDue(due), date)
        return elapsed > 0 && elapsed % 7L == 0L && (elapsed / 7L) in 1..LAST_WEEK
    }

    data class Milestone(val week: Int, val at: LocalDateTime)

    /** Next "week N starts" fire strictly after [now], or null past week 42. */
    fun nextWeeklyMilestone(
        now: LocalDateTime, due: LocalDate, hour: Int, minute: Int,
    ): Milestone? {
        for (week in 1..LAST_WEEK) {
            val at = weekStartDate(due, week).atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
            if (at.isAfter(now)) return Milestone(week, at)
        }
        return null
    }

    /**
     * Next daily fire strictly after [now]. [lastDay] caps the series
     * (pregnancy dailies stop shortly after the estimated due date).
     */
    fun nextDaily(
        now: LocalDateTime, hour: Int, minute: Int, lastDay: LocalDate? = null,
    ): LocalDateTime? {
        var at = now.toLocalDate().atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        if (!at.isAfter(now)) at = at.plusDays(1)
        if (lastDay != null && at.toLocalDate().isAfter(lastDay)) return null
        return at
    }

    /**
     * When to remind about [appointment]: the day before at the same time,
     * else two hours before, else null (already past / too close to help).
     */
    fun nextAppointmentReminder(
        now: LocalDateTime, appointment: LocalDateTime,
    ): LocalDateTime? {
        val dayBefore = appointment.minusDays(1)
        if (dayBefore.isAfter(now)) return dayBefore
        val twoHoursBefore = appointment.minusHours(2)
        if (twoHoursBefore.isAfter(now)) return twoHoursBefore
        return null
    }

    /** Roll a cycle-anchored reminder day forward by whole cycles until future. */
    fun nextCycleReminder(
        now: LocalDateTime, anchorDay: LocalDate, cycleLength: Int,
        hour: Int, minute: Int = 0,
    ): LocalDateTime {
        val cycle = cycleLength.coerceIn(15, 60).toLong()
        var at = anchorDay.atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        // Bounded: anchors are clamped near today before they reach here,
        // but never spin in a boot receiver on corrupt input.
        var guard = 0
        while (!at.isAfter(now) && guard++ < 64) at = at.plusDays(cycle)
        return at
    }

    /** Original gentle lines for the daily pregnancy note. No medical claims. */
    val gentleMessages = listOf(
        "A steady day is a good day. Rest counts as doing something.",
        "You are growing a whole person. Small kindnesses to yourself count.",
        "Drink some water, stretch a little, and take the day at your pace.",
        "Whatever today holds, you do not have to do it all at once.",
        "A short walk and some fresh air can change the feel of a day.",
        "You are allowed to rest before you are exhausted.",
        "One day at a time is still moving forward.",
        "Be as gentle with yourself as you would be with a good friend.",
        "Today's only job is to look after the two of you, loosely defined.",
        "Comfortable clothes and a slower morning are a valid plan.",
        "You have already come a long way. That counts.",
        "Ask for help early and often — it is not a last resort.",
        "A quiet moment with your hand on your belly is enough for today.",
        "Nothing needs to be perfect to be good enough.",
    )

    fun gentleMessageFor(date: LocalDate): String =
        gentleMessages[Math.floorMod(date.toEpochDay(), gentleMessages.size.toLong()).toInt()]

    // ------------------------------------------------ affirmation streak
    // Pure helpers; the streak maths itself lives in
    // app.cycleoffline.data.AffirmationStreak (gentle, no guilt). Seen
    // days persist as a capped comma-separated epoch-day string.

    /** Keep at most this many seen days (about thirteen months). */
    const val MAX_SEEN_DAYS = 400

    fun parseSeenDays(raw: String): Set<Long> =
        raw.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it in -100_000L..200_000L }
            .toSet()

    fun formatSeenDays(days: Set<Long>): String =
        days.sorted().takeLast(MAX_SEEN_DAYS).joinToString(",")

    fun withSeenDay(days: Set<Long>, day: LocalDate): Set<Long> =
        (days + day.toEpochDay()).sorted().takeLast(MAX_SEEN_DAYS).toSet()

    /**
     * Notification copy. Discreet mode: nothing a glance can decode, for any
     * type. Otherwise data-aware and claim-free (estimates say "estimated").
     */
    fun wordingFor(
        type: String,
        discreet: Boolean,
        week: Int? = null,
        daysUntilPeriod: Long? = null,
        daysUntilFertile: Long? = null,
        appointmentDaysUntil: Long? = null,
        today: LocalDate = LocalDate.now(),
        habitLabel: String? = null,
    ): Pair<String, String> {
        if (discreet) {
            return "Selvane" to when (type) {
                ReminderPlan.TYPE_DAILY, ReminderPlan.TYPE_PREG_DAILY,
                ReminderPlan.TYPE_AFFIRMATION, ReminderPlan.TYPE_EVENING ->
                    "A quiet note from Selvane, when you're ready."
                else -> "A quiet note from Selvane."
            }
        }
        return "Selvane" to when (type) {
            ReminderPlan.TYPE_PERIOD -> when {
                daysUntilPeriod == null -> "A gentle heads-up: your period is expected soon."
                daysUntilPeriod > 2 -> "A gentle heads-up: your period is expected in about $daysUntilPeriod days."
                daysUntilPeriod == 2L -> "A gentle heads-up: your period is expected in about two days."
                daysUntilPeriod == 1L -> "A gentle heads-up: your period is expected tomorrow."
                daysUntilPeriod == 0L -> "Your period is expected around today."
                else -> "Your period was expected a few days ago — bodies vary. Log it when it arrives, if you'd like."
            }
            ReminderPlan.TYPE_FERTILE -> when {
                daysUntilFertile == null || daysUntilFertile == 0L ->
                    "Your fertile window is estimated to start today."
                daysUntilFertile == 1L -> "Your fertile window is estimated to start tomorrow."
                daysUntilFertile > 1 -> "Your fertile window is estimated to start in about $daysUntilFertile days."
                else -> "You're in your estimated fertile window."
            }
            ReminderPlan.TYPE_PREG_WEEKLY ->
                if (week != null && week in 1..LAST_WEEK)
                    "Week $week starts today. A new week, at your pace."
                else "A new week starts today. At your pace."
            ReminderPlan.TYPE_PREG_DAILY -> gentleMessageFor(today)
            ReminderPlan.TYPE_PREG_VITAMIN ->
                "A gentle nudge for your vitamin, if you take one."
            ReminderPlan.TYPE_APPOINTMENT -> when (appointmentDaysUntil) {
                0L -> "You have an appointment today. Take your time getting ready."
                1L -> "You have an appointment tomorrow."
                null -> "You have an appointment coming up."
                else -> if (appointmentDaysUntil > 1)
                    "You have an appointment in about $appointmentDaysUntil days."
                else "You had an appointment recently — hope it went well."
            }
            ReminderPlan.TYPE_AFFIRMATION ->
                "A small kind sentence is waiting for you in Selvane."
            ReminderPlan.TYPE_HABIT -> {
                val label = habitLabel?.trim()?.takeIf { it.isNotEmpty() }
                if (label != null) "A gentle nudge for $label, if today allows."
                else "A gentle nudge for your habit, if today allows."
            }
            ReminderPlan.TYPE_EVENING ->
                "How did today feel? A minute to check in, if you'd like."
            // TYPE_DAILY is the log reminder; unknown types land here too.
            else -> "Your daily note is ready — log how today felt, if you'd like."
        }
    }
}

object ReminderScheduler {
    private const val CHANNEL = "selvane_reminders"
    private val codes = mapOf(
        ReminderPlan.TYPE_PERIOD to 4101,
        ReminderPlan.TYPE_FERTILE to 4102,
        ReminderPlan.TYPE_DAILY to 4103,
        ReminderPlan.TYPE_PREG_WEEKLY to 4104,
        ReminderPlan.TYPE_PREG_DAILY to 4105,
        ReminderPlan.TYPE_PREG_VITAMIN to 4106,
        ReminderPlan.TYPE_APPOINTMENT to 4107,
        ReminderPlan.TYPE_AFFIRMATION to 4108,
        ReminderPlan.TYPE_HABIT to 4109,
        ReminderPlan.TYPE_EVENING to 4110,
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

    /**
     * Next fire time per type from the persisted plan + preferences.
     * Absent type = not scheduled. Read-only; Profile/Calendar can show
     * "next reminder" from this without touching alarms.
     */
    fun upcoming(context: Context, now: LocalDateTime = LocalDateTime.now()): Map<String, LocalDateTime> =
        runCatching {
            val p = context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE)
            val hour = p.getInt("hour", 9).coerceIn(0, 23)
            val cycle = p.getInt("cycleLength", 28).coerceIn(15, 60)
            val today = now.toLocalDate()
            val pregnancyActive = p.getBoolean("planPregnancyActive", false)
            val due = if (p.contains("planDueEpochDay")) {
                p.getLong("planDueEpochDay", Long.MIN_VALUE)
                    .takeIf { it in (today.toEpochDay() - 400)..(today.toEpochDay() + 400) }
                    ?.let { LocalDate.ofEpochDay(it) }
            } else null
            val out = mutableMapOf<String, LocalDateTime>()
            // Wellbeing types are mode-agnostic: affirmation, habit and
            // evening check-in keep their rhythm in pregnancy too.
            val prefs = ReminderPreferences.read(context)
            if (prefs.affirmationEnabled) {
                ReminderMath.nextDaily(now, prefs.affirmationHour, prefs.affirmationMinute)
                    ?.let { out[ReminderPlan.TYPE_AFFIRMATION] = it }
            }
            if (prefs.habitEnabled) {
                ReminderMath.nextDaily(now, prefs.habitHour, prefs.habitMinute)
                    ?.let { out[ReminderPlan.TYPE_HABIT] = it }
            }
            if (prefs.eveningEnabled) {
                ReminderMath.nextDaily(now, prefs.eveningHour, prefs.eveningMinute)
                    ?.let { out[ReminderPlan.TYPE_EVENING] = it }
            }
            if (!pregnancyActive) {
                if (p.getBoolean("period", false)) {
                    // Remind 2 days before the predicted next period, rolling by cycles.
                    val anchor = saneDay(p.getLong("nextPeriod", today.toEpochDay()), today).minusDays(2)
                    out[ReminderPlan.TYPE_PERIOD] =
                        ReminderMath.nextCycleReminder(now, anchor, cycle, hour)
                }
                if (p.getBoolean("fertile", false)) {
                    val anchor = saneDay(p.getLong("fertileStart", today.toEpochDay()), today)
                    out[ReminderPlan.TYPE_FERTILE] =
                        ReminderMath.nextCycleReminder(now, anchor, cycle, hour)
                }
                if (p.getBoolean("daily", false)) {
                    ReminderMath.nextDaily(now, hour, 0)
                        ?.let { out[ReminderPlan.TYPE_DAILY] = it }
                }
            } else if (due != null) {
                // Dailies stop a fortnight past the estimated due date; the
                // end-of-pregnancy flow (mode change) stops them sooner.
                val lastDay = due.plusDays(14)
                if (prefs.weeklyEnabled) {
                    ReminderMath.nextWeeklyMilestone(now, due, prefs.weeklyHour, prefs.weeklyMinute)
                        ?.let { out[ReminderPlan.TYPE_PREG_WEEKLY] = it.at }
                }
                if (prefs.dailyEnabled) {
                    ReminderMath.nextDaily(now, prefs.dailyHour, prefs.dailyMinute, lastDay)
                        ?.let { out[ReminderPlan.TYPE_PREG_DAILY] = it }
                }
                if (prefs.vitaminEnabled) {
                    ReminderMath.nextDaily(now, prefs.vitaminHour, prefs.vitaminMinute, lastDay)
                        ?.let { out[ReminderPlan.TYPE_PREG_VITAMIN] = it }
                }
                if (prefs.appointmentEnabled) {
                    prefs.appointment?.let { appt ->
                        ReminderMath.nextAppointmentReminder(now, appt)
                            ?.let { out[ReminderPlan.TYPE_APPOINTMENT] = it }
                    }
                }
            }
            out
        }.getOrDefault(emptyMap())

    /** (Re)schedule everything from the persisted plan. Safe to call often. */
    fun rescheduleAll(context: Context) {
        runCatching {
            ensureChannel(context)
            val next = upcoming(context)
            for (type in ReminderPlan.ALL_TYPES) {
                val at = next[type]
                if (at != null) schedule(context, type, at) else cancel(context, type)
            }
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

    /** Cancel every reminder alarm (all types, codes 4101-4110). Delete-everything path. */
    fun cancelAll(context: Context) {
        for (type in ReminderPlan.ALL_TYPES) cancel(context, type)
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
            // Lock screen always sees only the generic public version.
            val publicVersion = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Selvane")
                .setContentText("A quiet note from Selvane.")
                .build()
            val notification = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .build()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            ) {
                NotificationManagerCompat.from(context).notify(codes[type] ?: 4100, notification)
            }
        }
    }

    private fun wording(context: Context, type: String): Pair<String, String> {
        val today = LocalDate.now()
        val p = runCatching {
            context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE)
        }.getOrNull()
        val due = p?.takeIf { it.contains("planDueEpochDay") }
            ?.getLong("planDueEpochDay", Long.MIN_VALUE)
            ?.takeIf { it in (today.toEpochDay() - 400)..(today.toEpochDay() + 400) }
            ?.let { LocalDate.ofEpochDay(it) }
        val prefs = ReminderPreferences.read(context)
        return ReminderMath.wordingFor(
            type = type,
            discreet = discreetMode(context),
            week = due?.let { ReminderMath.completedWeeksOn(it, today) },
            daysUntilPeriod = daysUntil(context, "nextPeriod"),
            daysUntilFertile = daysUntil(context, "fertileStart"),
            appointmentDaysUntil = prefs.appointment?.let {
                ChronoUnit.DAYS.between(today, it.toLocalDate())
            },
            today = today,
            habitLabel = prefs.habitLabel,
        )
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
            // Roll the plan forward (daily -> tomorrow; weekly -> next week;
            // cycle reminders -> next cycle; appointment -> one-shot, done).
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
