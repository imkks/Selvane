package app.cycleoffline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cycleoffline.data.Content
import app.cycleoffline.data.ExploreModePrefs
import app.cycleoffline.data.PeriodCycleEntity
import app.cycleoffline.data.SymptomLogEntity
import app.cycleoffline.data.FlowNote
import app.cycleoffline.data.InsightKind
import app.cycleoffline.data.PatternEngine
import app.cycleoffline.data.PatternInsight
import app.cycleoffline.data.PatternReport
import app.cycleoffline.data.Repository
import app.cycleoffline.data.fmt1
import app.cycleoffline.data.parseSymptomsCsv
import app.cycleoffline.data.toCycleSpan
import app.cycleoffline.data.toDayLog
import app.cycleoffline.health.CyclePhase
import app.cycleoffline.health.CyclePrediction
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * UX Wave 2 · Stream C — "Your body said" card + 60-second evening ritual.
 * Wired into Home by Stream A; signatures are the contract, do not change.
 * All numbers come from [PatternEngine] over her own rows — no seeded
 * claims, no invented defaults, every insight shows its n-count.
 */

/** Evening flow chip -> symptom label Log stores (one shared record). */
private val FLOW_SYMPTOM_LABELS = mapOf(
    "Spotting" to "Spotting",
    "Light" to "Light flow",
    "Medium" to "Medium flow",
    "Heavy" to "Heavy flow",
)

private val MOOD_CHIPS = listOf(
    "Calm", "Happy", "Good energy", "Sensitive", "Irritable", "Anxious", "Low", "Fatigue",
)

// ------------------------------------------------------------ BodySaidCard

@Composable
fun BodySaidCard(
    repo: Repository,
    settings: Settings,
    prediction: CyclePrediction,
    // True when the host row already expanded this card: show the detail
    // directly, without repeating the eyebrow or a second toggle.
    hostExpanded: Boolean = false,
) {
    // Patterns read the REAL profile only, even while exploring: demo
    // rows must never become a pattern claim (Round 3 invariant).
    // initial = null distinguishes "still loading" from "genuinely empty",
    // so the card never flashes a false cold-start claim.
    val cycles by repo.cycles.collectAsState(initial = null)
    val symptomLogs by repo.symptoms.collectAsState(initial = null)
    var expanded by remember { mutableStateOf(false) }
    val showDetail = hostExpanded || expanded

    Column(
        Modifier.fillMaxWidth()
            .clip(Radius.Card)
            .background(MaterialTheme.colorScheme.surface)
            .padding(Space.Card),
    ) {
        if (!hostExpanded) Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow("Your body said")
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.heightIn(min = 48.dp)
                    .semantics {
                        contentDescription =
                            if (expanded) "Show less" else "See more patterns"
                        role = Role.Button
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    },
            ) {
                Text(
                    if (expanded) "Show less" else "See more ›",
                    color = palette.RoseSoft,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        val cycleRows = cycles
        val symptomRows = symptomLogs
        if (cycleRows == null || symptomRows == null) {
            MoonDots(litIndex = 0)
            Spacer(Modifier.height(12.dp))
            Text(
                "Listening to your logs…",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.OnCardDim,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Patterns, not medical advice.",
                style = MaterialTheme.typography.labelMedium,
                color = palette.OnCardDim,
            )
            return@Column
        }

        val today = LocalDate.now()
        val report = remember(cycleRows, symptomRows, settings) {
            PatternEngine.analyze(
                logs = symptomRows.map { it.toDayLog() },
                cycles = cycleRows.map { it.toCycleSpan() },
                today = today,
                fallbackCycleLength = settings.cycleLength,
                fallbackPeriodLength = settings.periodLength,
                lutealLength = settings.lutealLength,
            )
        }
        // In pregnancy, phase/prediction claims pause; sleep, mood and the
        // recap of the last cycle still speak honestly.
        val visibleInsights = report.insights.filter { insight ->
            insight.kind != InsightKind.CYCLE_RECAP &&
                // Zero logged cycles: no phase/prediction claims from
                // a fallback cycle that was never hers.
                (cycleRows.isNotEmpty() ||
                    insight.kind == InsightKind.SLEEP_MOOD ||
                    insight.kind == InsightKind.MOST_LOGGED) &&
                (settings.mode != Mode.PREGNANCY ||
                    insight.kind == InsightKind.SLEEP_MOOD ||
                    insight.kind == InsightKind.MOST_LOGGED)
        }

        // Distill: collapsed is one headline + its n. Detail, recap and
        // cold-start moons live only in the expanded view, never both.
        if (visibleInsights.isEmpty()) {
            Text(
                report.coldStart?.message
                    ?: "No strong pattern stands out yet — Selvane would rather wait than guess.",
                style = MaterialTheme.typography.titleLarge,
            )
            if (showDetail) {
                Spacer(Modifier.height(16.dp))
                ProgressMoons(report)
            }
        } else {
            val first = visibleInsights.first()
            Text(first.headline, style = MaterialTheme.typography.headlineMedium)
            if (!showDetail) {
                Spacer(Modifier.height(8.dp))
                EvidenceChip(shortEvidence(first))
            }
            if (showDetail) {
                Spacer(Modifier.height(12.dp))
                Text(
                    first.detail,
                    style = MaterialTheme.typography.bodyLarge,
                    color = secondaryContentColor(),
                )
                Spacer(Modifier.height(8.dp))
                EvidenceChip(first.evidence)
                visibleInsights.drop(1).take(2).forEach { insight ->
                    Spacer(Modifier.height(16.dp))
                    InsightBlock(insight, hero = false)
                }
                report.coldStart?.let { cold ->
                    Spacer(Modifier.height(16.dp))
                    ProgressMoons(report)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        cold.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryContentColor(),
                    )
                }
                report.recap?.let { recap ->
                    Spacer(Modifier.height(16.dp))
                    Text(
                        recap.line(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = apricotContentColor(),
                    )
                }
            }
        }

        if (showDetail) {
            Spacer(Modifier.height(20.dp))
            ExpandedEvidence(report, visibleInsights, settings, cycleRows.isNotEmpty())
        } else {
            Spacer(Modifier.height(12.dp))
            Text(
                "Patterns, not medical advice.",
                style = MaterialTheme.typography.labelMedium,
                color = secondaryContentColor(),
            )
        }
    }
}

/** Collapsed evidence: just the n, nothing else. */
private fun shortEvidence(insight: PatternInsight): String =
    "n=${insight.sampleSize}"

@Composable
private fun InsightBlock(insight: PatternInsight, hero: Boolean) {
    Column {
        Text(
            insight.headline,
            style = if (hero) MaterialTheme.typography.headlineMedium
            else MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            insight.detail,
            style = MaterialTheme.typography.bodyLarge,
            color = secondaryContentColor(),
        )
        Spacer(Modifier.height(8.dp))
        EvidenceChip(insight.evidence)
    }
}

@Composable
private fun EvidenceChip(text: String) {
    // Evidence is meta, not a badge: quiet text with the signature moon dot.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(palette.Apricot))
        Text(text, color = secondaryContentColor(), style = MaterialTheme.typography.labelMedium)
    }
}

/** Ten small moons filling toward the first honest pattern. */
@Composable
private fun ProgressMoons(report: PatternReport) {
    val cold = report.coldStart
    val lit = (cold?.loggedEvenings ?: report.loggedEvenings)
        .coerceIn(0, PatternEngine.COLD_START_EVENINGS)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics {
            contentDescription =
                "$lit of ${PatternEngine.COLD_START_EVENINGS} evenings logged toward first patterns"
        },
    ) {
        repeat(PatternEngine.COLD_START_EVENINGS) { i ->
            Box(
                Modifier.size(if (i < lit) 12.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (i < lit) palette.RoseGold
                        else mutedContentColor().copy(alpha = 0.45f)
                    )
            )
        }
        Spacer(Modifier.size(8.dp))
        Text(
            "$lit/${PatternEngine.COLD_START_EVENINGS} evenings",
            style = MaterialTheme.typography.labelMedium,
            color = secondaryContentColor(),
        )
    }
}

@Composable
private fun ExpandedEvidence(
    report: PatternReport,
    visibleInsights: List<PatternInsight>,
    settings: Settings,
    hasCycles: Boolean,
) {
    Column {
        // Insights past the first three, then lists only where they do not
        // repeat an insight already shown (dedupe).
        visibleInsights.drop(3).forEach { insight ->
            InsightBlock(insight, hero = false)
            Spacer(Modifier.height(16.dp))
        }

        if (report.mostLogged.isNotEmpty() &&
            visibleInsights.none { it.kind == InsightKind.MOST_LOGGED }
        ) {
            Eyebrow("Most mentioned", violetContentColor())
            Spacer(Modifier.height(8.dp))
            report.mostLogged.forEach { item ->
                Text(
                    "${item.name} — ${item.count} of ${item.ofEvenings} evenings",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryContentColor(),
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        val averages = report.phaseAverages.filter { it.sleepN > 0 || it.waterN > 0 }
        if (averages.isNotEmpty() && settings.mode != Mode.PREGNANCY &&
            visibleInsights.none { it.kind == InsightKind.PHASE_AVERAGES }
        ) {
            Eyebrow("Averages by phase", violetContentColor())
            Spacer(Modifier.height(8.dp))
            averages.forEach { avg ->
                val sleep = avg.sleepAvgHours?.let { "sleep ${fmt1(it)}h (n=${avg.sleepN})" }
                val water = avg.waterAvgGlasses?.let { "water ${fmt1(it)} glasses (n=${avg.waterN})" }
                Text(
                    "${avg.phase.label.replaceFirstChar { it.uppercase() }}: " +
                        listOfNotNull(sleep, water).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryContentColor(),
                )
            }
            if (averages.any { (it.sleepN in 1 until PatternEngine.MIN_GROUP_N) ||
                    (it.waterN in 1 until PatternEngine.MIN_GROUP_N) }) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Small counts — treat these lightly until each phase has " +
                        "${PatternEngine.MIN_GROUP_N}+ evenings.",
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedContentColor(),
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        // Once only: when the prediction-learning insight is already
        // shown above (its detail is this same note), don't repeat it.
        // Zero cycles: no prediction copy at all — there is no estimate
        // based on her settings to explain yet.
        if (hasCycles &&
            visibleInsights.none { it.kind == InsightKind.PREDICTION_LEARNING }) {
            Eyebrow("How predictions learn", violetContentColor())
            Spacer(Modifier.height(8.dp))
            Text(
                report.predictionNote.text,
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryContentColor(),
            )
            Spacer(Modifier.height(12.dp))
        }
        PrivacyNote("Computed on your phone from your logs only. Patterns, not medical advice.")
    }
}

// ------------------------------------------------------- EveningCheckInSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EveningCheckInSheet(
    repo: Repository,
    settings: Settings,
    prediction: CyclePrediction,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    // Explore reads/writes the demo record only (repository stamps the
    // scope); a real profile reads real rows only.
    val exploreMode = remember { ExploreModePrefs.isExplore(context) }

    val realSymptoms by repo.symptoms.collectAsState(initial = null)
    val demoSymptoms by repo.symptomsIncludingDemo.collectAsState(initial = null)
    val symptomLogs = (if (exploreMode) demoSymptoms else realSymptoms)
        ?.filter { it.isDemo == exploreMode }
    val realCycles by repo.cycles.collectAsState(initial = emptyList())
    val demoCycles by repo.cyclesIncludingDemo.collectAsState(initial = emptyList())
    val cycles = (if (exploreMode) demoCycles else realCycles)
        .filter { it.isDemo == exploreMode }
    val realPeriodLogs by repo.periodLogs.collectAsState(initial = null)
    val demoPeriodLogs by repo.periodLogsIncludingDemo.collectAsState(initial = null)
    val periodLogs = (if (exploreMode) demoPeriodLogs else realPeriodLogs)
        ?.filter { it.isDemo == exploreMode }

    var hydrated by remember { mutableStateOf(false) }
    var mood by remember { mutableStateOf<Set<String>>(emptySet()) }
    var otherSymptoms by remember { mutableStateOf<Set<String>>(emptySet()) }
    var flow by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }
    var hydratedNote by remember { mutableStateOf("") }
    var water by remember { mutableStateOf(0) }
    var sleep by remember { mutableStateOf<Float?>(null) } // empty default — never invented
    var touched by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }

    // Hydrate once from today's existing log (re-opening edits, never
    // wipes). Waits for both stores: flow is one record, and PeriodLog
    // (Home) is canonical when a row exists — including flow cleared.
    LaunchedEffect(symptomLogs, periodLogs) {
        val rows = symptomLogs ?: return@LaunchedEffect
        val periodRows = periodLogs ?: return@LaunchedEffect
        if (hydrated) return@LaunchedEffect
        val existing = rows.firstOrNull { it.dateEpochDay == today.toEpochDay() }
        val periodLog = periodRows.firstOrNull {
            it.dateEpochDay == today.toEpochDay()
        }
        val symptoms = existing?.let { parseSymptomsCsv(it.symptomsCsv) }
            ?: emptySet()
        mood = symptoms.intersect(MOOD_CHIPS.toSet())
        // Legacy "Flow: …" note prefix is only a fallback read.
        val (legacyFlow, savedNote) = FlowNote.decode(existing?.note)
        // A flow level wins the chip; Spotting can coexist with it
        // (Log allows both), so it stays in otherSymptoms then.
        val symptomFlow = FLOW_SYMPTOM_LABELS.entries
            .firstOrNull { it.key != "Spotting" && it.value in symptoms }?.key
            ?: FLOW_SYMPTOM_LABELS.entries
                .firstOrNull { it.value in symptoms }?.key
            ?: legacyFlow
        flow = if (periodLog != null) {
            periodLog.flow?.replaceFirstChar { it.uppercase() }
                ?.takeIf { it in FLOW_SYMPTOM_LABELS }
        } else {
            symptomFlow
        }
        otherSymptoms = symptoms - MOOD_CHIPS.toSet() -
            setOfNotNull(FLOW_SYMPTOM_LABELS[flow]) -
            // Cleared/spotting PeriodLog drops a stale level label; a
            // level keeps a coexisting Spotting (handled above).
            if (periodLog != null && flow != "Light" && flow != "Medium" &&
                flow != "Heavy"
            ) setOf("Light flow", "Medium flow", "Heavy flow") else emptySet()
        note = savedNote
        hydratedNote = savedNote
        water = existing?.waterGlasses?.coerceIn(0, 12) ?: 0
        sleep = existing?.sleepHours?.takeIf { it > 0f && it <= 24f }
        hydrated = true
    }

    fun autosave(
        moodNow: Set<String> = mood,
        flowNow: String? = flow,
        noteNow: String = note,
        waterNow: Int = water,
        sleepNow: Float? = sleep,
        clearSpotting: Boolean = false,
    ) {
        touched = true
        // Exactly one flow level survives; a coexisting Spotting stays
        // beside a level — but clearing flow clears it too, so it
        // cannot resurrect as the day's flow after she cleared it.
        val flowLevels = setOf("Light flow", "Medium flow", "Heavy flow")
        val base = if (clearSpotting) otherSymptoms - "Spotting" else otherSymptoms
        val symptoms = (base - flowLevels) + moodNow +
            listOfNotNull(FLOW_SYMPTOM_LABELS[flowNow])
        val cleanNote = FlowNote.decode(noteNow).second.ifBlank { null }
        // Repository scope, not composition scope: dismissing the sheet
        // can never cancel a flush-on-dismiss save (note race). The
        // repository mirrors the flow label into PeriodLog atomically.
        repo.saveSymptomsAsync(today, symptoms, cleanNote, waterNow, sleepNow)
    }

    // Note autosaves after a short pause in typing; chips/steppers save
    // instantly. Every exit flushes a pending note synchronously first.
    fun flushNote() {
        if (hydrated && note != hydratedNote) {
            autosave(noteNow = note)
            hydratedNote = note
        }
    }
    fun dismissFlushing() {
        flushNote()
        onDismiss()
    }
    LaunchedEffect(note, hydrated) {
        if (!hydrated || note == hydratedNote) return@LaunchedEffect
        delay(700)
        autosave(noteNow = note)
        hydratedNote = note
    }

    // Zero logged cycles: the fallback prediction's phase must not
    // offer flow logging for an invented period. An actually logged
    // flow today still shows, so she can clear what is really there.
    val flowApplicable = settings.mode != Mode.PREGNANCY &&
        ((cycles.isNotEmpty() &&
            (prediction.phase == CyclePhase.PERIOD ||
                prediction.phase == CyclePhase.LATE)) ||
            periodLogs?.any {
                it.dateEpochDay == today.toEpochDay() && it.flow != null
            } == true ||
            flow != null)

    val affirmation = Content.affirmations.takeIf { it.isNotEmpty() }?.let { list ->
        list[((today.toEpochDay() % list.size) + list.size).toInt() % list.size]
    }
    val forecast = if (settings.mode != Mode.PREGNANCY && cycles.isEmpty()) {
        // No logged cycle yet: tomorrow gets no invented phase or date.
        "Tomorrow is unwritten — no cycle logged yet, so no estimate. " +
            "Log a period start when it comes and Selvane can begin."
    } else if (settings.mode == Mode.PREGNANCY) {
        "Tomorrow: another day of growing. Rest when your body asks; " +
            "a steady day is a good day."
    } else {
        PatternEngine.tomorrowForecast(
            phaseName = prediction.phase.name,
            cycleDay = prediction.cycleDay,
            daysUntilNextPeriod = prediction.daysUntilNextPeriod,
            nextPeriodStart = prediction.nextPeriodStart,
            completedLengths = PatternEngine.completedCycleLengths(
                cycles.map { it.toCycleSpan() }
            ),
            today = today,
        )
    }
    val streak = PatternEngine.forgivingStreak(
        loggedEpochDays = symptomLogs.orEmpty().map { it.dateEpochDay }.toSet() +
            if (touched) setOf(today.toEpochDay()) else emptySet(),
        today = today,
    )

    ModalBottomSheet(
        onDismissRequest = { dismissFlushing() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (completed) {
                CompletionView(
                    touched = touched,
                    affirmation = affirmation?.text,
                    forecast = forecast,
                    streakMessage = streak.message,
                    onClose = { dismissFlushing() },
                )
                return@Column
            }

            Eyebrow("Evening check-in")
            Spacer(Modifier.height(16.dp))
            Text(
                "Sixty seconds, then rest.",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (touched) "Saved as you go — closing loses nothing."
                else "Tap what fits. Skip anything; rest days count kindly.",
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryContentColor(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))

            if (!hydrated) {
                MoonDots(litIndex = 0)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Opening tonight's page…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = secondaryContentColor(),
                )
                Spacer(Modifier.height(24.dp))
                TextButton(onClick = { dismissFlushing() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Not tonight", color = accentContentColor()) }
                return@Column
            }

            // Mood / energy
            SectionLabel("How did today feel?")
            ChipGrid(MOOD_CHIPS, mood) { chip ->
                val next = if (chip in mood) mood - chip else mood + chip
                mood = next
                autosave(moodNow = next)
            }

            // Flow, only when it can be relevant
            if (flowApplicable) {
                Spacer(Modifier.height(20.dp))
                SectionLabel("Flow today")
                ChipGrid(FlowNote.OPTIONS, flow?.let { setOf(it) } ?: emptySet()) { chip ->
                    val next = if (flow == chip) null else chip
                    flow = next
                    if (next == null) otherSymptoms = otherSymptoms - "Spotting"
                    autosave(flowNow = next, clearSpotting = next == null)
                }
                if (cycles.isNotEmpty() && prediction.phase == CyclePhase.LATE) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "If your period has started, marking it from Home helps " +
                            "predictions learn. No rush, no scolding either way.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryContentColor(),
                    )
                }
            }

            // Sleep — empty until she says so
            Spacer(Modifier.height(20.dp))
            RitualStepper(
                label = "Sleep last night",
                valueText = sleep?.let { "${fmt1(it.toDouble())} hours" } ?: "Not logged",
                minusEnabled = sleep != null && (sleep ?: 0f) > 1f,
                plusEnabled = (sleep ?: 0f) < 14f,
                onMinus = {
                    val next = ((sleep ?: 7f) - 0.5f).coerceAtLeast(0.5f)
                    sleep = next
                    autosave(sleepNow = next)
                },
                onPlus = {
                    val next = if (sleep == null) 7f else ((sleep ?: 7f) + 0.5f).coerceAtMost(14f)
                    sleep = next
                    autosave(sleepNow = next)
                },
                clearLabel = if (sleep != null) "Clear sleep" else null,
                onClear = {
                    sleep = null
                    autosave(sleepNow = null)
                },
            )

            // Water — 0 means not logged, shown as such
            Spacer(Modifier.height(12.dp))
            RitualStepper(
                label = "Water today",
                valueText = if (water == 0) "Not logged" else "$water glass${if (water == 1) "" else "es"}",
                minusEnabled = water > 0,
                plusEnabled = water < 12,
                onMinus = {
                    val next = (water - 1).coerceAtLeast(0)
                    water = next
                    autosave(waterNow = next)
                },
                onPlus = {
                    val next = (water + 1).coerceAtMost(12)
                    water = next
                    autosave(waterNow = next)
                },
                clearLabel = null,
                onClear = {},
            )

            // One-line note
            Spacer(Modifier.height(20.dp))
            SectionLabel("One line for tonight")
            // Generous cap, never a silent 140-char truncation; a longer
            // note written in Log is never cut down here either.
            val noteCap = maxOf(2000, hydratedNote.length)
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(noteCap) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                placeholder = { Text("Tonight, in a line…") },
                singleLine = false,
                maxLines = 4,
                supportingText = if (note.length > noteCap - 200) {
                    { Text("${note.length} / $noteCap") }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
                shape = Radius.Panel,
            )

            Spacer(Modifier.height(24.dp))
            RosePillButton("Rest now") {
                // Flush any pending note before the bloom.
                flushNote()
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                completed = true
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { dismissFlushing() }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Not tonight", color = accentContentColor())
            }
        }
    }
}

@Composable
private fun CompletionView(
    touched: Boolean,
    affirmation: String?,
    forecast: String,
    streakMessage: String,
    onClose: () -> Unit,
) {
    Spacer(Modifier.height(12.dp))
    FillingMoon(fraction = 1f, description = "Full moon — check-in complete", sizeDp = 96)
    Spacer(Modifier.height(20.dp))
    Text(
        if (touched) "That's enough for tonight." else "Rest counts too.",
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(12.dp))
    Text(
        if (touched) "Logged, kept on your phone, and already teaching Selvane your rhythm."
        else "Nothing logged, nothing owed. The moon will be here tomorrow.",
        style = MaterialTheme.typography.bodyLarge,
        color = secondaryContentColor(),
        textAlign = TextAlign.Center,
    )
    affirmation?.let {
        Spacer(Modifier.height(20.dp))
        Text(
            "“$it”",
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
    }
    Spacer(Modifier.height(20.dp))
    Text(
        forecast,
        style = MaterialTheme.typography.bodyMedium,
        color = apricotContentColor(),
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        streakMessage,
        style = MaterialTheme.typography.labelMedium,
        color = secondaryContentColor(),
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(28.dp))
    RosePillButton("Close", onClick = onClose)
}

/** Moon that fills left-to-right as ritual steps complete; full = bloom. */
@Composable
private fun FillingMoon(fraction: Float, description: String, sizeDp: Int = 72) {
    // The second sanctioned moment: the moon fills as she answers.
    val clamped by rememberRingSweep(fraction.coerceIn(0f, 1f), SelvaneMotion.StandardMs)
    Canvas(
        Modifier.size(sizeDp.dp).semantics { contentDescription = description }
    ) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(palette.PlumDeep, radius = radius * 0.82f, center = center)
        clipRect(
            left = center.x - radius * 0.82f,
            top = 0f,
            right = center.x - radius * 0.82f + radius * 1.64f * clamped,
            bottom = size.height,
        ) {
            drawCircle(palette.Apricot, radius = radius * 0.82f, center = center)
        }
        drawCircle(
            color = palette.RoseGold.copy(alpha = 0.7f),
            radius = radius * 0.82f,
            center = center,
            style = Stroke(width = 1.4.dp.toPx()),
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
    Spacer(Modifier.height(12.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipGrid(options: List<String>, selected: Set<String>, onTap: (String) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        options.forEach { option ->
            val isSelected = option in selected
            Box(
                Modifier.heightIn(min = 48.dp).clip(Radius.Pill)
                    .background(if (isSelected) palette.PlumDeep else MaterialTheme.colorScheme.surface)
                    .border(
                        1.dp,
                        if (isSelected) palette.RoseSoft.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                        Radius.Pill,
                    )
                    .clickable { onTap(option) }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = option
                        role = Role.Button
                        stateDescription = if (isSelected) "Selected" else "Not selected"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RitualStepper(
    label: String,
    valueText: String,
    minusEnabled: Boolean,
    plusEnabled: Boolean,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    clearLabel: String?,
    onClear: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(Radius.Card)
            .background(palette.PlumDeep.copy(alpha = 0.55f))
            .padding(horizontal = Space.Card, vertical = Space.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.OnCardDim,
            )
            Spacer(Modifier.height(4.dp))
            Text(valueText, style = MaterialTheme.typography.titleMedium)
            if (clearLabel != null) {
                Box(
                    Modifier.heightIn(min = 48.dp)
                        .clickable(onClick = onClear)
                        .semantics {
                            contentDescription = clearLabel
                            role = Role.Button
                        },
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        "Clear",
                        color = accentContentColor(),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
        StepperDisc("−", "Decrease $label", minusEnabled, onMinus)
        Spacer(Modifier.size(12.dp))
        StepperDisc("+", "Increase $label", plusEnabled, onPlus)
    }
}

@Composable
private fun StepperDisc(glyph: String, desc: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp)
            .clip(CircleShape)
            .background(palette.PlumDeep.copy(alpha = if (enabled) 1f else 0.4f))
            .border(1.dp, palette.Violet.copy(alpha = 0.35f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) accentContentColor() else mutedContentColor(),
        )
    }
}
