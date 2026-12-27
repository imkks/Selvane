package app.cycleoffline.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class PostpartumBabyTest {

    private val birth: LocalDate = LocalDate.of(2026, 3, 1)

    // ------------------------------------------------------------ switch matrix

    @Test
    fun `all 25 mode switches are allowed and none deletes data`() {
        var pairs = 0
        for (from in SelvaneMode5.values()) {
            for (to in SelvaneMode5.values()) {
                pairs++
                assertTrue(
                    ModeSwitchMatrix.canSwitch(from, to),
                    "switch $from -> $to must be allowed",
                )
                assertFalse(
                    ModeSwitchMatrix.deletesDataOnSwitch(from, to),
                    "switch $from -> $to must not delete anything",
                )
            }
        }
        assertEquals(25, pairs)
    }

    @Test
    fun `every switch note is gentle, plain and promises the record stays`() {
        for (from in SelvaneMode5.values()) {
            for (to in SelvaneMode5.values()) {
                val note = ModeSwitchMatrix.switchNote(from, to)
                assertTrue(note.isNotBlank(), "empty note for $from -> $to")
                assertFalse(note.contains("!"), "exclamation in note for $from -> $to: $note")
                assertTrue(
                    note.contains("stay") || note.contains("stays") ||
                        note.contains("nothing is deleted"),
                    "note for $from -> $to must say the record stays: $note",
                )
            }
        }
    }

    @Test
    fun `leaving pregnancy never assumes how it ended`() {
        val toPeriod = ModeSwitchMatrix.switchNote(SelvaneMode5.PREGNANCY, SelvaneMode5.PERIOD)
        val toPostpartum =
            ModeSwitchMatrix.switchNote(SelvaneMode5.PREGNANCY, SelvaneMode5.POSTPARTUM)
        val toBaby = ModeSwitchMatrix.switchNote(SelvaneMode5.PREGNANCY, SelvaneMode5.BABY)
        listOf(toPeriod, toPostpartum, toBaby).forEach { note ->
            assertFalse(note.contains("congratulations", ignoreCase = true), note)
            assertFalse(note.contains("your baby is here", ignoreCase = true), note)
        }
        assertTrue(toPostpartum.contains("However this chapter has unfolded"), toPostpartum)
    }

    @Test
    fun `mode keys match the persisted keys for the existing three modes`() {
        assertEquals("period", SelvaneMode5.PERIOD.key)
        assertEquals("ttc", SelvaneMode5.TTC.key)
        assertEquals("pregnancy", SelvaneMode5.PREGNANCY.key)
        assertEquals(SelvaneMode5.POSTPARTUM, SelvaneMode5.fromKey("postpartum"))
        assertEquals(SelvaneMode5.BABY, SelvaneMode5.fromKey("baby"))
        assertNull(SelvaneMode5.fromKey("unknown"))
        assertNull(SelvaneMode5.fromKey(null))
    }

    // ------------------------------------------------------------ postpartum day calc

    @Test
    fun `birth day is day 1 and the arc runs to day 41`() {
        assertEquals(1, PostpartumMath.dayNumber(birth, birth))
        assertEquals(2, PostpartumMath.dayNumber(birth, birth.plusDays(1)))
        assertEquals(7, PostpartumMath.dayNumber(birth, birth.plusDays(6)))
        assertEquals(41, PostpartumMath.dayNumber(birth, birth.plusDays(40)))
        assertTrue(PostpartumMath.isWithinArc(1))
        assertTrue(PostpartumMath.isWithinArc(41))
    }

    @Test
    fun `day count keeps going past the arc and never goes negative`() {
        assertEquals(42, PostpartumMath.dayNumber(birth, birth.plusDays(41)))
        assertEquals(100, PostpartumMath.dayNumber(birth, birth.plusDays(99)))
        assertFalse(PostpartumMath.isWithinArc(42))
        assertFalse(PostpartumMath.isWithinArc(0))
        assertNull(PostpartumMath.dayNumber(birth, birth.minusDays(1)))
        assertNull(PostpartumMath.dayNumber(birth, birth.minusDays(30)))
    }

    @Test
    fun `day calc crosses month and leap boundaries`() {
        val leapBirth = LocalDate.of(2028, 2, 28)
        assertEquals(2, PostpartumMath.dayNumber(leapBirth, LocalDate.of(2028, 2, 29)))
        assertEquals(3, PostpartumMath.dayNumber(leapBirth, LocalDate.of(2028, 3, 1)))
        assertEquals(0f, PostpartumMath.arcProgress(1))
        assertEquals(1f, PostpartumMath.arcProgress(41))
        assertEquals(1f, PostpartumMath.arcProgress(90))
    }

    // ------------------------------------------------------------ checkups

    @Test
    fun `checkup suggestions land on days 7, 21 and 42`() {
        val checkups = PostpartumMath.checkups(birth)
        assertEquals(listOf(7, 21, 42), checkups.map { it.postpartumDay })
        assertEquals(birth.plusDays(6), checkups[0].date)
        assertEquals(birth.plusDays(20), checkups[1].date)
        assertEquals(birth.plusDays(41), checkups[2].date)
        checkups.forEach { checkup ->
            assertTrue(checkup.title.isNotBlank())
            assertFalse(checkup.body.contains("!"), checkup.body)
            // Each suggestion's date really is that postpartum day.
            assertEquals(
                checkup.postpartumDay,
                PostpartumMath.dayNumber(birth, checkup.date),
            )
        }
    }

    @Test
    fun `next checkup is the first one not yet passed`() {
        assertEquals(7, PostpartumMath.nextCheckup(birth, birth)?.postpartumDay)
        assertEquals(7, PostpartumMath.nextCheckup(birth, birth.plusDays(6))?.postpartumDay)
        assertEquals(21, PostpartumMath.nextCheckup(birth, birth.plusDays(7))?.postpartumDay)
        assertEquals(42, PostpartumMath.nextCheckup(birth, birth.plusDays(41))?.postpartumDay)
        assertNull(PostpartumMath.nextCheckup(birth, birth.plusDays(42)))
    }

    // ------------------------------------------------------------ baby age calc

    @Test
    fun `age is null before birth and counts from zero on the birth day`() {
        assertNull(BabyMath.ageDays(birth, birth.minusDays(1)))
        assertNull(BabyMath.ageLabel(birth, birth.minusDays(1)))
        assertEquals(0, BabyMath.ageDays(birth, birth))
        assertEquals("Born today", BabyMath.ageLabel(birth, birth))
        assertEquals("1 day old", BabyMath.ageLabel(birth, birth.plusDays(1)))
        assertEquals(0, BabyMath.ageWeeks(birth, birth.plusDays(6)))
        assertEquals(1, BabyMath.ageWeeks(birth, birth.plusDays(7)))
    }

    @Test
    fun `age label moves from days to weeks to months to years`() {
        assertEquals("13 days old", BabyMath.ageLabel(birth, birth.plusDays(13)))
        assertEquals("2 weeks old", BabyMath.ageLabel(birth, birth.plusDays(14)))
        assertEquals("11 weeks old", BabyMath.ageLabel(birth, birth.plusDays(83)))
        // 2026-03-01 + 84 days = 2026-05-24: 2 months, 23 days.
        assertEquals("2 months, 3 weeks old", BabyMath.ageLabel(birth, birth.plusDays(84)))
        assertEquals("1 year old", BabyMath.ageLabel(birth, birth.plusYears(1)))
        assertEquals(
            "1 year, 2 months old",
            BabyMath.ageLabel(birth, birth.plusYears(1).plusMonths(2)),
        )
    }

    // ------------------------------------------------------------ state edits

    @Test
    fun `postpartum log replaces its day and an emptied log is removed`() {
        val day = birth.plusDays(2)
        var state = PostpartumState(birthEpochDay = birth.toEpochDay())
        state = state.withLog(
            PostpartumDayLog(day.toEpochDay(), bleeding = BleedingLevel.LIGHT, sleepHours = 5f),
        )
        assertEquals(1, state.logs.size)
        state = state.withLog(
            PostpartumDayLog(day.toEpochDay(), bleeding = BleedingLevel.SPOTTING),
        )
        assertEquals(1, state.logs.size)
        assertEquals(BleedingLevel.SPOTTING, state.logFor(day)?.bleeding)
        assertNull(state.logFor(day)?.sleepHours)
        state = state.withLog(PostpartumDayLog(day.toEpochDay()))
        assertTrue(state.logs.isEmpty())
        // Birth date is untouched by log edits.
        assertEquals(birth.toEpochDay(), state.birthEpochDay)
    }

    @Test
    fun `out of range values are dropped, not stored as confident numbers`() {
        val log = PostpartumDayLog(
            birth.toEpochDay(), sleepHours = 30f, feedingCount = 99,
        ).sanitized()
        assertNull(log.sleepHours)
        assertNull(log.feedingCount)
        val growth = GrowthEntry(birth.toEpochDay(), weightKg = 500.0, lengthCm = 52.0)
            .sanitized()
        assertNull(growth.weightKg)
        assertEquals(52.0, growth.lengthCm)
    }

    @Test
    fun `milestone marks toggle without touching anything else`() {
        var baby = BabyState(name = "Asha", birthEpochDay = birth.toEpochDay())
        baby = baby.withMilestone("first_smile", marked = true, date = birth.plusDays(30))
        assertTrue(baby.isMilestoneMarked("first_smile"))
        assertEquals(
            birth.plusDays(30).toEpochDay(),
            baby.milestones.single().dateEpochDay,
        )
        baby = baby.withMilestone("first_smile", marked = false)
        assertFalse(baby.isMilestoneMarked("first_smile"))
        assertEquals("Asha", baby.name)
        assertEquals(birth.toEpochDay(), baby.birthEpochDay)
        // Catalog ids are stable and unique, ranges are gentle prose.
        val ids = MilestoneCatalog.all.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        MilestoneCatalog.all.forEach { milestone ->
            assertTrue(milestone.gentleRange.contains("Often"), milestone.gentleRange)
            assertFalse(milestone.note.contains("!"), milestone.note)
        }
    }

    // ------------------------------------------------------------ codec / backup

    private fun sampleData(): PostpartumBabyData = PostpartumBabyData(
        postpartum = PostpartumState(
            birthEpochDay = birth.toEpochDay(),
            logs = listOf(
                PostpartumDayLog(
                    dateEpochDay = birth.toEpochDay(),
                    bleeding = BleedingLevel.MEDIUM,
                    mood = PostpartumMood.TENDER,
                    sleepHours = 4.5f,
                    feedingCount = 8,
                    note = "First night home — tab\tand newline\nsurvive",
                ),
                PostpartumDayLog(
                    dateEpochDay = birth.plusDays(6).toEpochDay(),
                    bleeding = BleedingLevel.SPOTTING,
                    mood = PostpartumMood.NOT_SURE,
                ),
            ),
        ),
        baby = BabyState(
            name = "Asha 🌙",
            birthEpochDay = birth.toEpochDay(),
            logs = listOf(
                BabyDayLog(
                    dateEpochDay = birth.plusDays(1).toEpochDay(),
                    feedingCount = 9,
                    sleepHours = 14.5f,
                    wetDiapers = 6,
                    dirtyDiapers = 3,
                    note = "Cluster feeding in the evening",
                ),
            ),
            growth = listOf(
                GrowthEntry(birth.toEpochDay(), weightKg = 3.2, lengthCm = 50.0),
                GrowthEntry(birth.plusDays(14).toEpochDay(), weightKg = 3.6),
            ),
            milestones = listOf(
                MilestoneMark("first_smile", birth.plusDays(35).toEpochDay()),
                MilestoneMark("cooing", null),
            ),
        ),
    )

    @Test
    fun `serialize and deserialize round trip the whole record`() {
        val data = sampleData()
        val text = PostpartumBabyCodec.serialize(data)
        assertTrue(text.startsWith(PostpartumBabyCodec.HEADER))
        val restored = PostpartumBabyCodec.deserialize(text)
        assertNotNull(restored)
        assertEquals(data, restored)
    }

    @Test
    fun `empty record round trips to an empty record`() {
        val restored = PostpartumBabyCodec.deserialize(
            PostpartumBabyCodec.serialize(PostpartumBabyData()),
        )
        assertEquals(PostpartumBabyData(), restored)
    }

    @Test
    fun `foreign or corrupt text decodes to null, never a crash`() {
        assertNull(PostpartumBabyCodec.deserialize(""))
        assertNull(PostpartumBabyCodec.deserialize("SELVANE-BACKUP-1\nwhatever"))
        assertNull(PostpartumBabyCodec.deserialize("not a record at all"))
    }

    @Test
    fun `unknown and malformed lines are skipped, the rest survives`() {
        val text = PostpartumBabyCodec.serialize(sampleData()) +
            "\nfuture_field\tfrom\ta\tnewer\tversion" +
            "\npostpartum_log\tnot-a-day\tlight" +
            "\nbaby_milestone\t\t123"
        val restored = PostpartumBabyCodec.deserialize(text)
        assertNotNull(restored)
        assertEquals(sampleData(), restored)
    }

    @Test
    fun `duplicate days in a restored record collapse to one entry each`() {
        val day = birth.toEpochDay()
        val text = listOf(
            PostpartumBabyCodec.HEADER,
            "postpartum_birth\t$day",
            "postpartum_log\t$day\tlight\tsteady\t-\t-\t-",
            "postpartum_log\t$day\tspotting\tbright\t-\t-\t-",
            "baby_growth\t$day\t3.2\t50.0",
            "baby_growth\t$day\t3.3\t50.0",
        ).joinToString("\n")
        val restored = PostpartumBabyCodec.deserialize(text)
        assertNotNull(restored)
        assertEquals(1, restored!!.postpartum.logs.size)
        assertEquals(1, restored.baby.growth.size)
    }
}
