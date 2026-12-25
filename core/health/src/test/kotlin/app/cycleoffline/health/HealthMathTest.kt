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

    @Test fun rollsForwardAcrossCycles() {
        // 70 days after LMP with 28-day cycles: current cycle started day 56.
        val p = CycleMath.predict(lmp, 28, 5, 14, lmp.plusDays(70))
        assertEquals(15, p.cycleDay)
        assertEquals(lmp.plusDays(84), p.nextPeriodStart)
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
