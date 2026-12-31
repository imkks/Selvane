package app.cycleoffline.ui

import android.content.Context
import androidx.activity.compose.BackHandler

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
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
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.semantics.selected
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.cycleoffline.data.BabyDayLog
import app.cycleoffline.data.BabyState
import app.cycleoffline.data.PostpartumDayLog
import app.cycleoffline.data.ReminderPreference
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
import app.cycleoffline.data.FlowNote
import app.cycleoffline.data.ResourcePacks
import app.cycleoffline.data.PeriodCycleEntity
import app.cycleoffline.data.PeriodLogEntity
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
import java.time.LocalDateTime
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
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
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

/**
 * "No reminders" / "Just rest" means ALL of them: the three Settings
 * toggles (period / fertile / daily log) and every preference-backed
 * type (pregnancy weekly/daily/vitamin/appointment, affirmation, habit,
 * evening). Returns the settings copy for the caller to persist; the
 * preference types and the persisted plan are switched off here and
 * rescheduled, so nothing keeps firing from a stale plan. Choices are
 * off, not deleted — she can turn any back on in Profile.
 */
internal fun turnAllRemindersOff(context: Context, settings: Settings): Settings {
    listOf(
        ReminderPlan.TYPE_PREG_WEEKLY,
        ReminderPlan.TYPE_PREG_DAILY,
        ReminderPlan.TYPE_PREG_VITAMIN,
        ReminderPlan.TYPE_APPOINTMENT,
        ReminderPlan.TYPE_AFFIRMATION,
        ReminderPlan.TYPE_HABIT,
        ReminderPlan.TYPE_EVENING,
    ).forEach { type -> ReminderPreferences.setEnabled(context, type, false) }
    // The plan AppRoot saves from Settings: clear it now too, so the
    // reschedule below cannot re-arm period/fertile/daily from the
    // previous settings before recomposition re-saves it.
    runCatching {
        context.getSharedPreferences(ReminderPlan.PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("period", false)
            .putBoolean("fertile", false)
            .putBoolean("daily", false)
            .apply()
    }
    ReminderScheduler.rescheduleAll(context)
    return settings.copy(
        remindPeriod = false, remindFertile = false, remindDaily = false,
    )
}

/**
 * Honest appointment-reminder copy: normally the day before at the
 * appointment's own time, two hours before when that moment has
 * already passed, and no reminder at all once the appointment is
 * under two hours away (or past). Returns (short value, sublabel,
 * full spoken description): the value fits the row's 45% cap at
 * 360dp / fontScale 1.3 ("Day before", not "Day before · 09:00"),
 * while the spoken form keeps the clock time and the explanation
 * the sublabel shows visually.
 */
internal fun appointmentReminderCopy(
    appointment: LocalDateTime?,
    now: LocalDateTime = LocalDateTime.now(),
): Triple<String, String, String> {
    if (appointment == null) {
        return Triple(
            "Not set",
            "Arrives the day before — or two hours before if you set it nearer the day",
            "Not set. Arrives the day before, or two hours before " +
                "if you set it nearer the day",
        )
    }
    val reminder = ReminderMath.nextAppointmentReminder(now, appointment)
    return when {
        reminder == null && !appointment.isAfter(now) -> Triple(
            "Passed",
            "No reminder will arrive for a past appointment — set a future date",
            "Appointment passed. No reminder will arrive for a " +
                "past appointment — set a future date",
        )
        reminder == null -> Triple(
            "Too soon",
            "Under two hours away, so no reminder is scheduled",
            "Too soon for a reminder. Under two hours away, so " +
                "no reminder is scheduled",
        )
        reminder == appointment.minusDays(1) -> Triple(
            "Day before",
            "Arrives the day before your appointment",
            "Arrives the day before your appointment at " +
                "%02d:%02d".format(reminder.hour, reminder.minute),
        )
        else -> Triple(
            "2 hours before",
            "The day-before moment has passed, so this arrives two hours before",
            "Arrives two hours before your appointment at " +
                "%02d:%02d".format(reminder.hour, reminder.minute) +
                ". The day-before moment has passed",
        )
    }
}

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
    val cycles = (if (exploreMode) demoCycles else realCycles)
        .filter { it.isDemo == exploreMode }
    val realSymptoms by repo.symptoms.collectAsState(initial = emptyList())
    val demoSymptoms by repo.symptomsIncludingDemo.collectAsState(initial = emptyList())
    val symptomLogs = (if (exploreMode) demoSymptoms else realSymptoms)
        .filter { it.isDemo == exploreMode }
    val realWeights by repo.weights.collectAsState(initial = emptyList())
    val demoWeights by repo.weightsIncludingDemo.collectAsState(initial = emptyList())
    val weights = (if (exploreMode) demoWeights else realWeights)
        .filter { it.isDemo == exploreMode }
    // Flow single store: PeriodLog rows in the current scope only, so an
    // explore demo flow never shows on a real calendar (or vice versa).
    val realPeriodLogs by repo.periodLogs.collectAsState(initial = emptyList())
    val demoPeriodLogs by repo.periodLogsIncludingDemo.collectAsState(initial = emptyList())
    val periodLogs = (if (exploreMode) demoPeriodLogs else realPeriodLogs)
        .filter { it.isDemo == exploreMode }
    // Restore/wipe inside Profile flip the persisted explore flag
    // without going through onboarding/exit here; re-read it whenever
    // settings change so the UI scope always matches the pref.
    LaunchedEffect(settings) {
        exploreMode = ExploreModePrefs.isExplore(context)
    }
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
    // One feeding count, two lenses: whichever mode she taps in, the
    // other mode's log for that day mirrors the count (its other fields
    // untouched), so postpartum and baby can never disagree.
    fun withSyncedFeedings(
        data: PostpartumBabyData,
        dateEpochDay: Long,
        feedingCount: Int?,
    ): PostpartumBabyData {
        val date = LocalDate.ofEpochDay(dateEpochDay)
        val postpartumLog = data.postpartum.logFor(date)
            ?: PostpartumDayLog(dateEpochDay = dateEpochDay)
        val babyLog = data.baby.logFor(date)
            ?: BabyDayLog(dateEpochDay = dateEpochDay)
        return data.copy(
            postpartum = data.postpartum.withLog(
                postpartumLog.copy(feedingCount = feedingCount),
            ),
            baby = data.baby.withLog(babyLog.copy(feedingCount = feedingCount)),
        )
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
    // Home's Read today deep link: article to open in Discover cards.
    var discoverArticleId by remember { mutableStateOf<String?>(null) }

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
    LaunchedEffect(s, prediction, hasCycles, exploreMode) {
        runCatching {
            // Period/fertile reminders need a real logged cycle to count
            // from, and only in period/TTC: never from the cold-start
            // fallback prediction, never in pregnancy/postpartum/baby,
            // and never for the sample record. Her toggles are kept —
            // the plan simply carries them as off until they apply.
            val cycleRemindersApply = hasCycles && !exploreMode &&
                (s.mode == Mode.PERIOD || s.mode == Mode.TTC)
            ReminderPlan.save(
                context,
                s.remindPeriod && cycleRemindersApply,
                s.remindFertile && cycleRemindersApply,
                // Daily log reminders are hers, not the sample's.
                s.remindDaily && !exploreMode,
                s.reminderHour, prediction.nextPeriodStart.toEpochDay(),
                prediction.fertileStart.toEpochDay(), effectiveCycle,
                // Pregnancy reminders follow mode + due date; leaving
                // pregnancy re-saves with active=false and cancels them.
                // Explore never arms them: the sample due date must not
                // schedule real notifications.
                pregnancyActive = s.mode == Mode.PREGNANCY && !exploreMode,
                dueEpochDay = if (exploreMode) null else s.dueEpochDay,
            )
            // Scheduling is off while exploring (wellbeing types read
            // their prefs directly, so cancelling is the only gate);
            // exiting explore re-runs this effect and reschedules her
            // real choices, which are kept untouched throughout.
            if (exploreMode) ReminderScheduler.cancelAll(context)
            else ReminderScheduler.rescheduleAll(context)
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
                    // Weeks untouched arrives as 0 = "don't know yet":
                    // no due date is invented for her (pregnancy setup
                    // asks gently instead). Explore pregnancy still
                    // gets a sample due date to look around with.
                    dueEpochDay = if (mode == Mode.PREGNANCY) {
                        (pickedDue
                            ?: weeksPregnant.takeIf { it in 1..42 }?.let {
                                PregnancyMath.dueDateFromWeeksPregnant(it, 0, today)
                            }
                            ?: if (explore) {
                                PregnancyMath.dueDateFromWeeksPregnant(12, 0, today)
                            } else {
                                null
                            })?.toEpochDay()
                    } else {
                        // Non-pregnancy onboarding never carries a due
                        // date over — an explore sample due date (or a
                        // stale one) must not leak into her real record.
                        null
                    },
                )
            )
        }
        return
    }

    // Distill: five tabs in every mode, nothing moves under her thumb.
    // Baby and you is no longer a sixth tab in pregnancy; the destination
    // stays and Home's pregnancy summary tap routes to it (onBabyMom).
    val tabs = listOf(Tab.HOME, Tab.CALENDAR, Tab.DISCOVER, Tab.WELLBEING, Tab.PROFILE)
    LaunchedEffect(s.mode) {
        if (tab !in tabs && !(tab == Tab.BABY_MOM && s.mode == Mode.PREGNANCY)) {
            tab = Tab.HOME
        }
    }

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
    // Leaving the sample clears its due date with it: first-run starts
    // clean, and a later non-pregnancy onboarding cannot inherit it.
    fun exitExplore() {
        exploreMode = false
        ExploreModePrefs.setExplore(context, false)
        tab = Tab.HOME
        readerOpen = false
        onSettings(s.copy(onboarded = false, dueEpochDay = null))
    }
    // System Back: a reader closes (its own BackHandler, composed
    // inside the Scaffold below, wins and closes just the reader);
    // this App-level fallback returns Home instead of exiting if a
    // reader ever reports open without handling Back itself.
    // Baby-and-you returns Home rather than leaving the app.
    BackHandler(enabled = readerOpen) {
        readerOpen = false
        tab = Tab.HOME
    }
    BackHandler(enabled = tab == Tab.BABY_MOM) { tab = Tab.HOME }
    Scaffold(
        bottomBar = {
            if (!readerOpen) NavigationBar(
                containerColor = palette.Ground,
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
                        label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            // Through the scheme so light mode gets
                            // RoseDeep on LightVariant (4.82:1 text)
                            // instead of RoseGold on PlumDeep; dark is
                            // unchanged (primary/primaryContainer are
                            // exactly those two colours there).
                            selectedIconColor = palette.GroundAccent,
                            selectedTextColor = palette.GroundAccent,
                            indicatorColor = if (palette.dark) palette.PlumDeep else Brand.LightVariant,
                            unselectedIconColor = palette.OnGroundDim,
                            unselectedTextColor = palette.OnGroundDim,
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
                    initialArticleId = discoverArticleId,
                    onInitialArticleConsumed = { discoverArticleId = null },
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
                        if (exploreMode) {
                            Spacer(Modifier.height(Space.Md))
                            ExploreSampleBanner { exitExplore() }
                        }
                    }
                    PostpartumHome(
                        state = postpartumBaby.postpartum,
                        modifier = Modifier.weight(1f),
                        onLogToday = { log ->
                            if (!exploreMode) updatePostpartumBaby(
                                withSyncedFeedings(
                                    postpartumBaby.copy(
                                        postpartum = postpartumBaby.postpartum
                                            .withLog(log),
                                    ),
                                    log.dateEpochDay, log.feedingCount,
                                ),
                            )
                        },
                        onChooseBirthDate = {
                            if (!exploreMode) showBirthDatePicker = true
                        },
                        onOpenBaby = { requestMode(Mode.BABY) },
                    )
                }
                tab == Tab.HOME && s.mode == Mode.BABY -> Column(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(horizontal = Space.Page)) {
                        Spacer(Modifier.height(Space.Lg))
                        SelvaneHeader(s, ::requestMode, onProfile = { tab = Tab.PROFILE })
                        if (exploreMode) {
                            Spacer(Modifier.height(Space.Md))
                            ExploreSampleBanner { exitExplore() }
                        }
                    }
                    BabyHome(
                        state = postpartumBaby.baby,
                        modifier = Modifier.weight(1f),
                        onLogToday = { log ->
                            if (!exploreMode) updatePostpartumBaby(
                                withSyncedFeedings(
                                    postpartumBaby.copy(
                                        baby = postpartumBaby.baby.withLog(log),
                                    ),
                                    log.dateEpochDay, log.feedingCount,
                                ),
                            )
                        },
                        onToggleMilestone = { id, marked ->
                            if (!exploreMode) updatePostpartumBaby(
                                postpartumBaby.copy(
                                    baby = postpartumBaby.baby.withMilestone(
                                        id, marked, if (marked) today else null,
                                    ),
                                ),
                            )
                        },
                        onAddGrowth = {
                            if (!exploreMode) showGrowthDialog = true
                        },
                        onEditBabyProfile = {
                            if (!exploreMode) showBabyProfile = true
                        },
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
                    onReadToday = { articleId ->
                        discoverArticleId = articleId
                        tab = Tab.DISCOVER
                    },
                    onBabyMom = { tab = Tab.BABY_MOM },
                    onPregnancyEnded = { endFlowTarget = null; showEndFlow = true },
                    onPositiveTest = { showPositiveTest = true },
                    onDueDateChange = { due ->
                        onSettings(s.copy(dueEpochDay = due.toEpochDay()))
                    },
                    exploreMode = exploreMode,
                    // Back to first-run: real onboarding clears the
                    // demo rows, so the sample never mixes with hers.
                    onExitExplore = { exitExplore() },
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
                        Spacer(Modifier.height(8.dp))
                        BackLink { tab = Tab.HOME }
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
                    symptomsByDay = symptomLogs
                        .filter { it.isDemo == exploreMode }
                        .associate {
                            LocalDate.ofEpochDay(it.dateEpochDay) to it.symptomsCsv
                        },
                    flowByDay = periodLogs
                        .mapNotNull { log ->
                            log.flow?.let { LocalDate.ofEpochDay(log.dateEpochDay) to it }
                        }
                        .toMap(),
                    historyPeriodLengths = historyPeriodLengths,
                    smartCalculate = s.smartCalculate,
                    onMode = ::requestMode,
                    onProfile = { tab = Tab.PROFILE },
                    onLogDay = { day, category ->
                        // Future days are not loggable, whatever asked.
                        if (!day.isAfter(today)) {
                            logRequest = LogRequest(day, category)
                        }
                    },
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
                    exploreMode = exploreMode,
                    onExitExplore = { exitExplore() },
                    // Restore/wipe in Profile end explore there; keep
                    // this state in step so scope/UI match at once.
                    onExploreChanged = { exploreMode = it },
                    onSettingsRaw = onSettings,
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
        // Bottom sheet at page width, not a dialog: the one labelled exit
        // is "Skip all" inside; no Close button competing with it.
        // Postpartum/baby get the period questions, not pregnancy ones.
        ModalBottomSheet(
            onDismissRequest = { showQuestions = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.Page)) {
                Text(
                    stringResource(R.string.onboarding_eyebrow),
                    style = MaterialTheme.typography.titleMedium,
                    color = secondaryContentColor(),
                )
                PersonalizationQuestions(
                    modeKey = when (s.mode) {
                        Mode.TTC -> "ttc"
                        Mode.PREGNANCY -> "pregnancy"
                        Mode.PERIOD, Mode.POSTPARTUM, Mode.BABY -> "period"
                    },
                    initial = personalAnswers,
                    onFinish = { answers ->
                        personalAnswers = answers
                        PersonalizationStore.save(context, answers)
                        showQuestions = false
                        // "No reminders" is honoured, not just noted:
                        // every reminder toggle goes off. She can turn
                        // any back on in Profile whenever she likes.
                        if (answers.reminderPreference ==
                            ReminderPreference.NO_REMINDERS
                        ) {
                            onSettings(turnAllRemindersOff(context, s))
                        }
                    },
                    onSkipAll = { answers ->
                        personalAnswers = answers
                        PersonalizationStore.save(context, answers)
                        showQuestions = false
                        // Skip-all keeps answers already given: a
                        // "no reminders" answer still turns them all
                        // off, exactly as finishing would.
                        if (answers.reminderPreference ==
                            ReminderPreference.NO_REMINDERS
                        ) {
                            onSettings(turnAllRemindersOff(context, s))
                        }
                    },
                )
            }
        }
    }
    switchNote?.let { note ->
        AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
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
            initial = (postpartumBaby.postpartum.birthEpochDay
                ?: postpartumBaby.baby.birthEpochDay)
                ?.let { LocalDate.ofEpochDay(it) } ?: today,
            minDate = today.minusDays(730),
            maxDate = today,
            supporting = "Recovery days count from this date. Change it anytime.",
            onDismiss = { showBirthDatePicker = false },
            onPick = { date ->
                showBirthDatePicker = false
                // One birth, two lenses: a correction here corrects
                // baby mode too, not only when baby had no date yet.
                updatePostpartumBaby(
                    postpartumBaby.copy(
                        postpartum = postpartumBaby.postpartum
                            .copy(birthEpochDay = date.toEpochDay()),
                        baby = postpartumBaby.baby
                            .copy(birthEpochDay = date.toEpochDay()),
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
                        // …and a correction here corrects postpartum.
                        postpartum = if (birth != null) {
                            postpartumBaby.postpartum
                                .copy(birthEpochDay = birth.toEpochDay())
                        } else {
                            postpartumBaby.postpartum
                        },
                    ),
                )
            },
        )
    }
    if (showGrowthDialog) {
        val todayGrowth = postpartumBaby.baby.growth
            .firstOrNull { it.dateEpochDay == today.toEpochDay() }
        GrowthDialog(
            unitsMetric = s.unitsMetric,
            initialWeightKg = todayGrowth?.weightKg,
            initialLengthCm = todayGrowth?.lengthCm,
            onDismiss = { showGrowthDialog = false },
            onSave = { weightKg, lengthCm ->
                showGrowthDialog = false
                // Same-day merge: a field left blank keeps today's
                // earlier measurement instead of erasing it.
                updatePostpartumBaby(
                    postpartumBaby.copy(
                        baby = postpartumBaby.baby.withGrowth(
                            GrowthEntry(
                                dateEpochDay = today.toEpochDay(),
                                weightKg = weightKg ?: todayGrowth?.weightKg,
                                lengthCm = lengthCm ?: todayGrowth?.lengthCm,
                            ),
                        ),
                    ),
                )
            },
        )
    }

    logRequest?.let { request ->
        // Sheet date cap: never open (or step) past today.
        val date = if (request.date.isAfter(today)) today else request.date
        val scopedSymptoms = symptomLogs.filter { it.isDemo == exploreMode }
        val existing = scopedSymptoms.firstOrNull { it.dateEpochDay == date.toEpochDay() }
        val yesterday = scopedSymptoms.firstOrNull {
            it.dateEpochDay == date.minusDays(1).toEpochDay()
        }
        val frequent = scopedSymptoms.flatMap { it.symptomsCsv.split(",") }
            .map { it.trim() }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }
            .map { it.key } // sheet filters (selected/mode) before taking 6
        SymptomSheet(
            date = date,
            cycleDay = if (hasCycles &&
                (s.mode == Mode.PERIOD || s.mode == Mode.TTC))
                (ChronoUnit.DAYS.between(lastStart, date).toInt() + 1).takeIf { it in 1..90 }
            else null,
            initial = existing,
            periodLog = periodLogs.firstOrNull {
                it.dateEpochDay == date.toEpochDay()
            },
            yesterday = yesterday,
            frequent = frequent,
            initialCategory = request.category,
            initialWeightKg = weights
                .filter { it.isDemo == exploreMode && !date.isAfter(today) }
                .firstOrNull { it.dateEpochDay == date.toEpochDay() }?.weightKg,
            // Suggestion from arrived days only — a future weight row
            // (legacy/imported) is never shown as logged or suggested.
            weightSuggestionKg = weights
                .filter { it.isDemo == exploreMode && it.dateEpochDay <= today.toEpochDay() }
                .maxByOrNull { it.dateEpochDay }?.weightKg,
            unitsMetric = s.unitsMetric,
            mode = s.mode,
            onDateChange = {
                if (!it.isAfter(today)) logRequest = request.copy(date = it)
            },
            onAutosave = { symptoms, note, water, sleepHours ->
                scope.launch {
                    repo.saveSymptoms(date, symptoms, note.ifBlank { null }, water, sleepHours)
                }
            },
            onWeight = { kg ->
                if (!date.isAfter(today)) scope.launch {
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
            onComplete = { updated, rest ->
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
                // "Just rest" is reminders-off in full — daily and
                // every preference type too, not just period/fertile.
                onSettings(
                    if (rest) turnAllRemindersOff(context, updated) else updated,
                )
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
            Icon(SelvaneIcons.Moon, contentDescription = null, tint = apricotContentColor(), modifier = Modifier.size(40.dp))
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
                    color = secondaryContentColor(),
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
            color = secondaryContentColor(),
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
                color = secondaryContentColor(),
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

/**
 * Sample-data banner for the postpartum/baby Home branches (HomeScreen
 * carries its own). Logging is paused in explore; this says so and
 * offers the way out, so sample data never passes for her record.
 */
@Composable
private fun ExploreSampleBanner(onExitExplore: () -> Unit) {
    PlumCard {
        Text(
            "Sample record",
            style = MaterialTheme.typography.titleLarge,
            color = apricotContentColor(),
        )
        Spacer(Modifier.height(Space.Xs))
        Text(
            "You're looking around with sample data. Logging is paused " +
                "here so nothing mixes with your own record.",
            style = MaterialTheme.typography.bodyLarge,
        )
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
}

@Composable
private fun WeeksPicker(onSetDue: (LocalDate) -> Unit) {
    var weeks by remember { mutableStateOf(12f) }
    // The slider's resting 12 is not her answer: Begin stays disabled
    // until she moves it or picks a date, like the period slider.
    var weeksTouched by remember { mutableStateOf(false) }
    var pickedDue by remember { mutableStateOf<LocalDate?>(null) }
    var showDuePicker by remember { mutableStateOf(false) }
    var showLmpPicker by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val estimatedDue = pickedDue ?: PregnancyMath.dueDateFromWeeksPregnant(
        weeks.toInt().coerceIn(1, 42), 0, today,
    )
    PlumCard {
        Text(
            if (weeksTouched) {
                "I am about ${weeks.toInt()} weeks pregnant"
            } else {
                "How far along are you, roughly?"
            },
            style = MaterialTheme.typography.titleLarge,
        )
        Slider(
            weeks,
            { weeks = it; pickedDue = null; weeksTouched = true },
            valueRange = 1f..42f, steps = 40,
        )
        Text(
            if (weeksTouched) {
                "Estimated due date " + estimatedDue.format(dateFmt) +
                    " · last period around " +
                    ReminderMath.lmpFromDue(estimatedDue).format(dateFmt)
            } else {
                "Slide to your weeks, or pick a date below — " +
                    "Selvane won't guess this for you."
            },
            color = secondaryContentColor(),
            style = MaterialTheme.typography.bodyMedium.tabular(),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Dates are estimated from a 280-day count from the first day of " +
                "your last period. Your clinician's date always wins — change " +
                "it anytime.",
            color = secondaryContentColor(),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SelvaneChip("Pick due date", selected = false) { showDuePicker = true }
            SelvaneChip("Pick last period", selected = false) { showLmpPicker = true }
        }
    }
    Spacer(Modifier.height(16.dp))
    RosePillButton(
        if (weeksTouched) "Begin" else "Set your weeks first",
        enabled = weeksTouched,
    ) { onSetDue(estimatedDue) }
    if (showDuePicker) {
        DueDatePickerDialog(
            initialDue = estimatedDue,
            onDismiss = { showDuePicker = false },
            onPick = { due ->
                pickedDue = due; weeksTouched = true; showDuePicker = false
            },
        )
    }
    if (showLmpPicker) {
        LmpDatePickerDialog(
            initialLmp = ReminderMath.lmpFromDue(estimatedDue),
            onDismiss = { showLmpPicker = false },
            onPick = { lmp ->
                pickedDue = ReminderMath.dueFromLmp(lmp)
                weeksTouched = true
                showLmpPicker = false
            },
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
        colors = DatePickerDefaults.colors(containerColor = palette.ReaderSurface),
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
            DatePicker(state = state, colors = DatePickerDefaults.colors(
                containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround,
                headlineContentColor = palette.OnGround, weekdayContentColor = palette.OnGroundDim,
                subheadContentColor = palette.OnGroundDim, navigationContentColor = palette.OnGround,
                yearContentColor = palette.OnGround, currentYearContentColor = palette.GroundAccent,
                selectedYearContainerColor = palette.GroundAccent, selectedYearContentColor = androidx.compose.ui.graphics.Color.White,
                dayContentColor = palette.OnGround, selectedDayContainerColor = palette.GroundAccent,
                selectedDayContentColor = androidx.compose.ui.graphics.Color.White,
                todayContentColor = palette.GroundAccent, todayDateBorderColor = palette.GroundAccent,
            ), title = {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = Space.Xl, end = Space.Xl, top = Space.Lg),
                )
            })
            if (supporting != null) {
                Text(
                    supporting,
                    color = palette.OnGroundDim,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = Space.Xl, vertical = Space.Xs),
                )
            }
            if (!valid) {
                Text(
                    "Pick a date between ${minDate.format(dateFmt)} and ${maxDate.format(dateFmt)}.",
                    color = palette.Danger,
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
    onComplete: (Settings, rest: Boolean) -> Unit,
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
            Icon(SelvaneIcons.Moon, contentDescription = null, tint = apricotContentColor(), modifier = Modifier.size(40.dp))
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
                                color = secondaryContentColor(),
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
                        color = secondaryContentColor(),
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
                                remindDaily = if (rest) false else settings.remindDaily,
                            ),
                            rest,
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
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
        onDismissRequest = onDismiss,
        title = { Text("Baby's profile") },
        text = {
            Column {
                OutlinedTextField(
                    name, { name = it.take(60) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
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
                    color = secondaryContentColor(),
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
    // Today's existing measurement, prefilled so editing one field
    // never silently drops the other (save merges blanks too).
    initialWeightKg: Double? = null,
    initialLengthCm: Double? = null,
    onDismiss: () -> Unit,
    onSave: (weightKg: Double?, lengthCm: Double?) -> Unit,
) {
    fun prefill(value: Double?): String = value
        ?.let { "%.2f".format(it).trimEnd('0').trimEnd('.') } ?: ""
    var weightText by remember(initialWeightKg, unitsMetric) {
        mutableStateOf(
            prefill(initialWeightKg?.let { if (unitsMetric) it else it * 2.20462 }),
        )
    }
    var lengthText by remember(initialLengthCm, unitsMetric) {
        mutableStateOf(
            prefill(initialLengthCm?.let { if (unitsMetric) it else it / 2.54 }),
        )
    }
    val editingToday = initialWeightKg != null || initialLengthCm != null
    val weight = weightText.replace(',', '.').toDoubleOrNull()
        ?.let { if (unitsMetric) it else it / 2.20462 }
        ?.takeIf { it in 0.5..40.0 }
    val length = lengthText.replace(',', '.').toDoubleOrNull()
        ?.let { if (unitsMetric) it else it * 2.54 }
        ?.takeIf { it in 20.0..140.0 }
    AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
        onDismissRequest = onDismiss,
        title = { Text(if (editingToday) "Today's measurement" else "Add a measurement") },
        text = {
            Column {
                OutlinedTextField(
                    weightText, { weightText = it }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                    label = { Text(if (unitsMetric) "Weight in kg" else "Weight in lb") },
                    singleLine = true,
                    shape = Radius.Control,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.Md))
                OutlinedTextField(
                    lengthText, { lengthText = it }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                    label = { Text(if (unitsMetric) "Length in cm" else "Length in inches") },
                    singleLine = true,
                    shape = Radius.Control,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Space.Sm))
                Text(
                    if (editingToday) {
                        "Already logged today — change either field, or " +
                            "leave one blank to keep it as it is."
                    } else {
                        "One or both — only what you measured. No charts of " +
                            "judgement here, just your own record."
                    },
                    color = secondaryContentColor(),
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
            .background(if (selected) palette.PlumDeep else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) palette.RoseGold.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                Radius.Card,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = Space.Card, vertical = Space.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.OnCard)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = palette.OnCardDim,
                style = MaterialTheme.typography.bodyMedium)
        }
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (selected) palette.RoseGold else Color.Transparent)
                .border(1.4.dp, if (selected) palette.RoseGold else mutedContentColor(), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(palette.CardScrim))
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Onboarding(
    settings: Settings,
    onDone: (
        mode: Mode, name: String, lastPeriod: LocalDate?,
        pickedDue: LocalDate?, weeksPregnant: Int, explore: Boolean,
    ) -> Unit,
) {
    var mode by remember { mutableStateOf(settings.mode) }
    // No name field here (distill): Profile owns the name; default stays empty.
    var daysAgo by remember { mutableStateOf(13f) }
    // The slider's resting position is not her answer: only a touched
    // slider or a picked date logs a cycle on Begin.
    var lastPeriodTouched by remember { mutableStateOf(false) }
    var weeks by remember { mutableStateOf(12f) }
    // Same guard for pregnancy: untouched weeks means "don't know yet"
    // (sent as 0), never a silently invented 12-week due date.
    var weeksTouched by remember { mutableStateOf(false) }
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
    Column(Modifier.fillMaxSize()) {
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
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
        Text("Choose what to track",
            color = secondaryContentColor(),
            style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        ModeCard("My period", "Cycle & flow", mode == Mode.PERIOD) { mode = Mode.PERIOD }
        Spacer(Modifier.height(12.dp))
        ModeCard("Trying to conceive", "Fertile window", mode == Mode.TTC) { mode = Mode.TTC }
        Spacer(Modifier.height(12.dp))
        ModeCard("My pregnancy", "Week by week", mode == Mode.PREGNANCY) { mode = Mode.PREGNANCY }
        Spacer(Modifier.height(24.dp))
        Card(
            Modifier.fillMaxWidth(), shape = Radius.Card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        ) {
            Column(Modifier.padding(Space.Card)) {
                if (mode == Mode.PREGNANCY) {
                    Text(
                        if (weeksTouched) {
                            "I am about ${weeks.toInt()} weeks pregnant"
                        } else {
                            "How far along are you? Optional"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Slider(
                        weeks,
                        { weeks = it; pickedDue = null; weeksTouched = true },
                        valueRange = 1f..42f, steps = 40,
                    )
                    Text(
                        if (weeksTouched) {
                            "Due ${estimatedDue.format(dateFmt)} · change anytime."
                        } else {
                            "Slide or pick a due date — or begin without " +
                                "one and add it later. Nothing is guessed."
                        },
                        color = secondaryContentColor(),
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                    Spacer(Modifier.height(16.dp))
                    SelvaneChip("Pick due date", selected = false) { showDuePicker = true }
                } else {
                    Text(
                        if (lastPeriodTouched) {
                            "Last period started ${lastPeriod.format(dateFmt)}"
                        } else {
                            "When did your last period start? Optional"
                        },
                        style = MaterialTheme.typography.titleMedium.tabular(),
                    )
                    Slider(
                        daysAgo,
                        { daysAgo = it; pickedLastPeriod = null; lastPeriodTouched = true },
                        valueRange = 0f..40f, steps = 39,
                    )
                    Text(
                        if (lastPeriodTouched) {
                            "Further back? Pick the real date."
                        } else {
                            "Slide or pick a date — or just Begin and log it later."
                        },
                        color = secondaryContentColor(),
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
    }
    // Sticky Begin: always reachable, trust line said once underneath.
    Column(Modifier.padding(horizontal = 24.dp)) {
        RosePillButton(
            if (mode == Mode.PREGNANCY && !weeksTouched) {
                "Begin without a due date"
            } else {
                "Begin"
            },
        ) {
            onDone(
                mode, settings.userName,
                if (lastPeriodTouched) lastPeriod else null,
                pickedDue, if (weeksTouched) weeks.toInt() else 0, false,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "No account. Nothing leaves this phone.",
            Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            color = secondaryContentColor(),
            style = MaterialTheme.typography.bodyMedium,
        )
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(
                onClick = {
                    onDone(
                        mode, settings.userName,
                        if (lastPeriodTouched) lastPeriod else null,
                        pickedDue, if (weeksTouched) weeks.toInt() else 0, true,
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Look around first", color = accentContentColor())
            }
        }
        Spacer(Modifier.height(16.dp))
    }
    }
    if (showDuePicker) {
        DueDatePickerDialog(
            initialDue = estimatedDue,
            onDismiss = { showDuePicker = false },
            onPick = { due ->
                pickedDue = due; weeksTouched = true; showDuePicker = false
            },
        )
    }
    if (showLastPeriodPicker) {
        LmpDatePickerDialog(
            initialLmp = if (mode == Mode.PREGNANCY)
                ReminderMath.lmpFromDue(estimatedDue) else lastPeriod,
            onDismiss = { showLastPeriodPicker = false },
            onPick = { lmp ->
                if (mode == Mode.PREGNANCY) {
                    pickedDue = ReminderMath.dueFromLmp(lmp); weeksTouched = true
                }
                else { pickedLastPeriod = lmp; lastPeriodTouched = true }
                showLastPeriodPicker = false
            },
        )
    }
}

@Composable
private fun ModeCard(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    val isSelected = selected
    Row(
        Modifier.fillMaxWidth()
            .clip(Radius.Card)
            .background(if (selected) palette.PlumDeep else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) palette.RoseGold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                Radius.Card,
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "$title. $sub"
                role = Role.RadioButton
                this.selected = isSelected
                stateDescription = if (isSelected) "Selected" else "Not selected"
            }
            .padding(horizontal = Space.Card, vertical = Space.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = palette.OnCard)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = palette.OnCardDim,
                style = MaterialTheme.typography.bodyMedium)
        }
        Box(
            Modifier.size(28.dp).clip(CircleShape)
                .background(if (selected) palette.RoseGold else Color.Transparent)
                .border(1.4.dp, if (selected) palette.RoseGold else mutedContentColor(), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(palette.CardScrim))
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
    /** PeriodLog flow by day (single store with Log/Evening labels). */
    flowByDay: Map<LocalDate, String> = emptyMap(),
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
    // Pregnancy without a due date projects nothing either: no week maths
    // to anchor to, and period predictions would be plain wrong.
    val pregnancyNoDue = settings.mode == Mode.PREGNANCY && dueDate == null
    // Postpartum/baby: no cycle predictions or period backfill — the
    // calendar is a quiet record of logged days, nothing projected.
    val isPostpartumBaby = settings.mode == Mode.POSTPARTUM || settings.mode == Mode.BABY
    val noCycleProjection = isPostpartumBaby || pregnancyNoDue
    var appointment by remember {
        mutableStateOf(ReminderPreferences.read(context).appointment)
    }
    var backfillTarget by remember { mutableStateOf<PeriodCycleEntity?>(null) }
    var showBackfill by remember { mutableStateOf(false) }
    var backfillError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf<PeriodCycleEntity?>(null) }
    var showAppointmentEditor by remember { mutableStateOf(false) }
    var legendExpanded by remember { mutableStateOf(false) }
    var dayActionsExpanded by remember(selected) { mutableStateOf(false) }
    var cyclesExpanded by remember { mutableStateOf(false) }
    var pregnancyExpanded by remember { mutableStateOf(false) }
    val cycleStarts = remember(cycles) {
        cycles.map { LocalDate.ofEpochDay(it.startEpochDay) }.distinct().sorted()
    }
    // Logged period days only up to today: a period that started
    // today has a span running into coming days, but those days have
    // not happened and must not show as logged (they stay estimated).
    val actualPeriodDays = remember(cycles) {
        buildSet {
            cycles.forEach { c ->
                val start = LocalDate.ofEpochDay(c.startEpochDay)
                for (i in 0 until c.periodDays.coerceIn(1, 15)) {
                    val day = start.plusDays(i.toLong())
                    if (!day.isAfter(today)) add(day)
                }
            }
        }
    }
    // Phase for a day from the actual cycle that contains it; future days
    // beyond the last start roll forward on the effective cycle length.
    fun phaseForDay(date: LocalDate): CyclePhase? {
        // Zero logged cycles: no phase is invented from a fallback start —
        // no dashed expected/fertile days, no estimated copy.
        if (cycleStarts.isEmpty()) return null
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
    fun containingCycle(date: LocalDate): PeriodCycleEntity? =
        // A future day inside a logged span is not a logged day yet.
        if (date.isAfter(today)) null else cycles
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

    // Distill: no "Calendar" headline (the month is the title), no card
    // around the grid, 12dp page padding so day columns land ~48dp.
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            Column(Modifier.padding(horizontal = 12.dp)) {
                SelvaneHeader(settings, onMode, onProfile)
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonthArrow(forward = false, desc = "Previous month") {
                    month = month.minusMonths(1)
                }
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                TextButton(
                    onClick = { month = YearMonth.now(); selected = today },
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text("Today", color = accentContentColor(),
                        style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                MonthArrow(forward = true, desc = "Next month") {
                    month = month.plusMonths(1)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                        color = secondaryContentColor(),
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            Spacer(Modifier.height(4.dp))
            val first = month.atDay(1)
            val lead = first.dayOfWeek.value - 1 // Monday-first, real maths
            val days = month.lengthOfMonth()
            val rows = (lead + days + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (c in 0 until 7) {
                            val dayNum = r * 7 + c - lead + 1
                            Box(Modifier.weight(1f).aspectRatio(1f),
                                contentAlignment = Alignment.Center) {
                                if (dayNum in 1..days) {
                                    val date = month.atDay(dayNum)
                                    val weekStart = isPregnancy && dueDate != null &&
                                        ReminderMath.isWeekStart(dueDate, date)
                                    DayCell(
                                        dayNum = dayNum,
                                        phase = if (isPregnancy || noCycleProjection) null
                                            else phaseForDay(date),
                                        isActualPeriod = !isPregnancy && !noCycleProjection &&
                                            date in actualPeriodDays,
                                        isToday = date == today,
                                        isSelected = date == selected,
                                        hasSymptoms = !date.isAfter(today) &&
                                            (!symptomsByDay[date].isNullOrBlank() ||
                                                flowByDay[date] != null),
                                        isWeekStart = weekStart,
                                        isDueDate = isPregnancy && date == dueDate,
                                        isAppointment = appointment?.toLocalDate() == date,
                                        isReminderDay = date == nextReminderDay,
                                        description = dayDescription(
                                            date, today, isPregnancy, dueDate,
                                            actualPeriod = !isPregnancy &&
                                                !noCycleProjection &&
                                                date in actualPeriodDays,
                                            phase = if (isPregnancy || noCycleProjection) null
                                                else phaseForDay(date),
                                            appointment = appointment?.toLocalDate() == date,
                                            flow = flowByDay[date]
                                                .takeIf { !date.isAfter(today) },
                                        ),
                                    ) { selected = date }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            // One quiet legend line; the rest behind an info expand.
            val legendItems = when {
                noCycleProjection -> listOf(
                    "Logged" to LegendKind.LOGGED, "Today" to LegendKind.TODAY,
                )
                isPregnancy -> listOf(
                    "Week starts" to LegendKind.WEEK_START,
                    "Due date (estimated)" to LegendKind.DUE,
                    "Appointment" to LegendKind.APPOINTMENT,
                    "Today" to LegendKind.TODAY,
                )
                cycleStarts.isEmpty() -> listOf(
                    "Logged" to LegendKind.LOGGED, "Today" to LegendKind.TODAY,
                )
                else -> listOf(
                    "Logged" to LegendKind.LOGGED,
                    "Expected" to LegendKind.EXPECTED,
                    "Fertile" to LegendKind.FERTILE,
                    "Today" to LegendKind.TODAY,
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                legendItems.take(2).forEach { (label, kind) ->
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LegendGlyph(kind)
                        Text(label, style = MaterialTheme.typography.bodyMedium,
                            color = secondaryContentColor(),
                            modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (legendItems.size > 2) {
                    TextButton(
                        onClick = { legendExpanded = !legendExpanded },
                        modifier = Modifier.heightIn(min = 48.dp)
                            .semantics {
                                contentDescription =
                                    if (legendExpanded) "Hide legend details"
                                    else "Show legend details"
                                stateDescription =
                                    if (legendExpanded) "Expanded" else "Collapsed"
                            },
                    ) {
                        Text(if (legendExpanded) "Less" else "More",
                            color = accentContentColor(),
                            style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (legendExpanded && legendItems.size > 2) {
                Column(Modifier.padding(horizontal = 12.dp)) {
                    LegendRows(legendItems.drop(2))
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(12.dp))

            // ---- Selected day: date, one logged summary line, one CTA.
            // Period/appointment actions live behind the labelled
            // Period/More button, never a chip scroll.
            val selPhase = if (isPregnancy || noCycleProjection) null else phaseForDay(selected)
            val containing = if (isPregnancy || noCycleProjection) null
                else containingCycle(selected)
            val selCycleDay = if (isPregnancy || noCycleProjection) null
            else cycleStarts.lastOrNull { !it.isAfter(selected) }
                ?.let { (ChronoUnit.DAYS.between(it, selected).toInt() + 1) }
                ?.takeIf { it in 1..90 }
            val flowLabel = if (selected.isAfter(today)) null else flowSymptomLabel(
                flowByDay[selected]?.replaceFirstChar { it.uppercase() }
            )
            val logged = (if (selected.isAfter(today)) null else symptomsByDay[selected])
                ?.split(",")
                ?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
                // PeriodLog flow is canonical: drop any stale symptom flow
                // label, then show the one true flow once.
                .filter {
                    flowLabel == null ||
                        it !in setOf("Spotting", "Light flow", "Medium flow", "Heavy flow")
                }
                .let { labels ->
                    if (flowLabel != null) listOf(flowLabel) + labels else labels
                }
            val hasDayActions = isPregnancy || !noCycleProjection
            Column(Modifier.padding(horizontal = 12.dp)) {
            PlumCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        modifier = Modifier.weight(1f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    if (hasDayActions) {
                        TextButton(
                            onClick = { dayActionsExpanded = !dayActionsExpanded },
                            modifier = Modifier.heightIn(min = 48.dp)
                                .semantics {
                                    contentDescription =
                                        if (isPregnancy) "More actions for this day"
                                        else "Period actions for this day"
                                    role = Role.Button
                                    stateDescription =
                                        if (dayActionsExpanded) "Expanded" else "Collapsed"
                                },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text(
                                if (isPregnancy) "More" else "Period",
                                color = accentContentColor(),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                            )
                            Icon(
                                SelvaneIcons.ChevronDown, contentDescription = null,
                                tint = accentContentColor(),
                                modifier = Modifier.size(SelvaneIcons.IconSize)
                                    .then(if (dayActionsExpanded)
                                        Modifier.rotate(180f) else Modifier),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    selectedDayBody(
                        selected = selected,
                        today = today,
                        mode = settings.mode,
                        isPregnancy = isPregnancy,
                        dueDate = dueDate,
                        appointment = appointment?.toLocalDate(),
                        containing = containing,
                        phase = selPhase,
                        prediction = prediction,
                        cycleStarts = cycleStarts,
                    ),
                    color = secondaryContentColor(),
                    style = MaterialTheme.typography.bodyLarge.tabular(),
                )
                if (logged.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        logged.joinToString(" · ") { symptomDisplayLabel(it) },
                        color = accentContentColor(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (dayActionsExpanded && hasDayActions) {
                    Spacer(Modifier.height(16.dp))
                    if (!isPregnancy && !noCycleProjection) {
                        when {
                            selected.isAfter(today) -> Text(
                                "Period starts can be logged for today and past days.",
                                color = secondaryContentColor(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            containing != null -> Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                    if (isPregnancy) {
                        val appt = appointment
                        if (appt != null && appt.toLocalDate() == selected) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        } else {
                            Text(
                                "Appointments can be set for today and future days.",
                                color = secondaryContentColor(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (selected.isAfter(today)) {
                    RosePillButton("Log when the day arrives", enabled = false) {}
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Future days can't be logged yet — nothing is " +
                            "recorded ahead of time.",
                        color = secondaryContentColor(),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    RosePillButton(if (logged.isEmpty()) "Log" else "Edit log") {
                        onLogDay(selected, null)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            if (isPregnancy && dueDate != null) {
                // Demoted duplicate card: one row, details on expand.
                val weeksToday = ReminderMath.completedWeeksOn(dueDate, today)
                ExpandableRow(
                    title = "Week $weeksToday · Due ${dueDate.format(dateFmt)}",
                    expanded = pregnancyExpanded,
                ) { pregnancyExpanded = !pregnancyExpanded }
                if (pregnancyExpanded) {
                    val appt = appointment
                    Text(
                        if (appt != null)
                            "Next appointment ${appt.toLocalDate().format(dateFmt)} at " +
                                "%02d:%02d".format(appt.hour, appt.minute) +
                                ". " + appointmentReminderCopy(appt).second + "." 
                        else "No appointment set. Tap a future day above, then More, to add one.",
                        color = secondaryContentColor(),
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                    if (nextReminderDay != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Next reminder ${nextReminderDay.format(dateFmt)}.",
                            color = secondaryContentColor(),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                        )
                    }
                }
            } else if (pregnancyNoDue) {
                Text(
                    "No due date yet, so no week or period estimates here. " +
                        "Add one from Home when you are ready — logging " +
                        "works either way.",
                    color = secondaryContentColor(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (isPostpartumBaby) {
                Text(
                    if (settings.mode == Mode.POSTPARTUM)
                        "Recovery days, as logged. Cycle history is kept for when you switch back."
                    else "Baby days, as logged. Cycle history is kept for when you switch back.",
                    color = secondaryContentColor(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else if (cycleStarts.isEmpty()) {
                Text(
                    "No cycles logged yet — tap a past day, then Period, to log a period start.",
                    color = secondaryContentColor(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                // One row; history expands locally. How the length is
                // worked out belongs in About, not under the grid.
                val lengths = cycleStarts.zipWithNext { a, b ->
                    ChronoUnit.DAYS.between(a, b).toInt()
                }
                val usualMin = prediction.typicalCycleMinDays ?: lengths.minOrNull()
                val usualMax = prediction.typicalCycleMaxDays ?: lengths.maxOrNull()
                ExpandableRow(
                    title = if (usualMin != null && usualMax != null)
                        "Usually $usualMin–$usualMax days · History"
                    else "History",
                    expanded = cyclesExpanded,
                ) { cyclesExpanded = !cyclesExpanded }
                if (cyclesExpanded) {
                    cycleStarts.asReversed().take(8).forEach { start ->
                        val idx = cycleStarts.indexOf(start)
                        val len = lengths.getOrNull(idx)
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(palette.RoseGold))
                            Spacer(Modifier.size(12.dp))
                            Text(
                                "Started ${start.format(dateFmt)}" +
                                    (len?.let { " · $it-day cycle" } ?: " · current cycle"),
                                style = MaterialTheme.typography.bodyLarge.tabular(),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(28.dp))
            }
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
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
            onDismissRequest = { confirmDelete = null },
            title = {
                Text("Delete this period?", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Text(
                    "The period starting ${start.format(dateFmt)} and its " +
                        "logged flow will be removed, and predictions will " +
                        "recompute without it. Other symptoms and notes stay.",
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
                        color = Brand.Danger,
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
    flow: String? = null,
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
    if (flow != null) append(", ${flow.replaceFirstChar { it.uppercase() }} flow logged")
    if (appointment) append(", appointment")
}

/** Body copy for the selected day — never today's story pasted onto another day. */
private fun selectedDayBody(
    selected: LocalDate,
    today: LocalDate,
    mode: Mode,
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
    // Modes with no cycle projection never borrow period/fertile copy.
    when (mode) {
        Mode.POSTPARTUM -> return when {
            selected == today ->
                "A recovery day, as logged. No period predictions here — " +
                    "your cycle history is kept for when you switch back."
            selected.isBefore(today) ->
                "A past recovery day, as logged. Nothing is projected " +
                    "onto it."
            else ->
                "A day ahead. Nothing is predicted for it — log it when " +
                    "it comes, if you want to."
        }
        Mode.BABY -> return when {
            selected == today ->
                "A baby day, as logged. No period predictions here — " +
                    "your cycle history is kept for when you switch back."
            selected.isBefore(today) ->
                "A past baby day, as logged. Nothing is projected onto it."
            else ->
                "A day ahead. Nothing is predicted for it — log it when " +
                    "it comes, if you want to."
        }
        Mode.PREGNANCY -> if (!isPregnancy) return ( // no due date yet
            "Pregnancy, without a due date yet — so no week count and " +
                "no period estimates here. Add a due date from Home when " +
                "you are ready; logging works either way."
        )
        else -> Unit
    }
    if (cycleStarts.isEmpty()) {
        // No logged cycle = no next-period/fertile copy, any day.
        return when {
            selected.isAfter(today) ->
                "A day ahead. Nothing is predicted for it yet — log a " +
                    "period start and Selvane can begin estimating."
            selected == today ->
                "No cycles logged yet, so there is no estimate for today. " +
                    "Tap Period above to log a start when it comes."
            else ->
                "Before your first logged cycle. If your period started " +
                    "around here, tap Period above to log it and " +
                    "predictions will begin from real dates."
        }
    }
    if (containing != null) {
        val start = LocalDate.ofEpochDay(containing.startEpochDay)
        val dayOfPeriod = ChronoUnit.DAYS.between(start, selected).toInt() + 1
        val length = containing.periodDays.coerceIn(1, 15)
        return "Logged period, day $dayOfPeriod of $length. Started " +
            "${start.format(dateFmt)}; tap Period above to edit or " +
            "delete it if that is not right."
    }
    if (selected == today) {
        return when {
            prediction.daysLate > 0 ->
                "Period was expected ${prediction.mostLikelyNextPeriod.format(shortFmt)} " +
                    "and is ${prediction.daysLate} " +
                    (if (prediction.daysLate == 1) "day" else "days") +
                    " late. Tap Period above to log it when it starts."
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
                    "around here, tap Period above to log it and " +
                    "predictions will sharpen."
            phase != null ->
                "Estimated ${phaseLabel(phase).lowercase()} day, from the " +
                    "cycles around it. Nothing was logged as a period start here."
            else ->
                "No period or fertile estimate for this day, and no period " +
                    "start logged. Tap Period above if one belongs here."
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
                color = secondaryContentColor(),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(20.dp))
            PlumCard {
                Text("Period started", color = secondaryContentColor(),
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
                Text("Period length", color = secondaryContentColor(),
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
                    color = secondaryContentColor(),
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
                    color = Brand.Danger,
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

/** Set the appointment time; reminder copy follows the near-term rules. */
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
                "${date.format(dateFmt)}. " +
                    appointmentReminderCopy(date.atTime(hour, minute)).second +
                    ", on this phone only.",
                color = secondaryContentColor(),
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

/** One quiet expandable row (distill): title + chevron, 48dp target. */
@Composable
private fun ExpandableRow(title: String, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
            .semantics {
                contentDescription = title
                role = Role.Button
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium.tabular(),
            modifier = Modifier.weight(1f), maxLines = 1,
            overflow = TextOverflow.Ellipsis)
        Icon(
            SelvaneIcons.ChevronDown, contentDescription = null,
            tint = secondaryContentColor(),
            modifier = Modifier.size(SelvaneIcons.IconSize)
                .then(if (expanded) Modifier.rotate(180f) else Modifier),
        )
    }
}

@Composable
private fun LegendGlyph(kind: LegendKind) {
    LegendItem {
        when (kind) {
            LegendKind.LOGGED ->
                Box(Modifier.size(16.dp).clip(CircleShape).background(palette.RoseGold))
            LegendKind.EXPECTED -> Canvas(Modifier.size(16.dp)) {
                drawCircle(palette.RoseGold, style = Stroke(1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
            }
            LegendKind.FERTILE -> Canvas(Modifier.size(16.dp)) {
                drawCircle(palette.Violet, style = Stroke(1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
            }
            LegendKind.TODAY ->
                Box(Modifier.size(16.dp).clip(CircleShape)
                    .border(2.dp, palette.Apricot, CircleShape))
            LegendKind.WEEK_START ->
                Box(Modifier.size(8.dp).clip(CircleShape).background(palette.Apricot))
            LegendKind.DUE ->
                Box(Modifier.size(16.dp).clip(CircleShape).background(palette.Apricot))
            LegendKind.APPOINTMENT ->
                Box(Modifier.size(8.dp).clip(CircleShape).background(palette.Violet))
        }
    }
}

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
                        LegendGlyph(kind)
                        Text(label, style = MaterialTheme.typography.bodyMedium,
                            color = secondaryContentColor(),
                            modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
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
            tint = secondaryContentColor(),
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
    // Adapt to the column: target caps at 48dp, circle stays 8dp inside it,
    // so narrow screens never overlap neighbouring days.
    BoxWithConstraints(
        Modifier.fillMaxSize().clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
                if (isSelected) stateDescription = "Selected"
            },
        contentAlignment = Alignment.Center,
    ) {
        val circle = (minOf(maxWidth, maxHeight, 48.dp) - 8.dp).coerceAtLeast(32.dp)
        Box(Modifier.size(minOf(maxWidth, maxHeight, 48.dp)), contentAlignment = Alignment.Center) {
        when {
            isDueDate -> Box(
                Modifier.size(circle).clip(CircleShape).background(palette.Apricot)
            )
            isActualPeriod -> Box(
                Modifier.size(circle).clip(CircleShape).background(palette.RoseGold)
            )
            predictedPeriod -> Canvas(Modifier.size(circle)) {
                // Hollow dashed = forecast, never confused with a logged fact.
                drawCircle(
                    palette.RoseGold.copy(alpha = 0.85f),
                    style = Stroke(1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))),
                )
            }
            phase == CyclePhase.OVULATION -> {
                Canvas(Modifier.size(circle)) {
                    drawCircle(palette.Violet, style = Stroke(1.8.dp.toPx()))
                }
                Box(
                    Modifier.align(Alignment.TopEnd).size(8.dp).clip(CircleShape)
                        .background(palette.Apricot)
                )
            }
            phase == CyclePhase.FERTILE -> Canvas(Modifier.size(circle)) {
                drawCircle(
                    palette.Violet.copy(alpha = 0.85f),
                    style = Stroke(1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))),
                )
            }
        }
        if (isToday) {
            Box(Modifier.size(circle).clip(CircleShape)
                .border(2.dp, palette.Apricot, CircleShape))
        } else if (isSelected && !isActualPeriod && !isDueDate) {
            Box(Modifier.size(circle).clip(CircleShape)
                .border(1.4.dp, palette.Apricot.copy(alpha = 0.8f), CircleShape))
        }
        // Pregnancy markers: week start top-end, appointment top-start,
        // next reminder bottom-start; symptoms keep the bottom-centre dot.
        if (isWeekStart && !isDueDate) {
            Box(
                Modifier.align(Alignment.TopEnd).size(8.dp).clip(CircleShape)
                    .background(palette.Apricot)
            )
        }
        if (isAppointment) {
            Box(
                Modifier.align(Alignment.TopStart).size(8.dp).clip(CircleShape)
                    .background(palette.Violet)
            )
        }
        if (isReminderDay && !isAppointment && !isWeekStart) {
            Box(
                Modifier.align(Alignment.BottomStart).size(6.dp).clip(CircleShape)
                    .background(palette.RoseSoft)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                dayNum.toString(),
                style = MaterialTheme.typography.bodyLarge.tabular(),
                fontWeight = if (isToday || isActualPeriod || isDueDate)
                    FontWeight.SemiBold else FontWeight.Normal,
                color = if (isActualPeriod || isDueDate) palette.CardScrim
                else palette.OnGround,
            )
            if (hasSymptoms) {
                Box(Modifier.size(4.dp).clip(CircleShape)
                    .background(if (isActualPeriod || isDueDate) palette.CardScrim else accentContentColor()))
            }
        }
        }
    }
}

/** Short pill label; the stored label stays the full catalog label. */
private fun symptomDisplayLabel(label: String): String = when (label) {
    "Pregnancy test: negative" -> "Negative"
    "Pregnancy test: positive" -> "Positive"
    "Pregnancy test: faint line" -> "Faint line"
    "Pregnancy test: unclear" -> "Unclear"
    else -> label
}

/**
 * Groups where only one value can be true at once. Deliberately narrower
 * than their categories: Clots can sit beside a flow level, and Spotting /
 * Unusual odour / Vaginal itching can sit beside a discharge type.
 */
private val singleSelectGroups: List<Set<String>> = listOf(
    setOf("Light flow", "Medium flow", "Heavy flow"),
    setOf("None", "Creamy", "Egg-white", "Watery", "Sticky"),
    setOf(
        "Pregnancy test: negative", "Pregnancy test: positive",
        "Pregnancy test: faint line", "Pregnancy test: unclear",
    ),
    setOf("Protected", "Unprotected", "No activity"),
)

/** Keep at most one member per single-select group (first in group order). */
private fun normalizeSingleSelect(selected: Set<String>): Set<String> {
    var result = selected
    singleSelectGroups.forEach { group ->
        val present = group.filter { it in result }
        if (present.size > 1) result = result - (present.drop(1).toSet())
    }
    return result
}

/**
 * Same-as-yesterday merge: union, never overwrite. Where both days picked
 * from a single-select group, today's pick wins.
 */
private fun mergeYesterday(today: Set<String>, yesterday: Set<String>): Set<String> {
    var merged = yesterday + today
    singleSelectGroups.forEach { group ->
        val todays = group.intersect(today)
        if (todays.isNotEmpty()) merged = (merged - group) + todays
    }
    return normalizeSingleSelect(merged)
}

/** Evening flow chip value -> the symptom label Log stores. */
private fun flowSymptomLabel(flow: String?): String? = when (flow) {
    "Light" -> "Light flow"
    "Medium" -> "Medium flow"
    "Heavy" -> "Heavy flow"
    "Spotting" -> "Spotting"
    else -> null
}

/**
 * Log symptoms — distill pass. Default view is only what she needs:
 * what's already logged (tap × to remove), her frequent few, search, and
 * "Browse all" category accordions — never a 67-pill wall. Water / sleep /
 * weight / note sit behind "More for today". Every change autosaves
 * immediately; the sticky footer just closes. [initialCategory] opens the
 * matching accordion ("Sleep" opens More). Pregnancy categories are
 * mode-gated and Flow is hidden in pregnancy; already-logged labels always
 * stay visible in the selected row so nothing is trapped.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SymptomSheet(
    date: LocalDate,
    cycleDay: Int?,
    initial: SymptomLogEntity?,
    /** PeriodLog row for the day; its flow is canonical (single store). */
    periodLog: PeriodLogEntity? = null,
    yesterday: SymptomLogEntity?,
    frequent: List<String>,
    initialCategory: String?,
    initialWeightKg: Double?,
    weightSuggestionKg: Double?,
    unitsMetric: Boolean,
    mode: Mode,
    onDateChange: (LocalDate) -> Unit,
    onAutosave: (symptoms: Set<String>, note: String, water: Int, sleepHours: Float?) -> Unit,
    onWeight: (Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    // Legacy evening flow lived as a "Flow: …" note prefix. Fold it into
    // the symptom set (unless Log already recorded a flow level, which
    // wins) and show the note without the raw prefix.
    val initialNote = remember(date) { FlowNote.decode(initial?.note).second }
    var selected by remember(date) {
        val stored = initial?.symptomsCsv?.split(",")?.map { it.trim() }
            ?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        val legacyFlow = flowSymptomLabel(FlowNote.decode(initial?.note).first)
        val withLegacy = if (legacyFlow != null &&
            singleSelectGroups[0].none { it in stored }
        ) stored + legacyFlow else stored
        // Hydrate flow from PeriodLog (Home): it wins over a stale symptom
        // label, and a PeriodLog row with flow cleared clears the label
        // here too. No PeriodLog row: a symptom-only flow (legacy) stays
        // and writes through to PeriodLog on the next save. A level keeps
        // a coexisting Spotting; spotting/cleared drops the levels.
        val periodFlow = periodLog?.flow
            ?.replaceFirstChar { it.uppercase() }
            ?.let { flowSymptomLabel(it) }
        val flowLabels = singleSelectGroups[0] + "Spotting"
        val withFlow = when {
            periodLog == null -> withLegacy
            periodFlow == null -> withLegacy - flowLabels
            periodFlow == "Spotting" -> (withLegacy - singleSelectGroups[0]) + periodFlow
            else -> (withLegacy - singleSelectGroups[0]) + periodFlow
        }
        mutableStateOf(normalizeSingleSelect(withFlow))
    }
    var note by remember(date) { mutableStateOf(initialNote) }
    var lastSavedNote by remember(date) { mutableStateOf(initialNote) }
    var water by remember(date) { mutableStateOf(initial?.waterGlasses ?: 0) }
    var sleepMinutes by remember(date) {
        mutableStateOf(initial?.sleepHours?.let { (it * 60).toInt().coerceIn(0, 16 * 60) })
    }
    var weightKg by remember(date) { mutableStateOf(initialWeightKg) }
    var saved by remember(date) { mutableStateOf(false) }
    var query by remember(date) { mutableStateOf("") } // reset on date step
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val today = LocalDate.now()

    // Mode gating: pregnancy-body only in pregnancy, pregnancy tests only
    // when a test is a live question (period/TTC), no Flow in pregnancy.
    val visibleCategories = Symptoms67.categories.filter { category ->
        when (category) {
            "Pregnancy body" -> mode == Mode.PREGNANCY
            "Pregnancy test" -> mode == Mode.PERIOD || mode == Mode.TTC
            "Flow" -> mode != Mode.PREGNANCY
            else -> true
        }
    }.let { categories ->
        // Reduced movements must be findable fast: first in pregnancy.
        if (mode == Mode.PREGNANCY)
            listOf("Pregnancy body") + categories.filter { it != "Pregnancy body" }
        else categories
    }
    var expandedCategory by remember(date, initialCategory) {
        mutableStateOf(initialCategory?.takeIf { it in visibleCategories })
    }
    var moreExpanded by remember(date, initialCategory) {
        mutableStateOf(
            initialCategory == "Sleep" || (initial?.waterGlasses ?: 0) > 0 ||
                initial?.sleepHours != null || initialWeightKg != null ||
                initialNote.isNotBlank()
        )
    }

    val isFutureDay = date.isAfter(today)
    fun persist(
        symptoms: Set<String> = selected,
        noteText: String = note,
        waterCount: Int = water,
        sleep: Int? = sleepMinutes,
    ) {
        // Future days never save — and never claim to have saved.
        if (isFutureDay) return
        saved = true
        // Flow is a symptom now; never write the raw "Flow:" prefix back.
        val cleanNote = FlowNote.decode(noteText).second
        lastSavedNote = cleanNote
        onAutosave(symptoms, cleanNote, waterCount, sleep?.let { it / 60f })
    }
    fun toggle(symptom: String) {
        val next = if (symptom in selected) {
            selected - symptom
        } else {
            val group = singleSelectGroups.firstOrNull { symptom in it }
            if (group != null) (selected - group) + symptom
            else selected + symptom
        }
        selected = next
        persist(symptoms = next)
    }
    // Note typing autosaves after a short pause; everything else is
    // instant. Any exit (Done, close, swipe, date step) flushes a pending
    // note synchronously first, so the debounce can never lose it.
    fun flushNote() {
        if (note != lastSavedNote) persist(noteText = note)
    }
    fun dismissFlushing() {
        flushNote()
        onDismiss()
    }
    LaunchedEffect(note) {
        if (note != lastSavedNote) {
            delay(500)
            persist(noteText = note)
        }
    }
    // Accordion scroll: header item 0, categories 1..N, More after them
    // (or item 1 while searching, when categories are hidden).
    fun scrollToCategory(category: String) {
        val index = visibleCategories.indexOf(category)
        if (index >= 0) scope.launch { listState.animateScrollToItem(1 + index) }
    }
    fun scrollToMore() {
        val index = if (query.isBlank()) 1 + visibleCategories.size else 1
        scope.launch { listState.animateScrollToItem(index) }
    }
    LaunchedEffect(date, initialCategory) {
        val target = initialCategory?.takeIf { it in visibleCategories }
        if (target != null) scrollToCategory(target)
        else if (initialCategory == "Sleep") scrollToMore()
    }

    val searchResults = if (query.isBlank()) emptyList()
    else Symptoms67.search(query).filter { it.category in visibleCategories }
    val often = frequent.distinct().filter { it !in selected }
        .filter { label ->
            val category = Symptoms67.byLabel(label)?.category
            category == null || category in visibleCategories
        }
        .take(6)
    val safetySelected = "Reduced movements" in selected ||
        "Leaking fluid" in selected ||
        (mode == Mode.PREGNANCY && "Spotting" in selected)

    ModalBottomSheet(
        onDismissRequest = { dismissFlushing() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.fillMaxWidth().imePadding()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false)
                    .padding(horizontal = 24.dp),
            ) {
                item(key = "log-header") {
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
                                DateStepButton("‹", "Previous day", enabled = true) {
                                    flushNote()
                                    onDateChange(date.minusDays(1))
                                }
                                Text(
                                    date.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) +
                                        (cycleDay?.let { " · Day $it" } ?: ""),
                                    color = secondaryContentColor(),
                                    style = MaterialTheme.typography.bodyMedium.tabular(),
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                                DateStepButton("›", "Next day", enabled = date.isBefore(today)) {
                                    if (date.isBefore(today)) {
                                        flushNote()
                                        onDateChange(date.plusDays(1))
                                    }
                                }
                            }
                            Text(
                                if (isFutureDay) "A future day — logging opens when it arrives"
                                else if (saved) "Saved · only on this phone"
                                else "Changes save as you go · only on this phone",
                                color = apricotContentColor(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { dismissFlushing() }
                                .semantics {
                                    contentDescription = "Close"
                                    role = Role.Button
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(SelvaneIcons.Close, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.height(16.dp))

                    // Same as yesterday merges into today — it never
                    // overwrites what she already logged today.
                    val yesterdaySymptoms = yesterday?.symptomsCsv?.split(",")
                        ?.map { it.trim() }?.filter { it.isNotBlank() }.orEmpty()
                    if (date == today && yesterdaySymptoms.isNotEmpty()) {
                        val merged = mergeYesterday(selected, yesterdaySymptoms.toSet())
                        val addsNothing = merged == selected &&
                            (water > 0 || (yesterday?.waterGlasses ?: 0) == 0) &&
                            (sleepMinutes != null || yesterday?.sleepHours == null)
                        OutlinedButton(
                            onClick = {
                                selected = merged
                                // Today's water/sleep/weight stay if set;
                                // yesterday only fills the gaps.
                                val nextWater = if (water > 0) water
                                    else yesterday?.waterGlasses ?: water
                                val nextSleep = sleepMinutes ?: yesterday?.sleepHours
                                    ?.let { (it * 60).toInt().coerceIn(0, 16 * 60) }
                                water = nextWater
                                sleepMinutes = nextSleep
                                persist(symptoms = merged, waterCount = nextWater,
                                    sleep = nextSleep)
                            },
                            enabled = !addsNothing,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = Radius.Pill,
                        ) {
                            Text(
                                if (addsNothing) "Yesterday's log is already in today"
                                else "Add yesterday's log to today (" +
                                    yesterdaySymptoms.take(3)
                                        .joinToString(", ") { symptomDisplayLabel(it) } +
                                    if (yesterdaySymptoms.size > 3) "…)" else ")",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                        if (!addsNothing) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Merges with today — today's water, sleep " +
                                    "and weight stay as set.",
                                color = secondaryContentColor(),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    // Already logged: tap × to remove.
                    if (selected.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            selected.sorted().forEach { symptom ->
                                SymptomPill(
                                    label = "${symptomDisplayLabel(symptom)} ×",
                                    selected = true,
                                    description = "Remove $symptom",
                                ) { toggle(symptom) }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    if (mode == Mode.PREGNANCY) {
                        Text(
                            "Spotting, reduced movements or leaking fluid? " +
                                "Log it below, and contact your care team " +
                                "promptly — don't wait to see if it settles.",
                            color = secondaryContentColor(),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clickable {
                                    val wasSearching = query.isNotBlank()
                                    query = ""
                                    expandedCategory = "Pregnancy body"
                                    if (!wasSearching) {
                                        scrollToCategory("Pregnancy body")
                                    }
                                }
                                .semantics {
                                    contentDescription =
                                        "Open Pregnancy body logging. Spotting, " +
                                            "reduced movements or leaking fluid: " +
                                            "contact your care team promptly."
                                    role = Role.Button
                                }
                                .padding(vertical = 8.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }

                    if (often.isNotEmpty() && query.isBlank()) {
                        Text("Often for you", color = apricotContentColor(),
                            style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            often.forEach { symptom ->
                                SymptomPill(
                                    symptomDisplayLabel(symptom),
                                    selected = false,
                                    description = symptom,
                                ) { toggle(symptom) }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    SearchPill(query, { query = it }, "Search symptoms")
                    Spacer(Modifier.height(16.dp))

                    if (query.isNotBlank()) {
                        if (searchResults.isEmpty()) {
                            Text(
                                "No symptoms match “$query”. Try a shorter search.",
                                color = secondaryContentColor(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                searchResults.forEach { def ->
                                    SymptomPill(
                                        symptomDisplayLabel(def.label),
                                        selected = def.label in selected,
                                        description = def.label,
                                    ) { toggle(def.label) }
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    } else {
                        Text("Browse all", color = apricotContentColor(),
                            style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                    }
                }
                // One item per category so expanding can scroll it to top.
                if (query.isBlank()) {
                    items(visibleCategories, key = { it }) { category ->
                            val items = Symptoms67.byCategory(category)
                            val expanded = expandedCategory == category
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .clickable {
                                        expandedCategory =
                                            if (expanded) null else category
                                        if (!expanded) scrollToCategory(category)
                                    }
                                    .semantics {
                                        contentDescription = "$category, ${items.size} symptoms"
                                        role = Role.Button
                                        stateDescription =
                                            if (expanded) "Expanded" else "Collapsed"
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(category,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${items.size}",
                                    color = secondaryContentColor(),
                                    style = MaterialTheme.typography.bodyMedium.tabular())
                                Spacer(Modifier.size(8.dp))
                                Icon(
                                    SelvaneIcons.ChevronDown, contentDescription = null,
                                    tint = secondaryContentColor(),
                                    modifier = Modifier.size(SelvaneIcons.IconSize)
                                        .then(if (expanded) Modifier.rotate(180f)
                                        else Modifier),
                                )
                            }
                            if (expanded) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(bottom = 12.dp),
                                ) {
                                    items.forEach { def ->
                                        SymptomPill(
                                            symptomDisplayLabel(def.label),
                                            selected = def.label in selected,
                                            description = def.label,
                                        ) { toggle(def.label) }
                                    }
                                }
                            }
                    }
                }
                item(key = "more") {
                    Spacer(Modifier.height(8.dp))
                    // Water / sleep / weight / note behind one expander.
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable {
                                moreExpanded = !moreExpanded
                                if (moreExpanded) scrollToMore()
                            }
                            .semantics {
                                contentDescription = "More for today"
                                role = Role.Button
                                stateDescription =
                                    if (moreExpanded) "Expanded" else "Collapsed"
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("More for today",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f))
                        Text(if (moreExpanded) "−" else "+",
                            style = MaterialTheme.typography.titleLarge,
                            color = accentContentColor())
                    }
                    if (moreExpanded) {
                        Spacer(Modifier.height(8.dp))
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
                            TextButton(
                                onClick = { sleepMinutes = null; persist(sleep = null) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Clear sleep") }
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
                                if (!isFutureDay) {
                                    val start = weightSuggestionKg ?: 60.0
                                    weightKg = start
                                    saved = true
                                    onWeight(start)
                                }
                            }
                        } else {
                            StepperRow(
                                label = "Weight",
                                valueText = if (unitsMetric) "%.1f kg".format(weight)
                                else "%.1f lb".format(weight * 2.20462),
                                onMinus = {
                                    if (!isFutureDay) {
                                        val next = (weight - 0.1).coerceAtLeast(30.0)
                                        weightKg = next; saved = true; onWeight(next)
                                    }
                                },
                                onPlus = {
                                    if (!isFutureDay) {
                                        val next = (weight + 0.1).coerceAtMost(250.0)
                                        weightKg = next; saved = true; onWeight(next)
                                    }
                                },
                            )
                            TextButton(
                                onClick = {
                                    if (!isFutureDay) {
                                        weightKg = null; saved = true; onWeight(null)
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Clear weight") }
                        }
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            note, { note = it }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                            label = { Text("Note (optional)") },
                            shape = Radius.Card,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
            // Sticky footer: safety line when it matters, count + Done.
            Column(
                Modifier.fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                if (safetySelected) {
                    Text(
                        if (mode == Mode.PREGNANCY && "Spotting" in selected &&
                            "Reduced movements" !in selected &&
                            "Leaking fluid" !in selected
                        ) "Spotting in pregnancy: contact your care team " +
                            "promptly — don't wait to see if it settles."
                        else "Contact your care team promptly — don't wait " +
                            "to see if it settles.",
                        color = Brand.Danger,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val loggedCount = selected.size +
                        (if (water > 0) 1 else 0) +
                        (if (sleepMinutes != null) 1 else 0) +
                        (if (weightKg != null) 1 else 0) +
                        (if (note.isNotBlank()) 1 else 0)
                    Text(
                        "$loggedCount logged",
                        color = palette.OnCardDim,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                    Spacer(Modifier.size(16.dp))
                    RosePillButton("Done", modifier = Modifier.weight(1f)) {
                        dismissFlushing()
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun DateStepButton(
    glyph: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics {
                contentDescription = description
                role = Role.Button
                if (!enabled) stateDescription = "Disabled"
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph, style = MaterialTheme.typography.titleLarge,
            color = if (enabled) accentContentColor() else mutedContentColor(),
        )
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
            Text(label, color = palette.OnCardDim,
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Text(sub, style = MaterialTheme.typography.bodyLarge, color = palette.OnCard)
        }
        OutlinedButton(
            onClick = onAdd, shape = Radius.Control,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text("Add", style = MaterialTheme.typography.labelLarge, color = palette.CardAccent)
        }
    }
}

/** Intrinsic-width pill (distill): one line, ellipsis, selected semantics. */
@Composable
private fun SymptomPill(
    label: String,
    selected: Boolean,
    description: String = label,
    onClick: () -> Unit,
) {
    Row(
        Modifier.heightIn(min = 48.dp).clip(Radius.Pill)
            .background(if (selected) palette.PlumDeep else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (selected) palette.RoseSoft.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.outlineVariant, Radius.Pill)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
                stateDescription = if (selected) "Selected" else "Not selected"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (selected && !label.endsWith("×")) {
            Icon(SelvaneIcons.Check, contentDescription = null, tint = palette.RoseSoft,
                modifier = Modifier.size(SelvaneIcons.IconSize))
        }
        Text(
            label, style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
