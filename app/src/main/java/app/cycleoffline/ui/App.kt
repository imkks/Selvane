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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.cycleoffline.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.cycleoffline.data.BabyState
import app.cycleoffline.data.Content
import app.cycleoffline.data.GrowthEntry
import app.cycleoffline.data.ModeSwitchMatrix
import app.cycleoffline.data.PersonalAnswers
import app.cycleoffline.data.PersonalizationStore
import app.cycleoffline.data.PostpartumBabyData
import app.cycleoffline.data.PostpartumBabyStore
import app.cycleoffline.data.SelvaneMode5
import app.cycleoffline.data.Symptoms67
import app.cycleoffline.data.ExploreModePrefs
import app.cycleoffline.data.ResourcePacks
import app.cycleoffline.data.PeriodCycleEntity
import app.cycleoffline.data.PinStore
import app.cycleoffline.data.Repository
import app.cycleoffline.data.SymptomLogEntity
import app.cycleoffline.health.CycleMath
import app.cycleoffline.health.CyclePhase
import app.cycleoffline.health.CyclePrediction
import app.cycleoffline.health.GestationalAge
import app.cycleoffline.health.PeriodEditError
import app.cycleoffline.health.PregnancyMath
import app.cycleoffline.reminders.ReminderMath
import app.cycleoffline.reminders.ReminderPlan
import app.cycleoffline.reminders.ReminderPreferences
import app.cycleoffline.reminders.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

enum class Mode(val key: String, val label: String) {
    PERIOD("period", "Period"), TTC("ttc", "Trying to conceive"),
    PREGNANCY("pregnancy", "Pregnancy"), POSTPARTUM("postpartum", "Postpartum"),
    BABY("baby", "Baby"),
}

/** Bridge to the Wave D switch matrix (keys match by design). */
fun Mode.toMode5(): SelvaneMode5 =
    SelvaneMode5.fromKey(key) ?: SelvaneMode5.PERIOD

data class Settings(
    val mode: Mode = Mode.PERIOD,
    val cycleLength: Int = 28,
    val periodLength: Int = 5,
    val lutealLength: Int = 14,
    val dueEpochDay: Long? = null,
    val heightCm: Double = 165.0,
    val prePregnancyWeightKg: Double = 60.0,
    val onboarded: Boolean = false,
    val darkTheme: Boolean = true,
    val smartCalculate: Boolean = true,
    val remindPeriod: Boolean = false,
    val remindFertile: Boolean = false,
    val remindDaily: Boolean = false,
    val reminderHour: Int = 9,
    val userName: String = "",
    val unitsMetric: Boolean = true,
    val discreetMode: Boolean = false,
    val biometricUnlock: Boolean = false,
    val hideFromRecents: Boolean = false,
    // Auto-download content/media packs (nothing of the user's is ever sent).
    val autoDownload: Boolean = true,
)

val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
val shortFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

private enum class Tab { HOME, CALENDAR, DISCOVER, WELLBEING, BABY_MOM, PROFILE }

private data class LogRequest(val date: LocalDate, val category: String?)

/** Weird persisted values degrade to sane ones — never a crash, never a blank screen. */
private fun Settings.sanitized(today: LocalDate): Settings = copy(
    cycleLength = cycleLength.coerceIn(15, 60),
    periodLength = periodLength.coerceIn(1, 15),
    lutealLength = lutealLength.coerceIn(7, 21),
    reminderHour = reminderHour.coerceIn(0, 23),
    heightCm = heightCm.takeIf { it in 80.0..250.0 } ?: 165.0,
    prePregnancyWeightKg = prePregnancyWeightKg.takeIf { it in 20.0..350.0 } ?: 60.0,
    dueEpochDay = dueEpochDay?.takeIf {
        it in (today.toEpochDay() - 320)..(today.toEpochDay() + 320)
    },
    userName = userName.take(40),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(repo: Repository, pinStore: PinStore, settings: Settings, onSettings: (Settings) -> Unit) {
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    val s = remember(settings) { settings.sanitized(today) }
    val context = LocalContext.current
    // Explore ("look around first") reads the demo-inclusive flows so the
    // sample record is visible; a real profile reads real-only flows, so
    // demo rows can never contaminate predictions, patterns or backup.
    var exploreMode by remember { mutableStateOf(ExploreModePrefs.isExplore(context)) }
    val realCycles by repo.cycles.collectAsState(initial = emptyList())
    val demoCycles by repo.cyclesIncludingDemo.collectAsState(initial = emptyList())
    val cycles = if (exploreMode) demoCycles else realCycles
    val realSymptoms by repo.symptoms.collectAsState(initial = emptyList())
    val demoSymptoms by repo.symptomsIncludingDemo.collectAsState(initial = emptyList())
    val symptomLogs = if (exploreMode) demoSymptoms else realSymptoms
    val realWeights by repo.weights.collectAsState(initial = emptyList())
    val demoWeights by repo.weightsIncludingDemo.collectAsState(initial = emptyList())
    val weights = if (exploreMode) demoWeights else realWeights
    var tab by remember { mutableStateOf(Tab.HOME) }
    var logRequest by remember { mutableStateOf<LogRequest?>(null) }
    var showEndFlow by remember { mutableStateOf(false) }
    var endFlowTarget by remember { mutableStateOf<Mode?>(null) }
    var showDueSetup by remember { mutableStateOf(false) }
    var showPositiveTest by remember { mutableStateOf(false) }
    // Wave D: postpartum/baby record, hoisted here and persisted through
    // PostpartumBabyStore on every change (autosave, like the rest).
    var postpartumBaby by remember { mutableStateOf(PostpartumBabyStore.load(context)) }
    fun updatePostpartumBaby(next: PostpartumBabyData) {
        postpartumBaby = next
        PostpartumBabyStore.save(context, next)
    }
    var showBirthDatePicker by remember { mutableStateOf(false) }
    var showBabyProfile by remember { mutableStateOf(false) }
    var showGrowthDialog by remember { mutableStateOf(false) }
    // Wave F: personalization answers (encrypted at rest). Migration of any
    // legacy plaintext runs once at startup; failure degrades silently.
    var personalAnswers by remember { mutableStateOf(PersonalizationStore.load(context)) }
    LaunchedEffect(Unit) {
        runCatching { PersonalizationStore.migrateIfNeeded(context) }
        personalAnswers = PersonalizationStore.load(context)
    }
    var showQuestions by remember { mutableStateOf(false) }
    // Offer the questionnaire once, right after Begin — never as a gate:
    // every question is skippable and Home is one tap away throughout.
    var offerQuestionsAfterBegin by remember { mutableStateOf(false) }
    var switchNote by remember { mutableStateOf<String?>(null) }
    var discoverConsult by remember { mutableStateOf(false) }

    // Actual logged starts only — predictions never invent a cycle.
    val cycleStarts = remember(cycles) {
        cycles.map { LocalDate.ofEpochDay(it.startEpochDay) }.distinct().sorted()
    }
    val hasCycles = cycleStarts.isNotEmpty()
    val lastStart = cycleStarts.maxOrNull() ?: today.minusDays(13)
    val historyLengths = remember(cycleStarts) {
        cycleStarts.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toInt() }
    }
    val effectiveCycle = if (s.smartCalculate && historyLengths.isNotEmpty())
        CycleMath.smartCycleLength(historyLengths, s.cycleLength) else s.cycleLength
    // Logged period lengths, oldest first, for smart period length.
    val historyPeriodLengths = remember(cycles) {
        cycles.sortedBy { it.startEpochDay }.map { it.periodDays }
    }
    val prediction: CyclePrediction = remember(
        lastStart, s, historyLengths, historyPeriodLengths,
    ) {
        runCatching {
            CycleMath.predictFromHistory(
                lastPeriodStart = lastStart,
                cycleLengthDays = s.cycleLength,
                periodLengthDays = s.periodLength,
                lutealLengthDays = s.lutealLength,
                today = today,
                historyLengths = historyLengths,
                historyPeriodLengths = historyPeriodLengths,
                smartCalculate = s.smartCalculate,
            )
        }.getOrElse {
            CycleMath.predict(today.minusDays(13), 28, 5, 14, today)
        }
    }
    LaunchedEffect(s, prediction) {
        runCatching {
            ReminderPlan.save(
                context, s.remindPeriod, s.remindFertile, s.remindDaily,
                s.reminderHour, prediction.nextPeriodStart.toEpochDay(),
                prediction.fertileStart.toEpochDay(), effectiveCycle,
                // Pregnancy reminders follow mode + due date; leaving
                // pregnancy re-saves with active=false and cancels them.
                pregnancyActive = s.mode == Mode.PREGNANCY,
                dueEpochDay = s.dueEpochDay,
            )
            ReminderScheduler.rescheduleAll(context)
        }
    }
    // No invented due date: null stays null and pregnancy asks, gently.
    val dueDate = s.dueEpochDay?.let { LocalDate.ofEpochDay(it) }
    val gestational = remember(dueDate) {
        dueDate?.let { runCatching { PregnancyMath.gestationalAge(it, today) }.getOrNull() }
            ?: GestationalAge(weeks = 0, days = 0, trimester = 1, daysUntilDue = 280)
    }

    if (!s.onboarded) {
        Onboarding(s) { mode, name, lastPeriod, pickedDue, weeksPregnant, explore ->
            // Starter todos/habits exist only after a real start; explore
            // seeds flagged demo rows only. Either way the choice is
            // persisted first so a relaunch reads the same mode.
            exploreMode = explore
            offerQuestionsAfterBegin = !explore
            ExploreModePrefs.setExplore(context, explore)
            scope.launch {
                val presetTodos = ResourcePacks.momTodos(context)
                if (explore) {
                    repo.seedIfEmpty(presetTodos, exploreMode = true)
                } else {
                    repo.onRealOnboardingCompleted(presetTodos)
                    if (mode != Mode.PREGNANCY && lastPeriod != null) {
                        repo.logPeriodStart(lastPeriod, s.periodLength)
                    }
                }
            }
            onSettings(
                s.copy(
                    mode = mode,
                    userName = name,
                    onboarded = true,
                    // Explore pregnancy also gets the estimated due date,
                    // so she can actually look around the pregnancy screens.
                    dueEpochDay = if (mode == Mode.PREGNANCY)
                        (pickedDue ?: PregnancyMath.dueDateFromWeeksPregnant(
                            weeksPregnant.coerceIn(1, 42), 0, today,
                        )).toEpochDay()
                    else s.dueEpochDay,
                )
            )
        }
        return
    }

    // Tab choice (Waves C-F): tabs stay stable and Wellbeing is never
    // evicted. Pregnancy gets a sixth destination, Baby and you, beside
    // Wellbeing — the old swap hid affirmations/breath/habits exactly
    // when she may want them most. Postpartum and baby keep the standard
    // five; their Home is the recovery/baby home, so no extra tab is
    // needed and nothing moves under her thumb between modes.
    val tabs = if (s.mode == Mode.PREGNANCY)
        listOf(
            Tab.HOME, Tab.BABY_MOM, Tab.CALENDAR, Tab.DISCOVER,
            Tab.WELLBEING, Tab.PROFILE,
        )
    else
        listOf(Tab.HOME, Tab.CALENDAR, Tab.DISCOVER, Tab.WELLBEING, Tab.PROFILE)
    LaunchedEffect(s.mode) { if (tab !in tabs) tab = Tab.HOME }

    // Modes are life events, not a dropdown: leaving pregnancy opens the
    // gentle end-of-pregnancy flow; entering it without a due date asks first.
    fun requestMode(m: Mode) {
        when {
            m == s.mode -> Unit
            s.mode == Mode.PREGNANCY && m != Mode.PREGNANCY -> {
                endFlowTarget = m
                showEndFlow = true
            }
            m == Mode.PREGNANCY && dueDate == null -> showDueSetup = true
            else -> {
                // Non-destructive switch (ModeSwitchMatrix: all 25 pairs
                // allowed, nothing deleted). Postpartum/baby transitions
                // say so out loud, gently, once.
                if (m == Mode.POSTPARTUM || m == Mode.BABY ||
                    s.mode == Mode.POSTPARTUM || s.mode == Mode.BABY
                ) {
                    switchNote = ModeSwitchMatrix.switchNote(s.mode.toMode5(), m.toMode5())
                }
                tab = Tab.HOME
                onSettings(s.copy(mode = m))
            }
        }
    }

    // One-pane reading (v0.6.1): while an article/story/guide reader is
    // open, the bottom tab bar hides so reading has the whole screen.
    var readerOpen by remember { mutableStateOf(false) }
    Scaffold(
        bottomBar = {
            if (!readerOpen) NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clip(Radius.SheetTop),
            ) {
                tabs.forEach { t ->
                    val (label, icon) = when (t) {
                        Tab.HOME -> stringResource(R.string.tab_home) to SelvaneIcons.Home
                        Tab.CALENDAR -> stringResource(R.string.tab_calendar) to SelvaneIcons.Calendar
                        Tab.DISCOVER -> stringResource(R.string.tab_discover) to SelvaneIcons.Book
                        Tab.WELLBEING -> stringResource(R.string.tab_wellbeing) to SelvaneIcons.HeartOutline
                        Tab.BABY_MOM -> stringResource(R.string.tab_baby_and_you) to SelvaneIcons.Heart
                        Tab.PROFILE -> stringResource(R.string.tab_profile) to SelvaneIcons.Person
                    }
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(SelvaneIcons.IconSize)) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Brand.RoseGold,
                            selectedTextColor = Brand.RoseGold,
                            indicatorColor = Brand.PlumDeep,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val pregnancyNeedsDue = s.mode == Mode.PREGNANCY && dueDate == null &&
                (tab == Tab.HOME || tab == Tab.BABY_MOM)
            when {
                tab == Tab.DISCOVER -> DiscoverScreen(
                    repo, s,
                    initialConsult = discoverConsult,
                    onConsultClosed = { discoverConsult = false },
                    onMode = ::requestMode,
                    onProfile = { tab = Tab.PROFILE },
                    onWellbeing = { tab = Tab.WELLBEING },
                    onReaderOpenChanged = { readerOpen = it },
                )
                pregnancyNeedsDue -> DueDateSetup(
                    settings = s,
                    onMode = ::requestMode,
                    onProfile = { tab = Tab.PROFILE },
                    onSetDue = { due ->
                        onSettings(s.copy(mode = Mode.PREGNANCY, dueEpochDay = due.toEpochDay()))
                    },
                )
                tab == Tab.HOME && s.mode == Mode.POSTPARTUM -> Column(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(horizontal = Space.Page)) {
                        Spacer(Modifier.height(Space.Lg))
                        SelvaneHeader(s, ::requestMode, onProfile = { tab = Tab.PROFILE })
                    }
                    PostpartumHome(
                        state = postpartumBaby.postpartum,
                        modifier = Modifier.weight(1f),
                        onLogToday = { log ->
                            updatePostpartumBaby(
                                postpartumBaby.copy(
                                    postpartum = postpartumBaby.postpartum.withLog(log),
                                ),
                            )
                        },
                        onChooseBirthDate = { showBirthDatePicker = true },
                        onOpenBaby = { requestMode(Mode.BABY) },
                    )
                }
                tab == Tab.HOME && s.mode == Mode.BABY -> Column(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(horizontal = Space.Page)) {
                        Spacer(Modifier.height(Space.Lg))
                        SelvaneHeader(s, ::requestMode, onProfile = { tab = Tab.PROFILE })
                    }
                    BabyHome(
                        state = postpartumBaby.baby,
                        modifier = Modifier.weight(1f),
                        onLogToday = { log ->
                            updatePostpartumBaby(
                                postpartumBaby.copy(baby = postpartumBaby.baby.withLog(log)),
                            )
                        },
                        onToggleMilestone = { id, marked ->
                            updatePostpartumBaby(
                                postpartumBaby.copy(
                                    baby = postpartumBaby.baby.withMilestone(
                                        id, marked, if (marked) today else null,
                                    ),
                                ),
                            )
                        },
                        onAddGrowth = { showGrowthDialog = true },
                        onEditBabyProfile = { showBabyProfile = true },
                        onOpenPostpartum = { requestMode(Mode.POSTPARTUM) },
                    )
                }
                tab == Tab.HOME -> HomeScreen(
                    settings = s,
                    prediction = prediction,
                    gestational = gestational,
                    dueDate = dueDate,
                    repo = repo,
                    hasCycles = hasCycles,
                    onMode = ::requestMode,
                    onLog = { category -> logRequest = LogRequest(today, category) },
                    onWellbeing = { tab = Tab.WELLBEING },
                    onCalendar = { tab = Tab.CALENDAR },
                    onProfile = { tab = Tab.PROFILE },
                    onDiscover = { tab = Tab.DISCOVER },
                    onBabyMom = { tab = Tab.BABY_MOM },
                    onPregnancyEnded = { endFlowTarget = null; showEndFlow = true },
                    onPositiveTest = { showPositiveTest = true },
                    onDueDateChange = { due ->
                        onSettings(s.copy(dueEpochDay = due.toEpochDay()))
                    },
                    exploreMode = exploreMode,
                    personalAnswers = personalAnswers,
                    onOpenQuestions = { showQuestions = true },
                    onOpenConsult = { discoverConsult = true; tab = Tab.DISCOVER },
                    onReaderOpenChanged = { readerOpen = it },
                    todaySymptoms = symptomLogs
                        .firstOrNull { it.dateEpochDay == today.toEpochDay() }
                        ?.symptomsCsv.orEmpty(),
                )
                tab == Tab.BABY_MOM -> LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 24.dp)
                ) {
                    item {
                        Spacer(Modifier.height(20.dp))
                        SelvaneHeader(s, ::requestMode, onProfile = { tab = Tab.PROFILE })
                        Spacer(Modifier.height(20.dp))
                        PregnancyHome(s, gestational, dueDate ?: today, repo, exploreMode) { tab = Tab.PROFILE }
                        Spacer(Modifier.height(28.dp))
                    }
                }
                tab == Tab.CALENDAR -> CalendarScreen(
                    settings = s,
                    prediction = prediction,
                    lastStart = lastStart,
                    cycleLength = effectiveCycle,
                    cycles = cycles,
                    repo = repo,
                    dueDate = dueDate,
                    symptomsByDay = symptomLogs.associate {
                        LocalDate.ofEpochDay(it.dateEpochDay) to it.symptomsCsv
                    },
                    historyPeriodLengths = historyPeriodLengths,
                    smartCalculate = s.smartCalculate,
                    onMode = ::requestMode,
                    onProfile = { tab = Tab.PROFILE },
                    onLogDay = { day, category -> logRequest = LogRequest(day, category) },
                )
                tab == Tab.WELLBEING -> WellbeingScreen(
                    repo, s,
                    exploreMode = exploreMode,
                    onMode = ::requestMode,
                    onProfile = { tab = Tab.PROFILE },
                    onBack = { tab = Tab.HOME },
                )
                else -> ProfileScreen(
                    repo, pinStore, s,
                    personalAnswers = personalAnswers,
                    onOpenQuestions = { showQuestions = true },
                    onAnswersErased = { personalAnswers = PersonalAnswers() },
                    onSettings = onSettings,
                )
            }
        }
    }

    // Questionnaire offer after Begin, and revisit from Home/Profile.
    // Never gating: skip-all saves a settled stamp and lands on Home.
    LaunchedEffect(offerQuestionsAfterBegin, s.onboarded) {
        if (offerQuestionsAfterBegin && s.onboarded && !personalAnswers.settled) {
            showQuestions = true
        }
        offerQuestionsAfterBegin = false
    }
    if (showQuestions) {
        AlertDialog(
            onDismissRequest = { showQuestions = false },
            title = { Text(stringResource(R.string.onboarding_eyebrow)) },
            text = {
                PersonalizationQuestions(
                    modeKey = when (s.mode) {
                        Mode.TTC -> "ttc"
                        Mode.PREGNANCY, Mode.POSTPARTUM, Mode.BABY -> "pregnancy"
                        Mode.PERIOD -> "period"
                    },
                    initial = personalAnswers,
                    onFinish = { answers ->
                        personalAnswers = answers
                        PersonalizationStore.save(context, answers)
                        showQuestions = false
                    },
                    onSkipAll = { answers ->
                        personalAnswers = answers
                        PersonalizationStore.save(context, answers)
                        showQuestions = false
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = { showQuestions = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
    switchNote?.let { note ->
        AlertDialog(
            onDismissRequest = { switchNote = null },
            title = { Text(stringResource(R.string.transition_new_chapter)) },
            text = { Text(note) },
            confirmButton = {
                TextButton(onClick = { switchNote = null }) {
                    Text(stringResource(R.string.action_got_it))
                }
            },
        )
    }
    if (showBirthDatePicker) {
        SelvaneDatePickerDialog(
            title = "Birth date",
            initial = postpartumBaby.postpartum.birthEpochDay
                ?.let { LocalDate.ofEpochDay(it) } ?: today,
            minDate = today.minusDays(730),
            maxDate = today,
            supporting = "Recovery days count from this date. Change it anytime.",
            onDismiss = { showBirthDatePicker = false },
            onPick = { date ->
                showBirthDatePicker = false
                updatePostpartumBaby(
                    postpartumBaby.copy(
                        postpartum = postpartumBaby.postpartum
                            .copy(birthEpochDay = date.toEpochDay()),
                        baby = if (postpartumBaby.baby.birthEpochDay == null)
                            postpartumBaby.baby.copy(birthEpochDay = date.toEpochDay())
                        else postpartumBaby.baby,
                    ),
                )
            },
        )
    }
    if (showBabyProfile) {
        BabyProfileDialog(
            baby = postpartumBaby.baby,
            today = today,
            onDismiss = { showBabyProfile = false },
            onSave = { name, birth ->
                showBabyProfile = false
                updatePostpartumBaby(
                    postpartumBaby.copy(
                        baby = postpartumBaby.baby.copy(
                            name = name.take(60),
                            birthEpochDay = birth?.toEpochDay()
                                ?: postpartumBaby.baby.birthEpochDay,
                        ),
                        postpartum = if (postpartumBaby.postpartum.birthEpochDay == null &&
                            birth != null
                        ) postpartumBaby.postpartum.copy(birthEpochDay = birth.toEpochDay())
                        else postpartumBaby.postpartum,
                    ),
                )
            },
        )
    }
    if (showGrowthDialog) {
        GrowthDialog(
            unitsMetric = s.unitsMetric,
            onDismiss = { showGrowthDialog = false },
            onSave = { weightKg, lengthCm ->
                showGrowthDialog = false
                updatePostpartumBaby(
                    postpartumBaby.copy(
                        baby = postpartumBaby.baby.withGrowth(
                            GrowthEntry(
                                dateEpochDay = today.toEpochDay(),
                                weightKg = weightKg,
                                lengthCm = lengthCm,
                            ),
                        ),
                    ),
                )
            },
        )
    }

    logRequest?.let { request ->
        val date = request.date
        val existing = symptomLogs.firstOrNull { it.dateEpochDay == date.toEpochDay() }
        val yesterday = symptomLogs.firstOrNull {
            it.dateEpochDay == date.minusDays(1).toEpochDay()
        }
        val frequent = symptomLogs.flatMap { it.symptomsCsv.split(",") }
            .map { it.trim() }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(6).map { it.key }
        SymptomSheet(
            date = date,
            cycleDay = if (hasCycles)
                (ChronoUnit.DAYS.between(lastStart, date).toInt() + 1).takeIf { it in 1..90 }
            else null,
            initial = existing,
            yesterday = yesterday,
            frequent = frequent,
            initialCategory = request.category,
            initialWeightKg = weights.firstOrNull { it.dateEpochDay == date.toEpochDay() }?.weightKg,
            weightSuggestionKg = weights.maxByOrNull { it.dateEpochDay }?.weightKg,
            unitsMetric = s.unitsMetric,
            onDateChange = { logRequest = request.copy(date = it) },
            onAutosave = { symptoms, note, water, sleepHours ->
                scope.launch {
                    repo.saveSymptoms(date, symptoms, note.ifBlank { null }, water, sleepHours)
                }
            },
            onWeight = { kg ->
                scope.launch {
                    if (kg == null) repo.deleteWeight(date)
                    else repo.saveWeight(
                        date, kg,
                        if (s.mode == Mode.PREGNANCY) gestational.weeks else null,
                    )
                }
            },
            onDismiss = { logRequest = null },
        )
    }

    if (showEndFlow) {
        EndOfPregnancyFlow(
            settings = s,
            suggestedNext = endFlowTarget,
            onDismiss = { showEndFlow = false },
            onComplete = { updated ->
                showEndFlow = false
                tab = Tab.HOME
                // Arriving into postpartum/baby: start counting from
                // today if no birth date is recorded yet. She can correct
                // it anytime from Home; nothing else is assumed.
                if (updated.mode == Mode.POSTPARTUM || updated.mode == Mode.BABY) {
                    val pp = postpartumBaby.postpartum
                    val baby = postpartumBaby.baby
                    updatePostpartumBaby(
                        postpartumBaby.copy(
                            postpartum = if (pp.birthEpochDay == null)
                                pp.copy(birthEpochDay = today.toEpochDay()) else pp,
                            baby = if (baby.birthEpochDay == null)
                                baby.copy(birthEpochDay = today.toEpochDay()) else baby,
                        ),
                    )
                }
                onSettings(updated)
            },
        )
    }
    if (showDueSetup) {
        DueDateSetupSheet(
            onDismiss = { showDueSetup = false },
            onSetDue = { due ->
                showDueSetup = false
                tab = Tab.HOME
                onSettings(s.copy(mode = Mode.PREGNANCY, dueEpochDay = due.toEpochDay()))
            },
        )
    }
    if (showPositiveTest) {
        PositiveTestSheet(
            lastStart = if (hasCycles) lastStart else null,
            onDismiss = { showPositiveTest = false },
            onBeginPregnancy = { due ->
                showPositiveTest = false
                tab = Tab.HOME
                onSettings(s.copy(mode = Mode.PREGNANCY, dueEpochDay = due.toEpochDay()))
            },
            onChooseWeeks = {
                showPositiveTest = false
                showDueSetup = true
            },
        )
    }
}

// ---- Threshold moments: positive test, due-date setup, end of pregnancy ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PositiveTestSheet(
    lastStart: LocalDate?,
    onDismiss: () -> Unit,
    onBeginPregnancy: (LocalDate) -> Unit,
    onChooseWeeks: () -> Unit,
) {
    val today = LocalDate.now()
    val dueFromLmp = lastStart
        ?.takeIf { ChronoUnit.DAYS.between(it, today) in 0..84 }
        ?.let { PregnancyMath.dueDateFromLmp(it) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Icon(SelvaneIcons.Moon, contentDescription = null, tint = Brand.Apricot, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(12.dp))
            Text("A positive test", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Text(
                "Take a breath. There's no rush to do anything " +
                    "today. When you're ready, Selvane can walk with you week by " +
                    "week, still only on this phone.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(20.dp))
            if (dueFromLmp != null) {
                RosePillButton("Begin pregnancy tracking") { onBeginPregnancy(dueFromLmp) }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Due date estimated ${dueFromLmp.format(dateFmt)} from your last " +
                        "period — you can change it anytime in Profile.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = onChooseWeeks) { Text("I'd rather set how far along I am") }
                }
            } else {
                RosePillButton("Begin pregnancy tracking", onClick = onChooseWeeks)
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onDismiss) { Text("Not yet — just let me sit with this") }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun DueDateSetup(
    settings: Settings,
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    onSetDue: (LocalDate) -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        SelvaneHeader(settings, onMode, onProfile)
        Spacer(Modifier.height(28.dp))
        Text("A new chapter", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(12.dp))
        Text(
            "Selvane doesn't have a due date for you yet, and it won't invent one. " +
                "Tell it roughly how far along you are, and it will walk from there.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(20.dp))
        WeeksPicker(onSetDue)
        Spacer(Modifier.height(28.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueDateSetupSheet(onDismiss: () -> Unit, onSetDue: (LocalDate) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text("A new chapter", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Text(
                "How far along are you, roughly? You can change the due date " +
                    "anytime in Profile — this only sets the starting moon.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(20.dp))
            WeeksPicker(onSetDue)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onDismiss) { Text("Not now") }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun WeeksPicker(onSetDue: (LocalDate) -> Unit) {
    var weeks by remember { mutableStateOf(12f) }
    var pickedDue by remember { mutableStateOf<LocalDate?>(null) }
    var showDuePicker by remember { mutableStateOf(false) }
    var showLmpPicker by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val estimatedDue = pickedDue ?: PregnancyMath.dueDateFromWeeksPregnant(
        weeks.toInt().coerceIn(1, 42), 0, today,
    )
    PlumCard {
        Text(
            "I am about ${weeks.toInt()} weeks pregnant",
            style = MaterialTheme.typography.titleLarge,
        )
        Slider(weeks, { weeks = it; pickedDue = null }, valueRange = 1f..42f, steps = 40)
        Text(
            "Estimated due date " + estimatedDue.format(dateFmt) +
                " · last period around " + ReminderMath.lmpFromDue(estimatedDue).format(dateFmt),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium.tabular(),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Dates are estimated from a 280-day count from the first day of " +
                "your last period. Your clinician's date always wins — change " +
                "it anytime.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SelvaneChip("Pick due date", selected = false) { showDuePicker = true }
            SelvaneChip("Pick last period", selected = false) { showLmpPicker = true }
        }
    }
    Spacer(Modifier.height(16.dp))
    RosePillButton("Begin") { onSetDue(estimatedDue) }
    if (showDuePicker) {
        DueDatePickerDialog(
            initialDue = estimatedDue,
            onDismiss = { showDuePicker = false },
            onPick = { due -> pickedDue = due; showDuePicker = false },
        )
    }
    if (showLmpPicker) {
        LmpDatePickerDialog(
            initialLmp = ReminderMath.lmpFromDue(estimatedDue),
            onDismiss = { showLmpPicker = false },
            onPick = { lmp -> pickedDue = ReminderMath.dueFromLmp(lmp); showLmpPicker = false },
        )
    }
}

/**
 * Material3 date picker for the estimated due date. Reasonable range only:
 * up to four weeks past (a due date just gone by is real) and 42 weeks
 * ahead. Conversion is the documented 280-day count from the first day of
 * the last period (see ReminderMath); copy always says "estimated".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DueDatePickerDialog(
    initialDue: LocalDate?,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    SelvaneDatePickerDialog(
        title = "Estimated due date",
        initial = (initialDue ?: today.plusDays(84))
            .coerceIn(today.minusDays(28), today.plusDays(294)),
        minDate = today.minusDays(28),
        maxDate = today.plusDays(294),
        supporting = "Estimated from a 280-day count. Change it anytime.",
        onDismiss = onDismiss,
        onPick = onPick,
    )
}

/** Date picker for the first day of the last period (LMP); due = LMP + 280 days. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LmpDatePickerDialog(
    initialLmp: LocalDate?,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    SelvaneDatePickerDialog(
        title = "Last period started",
        initial = (initialLmp ?: today.minusDays(28))
            .coerceIn(today.minusDays(294), today),
        minDate = today.minusDays(294),
        maxDate = today,
        supporting = "Your estimated due date is 280 days after this date.",
        onDismiss = onDismiss,
        onPick = onPick,
    )
}

/**
 * One date-picker dialog for the app: Material3 [DatePicker] in a
 * [DatePickerDialog], selectable dates clamped to [minDate]..[maxDate],
 * confirm disabled outside the range. Material3 works in UTC millis, so
 * conversion goes through UTC explicitly — local midnight would drift a
 * day in positive-offset timezones.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelvaneDatePickerDialog(
    title: String,
    initial: LocalDate,
    minDate: LocalDate,
    maxDate: LocalDate,
    supporting: String? = null,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    fun LocalDate.toUtcMillis(): Long =
        atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val minMillis = minDate.toUtcMillis()
    val maxMillis = maxDate.toUtcMillis()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.coerceIn(minDate, maxDate).toUtcMillis(),
        yearRange = minDate.year..maxDate.year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis in minMillis..maxMillis
            override fun isSelectableYear(year: Int): Boolean =
                year in minDate.year..maxDate.year
        },
    )
    val selected = state.selectedDateMillis?.let {
        java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
    }
    val valid = selected != null && !selected.isBefore(minDate) && !selected.isAfter(maxDate)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { if (valid && selected != null) onPick(selected) },
                enabled = valid,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Use this date", style = MaterialTheme.typography.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge)
            }
        },
    ) {
        Column {
            DatePicker(state = state, title = {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = Space.Xl, end = Space.Xl, top = Space.Lg),
                )
            })
            if (supporting != null) {
                Text(
                    supporting,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = Space.Xl, vertical = Space.Xs),
                )
            }
            if (!valid) {
                Text(
                    "Pick a date between ${minDate.format(dateFmt)} and ${maxDate.format(dateFmt)}.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    modifier = Modifier.padding(horizontal = Space.Xl, vertical = Space.Xs),
                )
            }
        }
    }
}

private enum class PregnancyEnding { ARRIVED, ENDED, EXPLORING }

/**
 * End-of-pregnancy / loss / baby-arrived flow. Gentle, multi-step, in her
 * words. Nothing is deleted: letters, notes and cycle history stay. Only
 * the countdown stops (due date cleared), unless she is just exploring.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EndOfPregnancyFlow(
    settings: Settings,
    suggestedNext: Mode?,
    onDismiss: () -> Unit,
    onComplete: (Settings) -> Unit,
) {
    var step by remember { mutableStateOf(0) }
    var ending by remember { mutableStateOf<PregnancyEnding?>(null) }
    var next by remember { mutableStateOf(suggestedNext ?: Mode.PERIOD) }
    var rest by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            Icon(SelvaneIcons.Moon, contentDescription = null, tint = Brand.Apricot, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(12.dp))
            when (step) {
                0 -> {
                    Text("Before anything changes", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Whatever has happened, take your time. Nothing you choose " +
                            "here deletes anything — your letters, notes and history " +
                            "stay safely on this phone, for whenever you want them.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(20.dp))
                    EndingChoice("My baby has arrived") {
                        ending = PregnancyEnding.ARRIVED; step = 1
                    }
                    Spacer(Modifier.height(12.dp))
                    EndingChoice("My pregnancy has ended") {
                        ending = PregnancyEnding.ENDED; step = 1
                    }
                    Spacer(Modifier.height(12.dp))
                    EndingChoice("I'm just switching views for now") {
                        ending = PregnancyEnding.EXPLORING; step = 1
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = onDismiss) { Text("Not now") }
                    }
                }
                1 -> {
                    when (ending) {
                        PregnancyEnding.ARRIVED -> {
                            Text("Your baby is here", style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Your pregnancy letters and notes " +
                                    "are kept as a keepsake, and the week-by-week " +
                                    "countdown will quietly stop. Rest and recovery " +
                                    "come first. Postpartum mode follows your " +
                                    "recovery day by day, and baby mode keeps " +
                                    "feeding, sleep and growth — choose either, " +
                                    "or neither, and change anytime.",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        PregnancyEnding.ENDED -> {
                            Text("I'm so sorry", style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Thank you for trusting Selvane with this. There is " +
                                    "no right way to feel, and nothing you need to do " +
                                    "here. Your letters and notes stay kept, privately, " +
                                    "for as long as you want them — you can revisit " +
                                    "them, or never open them again. The countdown " +
                                    "will stop, so nothing here keeps counting.",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "Please lean on people you trust, and your clinician, " +
                                    "for support and follow-up care. If you ever have " +
                                    "heavy bleeding, fever, or severe pain, seek care " +
                                    "promptly.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        else -> {
                            Text("Just looking around", style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "That's fine. Your due date and pregnancy data stay " +
                                    "exactly as they are, and you can come back to " +
                                    "Pregnancy mode anytime.",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                    RosePillButton("Continue") { step = 2 }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { step = 0 }) { Text("Back") }
                    }
                }
                else -> {
                    Text("What would feel right now?", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "You can change this anytime. Nothing is deleted either way.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(20.dp))
                    if (ending == PregnancyEnding.ARRIVED ||
                        ending == PregnancyEnding.EXPLORING
                    ) {
                        NextChoice(
                            "Postpartum recovery",
                            "Your healing, bleeding, mood and rest, day by day. " +
                                "Counting starts today — correct the birth date anytime.",
                            selected = !rest && next == Mode.POSTPARTUM,
                        ) { next = Mode.POSTPARTUM; rest = false }
                        Spacer(Modifier.height(12.dp))
                        NextChoice(
                            "Baby",
                            "Feeding, sleep, growth and milestones in one calm place.",
                            selected = !rest && next == Mode.BABY,
                        ) { next = Mode.BABY; rest = false }
                        Spacer(Modifier.height(12.dp))
                    }
                    NextChoice(
                        "Track my period",
                        "Gentle cycle tracking, when it returns.",
                        selected = !rest && next == Mode.PERIOD,
                    ) { next = Mode.PERIOD; rest = false }
                    Spacer(Modifier.height(12.dp))
                    if (ending != PregnancyEnding.ARRIVED) {
                        NextChoice(
                            "Trying to conceive",
                            "Fertile windows and the two-week wait, at your pace.",
                            selected = !rest && next == Mode.TTC,
                        ) { next = Mode.TTC; rest = false }
                        Spacer(Modifier.height(12.dp))
                    }
                    NextChoice(
                        "Just rest",
                        "Period tracking with reminders off. Quiet, until you say otherwise.",
                        selected = rest,
                    ) { rest = true }
                    Spacer(Modifier.height(24.dp))
                    RosePillButton("Done") {
                        val exploring = ending == PregnancyEnding.EXPLORING
                        onComplete(
                            settings.copy(
                                mode = if (rest) Mode.PERIOD else next,
                                dueEpochDay = if (exploring) settings.dueEpochDay else null,
                                remindPeriod = if (rest) false else settings.remindPeriod,
                                remindFertile = if (rest) false else settings.remindFertile,
                            )
                        )
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { step = 1 }) { Text("Back") }
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

/** Baby name + birth date editing, from Baby home. Both optional. */
@Composable
private fun BabyProfileDialog(
    baby: BabyState,
    today: LocalDate,
    onDismiss: () -> Unit,
    onSave: (name: String, birth: LocalDate?) -> Unit,
) {
    var name by remember(baby.name) { mutableStateOf(baby.name) }
    var birth by remember(baby.birthEpochDay) {
        mutableStateOf(baby.birthEpochDay?.let { LocalDate.ofEpochDay(it) })
    }
    var picking by remember { mutableStateOf(false) }
    if (picking) {
        SelvaneDatePickerDialog(
            title = "Baby's birth date",
            initial = birth ?: today,
            minDate = today.minusDays(1825),
            maxDate = today,
            supporting = "Age and milestones count from this date.",
            onDismiss = { picking = false },
            onPick = { birth = it; picking = false },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Baby's profile") },
        text = {
            Column {
                OutlinedTextField(
                    name, { name = it.take(60) },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    shape = Radius.Control,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.Md))
                Text(
                    birth?.let { "Born ${it.format(dateFmt)}" }
                        ?: "No birth date yet",
                    style = MaterialTheme.typography.bodyLarge.tabular(),
                )
                TextButton(
                    onClick = { picking = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text(if (birth == null) "Add birth date" else "Change birth date") }
                Text(
                    "Kept only on this phone, like everything in Selvane.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), birth) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        },
    )
}

/** One growth measurement for today; either field may be left blank. */
@Composable
private fun GrowthDialog(
    unitsMetric: Boolean,
    onDismiss: () -> Unit,
    onSave: (weightKg: Double?, lengthCm: Double?) -> Unit,
) {
    var weightText by remember { mutableStateOf("") }
    var lengthText by remember { mutableStateOf("") }
    val weight = weightText.replace(',', '.').toDoubleOrNull()
        ?.let { if (unitsMetric) it else it / 2.20462 }
        ?.takeIf { it in 0.5..40.0 }
    val length = lengthText.replace(',', '.').toDoubleOrNull()
        ?.let { if (unitsMetric) it else it * 2.54 }
        ?.takeIf { it in 20.0..140.0 }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a measurement") },
        text = {
            Column {
                OutlinedTextField(
                    weightText, { weightText = it },
                    label = { Text(if (unitsMetric) "Weight in kg" else "Weight in lb") },
                    singleLine = true,
                    shape = Radius.Control,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.Md))
                OutlinedTextField(
                    lengthText, { lengthText = it },
                    label = { Text(if (unitsMetric) "Length in cm" else "Length in inches") },
                    singleLine = true,
                    shape = Radius.Control,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.Sm))
                Text(
                    "One or both — only what you measured. No charts of " +
                        "judgement here, just your own record.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(weight, length) },
                enabled = weight != null || length != null,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun EndingChoice(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = Radius.Control,
    ) { Text(label, style = MaterialTheme.typography.labelLarge) }
}

@Composable
private fun NextChoice(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(Radius.Card)
            .background(if (selected) Brand.PlumDeep else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) Brand.RoseGold.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                Radius.Card,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = Space.Card, vertical = Space.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
        }
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (selected) Brand.RoseGold else Color.Transparent)
                .border(1.4.dp, if (selected) Brand.RoseGold else Brand.MutedPlum, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(Brand.PlumInk))
        }
    }
}

/**
 * First-run trust screen — parity with selvane-first-run.png:
 * moon dots + wordmark over night-garden orbits, serif promise,
 * three trust rows, mode cards with radio, rose Get started pill.
 * Extra (functional, below the fold): optional name + last-period /
 * weeks-pregnant setup so predictions start real, plus sample-data skip.
 */
@Composable
private fun Onboarding(
    settings: Settings,
    onDone: (
        mode: Mode, name: String, lastPeriod: LocalDate?,
        pickedDue: LocalDate?, weeksPregnant: Int, explore: Boolean,
    ) -> Unit,
) {
    var mode by remember { mutableStateOf(settings.mode) }
    var name by remember { mutableStateOf(settings.userName) }
    var daysAgo by remember { mutableStateOf(13f) }
    var weeks by remember { mutableStateOf(12f) }
    // Picked calendar dates override the sliders when set (audit: a slider
    // alone cannot say "last period was 60 days ago" or a real due date).
    var pickedLastPeriod by remember { mutableStateOf<LocalDate?>(null) }
    var pickedDue by remember { mutableStateOf<LocalDate?>(null) }
    var showLastPeriodPicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val lastPeriod = pickedLastPeriod ?: today.minusDays(daysAgo.toInt().toLong())
    val estimatedDue = pickedDue ?: PregnancyMath.dueDateFromWeeksPregnant(
        weeks.toInt().coerceIn(1, 42), 0, today,
    )
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    ) {
        Box(Modifier.fillMaxWidth().clip(Radius.Panel)) {
            HeroBackground("", Modifier.matchParentSize(), artId = "onboarding_welcome")
        NightGarden(Modifier.fillMaxWidth(), litCount = 0, phaseProgress = 0f) {
            Column(
                Modifier.fillMaxWidth().padding(top = Space.Section, bottom = Space.Xs),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MoonDots(litIndex = 0)
                Spacer(Modifier.height(Space.Lg))
                Text(Brand.AppName, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(32.dp))
                Text(
                    "Your cycle, kept only\nby you.",
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
        }
        Spacer(Modifier.height(32.dp))
        TrustRow(SelvaneIcons.Lock, "No account · no cloud")
        TrustRow(SelvaneIcons.Home, "Everything stays on your phone")
        TrustRow(SelvaneIcons.HeartOutline, "No ads · no tracking")
        Spacer(Modifier.height(32.dp))
        Text("Choose what to track",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        ModeCard("My period", "Track your cycle, flow, and daily patterns", mode == Mode.PERIOD) { mode = Mode.PERIOD }
        Spacer(Modifier.height(12.dp))
        ModeCard("Trying to conceive", "Follow fertile windows and ovulation estimates", mode == Mode.TTC) { mode = Mode.TTC }
        Spacer(Modifier.height(12.dp))
        ModeCard("My pregnancy", "Week-by-week guidance kept private", mode == Mode.PREGNANCY) { mode = Mode.PREGNANCY }
        Spacer(Modifier.height(24.dp))
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(30) },
            label = { Text("Your name (optional)") },
            singleLine = true,
            shape = Radius.Control,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Card(
            Modifier.fillMaxWidth(), shape = Radius.Card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(Modifier.padding(Space.Card)) {
                if (mode == Mode.PREGNANCY) {
                    Text("I am about ${weeks.toInt()} weeks pregnant",
                        style = MaterialTheme.typography.titleMedium)
                    Slider(weeks, { weeks = it; pickedDue = null },
                        valueRange = 1f..42f, steps = 40)
                    Text(
                        "Estimated due date ${estimatedDue.format(dateFmt)} — " +
                            "estimated from a 280-day count from your last period. " +
                            "Change it anytime.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SelvaneChip("Pick due date", selected = false) { showDuePicker = true }
                        SelvaneChip("Pick last period", selected = false) {
                            showLastPeriodPicker = true
                        }
                    }
                } else {
                    Text(
                        "Last period started ${lastPeriod.format(dateFmt)}",
                        style = MaterialTheme.typography.titleMedium.tabular(),
                    )
                    Slider(daysAgo, { daysAgo = it; pickedLastPeriod = null },
                        valueRange = 0f..40f, steps = 39)
                    Text(
                        "Predictions sharpen as you log each cycle. Longer ago " +
                            "than the slider reaches? Pick the real date — Selvane " +
                            "will show it as late rather than guess.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    SelvaneChip("Pick last period date", selected = false) {
                        showLastPeriodPicker = true
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        RosePillButton("Begin") {
            onDone(mode, name.trim(), lastPeriod, pickedDue, weeks.toInt(), false)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Works fully offline · change this anytime",
            Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = {
                onDone(mode, name.trim(), lastPeriod, pickedDue, weeks.toInt(), true)
            }) {
                Text("Look around first", color = Brand.RoseSoft)
            }
        }
        Spacer(Modifier.height(28.dp))
    }
    if (showDuePicker) {
        DueDatePickerDialog(
            initialDue = estimatedDue,
            onDismiss = { showDuePicker = false },
            onPick = { due -> pickedDue = due; showDuePicker = false },
        )
    }
    if (showLastPeriodPicker) {
        LmpDatePickerDialog(
            initialLmp = if (mode == Mode.PREGNANCY)
                ReminderMath.lmpFromDue(estimatedDue) else lastPeriod,
            onDismiss = { showLastPeriodPicker = false },
            onPick = { lmp ->
                if (mode == Mode.PREGNANCY) pickedDue = ReminderMath.dueFromLmp(lmp)
                else pickedLastPeriod = lmp
                showLastPeriodPicker = false
            },
        )
    }
}

@Composable
private fun TrustRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        Modifier.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Brand.IconDim, modifier = Modifier.size(SelvaneIcons.IconSize))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ModeCard(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(Radius.Card)
            .background(if (selected) Brand.PlumDeep else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) Brand.RoseGold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                Radius.Card,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = Space.Card, vertical = Space.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
        }
        Box(
            Modifier.size(28.dp).clip(CircleShape)
                .background(if (selected) Brand.RoseGold else Color.Transparent)
                .border(1.4.dp, if (selected) Brand.RoseGold else Brand.MutedPlum, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(Brand.PlumInk))
        }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = Space.Xs),
        shape = Radius.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(Space.Card)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** Plain plum card without a title — parity screens compose their own headings. */
@Composable
fun PlumCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        shape = Radius.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(Space.Card)) { content() }
    }
}

fun phaseLabel(phase: CyclePhase): String = when (phase) {
    CyclePhase.PERIOD -> "Period"
    CyclePhase.FOLLICULAR -> "Follicular"
    CyclePhase.FERTILE -> "Fertile window"
    CyclePhase.OVULATION -> "Ovulation"
    CyclePhase.LUTEAL -> "Luteal"
    CyclePhase.LATE -> "Period due"
}

/**
 * Calendar — parity with selvane-calendar.png, with Wave 1 honesty and
 * Wave A/B completeness:
 *  - Period/TTC: logged period days are filled rose; predicted days are
 *    hollow dashed, so a forecast never looks like a fact. Past days are
 *    classified from the actual surrounding cycle starts, not extrapolated
 *    backwards from the latest one. The selected-day card describes the
 *    SELECTED day (the audit bug was it always describing today), and a
 *    past day can add / edit / delete a period start (backfill), which
 *    recomputes predictions through the cycles flow.
 *  - Pregnancy: week-start markers, the estimated due date, appointment
 *    and next-reminder days; the selected-day card speaks in weeks.
 */
@Composable
private fun CalendarScreen(
    settings: Settings,
    prediction: CyclePrediction,
    lastStart: LocalDate,
    cycleLength: Int,
    cycles: List<PeriodCycleEntity>,
    repo: Repository,
    dueDate: LocalDate?,
    symptomsByDay: Map<LocalDate, String>,
    historyPeriodLengths: List<Int> = emptyList(),
    smartCalculate: Boolean = true,
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    onLogDay: (LocalDate, String?) -> Unit,
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val today = LocalDate.now()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val isPregnancy = settings.mode == Mode.PREGNANCY && dueDate != null
    // Postpartum/baby: no cycle predictions or period backfill — the
    // calendar is a quiet record of logged days, nothing projected.
    val isPostpartumBaby = settings.mode == Mode.POSTPARTUM || settings.mode == Mode.BABY
    var appointment by remember {
        mutableStateOf(ReminderPreferences.read(context).appointment)
    }
    var backfillTarget by remember { mutableStateOf<PeriodCycleEntity?>(null) }
    var showBackfill by remember { mutableStateOf(false) }
    var backfillError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<PeriodCycleEntity?>(null) }
    var showAppointmentEditor by remember { mutableStateOf(false) }
    val cycleStarts = remember(cycles) {
        cycles.map { LocalDate.ofEpochDay(it.startEpochDay) }.distinct().sorted()
    }
    val actualPeriodDays = remember(cycles) {
        buildSet {
            cycles.forEach { c ->
                val start = LocalDate.ofEpochDay(c.startEpochDay)
                for (i in 0 until c.periodDays.coerceIn(1, 15)) add(start.plusDays(i.toLong()))
            }
        }
    }
    // Phase for a day from the actual cycle that contains it; future days
    // beyond the last start roll forward on the effective cycle length.
    fun phaseForDay(date: LocalDate): CyclePhase? {
        if (cycleStarts.isEmpty()) {
            return CycleMath.classifyDay(
                date, lastStart, cycleLength, settings.periodLength,
                settings.lutealLength,
                historyPeriodLengths = historyPeriodLengths,
                useSmartPeriodLength = smartCalculate,
            )
        }
        if (date.isBefore(cycleStarts.first())) return null
        val start = cycleStarts.last { !it.isAfter(date) }
        val next = cycleStarts.firstOrNull { it.isAfter(date) }
        val len = next?.let { ChronoUnit.DAYS.between(start, it).toInt() }
            ?.takeIf { it in 15..90 } ?: cycleLength
        // A logged cycle's own period length is fact for its days; the
        // smart average only shapes projected (unlogged) cycles.
        val logged = cycles.firstOrNull { it.startEpochDay == start.toEpochDay() }
        return if (logged != null && next != null) {
            CycleMath.classifyDay(
                date, start, len, logged.periodDays, settings.lutealLength,
                useSmartPeriodLength = false,
            )
        } else {
            CycleMath.classifyDay(
                date, start, len, settings.periodLength, settings.lutealLength,
                historyPeriodLengths = historyPeriodLengths,
                useSmartPeriodLength = smartCalculate,
            )
        }
    }
    fun containingCycle(date: LocalDate): PeriodCycleEntity? = cycles
        .filter { c ->
            val start = LocalDate.ofEpochDay(c.startEpochDay)
            !date.isBefore(start) && date.isBefore(start.plusDays(c.periodDays.coerceIn(1, 15).toLong()))
        }
        .maxByOrNull { it.startEpochDay }
    // Next weekly-milestone reminder day, so reminder days show on the grid.
    val nextReminderDay = remember(isPregnancy, dueDate, appointment) {
        if (!isPregnancy || dueDate == null) null
        else ReminderScheduler.upcoming(context).values.minOrNull()?.toLocalDate()
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(24.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.tab_calendar), style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.weight(1f))
            }
            if (isPostpartumBaby) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (settings.mode == Mode.POSTPARTUM)
                        "Your recovery days, as logged. Nothing is predicted here."
                    else "Baby days, as logged. Nothing is predicted here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth().clip(Radius.Card)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Card)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonthArrow(forward = false, desc = "Previous month") { month = month.minusMonths(1) }
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                )
                MonthArrow(forward = true, desc = "Next month") { month = month.plusMonths(1) }
            }
            Spacer(Modifier.height(20.dp))
            PlumCard {
                Row(Modifier.fillMaxWidth()) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                val first = month.atDay(1)
                val lead = first.dayOfWeek.value - 1 // Monday-first, real maths
                val days = month.lengthOfMonth()
                val rows = (lead + days + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (r in 0 until rows) {
                        Row(Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c - lead + 1
                                Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                    if (dayNum in 1..days) {
                                        val date = month.atDay(dayNum)
                                        val weekStart = isPregnancy && dueDate != null &&
                                            ReminderMath.isWeekStart(dueDate, date)
                                        DayCell(
                                            dayNum = dayNum,
                                            phase = if (isPregnancy || isPostpartumBaby) null
                                                else phaseForDay(date),
                                            isActualPeriod = !isPregnancy && !isPostpartumBaby &&
                                                date in actualPeriodDays,
                                            isToday = date == today,
                                            isSelected = date == selected,
                                            hasSymptoms = !symptomsByDay[date].isNullOrBlank(),
                                            isWeekStart = weekStart,
                                            isDueDate = isPregnancy && date == dueDate,
                                            isAppointment = appointment?.toLocalDate() == date,
                                            isReminderDay = date == nextReminderDay,
                                            description = dayDescription(
                                                date, today, isPregnancy, dueDate,
                                                actualPeriod = !isPostpartumBaby &&
                                                    date in actualPeriodDays,
                                                phase = if (isPregnancy || isPostpartumBaby) null
                                                    else phaseForDay(date),
                                                appointment = appointment?.toLocalDate() == date,
                                            ),
                                        ) { selected = date }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                if (isPostpartumBaby) {
                    LegendRows(
                        listOf(
                            "Logged" to LegendKind.LOGGED,
                            "Today" to LegendKind.TODAY,
                        )
                    )
                } else if (isPregnancy) {
                    LegendRows(
                        listOf(
                            "Week starts" to LegendKind.WEEK_START,
                            "Due date (estimated)" to LegendKind.DUE,
                            "Appointment" to LegendKind.APPOINTMENT,
                            "Today" to LegendKind.TODAY,
                        )
                    )
                } else {
                    LegendRows(
                        listOf(
                            "Logged" to LegendKind.LOGGED,
                            "Expected" to LegendKind.EXPECTED,
                            "Fertile" to LegendKind.FERTILE,
                            "Today" to LegendKind.TODAY,
                        )
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            // ---- Selected-day card: always about the selected day. ----
            val selPhase = if (isPregnancy || isPostpartumBaby) null else phaseForDay(selected)
            val containing = if (isPostpartumBaby) null else containingCycle(selected)
            val selCycleDay = if (isPostpartumBaby) null
            else cycleStarts.lastOrNull { !it.isAfter(selected) }
                ?.let { (ChronoUnit.DAYS.between(it, selected).toInt() + 1) }
                ?.takeIf { it in 1..90 }
            PlumCard {
                Text(
                    buildString {
                        append(selected.format(DateTimeFormatter.ofPattern("EEEE d MMMM")))
                        when {
                            isPregnancy && dueDate != null -> {
                                val weeks = ReminderMath.completedWeeksOn(dueDate, selected)
                                val dayInWeek = ChronoUnit.DAYS.between(
                                    ReminderMath.weekStartDate(dueDate, weeks.coerceIn(0, 45)),
                                    selected,
                                ).toInt() + 1
                                if (weeks >= 0) append(" – week $weeks, day $dayInWeek")
                                if (selected == dueDate) append(", estimated due date")
                                else if (ReminderMath.isWeekStart(dueDate, selected))
                                    append(", week $weeks starts")
                            }
                            containing != null -> {
                                if (selCycleDay != null) append(" – Day $selCycleDay")
                                append(", Period (logged)")
                            }
                            else -> {
                                if (selCycleDay != null && !selected.isAfter(today))
                                    append(" – Day $selCycleDay")
                                if (selPhase != null) append(", ${phaseLabel(selPhase)} (estimated)")
                            }
                        }
                    },
                    style = MaterialTheme.typography.titleLarge.tabular(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    selectedDayBody(
                        selected = selected,
                        today = today,
                        isPregnancy = isPregnancy,
                        dueDate = dueDate,
                        appointment = appointment?.toLocalDate(),
                        containing = containing,
                        phase = selPhase,
                        prediction = prediction,
                        cycleStarts = cycleStarts,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge.tabular(),
                )

                // Period backfill (period/TTC, today or past only).
                if (!isPregnancy && !isPostpartumBaby) {
                    Spacer(Modifier.height(16.dp))
                    when {
                        selected.isAfter(today) -> Text(
                            "Period starts can be logged for today and past days.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        containing != null -> Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            SelvaneChip("Edit period", selected = false) {
                                backfillTarget = containing
                                backfillError = null
                                showBackfill = true
                            }
                            SelvaneChip("Delete period", selected = false) {
                                confirmDelete = containing
                            }
                        }
                        else -> SelvaneChip("Log period start here", selected = false) {
                            backfillTarget = null
                            backfillError = null
                            showBackfill = true
                        }
                    }
                }

                // Appointment setting (pregnancy).
                if (isPregnancy) {
                    Spacer(Modifier.height(16.dp))
                    val appt = appointment
                    if (appt != null && appt.toLocalDate() == selected) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            SelvaneChip("Change appointment time", selected = false) {
                                showAppointmentEditor = true
                            }
                            SelvaneChip("Clear appointment", selected = false) {
                                ReminderPreferences.clearAppointment(context)
                                appointment = null
                            }
                        }
                    } else if (!selected.isBefore(today)) {
                        SelvaneChip(
                            if (appt == null) "Set appointment this day"
                            else "Move appointment to this day",
                            selected = false,
                        ) { showAppointmentEditor = true }
                    }
                }

                val logged = symptomsByDay[selected]?.split(",")?.filter { it.isNotBlank() }.orEmpty()
                Spacer(Modifier.height(16.dp))
                if (logged.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        logged.forEach { s ->
                            SelvaneChip(s, selected = true) { onLogDay(selected, null) }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SelvaneChip("Mood", selected = false) { onLogDay(selected, "Mood") }
                        SelvaneChip("Sleep", selected = false) { onLogDay(selected, "Sleep") }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Nothing logged for this day yet — tap Log symptoms to add how it felt.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(20.dp))
            RosePillButton("Log symptoms") { onLogDay(selected, null) }
            Spacer(Modifier.height(20.dp))
            if (isPregnancy && dueDate != null) {
                PlumCard {
                    Text("This pregnancy", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    val weeksToday = ReminderMath.completedWeeksOn(dueDate, today)
                    Text(
                        "Week $weeksToday today · estimated due date " +
                            "${dueDate.format(dateFmt)} (280-day count from " +
                            "${ReminderMath.lmpFromDue(dueDate).format(dateFmt)}).",
                        style = MaterialTheme.typography.bodyLarge.tabular(),
                    )
                    val appt = appointment
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (appt != null)
                            "Next appointment ${appt.toLocalDate().format(dateFmt)} at " +
                                "%02d:%02d".format(appt.hour, appt.minute) +
                                ". Selvane reminds you the day before."
                        else "No appointment set. Tap a future day above to add one.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                    if (nextReminderDay != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Next reminder ${nextReminderDay.format(dateFmt)}.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                        )
                    }
                }
            } else if (isPostpartumBaby) {
                PlumCard {
                    Text(
                        if (settings.mode == Mode.POSTPARTUM) "Recovery record"
                        else "Baby record",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Your cycle history is kept exactly as it was, and " +
                            "returns whenever you switch back. For now this " +
                            "calendar simply shows what you log.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else if (cycleStarts.isEmpty()) {
                EmptyState(
                    "No cycles logged yet",
                    "When your period starts, log it from Home — or tap a past " +
                        "day above and choose Log period start here.",
                )
            } else {
                PlumCard {
                    Text("My cycles", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    val lengths = cycleStarts.zipWithNext { a, b ->
                        ChronoUnit.DAYS.between(a, b).toInt()
                    }
                    cycleStarts.asReversed().take(8).forEach { start ->
                        val idx = cycleStarts.indexOf(start)
                        val len = lengths.getOrNull(idx)
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.RoseGold))
                            Spacer(Modifier.size(12.dp))
                            Text(
                                "Started ${start.format(dateFmt)}" +
                                    (len?.let { " · $it-day cycle" } ?: " · current cycle"),
                                style = MaterialTheme.typography.bodyLarge.tabular(),
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        buildString {
                            append("Cycle length in use: $cycleLength days")
                            if (settings.smartCalculate && prediction.basisCycleCount > 0) {
                                append(", from ${prediction.basisCycleCount} cycles")
                                if (prediction.typicalCycleMinDays != null &&
                                    prediction.typicalCycleMaxDays != null
                                ) append(" (usually ${prediction.typicalCycleMinDays}–${prediction.typicalCycleMaxDays})")
                                if (prediction.excludedCycleCount > 0) {
                                    append(". ${prediction.excludedCycleCount} unusual " +
                                        (if (prediction.excludedCycleCount == 1) "cycle is" else "cycles are") +
                                        " set aside for the average and widen the window instead")
                                }
                                append(".")
                            } else if (settings.smartCalculate) {
                                append(" (early estimate — sharpens as you log).")
                            } else append(" (your set length).")
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showBackfill) {
        val target = backfillTarget
        PeriodEditSheet(
            initialStart = target?.let { LocalDate.ofEpochDay(it.startEpochDay) } ?: selected,
            initialLength = target?.periodDays?.coerceIn(1, 15) ?: settings.periodLength,
            isNew = target == null,
            otherStarts = cycleStarts.toSet() -
                setOfNotNull(target?.let { LocalDate.ofEpochDay(it.startEpochDay) }),
            error = backfillError,
            onDismiss = { showBackfill = false },
            onSave = { start, length ->
                scope.launch {
                    // Backfill/edit APIs validate overlap and future ends;
                    // a period starting today keeps the logPeriodStart path
                    // (its span legitimately runs into the coming days).
                    val targetStart = target?.let { LocalDate.ofEpochDay(it.startEpochDay) }
                    val result = when {
                        start == today && (target == null || targetStart == today) -> {
                            repo.logPeriodStart(start, length)
                            null
                        }
                        target == null -> repo.addPastPeriodDays(start, length)
                        else -> repo.editPeriod(
                            targetStart!!, start, start.plusDays(length - 1L),
                        )
                    }
                    val error = result?.error
                    if (error == null) {
                        backfillError = null
                        showBackfill = false
                        selected = start
                        month = YearMonth.from(start)
                    } else {
                        backfillError = periodEditErrorText(error)
                    }
                }
            },
        )
    }
    confirmDelete?.let { cycle ->
        val start = LocalDate.ofEpochDay(cycle.startEpochDay)
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = {
                Text("Delete this period?", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(
                    "The period starting ${start.format(dateFmt)} and its " +
                        "logged days will be removed, and predictions will " +
                        "recompute without it. Symptoms and notes stay.",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = null
                        scope.launch { repo.deletePeriod(start) }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        "Delete period",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Keep it", style = MaterialTheme.typography.labelLarge) }
            },
        )
    }
    if (showAppointmentEditor) {
        AppointmentSheet(
            date = selected,
            initialHour = appointment?.hour ?: 9,
            initialMinute = appointment?.minute ?: 0,
            onDismiss = { showAppointmentEditor = false },
            onSave = { hour, minute ->
                ReminderPreferences.setAppointment(context, selected, hour, minute)
                appointment = ReminderPreferences.read(context).appointment
                showAppointmentEditor = false
            },
        )
    }
}

/** TalkBack description for one calendar day. */
private fun dayDescription(
    date: LocalDate,
    today: LocalDate,
    isPregnancy: Boolean,
    dueDate: LocalDate?,
    actualPeriod: Boolean,
    phase: CyclePhase?,
    appointment: Boolean,
): String = buildString {
    append(date.format(DateTimeFormatter.ofPattern("EEEE d MMMM")))
    if (date == today) append(", today")
    if (isPregnancy && dueDate != null) {
        val weeks = ReminderMath.completedWeeksOn(dueDate, date)
        if (weeks >= 0) append(", week $weeks")
        if (ReminderMath.isWeekStart(dueDate, date)) append(", week $weeks starts")
        if (date == dueDate) append(", estimated due date")
    } else {
        if (actualPeriod) append(", period, logged")
        else if (phase != null) append(", ${phaseLabel(phase)}, estimated")
    }
    if (appointment) append(", appointment")
}

/** Body copy for the selected day — never today's story pasted onto another day. */
private fun selectedDayBody(
    selected: LocalDate,
    today: LocalDate,
    isPregnancy: Boolean,
    dueDate: LocalDate?,
    appointment: LocalDate?,
    containing: PeriodCycleEntity?,
    phase: CyclePhase?,
    prediction: CyclePrediction,
    cycleStarts: List<LocalDate>,
): String {
    if (isPregnancy && dueDate != null) {
        val weeks = ReminderMath.completedWeeksOn(dueDate, selected)
        val toDue = ChronoUnit.DAYS.between(selected, dueDate)
        val base = when {
            selected.isBefore(ReminderMath.lmpFromDue(dueDate)) ->
                "Before this pregnancy's estimated start " +
                    "(${ReminderMath.lmpFromDue(dueDate).format(dateFmt)})."
            selected == dueDate ->
                "Your estimated due date. Only a small share of babies " +
                    "arrive on the day itself — it is a guide, not a deadline."
            toDue > 0 ->
                "Week $weeks of about 40. $toDue " +
                    (if (toDue == 1L) "day" else "days") +
                    " before the estimated due date (${dueDate.format(dateFmt)})."
            else ->
                "${-toDue} " + (if (-toDue == 1L) "day" else "days") +
                    " past the estimated due date. Dates are estimates; " +
                    "your clinician knows your situation best."
        }
        return if (appointment == selected) "$base You have an appointment this day."
        else base
    }
    if (containing != null) {
        val start = LocalDate.ofEpochDay(containing.startEpochDay)
        val dayOfPeriod = ChronoUnit.DAYS.between(start, selected).toInt() + 1
        val length = containing.periodDays.coerceIn(1, 15)
        return "Logged period, day $dayOfPeriod of $length. Started " +
            "${start.format(dateFmt)}; edit or delete it below if that " +
            "is not right."
    }
    if (selected == today) {
        return when {
            prediction.daysLate > 0 ->
                "Period was expected ${prediction.mostLikelyNextPeriod.format(shortFmt)} " +
                    "and is ${prediction.daysLate} " +
                    (if (prediction.daysLate == 1) "day" else "days") +
                    " late. Log it from Home when it starts."
            prediction.isExpectedToday ->
                "Period expected today (usually " +
                    "${prediction.earliestNextPeriod.format(shortFmt)} – " +
                    "${prediction.latestNextPeriod.format(shortFmt)})."
            else ->
                "Next period ${prediction.earliestNextPeriod.format(shortFmt)} – " +
                    "${prediction.latestNextPeriod.format(shortFmt)}, most likely " +
                    prediction.mostLikelyNextPeriod.format(shortFmt)
        }
    }
    if (selected.isBefore(today)) {
        return when {
            cycleStarts.isEmpty() || selected.isBefore(cycleStarts.first()) ->
                "Before your first logged cycle. If your period started " +
                    "around here, log it below and predictions will sharpen."
            phase != null ->
                "Estimated ${phaseLabel(phase).lowercase()} day, from the " +
                    "cycles around it. Nothing was logged as a period start here."
            else ->
                "No period or fertile estimate for this day, and no period " +
                    "start logged. Log one below if it belongs here."
        }
    }
    // Future day: estimate for that day, with the next-period window if inside it.
    val inWindow = !selected.isBefore(prediction.earliestNextPeriod) &&
        !selected.isAfter(prediction.latestNextPeriod)
    return buildString {
        if (phase != null) append("Estimated ${phaseLabel(phase).lowercase()} day. ")
        if (inWindow) {
            append(
                "Within the window your next period is expected " +
                    "(${prediction.earliestNextPeriod.format(shortFmt)} – " +
                    "${prediction.latestNextPeriod.format(shortFmt)}, most likely " +
                    "${prediction.mostLikelyNextPeriod.format(shortFmt)})."
            )
        } else if (phase == null) {
            append(
                "Next period is expected " +
                    "${prediction.earliestNextPeriod.format(shortFmt)} – " +
                    "${prediction.latestNextPeriod.format(shortFmt)}, most likely " +
                    "${prediction.mostLikelyNextPeriod.format(shortFmt)}."
            )
        }
    }.trim()
}

/** Plain-language copy for backfill validation errors. */
private fun periodEditErrorText(error: PeriodEditError): String = when (error) {
    PeriodEditError.OVERLAP ->
        "That overlaps another logged period. Shorten it or move the start."
    PeriodEditError.FUTURE_START, PeriodEditError.FUTURE_END ->
        "A past period cannot end in the future. Set the length so far — " +
            "you can extend it later."
    PeriodEditError.TOO_LONG -> "Periods are logged up to 15 days here."
    PeriodEditError.END_BEFORE_START -> "The end is before the start."
    PeriodEditError.NOT_FOUND -> "That period is no longer there. Nothing was changed."
    PeriodEditError.INVALID_FLOW -> "That flow value is not recognised."
}

/** Add / edit a period start: date (steppers or picker) + length in days. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodEditSheet(
    initialStart: LocalDate,
    initialLength: Int,
    isNew: Boolean,
    otherStarts: Set<LocalDate>,
    error: String? = null,
    onDismiss: () -> Unit,
    onSave: (start: LocalDate, length: Int) -> Unit,
) {
    val today = LocalDate.now()
    var start by remember { mutableStateOf(initialStart) }
    var length by remember { mutableStateOf(initialLength.coerceIn(1, 15)) }
    var showDatePicker by remember { mutableStateOf(false) }
    val collision = start in otherStarts
    // A period that started in the past cannot end in the future (the
    // backfill API rejects it); starting today is the one exception.
    val endsInFuture = start.isBefore(today) &&
        start.plusDays(length - 1L).isAfter(today)
    val valid = !start.isAfter(today) && !collision && !endsInFuture
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.Page)) {
            Text(
                if (isNew) "Log period start" else "Edit period",
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Predictions recompute from your logged starts, so fixing " +
                    "history sharpens everything after it.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(20.dp))
            PlumCard {
                Text("Period started", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SelvaneChip("− 1 day", selected = false) {
                        start = start.minusDays(1)
                    }
                    Spacer(Modifier.size(12.dp))
                    Text(
                        start.format(dateFmt),
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.size(12.dp))
                    SelvaneChip("+ 1 day", selected = false, enabled = start.isBefore(today)) {
                        if (start.isBefore(today)) start = start.plusDays(1)
                    }
                }
                Spacer(Modifier.height(12.dp))
                SelvaneChip("Pick a date", selected = false) { showDatePicker = true }
                Spacer(Modifier.height(20.dp))
                Text("Period length", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SelvaneChip("Shorter", selected = false, enabled = length > 1) {
                        if (length > 1) length -= 1
                    }
                    Spacer(Modifier.size(12.dp))
                    Text(
                        "$length " + (if (length == 1) "day" else "days"),
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.size(12.dp))
                    SelvaneChip("Longer", selected = false, enabled = length < 15) {
                        if (length < 15) length += 1
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Ends ${start.plusDays(length - 1L).format(dateFmt)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
            }
            if (collision || endsInFuture || error != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    when {
                        collision -> "Another period already starts on " +
                            "${start.format(dateFmt)}. Pick a different day, " +
                            "or edit that one instead."
                        endsInFuture -> "That would end in the future. Set " +
                            "the length so far — you can extend it later."
                        else -> error ?: ""
                    },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
            }
            Spacer(Modifier.height(20.dp))
            RosePillButton(
                if (isNew) "Save period start" else "Save changes",
                enabled = valid,
            ) { if (valid) onSave(start, length) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
    if (showDatePicker) {
        SelvaneDatePickerDialog(
            title = "Period started",
            initial = start,
            minDate = today.minusDays(730),
            maxDate = today,
            supporting = "Today or a past day. Predictions recompute after saving.",
            onDismiss = { showDatePicker = false },
            onPick = { picked -> start = picked; showDatePicker = false },
        )
    }
}

/** Set the appointment time for the selected day; reminder is the day before. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppointmentSheet(
    date: LocalDate,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onSave: (hour: Int, minute: Int) -> Unit,
) {
    var hour by remember { mutableStateOf(initialHour.coerceIn(0, 23)) }
    var minute by remember {
        mutableStateOf(listOf(0, 15, 30, 45).minByOrNull { kotlin.math.abs(it - initialMinute) } ?: 0)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Space.Page)) {
            Text("Appointment", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "${date.format(dateFmt)}. Selvane will remind you the day " +
                    "before, on this phone only.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge.tabular(),
            )
            Spacer(Modifier.height(20.dp))
            PlumCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SelvaneChip("Earlier", selected = false, enabled = hour > 0) {
                        if (hour > 0) hour -= 1
                    }
                    Spacer(Modifier.size(12.dp))
                    Text(
                        "%02d:%02d".format(hour, minute),
                        style = MaterialTheme.typography.headlineMedium.tabular(),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.size(12.dp))
                    SelvaneChip("Later", selected = false, enabled = hour < 23) {
                        if (hour < 23) hour += 1
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    listOf(0, 15, 30, 45).forEach { m ->
                        SelvaneChip(":%02d".format(m), selected = minute == m) { minute = m }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            RosePillButton("Save appointment") { onSave(hour, minute) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

private enum class LegendKind { LOGGED, EXPECTED, FERTILE, TODAY, WEEK_START, DUE, APPOINTMENT }

@Composable
private fun LegendRows(items: List<Pair<String, LegendKind>>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                rowItems.forEach { (label, kind) ->
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LegendItem {
                            when (kind) {
                                LegendKind.LOGGED ->
                                    Box(Modifier.size(16.dp).clip(CircleShape).background(Brand.RoseGold))
                                LegendKind.EXPECTED -> Canvas(Modifier.size(16.dp)) {
                                    drawCircle(Brand.RoseGold, style = Stroke(1.4.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
                                }
                                LegendKind.FERTILE -> Canvas(Modifier.size(16.dp)) {
                                    drawCircle(Brand.Violet, style = Stroke(1.4.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
                                }
                                LegendKind.TODAY ->
                                    Box(Modifier.size(16.dp).clip(CircleShape)
                                        .border(2.dp, Brand.Apricot, CircleShape))
                                LegendKind.WEEK_START ->
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.Apricot))
                                LegendKind.DUE ->
                                    Box(Modifier.size(16.dp).clip(CircleShape).background(Brand.Apricot))
                                LegendKind.APPOINTMENT ->
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.Violet))
                            }
                        }
                        Text(label, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthArrow(forward: Boolean, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClick)
            .semantics { contentDescription = desc; role = Role.Button },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            SelvaneIcons.ArrowForward, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(SelvaneIcons.IconSize)
                .then(if (forward) Modifier else Modifier.rotate(180f)),
        )
    }
}

@Composable
private fun LegendItem(content: @Composable () -> Unit) {
    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun DayCell(
    dayNum: Int,
    phase: CyclePhase?,
    isActualPeriod: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    hasSymptoms: Boolean,
    isWeekStart: Boolean = false,
    isDueDate: Boolean = false,
    isAppointment: Boolean = false,
    isReminderDay: Boolean = false,
    description: String = dayNum.toString(),
    onClick: () -> Unit,
) {
    val predictedPeriod = phase == CyclePhase.PERIOD && !isActualPeriod
    Box(
        Modifier.size(48.dp).clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
                if (isSelected) stateDescription = "Selected"
            },
        contentAlignment = Alignment.Center,
    ) {
        when {
            isDueDate -> Box(
                Modifier.size(44.dp).clip(CircleShape).background(Brand.Apricot)
            )
            isActualPeriod -> Box(
                Modifier.size(44.dp).clip(CircleShape).background(Brand.RoseGold)
            )
            predictedPeriod -> Canvas(Modifier.size(44.dp)) {
                // Hollow dashed = forecast, never confused with a logged fact.
                drawCircle(
                    Brand.RoseGold.copy(alpha = 0.85f),
                    style = Stroke(1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))),
                )
            }
            phase == CyclePhase.OVULATION -> {
                Canvas(Modifier.size(44.dp)) {
                    drawCircle(Brand.Violet, style = Stroke(1.8.dp.toPx()))
                }
                Box(
                    Modifier.align(Alignment.TopEnd).size(8.dp).clip(CircleShape)
                        .background(Brand.Apricot)
                )
            }
            phase == CyclePhase.FERTILE -> Canvas(Modifier.size(44.dp)) {
                drawCircle(
                    Brand.Violet.copy(alpha = 0.85f),
                    style = Stroke(1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))),
                )
            }
        }
        if (isToday) {
            Box(Modifier.size(44.dp).clip(CircleShape)
                .border(2.dp, Brand.Apricot, CircleShape))
        } else if (isSelected && !isActualPeriod && !isDueDate) {
            Box(Modifier.size(44.dp).clip(CircleShape)
                .border(1.4.dp, Brand.Apricot.copy(alpha = 0.8f), CircleShape))
        }
        // Pregnancy markers: week start top-end, appointment top-start,
        // next reminder bottom-start; symptoms keep the bottom-centre dot.
        if (isWeekStart && !isDueDate) {
            Box(
                Modifier.align(Alignment.TopEnd).size(8.dp).clip(CircleShape)
                    .background(Brand.Apricot)
            )
        }
        if (isAppointment) {
            Box(
                Modifier.align(Alignment.TopStart).size(8.dp).clip(CircleShape)
                    .background(Brand.Violet)
            )
        }
        if (isReminderDay && !isAppointment && !isWeekStart) {
            Box(
                Modifier.align(Alignment.BottomStart).size(6.dp).clip(CircleShape)
                    .background(Brand.RoseSoft)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                dayNum.toString(),
                style = MaterialTheme.typography.bodyLarge.tabular(),
                fontWeight = if (isToday || isActualPeriod || isDueDate)
                    FontWeight.SemiBold else FontWeight.Normal,
                color = if (isActualPeriod || isDueDate) Brand.PlumInk
                else MaterialTheme.colorScheme.onSurface,
            )
            if (hasSymptoms) {
                Box(Modifier.size(4.dp).clip(CircleShape)
                    .background(if (isActualPeriod || isDueDate) Brand.PlumInk else Brand.RoseSoft))
            }
        }
    }
}

/**
 * Log symptoms — a 5-second ritual, not a form (Wave 1).
 * Every change autosaves immediately; dismissing never loses data and there
 * is no Save-or-lose-it button. Frequent symptoms and "same as yesterday"
 * come first, search is demoted, and sleep/weight stay absent until she
 * chooses to add them — no invented defaults are ever persisted.
 * [initialCategory] pre-filters (honest quick-log chips); "Sleep" is a
 * pseudo-category showing only the sleep/water/weight steppers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SymptomSheet(
    date: LocalDate,
    cycleDay: Int?,
    initial: SymptomLogEntity?,
    yesterday: SymptomLogEntity?,
    frequent: List<String>,
    initialCategory: String?,
    initialWeightKg: Double?,
    weightSuggestionKg: Double?,
    unitsMetric: Boolean,
    onDateChange: (LocalDate) -> Unit,
    onAutosave: (symptoms: Set<String>, note: String, water: Int, sleepHours: Float?) -> Unit,
    onWeight: (Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selected by remember(date) {
        mutableStateOf(
            initial?.symptomsCsv?.split(",")?.map { it.trim() }
                ?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        )
    }
    var note by remember(date) { mutableStateOf(initial?.note ?: "") }
    var water by remember(date) { mutableStateOf(initial?.waterGlasses ?: 0) }
    var sleepMinutes by remember(date) {
        mutableStateOf(initial?.sleepHours?.let { (it * 60).toInt().coerceIn(0, 16 * 60) })
    }
    var weightKg by remember(date) { mutableStateOf(initialWeightKg) }
    var saved by remember(date) { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var category by remember(date, initialCategory) { mutableStateOf(initialCategory ?: "All") }
    val today = LocalDate.now()
    // Wave E catalog: 67 entries, legacy 30 labels verbatim, so history
    // stored as label strings in symptomsCsv keeps resolving. Two taps
    // stay two taps: frequent chips first, then the frequent-first grid.
    val categories = listOf("All") + Symptoms67.categories
    val visible: List<Pair<String, String>> = run {
        val base = when {
            query.isNotBlank() -> Symptoms67.search(query)
            category == "All" -> Symptoms67.frequentFirst(frequent)
            else -> Symptoms67.byCategory(category)
        }
        base.filter { category == "All" || it.category == category }
            .map { it.category to it.label }
    }

    fun persist(
        symptoms: Set<String> = selected,
        noteText: String = note,
        waterCount: Int = water,
        sleep: Int? = sleepMinutes,
    ) {
        saved = true
        onAutosave(symptoms, noteText, waterCount, sleep?.let { it / 60f })
    }
    fun toggle(symptom: String) {
        val next = if (symptom in selected) selected - symptom else selected + symptom
        selected = next
        persist(symptoms = next)
    }
    // Note typing autosaves after a short pause; everything else is instant.
    LaunchedEffect(note) {
        if (note != (initial?.note ?: "")) {
            delay(500)
            persist(noteText = note)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            when (date) {
                                today -> "Log today"
                                today.minusDays(1) -> "Log yesterday"
                                else -> "Log symptoms"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onDateChange(date.minusDays(1)) }) {
                                Text("Yesterday")
                            }
                            Text(
                                date.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) +
                                    (cycleDay?.let { " · Day $it" } ?: ""),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (date.isBefore(today)) {
                                TextButton(onClick = { onDateChange(date.plusDays(1)) }) {
                                    Text("Next day ›")
                                }
                            }
                        }
                        Text(
                            if (saved) "Saved · only on this phone"
                            else "Changes save as you go · only on this phone",
                            color = Brand.Apricot,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(SelvaneIcons.Close, contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))

                // Same as yesterday: one tap, honest label.
                val yesterdaySymptoms = yesterday?.symptomsCsv?.split(",")
                    ?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
                if (date == today && yesterdaySymptoms.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            val next = yesterdaySymptoms.toSet()
                            selected = next
                            val nextWater = yesterday?.waterGlasses ?: water
                            val nextSleep = yesterday?.sleepHours
                                ?.let { (it * 60).toInt().coerceIn(0, 16 * 60) } ?: sleepMinutes
                            water = nextWater
                            sleepMinutes = nextSleep
                            persist(symptoms = next, waterCount = nextWater, sleep = nextSleep)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = Radius.Pill,
                    ) {
                        Text(
                            "Same as yesterday (${yesterdaySymptoms.take(3).joinToString(", ")}" +
                                if (yesterdaySymptoms.size > 3) "…)" else ")",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }

                // Frequent-first: her own most-logged, before any catalogue.
                if (frequent.isNotEmpty()) {
                    Text("Often for you", color = Brand.Apricot,
                        style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        frequent.forEach { symptom ->
                            SelvaneChip(symptom, selected = symptom in selected) {
                                toggle(symptom)
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    categories.forEach { c ->
                        SelvaneChip(c, selected = category == c) { category = c }
                    }
                }
                Spacer(Modifier.height(16.dp))
                SearchPill(query, { query = it }, "Search symptoms")
                Spacer(Modifier.height(16.dp))
            }
            if (visible.isEmpty()) {
                item {
                    EmptyState(
                        "No symptoms match “$query”",
                        "Try a shorter search, or pick a category above. Everything you log stays on this phone.",
                    )
                    Spacer(Modifier.height(16.dp))
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        visible.chunked(2).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                rowItems.forEach { (cat, symptom) ->
                                    SymptomPill(
                                        
                                        label = symptom,
                                        selected = symptom in selected,
                                        modifier = Modifier.weight(1f),
                                    ) { toggle(symptom) }
                                }
                                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
            item {
                StepperRow(
                    label = "Water",
                    valueText = "$water of 8 glasses",
                    onMinus = { if (water > 0) { water -= 1; persist(waterCount = water) } },
                    onPlus = { if (water < 16) { water += 1; persist(waterCount = water) } },
                    minusEnabled = water > 0, plusEnabled = water < 16,
                )
                Spacer(Modifier.height(12.dp))
                val sleep = sleepMinutes
                if (sleep == null) {
                    UnsetRow("Sleep", "Not set — add only if you want to track it") {
                        sleepMinutes = 7 * 60
                        persist(sleep = 7 * 60)
                    }
                } else {
                    StepperRow(
                        label = "Sleep",
                        valueText = "${sleep / 60} h ${sleep % 60} m",
                        onMinus = {
                            val next = (sleep - 10).coerceAtLeast(0)
                            sleepMinutes = next; persist(sleep = next)
                        },
                        onPlus = {
                            val next = (sleep + 10).coerceAtMost(16 * 60)
                            sleepMinutes = next; persist(sleep = next)
                        },
                        minusEnabled = sleep > 0, plusEnabled = sleep < 16 * 60,
                    )
                    TextButton(onClick = { sleepMinutes = null; persist(sleep = null) }) {
                        Text("Clear sleep")
                    }
                }
                Spacer(Modifier.height(12.dp))
                val weight = weightKg
                if (weight == null) {
                    UnsetRow(
                        "Weight",
                        weightSuggestionKg?.let {
                            "Not set today — last logged " +
                                if (unitsMetric) "%.1f kg".format(it)
                                else "%.1f lb".format(it * 2.20462)
                        } ?: "Not set — add only if you want to track it",
                    ) {
                        val start = weightSuggestionKg ?: 60.0
                        weightKg = start
                        saved = true
                        onWeight(start)
                    }
                } else {
                    StepperRow(
                        label = "Weight",
                        valueText = if (unitsMetric) "%.1f kg".format(weight)
                        else "%.1f lb".format(weight * 2.20462),
                        onMinus = {
                            val next = (weight - 0.1).coerceAtLeast(30.0)
                            weightKg = next; saved = true; onWeight(next)
                        },
                        onPlus = {
                            val next = (weight + 0.1).coerceAtMost(250.0)
                            weightKg = next; saved = true; onWeight(next)
                        },
                    )
                    TextButton(onClick = { weightKg = null; saved = true; onWeight(null) }) {
                        Text("Clear weight")
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    note, { note = it },
                    label = { Text("Note (optional)") },
                    shape = Radius.Card,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(20.dp))
                RosePillButton("Done", onClick = onDismiss)
                Spacer(Modifier.height(16.dp))
                Text(
                    "Everything above is already saved, only on this phone.",
                    Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun UnsetRow(label: String, sub: String, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(Radius.Card)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Text(sub, style = MaterialTheme.typography.bodyLarge)
        }
        OutlinedButton(onClick = onAdd, shape = Radius.Control) {
            Text("Add", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SymptomPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier.clip(Radius.Pill)
            .background(if (selected) Brand.PlumDeep else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (selected) Brand.RoseSoft.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant, Radius.Pill)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (selected) {
            Icon(SelvaneIcons.Check, contentDescription = null, tint = Brand.RoseSoft,
                modifier = Modifier.size(SelvaneIcons.IconSize))
        }
        Text(
            label, style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium, maxLines = 1,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

