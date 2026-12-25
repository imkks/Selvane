package app.cycleoffline.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * "Your body said" — pure pattern engine (UX Wave 2, Stream C).
 *
 * No Android dependencies: inputs are plain values adapted from Room entities
 * by the mappers at the bottom of this file, so every rule is unit-testable
 * on the JVM (PatternsTest).
 *
 * Honesty rules (hard):
 *  - No correlation-style claim (symptom-by-phase, sleep↔mood, phase averages)
 *    below sample thresholds: at least [MIN_GROUP_N] logged days in *each*
 *    compared group AND at least [MIN_CYCLES] distinct cycles behind the logs.
 *  - Below threshold the engine returns an explicit cold-start state with
 *    progress ("Log 3 more evenings and Selvane can start noticing…"),
 *    never a dressed-up guess.
 *  - Every insight carries its sample size; the UI always shows it.
 *  - Descriptive facts (most-logged symptom, last-cycle recap, prediction
 *    basis) are labelled with their counts and never phrased as correlations.
 *  - Nothing here is a medical claim; copy stays at "showed up / tended to".
 */

enum class PatternPhase(val label: String) {
    PERIOD("period"), FOLLICULAR("follicular"), FERTILE("fertile window"),
    OVULATION("ovulation"), LUTEAL("luteal"),
}

/** One logged evening, sanitised. [sleepHours] null = not logged (never invented). */
data class DayLog(
    val dateEpochDay: Long,
    val symptoms: Set<String> = emptySet(),
    val waterGlasses: Int = 0,
    val sleepHours: Float? = null,
)

/** One cycle start. [cycleLengthDays] is filled once the next cycle starts. */
data class CycleSpan(
    val startEpochDay: Long,
    val periodDays: Int = 5,
    val cycleLengthDays: Int? = null,
)

enum class InsightKind {
    SYMPTOM_PHASE, SLEEP_MOOD, PHASE_AVERAGES, MOST_LOGGED, CYCLE_RECAP, PREDICTION_LEARNING,
}

data class PatternInsight(
    val kind: InsightKind,
    val headline: String,
    val detail: String,
    /** Evenings/days behind this statement — always shown in the UI. */
    val sampleSize: Int,
    /** Human evidence line, e.g. "6 of 8 logged period days · n=28 evenings". */
    val evidence: String,
)

data class ColdStart(
    val message: String,
    val loggedEvenings: Int,
    val targetEvenings: Int,
    val cyclesWithLogs: Int,
    val targetCycles: Int,
) {
    /** 0f..1f for the progress moons. */
    val progress: Float
        get() = maxOf(
            loggedEvenings.toFloat() / targetEvenings,
            cyclesWithLogs.toFloat() / targetCycles,
        ).coerceIn(0f, 1f)
}

data class SymptomCount(val name: String, val count: Int, val ofEvenings: Int)

data class PhaseAverage(
    val phase: PatternPhase,
    val sleepAvgHours: Double?,
    val sleepN: Int,
    val waterAvgGlasses: Double?,
    val waterN: Int,
)

data class CycleRecap(
    val lengthDays: Int,
    val startEpochDay: Long,
    val loggedDays: Int,
    val symptomEntries: Int,
    val distinctSymptoms: Int,
    val topSymptom: String?,
    val topSymptomCount: Int,
    /** Null unless at least 3 nights were logged in that cycle. */
    val sleepAvgHours: Double?,
    val sleepN: Int,
    /** Length minus the average of earlier completed cycles; null if none. */
    val vsEarlierAverageDays: Double?,
    val earlierCycles: Int,
) {
    fun line(): String {
        val parts = mutableListOf("Last cycle ran $lengthDays days")
        vsEarlierAverageDays?.let { d ->
            parts += when {
                abs(d) < 0.5 -> "right at your usual"
                d > 0 -> "${fmt1(d)} days longer than your earlier average"
                else -> "${fmt1(-d)} days shorter than your earlier average"
            }
        }
        if (loggedDays > 0) parts += "$symptomEntries symptom${if (symptomEntries == 1) "" else "s"} logged"
        topSymptom?.let { parts += "$it most often ($topSymptomCount×)" }
        sleepAvgHours?.let { parts += "sleep averaged ${fmt1(it)}h over $sleepN nights" }
        return parts.joinToString(" · ") + "."
    }
}

data class PredictionNote(
    val text: String,
    val basedOnCycles: Int,
    val rangeMinDays: Int?,
    val rangeMaxDays: Int?,
    val typicalDays: Int?,
)

data class ForgivingStreak(
    /** Evenings in the current run; single rest days bridge, never zero it. */
    val currentEvenings: Int,
    val restDaysBridged: Int,
    val loggedLast14Days: Int,
    val lastLoggedEpochDay: Long?,
    val message: String,
)

data class PatternReport(
    /** Ordered strongest-first; UI shows 1–3, expansion shows the rest. */
    val insights: List<PatternInsight>,
    /** Non-null until at least one correlation insight clears its thresholds. */
    val coldStart: ColdStart?,
    val streak: ForgivingStreak,
    val recap: CycleRecap?,
    val predictionNote: PredictionNote,
    val mostLogged: List<SymptomCount>,
    val phaseAverages: List<PhaseAverage>,
    val loggedEvenings: Int,
    val completedCycles: Int,
)

object PatternEngine {
    /** Minimum logged days in each compared group before any correlation claim. */
    const val MIN_GROUP_N = 5
    /** Minimum distinct cycles behind the logs before any phase claim. */
    const val MIN_CYCLES = 3
    /** Evenings targeted by the cold-start progress moons. */
    const val COLD_START_EVENINGS = 10

    private val POSITIVE = setOf("Calm", "Happy", "Good energy")
    private val LOW = setOf("Low", "Anxious", "Irritable", "Sensitive", "Fatigue")
    private val MOOD_OR_ENERGY = POSITIVE + LOW

    // ------------------------------------------------------------------ API

    fun analyze(
        logs: List<DayLog>,
        cycles: List<CycleSpan>,
        today: LocalDate,
        fallbackCycleLength: Int = 28,
        fallbackPeriodLength: Int = 5,
        lutealLength: Int = 14,
    ): PatternReport {
        val cleanLogs = sanitiseLogs(logs, today)
        val spans = sanitiseCycles(cycles)
        val lengths = completedCycleLengths(spans)

        // Phase for every logged day that falls inside a known cycle.
        val phased: List<Pair<DayLog, PatternPhase>> = cleanLogs.mapNotNull { log ->
            phaseFor(
                LocalDate.ofEpochDay(log.dateEpochDay), spans,
                fallbackCycleLength, fallbackPeriodLength, lutealLength,
            )?.let { log to it }
        }
        val cyclesWithLogs = cleanLogs.mapNotNull { log ->
            cycleStartFor(LocalDate.ofEpochDay(log.dateEpochDay), spans)
        }.distinct().size

        val insights = mutableListOf<PatternInsight>()
        symptomByPhaseInsight(phased, cyclesWithLogs)?.let(insights::add)
        sleepMoodInsight(cleanLogs)?.let(insights::add)
        phaseAveragesInsight(phased, cyclesWithLogs)?.let(insights::add)

        val mostLogged = mostLogged(cleanLogs)
        mostLoggedInsight(mostLogged, cleanLogs.size)?.let(insights::add)

        val recap = cycleRecap(cleanLogs, spans, lengths)
        recap?.let {
            insights += PatternInsight(
                kind = InsightKind.CYCLE_RECAP,
                headline = "Your last cycle, in one line",
                detail = it.line(),
                sampleSize = it.loggedDays,
                evidence = "based on ${it.loggedDays} logged day${plural(it.loggedDays)} in that cycle",
            )
        }

        val predictionNote = predictionNote(lengths, fallbackCycleLength)
        if (lengths.size >= MIN_CYCLES) {
            insights += PatternInsight(
                kind = InsightKind.PREDICTION_LEARNING,
                headline = "Selvane is learning your rhythm",
                detail = predictionNote.text,
                sampleSize = lengths.size,
                evidence = "based on ${lengths.size} completed cycles",
            )
        }

        val hasCorrelation = insights.any {
            it.kind == InsightKind.SYMPTOM_PHASE ||
                it.kind == InsightKind.SLEEP_MOOD ||
                it.kind == InsightKind.PHASE_AVERAGES
        }
        val coldStart = if (hasCorrelation) null else coldStart(cleanLogs.size, cyclesWithLogs)

        return PatternReport(
            insights = insights,
            coldStart = coldStart,
            streak = forgivingStreak(cleanLogs.map { it.dateEpochDay }.toSet(), today),
            recap = recap,
            predictionNote = predictionNote,
            mostLogged = mostLogged,
            phaseAverages = phaseAverages(phased),
            loggedEvenings = cleanLogs.size,
            completedCycles = lengths.size,
        )
    }

    /**
     * Phase of [date] from the latest cycle start at or before it.
     * Ovulation cycle-day = cycleLength − luteal + 1 (matches CycleMath:
     * ovulation = nextPeriod − luteal). Returns null before the first known
     * start, or when the day is implausibly far into a cycle (> length + 14,
     * e.g. pregnancy / stale data) — such days never feed phase statistics.
     */
    fun phaseFor(
        date: LocalDate,
        cycles: List<CycleSpan>,
        fallbackCycleLength: Int = 28,
        fallbackPeriodLength: Int = 5,
        lutealLength: Int = 14,
    ): PatternPhase? {
        val spans = sanitiseCycles(cycles)
        val idx = spans.indexOfLast { it.startEpochDay <= date.toEpochDay() }
        if (idx < 0) return null
        val span = spans[idx]
        val cycleDay = (date.toEpochDay() - span.startEpochDay + 1).toInt()
        val length = cycleLengthOf(spans, idx, fallbackCycleLength)
        if (cycleDay > length + 14) return null
        val periodDays = span.periodDays.coerceIn(1, 15)
            .takeIf { it > 0 } ?: fallbackPeriodLength.coerceIn(1, 15)
        val ovulationDay = (length - lutealLength.coerceIn(7, 21) + 1).coerceAtLeast(periodDays + 1)
        return when {
            cycleDay <= periodDays -> PatternPhase.PERIOD
            cycleDay == ovulationDay -> PatternPhase.OVULATION
            cycleDay in (ovulationDay - 5)..(ovulationDay + 1) -> PatternPhase.FERTILE
            cycleDay < ovulationDay - 5 -> PatternPhase.FOLLICULAR
            else -> PatternPhase.LUTEAL // includes a few late days past `length`
        }
    }

    /** Completed cycle lengths, oldest first, from start-to-start gaps. */
    fun completedCycleLengths(cycles: List<CycleSpan>): List<Int> {
        val spans = sanitiseCycles(cycles)
        val fromGaps = spans.zipWithNext { a, b -> (b.startEpochDay - a.startEpochDay).toInt() }
        val lengths = if (fromGaps.isNotEmpty()) fromGaps
            else spans.mapNotNull { it.cycleLengthDays }
        return lengths.filter { it in 15..60 }
    }

    /**
     * Forgiving streak: walking back from the most recent log, a single
     * missed day is a rest day and bridges the run; two missed days in a
     * row end it. Today not yet logged never zeroes anything.
     */
    fun forgivingStreak(loggedEpochDays: Set<Long>, today: LocalDate): ForgivingStreak {
        val todayDay = today.toEpochDay()
        val days = loggedEpochDays.filter { it <= todayDay }.sortedDescending()
        val last14 = days.count { it > todayDay - 14 }
        if (days.isEmpty()) {
            return ForgivingStreak(0, 0, 0, null,
                "No streak to keep — tonight can be the first moon.")
        }
        val latest = days.first()
        if (todayDay - latest > 2) {
            val ago = todayDay - latest
            return ForgivingStreak(0, 0, last14, latest,
                "Your last check-in was $ago days ago. Picking it up tonight is " +
                    "enough — there is nothing to make up.")
        }
        var count = 1
        var rest = 0
        for (i in 1 until days.size) {
            val gap = days[i - 1] - days[i]
            if (gap > 2) break // two missed days in a row ends the run
            rest += (gap - 1).toInt()
            count++
        }
        val message = when {
            count == 1 -> "One evening logged. That is a beginning."
            rest > 0 -> "$count evenings in this run — rest days count kindly here."
            else -> "$count evenings in a row, gently kept."
        }
        return ForgivingStreak(count, rest, last14, latest, message)
    }

    /**
     * Tomorrow forecast line for the evening ritual. Range-aware (window from
     * completed-cycle spread once ≥3 cycles exist) and late-aware (never
     * rolls a missed period into a cheerful new cycle).
     */
    fun tomorrowForecast(
        phaseName: String,
        cycleDay: Int,
        daysUntilNextPeriod: Long,
        nextPeriodStart: LocalDate,
        completedLengths: List<Int>,
        today: LocalDate,
    ): String {
        val dateFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        val lengths = completedLengths.filter { it in 15..60 }
        val window: String? = if (lengths.size >= MIN_CYCLES) {
            val half = ((lengths.max() - lengths.min()) / 2).coerceAtLeast(1)
            val from = nextPeriodStart.minusDays(half.toLong()).format(dateFmt)
            val to = nextPeriodStart.plusDays(half.toLong()).format(dateFmt)
            "$from–$to (your last ${lengths.size} cycles ran " +
                "${lengths.min()}–${lengths.max()} days, so it is a window, not an appointment)"
        } else null

        return when {
            phaseName == "LATE" || daysUntilNextPeriod < 0 -> {
                val lateBy = abs(daysUntilNextPeriod)
                "Tomorrow is day ${cycleDay + 1} and your period is still on its way — " +
                    "expected ${nextPeriodStart.format(dateFmt)}" +
                    (if (lateBy > 0) ", $lateBy day${plural(lateBy.toInt())} ago" else "") +
                    ". Bodies vary. Log it when it arrives and Selvane will widen " +
                    "its window, not scold."
            }
            daysUntilNextPeriod == 0L ->
                "Your period is expected today; tomorrow may be day 1 of a new cycle. " +
                    "Keep the evening light and log flow if it arrives."
            daysUntilNextPeriod == 1L ->
                "Tomorrow your period is expected" +
                    (window?.let { " around $it" }
                        ?: " around ${nextPeriodStart.format(dateFmt)}") +
                    ". A heat pack and an early night are kind preparations."
            else -> {
                val phaseLine = when (phaseName) {
                    "PERIOD" -> "still in your period phase — plan gently"
                    "FOLLICULAR" -> "a building phase; energy often rises"
                    "FERTILE" -> "in the fertile window (an estimate, as always)"
                    "OVULATION" -> "just past estimated ovulation"
                    "LUTEAL" -> "in the luteal phase — a lighter evening may suit"
                    else -> "another day in your rhythm"
                }
                val periodLine = if (daysUntilNextPeriod <= 7) {
                    " Next period expected " +
                        (window ?: "around ${nextPeriodStart.format(dateFmt)}") + "."
                } else ""
                "Tomorrow is day ${cycleDay + 1}, $phaseLine.$periodLine"
            }
        }
    }

    // ------------------------------------------------------------- insights

    private fun symptomByPhaseInsight(
        phased: List<Pair<DayLog, PatternPhase>>,
        cyclesWithLogs: Int,
    ): PatternInsight? {
        if (cyclesWithLogs < MIN_CYCLES || phased.isEmpty()) return null
        val symptoms = phased.flatMap { it.first.symptoms }.groupingBy { it }.eachCount()
            .filterValues { it >= 3 }.keys
        var best: PatternInsight? = null
        var bestDiff = 0.0
        for (symptom in symptoms) {
            for (phase in PatternPhase.values()) {
                val inPhase = phased.filter { it.second == phase }
                val outside = phased.filter { it.second != phase }
                if (inPhase.size < MIN_GROUP_N || outside.size < MIN_GROUP_N) continue
                val inCount = inPhase.count { symptom in it.first.symptoms }
                val outCount = outside.count { symptom in it.first.symptoms }
                if (inCount < 3) continue
                val rateIn = inCount.toDouble() / inPhase.size
                val rateOut = outCount.toDouble() / outside.size
                val diff = rateIn - rateOut
                // Meaningful, not noise: common in-phase and clearly rarer outside.
                if (rateIn < 0.4 || diff < 0.3 || diff <= bestDiff) continue
                bestDiff = diff
                best = PatternInsight(
                    kind = InsightKind.SYMPTOM_PHASE,
                    headline = "$symptom showed up most in your ${phase.label} phase",
                    detail = "On $inCount of ${inPhase.size} logged ${phase.label} days " +
                        "(${pct(rateIn)}), versus $outCount of ${outside.size} other " +
                        "logged days (${pct(rateOut)}). Worth planning around, " +
                        "gently — this is your pattern, not a rule.",
                    sampleSize = phased.size,
                    evidence = "$inCount/${inPhase.size} ${phase.label} days · " +
                        "n=${phased.size} evenings across $cyclesWithLogs cycles",
                )
            }
        }
        return best
    }

    private fun sleepMoodInsight(logs: List<DayLog>): PatternInsight? {
        // Denominator = evenings where mood/energy was actually logged, so
        // "didn't log mood" never masquerades as "felt fine".
        val withSleepAndMood = logs.filter { log ->
            log.sleepHours != null && log.symptoms.any { it in MOOD_OR_ENERGY }
        }
        val rested = withSleepAndMood.filter { (it.sleepHours ?: 0f) >= 7f }
        val short = withSleepAndMood.filter { (it.sleepHours ?: 0f) < 7f }
        if (rested.size < MIN_GROUP_N || short.size < MIN_GROUP_N) return null

        fun rate(group: List<DayLog>, set: Set<String>) =
            group.count { log -> log.symptoms.any { it in set } }.toDouble() / group.size

        val positiveDiff = rate(rested, POSITIVE) - rate(short, POSITIVE)
        val lowDiff = rate(short, LOW) - rate(rested, LOW)
        val n = rested.size + short.size
        return when {
            positiveDiff >= 0.25 && positiveDiff >= lowDiff -> PatternInsight(
                kind = InsightKind.SLEEP_MOOD,
                headline = "Calmer days tended to follow longer sleep",
                detail = "After 7h+ nights, Calm, Happy or Good energy showed up on " +
                    "${pct(rate(rested, POSITIVE))} of evenings, versus " +
                    "${pct(rate(short, POSITIVE))} after shorter nights. " +
                    "Sleep looks like one of your levers.",
                sampleSize = n,
                evidence = "n=$n evenings (${rested.size} rested · ${short.size} shorter nights)",
            )
            lowDiff >= 0.25 -> PatternInsight(
                kind = InsightKind.SLEEP_MOOD,
                headline = "Shorter nights and heavier days travelled together",
                detail = "After nights under 7h, Low, Anxious, Irritable, Sensitive " +
                    "or Fatigue showed up on ${pct(rate(short, LOW))} of evenings, " +
                    "versus ${pct(rate(rested, LOW))} after 7h+ nights. " +
                    "Be extra gentle with yourself on those days.",
                sampleSize = n,
                evidence = "n=$n evenings (${short.size} shorter nights · ${rested.size} rested)",
            )
            else -> null
        }
    }

    private fun phaseAveragesInsight(
        phased: List<Pair<DayLog, PatternPhase>>,
        cyclesWithLogs: Int,
    ): PatternInsight? {
        if (cyclesWithLogs < MIN_CYCLES) return null
        val averages = phaseAverages(phased)

        val sleepPhases = averages.filter { it.sleepAvgHours != null && it.sleepN >= MIN_GROUP_N }
        val sleepInsight = if (sleepPhases.size >= 2) {
            val hi = sleepPhases.maxByOrNull { it.sleepAvgHours!! }!!
            val lo = sleepPhases.minByOrNull { it.sleepAvgHours!! }!!
            val diff = hi.sleepAvgHours!! - lo.sleepAvgHours!!
            if (diff >= 0.5) PatternInsight(
                kind = InsightKind.PHASE_AVERAGES,
                headline = "Sleep ran longest in your ${hi.phase.label} phase",
                detail = "Averaged ${fmt1(hi.sleepAvgHours)}h there versus " +
                    "${fmt1(lo.sleepAvgHours)}h in your ${lo.phase.label} phase — " +
                    "a ${fmt1(diff)}h swing across your cycle.",
                sampleSize = hi.sleepN + lo.sleepN,
                evidence = "n=${hi.sleepN + lo.sleepN} nights " +
                    "(${hi.sleepN} ${hi.phase.label} · ${lo.sleepN} ${lo.phase.label})",
            ) else null
        } else null
        if (sleepInsight != null) return sleepInsight

        val waterPhases = averages.filter { it.waterAvgGlasses != null && it.waterN >= MIN_GROUP_N }
        if (waterPhases.size < 2) return null
        val hi = waterPhases.maxByOrNull { it.waterAvgGlasses!! }!!
        val lo = waterPhases.minByOrNull { it.waterAvgGlasses!! }!!
        val diff = hi.waterAvgGlasses!! - lo.waterAvgGlasses!!
        if (diff < 1.0) return null
        return PatternInsight(
            kind = InsightKind.PHASE_AVERAGES,
            headline = "Water came easier in your ${hi.phase.label} phase",
            detail = "Averaged ${fmt1(hi.waterAvgGlasses)} glasses there versus " +
                "${fmt1(lo.waterAvgGlasses)} in your ${lo.phase.label} phase.",
            sampleSize = hi.waterN + lo.waterN,
            evidence = "n=${hi.waterN + lo.waterN} evenings " +
                "(${hi.waterN} ${hi.phase.label} · ${lo.waterN} ${lo.phase.label})",
        )
    }

    private fun mostLogged(logs: List<DayLog>): List<SymptomCount> =
        logs.flatMap { it.symptoms }.groupingBy { it }.eachCount()
            .map { (name, count) -> SymptomCount(name, count, logs.size) }
            .sortedWith(compareByDescending<SymptomCount> { it.count }.thenBy { it.name })
            .take(5)

    private fun mostLoggedInsight(top: List<SymptomCount>, evenings: Int): PatternInsight? {
        val first = top.firstOrNull() ?: return null
        if (evenings < MIN_GROUP_N || first.count < 3) return null
        return PatternInsight(
            kind = InsightKind.MOST_LOGGED,
            headline = "${first.name} is what your body mentions most",
            detail = "Logged on ${first.count} of your $evenings evenings. " +
                "Whatever helps on those days is worth keeping close.",
            sampleSize = evenings,
            evidence = "${first.count}/$evenings evenings · n=$evenings",
        )
    }

    private fun cycleRecap(
        logs: List<DayLog>,
        spans: List<CycleSpan>,
        lengths: List<Int>,
    ): CycleRecap? {
        if (spans.size < 2 || lengths.isEmpty()) return null
        // Last completed cycle = second-to-last start → last start.
        val start = spans[spans.size - 2].startEpochDay
        val end = spans.last().startEpochDay
        val inCycle = logs.filter { it.dateEpochDay in start until end }
        val top = inCycle.flatMap { it.symptoms }.groupingBy { it }.eachCount()
            .maxByOrNull { it.value }
        val sleeps = inCycle.mapNotNull { it.sleepHours }
        val earlier = lengths.dropLast(1)
        return CycleRecap(
            lengthDays = lengths.last(),
            startEpochDay = start,
            loggedDays = inCycle.size,
            symptomEntries = inCycle.sumOf { it.symptoms.size },
            distinctSymptoms = inCycle.flatMap { it.symptoms }.distinct().size,
            topSymptom = top?.takeIf { it.value >= 2 }?.key,
            topSymptomCount = top?.value ?: 0,
            sleepAvgHours = sleeps.takeIf { it.size >= 3 }?.average(),
            sleepN = sleeps.size,
            vsEarlierAverageDays = earlier.takeIf { it.isNotEmpty() }
                ?.let { lengths.last() - it.average() },
            earlierCycles = earlier.size,
        )
    }

    private fun predictionNote(lengths: List<Int>, fallbackCycleLength: Int): PredictionNote {
        val fallback = fallbackCycleLength.coerceIn(15, 60)
        return when {
            lengths.isEmpty() -> PredictionNote(
                text = "Predictions are still based on your settings " +
                    "($fallback-day cycle), not your history. Log your next " +
                    "period start and Selvane starts learning from you.",
                basedOnCycles = 0, rangeMinDays = null, rangeMaxDays = null,
                typicalDays = null,
            )
            lengths.size == 1 -> PredictionNote(
                text = "One completed cycle so far (${lengths[0]} days). " +
                    "Predictions are an early estimate and will sharpen as " +
                    "more cycles are logged.",
                basedOnCycles = 1, rangeMinDays = lengths[0], rangeMaxDays = lengths[0],
                typicalDays = lengths[0],
            )
            lengths.size == 2 -> PredictionNote(
                text = "Your last 2 cycles ran ${lengths.joinToString(" and ")} days. " +
                    "Selvane is starting to expect your rhythm, not the textbook — " +
                    "one more cycle and the window gets honest edges.",
                basedOnCycles = 2, rangeMinDays = lengths.min(), rangeMaxDays = lengths.max(),
                typicalDays = median(lengths),
            )
            else -> PredictionNote(
                text = "Your last ${lengths.size} cycles: ${lengths.joinToString(", ")}. " +
                    "Selvane now expects ${lengths.min()}–${lengths.max()} days " +
                    "(typically ${median(lengths)}), not the textbook 28.",
                basedOnCycles = lengths.size,
                rangeMinDays = lengths.min(), rangeMaxDays = lengths.max(),
                typicalDays = median(lengths),
            )
        }
    }

    private fun coldStart(loggedEvenings: Int, cyclesWithLogs: Int): ColdStart {
        val eveningsLeft = (COLD_START_EVENINGS - loggedEvenings).coerceAtLeast(0)
        val message = when {
            loggedEvenings == 0 ->
                "Nothing logged yet — and that is fine. Your first evening " +
                    "check-in starts the pattern; Selvane will only ever speak " +
                    "from what you actually record."
            eveningsLeft > 0 ->
                "Log $eveningsLeft more evening${plural(eveningsLeft)} and Selvane " +
                    "can start noticing — sleep, mood and symptoms by phase, " +
                    "always with the counts shown."
            cyclesWithLogs < MIN_CYCLES ->
                "You have $loggedEvenings evenings logged across " +
                    "$cyclesWithLogs cycle${plural(cyclesWithLogs)}. Patterns by " +
                    "phase need $MIN_CYCLES cycles before Selvane will claim " +
                    "them — it would rather wait than guess."
            else ->
                "Selvane has $loggedEvenings evenings across $cyclesWithLogs " +
                    "cycles and no strong pattern stands out yet. That, too, " +
                    "is information — keep logging and it will say so when " +
                    "something real appears."
        }
        return ColdStart(message, loggedEvenings, COLD_START_EVENINGS, cyclesWithLogs, MIN_CYCLES)
    }

    // -------------------------------------------------------------- helpers

    private fun phaseAverages(phased: List<Pair<DayLog, PatternPhase>>): List<PhaseAverage> =
        PatternPhase.values().mapNotNull { phase ->
            val inPhase = phased.filter { it.second == phase }.map { it.first }
            if (inPhase.isEmpty()) return@mapNotNull null
            val sleeps = inPhase.mapNotNull { it.sleepHours }
            // 0 glasses = not logged (the stepper's empty state), never averaged in.
            val waters = inPhase.map { it.waterGlasses }.filter { it > 0 }
            PhaseAverage(
                phase = phase,
                sleepAvgHours = sleeps.takeIf { it.isNotEmpty() }?.average(),
                sleepN = sleeps.size,
                waterAvgGlasses = waters.takeIf { it.isNotEmpty() }?.average(),
                waterN = waters.size,
            )
        }

    private fun cycleStartFor(date: LocalDate, spans: List<CycleSpan>): Long? =
        spans.lastOrNull { it.startEpochDay <= date.toEpochDay() }?.startEpochDay

    private fun cycleLengthOf(spans: List<CycleSpan>, idx: Int, fallback: Int): Int {
        val fromGap = spans.getOrNull(idx + 1)
            ?.let { (it.startEpochDay - spans[idx].startEpochDay).toInt() }
        val length = fromGap ?: spans[idx].cycleLengthDays ?: fallback
        return length.coerceIn(15, 60)
    }

    private fun sanitiseLogs(logs: List<DayLog>, today: LocalDate): List<DayLog> =
        logs.filter { it.dateEpochDay <= today.toEpochDay() }
            .groupBy { it.dateEpochDay }
            .map { (_, sameDay) -> sameDay.last() } // duplicate date: last write wins
            .map { log ->
                log.copy(
                    symptoms = log.symptoms.map { it.trim() }
                        .filter { it.isNotEmpty() }.distinct().take(40).toSet(),
                    waterGlasses = log.waterGlasses.coerceIn(0, 30),
                    sleepHours = log.sleepHours?.takeIf { it > 0f && it <= 24f && !it.isNaN() },
                )
            }
            .sortedBy { it.dateEpochDay }

    private fun sanitiseCycles(cycles: List<CycleSpan>): List<CycleSpan> =
        cycles.distinctBy { it.startEpochDay }.sortedBy { it.startEpochDay }

    private fun median(values: List<Int>): Int {
        val sorted = values.sorted()
        return if (sorted.size % 2 == 1) sorted[sorted.size / 2]
        else ((sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2.0).roundToInt()
    }

    private fun pct(rate: Double): String = "${(rate * 100).roundToInt()}%"
    private fun plural(n: Int): String = if (n == 1) "" else "s"
}

/** One-decimal formatting without trailing ".0" noise: 7.0 → "7", 7.25 → "7.3". */
internal fun fmt1(value: Double): String {
    val rounded = (value * 10).roundToInt() / 10.0
    return if (rounded == rounded.toInt().toDouble()) rounded.toInt().toString()
    else String.format(Locale.ENGLISH, "%.1f", rounded)
}

// ---------------------------------------------------------- entity adapters

/** Malformed-CSV-safe symptom parsing: blanks, stray commas and dupes dropped. */
fun parseSymptomsCsv(csv: String?): Set<String> =
    csv.orEmpty().split(",").map { it.trim() }
        .filter { it.isNotEmpty() }.distinct().take(40).toSet()

fun SymptomLogEntity.toDayLog(): DayLog = DayLog(
    dateEpochDay = dateEpochDay,
    symptoms = parseSymptomsCsv(symptomsCsv),
    waterGlasses = waterGlasses,
    sleepHours = sleepHours,
)

fun PeriodCycleEntity.toCycleSpan(): CycleSpan = CycleSpan(
    startEpochDay = startEpochDay,
    periodDays = periodDays,
    cycleLengthDays = cycleLengthDays,
)

/**
 * Flow has no Repository writer yet, so the evening ritual stores it
 * transparently at the front of the day's note ("Flow: heavy — …") instead
 * of pretending to save it. These helpers round-trip that prefix; the
 * user's own words are preserved untouched after it.
 */
object FlowNote {
    val OPTIONS = listOf("Spotting", "Light", "Medium", "Heavy")
    private val PREFIX = Regex("^Flow: (Spotting|Light|Medium|Heavy)( — |$)")

    fun encode(flow: String?, note: String): String {
        val clean = decode(note).second
        val chosen = OPTIONS.firstOrNull { it.equals(flow, ignoreCase = true) }
            ?: return clean
        return if (clean.isBlank()) "Flow: $chosen" else "Flow: $chosen — $clean"
    }

    /** Returns (flow, noteWithoutPrefix). */
    fun decode(note: String?): Pair<String?, String> {
        val text = note.orEmpty()
        val match = PREFIX.find(text) ?: return null to text
        return match.groupValues[1] to text.removePrefix(match.value)
    }
}
