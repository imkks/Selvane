package app.cycleoffline.reminders

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class RemindersTest {

    // LMP 1 Jan 2026 -> estimated due date 8 Oct 2026 (280 days).
    private val lmp: LocalDate = LocalDate.of(2026, 1, 1)
    private val due: LocalDate = LocalDate.of(2026, 10, 8)

    // ---------------------------------------------------------- dating maths

    @Test
    fun `due date is 280 days after last period and converts back`() {
        assertEquals(due, ReminderMath.dueFromLmp(lmp))
        assertEquals(lmp, ReminderMath.lmpFromDue(due))
        assertEquals(280, ReminderMath.FULL_TERM_DAYS)
    }

    @Test
    fun `week starts land every seven days from last period`() {
        assertEquals(lmp, ReminderMath.weekStartDate(due, 0))
        assertEquals(lmp.plusDays(7), ReminderMath.weekStartDate(due, 1))
        assertEquals(lmp.plusDays(24 * 7), ReminderMath.weekStartDate(due, 24))
        assertEquals(due, ReminderMath.weekStartDate(due, 40))
    }

    @Test
    fun `completed weeks and week-start detection`() {
        assertEquals(0, ReminderMath.completedWeeksOn(due, lmp))
        assertEquals(0, ReminderMath.completedWeeksOn(due, lmp.plusDays(6)))
        assertEquals(1, ReminderMath.completedWeeksOn(due, lmp.plusDays(7)))
        assertEquals(-1, ReminderMath.completedWeeksOn(due, lmp.minusDays(1)))
        assertTrue(ReminderMath.isWeekStart(due, lmp.plusDays(7)))
        assertTrue(ReminderMath.isWeekStart(due, due)) // week 40 starts
        assertFalse(ReminderMath.isWeekStart(due, lmp)) // week 0 is not a milestone
        assertFalse(ReminderMath.isWeekStart(due, lmp.plusDays(8)))
        assertFalse(ReminderMath.isWeekStart(due, lmp.plusDays(43 * 7))) // past 42
    }

    // ------------------------------------------------------ weekly milestone

    @Test
    fun `next weekly milestone is the coming week start at the set time`() {
        val now = lmp.plusDays(10).atTime(8, 0) // week 1, day 3
        val next = ReminderMath.nextWeeklyMilestone(now, due, 9, 0)
        assertEquals(2, next?.week)
        assertEquals(lmp.plusDays(14).atTime(9, 0), next?.at)
    }

    @Test
    fun `weekly milestone later today still fires today`() {
        val weekStart = lmp.plusDays(14)
        val next = ReminderMath.nextWeeklyMilestone(weekStart.atTime(8, 59), due, 9, 0)
        assertEquals(2, next?.week)
        assertEquals(weekStart.atTime(9, 0), next?.at)
    }

    @Test
    fun `weekly milestone already passed today rolls to next week`() {
        val weekStart = lmp.plusDays(14)
        val next = ReminderMath.nextWeeklyMilestone(weekStart.atTime(9, 0), due, 9, 0)
        assertEquals(3, next?.week)
        assertEquals(lmp.plusDays(21).atTime(9, 0), next?.at)
    }

    @Test
    fun `weekly milestones stop after week 42`() {
        val after42 = ReminderMath.weekStartDate(due, 42).atTime(10, 0)
        assertNull(ReminderMath.nextWeeklyMilestone(after42, due, 9, 0))
        val before42 = ReminderMath.weekStartDate(due, 42).minusDays(1).atTime(10, 0)
        assertEquals(42, ReminderMath.nextWeeklyMilestone(before42, due, 9, 0)?.week)
    }

    @Test
    fun `weekly milestone before pregnancy starts at week 1`() {
        val next = ReminderMath.nextWeeklyMilestone(lmp.minusDays(30).atTime(9, 0), due, 9, 0)
        assertEquals(1, next?.week)
    }

    // ---------------------------------------------------------------- daily

    @Test
    fun `next daily is today before the time and tomorrow after it`() {
        val day = LocalDate.of(2026, 6, 15)
        assertEquals(day.atTime(9, 30), ReminderMath.nextDaily(day.atTime(8, 0), 9, 30))
        assertEquals(day.plusDays(1).atTime(9, 30), ReminderMath.nextDaily(day.atTime(9, 30), 9, 30))
        assertEquals(day.plusDays(1).atTime(9, 30), ReminderMath.nextDaily(day.atTime(23, 0), 9, 30))
    }

    @Test
    fun `daily series stops after the last day cap`() {
        val lastDay = due.plusDays(14)
        assertEquals(
            lastDay.atTime(9, 0),
            ReminderMath.nextDaily(lastDay.minusDays(1).atTime(10, 0), 9, 0, lastDay),
        )
        assertNull(ReminderMath.nextDaily(lastDay.atTime(10, 0), 9, 0, lastDay))
    }

    @Test
    fun `out of range times are clamped not crashing`() {
        val day = LocalDate.of(2026, 6, 15)
        assertEquals(day.atTime(23, 59), ReminderMath.nextDaily(day.atTime(0, 0), 99, 99))
    }

    // ----------------------------------------------------------- appointment

    @Test
    fun `appointment reminder fires the day before at the same time`() {
        val appt = LocalDateTime.of(2026, 6, 20, 10, 30)
        assertEquals(
            LocalDateTime.of(2026, 6, 19, 10, 30),
            ReminderMath.nextAppointmentReminder(LocalDateTime.of(2026, 6, 15, 9, 0), appt),
        )
    }

    @Test
    fun `appointment set for tomorrow morning falls back to two hours before`() {
        val appt = LocalDateTime.of(2026, 6, 20, 10, 30)
        // Day-before moment (19th 10:30) has passed; two-hours-before has not.
        assertEquals(
            LocalDateTime.of(2026, 6, 20, 8, 30),
            ReminderMath.nextAppointmentReminder(LocalDateTime.of(2026, 6, 19, 12, 0), appt),
        )
    }

    @Test
    fun `past or imminent appointments get no reminder`() {
        val appt = LocalDateTime.of(2026, 6, 20, 10, 30)
        assertNull(ReminderMath.nextAppointmentReminder(appt.plusHours(1), appt))
        assertNull(ReminderMath.nextAppointmentReminder(appt.minusHours(1), appt))
    }

    // ------------------------------------------------------------ cycle types

    @Test
    fun `cycle reminder rolls forward by whole cycles`() {
        val anchor = LocalDate.of(2026, 6, 1)
        assertEquals(
            LocalDateTime.of(2026, 6, 29, 9, 0),
            ReminderMath.nextCycleReminder(LocalDateTime.of(2026, 6, 15, 9, 0), anchor, 28, 9),
        )
        assertEquals(
            LocalDateTime.of(2026, 6, 1, 9, 0),
            ReminderMath.nextCycleReminder(LocalDateTime.of(2026, 5, 31, 9, 0), anchor, 28, 9),
        )
    }

    // ---------------------------------------------------------------- wording

    @Test
    fun `discreet wording reveals nothing for any type`() {
        for (type in ReminderPlan.ALL_TYPES) {
            val (_, body) = ReminderMath.wordingFor(type, discreet = true, week = 24)
            assertTrue(body.startsWith("A quiet note from Selvane"), type)
            assertFalse(body.contains("week", ignoreCase = true), type)
            assertFalse(body.contains("period", ignoreCase = true), type)
            assertFalse(body.contains("vitamin", ignoreCase = true), type)
            assertFalse(body.contains("appointment", ignoreCase = true), type)
        }
    }

    @Test
    fun `pregnancy wording is gentle and claim free`() {
        assertEquals(
            "Week 24 starts today. A new week, at your pace.",
            ReminderMath.wordingFor(ReminderPlan.TYPE_PREG_WEEKLY, false, week = 24).second,
        )
        assertEquals(
            "A gentle nudge for your vitamin, if you take one.",
            ReminderMath.wordingFor(ReminderPlan.TYPE_PREG_VITAMIN, false).second,
        )
        assertEquals(
            "You have an appointment tomorrow.",
            ReminderMath.wordingFor(
                ReminderPlan.TYPE_APPOINTMENT, false, appointmentDaysUntil = 1,
            ).second,
        )
        assertEquals(
            "You have an appointment today. Take your time getting ready.",
            ReminderMath.wordingFor(
                ReminderPlan.TYPE_APPOINTMENT, false, appointmentDaysUntil = 0,
            ).second,
        )
    }

    @Test
    fun `gentle daily message rotates by day and is stable within a day`() {
        val day = LocalDate.of(2026, 6, 15)
        assertEquals(ReminderMath.gentleMessageFor(day), ReminderMath.gentleMessageFor(day))
        val seen = (0 until ReminderMath.gentleMessages.size)
            .map { ReminderMath.gentleMessageFor(day.plusDays(it.toLong())) }
            .toSet()
        assertEquals(ReminderMath.gentleMessages.size, seen.size)
        assertTrue(ReminderMath.gentleMessages.all { it.isNotBlank() })
    }

    @Test
    fun `period and fertile wording unchanged`() {
        assertTrue(
            ReminderMath.wordingFor(ReminderPlan.TYPE_PERIOD, false, daysUntilPeriod = 2)
                .second.contains("about two days"),
        )
        assertTrue(
            ReminderMath.wordingFor(ReminderPlan.TYPE_FERTILE, false, daysUntilFertile = 0)
                .second.contains("estimated to start today"),
        )
    }

    @Test
    fun `preference defaults weekly on daily and vitamin off`() {
        val defaults = ReminderPreferences.State()
        assertTrue(defaults.weeklyEnabled)
        assertFalse(defaults.dailyEnabled)
        assertFalse(defaults.vitaminEnabled)
        assertNull(defaults.appointment)
        assertEquals(9, defaults.weeklyHour)
    }
}
