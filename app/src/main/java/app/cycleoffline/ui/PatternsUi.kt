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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cycleoffline.data.Content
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
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * UX Wave 2 · Stream C — "Your body said" card + 60-second evening ritual.
 * Wired into Home by Stream A; signatures are the contract, do not change.
 * All numbers come from [PatternEngine] over her own rows — no seeded
 * claims, no invented defaults, every insight shows its n-count.
 */

private val MOOD_CHIPS = listOf(
    "Calm", "Happy", "Good energy", "Sensitive", "Irritable", "Anxious", "Low", "Fatigue",
)

// ------------------------------------------------------------ BodySaidCard

@Composable
fun BodySaidCard(repo: Repository, settings: Settings, prediction: CyclePrediction) {
    // initial = null distinguishes "still loading" from "genuinely empty",
    // so the card never flashes a false cold-start claim.
    val cycles by produceState<List<PeriodCycleEntity>?>(initialValue = null, repo) {
        repo.cycles.collect { value = it }
    }
    val symptomLogs by produceState<List<SymptomLogEntity>?>(initialValue = null, repo) {
        repo.symptoms.collect { value = it }
    }
    var expanded by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable { expanded = !expanded }
            .padding(24.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Eyebrow("Your body said")
            Text(
                if (expanded) "Show less" else "See the evidence ›",
                color = Brand.RoseSoft,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(Modifier.height(14.dp))

        val cycleRows = cycles
        val symptomRows = symptomLogs
        if (cycleRows == null || symptomRows == null) {
            MoonDots()
            Spacer(Modifier.height(12.dp))
            Text(
                "Listening to your logs…",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                (settings.mode != Mode.PREGNANCY ||
                    insight.kind == InsightKind.SLEEP_MOOD ||
                    insight.kind == InsightKind.MOST_LOGGED)
        }

        if (visibleInsights.isEmpty()) {
            // Designed cold-start: progress moons + what logging unlocks.
            ProgressMoons(report)
            Spacer(Modifier.height(14.dp))
            Text(
                report.coldStart?.message
                    ?: "No strong pattern stands out yet — Selvane would rather wait than guess.",
                style = MaterialTheme.typography.titleLarge,
            )
        } else {
            visibleInsights.take(3).forEachIndexed { i, insight ->
                if (i > 0) Spacer(Modifier.height(16.dp))
                InsightBlock(insight, hero = i == 0)
            }
            report.coldStart?.let { cold ->
                Spacer(Modifier.height(16.dp))
                ProgressMoons(report)
                Spacer(Modifier.height(8.dp))
                Text(
                    cold.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        report.recap?.let { recap ->
            Spacer(Modifier.height(16.dp))
            Text(
                recap.line(),
                style = MaterialTheme.typography.bodyMedium,
                color = Brand.Apricot,
            )
        }

        if (expanded) {
            Spacer(Modifier.height(18.dp))
            ExpandedEvidence(report, visibleInsights.drop(3), settings)
        }
    }
}

@Composable
private fun InsightBlock(insight: PatternInsight, hero: Boolean) {
    Column {
        Text(
            insight.headline,
            style = if (hero) MaterialTheme.typography.headlineMedium
            else MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            insight.detail,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        EvidenceChip(insight.evidence)
    }
}

@Composable
private fun EvidenceChip(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(Brand.PlumDeep)
            .border(1.dp, Brand.Violet.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(text, color = Brand.RoseSoft, style = MaterialTheme.typography.labelMedium)
    }
}

/** Ten small moons filling toward the first honest pattern. */
@Composable
private fun ProgressMoons(report: PatternReport) {
    val cold = report.coldStart
    val lit = (cold?.loggedEvenings ?: report.loggedEvenings)
        .coerceIn(0, PatternEngine.COLD_START_EVENINGS)
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics {
            contentDescription =
                "$lit of ${PatternEngine.COLD_START_EVENINGS} evenings logged toward first patterns"
        },
    ) {
        repeat(PatternEngine.COLD_START_EVENINGS) { i ->
            Box(
                Modifier.size(if (i < lit) 11.dp else 8.dp)
                    .clip(CircleShape)
                    .background(
                        if (i < lit) Brand.RoseGold
                        else Brand.MutedPlum.copy(alpha = 0.45f)
                    )
            )
        }
        Spacer(Modifier.size(6.dp))
        Text(
            "$lit/${PatternEngine.COLD_START_EVENINGS} evenings",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ExpandedEvidence(
    report: PatternReport,
    extraInsights: List<PatternInsight>,
    settings: Settings,
) {
    Column {
        extraInsights.forEach { insight ->
            InsightBlock(insight, hero = false)
            Spacer(Modifier.height(16.dp))
        }

        if (report.mostLogged.isNotEmpty()) {
            Eyebrow("Most mentioned", Brand.Violet)
            Spacer(Modifier.height(8.dp))
            report.mostLogged.forEach { item ->
                Text(
                    "${item.name} — ${item.count} of ${item.ofEvenings} evenings",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        val averages = report.phaseAverages.filter { it.sleepN > 0 || it.waterN > 0 }
        if (averages.isNotEmpty() && settings.mode != Mode.PREGNANCY) {
            Eyebrow("Averages by phase", Brand.Violet)
            Spacer(Modifier.height(8.dp))
            averages.forEach { avg ->
                val sleep = avg.sleepAvgHours?.let { "sleep ${fmt1(it)}h (n=${avg.sleepN})" }
                val water = avg.waterAvgGlasses?.let { "water ${fmt1(it)} glasses (n=${avg.waterN})" }
                Text(
                    "${avg.phase.label.replaceFirstChar { it.uppercase() }}: " +
                        listOfNotNull(sleep, water).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (averages.any { (it.sleepN in 1 until PatternEngine.MIN_GROUP_N) ||
                    (it.waterN in 1 until PatternEngine.MIN_GROUP_N) }) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Small counts — treat these lightly until each phase has " +
                        "${PatternEngine.MIN_GROUP_N}+ evenings.",
                    style = MaterialTheme.typography.labelMedium,
                    color = Brand.MutedPlum,
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        Eyebrow("How predictions learn", Brand.Violet)
        Spacer(Modifier.height(8.dp))
        Text(
            report.predictionNote.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        Text(
            report.streak.message,
            style = MaterialTheme.typography.bodyMedium,
            color = Brand.Apricot,
        )
        Spacer(Modifier.height(12.dp))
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
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }

    val symptomLogs by produceState<List<SymptomLogEntity>?>(initialValue = null, repo) {
        repo.symptoms.collect { value = it }
    }
    val cycles by repo.cycles.collectAsState(initial = emptyList())
    val periodLogs by repo.periodLogs.collectAsState(initial = emptyList())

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

    // Hydrate once from today's existing log (re-opening edits, never wipes).
    LaunchedEffect(symptomLogs) {
        val rows = symptomLogs ?: return@LaunchedEffect
        if (hydrated) return@LaunchedEffect
        val existing = rows.firstOrNull { it.dateEpochDay == today.toEpochDay() }
        if (existing != null) {
            val symptoms = parseSymptomsCsv(existing.symptomsCsv)
            mood = symptoms.intersect(MOOD_CHIPS.toSet())
            otherSymptoms = symptoms - MOOD_CHIPS.toSet()
            val (savedFlow, savedNote) = FlowNote.decode(existing.note)
            flow = savedFlow
            note = savedNote
            hydratedNote = savedNote
            water = existing.waterGlasses.coerceIn(0, 12)
            sleep = existing.sleepHours?.takeIf { it > 0f && it <= 24f }
        }
        hydrated = true
    }

    fun autosave(
        moodNow: Set<String> = mood,
        flowNow: String? = flow,
        noteNow: String = note,
        waterNow: Int = water,
        sleepNow: Float? = sleep,
    ) {
        touched = true
        val symptoms = otherSymptoms + moodNow
        val encodedNote = FlowNote.encode(flowNow, noteNow).ifBlank { null }
        scope.launch { repo.saveSymptoms(today, symptoms, encodedNote, waterNow, sleepNow) }
    }

    // Note autosaves after a short pause in typing; chips/steppers save instantly.
    LaunchedEffect(note, hydrated) {
        if (!hydrated || note == hydratedNote) return@LaunchedEffect
        delay(700)
        autosave(noteNow = note)
        hydratedNote = note
    }

    val flowApplicable = settings.mode != Mode.PREGNANCY &&
        (prediction.phase == CyclePhase.PERIOD ||
            prediction.phase == CyclePhase.LATE ||
            periodLogs.any { it.dateEpochDay == today.toEpochDay() } ||
            flow != null)

    val stepsTotal = 4 + if (flowApplicable) 1 else 0 // mood, sleep, water, note (+flow)
    val stepsDone = listOf(
        mood.isNotEmpty(),
        sleep != null,
        water > 0,
        note.isNotBlank(),
        if (flowApplicable) flow != null else false,
    ).count { it }
    val moonFraction = if (completed) 1f
        else stepsDone.toFloat() / stepsTotal.coerceAtLeast(1)

    val affirmation = Content.affirmations.takeIf { it.isNotEmpty() }?.let { list ->
        list[((today.toEpochDay() % list.size) + list.size).toInt() % list.size]
    }
    val forecast = if (settings.mode == Mode.PREGNANCY) {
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
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth()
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
                    onClose = onDismiss,
                )
                return@Column
            }

            Eyebrow("Evening check-in")
            Spacer(Modifier.height(16.dp))
            FillingMoon(
                fraction = moonFraction,
                description = "Moon $stepsDone of $stepsTotal steps complete",
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Sixty seconds, then rest.",
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (touched) "Saved as you go — closing loses nothing."
                else "Tap what fits. Skip anything; rest days count kindly.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))

            if (!hydrated) {
                MoonDots()
                Spacer(Modifier.height(12.dp))
                Text(
                    "Opening tonight's page…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                TextButton(onClick = onDismiss) { Text("Not tonight", color = Brand.RoseSoft) }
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
                    autosave(flowNow = next)
                }
                if (prediction.phase == CyclePhase.LATE) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "If your period has started, marking it from Home helps " +
                            "predictions learn. No rush, no scolding either way.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(140) },
                placeholder = { Text("Anything your future self should know…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
            )

            affirmation?.let {
                Spacer(Modifier.height(24.dp))
                Eyebrow("To keep tonight", Brand.Violet)
                Spacer(Modifier.height(8.dp))
                Text(
                    "“${it.text}”",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(24.dp))
            Text(
                forecast,
                style = MaterialTheme.typography.bodyMedium,
                color = Brand.Apricot,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                streak.message,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))
            RosePillButton("Rest now") {
                // Flush any pending note before the bloom.
                if (note != hydratedNote) {
                    autosave(noteNow = note)
                    hydratedNote = note
                }
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                completed = true
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onDismiss) {
                Text("Not tonight", color = Brand.RoseSoft)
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
    Spacer(Modifier.height(10.dp))
    Text(
        if (touched) "Logged, kept on your phone, and already teaching Selvane your rhythm."
        else "Nothing logged, nothing owed. The moon will be here tomorrow.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
        color = Brand.Apricot,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        streakMessage,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(28.dp))
    RosePillButton("Close", onClick = onClose)
}

/** Moon that fills left-to-right as ritual steps complete; full = bloom. */
@Composable
private fun FillingMoon(fraction: Float, description: String, sizeDp: Int = 72) {
    val clamped = fraction.coerceIn(0f, 1f)
    Canvas(
        Modifier.size(sizeDp.dp).semantics { contentDescription = description }
    ) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        // Halo when full
        if (clamped >= 1f) {
            drawCircle(Brand.Apricot.copy(alpha = 0.18f), radius = radius, center = center)
        }
        drawCircle(Brand.PlumDeep, radius = radius * 0.82f, center = center)
        clipRect(
            left = center.x - radius * 0.82f,
            top = 0f,
            right = center.x - radius * 0.82f + radius * 1.64f * clamped,
            bottom = size.height,
        ) {
            drawCircle(Brand.Apricot, radius = radius * 0.82f, center = center)
        }
        drawCircle(
            color = Brand.RoseGold.copy(alpha = 0.7f),
            radius = radius * 0.82f,
            center = center,
            style = Stroke(width = 1.5.dp.toPx()),
        )
        // A few deterministic stars around the moon
        listOf(0.08f to 0.22f, 0.92f to 0.30f, 0.85f to 0.82f, 0.15f to 0.78f)
            .forEachIndexed { i, (fx, fy) ->
                drawCircle(
                    color = Brand.Ivory.copy(alpha = 0.35f + 0.1f * (i % 3)),
                    radius = 1.6.dp.toPx(),
                    center = Offset(size.width * fx, size.height * fy),
                )
            }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
    Spacer(Modifier.height(10.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipGrid(options: List<String>, selected: Set<String>, onTap: (String) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        options.forEach { option ->
            val isSelected = option in selected
            Box(
                Modifier.clip(RoundedCornerShape(50))
                    .background(if (isSelected) Brand.RoseGold else Brand.PlumDeep)
                    .border(
                        1.dp,
                        if (isSelected) Brand.RoseGold else Brand.Violet.copy(alpha = 0.4f),
                        RoundedCornerShape(50),
                    )
                    .clickable { onTap(option) }
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .semantics {
                        contentDescription =
                            "$option${if (isSelected) ", selected" else ""}"
                    },
            ) {
                Text(
                    option,
                    color = if (isSelected) Brand.PlumInk else Brand.Ivory,
                    style = MaterialTheme.typography.labelLarge,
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
            .clip(RoundedCornerShape(28.dp))
            .background(Brand.PlumDeep.copy(alpha = 0.55f))
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(3.dp))
            Text(valueText, style = MaterialTheme.typography.titleMedium)
            if (clearLabel != null) {
                Text(
                    "Clear",
                    color = Brand.RoseSoft,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier
                        .clickable(onClick = onClear)
                        .padding(top = 4.dp)
                        .semantics { contentDescription = clearLabel },
                )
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
            .background(Brand.PlumDeep.copy(alpha = if (enabled) 1f else 0.4f))
            .border(1.dp, Brand.Violet.copy(alpha = 0.35f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) Brand.RoseSoft else Brand.MutedPlum,
        )
    }
}
