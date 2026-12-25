package app.cycleoffline.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class PatternsTest {

    private val day0: LocalDate = LocalDate.of(2026, 1, 1)

    private fun log(
        offset: Long,
        symptoms: Set<String> = emptySet(),
        water: Int = 0,
        sleep: Float? = null,
    ) = DayLog(day0.plusDays(offset).toEpochDay(), symptoms, water, sleep)

    private fun cycles(vararg offsets: Long) =
        offsets.map { CycleSpan(day0.plusDays(it).toEpochDay(), periodDays = 5) }

    private fun analyze(
        logs: List<DayLog>,
        spans: List<CycleSpan>,
        todayOffset: Long = 200,
    ) = PatternEngine.analyze(logs, spans, day0.plusDays(todayOffset))

    // ------------------------------------------------------------- cold start

    @Test
    fun `empty data is an honest cold start, not invented insight`() {
        val report = analyze(emptyList(), emptyList(), todayOffset = 0)
        assertTrue(report.insights.isEmpty())
        assertNotNull(report.coldStart)
        assertTrue(report.coldStart!!.message.contains("first evening"))
        assertEquals(0f, report.coldStart!!.progress)
        assertEquals(0, report.loggedEvenings)
        assertNull(report.recap)
        assertEquals(0, report.predictionNote.basedOnCycles)
        assertEquals(0, report.streak.currentEvenings)
    }

    @Test
    fun `cold start counts down the evenings still needed`() {
        val logs = (0L until 7).map { log(it, setOf("Calm")) }
        val report = analyze(logs, emptyList(), todayOffset = 7)
        assertNotNull(report.coldStart)
        assertTrue(
            report.coldStart!!.message.contains("Log 3 more evenings"),
            report.coldStart!!.message,
        )
        assertEquals(7, report.coldStart!!.loggedEvenings)
    }

    // ------------------------------------------------------- symptom by phase

    /** Cramps on 3 of 5 period days, never outside, over [cycleCount] 28-day cycles. */
    private fun crampsFixture(cycleCount: Int): Pair<List<DayLog>, List<CycleSpan>> {
        val logs = mutableListOf<DayLog>()
        for (c in 0 until cycleCount) {
            val start = c * 28L
            for (d in 0L until 5) logs += log(start + d, if (d < 3) setOf("Cramps") else emptySet())
            for (d in 10L until 15) logs += log(start + d)
        }
        return logs to cycles(*(0 until cycleCount).map { it * 28L }.toLongArray())
    }

    @Test
    fun `symptom by phase claims only with enough cycles and group size`() {
        val (logs, spans) = crampsFixture(cycleCount = 4)
        val report = analyze(logs, spans, todayOffset = 100)
        val insight = report.insights.firstOrNull { it.kind == InsightKind.SYMPTOM_PHASE }
        assertNotNull(insight, "expected a symptom-phase insight, got ${report.insights}")
        assertTrue(insight!!.headline.contains("Cramps"))
        assertTrue(insight.headline.contains("period"))
        assertEquals(40, insight.sampleSize)
        assertTrue(insight.evidence.contains("n=40"), insight.evidence)
        assertNull(report.coldStart, "a real correlation retires the cold start")
    }

    @Test
    fun `same pattern over two cycles is not claimed`() {
        val (logs, spans) = crampsFixture(cycleCount = 2)
        val report = analyze(logs, spans, todayOffset = 45)
        assertTrue(report.insights.none { it.kind == InsightKind.SYMPTOM_PHASE })
        assertNotNull(report.coldStart)
    }

    @Test
    fun `phase group below five logged days is not claimed`() {
        // 3 cycles of history, but only 4 logged period days (all cramps).
        val logs = mutableListOf<DayLog>()
        for (d in 0L until 4) logs += log(d, setOf("Cramps"))
        for (c in 0 until 3) for (d in 10L until 15) logs += log(c * 28L + d)
        val report = analyze(logs, cycles(0, 28, 56), todayOffset = 70)
        assertTrue(report.insights.none { it.kind == InsightKind.SYMPTOM_PHASE })
    }

    @Test
    fun `weak rate difference is not dressed up as a pattern`() {
        // Cramps on 40% of period days and 35% of other days: noise, not insight.
        val logs = mutableListOf<DayLog>()
        for (c in 0 until 4) {
            val start = c * 28L
            for (d in 0L until 5) logs += log(start + d, if (d < 2) setOf("Cramps") else emptySet())
            for (d in 17L until 22) logs += log(start + d, if (d < 19) setOf("Cramps") else emptySet())
        }
        // period rate 8/20=40%, outside 8/20=40% -> no diff at all
        val report = analyze(logs, cycles(0, 28, 56, 84), todayOffset = 95)
        assertTrue(report.insights.none { it.kind == InsightKind.SYMPTOM_PHASE })
    }

    // ------------------------------------------------------------ sleep/mood

    @Test
    fun `sleep and mood co-occurrence with honest counts`() {
        val logs = (0L until 6).map { log(it, setOf("Calm"), sleep = 8f) } +
            (10L until 16).map { log(it, setOf("Low"), sleep = 5.5f) }
        val report = analyze(logs, emptyList(), todayOffset = 20)
        val insight = report.insights.firstOrNull { it.kind == InsightKind.SLEEP_MOOD }
        assertNotNull(insight)
        assertEquals(12, insight!!.sampleSize)
        assertTrue(insight.evidence.contains("n=12"), insight.evidence)
    }

    @Test
    fun `sleep mood needs five evenings per group`() {
        val logs = (0L until 4).map { log(it, setOf("Calm"), sleep = 8f) } +
            (10L until 16).map { log(it, setOf("Low"), sleep = 5.5f) }
        val report = analyze(logs, emptyList(), todayOffset = 20)
        assertTrue(report.insights.none { it.kind == InsightKind.SLEEP_MOOD })
        assertNotNull(report.coldStart)
    }

    @Test
    fun `evenings without mood logged do not count as feeling fine`() {
        // 6 rested evenings but mood only logged on 4 of them.
        val logs = (0L until 4).map { log(it, setOf("Calm"), sleep = 8f) } +
            (4L until 6).map { log(it, emptySet(), sleep = 8f) } +
            (10L until 16).map { log(it, setOf("Low"), sleep = 5.5f) }
        val report = analyze(logs, emptyList(), todayOffset = 20)
        assertTrue(report.insights.none { it.kind == InsightKind.SLEEP_MOOD })
    }

    // --------------------------------------------------------- phase averages

    @Test
    fun `sleep averages by phase need three cycles and five nights each`() {
        val logs = mutableListOf<DayLog>()
        for (c in 0 until 3) {
            val start = c * 28L
            logs += log(start, sleep = 6f); logs += log(start + 1, sleep = 6f)
            logs += log(start + 20, sleep = 8f); logs += log(start + 21, sleep = 8f)
        }
        val report = analyze(logs, cycles(0, 28, 56), todayOffset = 80)
        val insight = report.insights.firstOrNull { it.kind == InsightKind.PHASE_AVERAGES }
        assertNotNull(insight, "got ${report.insights}")
        assertTrue(insight!!.headline.contains("luteal"), insight.headline)
        assertEquals(12, insight.sampleSize)

        val twoCycles = analyze(logs.filter { it.dateEpochDay < day0.plusDays(56).toEpochDay() },
            cycles(0, 28), todayOffset = 55)
        assertTrue(twoCycles.insights.none { it.kind == InsightKind.PHASE_AVERAGES })
    }

    @Test
    fun `water zero means not logged and never drags an average`() {
        val logs = listOf(log(0, water = 0), log(1, water = 6), log(2, water = 8))
        val report = analyze(logs, cycles(0), todayOffset = 3)
        val period = report.phaseAverages.first { it.phase == PatternPhase.PERIOD }
        assertEquals(7.0, period.waterAvgGlasses!!, 0.001)
        assertEquals(2, period.waterN)
    }

    // ------------------------------------------------- descriptive + recap

    @Test
    fun `most logged symptom is descriptive with its count`() {
        val logs = (0L until 6).map { log(it, if (it < 4) setOf("Calm") else setOf("Happy")) }
        val report = analyze(logs, emptyList(), todayOffset = 6)
        val insight = report.insights.firstOrNull { it.kind == InsightKind.MOST_LOGGED }
        assertNotNull(insight)
        assertTrue(insight!!.evidence.contains("4/6"), insight.evidence)
        assertEquals("Calm", report.mostLogged.first().name)

        val tooFew = analyze(logs.take(4), emptyList(), todayOffset = 6)
        assertTrue(tooFew.insights.none { it.kind == InsightKind.MOST_LOGGED })
    }

    @Test
    fun `cycle recap summarises the last completed cycle`() {
        val logs = listOf(
            log(28, setOf("Cramps"), sleep = 7f),
            log(29, setOf("Cramps", "Calm"), sleep = 8f),
            log(40, setOf("Happy"), sleep = 7.5f),
        )
        val report = analyze(logs, cycles(0, 28, 57), todayOffset = 60)
        val recap = report.recap
        assertNotNull(recap)
        assertEquals(29, recap!!.lengthDays)
        assertEquals(1.0, recap.vsEarlierAverageDays!!, 0.001)
        assertEquals("Cramps", recap.topSymptom)
        assertEquals(7.5, recap.sleepAvgHours!!, 0.001)
        assertTrue(recap.line().contains("29 days"), recap.line())
    }

    @Test
    fun `recap withholds sleep average below three nights`() {
        val logs = listOf(log(28, sleep = 7f), log(29, sleep = 8f))
        val report = analyze(logs, cycles(0, 28, 56), todayOffset = 60)
        assertNotNull(report.recap)
        assertNull(report.recap!!.sleepAvgHours)
        assertEquals(2, report.recap!!.sleepN)
    }

    @Test
    fun `prediction note shows its basis as history grows`() {
        val none = analyze(emptyList(), cycles(0), todayOffset = 1).predictionNote
        assertEquals(0, none.basedOnCycles)
        assertTrue(none.text.contains("settings"), none.text)

        val one = analyze(emptyList(), cycles(0, 29), todayOffset = 30).predictionNote
        assertEquals(1, one.basedOnCycles)
        assertTrue(one.text.contains("29"), one.text)

        val three = analyze(emptyList(), cycles(0, 28, 57, 85), todayOffset = 90)
        assertEquals(3, three.predictionNote.basedOnCycles)
        assertEquals(28, three.predictionNote.rangeMinDays)
        assertEquals(29, three.predictionNote.rangeMaxDays)
        assertTrue(three.predictionNote.text.contains("28, 29, 28"), three.predictionNote.text)
        assertTrue(three.insights.any { it.kind == InsightKind.PREDICTION_LEARNING })
    }

    // ---------------------------------------------------------------- streak

    @Test
    fun `single rest days bridge the streak instead of zeroing it`() {
        val today = day0.plusDays(100)
        fun days(vararg offsets: Long) = offsets.map { day0.plusDays(it).toEpochDay() }.toSet()
        val bridged = PatternEngine.forgivingStreak(days(100, 99, 97, 96), today)
        assertEquals(4, bridged.currentEvenings)
        assertEquals(1, bridged.restDaysBridged)

        val broken = PatternEngine.forgivingStreak(days(100, 97, 96), today)
        assertEquals(1, broken.currentEvenings)

        // Today not yet logged: yesterday + day before still counts.
        val pending = PatternEngine.forgivingStreak(days(99, 98), today)
        assertEquals(2, pending.currentEvenings)
    }

    @Test
    fun `lapsed streak is warm, never guilt`() {
        val today = day0.plusDays(100)
        val lapsed = PatternEngine.forgivingStreak(
            setOf(day0.plusDays(90).toEpochDay()), today,
        )
        assertEquals(0, lapsed.currentEvenings)
        assertTrue(lapsed.message.contains("nothing to make up"), lapsed.message)
        assertFalse(lapsed.message.contains("lost", ignoreCase = true))
    }

    // ------------------------------------------------------------ phase maths

    @Test
    fun `phase from cycle day versus length and luteal`() {
        val spans = cycles(0) // 28-day fallback, 5 period days, 14 luteal -> ovulation day 15
        fun phase(offset: Long) = PatternEngine.phaseFor(day0.plusDays(offset), spans)
        assertEquals(PatternPhase.PERIOD, phase(0))
        assertEquals(PatternPhase.PERIOD, phase(4))
        assertEquals(PatternPhase.FOLLICULAR, phase(7))
        assertEquals(PatternPhase.FERTILE, phase(11))
        assertEquals(PatternPhase.OVULATION, phase(14))
        assertEquals(PatternPhase.LUTEAL, phase(19))
        assertEquals(PatternPhase.LUTEAL, phase(29)) // a couple of late days still luteal
        assertNull(phase(60)) // implausibly far in: excluded from statistics
        assertNull(PatternEngine.phaseFor(day0.minusDays(1), spans))
    }

    @Test
    fun `completed lengths come from start gaps`() {
        assertEquals(listOf(28, 29), PatternEngine.completedCycleLengths(cycles(0, 28, 57)))
        assertEquals(emptyList<Int>(), PatternEngine.completedCycleLengths(cycles(0)))
        assertEquals(emptyList<Int>(), PatternEngine.completedCycleLengths(emptyList()))
    }

    // --------------------------------------------------------------- forecast

    @Test
    fun `tomorrow forecast is late aware and range aware`() {
        val today = day0.plusDays(30)
        val late = PatternEngine.tomorrowForecast(
            phaseName = "LATE", cycleDay = 31, daysUntilNextPeriod = -3,
            nextPeriodStart = day0.plusDays(27), completedLengths = listOf(28, 29, 28),
            today = today,
        )
        assertTrue(late.contains("still on its way"), late)
        assertTrue(late.contains("3 days ago"), late)

        val tomorrow = PatternEngine.tomorrowForecast(
            phaseName = "LUTEAL", cycleDay = 27, daysUntilNextPeriod = 1,
            nextPeriodStart = day0.plusDays(28), completedLengths = listOf(26, 30, 28),
            today = day0.plusDays(27),
        )
        assertTrue(tomorrow.contains("window, not an appointment"), tomorrow)
        assertTrue(tomorrow.contains("26–30"), tomorrow)

        val plain = PatternEngine.tomorrowForecast(
            phaseName = "FOLLICULAR", cycleDay = 8, daysUntilNextPeriod = 20,
            nextPeriodStart = day0.plusDays(28), completedLengths = emptyList(),
            today = day0.plusDays(8),
        )
        assertTrue(plain.contains("day 9"), plain)
        assertFalse(plain.contains("window"), plain)
    }

    // ---------------------------------------------------------- crash safety

    @Test
    fun `malformed rows are sanitised, never crash`() {
        val logs = listOf(
            log(0, setOf(" Calm ", "", "Calm"), water = -3, sleep = Float.NaN),
            log(0, setOf("Happy"), water = 99, sleep = 30f), // duplicate date: last wins
            log(500, setOf("Calm"), sleep = 8f), // future: excluded
            log(1, setOf("Low"), sleep = null),
        )
        val report = analyze(logs, cycles(0), todayOffset = 10)
        assertEquals(2, report.loggedEvenings)
        assertEquals("Happy", report.mostLogged.first().name)
        // 30h sleep is implausible and must not enter any average.
        assertTrue(report.phaseAverages.all { it.sleepAvgHours == null || it.sleepAvgHours!! <= 24.0 })
    }

    @Test
    fun `csv parsing and flow note round trip`() {
        assertEquals(setOf("Calm", "Good energy"), parseSymptomsCsv("Calm,, Good energy ,Calm"))
        assertEquals(emptySet<String>(), parseSymptomsCsv(null))
        assertEquals(emptySet<String>(), parseSymptomsCsv(",,,"))
        assertEquals("Flow: Heavy — cramps eased", FlowNote.encode("Heavy", "cramps eased"))
        assertEquals("Heavy" to "cramps eased", FlowNote.decode("Flow: Heavy — cramps eased"))
        assertEquals(null to "just a note", FlowNote.decode("just a note"))
        assertEquals("just a note", FlowNote.encode(null, "Flow: Light — just a note"))
        assertEquals("Flow: Light", FlowNote.encode("light", ""))
    }

    @Test
    fun `entity adapters map rows faithfully`() {
        val day = SymptomLogEntity(day0.toEpochDay(), "Calm,Happy", "note", 6, 7.5f).toDayLog()
        assertEquals(setOf("Calm", "Happy"), day.symptoms)
        assertEquals(6, day.waterGlasses)
        assertEquals(7.5f, day.sleepHours)
        val span = PeriodCycleEntity(1, day0.toEpochDay(), 5, 28).toCycleSpan()
        assertEquals(28, span.cycleLengthDays)
    }
}
