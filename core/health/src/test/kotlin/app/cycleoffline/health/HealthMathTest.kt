package app.cycleoffline.health

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class HealthMathTest {
    private val lmp: LocalDate = LocalDate.of(2026, 12, 1)

    @Test fun nextPeriodAndOvulation() {
        val p = CycleMath.predict(lmp, 28, 5, 14, LocalDate.of(2026, 12, 10))
        assertEquals(LocalDate.of(2026, 12, 29), p.nextPeriodStart)
        assertEquals(LocalDate.of(2026, 12, 15), p.ovulationDay) // next - luteal 14
        assertEquals(LocalDate.of(2026, 12, 10), p.fertileStart)
        assertEquals(LocalDate.of(2026, 12, 16), p.fertileEnd)
        assertEquals(10, p.cycleDay)
        assertEquals(19, p.daysUntilNextPeriod)
        assertEquals(CyclePhase.FERTILE, p.phase)
    }

    @Test fun phases() {
        assertEquals(CyclePhase.PERIOD, CycleMath.predict(lmp, today = LocalDate.of(2026, 12, 3)).phase)
        assertEquals(CyclePhase.OVULATION, CycleMath.predict(lmp, today = LocalDate.of(2026, 12, 15)).phase)
        assertEquals(CyclePhase.LUTEAL, CycleMath.predict(lmp, today = LocalDate.of(2026, 12, 22)).phase)
        assertEquals(CyclePhase.FOLLICULAR, CycleMath.predict(lmp, today = LocalDate.of(2026, 12, 8)).phase)
        assertEquals(3, CycleMath.predict(lmp, today = LocalDate.of(2026, 12, 14)).conceptionLevel)
        assertEquals(0, CycleMath.predict(lmp, today = LocalDate.of(2026, 12, 3)).conceptionLevel)
    }

    @Test fun neverRollsForwardPastExpectedPeriod() {
        // Wave 1 trust rule: an unconfirmed predicted start is never silently
        // rolled into a fresh cycle. 70 days after LMP with 28-day cycles and
        // no new start logged is late, not "day 15 of a predicted cycle".
        val p = CycleMath.predict(lmp, 28, 5, 14, lmp.plusDays(70))
        assertEquals(CyclePhase.LATE, p.phase)
        assertEquals(42, p.daysLate) // expected at +28
        assertEquals(71, p.cycleDay)
        assertEquals(lmp.plusDays(28), p.nextPeriodStart)
        assertEquals(-42, p.daysUntilNextPeriod)
        assertTrue(p.isLate)
    }

    @Test fun latePeriodStates() {
        // Day before expected: still luteal, not late.
        val before = CycleMath.predict(lmp, 28, 5, 14, lmp.plusDays(27))
        assertEquals(CyclePhase.LUTEAL, before.phase)
        assertEquals(0, before.daysLate)
        assertEquals(1, before.daysUntilNextPeriod)
        // Expected day: due state, 0 days late.
        val due = CycleMath.predict(lmp, 28, 5, 14, lmp.plusDays(28))
        assertEquals(CyclePhase.LATE, due.phase)
        assertEquals(0, due.daysLate)
        assertTrue(due.isExpectedToday)
        assertTrue(due.isDueOrLate)
        // 3 days past: late, conception estimate drops away.
        val late = CycleMath.predict(lmp, 28, 5, 14, lmp.plusDays(31))
        assertEquals(CyclePhase.LATE, late.phase)
        assertEquals(3, late.daysLate)
        assertEquals(32, late.cycleDay)
        assertEquals(0, late.conceptionLevel)
        // Logging the new start resets to a normal period phase.
        val restarted = CycleMath.predict(lmp.plusDays(31), 28, 5, 14, lmp.plusDays(32))
        assertEquals(CyclePhase.PERIOD, restarted.phase)
        assertEquals(0, restarted.daysLate)
        assertEquals(2, restarted.cycleDay)
    }

    @Test fun predictionRangeFromHistory() {
        val today = lmp.plusDays(10)
        // No history: early estimate, wide window, low confidence, basis 0.
        val early = CycleMath.predict(lmp, 28, 5, 14, today)
        assertEquals(0, early.basisCycleCount)
        assertEquals(PredictionConfidence.LOW, early.confidence)
        assertEquals(lmp.plusDays(25), early.earliestNextPeriod)
        assertEquals(lmp.plusDays(28), early.mostLikelyNextPeriod)
        assertEquals(lmp.plusDays(31), early.latestNextPeriod)

        // Regular history narrows the window around the most-likely day.
        val regular = CycleMath.predict(lmp, 28, 5, 14, today,
            historyLengths = listOf(27, 28, 29, 28, 28, 27))
        assertEquals(6, regular.basisCycleCount)
        assertEquals(0, regular.excludedCycleCount)
        assertEquals(27, regular.typicalCycleMinDays)
        assertEquals(29, regular.typicalCycleMaxDays)
        assertEquals(lmp.plusDays(27), regular.earliestNextPeriod)
        assertEquals(lmp.plusDays(29), regular.latestNextPeriod)
        assertEquals(PredictionConfidence.HIGH, regular.confidence)

        // Irregular history widens the window instead of being dropped.
        val irregular = CycleMath.predict(lmp, 28, 5, 14, today,
            historyLengths = listOf(24, 33, 26, 35, 28))
        val regularWidth = regular.latestNextPeriod.toEpochDay() - regular.earliestNextPeriod.toEpochDay()
        val irregularWidth = irregular.latestNextPeriod.toEpochDay() - irregular.earliestNextPeriod.toEpochDay()
        assertTrue(irregularWidth > regularWidth)
        assertEquals(PredictionConfidence.LOW, irregular.confidence)

        // A set-aside outlier is counted and widens the window.
        val withOutlier = CycleMath.predict(lmp, 28, 5, 14, today,
            historyLengths = listOf(27, 28, 29, 28, 45))
        assertEquals(1, withOutlier.excludedCycleCount)
        assertEquals(4, withOutlier.basisCycleCount)
        assertTrue(withOutlier.latestNextPeriod.isAfter(lmp.plusDays(29)))
        assertTrue(withOutlier.earliestNextPeriod.isBefore(lmp.plusDays(27)))
    }

    @Test fun smartCycleExplainsExclusions() {
        val r = CycleMath.smartCycle(listOf(28, 29, 27, 28, 45))
        assertEquals(28, r.lengthDays)
        assertEquals(4, r.usedCount)
        assertEquals(1, r.excludedCount)
        assertEquals(27, r.usedMinDays)
        assertEquals(29, r.usedMaxDays)
        assertTrue(r.irregular)
        val none = CycleMath.smartCycle(listOf(10, 90), fallback = 30)
        assertEquals(30, none.lengthDays)
        assertEquals(0, none.usedCount)
        assertEquals(2, none.excludedCount)
    }

    @Test fun ttcTwoWeekWait() {
        // Ovulation at lmp+14 (28-day cycle, luteal 14).
        val before = CycleMath.predict(lmp, 28, 5, 14, lmp.plusDays(10))
        assertNull(before.daysSinceOvulation)
        val ovDay = CycleMath.predict(lmp, 28, 5, 14, lmp.plusDays(14))
        assertEquals(CyclePhase.OVULATION, ovDay.phase)
        assertEquals(0, ovDay.daysSinceOvulation)
        val tww = CycleMath.predict(lmp, 28, 5, 14, lmp.plusDays(21))
        assertEquals(CyclePhase.LUTEAL, tww.phase)
        assertEquals(7, tww.daysSinceOvulation)
        // Fertile hero data: window spans ovulation -5..+1.
        assertEquals(lmp.plusDays(9), tww.fertileStart)
        assertEquals(lmp.plusDays(15), tww.fertileEnd)
    }

    @Test fun weirdInputsNeverCrash() {
        // Corrupt settings degrade to coerced values, not exceptions.
        val p = CycleMath.predict(lmp, cycleLengthDays = 0, periodLengthDays = -3,
            lutealLengthDays = 999, today = lmp.plusDays(5),
            historyLengths = listOf(-1, 0, 10_000))
        assertEquals(15, p.cycleLengthUsed)
        assertEquals(0, p.basisCycleCount)
        val future = CycleMath.predict(lmp.plusDays(10), 28, 5, 14, lmp)
        assertEquals(1, future.cycleDay)
        assertEquals(0, future.daysLate)
        assertNull(CycleMath.classifyDay(lmp.minusDays(100_000), lmp))
    }

    @Test fun customLutealShiftsOvulation() {
        val p = CycleMath.predict(lmp, 30, 5, 12, LocalDate.of(2026, 12, 10))
        assertEquals(LocalDate.of(2026, 12, 31), p.nextPeriodStart)
        assertEquals(LocalDate.of(2026, 12, 19), p.ovulationDay)
    }

    @Test fun smartCycleExcludesIrregular() {
        assertEquals(28, CycleMath.smartCycleLength(listOf(28, 29, 27, 28, 45)))
        assertEquals(28, CycleMath.smartCycleLength(emptyList()))
        assertEquals(30, CycleMath.smartCycleLength(listOf(30, 31, 29)))
        assertEquals(28, CycleMath.smartCycleLength(listOf(10, 90))) // all implausible -> fallback
        assertEquals(5, CycleMath.smartPeriodLength(listOf(5, 6, 4, 5)))
    }

    @Test fun classifyDayMarkers() {
        assertEquals(CyclePhase.PERIOD, CycleMath.classifyDay(LocalDate.of(2026, 12, 2), lmp))
        assertEquals(CyclePhase.OVULATION, CycleMath.classifyDay(LocalDate.of(2026, 12, 15), lmp))
        assertEquals(CyclePhase.FERTILE, CycleMath.classifyDay(LocalDate.of(2026, 12, 12), lmp))
        assertNull(CycleMath.classifyDay(LocalDate.of(2026, 12, 24), lmp))
        // Predicted next cycle period days are marked too.
        assertEquals(CyclePhase.PERIOD, CycleMath.classifyDay(LocalDate.of(2026, 12, 30), lmp))
    }

    @Test fun pregnancyFromLmp() {
        val due = PregnancyMath.dueDateFromLmp(LocalDate.of(2026, 1, 1))
        assertEquals(LocalDate.of(2026, 10, 8), due)
        val age = PregnancyMath.gestationalAge(due, LocalDate.of(2026, 1, 1).plusDays(140))
        assertEquals(20, age.weeks); assertEquals(0, age.days); assertEquals(2, age.trimester)
        assertEquals(140, age.daysUntilDue)
    }

    @Test fun pregnancyFromWeeksRoundTrip() {
        val today = LocalDate.of(2026, 12, 26)
        val due = PregnancyMath.dueDateFromWeeksPregnant(24, 3, today)
        val age = PregnancyMath.gestationalAge(due, today)
        assertEquals(24, age.weeks); assertEquals(3, age.days); assertEquals(2, age.trimester)
        assertEquals(1, PregnancyMath.gestationalAge(due, today.minusDays(120)).trimester)
        assertEquals(3, PregnancyMath.gestationalAge(due, today.plusDays(60)).trimester)
        assertTrue(PregnancyMath.sizeComparison(24).isNotBlank())
    }

    @Test fun bmiAndGainBands() {
        val bmi = BmiMath.bmi(60.0, 165.0)
        assertEquals(22.04, bmi, 0.01)
        assertEquals(BmiCategory.HEALTHY, BmiMath.category(bmi))
        assertEquals(11.5..16.0, BmiMath.totalGainBandKg(bmi))
        assertEquals(BmiCategory.UNDERWEIGHT, BmiMath.category(17.0))
        assertEquals(BmiCategory.OBESE, BmiMath.category(32.0))
        val at40 = BmiMath.expectedGainBandAtWeekKg(bmi, 40)
        assertEquals(11.5, at40.start, 0.01); assertEquals(16.0, at40.endInclusive, 0.01)
        val at13 = BmiMath.expectedGainBandAtWeekKg(bmi, 13)
        assertTrue(at13.endInclusive < 2.0)
        val at20 = BmiMath.expectedGainBandAtWeekKg(bmi, 20)
        assertTrue(at20.start > at13.start && at20.endInclusive < at40.endInclusive)
    }
}
