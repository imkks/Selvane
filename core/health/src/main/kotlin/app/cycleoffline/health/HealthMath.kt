package app.cycleoffline.health

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CyclePhase { PERIOD, FOLLICULAR, FERTILE, OVULATION, LUTEAL, LATE }

data class CyclePrediction(
    val cycleDay: Int,
    val nextPeriodStart: LocalDate,
    val daysUntilNextPeriod: Long,
    val ovulationDay: LocalDate,
    val fertileStart: LocalDate,
    val fertileEnd: LocalDate,
    val phase: CyclePhase,
    /** Qualitative 0..3 (low, medium, high, peak). Estimate only, not contraception. */
    val conceptionLevel: Int,
)

object CycleMath {
    const val DEFAULT_LUTEAL_DAYS = 14

    fun predict(
        lastPeriodStart: LocalDate,
        cycleLengthDays: Int = 28,
        periodLengthDays: Int = 5,
        lutealLengthDays: Int = DEFAULT_LUTEAL_DAYS,
        today: LocalDate = LocalDate.now(),
    ): CyclePrediction {
        require(cycleLengthDays in 15..60) { "cycleLengthDays out of range" }
        require(periodLengthDays in 1..15) { "periodLengthDays out of range" }
        require(lutealLengthDays in 7..21) { "lutealLengthDays out of range" }

        // Roll forward whole cycles so predictions always describe the current/upcoming cycle,
        // while cycleDay stays anchored to the most recent (actual or predicted) start.
        var start = lastPeriodStart
        while (!today.isBefore(start.plusDays(cycleLengthDays.toLong()))) {
            start = start.plusDays(cycleLengthDays.toLong())
        }
        val nextPeriod = start.plusDays(cycleLengthDays.toLong())
        val ovulation = nextPeriod.minusDays(lutealLengthDays.toLong())
        val fertileStart = ovulation.minusDays(5)
        val fertileEnd = ovulation.plusDays(1)
        val cycleDay = (ChronoUnit.DAYS.between(start, today) + 1).toInt().coerceAtLeast(1)

        val phase = when {
            today.isBefore(start.plusDays(periodLengthDays.toLong())) -> CyclePhase.PERIOD
            today == ovulation -> CyclePhase.OVULATION
            !today.isBefore(fertileStart) && !today.isAfter(fertileEnd) -> CyclePhase.FERTILE
            today.isBefore(fertileStart) -> CyclePhase.FOLLICULAR
            !today.isBefore(nextPeriod) -> CyclePhase.LATE
            else -> CyclePhase.LUTEAL
        }
        val conception = when {
            today == ovulation || today == ovulation.minusDays(1) -> 3
            !today.isBefore(fertileStart) && !today.isAfter(fertileEnd) -> 2
            abs(ChronoUnit.DAYS.between(today, fertileStart)) <= 2 ||
                abs(ChronoUnit.DAYS.between(today, fertileEnd)) <= 2 -> 1
            else -> 0
        }
        return CyclePrediction(
            cycleDay = cycleDay,
            nextPeriodStart = nextPeriod,
            daysUntilNextPeriod = ChronoUnit.DAYS.between(today, nextPeriod),
            ovulationDay = ovulation,
            fertileStart = fertileStart,
            fertileEnd = fertileEnd,
            phase = phase,
            conceptionLevel = conception,
        )
    }

    /**
     * Smart-calculate: average of recent cycle lengths, excluding irregular outliers.
     * Lengths outside 21..45 are dropped; then lengths deviating more than 7 days
     * from the median are dropped (if that would empty the set, the median set is kept).
     */
    fun smartCycleLength(history: List<Int>, fallback: Int = 28): Int {
        val plausible = history.filter { it in 21..45 }.takeLast(12)
        if (plausible.isEmpty()) return fallback
        val sorted = plausible.sorted()
        val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2].toDouble()
            else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        val regular = plausible.filter { abs(it - median) <= 7 }
        val used = regular.ifEmpty { plausible }
        return used.average().roundToInt()
    }

    fun smartPeriodLength(history: List<Int>, fallback: Int = 5): Int {
        val plausible = history.filter { it in 2..10 }.takeLast(12)
        if (plausible.isEmpty()) return fallback
        return plausible.average().roundToInt()
    }

    /** Day classification for calendar markers. */
    fun classifyDay(
        day: LocalDate,
        lastPeriodStart: LocalDate,
        cycleLengthDays: Int = 28,
        periodLengthDays: Int = 5,
        lutealLengthDays: Int = DEFAULT_LUTEAL_DAYS,
    ): CyclePhase? {
        // Find the cycle start at or before [day] (predicted starts included).
        var start = lastPeriodStart
        if (day.isBefore(start)) {
            // Walk backwards for past months.
            while (day.isBefore(start)) start = start.minusDays(cycleLengthDays.toLong())
        } else {
            while (!day.isBefore(start.plusDays(cycleLengthDays.toLong()))) {
                start = start.plusDays(cycleLengthDays.toLong())
            }
        }
        val nextPeriod = start.plusDays(cycleLengthDays.toLong())
        val ovulation = nextPeriod.minusDays(lutealLengthDays.toLong())
        return when {
            !day.isBefore(start) && day.isBefore(start.plusDays(periodLengthDays.toLong())) -> CyclePhase.PERIOD
            day == ovulation -> CyclePhase.OVULATION
            !day.isBefore(ovulation.minusDays(5)) && !day.isAfter(ovulation.plusDays(1)) -> CyclePhase.FERTILE
            else -> null
        }
    }
}

data class GestationalAge(val weeks: Int, val days: Int, val trimester: Int, val daysUntilDue: Long) {
    val totalDays: Int get() = weeks * 7 + days
}

object PregnancyMath {
    const val FULL_TERM_DAYS = 280

    fun dueDateFromLmp(lmp: LocalDate): LocalDate = lmp.plusDays(FULL_TERM_DAYS.toLong())

    fun dueDateFromWeeksPregnant(weeks: Int, days: Int = 0, today: LocalDate = LocalDate.now()): LocalDate {
        require(weeks in 0..45 && days in 0..6) { "gestational age out of range" }
        return today.plusDays((FULL_TERM_DAYS - (weeks * 7 + days)).toLong())
    }

    fun gestationalAge(dueDate: LocalDate, today: LocalDate = LocalDate.now()): GestationalAge {
        val daysUntilDue = ChronoUnit.DAYS.between(today, dueDate)
        val elapsed = (FULL_TERM_DAYS - daysUntilDue).coerceIn(0, 320)
        val weeks = (elapsed / 7).toInt()
        val days = (elapsed % 7).toInt()
        val trimester = when {
            weeks < 14 -> 1
            weeks < 28 -> 2
            else -> 3
        }
        return GestationalAge(weeks, days, trimester, daysUntilDue)
    }

    /** Original, generic size comparisons by completed week. */
    fun sizeComparison(week: Int): String = when (week) {
        in 0..4 -> "a poppy seed"
        in 5..6 -> "a lentil"
        in 7..8 -> "a raspberry"
        in 9..10 -> "a strawberry"
        in 11..12 -> "a lime"
        in 13..14 -> "a lemon"
        in 15..16 -> "an avocado"
        in 17..18 -> "a bell pepper"
        in 19..20 -> "a mango"
        in 21..22 -> "a papaya"
        in 23..24 -> "a grapefruit"
        in 25..26 -> "a cauliflower"
        in 27..28 -> "an aubergine"
        in 29..30 -> "a cabbage"
        in 31..32 -> "a coconut"
        in 33..34 -> "a pineapple"
        in 35..36 -> "a melon"
        in 37..38 -> "a small pumpkin"
        else -> "a watermelon"
    }
}

enum class BmiCategory { UNDERWEIGHT, HEALTHY, OVERWEIGHT, OBESE }

object BmiMath {
    fun bmi(weightKg: Double, heightCm: Double): Double {
        require(weightKg > 0 && heightCm > 0) { "weight/height must be positive" }
        val m = heightCm / 100.0
        return weightKg / (m * m)
    }

    fun category(bmi: Double): BmiCategory = when {
        bmi < 18.5 -> BmiCategory.UNDERWEIGHT
        bmi < 25.0 -> BmiCategory.HEALTHY
        bmi < 30.0 -> BmiCategory.OVERWEIGHT
        else -> BmiCategory.OBESE
    }

    /** Total recommended pregnancy weight-gain range in kg (singleton, IOM-style bands). */
    fun totalGainBandKg(bmi: Double): ClosedFloatingPointRange<Double> = when (category(bmi)) {
        BmiCategory.UNDERWEIGHT -> 12.5..18.0
        BmiCategory.HEALTHY -> 11.5..16.0
        BmiCategory.OVERWEIGHT -> 7.0..11.5
        BmiCategory.OBESE -> 5.0..9.0
    }

    /** Expected gain band at a given gestational week: ~1.5kg in trimester 1, then linear. */
    fun expectedGainBandAtWeekKg(bmi: Double, week: Int): ClosedFloatingPointRange<Double> {
        val total = totalGainBandKg(bmi)
        val w = week.coerceIn(0, 42)
        val fraction = if (w <= 13) (w / 13.0) * 0.1 else 0.1 + ((w - 13) / 27.0) * 0.9
        val f = fraction.coerceIn(0.0, 1.0)
        return (total.start * f)..(total.endInclusive * f)
    }
}
