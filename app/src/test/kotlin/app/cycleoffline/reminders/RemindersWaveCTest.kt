package app.cycleoffline.reminders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class RemindersWaveCTest {

    @Test
    fun `all nine reminder kinds exist plus pregnancy daily`() {
        val expected = listOf(
            ReminderPlan.TYPE_PERIOD,
            ReminderPlan.TYPE_FERTILE,
            ReminderPlan.TYPE_LOG,
            ReminderPlan.TYPE_AFFIRMATION,
            ReminderPlan.TYPE_HABIT,
            ReminderPlan.TYPE_PREG_WEEKLY,
            ReminderPlan.TYPE_PREG_VITAMIN,
            ReminderPlan.TYPE_APPOINTMENT,
            ReminderPlan.TYPE_EVENING,
        )
        for (type in expected) {
            assertTrue(type in ReminderPlan.ALL_TYPES, type)
        }
        assertEquals(10, ReminderPlan.ALL_TYPES.size)
        assertEquals(ReminderPlan.ALL_TYPES.size, ReminderPlan.ALL_TYPES.toSet().size)
        assertEquals(ReminderPlan.TYPE_DAILY, ReminderPlan.TYPE_LOG)
        assertEquals(
            listOf(
                ReminderPlan.TYPE_AFFIRMATION,
                ReminderPlan.TYPE_HABIT,
                ReminderPlan.TYPE_EVENING,
            ),
            ReminderPlan.WELLBEING_TYPES,
        )
    }

    @Test
    fun `wellbeing reminder defaults are off with gentle times`() {
        val defaults = ReminderPreferences.State()
        assertFalse(defaults.affirmationEnabled)
        assertEquals(8, defaults.affirmationHour)
        assertFalse(defaults.habitEnabled)
        assertEquals(18, defaults.habitHour)
        assertEquals(null, defaults.habitLabel)
        assertFalse(defaults.eveningEnabled)
        assertEquals(20, defaults.eveningHour)
        // Wave B defaults unchanged.
        assertTrue(defaults.weeklyEnabled)
        assertFalse(defaults.dailyEnabled)
        assertFalse(defaults.vitaminEnabled)
    }

    @Test
    fun `discreet wording reveals nothing for the new types`() {
        for (type in ReminderPlan.ALL_TYPES) {
            val (_, body) = ReminderMath.wordingFor(
                type, discreet = true, week = 24, habitLabel = "vitamin walk",
            )
            assertTrue(body.startsWith("A quiet note from Selvane"), type)
            for (leak in listOf(
                "week", "period", "vitamin", "appointment",
                "affirmation", "habit", "check in", "log",
            )) {
                assertFalse(body.contains(leak, ignoreCase = true), "$type leaks $leak")
            }
        }
    }

    @Test
    fun `new type wording is gentle and specific`() {
        assertEquals(
            "A small kind sentence is waiting for you in Selvane.",
            ReminderMath.wordingFor(ReminderPlan.TYPE_AFFIRMATION, false).second,
        )
        assertEquals(
            "A gentle nudge for your habit, if today allows.",
            ReminderMath.wordingFor(ReminderPlan.TYPE_HABIT, false).second,
        )
        assertEquals(
            "A gentle nudge for evening walk, if today allows.",
            ReminderMath.wordingFor(
                ReminderPlan.TYPE_HABIT, false, habitLabel = "evening walk",
            ).second,
        )
        assertEquals(
            "A gentle nudge for your habit, if today allows.",
            ReminderMath.wordingFor(
                ReminderPlan.TYPE_HABIT, false, habitLabel = "  ",
            ).second,
        )
        assertEquals(
            "How did today feel? A minute to check in, if you'd like.",
            ReminderMath.wordingFor(ReminderPlan.TYPE_EVENING, false).second,
        )
        assertTrue(
            ReminderMath.wordingFor(ReminderPlan.TYPE_LOG, false).second
                .contains("log how today felt"),
        )
    }

    @Test
    fun `wellbeing types use plain daily scheduling maths`() {
        val day = LocalDate.of(2026, 6, 15)
        // Affirmation 8:00, habit 18:00, evening 20:00 defaults.
        assertEquals(
            day.atTime(8, 0),
            ReminderMath.nextDaily(day.atTime(7, 0), 8, 0),
        )
        assertEquals(
            day.plusDays(1).atTime(18, 0),
            ReminderMath.nextDaily(day.atTime(18, 0), 18, 0),
        )
        assertEquals(
            day.atTime(20, 0),
            ReminderMath.nextDaily(day.atTime(19, 59), 20, 0),
        )
        // No last-day cap: wellbeing types do not stop at a due date.
        val farFuture = LocalDateTime.of(2027, 6, 15, 7, 0)
        assertEquals(
            farFuture.toLocalDate().atTime(8, 0),
            ReminderMath.nextDaily(farFuture, 8, 0),
        )
    }

    @Test
    fun `affirmation seen days round trip and stay capped`() {
        val today = LocalDate.of(2026, 12, 27)
        var seen = emptySet<Long>()
        seen = ReminderMath.withSeenDay(seen, today.minusDays(2))
        seen = ReminderMath.withSeenDay(seen, today.minusDays(1))
        seen = ReminderMath.withSeenDay(seen, today)
        seen = ReminderMath.withSeenDay(seen, today) // duplicate is harmless
        assertEquals(3, seen.size)
        assertEquals(seen, ReminderMath.parseSeenDays(ReminderMath.formatSeenDays(seen)))

        val many = (0 until 500).map { today.minusDays(it.toLong()).toEpochDay() }.toSet()
        val capped = ReminderMath.parseSeenDays(ReminderMath.formatSeenDays(many))
        assertEquals(ReminderMath.MAX_SEEN_DAYS, capped.size)
        assertTrue(today.toEpochDay() in capped)
    }

    @Test
    fun `seen day parsing survives corrupt values`() {
        assertEquals(emptySet<Long>(), ReminderMath.parseSeenDays(""))
        assertEquals(emptySet<Long>(), ReminderMath.parseSeenDays("banana,,"))
        assertEquals(setOf(20_000L), ReminderMath.parseSeenDays("20000,banana,999999999"))
    }
}
