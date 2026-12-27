package app.cycleoffline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.cycleoffline.R
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cycleoffline.data.Articles
import app.cycleoffline.data.ConsultContent
import app.cycleoffline.data.ConsultGuide
import app.cycleoffline.data.DailyContent
import app.cycleoffline.data.Guides
import app.cycleoffline.data.LongArticle
import app.cycleoffline.data.PersonalAnswers
import app.cycleoffline.data.Symptoms67
import app.cycleoffline.data.insightHints
import app.cycleoffline.data.PeriodStartUndo
import app.cycleoffline.data.Repository
import app.cycleoffline.health.CyclePhase
import app.cycleoffline.health.CyclePrediction
import app.cycleoffline.health.GestationalAge
import app.cycleoffline.health.PredictionConfidence
import app.cycleoffline.reminders.ReminderPreferences
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.cos
import kotlin.math.sin

/**
 * Selvane Home — one glance (Wave 1+2, Stream A).
 * Order is the daily loop, not a poster: day truth, primary actions above
 * the fold (Period started with inline Undo/Yesterday/flow, Log today,
 * honest quick-log chips), "Your body said", evening check-in, then the
 * moonphase ring with prediction range + basis, insight, guides.
 * Hard days are first-class: late period, TTC fertile/TWW/negative month,
 * pregnancy summary with Baby & Mom tools one tap away.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: Settings,
    prediction: CyclePrediction,
    gestational: GestationalAge,
    dueDate: LocalDate?,
    repo: Repository,
    hasCycles: Boolean,
    onMode: (Mode) -> Unit,
    onLog: (category: String?) -> Unit,
    onWellbeing: () -> Unit,
    onCalendar: () -> Unit,
    onProfile: () -> Unit,
    onDiscover: () -> Unit,
    onBabyMom: () -> Unit,
    onPregnancyEnded: () -> Unit,
    onPositiveTest: () -> Unit,
    onDueDateChange: (LocalDate) -> Unit = {},
    exploreMode: Boolean = false,
    personalAnswers: PersonalAnswers = PersonalAnswers(),
    onOpenQuestions: () -> Unit = {},
    onOpenConsult: () -> Unit = {},
    onReaderOpenChanged: (Boolean) -> Unit = {},
    todaySymptoms: String = "",
) {
    val today = LocalDate.now()
    val scope = rememberCoroutineScope()
    val realPeriodLogs by repo.periodLogs.collectAsState(initial = emptyList())
    val demoPeriodLogs by repo.periodLogsIncludingDemo.collectAsState(initial = emptyList())
    val periodLogs = if (exploreMode) demoPeriodLogs else realPeriodLogs
    val todayFlow = periodLogs.firstOrNull { it.dateEpochDay == today.toEpochDay() }?.flow

    var periodUndo by remember { mutableStateOf<PeriodStartUndo?>(null) }
    var editStartCard by remember { mutableStateOf(false) }
    var flowChoice by remember { mutableStateOf<String?>(null) }
    var showTestSheet by remember { mutableStateOf(false) }
    var testAck by remember { mutableStateOf<String?>(null) }
    var showWhy by remember { mutableStateOf(false) }
    var showFlowSheet by remember { mutableStateOf(false) }
    var showEvening by remember { mutableStateOf(false) }
    var lateDismissed by remember(prediction.cycleStart) { mutableStateOf(false) }
    var ttcAckDismissed by remember(prediction.cycleStart) { mutableStateOf(false) }
    var insightExpanded by remember { mutableStateOf(false) }
    var openArticle by remember { mutableStateOf<LongArticle?>(null) }
    val homeContext = LocalContext.current
    var savedArticleIds by remember {
        mutableStateOf(SavedArticlesPrefs.load(homeContext))
    }
    var checklistDismissed by remember {
        mutableStateOf(
            runCatching {
                homeContext.getSharedPreferences("selvane_home", android.content.Context.MODE_PRIVATE)
                    .getBoolean("checklistDismissed", false)
            }.getOrDefault(false),
        )
    }

    val startedToday = hasCycles && prediction.cycleStart == today
    val isPregnancy = settings.mode == Mode.PREGNANCY

    fun logPeriodStart(date: LocalDate) {
        scope.launch {
            periodUndo = repo.logPeriodStart(date, settings.periodLength, flowChoice)
            editStartCard = true
            lateDismissed = false
        }
    }

    // One-pane reading: report reader state so App hides the tab bar;
    // hoisted list state restores exact scroll position on back.
    val homeListState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(openArticle) { onReaderOpenChanged(openArticle != null) }
    openArticle?.let { article ->
        ArticleReader(
            article = article,
            related = Articles.related(article),
            saved = article.id in savedArticleIds,
            onToggleSaved = {
                savedArticleIds = if (article.id in savedArticleIds)
                    savedArticleIds - article.id else savedArticleIds + article.id
                SavedArticlesPrefs.save(homeContext, savedArticleIds)
            },
            onOpenRelated = { openArticle = it },
            onBack = { openArticle = null },
        )
        return
    }

    LazyColumn(state = homeListState, modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(24.dp))
            Text(
                today.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) +
                    if (settings.userName.isNotBlank()) " · ${settings.userName}" else "",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                headlineFor(settings, prediction, gestational, hasCycles),
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(Modifier.height(20.dp))
        }

        if (isPregnancy) {
            item {
                Box(Modifier.fillMaxWidth().clip(Radius.Panel)) {
                    HeroBackground(
                        backgroundIdFor(settings.mode, prediction.phase, gestational.trimester),
                        Modifier.matchParentSize(),
                        artId = artIdFor(settings.mode, prediction.phase, gestational.trimester),
                    )
                    PregnancySummaryCard(gestational, dueDate, onBabyMom, onDueDateChange)
                }
                Spacer(Modifier.height(16.dp))
                PrimaryLogRow(
                    showPeriodStart = false,
                    startedToday = false,
                    onPeriodStarted = {},
                    onLog = { onLog(null) },
                )
                Spacer(Modifier.height(12.dp))
                QuickLogChips(settings, onLog) { showFlowSheet = true }
                Spacer(Modifier.height(16.dp))
                BodySaidCard(repo, settings, prediction)
                Spacer(Modifier.height(12.dp))
                EveningCheckInCard { showEvening = true }
                Spacer(Modifier.height(16.dp))
                BabyMomToolsCard(onBabyMom)
            }
        } else {
            item {
                if (!hasCycles) {
                    EmptyCycleCard()
                    Spacer(Modifier.height(16.dp))
                }
                // Late / due: the most anxious moment gets a calm card, apricot, never alarm red.
                if (hasCycles && prediction.isDueOrLate && !lateDismissed && !startedToday) {
                    LatePeriodCard(
                        settings = settings,
                        prediction = prediction,
                        onPeriodStarted = { logPeriodStart(today) },
                        onTookTest = { showTestSheet = true },
                        onNotYet = { lateDismissed = true },
                    )
                    Spacer(Modifier.height(16.dp))
                } else if (hasCycles && prediction.isDueOrLate && lateDismissed && !startedToday) {
                    Text(
                        "No rush. The estimate stays here whenever you're ready.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                }

                // Primary actions, above the fold.
                PrimaryLogRow(
                    showPeriodStart = true,
                    startedToday = startedToday,
                    onPeriodStarted = {
                        if (startedToday) editStartCard = true else logPeriodStart(today)
                    },
                    onLog = { onLog(null) },
                )
                Spacer(Modifier.height(12.dp))
                QuickLogChips(settings, onLog) { showFlowSheet = true }

                // Inline confirmation: Undo / Yesterday / flow intensity.
                if (editStartCard && (periodUndo != null || startedToday)) {
                    Spacer(Modifier.height(12.dp))
                    PeriodLoggedCard(
                        loggedDate = periodUndo?.date ?: prediction.cycleStart,
                        today = today,
                        flow = flowChoice ?: todayFlow,
                        canUndo = periodUndo != null,
                        onFlow = { flow ->
                            flowChoice = flow
                            val date = periodUndo?.date ?: prediction.cycleStart
                            scope.launch { repo.setFlowForDay(date, flow) }
                        },
                        onYesterday = {
                            val undo = periodUndo
                            scope.launch {
                                if (undo != null) repo.undoPeriodStart(undo)
                                periodUndo = repo.logPeriodStart(
                                    today.minusDays(1), settings.periodLength, flowChoice,
                                )
                            }
                        },
                        onUndo = {
                            val undo = periodUndo
                            periodUndo = null
                            editStartCard = false
                            if (undo != null) scope.launch { repo.undoPeriodStart(undo) }
                        },
                        onDone = { editStartCard = false },
                    )
                }

                // TTC negative month: acknowledge, never score.
                if (settings.mode == Mode.TTC && hasCycles &&
                    prediction.phase == CyclePhase.PERIOD && prediction.cycleDay <= 5 &&
                    !ttcAckDismissed
                ) {
                    Spacer(Modifier.height(12.dp))
                    TtcNewCycleCard(
                        onKeepTrying = { ttcAckDismissed = true },
                        onTakeBreak = { ttcAckDismissed = true; onMode(Mode.PERIOD) },
                    )
                }

                testAck?.let { ack ->
                    Spacer(Modifier.height(12.dp))
                    QuietCard(accent = Brand.Apricot) {
                        Text(ack, style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { testAck = null }) { Text("Thank you") }
                    }
                }

                Spacer(Modifier.height(16.dp))
                BodySaidCard(repo, settings, prediction)
                Spacer(Modifier.height(12.dp))
                EveningCheckInCard { showEvening = true }
            }

            if (hasCycles) {
                item {
                    Spacer(Modifier.height(20.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(Radius.Panel)
                    ) {
                        HeroBackground(
                            backgroundIdFor(settings.mode, prediction.phase, gestational.trimester),
                            Modifier.matchParentSize(),
                            artId = artIdFor(settings.mode, prediction.phase, gestational.trimester),
                        )
                        Column(Modifier.padding(vertical = 16.dp)) {
                    OrbitalRing(settings, prediction)
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LegendDot(Brand.RoseGold, "Period")
                        Spacer(Modifier.size(16.dp))
                        LegendDot(Brand.Violet, "Fertile window")
                        Spacer(Modifier.size(16.dp))
                        LegendDot(Brand.Apricot, if (prediction.isLate) "Late" else "Today")
                    }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        InfoCard(
                            title = if (prediction.isDueOrLate) "Period expected" else "Next period",
                            value = rangeLabel(prediction),
                            sub = nextPeriodSub(prediction),
                            subColor = if (prediction.isLate) Brand.Apricot else Brand.RoseGold,
                            modifier = Modifier.weight(1f).clickable { showWhy = true },
                        )
                        InfoCard(
                            title = "Fertile window",
                            value = "${prediction.fertileStart.format(shortFmt)} – ${prediction.fertileEnd.format(shortFmt)}",
                            sub = "ovulation est. ${prediction.ovulationDay.format(shortFmt)}",
                            subColor = Brand.Violet,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            basisLabel(prediction),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { showWhy = true }) { Text("Why this date?") }
                    }
                    if (settings.mode == Mode.PERIOD) {
                        Text(
                            "Estimates only — not contraception or medical advice.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            // TTC states: fertile hero / two-week wait.
            if (settings.mode == Mode.TTC && hasCycles) {
                item {
                    Spacer(Modifier.height(16.dp))
                    when {
                        prediction.phase == CyclePhase.FERTILE ||
                            prediction.phase == CyclePhase.OVULATION ->
                            FertileHeroCard(prediction, onLog)
                        prediction.phase == CyclePhase.LUTEAL &&
                            (prediction.daysSinceOvulation ?: -1) >= 1 ->
                            TwoWeekWaitCard(prediction)
                        else -> Unit
                    }
                }
            }
        }

        item {
            // Setup checklist (Wave F): gentle first-week steps, hidden
            // once done or dismissed (dismissal persisted). Never gating.
            val reminderState = remember { ReminderPreferences.read(homeContext) }
            val anyReminderOn = settings.remindPeriod || settings.remindFertile ||
                settings.remindDaily || reminderState.affirmationEnabled ||
                reminderState.habitEnabled || reminderState.eveningEnabled ||
                (isPregnancy && reminderState.weeklyEnabled)
            val backupDone = remember {
                runCatching {
                    homeContext.getSharedPreferences("vault", android.content.Context.MODE_PRIVATE)
                        .getLong("lastExportEpochDay", -1L) >= 0
                }.getOrDefault(false)
            }
            val checklistItems = listOf(
                SetupChecklistItem(
                    "personalize",
                    stringResource(R.string.home_setup_personalize_title),
                    stringResource(R.string.home_setup_personalize_body),
                    done = personalAnswers.settled,
                ),
                SetupChecklistItem(
                    "reminders",
                    stringResource(R.string.home_setup_reminders_title),
                    stringResource(R.string.home_setup_reminders_body),
                    done = anyReminderOn,
                ),
                SetupChecklistItem(
                    "backup",
                    stringResource(R.string.home_setup_backup_title),
                    stringResource(R.string.home_setup_backup_body),
                    done = backupDone,
                ),
                SetupChecklistItem(
                    "lock",
                    stringResource(R.string.home_setup_lock_title),
                    stringResource(R.string.home_setup_lock_body),
                    done = settings.biometricUnlock || settings.discreetMode,
                ),
            )
            if (!checklistDismissed && checklistItems.any { !it.done }) {
                Spacer(Modifier.height(16.dp))
                HomeSetupChecklist(
                    items = checklistItems,
                    onItemClick = { item ->
                        when (item.id) {
                            "personalize" -> onOpenQuestions()
                            else -> onProfile()
                        }
                    },
                    onDismiss = {
                        checklistDismissed = true
                        runCatching {
                            homeContext.getSharedPreferences(
                                "selvane_home", android.content.Context.MODE_PRIVATE,
                            ).edit().putBoolean("checklistDismissed", true).apply()
                        }
                    },
                )
            }

            // Story / insight rail (Wave F): her answers reflected back,
            // plus guide cards. Cards navigate by id.
            val railCards = buildList {
                insightHints(personalAnswers).take(3).forEachIndexed { i, hint ->
                    add(RailCard("hint-$i", "Noticing, gently", hint))
                }
                Guides.all.take(3).forEach { guide ->
                    add(RailCard(guide.id, "Guide", guide.title, guide.subtitle))
                }
            }
            if (railCards.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                StoryInsightRail(
                    title = stringResource(R.string.home_rail_insights_title),
                    cards = railCards,
                    onCardClick = { card ->
                        if (card.id.startsWith("hint-")) onOpenQuestions() else onDiscover()
                    },
                )
            }

            // Symptom-based reading: only when something is logged today.
            val symptomArticles = remember(todaySymptoms) {
                todaySymptoms.split(",").map { it.trim() }
                    .filter { it.isNotBlank() }
                    .flatMap { label ->
                        Symptoms67.byLabel(label)
                            ?.let { Articles.forSymptom(it) } ?: emptyList()
                    }
                    .distinctBy { it.id }.take(3)
            }
            if (symptomArticles.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Eyebrow("Reading for what you logged")
                symptomArticles.forEach { article ->
                    ArticleRow(article = article, onClick = { openArticle = article })
                }
            }

            Spacer(Modifier.height(16.dp))
            // Daily note (Wave C): one distinct note per pregnancy day,
            // phase note per cycle day. Replaces the old generic insight.
            val dailyNote = if (isPregnancy) {
                DailyContent.pregnancyDay(
                    (gestational.weeks * 7 + gestational.days + 1).coerceIn(1, 294),
                )
            } else {
                DailyContent.phaseNote(
                    (if (settings.mode == Mode.TTC) "ttc_" else "") + prediction.phase.name,
                    prediction.cycleDay.coerceAtLeast(1),
                )
            }
            Card(
                Modifier.fillMaxWidth(),
                shape = Radius.Card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(Modifier.padding(Space.Card)) {
                    Text(
                        stringResource(R.string.home_daily_note),
                        color = Brand.Apricot,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(dailyNote.title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        dailyNote.body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = if (insightExpanded) Int.MAX_VALUE else 3,
                    )
                    if (insightExpanded) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            dailyNote.tip,
                            color = Brand.Apricot,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    TextButton(onClick = { insightExpanded = !insightExpanded }) {
                        Text(if (insightExpanded) "Read less" else "Read more")
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            // Ask Selvane in one tap from Home (Wave E consult library).
            QuietCard(accent = Brand.RoseGold, onClick = onOpenConsult) {
                Text(
                    stringResource(R.string.consult_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${ConsultContent.nodes.size + ConsultGuide.all.size} written answers, " +
                        "kept on this phone. " + stringResource(R.string.consult_not_ai),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
            }
            Spacer(Modifier.height(12.dp))
            QuietCard(accent = Brand.Violet, onClick = onDiscover) {
                Text("Guides that work offline", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Short reads for your phase — no account, no feed, no noise.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (isPregnancy) {
                Spacer(Modifier.height(20.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = onPregnancyEnded) {
                        Text(
                            "If your pregnancy has ended, or your baby has arrived…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            PrivacyNote()
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showEvening) {
        EveningCheckInSheet(repo, settings, prediction) { showEvening = false }
    }
    if (showWhy) {
        WhyThisDateSheet(settings, prediction) { showWhy = false }
    }
    if (showFlowSheet) {
        FlowSheet(
            todayFlow = todayFlow,
            startedToday = startedToday,
            onPick = { flow ->
                scope.launch { repo.setFlowForDay(today, flow) }
                showFlowSheet = false
            },
            onDismiss = { showFlowSheet = false },
        )
    }
    if (showTestSheet) {
        PregnancyTestSheet(
            settings = settings,
            prediction = prediction,
            onResult = { result ->
                showTestSheet = false
                scope.launch {
                    repo.appendDayNote(today, "Took a pregnancy test — $result")
                }
                when (result) {
                    "positive" -> onPositiveTest()
                    "negative" -> testAck =
                        "Thank you for trusting Selvane with that. A negative today " +
                            "isn't always the final word — if your period still hasn't " +
                            "arrived in two or three days, testing again with first " +
                            "morning urine gives a clearer answer. Whatever you're " +
                            "feeling about it is allowed here."
                    else -> testAck =
                        "Noted, quietly. Whenever you do test, first morning urine " +
                            "and a few days past the expected date give the clearest answer."
                }
            },
            onDismiss = { showTestSheet = false },
        )
    }
}

// ---- Copy helpers ----

private fun headlineFor(
    settings: Settings,
    prediction: CyclePrediction,
    gestational: GestationalAge,
    hasCycles: Boolean,
): String = when {
    settings.mode == Mode.PREGNANCY -> "Week ${gestational.weeks} · ${gestational.daysUntilDue} days to go"
    !hasCycles -> "Let's find your rhythm"
    prediction.daysLate == 1 -> "Your period is a day late"
    prediction.daysLate > 1 -> "Your period is ${prediction.daysLate} days late"
    prediction.isExpectedToday -> "Your period is expected today"
    else -> "Day ${prediction.cycleDay} · ${phaseLabel(prediction.phase)}"
}

private fun rangeLabel(p: CyclePrediction): String =
    if (p.earliestNextPeriod == p.latestNextPeriod) p.mostLikelyNextPeriod.format(shortFmt)
    else "${p.earliestNextPeriod.format(shortFmt)} – ${p.latestNextPeriod.format(shortFmt)}"

private fun nextPeriodSub(p: CyclePrediction): String = when {
    p.daysLate == 1 -> "expected ${p.mostLikelyNextPeriod.format(shortFmt)} · 1 day ago"
    p.daysLate > 1 -> "expected ${p.mostLikelyNextPeriod.format(shortFmt)} · ${p.daysLate} days ago"
    p.isExpectedToday -> "most likely today"
    p.daysUntilNextPeriod == 1L -> "most likely tomorrow"
    else -> "most likely ${p.mostLikelyNextPeriod.format(shortFmt)} · in ${p.daysUntilNextPeriod} days"
}

private fun basisLabel(p: CyclePrediction): String = when {
    p.basisCycleCount == 0 ->
        "Early estimate — it sharpens after your next period."
    p.basisCycleCount == 1 ->
        "Based on 1 completed cycle — still an early estimate."
    else -> {
        val typical = if (p.typicalCycleMinDays != null && p.typicalCycleMaxDays != null)
            ", usually ${p.typicalCycleMinDays}–${p.typicalCycleMaxDays} days" else ""
        "Based on ${p.basisCycleCount} cycles$typical."
    }
}


// ---- Building blocks ----

@Composable
private fun QuietCard(
    accent: Color,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card),
        shape = Radius.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(Space.Card)) { content() }
    }
}

@Composable
private fun PrimaryLogRow(
    showPeriodStart: Boolean,
    startedToday: Boolean,
    onPeriodStarted: () -> Unit,
    onLog: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showPeriodStart) {
            Button(
                onClick = onPeriodStarted,
                modifier = Modifier.weight(1.15f).height(56.dp),
                shape = Radius.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (startedToday) Brand.PlumDeep else Brand.RoseGold,
                    contentColor = if (startedToday) Brand.RoseSoft else Brand.PlumInk,
                ),
            ) {
                Text(
                    "Period started",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        OutlinedButton(
            onClick = onLog,
            modifier = Modifier.weight(1f).height(56.dp),
            shape = Radius.Control,
        ) {
            Text("+  Log today", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Chips that do what they say: each opens logging pre-filtered to that category. */
@Composable
private fun QuickLogChips(settings: Settings, onLog: (String?) -> Unit, onFlow: () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = false, onClick = { onLog("Mood") }, label = { Text("Mood") })
        FilterChip(selected = false, onClick = { onLog("Body") }, label = { Text("Body") })
        if (settings.mode == Mode.TTC) {
            FilterChip(selected = false, onClick = { onLog("Discharge") }, label = { Text("Discharge") })
        }
        FilterChip(selected = false, onClick = { onLog("Sleep") }, label = { Text("Sleep") })
        if (settings.mode != Mode.PREGNANCY) {
            FilterChip(selected = false, onClick = onFlow, label = { Text("Flow") })
        }
    }
}

@Composable
private fun EveningCheckInCard(onClick: () -> Unit) {
    QuietCard(accent = Brand.Apricot, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(SelvaneIcons.Moon, contentDescription = null, tint = Brand.Apricot, modifier = Modifier.size(28.dp))
            Spacer(Modifier.size(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Evening check-in", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Sixty quiet seconds to close the day.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text("›", color = Brand.Apricot, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun EmptyCycleCard() {
    QuietCard(accent = Brand.RoseGold) {
        Text("No cycles logged yet", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "When your period starts, tap Period started and Selvane begins " +
                "learning your rhythm. Until then, dates here are early estimates only.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun LatePeriodCard(
    settings: Settings,
    prediction: CyclePrediction,
    onPeriodStarted: () -> Unit,
    onTookTest: () -> Unit,
    onNotYet: () -> Unit,
) {
    val title = when {
        prediction.isExpectedToday -> "Expected today"
        prediction.daysLate == 1 -> "A day later than expected"
        else -> "${prediction.daysLate} days later than expected"
    }
    val body = buildString {
        append("We expected your period around ${prediction.mostLikelyNextPeriod.format(shortFmt)}")
        append(" (usually ${rangeLabel(prediction)}). ")
        append(
            if (settings.mode == Mode.TTC)
                "Waiting like this is genuinely hard. Bodies also shift for ordinary " +
                    "reasons — stress, travel, illness, a late ovulation. Whatever " +
                    "today holds, you don't have to hold it alone."
            else
                "Cycles shift for ordinary reasons — stress, travel, illness, " +
                    "hormones. Nothing here is an alarm; it's just your body, " +
                    "on its own timing."
        )
    }
    QuietCard(accent = Brand.Apricot) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Brand.Apricot)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onPeriodStarted,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = Radius.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Brand.RoseGold, contentColor = Brand.PlumInk,
                ),
            ) { Text("Period started", style = MaterialTheme.typography.labelLarge) }
            OutlinedButton(
                onClick = onTookTest,
                modifier = Modifier.weight(1f).height(52.dp),
                shape = Radius.Control,
            ) { Text("Took a test", style = MaterialTheme.typography.labelLarge) }
        }
        TextButton(onClick = onNotYet) { Text("Not yet — just waiting") }
    }
}

@Composable
private fun PeriodLoggedCard(
    loggedDate: LocalDate,
    today: LocalDate,
    flow: String?,
    canUndo: Boolean,
    onFlow: (String) -> Unit,
    onYesterday: () -> Unit,
    onUndo: () -> Unit,
    onDone: () -> Unit,
) {
    QuietCard(accent = Brand.RoseGold) {
        Text(
            if (loggedDate == today) "Day 1, logged. Rest where you can."
            else "Logged as starting ${loggedDate.format(shortFmt)}. Rest where you can.",
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            if (loggedDate == today) "Flow today" else "Flow on the first day",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("spotting", "light", "medium", "heavy").forEach { f ->
                FilterChip(
                    selected = flow == f,
                    onClick = { onFlow(f) },
                    label = { Text(f.replaceFirstChar { it.uppercase() }) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loggedDate == today) {
                TextButton(onClick = onYesterday) { Text("It started yesterday") }
            } else Spacer(Modifier.size(1.dp))
            Row {
                if (canUndo) TextButton(onClick = onUndo) { Text("Undo") }
                TextButton(onClick = onDone) { Text("Done") }
            }
        }
    }
}

@Composable
private fun TtcNewCycleCard(onKeepTrying: () -> Unit, onTakeBreak: () -> Unit) {
    QuietCard(accent = Brand.Violet) {
        Text("A new cycle", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "I'm sorry this month didn't bring the news you were hoping for. " +
                "Nothing you did or didn't do caused that. Rest first — the " +
                "next window will be here when you are.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onKeepTrying,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = Radius.Control,
            ) { Text("Keep trying", style = MaterialTheme.typography.labelLarge) }
            TextButton(onClick = onTakeBreak, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Pause trying")
            }
        }
    }
}

@Composable
private fun FertileHeroCard(prediction: CyclePrediction, onLog: (String?) -> Unit) {
    val dayOfWindow = (ChronoUnit.DAYS.between(prediction.fertileStart, LocalDate.now()) + 1)
        .toInt().coerceIn(1, 7)
    val chance = when (prediction.conceptionLevel) {
        3 -> "Chance is at its highest around today (estimate only)."
        2 -> "Chance is higher in these days (estimate only)."
        else -> "The window is opening (estimate only)."
    }
    QuietCard(accent = Brand.Violet) {
        Text("Fertile window · day $dayOfWindow", style = MaterialTheme.typography.titleLarge, color = Brand.Violet)
        Spacer(Modifier.height(8.dp))
        Text(
            "Ovulation is estimated ${prediction.ovulationDay.format(shortFmt)}. $chance " +
                "Every other day is plenty — timing doesn't need to be perfect, " +
                "and neither do you.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = false, onClick = { onLog("Discharge") }, label = { Text("Log discharge") })
            FilterChip(selected = false, onClick = { onLog("Intimacy") }, label = { Text("Log intimacy") })
        }
    }
}

@Composable
private fun TwoWeekWaitCard(prediction: CyclePrediction) {
    val dso = prediction.daysSinceOvulation ?: 0
    val guidance = when {
        dso <= 6 -> "Too early for a test to tell you anything — a negative now " +
            "would only be noise. Rest, and let the days pass."
        dso <= 9 -> "Still early. Symptoms in this stretch can't reliably tell " +
            "you either way, however loudly they seem to speak."
        dso <= 13 -> "An early test might work from here, but first morning urine " +
            "on or after ${prediction.mostLikelyNextPeriod.format(shortFmt)} " +
            "gives the clearest answer."
        else -> "A test from today should be reliable with first morning urine."
    }
    QuietCard(accent = Brand.Violet) {
        Text("Two-week wait · day $dso", style = MaterialTheme.typography.titleLarge, color = Brand.Violet)
        Spacer(Modifier.height(8.dp))
        Text(
            "$dso days since ovulation was estimated. $guidance",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Period expected around ${prediction.mostLikelyNextPeriod.format(shortFmt)} " +
                "(${rangeLabel(prediction)}).",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun PregnancySummaryCard(
    gestational: GestationalAge,
    dueDate: LocalDate?,
    onBabyMom: () -> Unit,
    onDueDateChange: (LocalDate) -> Unit = {},
) {
    // Text sits directly on the scrimmed hero art — no opaque card competing
    // with the one bright element (unslop v0.4.6). The summary block is the
    // Baby-and-you target; the due-date action sits below it, unmerged, so
    // TalkBack sees two distinct actions.
    var showDuePicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val appointment = remember(dueDate) {
        ReminderPreferences.read(context).appointment
    }
    Column(Modifier.fillMaxWidth().padding(Space.Card)) {
        Column(
            Modifier.fillMaxWidth()
                .clickable(onClick = onBabyMom)
                .semantics(mergeDescendants = true) {
                    contentDescription =
                        "Week ${gestational.weeks}, ${gestational.daysUntilDue} days to go. Open baby and you"
                    role = Role.Button
                },
        ) {
            Eyebrow("Baby and you")
            Spacer(Modifier.height(12.dp))
            Text(
                "Week ${gestational.weeks} · day ${gestational.days + 1} of the week",
                style = MaterialTheme.typography.headlineMedium.tabular(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                buildString {
                    append("${gestational.daysUntilDue} days to go")
                    if (dueDate != null)
                        append(" · estimated due date ${dueDate.format(dateFmt)}")
                    append(". A steady day is a good day.")
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge.tabular(),
            )
            if (appointment != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Appointment ${appointment.toLocalDate().format(dateFmt)} at " +
                        "%02d:%02d".format(appointment.hour, appointment.minute),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
            }
        }
        TextButton(
            onClick = { showDuePicker = true },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                "Change estimated due date",
                color = Brand.RoseSoft,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
    if (showDuePicker) {
        DueDatePickerDialog(
            initialDue = dueDate,
            onDismiss = { showDuePicker = false },
            onPick = { due -> showDuePicker = false; onDueDateChange(due) },
        )
    }
}

@Composable
private fun BabyMomToolsCard(onBabyMom: () -> Unit) {
    QuietCard(accent = Brand.RoseGold, onClick = onBabyMom) {
        Text("Baby and you", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Kick counter, weight, to-dos, names and letters — all in one place, " +
                "one tap away in the tab below.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.size(8.dp))
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun InfoCard(
    title: String, value: String, sub: String,
    subColor: Color, modifier: Modifier = Modifier,
) {
    Card(
        modifier,
        shape = Radius.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxHeight().padding(Space.Card)) {
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(Space.Xs))
            Text(value, style = MaterialTheme.typography.titleLarge.tabular(), maxLines = 2)
            Spacer(Modifier.height(8.dp))
            Text(sub, color = subColor, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ---- Sheets ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WhyThisDateSheet(settings: Settings, prediction: CyclePrediction, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text("Why this date?", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            Text(
                "Most likely ${prediction.mostLikelyNextPeriod.format(dateFmt)}, " +
                    "within ${rangeLabel(prediction)}.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                when {
                    prediction.basisCycleCount == 0 ->
                        "This is an early estimate from your set cycle length of " +
                            "${prediction.cycleLengthUsed} days. Log your next period " +
                            "start and Selvane starts learning your own rhythm."
                    !settings.smartCalculate ->
                        "Using your set cycle length of ${prediction.cycleLengthUsed} days. " +
                            basisLabel(prediction) +
                            " Turn on \"learn from my history\" in Profile to let your cycles set the date."
                    else -> basisLabel(prediction) +
                        " The window is your own usual range, not a guess dressed as a date."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (prediction.excludedCycleCount > 0) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "${prediction.excludedCycleCount} past " +
                        (if (prediction.excludedCycleCount == 1) "cycle was" else "cycles were") +
                        " much longer or shorter than your usual pattern. " +
                        (if (prediction.excludedCycleCount == 1) "It's" else "They're") +
                        " set aside for the average so one unusual month doesn't skew " +
                        "everything — but the window above is widened because of " +
                        (if (prediction.excludedCycleCount == 1) "it." else "them.") +
                        " Nothing is hidden from you.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Pattern: " + when (prediction.confidence) {
                    PredictionConfidence.HIGH -> "high — a regular pattern over several cycles."
                    PredictionConfidence.MEDIUM -> "medium — a pattern is forming."
                    PredictionConfidence.LOW -> "low for now — more logged cycles will sharpen it."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "All dates are estimates from your logged history on this phone. " +
                    "They are not contraception or medical advice.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(20.dp))
            RosePillButton("Got it", onClick = onDismiss)
            Spacer(Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FlowSheet(
    todayFlow: String?,
    startedToday: Boolean,
    onPick: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text("Flow today", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                if (startedToday) "Day 1 of your period. How is the flow?"
                else "This logs flow for today only. If your period has started, " +
                    "use Period started so predictions learn from it.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("spotting", "light", "medium", "heavy").forEach { f ->
                    FilterChip(
                        selected = todayFlow == f,
                        onClick = { onPick(f) },
                        label = { Text(f.replaceFirstChar { it.uppercase() }) },
                    )
                }
            }
            if (todayFlow != null) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { onPick(null) }) { Text("Clear today's flow") }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PregnancyTestSheet(
    settings: Settings,
    prediction: CyclePrediction,
    onResult: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val guidance = when {
        prediction.isExpectedToday ->
            "A test today can work, though a few more days make it surer. " +
                "First morning urine is clearest."
        prediction.daysLate in 1..6 ->
            "Most tests are reliable by now, especially with first morning urine."
        prediction.daysLate in 7..13 ->
            "A test now should be reliable. If it's negative and your period " +
                "still hasn't arrived in a week, a clinician can help you " +
                "understand what's happening."
        prediction.daysLate >= 14 ->
            "Two weeks past the expected date is worth a test now, and a " +
                "conversation with a clinician either way — not because " +
                "something is necessarily wrong, but because you deserve answers."
        else -> "First morning urine gives the clearest answer."
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text("Took a test", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Text(guidance, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                "Whatever it said stays only on this phone, in today's note.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(20.dp))
            RosePillButton("It was positive") { onResult("positive") }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { onResult("negative") },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = Radius.Control,
            ) { Text("It was negative", style = MaterialTheme.typography.labelLarge) }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = { onResult("not taken yet") }) {
                    Text("I haven't taken one yet")
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Orbital cycle ring: thin track, rose period arc, dashed violet fertile arc
 * (shape-encoded, not colour-only), apricot late arc past the expected start,
 * apricot today moon (signature dot), moon-phase dots around the orbit.
 */
@Composable
fun OrbitalRing(settings: Settings, prediction: CyclePrediction) {
    val cycle = prediction.cycleLengthUsed.coerceIn(15, 60)
    val cycleStart = prediction.cycleStart
    val fertileOffset = ChronoUnit.DAYS.between(cycleStart, prediction.fertileStart).toFloat()
    val fertileSpan = (ChronoUnit.DAYS.between(prediction.fertileStart, prediction.fertileEnd) + 1).toFloat()
    val todayFracTarget = (prediction.cycleDay - 1).toFloat() / cycle
    val todayFrac by rememberRingSweep(todayFracTarget)
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val dotColor = MaterialTheme.colorScheme.onSurfaceVariant
    val description = when {
        prediction.daysLate > 0 ->
            "Cycle day ${prediction.cycleDay}. Period ${prediction.daysLate} days late. " +
                "Expected ${prediction.mostLikelyNextPeriod.format(shortFmt)}."
        prediction.isExpectedToday ->
            "Cycle day ${prediction.cycleDay}. Period expected today."
        else ->
            "Cycle day ${prediction.cycleDay}, ${phaseLabel(prediction.phase)} phase. " +
                "Ovulation estimated ${prediction.ovulationDay.format(shortFmt)}. " +
                "Next period ${rangeLabel(prediction)}, most likely " +
                "${prediction.mostLikelyNextPeriod.format(shortFmt)}."
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(248.dp).semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 2.dp.toPx()
                val inset = 16.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                drawArc(trackColor, -90f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
                // Period arc (rose, solid)
                drawArc(
                    Brand.RoseGold, -90f,
                    360f * settings.periodLength.coerceIn(1, 15) / cycle, false,
                    topLeft, arcSize, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                )
                // Fertile arc (violet, dashed — readable without colour)
                drawArc(
                    Brand.Violet, -90f + 360f * fertileOffset / cycle,
                    360f * fertileSpan / cycle, false, topLeft, arcSize,
                    style = Stroke(
                        4.dp.toPx(), cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)),
                    ),
                )
                // Late arc (apricot): the stretch past the expected start.
                if (prediction.daysLate > 0) {
                    drawArc(
                        Brand.Apricot, -90f,
                        360f * minOf(prediction.daysLate, cycle) / cycle, false,
                        topLeft, arcSize, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                val center = Offset(size.width / 2, size.height / 2)
                val radius = arcSize.width / 2
                for (i in 0 until 8) {
                    val angle = Math.toRadians(-90.0 + i * 45.0)
                    val pos = Offset(
                        center.x + (radius * cos(angle)).toFloat(),
                        center.y + (radius * sin(angle)).toFloat(),
                    )
                    drawCircle(dotColor.copy(alpha = 0.55f), radius = 4.dp.toPx(), center = pos)
                }
                val angle = Math.toRadians(-90.0 + todayFrac * 360.0)
                val todayPos = Offset(
                    center.x + (radius * cos(angle)).toFloat(),
                    center.y + (radius * sin(angle)).toFloat(),
                )
                drawCircle(Brand.Apricot, radius = 8.dp.toPx(), center = todayPos)
                drawCircle(
                    Brand.PlumInk.copy(alpha = 0.35f), radius = 4.dp.toPx(),
                    center = todayPos + Offset(4.dp.toPx(), -2.dp.toPx()),
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 40.dp),
            ) {
                Text(
                    when {
                        prediction.daysLate == 1 -> "1 day late"
                        prediction.daysLate > 1 -> "${prediction.daysLate} days late"
                        prediction.isExpectedToday -> "Due today"
                        else -> "Day ${prediction.cycleDay}"
                    },
                    style = MaterialTheme.typography.displayMedium,
                    textAlign = TextAlign.Center,
                )
                Text(
                    if (prediction.isDueOrLate) "Day ${prediction.cycleDay} · waiting"
                    else phaseLabel(prediction.phase) + " phase",
                    color = if (prediction.isLate) Brand.Apricot else Brand.RoseGold,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (prediction.isDueOrLate)
                        "Expected ${prediction.mostLikelyNextPeriod.format(shortFmt)}"
                    else "Next period ${rangeLabel(prediction)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
