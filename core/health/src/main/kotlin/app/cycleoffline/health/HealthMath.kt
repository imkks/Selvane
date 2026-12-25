package app.cycleoffline.health

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CyclePhase { PERIOD, FOLLICULAR, FERTILE, OVULATION, LUTEAL, LATE }

/** How much history backs a prediction. Shown to the user, never hidden. */
enum class PredictionConfidence { LOW, MEDIUM, HIGH }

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
    /** Whole days past the expected period start. 0 on/before the expected day. */
    val daysLate: Int = 0,
    /** Prediction window for the next period: earliest / most likely / latest. */
    val earliestNextPeriod: LocalDate = nextPeriodStart,
    val mostLikelyNextPeriod: LocalDate = nextPeriodStart,
    val latestNextPeriod: LocalDate = nextPeriodStart,
    /** Completed cycles the estimate is based on (0 = setting/default only). */
    val basisCycleCount: Int = 0,
    val confidence: PredictionConfidence = PredictionConfidence.LOW,
    /** Typical (used) cycle-length range from history, null when no history. */
    val typicalCycleMinDays: Int? = null,
    val typicalCycleMaxDays: Int? = null,
    /** History cycles set aside by smart-calculate (implausible or far from median). */
    val excludedCycleCount: Int = 0,
    /** Actual start of the current cycle (the last logged period start). */
    val cycleStart: LocalDate = nextPeriodStart,
    /** Cycle length used for this prediction, after any smart-calculate. */
    val cycleLengthUsed: Int = 0,
    /** Days since estimated ovulation (0 = ovulation day), null before it. TTC two-week-wait. */
    val daysSinceOvulation: Int? = null,
) {
    val isLate: Boolean get() = daysLate > 0
    val isExpectedToday: Boolean get() = daysUntilNextPeriod == 0L
    val isDueOrLate: Boolean get() = phase == CyclePhase.LATE
}

/**
 * Breakdown of a smart-calculate so the UI can explain itself instead of
 * silently dropping irregular cycles: what was used, what was set aside.
 */
data class SmartCycleResult(
    val lengthDays: Int,
    val usedCount: Int,
    val excludedCount: Int,
    val usedMinDays: Int?,
    val usedMaxDays: Int?,
) {
    val irregular: Boolean get() = excludedCount > 0 ||
        (usedMinDays != null && usedMaxDays != null && usedMaxDays - usedMinDays >= 7)
}

object CycleMath {
    const val DEFAULT_LUTEAL_DAYS = 14

    /**
     * Predict from the last *actual* period start.
     *
     * Trust rule (Wave 1): never roll forward past an unconfirmed predicted
     * start. If today is on/past the expected start and no new period has
     * been logged, the phase is [CyclePhase.LATE] with [CyclePrediction.daysLate]
     * counting up — a late period is a real state, not a silently restarted
     * cycle. Inputs are coerced, not required: weird settings must render a
     * usable screen, never crash.
     *
     * [historyLengths] are completed cycle lengths (most recent last). When
     * present they set the prediction window and confidence: regular history
     * narrows the window, irregular history (including cycles smart-calculate
     * sets aside) widens it, and the basis/exclusion counts are returned so
     * the UI can say why.
     */
    fun predict(
        lastPeriodStart: LocalDate,
        cycleLengthDays: Int = 28,
        periodLengthDays: Int = 5,
        lutealLengthDays: Int = DEFAULT_LUTEAL_DAYS,
        today: LocalDate = LocalDate.now(),
        historyLengths: List<Int> = emptyList(),
    ): CyclePrediction {
        val cycleLength = cycleLengthDays.coerceIn(15, 60)
        val periodLength = periodLengthDays.coerceIn(1, 15)
        val lutealLength = lutealLengthDays.coerceIn(7, 21)

        val start = lastPeriodStart
        val nextPeriod = start.plusDays(cycleLength.toLong())
        val ovulation = nextPeriod.minusDays(lutealLength.toLong())
        val fertileStart = ovulation.minusDays(5)
        val fertileEnd = ovulation.plusDays(1)
        val cycleDay = (ChronoUnit.DAYS.between(start, today) + 1).toInt().coerceAtLeast(1)
        val daysLate = ChronoUnit.DAYS.between(nextPeriod, today).toInt().coerceAtLeast(0)

        val phase = when {
            // Logged start in the future (clock change / mis-tap): stay calm, day 1.
            today.isBefore(start) -> CyclePhase.FOLLICULAR
            // Expected today or past it with no new start logged: due/late.
            !today.isBefore(nextPeriod) -> CyclePhase.LATE
            today.isBefore(start.plusDays(periodLength.toLong())) -> CyclePhase.PERIOD
            today == ovulation -> CyclePhase.OVULATION
            !today.isBefore(fertileStart) && !today.isAfter(fertileEnd) -> CyclePhase.FERTILE
            today.isBefore(fertileStart) -> CyclePhase.FOLLICULAR
            else -> CyclePhase.LUTEAL
        }
        val conception = when {
            phase == CyclePhase.LATE -> 0
            today == ovulation || today == ovulation.minusDays(1) -> 3
            !today.isBefore(fertileStart) && !today.isAfter(fertileEnd) -> 2
            abs(ChronoUnit.DAYS.between(today, fertileStart)) <= 2 ||
                abs(ChronoUnit.DAYS.between(today, fertileEnd)) <= 2 -> 1
            else -> 0
        }

        // ---- Prediction window + confidence from history ----
        val smart = smartCycle(historyLengths, cycleLength)
        val basis = smart.usedCount
        var earliest: LocalDate
        var latest: LocalDate
        if (basis >= 2 && smart.usedMinDays != null && smart.usedMaxDays != null) {
            earliest = start.plusDays(smart.usedMinDays.toLong())
            latest = start.plusDays(smart.usedMaxDays.toLong())
            // Cycles set aside as irregular still say something: widen, don't hide.
            if (smart.excludedCount > 0) {
                val widen = minOf(3, smart.excludedCount + 1).toLong()
                earliest = earliest.minusDays(widen)
                latest = latest.plusDays(widen)
            }
        } else {
            // 0–1 completed cycles: an early estimate, honestly wide.
            earliest = nextPeriod.minusDays(3)
            latest = nextPeriod.plusDays(3)
        }
        // The window always contains the most-likely day, with at least ±1:
        // a single exact date is certainty theatre even with regular history.
        if (earliest.isAfter(nextPeriod.minusDays(1))) earliest = nextPeriod.minusDays(1)
        if (latest.isBefore(nextPeriod.plusDays(1))) latest = nextPeriod.plusDays(1)

        val spread = if (smart.usedMinDays != null && smart.usedMaxDays != null)
            smart.usedMaxDays - smart.usedMinDays else Int.MAX_VALUE
        val confidence = when {
            basis >= 6 && smart.excludedCount == 0 && spread <= 4 -> PredictionConfidence.HIGH
            basis >= 3 && spread <= 8 -> PredictionConfidence.MEDIUM
            else -> PredictionConfidence.LOW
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
            daysLate = daysLate,
            earliestNextPeriod = earliest,
            mostLikelyNextPeriod = nextPeriod,
            latestNextPeriod = latest,
            basisCycleCount = basis,
            confidence = confidence,
            typicalCycleMinDays = smart.usedMinDays,
            typicalCycleMaxDays = smart.usedMaxDays,
            excludedCycleCount = smart.excludedCount,
            cycleStart = start,
            cycleLengthUsed = cycleLength,
            daysSinceOvulation = ChronoUnit.DAYS.between(ovulation, today)
                .toInt().takeIf { it >= 0 && !today.isBefore(start) },
        )
    }

    /**
     * Smart-calculate with its working shown. Lengths outside 21..45 are set
     * aside (likely a logging gap or a very irregular cycle); then lengths
     * deviating more than 7 days from the median are set aside (if that would
     * empty the set, the plausible set is kept). Set-aside cycles are counted
     * in [SmartCycleResult.excludedCount] so the UI can explain and widen.
     */
    fun smartCycle(history: List<Int>, fallback: Int = 28): SmartCycleResult {
        val recent = history.takeLast(12)
        val plausible = recent.filter { it in 21..45 }
        if (plausible.isEmpty()) {
            return SmartCycleResult(
                lengthDays = fallback.coerceIn(15, 60),
                usedCount = 0,
                excludedCount = recent.size,
                usedMinDays = null,
                usedMaxDays = null,
            )
        }
        val sorted = plausible.sorted()
        val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2].toDouble()
            else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0
        val regular = plausible.filter { abs(it - median) <= 7 }
        val used = regular.ifEmpty { plausible }
        return SmartCycleResult(
            lengthDays = used.average().roundToInt(),
            usedCount = used.size,
            excludedCount = recent.size - used.size,
            usedMinDays = used.minOrNull(),
            usedMaxDays = used.maxOrNull(),
        )
    }

    /** Smart-calculate: average of recent cycle lengths, excluding irregular outliers. */
    fun smartCycleLength(history: List<Int>, fallback: Int = 28): Int =
        smartCycle(history, fallback).lengthDays

    fun smartPeriodLength(history: List<Int>, fallback: Int = 5): Int {
        val plausible = history.filter { it in 2..10 }.takeLast(12)
        if (plausible.isEmpty()) return fallback
        return plausible.average().roundToInt()
    }

    /**
     * Day classification for calendar markers. Unlike [predict], this is a
     * projection across months, so it walks predicted cycles forward/back —
     * callers must render projected (unconfirmed) period days differently
     * from logged ones. A day on/past the expected start of the *current*
     * cycle with no logged start is the caller's late state, via [predict].
     */
    fun classifyDay(
        day: LocalDate,
        lastPeriodStart: LocalDate,
        cycleLengthDays: Int = 28,
        periodLengthDays: Int = 5,
        lutealLengthDays: Int = DEFAULT_LUTEAL_DAYS,
    ): CyclePhase? {
        val cycleLength = cycleLengthDays.coerceIn(15, 60)
        val periodLength = periodLengthDays.coerceIn(1, 15)
        val lutealLength = lutealLengthDays.coerceIn(7, 21)
        // Find the cycle start at or before [day] (predicted starts included).
        var start = lastPeriodStart
        if (day.isBefore(start)) {
            // Walk backwards for past months (bounded: absurd dates degrade to null).
            var guard = 0
            while (day.isBefore(start) && guard++ < 240) start = start.minusDays(cycleLength.toLong())
            if (day.isBefore(start)) return null
        } else {
            var guard = 0
            while (!day.isBefore(start.plusDays(cycleLength.toLong())) && guard++ < 240) {
                start = start.plusDays(cycleLength.toLong())
            }
        }
        val nextPeriod = start.plusDays(cycleLength.toLong())
        val ovulation = nextPeriod.minusDays(lutealLength.toLong())
        return when {
            !day.isBefore(start) && day.isBefore(start.plusDays(periodLength.toLong())) -> CyclePhase.PERIOD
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
