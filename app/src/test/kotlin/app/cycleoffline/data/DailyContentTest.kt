package app.cycleoffline.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class DailyContentTest {

    // ------------------------------------------------------------ pregnancy

    @Test
    fun `pregnancy has 294 distinct notes, one per day`() {
        assertEquals(294, DailyContent.pregnancyCount)
        val notes = (1..294).map { DailyContent.pregnancyDay(it) }
        assertEquals(294, notes.toSet().size)
        assertEquals(294, notes.map { it.body }.toSet().size)
        assertEquals(294, notes.map { it.title }.toSet().size)
        assertTrue(notes.all { it.title.isNotBlank() && it.body.isNotBlank() && it.tip.isNotBlank() })
    }

    @Test
    fun `pregnancy days clamp instead of crashing`() {
        assertEquals(DailyContent.pregnancyDay(1), DailyContent.pregnancyDay(0))
        assertEquals(DailyContent.pregnancyDay(1), DailyContent.pregnancyDay(-40))
        assertEquals(DailyContent.pregnancyDay(294), DailyContent.pregnancyDay(295))
        assertEquals(DailyContent.pregnancyDay(294), DailyContent.pregnancyDay(10_000))
    }

    @Test
    fun `pregnancy week in title advances every seven days`() {
        assertTrue(DailyContent.pregnancyDay(1).title.startsWith("Week 1 "))
        assertTrue(DailyContent.pregnancyDay(7).title.startsWith("Week 1 "))
        assertTrue(DailyContent.pregnancyDay(8).title.startsWith("Week 2 "))
        assertTrue(DailyContent.pregnancyDay(280).title.startsWith("Week 40 "))
        assertTrue(DailyContent.pregnancyDay(294).title.startsWith("Week 42 "))
    }

    @Test
    fun `pregnancy copy carries clinician guidance and no exclamations`() {
        val bodies = (1..294).map { DailyContent.pregnancyDay(it).body }
        assertTrue(bodies.any { it.contains("clinician", ignoreCase = true) })
        assertTrue(bodies.none { it.contains('!') })
    }

    // ---------------------------------------------------------------- phase

    @Test
    fun `every phase set has at least 28 distinct notes`() {
        assertEquals(224, DailyContent.phaseCount)
        assertEquals(8, DailyContent.phaseKeys.size)
        for (phase in DailyContent.phaseKeys) {
            val notes = (1..28).map { DailyContent.phaseNote(phase, it) }
            assertEquals(28, notes.toSet().size, phase)
            assertTrue(
                notes.all { it.title.isNotBlank() && it.body.isNotBlank() && it.tip.isNotBlank() },
                phase,
            )
        }
    }

    @Test
    fun `phase rotation does not repeat within a 28 day span and wraps`() {
        for (phase in DailyContent.phaseKeys) {
            val span = (5..32).map { DailyContent.phaseNote(phase, it) }
            assertEquals(28, span.toSet().size, phase)
            assertEquals(DailyContent.phaseNote(phase, 1), DailyContent.phaseNote(phase, 29), phase)
            assertEquals(DailyContent.phaseNote(phase, 28), DailyContent.phaseNote(phase, 0), phase)
            assertEquals(DailyContent.phaseNote(phase, 27), DailyContent.phaseNote(phase, -1), phase)
        }
    }

    @Test
    fun `ttc variants differ from base phase notes`() {
        for (base in listOf("menstrual", "follicular", "ovulation", "luteal")) {
            for (day in 1..28) {
                val plain = DailyContent.phaseNote(base, day)
                val ttc = DailyContent.phaseNote("ttc_$base", day)
                assertFalse(plain == ttc, "$base day $day")
                assertTrue(ttc.body.startsWith(plain.body), "$base day $day")
            }
        }
    }

    @Test
    fun `phase aliases and unknown phases are safe`() {
        assertEquals(
            DailyContent.phaseNote("menstrual", 3),
            DailyContent.phaseNote("PERIOD", 3),
        )
        assertEquals(
            DailyContent.phaseNote("ovulation", 3),
            DailyContent.phaseNote("Fertile", 3),
        )
        assertEquals(
            DailyContent.phaseNote("luteal", 3),
            DailyContent.phaseNote("LATE", 3),
        )
        assertEquals(
            DailyContent.phaseNote("ttc_luteal", 3),
            DailyContent.phaseNote("ttc-luteal", 3),
        )
        assertEquals(
            DailyContent.phaseNote("follicular", 3),
            DailyContent.phaseNote("something-else", 3),
        )
    }

    // ----------------------------------------------------------- postpartum

    @Test
    fun `postpartum arc is 41 distinct notes`() {
        assertEquals(41, DailyContent.postpartumCount)
        val notes = (1..41).map { DailyContent.postpartumDay(it) }
        assertEquals(41, notes.toSet().size)
        assertEquals(41, notes.map { it.body }.toSet().size)
        assertTrue(notes.all { it.title.isNotBlank() && it.body.isNotBlank() && it.tip.isNotBlank() })
    }

    @Test
    fun `postpartum days clamp and carry clinician copy`() {
        assertEquals(DailyContent.postpartumDay(1), DailyContent.postpartumDay(0))
        assertEquals(DailyContent.postpartumDay(41), DailyContent.postpartumDay(99))
        val bodies = (1..41).map { DailyContent.postpartumDay(it).body }
        assertTrue(bodies.count { it.contains("clinician", ignoreCase = true) } >= 3)
        assertTrue(bodies.none { it.contains('!') })
    }

    // ------------------------------------------------------ affirmation streak

    @Test
    fun `streak counts consecutive days ending today`() {
        val today = LocalDate.of(2026, 12, 27)
        val seen = setOf(today, today.minusDays(1), today.minusDays(2))
            .map { it.toEpochDay() }.toSet()
        assertEquals(3, AffirmationStreak.current(seen, today))
        assertEquals(3, AffirmationStreak.longest(seen))
        assertEquals(3, AffirmationStreak.total(seen))
    }

    @Test
    fun `streak survives a not-yet-done today without guilt`() {
        val today = LocalDate.of(2026, 12, 27)
        val seen = setOf(today.minusDays(1), today.minusDays(2))
            .map { it.toEpochDay() }.toSet()
        assertEquals(2, AffirmationStreak.current(seen, today))
    }

    @Test
    fun `a gap pauses the current count but keeps longest and total`() {
        val today = LocalDate.of(2026, 12, 27)
        // Neither today nor yesterday seen: current pauses at 0, while
        // the earlier 4-day run stays the longest. (Offset 1 would be
        // yesterday, which by design keeps the current count alive.)
        val seen = listOf(10L, 9L, 8L, 7L, 3L, 2L)
            .map { today.minusDays(it).toEpochDay() }.toSet()
        assertEquals(0, AffirmationStreak.current(seen, today))
        assertEquals(4, AffirmationStreak.longest(seen))
        assertEquals(6, AffirmationStreak.total(seen))
        val message = AffirmationStreak.message(seen, today)
        assertTrue(message.contains("6"))
        for (guilt in listOf("missed", "broken", "lost", "failed", "streak")) {
            assertFalse(message.contains(guilt, ignoreCase = true), guilt)
        }
    }

    @Test
    fun `streak handles empty and withDay does not mutate`() {
        val today = LocalDate.of(2026, 12, 27)
        assertEquals(0, AffirmationStreak.current(emptySet(), today))
        assertEquals(0, AffirmationStreak.longest(emptySet()))
        val empty = emptySet<Long>()
        val one = AffirmationStreak.withDay(empty, today)
        assertTrue(empty.isEmpty())
        assertEquals(setOf(today.toEpochDay()), one)
        assertTrue(AffirmationStreak.message(empty, today).isNotBlank())
    }
}

class YogaUnitsTest {

    @Test
    fun `at least seven tagged units covering trimesters and phases`() {
        assertTrue(YogaUnits.all.size >= 7)
        val tags = YogaUnits.all.map { it.tag }.toSet()
        for (expected in listOf(
            "trimester1", "trimester2", "trimester3",
            "menstrual", "follicular", "ovulation", "luteal",
        )) {
            assertTrue(expected in tags, expected)
        }
        assertEquals(YogaUnits.all.size, YogaUnits.all.map { it.id }.toSet().size)
    }

    @Test
    fun `every pose is timed, instructed and cautioned`() {
        for (unit in YogaUnits.all) {
            assertTrue(unit.poses.size >= 5, unit.id)
            assertTrue(unit.minutes in 5..20, unit.id)
            for (pose in unit.poses) {
                assertTrue(pose.seconds in 20..300, "${unit.id} ${pose.name}")
                assertTrue(pose.instruction.isNotBlank(), "${unit.id} ${pose.name}")
                assertTrue(pose.caution.isNotBlank(), "${unit.id} ${pose.name}")
            }
            val poseMinutes = unit.poses.sumOf { it.seconds } / 60.0
            assertTrue(
                kotlin.math.abs(poseMinutes - unit.minutes) <= 1.0,
                "${unit.id}: poses $poseMinutes vs stated ${unit.minutes}",
            )
        }
    }

    @Test
    fun `forTag resolves aliases and rejects unknown tags`() {
        assertEquals(1, YogaUnits.forTag("trimester1").size)
        assertEquals(1, YogaUnits.forTag("First Trimester").size)
        assertEquals(1, YogaUnits.forTag("t3").size)
        assertEquals(1, YogaUnits.forTag("period").size)
        assertEquals(1, YogaUnits.forTag("fertile").size)
        assertEquals(3, YogaUnits.forTag("pregnancy").size)
        assertTrue(YogaUnits.forTag("cardio").isEmpty())
        assertTrue(YogaUnits.forTag("").isEmpty())
    }
}
