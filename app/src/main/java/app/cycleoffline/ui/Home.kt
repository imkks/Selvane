package app.cycleoffline.ui

import androidx.activity.compose.BackHandler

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cycleoffline.data.Articles
import app.cycleoffline.data.Blog
import app.cycleoffline.data.DailyContent
import app.cycleoffline.data.DailyNote
import app.cycleoffline.data.LongArticle
import app.cycleoffline.data.PersonalAnswers
import app.cycleoffline.data.PersonalFocus
import app.cycleoffline.data.ReminderPreference
import app.cycleoffline.data.Symptoms67
import app.cycleoffline.data.PeriodStartUndo
import app.cycleoffline.data.Repository
import app.cycleoffline.health.CyclePhase
import app.cycleoffline.health.CyclePrediction
import app.cycleoffline.health.GestationalAge
import app.cycleoffline.health.PeriodEditError
import app.cycleoffline.health.PredictionConfidence
import app.cycleoffline.reminders.ReminderPreferences
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.cos
import kotlin.math.sin

/**
 * Selvane Home — distilled. One bright element (the ring, or the pregnancy
 * hero), one primary action (Log today), everything else quiet or behind
 * one tap: patterns, setup checklist and the daily note expand in place;
 * guides, consult and the story rail live in Discover. Period started is
 * contextual (due/late, first cycle, or editing today); otherwise it is
 * inside Log today. Safety short lines stay ("Estimate only"); the full
 * basis/disclaimer lives in the Why sheet.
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
    onReadToday: (String) -> Unit = {},
    onBabyMom: () -> Unit,
    onPregnancyEnded: () -> Unit,
    onPositiveTest: () -> Unit,
    onDueDateChange: (LocalDate) -> Unit = {},
    exploreMode: Boolean = false,
    onExitExplore: () -> Unit = {},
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
    val yesterdayFlow = periodLogs
        .firstOrNull { it.dateEpochDay == today.minusDays(1).toEpochDay() }?.flow

    var periodUndo by remember { mutableStateOf<PeriodStartUndo?>(null) }
    // Set after "It started yesterday" moves the start: the card stays up
    // for flow picking, but Undo no longer applies (the move replaced
    // whatever start was on yesterday; there is no snapshot that restores
    // both days, so offering Undo would corrupt the record).
    var movedStartDate by remember { mutableStateOf<LocalDate?>(null) }
    var exploreBlocked by remember { mutableStateOf(false) }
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
    var patternsExpanded by remember { mutableStateOf(false) }
    var checklistExpanded by remember { mutableStateOf(false) }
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

    // Explore is look-only on Home: every logging write checks here first
    // and explains itself in the sample banner instead of writing into
    // (or beside) the demo record.
    fun blockedInExplore(): Boolean {
        if (!exploreMode) return false
        exploreBlocked = true
        return true
    }
    val guardedOnLog: (String?) -> Unit = { category ->
        if (!blockedInExplore()) onLog(category)
    }

    fun logPeriodStart(date: LocalDate) {
        if (blockedInExplore()) return
        scope.launch {
            periodUndo = repo.logPeriodStart(date, settings.periodLength, flowChoice)
            movedStartDate = null
            editStartCard = true
            lateDismissed = false
        }
    }

    // One-pane reading: report reader state so App hides the tab bar;
    // hoisted list state restores exact scroll position on back.
    val homeListState = androidx.compose.foundation.lazy.rememberLazyListState()
    var readingFull by remember { mutableStateOf(false) }
    LaunchedEffect(openArticle) { onReaderOpenChanged(openArticle != null) }
    openArticle?.let { article ->
        // System Back closes the reader and returns to Home (scroll
        // restored by the hoisted list state) instead of exiting.
        // Cards first, like Discover; the full article is secondary.
        val toggleSaved = {
            savedArticleIds = if (article.id in savedArticleIds)
                savedArticleIds - article.id else savedArticleIds + article.id
            SavedArticlesPrefs.save(homeContext, savedArticleIds)
        }
        if (readingFull) {
            BackHandler { readingFull = false }
            ArticleReader(
                article = article,
                related = Articles.related(article),
                saved = article.id in savedArticleIds,
                onToggleSaved = toggleSaved,
                onOpenRelated = { readingFull = false; openArticle = it },
                onBack = { readingFull = false },
            )
        } else {
            BackHandler { openArticle = null }
            StatusCardReader(
                article = article,
                related = Articles.related(article),
                saved = article.id in savedArticleIds,
                onToggleSaved = toggleSaved,
                onOpenRelated = { openArticle = it },
                onReadFull = { readingFull = true },
                onBack = { openArticle = null },
                initialProgress = app.cycleoffline.data.ReadingStatePrefs
                    .loadProgress(homeContext)[article.id] ?: 0f,
            )
        }
        return
    }

    LazyColumn(state = homeListState, modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(16.dp))
            Text(
                today.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) +
                    if (settings.userName.isNotBlank()) " · ${settings.userName}" else "",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // No duplicate headline: the ring/hero say the day, and the
            // cold-start card carries its own title.
            if (personalAnswers.focus.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Leaning toward: " + personalAnswers.focus
                        .joinToString(" · ") { focusLabel(it) },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(16.dp))
            if (exploreMode) {
                // Sample data must never pass for her record: say so at
                // the top of Home, with the way out beside it.
                QuietCard(accent = Brand.Apricot) {
                    Text(
                        "Sample record",
                        style = MaterialTheme.typography.titleLarge,
                        color = Brand.Apricot,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "You're looking around with sample data — none of " +
                            "this is yours. Logging is paused here so " +
                            "nothing mixes with your own record.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (exploreBlocked) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "That tap didn't log anything. Exit the sample " +
                                "to start your own record, then log for real.",
                            color = Brand.Apricot,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = onExitExplore,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            "Exit sample · start my own record",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        if (isPregnancy) {
            item {
                Box(Modifier.fillMaxWidth().clip(Radius.Panel)) {
                    HeroBackground(
                        backgroundIdFor(settings.mode, prediction.phase, gestational.trimester),
                        Modifier.matchParentSize(),
                        artId = artIdFor(settings.mode, prediction.phase, gestational.trimester),
                    )
                    PregnancySummaryCard(
                        gestational, dueDate, onBabyMom,
                        onDueDateChange = { due ->
                            if (!blockedInExplore()) onDueDateChange(due)
                        },
                    )
                }
                Spacer(Modifier.height(16.dp))
                PrimaryLogActions(
                    periodStartLabel = null,
                    onPeriodStarted = {},
                    onLog = { guardedOnLog(null) },
                    onFlow = null,
                )
                Spacer(Modifier.height(12.dp))
                QuickLogChips(guardedOnLog)
                Spacer(Modifier.height(8.dp))
                PatternsRow(
                    expanded = patternsExpanded,
                    onToggle = { patternsExpanded = !patternsExpanded },
                )
                if (patternsExpanded) {
                    BodySaidCard(repo, settings, prediction, hostExpanded = true)
                    Spacer(Modifier.height(8.dp))
                }
                EveningCheckInRow { if (!blockedInExplore()) showEvening = true }
            }
        } else {
            item {
                // The ring is the one bright element, and it comes first.
                if (hasCycles) {
                    Box(Modifier.fillMaxWidth().clip(Radius.Panel)) {
                        HeroBackground(
                            backgroundIdFor(settings.mode, prediction.phase, gestational.trimester),
                            Modifier.matchParentSize(),
                            artId = artIdFor(settings.mode, prediction.phase, gestational.trimester),
                        )
                        Column(Modifier.padding(vertical = 16.dp)) {
                            OrbitalRing(settings, prediction)
                            // Only the fertile arc needs a key; period and
                            // today are already named inside the ring.
                            Row(
                                Modifier.fillMaxWidth().padding(top = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                LegendDot(Brand.Violet, "Fertile window")
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                } else {
                    EmptyCycleCard()
                    Spacer(Modifier.height(16.dp))
                }

                // Late / due: calm card, apricot, never alarm red.
                val showLateCard = hasCycles && prediction.isDueOrLate &&
                    !lateDismissed && !startedToday
                if (showLateCard) {
                    LatePeriodCard(
                        settings = settings,
                        prediction = prediction,
                        onPeriodStarted = { logPeriodStart(today) },
                        onTookTest = { if (!blockedInExplore()) showTestSheet = true },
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

                // One primary action. Period started only when contextual:
                // no cycles yet, due/late after dismissing the card, or
                // editing a start logged today. Otherwise inside Log today.
                PrimaryLogActions(
                    periodStartLabel = when {
                        showLateCard -> null // the late card carries it
                        startedToday -> "Period started today · edit"
                        !hasCycles -> "Period started"
                        prediction.isDueOrLate -> "Period started"
                        else -> null
                    },
                    periodPrimary = !startedToday &&
                        (!hasCycles || prediction.isDueOrLate),
                    logOutlined = showLateCard,
                    onPeriodStarted = {
                        if (startedToday) {
                            if (!blockedInExplore()) editStartCard = true
                        } else {
                            logPeriodStart(today)
                        }
                    },
                    onLog = { guardedOnLog(null) },
                    // No cycles, no phase: the fallback prediction must
                    // not offer flow logging for an invented period.
                    onFlow = if (hasCycles &&
                        prediction.phase == CyclePhase.PERIOD && !startedToday
                    ) {
                        { if (!blockedInExplore()) showFlowSheet = true }
                    } else {
                        null
                    },
                )
                Spacer(Modifier.height(12.dp))
                QuickLogChips(guardedOnLog)

                // Inline confirmation: Undo / Yesterday / flow intensity.
                if (editStartCard &&
                    (periodUndo != null || startedToday || movedStartDate != null)
                ) {
                    Spacer(Modifier.height(12.dp))
                    PeriodLoggedCard(
                        loggedDate = movedStartDate ?: periodUndo?.date
                            ?: prediction.cycleStart,
                        today = today,
                        flow = flowChoice
                            ?: if (movedStartDate != null) yesterdayFlow else todayFlow,
                        canUndo = periodUndo != null,
                        onFlow = { flow ->
                            if (!blockedInExplore()) {
                                flowChoice = flow
                                val date = movedStartDate ?: periodUndo?.date
                                    ?: prediction.cycleStart
                                scope.launch { repo.setFlowForDay(date, flow) }
                            }
                        },
                        onYesterday = {
                            if (!blockedInExplore()) {
                                // Move, don't add: editPeriod relocates
                                // today's start to yesterday (carrying
                                // flow/notes by offset) instead of leaving
                                // two starts a day apart. If a start
                                // already sits on yesterday, it is the
                                // same period mis-dated — replace it and
                                // retry, so no 1-day cycle is created.
                                // Flow already logged on a date wins over
                                // anything shifted onto it: captured flows
                                // are restored by date afterwards, and no
                                // single flowChoice is stamped over the
                                // whole span.
                                val yesterday = today.minusDays(1)
                                val days = (periodUndo?.periodDays
                                    ?: settings.periodLength).coerceIn(1, 15)
                                val capturedFlows = periodLogs
                                    .filter { it.flow != null }
                                    .associate { it.dateEpochDay to it.flow }
                                scope.launch {
                                    // editPeriod rejects future end dates,
                                    // so move with the span ending today,
                                    // then re-log the full period length
                                    // (logPeriodStart replaces the cycle
                                    // in place and keeps existing logs).
                                    val editEnd = if (days == 1) yesterday else today
                                    var result = repo.editPeriod(
                                        today, yesterday, editEnd,
                                    )
                                    if (result.error == PeriodEditError.OVERLAP) {
                                        // Only an overlap means a start
                                        // already sits on yesterday; any
                                        // other failure deletes nothing.
                                        repo.deletePeriod(yesterday)
                                        result = repo.editPeriod(
                                            today, yesterday, editEnd,
                                        )
                                    }
                                    if (result.success) {
                                        repo.logPeriodStart(yesterday, days)
                                        for (offset in 0 until days) {
                                            val date = yesterday.plusDays(offset.toLong())
                                            val captured = if (date == today) {
                                                flowChoice
                                                    ?: capturedFlows[date.toEpochDay()]
                                            } else {
                                                capturedFlows[date.toEpochDay()]
                                            }
                                            if (captured != null) {
                                                repo.setFlowForDay(date, captured)
                                            }
                                        }
                                        periodUndo = null
                                        movedStartDate = yesterday
                                    } else {
                                        testAck = "Couldn't move the start — " +
                                            "yesterday is part of another logged " +
                                            "period. You can edit it in Calendar."
                                    }
                                }
                            }
                        },
                        onUndo = {
                            if (!blockedInExplore()) {
                                val undo = periodUndo
                                periodUndo = null
                                movedStartDate = null
                                editStartCard = false
                                if (undo != null) {
                                    scope.launch { repo.undoPeriodStart(undo) }
                                }
                            }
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
                        TextButton(
                            onClick = { testAck = null },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Thank you", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // TTC states: fertile hero / two-week wait.
                if (settings.mode == Mode.TTC && hasCycles) {
                    when {
                        prediction.phase == CyclePhase.FERTILE ||
                            prediction.phase == CyclePhase.OVULATION -> {
                            Spacer(Modifier.height(16.dp))
                            FertileHeroCard(prediction)
                        }
                        prediction.phase == CyclePhase.LUTEAL &&
                            (prediction.daysSinceOvulation ?: -1) >= 1 -> {
                            Spacer(Modifier.height(16.dp))
                            TwoWeekWaitCard(prediction)
                        }
                        else -> Unit
                    }
                }

                Spacer(Modifier.height(8.dp))
                PatternsRow(
                    expanded = patternsExpanded,
                    onToggle = { patternsExpanded = !patternsExpanded },
                )
                if (patternsExpanded) {
                    BodySaidCard(repo, settings, prediction, hostExpanded = true)
                    Spacer(Modifier.height(8.dp))
                }
                EveningCheckInRow { if (!blockedInExplore()) showEvening = true }

                if (hasCycles) {
                    Spacer(Modifier.height(8.dp))
                    // One quiet line; basis + full disclaimer in the Why sheet.
                    // The ring/card already give the date range; this row
                    // only carries the safety line and its explanation.
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Estimate only",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { showWhy = true },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Why?", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        item {
            // Setup checklist: one quiet row until opened; hidden once done
            // or dismissed (dismissal persisted). Never gating.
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
                    // "No reminders" is a settled choice, not an
                    // unfinished setup step to nag about.
                    done = anyReminderOn ||
                        personalAnswers.reminderPreference ==
                        ReminderPreference.NO_REMINDERS,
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
                Spacer(Modifier.height(8.dp))
                QuietExpandRow(
                    label = "Settling in · ${checklistItems.count { it.done }} of " +
                        "${checklistItems.size}",
                    expanded = checklistExpanded,
                    onToggle = { checklistExpanded = !checklistExpanded },
                )
                if (checklistExpanded) {
                    HomeSetupChecklist(
                        items = checklistItems,
                        onItemClick = { item ->
                            when (item.id) {
                                "personalize" ->
                                    if (!blockedInExplore()) onOpenQuestions()
                                else -> onProfile()
                            }
                        },
                        showTitle = false,
                        onDismiss = {
                            checklistDismissed = true
                            runCatching {
                                homeContext.getSharedPreferences(
                                    "selvane_home", android.content.Context.MODE_PRIVATE,
                                ).edit().putBoolean("checklistDismissed", true).apply()
                            }
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            // Symptom-based reading: at most one row, only when logged today.
            // The rest of reading lives in Discover.
            val symptomArticle = remember(todaySymptoms) {
                todaySymptoms.split(",").map { it.trim() }
                    .filter { it.isNotBlank() }
                    .flatMap { label ->
                        Symptoms67.byLabel(label)
                            ?.let { Articles.forSymptom(it) } ?: emptyList()
                    }
                    .distinctBy { it.id }.firstOrNull()
            }
            if (symptomArticle != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Reading for what you logged",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                ArticleRow(article = symptomArticle, onClick = { openArticle = symptomArticle })
            }

            Spacer(Modifier.height(16.dp))
            // Daily note: three lines until tapped open — unless it
            // carries a safety clause, which is never truncated. Cold
            // start gets a generic note: with no cycles logged there is
            // no phase, and the fallback prediction must not invent an
            // ovulation note for her.
            val dailyNote = when {
                isPregnancy -> DailyContent.pregnancyDay(
                    (gestational.weeks * 7 + gestational.days + 1).coerceIn(1, 294),
                )
                !hasCycles -> DailyNote(
                    title = "Starting gently",
                    body = "Selvane learns your rhythm from what you log. " +
                        "When your period starts, log day one and the " +
                        "calendar, notes and estimates begin from there — " +
                        "nothing is guessed before then.",
                    tip = "Mood, sleep and symptoms can be logged any day, " +
                        "cycle or no cycle.",
                )
                else -> DailyContent.phaseNote(
                    (if (settings.mode == Mode.TTC) "ttc_" else "") + prediction.phase.name,
                    prediction.cycleDay.coerceAtLeast(1),
                )
            }
            val noteHasSafetyClause = hasSafetyClause(dailyNote)
            Card(
                Modifier.fillMaxWidth()
                    .clickable { insightExpanded = !insightExpanded }
                    .semantics(mergeDescendants = true) {
                        contentDescription = dailyNote.title +
                            if (insightExpanded) ". Read less" else ". Read more"
                        role = Role.Button
                    },
                shape = Radius.Card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(Modifier.padding(Space.Card)) {
                    Text(dailyNote.title, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        dailyNote.body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = if (insightExpanded || noteHasSafetyClause) {
                            Int.MAX_VALUE
                        } else {
                            3
                        },
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (insightExpanded || noteHasSafetyClause) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            dailyNote.tip,
                            color = Brand.Apricot,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (insightExpanded) "Read less" else "Read more",
                        color = Brand.RoseSoft,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            // One quiet reading entry: today's read opens its status
            // cards in Discover. Everything else to read lives there.
            val todaysRead = remember(settings.mode) {
                Blog.todaysRead(settings.mode.key)
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onReadToday(todaysRead.id) }
                    .padding(vertical = 8.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Read today: ${todaysRead.title}, " +
                            "${todaysRead.minutes} minutes"
                        role = Role.Button
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    SelvaneIcons.Book,
                    contentDescription = null,
                    tint = Brand.RoseSoft,
                    modifier = Modifier.size(SelvaneIcons.IconSize),
                )
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Read today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        todaysRead.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.size(12.dp))
                Text(
                    "${todaysRead.minutes} min",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ChevronRight()
            }
            if (isPregnancy) {
                Spacer(Modifier.height(20.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(
                        onClick = {
                            if (!blockedInExplore()) onPregnancyEnded()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            "If your pregnancy has ended, or your baby has arrived…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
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
                if (!blockedInExplore()) {
                    scope.launch { repo.setFlowForDay(today, flow) }
                }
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
                if (!blockedInExplore()) scope.launch {
                    repo.appendDayNote(today, "Took a pregnancy test — $result")
                }
                when (result) {
                    "positive" -> if (!exploreMode) onPositiveTest()
                    "negative" -> testAck =
                        "Noted. If your period still hasn't arrived in two or three " +
                            "days, testing again with first morning urine is clearer. " +
                            "Whatever you're feeling is allowed here."
                    else -> testAck =
                        "Noted, quietly. First morning urine, a few days past the " +
                            "expected date, gives the clearest answer."
                }
            },
            onDismiss = { showTestSheet = false },
        )
    }
}

// ---- Copy helpers ----

private fun focusLabel(focus: PersonalFocus): String = when (focus) {
    PersonalFocus.UNDERSTAND_MY_CYCLE -> "understanding my cycle"
    PersonalFocus.EASE_PMS -> "easing the days before my period"
    PersonalFocus.TRYING_TO_CONCEIVE -> "trying to conceive"
    PersonalFocus.PREGNANCY_WEEK_BY_WEEK -> "pregnancy, week by week"
    PersonalFocus.SLEEP_AND_REST -> "sleep and rest"
    PersonalFocus.MOOD_AND_CALM -> "mood and calm"
    PersonalFocus.GENTLE_MOVEMENT -> "gentle movement"
}

/**
 * A daily note carrying an urgent/safety clause is shown in full, never
 * ellipsised mid-sentence: the safety line is the part she must not miss.
 */
private fun hasSafetyClause(note: DailyNote): Boolean {
    val text = (note.body + " " + note.tip).lowercase()
    return listOf(
        "seek care", "seek help", "urgent", "promptly", "heavy bleeding",
        "fever", "severe pain", "clinician sooner", "get that checked",
        "reasons to talk to a clinician", "contact your clinician",
        "call your clinician", "emergency",
    ).any { it in text }
}

private fun rangeLabel(p: CyclePrediction): String =
    if (p.earliestNextPeriod == p.latestNextPeriod) p.mostLikelyNextPeriod.format(shortFmt)
    else "${p.earliestNextPeriod.format(shortFmt)} – ${p.latestNextPeriod.format(shortFmt)}"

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

/**
 * One bright primary pill. Cold/late, "Period started" is that pill and
 * Log today steps back to outlined; otherwise Log today leads.
 */
@Composable
private fun PrimaryLogActions(
    periodStartLabel: String?,
    periodPrimary: Boolean = false,
    logOutlined: Boolean = false,
    onPeriodStarted: () -> Unit,
    onLog: () -> Unit,
    onFlow: (() -> Unit)?,
) {
    @Composable
    fun PrimaryPill(text: String, onClick: () -> Unit) {
        Button(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = Radius.Pill,
            colors = ButtonDefaults.buttonColors(
                containerColor = Brand.RoseGold,
                contentColor = Brand.PlumInk,
            ),
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    @Composable
    fun OutlinedPill(text: String, onClick: () -> Unit) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = Radius.Pill,
        ) {
            Text(
                text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Column {
        if (periodPrimary && periodStartLabel != null) {
            PrimaryPill(periodStartLabel, onPeriodStarted)
            Spacer(Modifier.height(12.dp))
            OutlinedPill("Log today", onLog)
        } else if (logOutlined) {
            // The late card above carries the bright Period started pill.
            OutlinedPill("Log today", onLog)
            if (periodStartLabel != null) {
                Spacer(Modifier.height(12.dp))
                OutlinedPill(periodStartLabel, onPeriodStarted)
            }
        } else {
            PrimaryPill("Log today", onLog)
            if (periodStartLabel != null) {
                Spacer(Modifier.height(12.dp))
                OutlinedPill(periodStartLabel, onPeriodStarted)
            }
        }
        if (onFlow != null) {
            TextButton(
                onClick = onFlow,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Log flow", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Three honest chips, wrapping — never a horizontal scroll. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickLogChips(onLog: (String?) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SelvaneChip(label = "Mood", selected = false) { onLog("Mood") }
        SelvaneChip(label = "Body", selected = false) { onLog("Body") }
        SelvaneChip(label = "Sleep", selected = false) { onLog("Sleep") }
    }
}

/** One quiet row that expands in place — patterns, checklist, and kin. */
@Composable
private fun QuietExpandRow(label: String, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(Radius.Control)
            .clickable(onClick = onToggle)
            .semantics(mergeDescendants = true) {
                contentDescription = label + if (expanded) ". Hide" else ". Show"
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (expanded) "Hide" else "Show",
            color = Brand.RoseSoft,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            SelvaneIcons.ChevronDown,
            contentDescription = null,
            tint = Brand.IconDim,
            modifier = Modifier.size(SelvaneIcons.IconSize)
                .rotate(if (expanded) 180f else 0f),
        )
    }
}

@Composable
private fun PatternsRow(expanded: Boolean, onToggle: () -> Unit) {
    // BodySaidCard has no compact form, so the detailed card waits behind
    // this one line; cold start is this line too, nothing louder.
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(Radius.Control)
            .clickable(onClick = onToggle)
            .semantics(mergeDescendants = true) {
                contentDescription =
                    if (expanded) "Your body said. Hide" else "Your body said. Show"
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Your body said",
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (expanded) "Hide" else "Show",
            color = Brand.RoseSoft,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            SelvaneIcons.ChevronDown,
            contentDescription = null,
            tint = Brand.IconDim,
            modifier = Modifier.size(SelvaneIcons.IconSize)
                .rotate(if (expanded) 180f else 0f),
        )
    }
}

@Composable
private fun EveningCheckInRow(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(Radius.Control)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Evening check-in"
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            SelvaneIcons.Moon,
            contentDescription = null,
            tint = Brand.Apricot,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.size(12.dp))
        Text(
            "Evening check-in",
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            SelvaneIcons.ArrowForward,
            contentDescription = null,
            tint = Brand.IconDim,
            modifier = Modifier.size(SelvaneIcons.IconSize),
        )
    }
}

@Composable
private fun EmptyCycleCard() {
    QuietCard(accent = Brand.RoseGold) {
        Text("No cycles logged yet", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tap Period started when it begins — Selvane learns from there. " +
                "Until then there are no dates to show, and none are invented.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    val body = if (settings.mode == Mode.TTC) {
        "Expected around ${prediction.mostLikelyNextPeriod.format(shortFmt)}. " +
            "Waiting is genuinely hard; bodies also shift for ordinary reasons. " +
            "You don't have to hold this alone."
    } else {
        "Expected around ${prediction.mostLikelyNextPeriod.format(shortFmt)} " +
            "(${rangeLabel(prediction)}). Cycles shift for ordinary reasons — " +
            "stress, travel, illness. Nothing here is an alarm."
    }
    QuietCard(accent = Brand.Apricot) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = Brand.Apricot)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onPeriodStarted,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = Radius.Pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Brand.RoseGold,
                    contentColor = Brand.PlumInk,
                ),
            ) {
                Text(
                    "Period started",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onTookTest,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = Radius.Control,
            ) {
                Text(
                    "Took a test",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = onNotYet,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    "Not yet — just waiting",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("spotting", "light", "medium", "heavy").forEach { f ->
                SelvaneChip(
                    label = f.replaceFirstChar { it.uppercase() },
                    selected = flow == f,
                ) { onFlow(f) }
            }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (loggedDate == today) {
                TextButton(
                    onClick = onYesterday,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        "It started yesterday",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (canUndo) {
                TextButton(
                    onClick = onUndo,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Undo", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            TextButton(
                onClick = onDone,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Done", maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TtcNewCycleCard(onKeepTrying: () -> Unit, onTakeBreak: () -> Unit) {
    QuietCard(accent = Brand.Violet) {
        Text("A new cycle", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "I'm sorry this month didn't bring the news you hoped for. " +
                "Rest first — the next window will be here when you are.",
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onKeepTrying,
                modifier = Modifier.heightIn(min = 48.dp),
                shape = Radius.Control,
            ) {
                Text(
                    "Keep trying",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = onTakeBreak,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Pause trying", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun FertileHeroCard(prediction: CyclePrediction) {
    val dayOfWindow = (ChronoUnit.DAYS.between(prediction.fertileStart, LocalDate.now()) + 1)
        .toInt().coerceIn(1, 7)
    val chance = when (prediction.conceptionLevel) {
        3 -> "Chance is highest around today"
        2 -> "Chance is higher these days"
        else -> "The window is opening"
    }
    QuietCard(accent = Brand.Violet) {
        Text(
            "Fertile window · day $dayOfWindow",
            style = MaterialTheme.typography.titleLarge,
            color = Brand.Violet,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Ovulation est. ${prediction.ovulationDay.format(shortFmt)}. " +
                "$chance (estimate only). Every other day is plenty.",
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun TwoWeekWaitCard(prediction: CyclePrediction) {
    val dso = prediction.daysSinceOvulation ?: 0
    val guidance = when {
        dso <= 6 -> "Too early for a test to tell you anything. Rest, and let the days pass."
        dso <= 9 -> "Still early — symptoms now can't reliably tell you either way."
        dso <= 13 -> "An early test might work; first morning urine on or after " +
            "${prediction.mostLikelyNextPeriod.format(shortFmt)} is clearest."
        else -> "A test from today should be reliable with first morning urine."
    }
    QuietCard(accent = Brand.Violet) {
        Text(
            "Two-week wait · day $dso",
            style = MaterialTheme.typography.titleLarge,
            color = Brand.Violet,
        )
        Spacer(Modifier.height(8.dp))
        Text(guidance, style = MaterialTheme.typography.bodyLarge)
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
    // with the one bright element. The summary block is the Baby-and-you
    // target; the due-date action sits below it, unmerged, so TalkBack
    // sees two distinct actions.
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
            Spacer(Modifier.height(12.dp))
            Text(
                "Baby and you ›",
                color = Brand.RoseSoft,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(
            onClick = { showDuePicker = true },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                "Change due date",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.size(8.dp))
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
                "Fertile window ${prediction.fertileStart.format(shortFmt)} – " +
                    "${prediction.fertileEnd.format(shortFmt)}, ovulation est. " +
                    "${prediction.ovulationDay.format(shortFmt)} (estimate only).",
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("spotting", "light", "medium", "heavy").forEach { f ->
                    SelvaneChip(
                        label = f.replaceFirstChar { it.uppercase() },
                        selected = todayFlow == f,
                    ) { onPick(f) }
                }
            }
            if (todayFlow != null) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { onPick(null) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Clear today's flow", maxLines = 1, overflow = TextOverflow.Ellipsis) }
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
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = Radius.Control,
            ) { Text("It was negative", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(
                    onClick = { onResult("not taken yet") },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("I haven't taken one yet", maxLines = 1, overflow = TextOverflow.Ellipsis)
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
