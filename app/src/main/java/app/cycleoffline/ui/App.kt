package app.cycleoffline.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cycleoffline.data.Content
import app.cycleoffline.data.PeriodCycleEntity
import app.cycleoffline.data.PinStore
import app.cycleoffline.data.Repository
import app.cycleoffline.data.SymptomLogEntity
import app.cycleoffline.health.CycleMath
import app.cycleoffline.health.CyclePhase
import app.cycleoffline.health.CyclePrediction
import app.cycleoffline.health.GestationalAge
import app.cycleoffline.health.PregnancyMath
import app.cycleoffline.reminders.ReminderPlan
import app.cycleoffline.reminders.ReminderScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

enum class Mode(val key: String, val label: String) {
    PERIOD("period", "Period"), TTC("ttc", "Trying to conceive"), PREGNANCY("pregnancy", "Pregnancy")
}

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
)

val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
val shortFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

private enum class Tab { HOME, CALENDAR, WELLBEING, BABY_MOM, PROFILE }

private data class LogRequest(val date: LocalDate, val category: String?)

/** Weird persisted values degrade to sane ones — never a crash, never a blank screen. */
private fun Settings.sanitized(today: LocalDate): Settings = copy(
    cycleLength = cycleLength.coerceIn(15, 60),
    periodLength = periodLength.coerceIn(1, 15),
    lutealLength = lutealLength.coerceIn(7, 21),
    reminderHour = reminderHour.coerceIn(0, 23),
    heightCm = heightCm.takeIf { it in 80.0..250.0 } ?: 165.0,
    prePregnancyWeightKg = prePregnancyWeightKg.takeIf { it in 25.0..300.0 } ?: 60.0,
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
    val cycles by repo.cycles.collectAsState(initial = emptyList())
    val symptomLogs by repo.symptoms.collectAsState(initial = emptyList())
    val weights by repo.weights.collectAsState(initial = emptyList())
    var tab by remember { mutableStateOf(Tab.HOME) }
    var showDiscover by remember { mutableStateOf(false) }
    var logRequest by remember { mutableStateOf<LogRequest?>(null) }
    var showEndFlow by remember { mutableStateOf(false) }
    var endFlowTarget by remember { mutableStateOf<Mode?>(null) }
    var showDueSetup by remember { mutableStateOf(false) }
    var showPositiveTest by remember { mutableStateOf(false) }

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
    val prediction: CyclePrediction = remember(lastStart, effectiveCycle, s, historyLengths) {
        runCatching {
            CycleMath.predict(lastStart, effectiveCycle, s.periodLength, s.lutealLength, today, historyLengths)
        }.getOrElse {
            CycleMath.predict(today.minusDays(13), 28, 5, 14, today)
        }
    }
    val context = LocalContext.current
    LaunchedEffect(s, prediction) {
        runCatching {
            ReminderPlan.save(
                context, s.remindPeriod, s.remindFertile, s.remindDaily,
                s.reminderHour, prediction.nextPeriodStart.toEpochDay(),
                prediction.fertileStart.toEpochDay(), effectiveCycle,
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
        Onboarding(s) { mode, name, daysAgo, weeksPregnant, explore ->
            if (!explore && mode != Mode.PREGNANCY) {
                scope.launch { repo.logPeriodStart(today.minusDays(daysAgo.toLong()), s.periodLength) }
            }
            onSettings(
                s.copy(
                    mode = mode,
                    userName = name,
                    onboarded = true,
                    dueEpochDay = if (mode == Mode.PREGNANCY && !explore)
                        PregnancyMath.dueDateFromWeeksPregnant(weeksPregnant.coerceIn(1, 42), 0, today).toEpochDay()
                    else s.dueEpochDay,
                )
            )
        }
        return
    }

    val tabs = if (s.mode == Mode.PREGNANCY)
        listOf(Tab.HOME, Tab.BABY_MOM, Tab.CALENDAR, Tab.PROFILE)
    else
        listOf(Tab.HOME, Tab.CALENDAR, Tab.WELLBEING, Tab.PROFILE)
    LaunchedEffect(s.mode) { if (tab !in tabs) tab = Tab.HOME }
    BackHandler(enabled = showDiscover) { showDiscover = false }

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
            else -> onSettings(s.copy(mode = m))
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
            ) {
                tabs.forEach { t ->
                    val (label, icon) = when (t) {
                        Tab.HOME -> "Home" to Icons.Filled.Home
                        Tab.CALENDAR -> "Calendar" to Icons.Filled.DateRange
                        Tab.WELLBEING -> "Wellbeing" to Icons.Filled.FavoriteBorder
                        Tab.BABY_MOM -> "Baby & Mom" to Icons.Filled.Favorite
                        Tab.PROFILE -> "Profile" to Icons.Filled.Person
                    }
                    NavigationBarItem(
                        selected = !showDiscover && tab == t,
                        onClick = { tab = t; showDiscover = false },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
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
                showDiscover -> DiscoverScreen(
                    repo, s,
                    onMode = ::requestMode,
                    onProfile = { showDiscover = false; tab = Tab.PROFILE },
                    onWellbeing = {
                        showDiscover = false
                        tab = if (s.mode == Mode.PREGNANCY) Tab.BABY_MOM else Tab.WELLBEING
                    },
                )
                pregnancyNeedsDue -> DueDateSetup(
                    settings = s,
                    onMode = ::requestMode,
                    onProfile = { tab = Tab.PROFILE },
                    onSetDue = { due ->
                        onSettings(s.copy(mode = Mode.PREGNANCY, dueEpochDay = due.toEpochDay()))
                    },
                )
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
                    onDiscover = { showDiscover = true },
                    onBabyMom = { tab = Tab.BABY_MOM },
                    onPregnancyEnded = { endFlowTarget = null; showEndFlow = true },
                    onPositiveTest = { showPositiveTest = true },
                )
                tab == Tab.BABY_MOM -> LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 22.dp)
                ) {
                    item {
                        Spacer(Modifier.height(20.dp))
                        SelvaneHeader(s, ::requestMode, onProfile = { tab = Tab.PROFILE })
                        Spacer(Modifier.height(18.dp))
                        PregnancyHome(s, gestational, dueDate ?: today, repo) { tab = Tab.PROFILE }
                        Spacer(Modifier.height(28.dp))
                    }
                }
                tab == Tab.CALENDAR -> CalendarScreen(
                    settings = s,
                    prediction = prediction,
                    lastStart = lastStart,
                    cycleLength = effectiveCycle,
                    cycles = cycles,
                    symptomsByDay = symptomLogs.associate {
                        LocalDate.ofEpochDay(it.dateEpochDay) to it.symptomsCsv
                    },
                    onMode = ::requestMode,
                    onProfile = { tab = Tab.PROFILE },
                    onLogDay = { day, category -> logRequest = LogRequest(day, category) },
                )
                tab == Tab.WELLBEING -> WellbeingScreen(
                    repo, s,
                    onMode = ::requestMode,
                    onProfile = { tab = Tab.PROFILE },
                    onBack = { tab = Tab.HOME },
                )
                else -> ProfileScreen(repo, pinStore, s, onSettings)
            }
        }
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
            Text("☾", color = Brand.Apricot, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(10.dp))
            Text("A positive test", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(10.dp))
            Text(
                "Congratulations — and breathe. There's no rush to do anything " +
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        SelvaneHeader(settings, onMode, onProfile)
        Spacer(Modifier.height(28.dp))
        Text("A new chapter", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(10.dp))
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
            Spacer(Modifier.height(10.dp))
            Text(
                "How far along are you, roughly? You can change the due date " +
                    "anytime in Profile — this only sets the starting moon.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(18.dp))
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
    PlumCard {
        Text(
            "I am about ${weeks.toInt()} weeks pregnant",
            style = MaterialTheme.typography.titleLarge,
        )
        Slider(weeks, { weeks = it }, valueRange = 1f..42f, steps = 40)
        Text(
            "Due around " + PregnancyMath.dueDateFromWeeksPregnant(
                weeks.toInt().coerceIn(1, 42), 0, LocalDate.now(),
            ).format(dateFmt),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    Spacer(Modifier.height(16.dp))
    RosePillButton("Begin") {
        onSetDue(PregnancyMath.dueDateFromWeeksPregnant(weeks.toInt().coerceIn(1, 42), 0, LocalDate.now()))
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
            Text("☾", color = Brand.Apricot, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(12.dp))
            when (step) {
                0 -> {
                    Text("Before anything changes", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(10.dp))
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
                    Spacer(Modifier.height(10.dp))
                    EndingChoice("My pregnancy has ended") {
                        ending = PregnancyEnding.ENDED; step = 1
                    }
                    Spacer(Modifier.height(10.dp))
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
                            Text("Welcome, little one", style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Congratulations. Your pregnancy letters and notes " +
                                    "are kept as a keepsake, and the week-by-week " +
                                    "countdown will quietly stop. Rest and recovery " +
                                    "come first — Selvane will be here when your " +
                                    "cycle returns, whenever that is.",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        PregnancyEnding.ENDED -> {
                            Text("I'm so sorry", style = MaterialTheme.typography.headlineMedium)
                            Spacer(Modifier.height(10.dp))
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
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "That's fine. Your due date and pregnancy data stay " +
                                    "exactly as they are, and you can come back to " +
                                    "Pregnancy mode anytime.",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    RosePillButton("Continue") { step = 2 }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        TextButton(onClick = { step = 0 }) { Text("Back") }
                    }
                }
                else -> {
                    Text("What would feel right now?", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "You can change this anytime. Nothing is deleted either way.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(18.dp))
                    NextChoice(
                        "Track my period",
                        "Gentle cycle tracking, when it returns.",
                        selected = !rest && next == Mode.PERIOD,
                    ) { next = Mode.PERIOD; rest = false }
                    Spacer(Modifier.height(10.dp))
                    if (ending != PregnancyEnding.ARRIVED) {
                        NextChoice(
                            "Trying to conceive",
                            "Fertile windows and the two-week wait, at your pace.",
                            selected = !rest && next == Mode.TTC,
                        ) { next = Mode.TTC; rest = false }
                        Spacer(Modifier.height(10.dp))
                    }
                    NextChoice(
                        "Just rest",
                        "Period tracking with reminders off. Quiet, until you say otherwise.",
                        selected = rest,
                    ) { rest = true }
                    Spacer(Modifier.height(22.dp))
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
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun EndingChoice(label: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(50),
    ) { Text(label, style = MaterialTheme.typography.labelLarge) }
}

@Composable
private fun NextChoice(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(if (selected) Brand.PlumDeep else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) Brand.RoseGold.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(28.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(3.dp))
            Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
        }
        Box(
            Modifier.size(26.dp).clip(CircleShape)
                .background(if (selected) Brand.RoseGold else Color.Transparent)
                .border(1.5.dp, if (selected) Brand.RoseGold else Brand.MutedPlum, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(Brand.PlumInk))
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
    onDone: (mode: Mode, name: String, daysAgo: Int, weeksPregnant: Int, explore: Boolean) -> Unit,
) {
    var mode by remember { mutableStateOf(settings.mode) }
    var name by remember { mutableStateOf(settings.userName) }
    var daysAgo by remember { mutableStateOf(13f) }
    var weeks by remember { mutableStateOf(12f) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    ) {
        NightGarden(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().padding(top = 56.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MoonDots()
                Spacer(Modifier.height(18.dp))
                Text(Brand.AppName, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(34.dp))
                Text(
                    "Your cycle, kept only\nby you.",
                    style = MaterialTheme.typography.displaySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Spacer(Modifier.height(30.dp))
        TrustRow(Icons.Filled.Lock, "No account. No cloud.")
        TrustRow(Icons.Filled.Home, "Everything stays on your phone.")
        TrustRow(Icons.Filled.FavoriteBorder, "No ads, no tracking, ever.")
        Spacer(Modifier.height(30.dp))
        Text("What would you like to track?",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(14.dp))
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
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
        Card(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.padding(20.dp)) {
                if (mode == Mode.PREGNANCY) {
                    Text("I am about ${weeks.toInt()} weeks pregnant",
                        style = MaterialTheme.typography.titleMedium)
                    Slider(weeks, { weeks = it }, valueRange = 1f..42f, steps = 40)
                    Text("Your due date is estimated from this — change it anytime in Profile.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("Last period started ${daysAgo.toInt()} days ago",
                        style = MaterialTheme.typography.titleMedium)
                    Slider(daysAgo, { daysAgo = it }, valueRange = 0f..40f, steps = 39)
                    Text("Predictions sharpen as you log each cycle. If it was " +
                        "longer ago than that, log the real start from Home afterwards — " +
                        "Selvane will show it as late rather than guess.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Spacer(Modifier.height(26.dp))
        RosePillButton("Get started") { onDone(mode, name.trim(), daysAgo.toInt(), weeks.toInt(), false) }
        Spacer(Modifier.height(14.dp))
        Text(
            "Works fully offline. You can change this anytime.",
            Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = { onDone(mode, name.trim(), daysAgo.toInt(), weeks.toInt(), true) }) {
                Text("Explore with sample data", color = Brand.RoseSoft)
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun TrustRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        Modifier.padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(icon, contentDescription = null, tint = Brand.RoseGold, modifier = Modifier.size(26.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ModeCard(title: String, sub: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(if (selected) Brand.PlumDeep else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) Brand.RoseGold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 26.dp, vertical = 20.dp),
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
                .border(1.5.dp, if (selected) Brand.RoseGold else Brand.MutedPlum, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(11.dp).clip(CircleShape).background(Brand.PlumInk))
        }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(20.dp)) {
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
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(22.dp)) { content() }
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

@Composable
fun CycleRing(progress: Float, centerTop: String, centerBottom: String) {
    val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val inset = 12.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(track, -90f, 360f, false, topLeft, arcSize, style = Stroke(2.dp.toPx()))
            drawArc(
                Brand.RoseGold, -90f, 360f * progress.coerceIn(0f, 1f), false,
                topLeft, arcSize, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round),
            )
            val angle = Math.toRadians(-90.0 + progress.coerceIn(0f, 1f) * 360.0)
            val radius = arcSize.width / 2
            val pos = Offset(
                size.width / 2 + (radius * kotlin.math.cos(angle)).toFloat(),
                size.height / 2 + (radius * kotlin.math.sin(angle)).toFloat(),
            )
            drawCircle(Brand.Apricot.copy(alpha = 0.25f), radius = 13.dp.toPx(), center = pos)
            drawCircle(Brand.Apricot, radius = 6.dp.toPx(), center = pos)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerTop, style = MaterialTheme.typography.headlineLarge)
            Text(centerBottom, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Calendar — parity with selvane-calendar.png, with Wave 1 honesty:
 * logged period days are filled rose; predicted (unconfirmed) period days
 * are hollow dashed, so a forecast never looks like a fact. The selected-day
 * card shows the prediction range and late state, and My cycles explains
 * the basis (including cycles set aside by smart-calculate).
 */
@Composable
private fun CalendarScreen(
    settings: Settings,
    prediction: CyclePrediction,
    lastStart: LocalDate,
    cycleLength: Int,
    cycles: List<PeriodCycleEntity>,
    symptomsByDay: Map<LocalDate, String>,
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    onLogDay: (LocalDate, String?) -> Unit,
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val today = LocalDate.now()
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
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(26.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Calendar", style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.weight(1f))
                Box(Modifier.size(9.dp).clip(CircleShape).background(Brand.RoseGold))
                Spacer(Modifier.size(8.dp))
                Text("Offline Private", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MonthArrow("‹", "Previous month") { month = month.minusMonths(1) }
                Text(
                    month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                )
                MonthArrow("›", "Next month") { month = month.plusMonths(1) }
            }
            Spacer(Modifier.height(18.dp))
            PlumCard {
                Row(Modifier.fillMaxWidth()) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(12.dp))
                val first = month.atDay(1)
                val lead = first.dayOfWeek.value - 1 // Monday-first, real maths
                val days = month.lengthOfMonth()
                val rows = (lead + days + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in 0 until rows) {
                        Row(Modifier.fillMaxWidth()) {
                            for (c in 0 until 7) {
                                val dayNum = r * 7 + c - lead + 1
                                Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                    if (dayNum in 1..days) {
                                        val date = month.atDay(dayNum)
                                        val phase = CycleMath.classifyDay(
                                            date, lastStart, cycleLength,
                                            settings.periodLength, settings.lutealLength,
                                        )
                                        DayCell(
                                            dayNum = dayNum,
                                            phase = phase,
                                            isActualPeriod = date in actualPeriodDays,
                                            isToday = date == today,
                                            isSelected = date == selected,
                                            hasSymptoms = !symptomsByDay[date].isNullOrBlank(),
                                        ) { selected = date }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LegendItem { Box(Modifier.size(14.dp).clip(CircleShape).background(Brand.RoseGold)) }
                    Text("Logged", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LegendItem {
                        Canvas(Modifier.size(16.dp)) {
                            drawCircle(Brand.RoseGold, style = Stroke(1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
                        }
                    }
                    Text("Expected", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LegendItem {
                        Canvas(Modifier.size(16.dp)) {
                            drawCircle(Brand.Violet, style = Stroke(1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
                        }
                    }
                    Text("Fertile", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LegendItem {
                        Box(Modifier.size(16.dp).clip(CircleShape)
                            .border(2.dp, Brand.Apricot, CircleShape))
                    }
                    Text("Today", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(18.dp))
            val selPhase = CycleMath.classifyDay(
                selected, lastStart, cycleLength, settings.periodLength, settings.lutealLength)
            val selCycleDay = if (cycleStarts.isNotEmpty())
                (ChronoUnit.DAYS.between(lastStart, selected).toInt() + 1).takeIf { it in 1..90 }
            else null
            PlumCard {
                Text(
                    buildString {
                        append(selected.format(DateTimeFormatter.ofPattern("EEEE d MMMM")))
                        if (selCycleDay != null) append(" – Day $selCycleDay")
                        if (selected in actualPeriodDays) append(", Period (logged)")
                        else if (selPhase != null) append(", ${phaseLabel(selPhase)} (estimated)")
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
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
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                val logged = symptomsByDay[selected]?.split(",")?.filter { it.isNotBlank() }.orEmpty()
                Spacer(Modifier.height(16.dp))
                if (logged.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        logged.forEach { s -> SmallChip(s) { onLogDay(selected, null) } }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SmallChip("☺  Mood") { onLogDay(selected, "Mood") }
                        SmallChip("☾  Sleep") { onLogDay(selected, "Sleep") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Nothing logged for this day yet — tap Log symptoms to add how it felt.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(18.dp))
            RosePillButton("Log symptoms") { onLogDay(selected, null) }
            Spacer(Modifier.height(18.dp))
            if (cycleStarts.isEmpty()) {
                EmptyState(
                    "No cycles logged yet",
                    "When your period starts, log it from Home and your moonphase calendar begins here.",
                )
            } else {
                PlumCard {
                    Text("My cycles", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(10.dp))
                    val lengths = cycleStarts.zipWithNext { a, b ->
                        ChronoUnit.DAYS.between(a, b).toInt()
                    }
                    cycleStarts.asReversed().take(8).forEach { start ->
                        val idx = cycleStarts.indexOf(start)
                        val len = lengths.getOrNull(idx)
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.RoseGold))
                            Spacer(Modifier.size(12.dp))
                            Text(
                                "Started ${start.format(dateFmt)}" +
                                    (len?.let { " · $it-day cycle" } ?: " · current cycle"),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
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
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun MonthArrow(glyph: String, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, fontSize = 24.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LegendItem(content: @Composable () -> Unit) {
    Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun SmallChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(Brand.PlumDeep)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DayCell(
    dayNum: Int,
    phase: CyclePhase?,
    isActualPeriod: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    hasSymptoms: Boolean,
    onClick: () -> Unit,
) {
    val predictedPeriod = phase == CyclePhase.PERIOD && !isActualPeriod
    Box(Modifier.size(44.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        when {
            isActualPeriod -> Box(
                Modifier.size(42.dp).clip(CircleShape).background(Brand.RoseGold)
            )
            predictedPeriod -> Canvas(Modifier.size(42.dp)) {
                // Hollow dashed = forecast, never confused with a logged fact.
                drawCircle(
                    Brand.RoseGold.copy(alpha = 0.85f),
                    style = Stroke(1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))),
                )
            }
            phase == CyclePhase.OVULATION -> {
                Canvas(Modifier.size(42.dp)) {
                    drawCircle(Brand.Violet, style = Stroke(1.8.dp.toPx()))
                }
                Text("✦", color = Brand.Apricot, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.TopEnd))
            }
            phase == CyclePhase.FERTILE -> Canvas(Modifier.size(42.dp)) {
                drawCircle(
                    Brand.Violet.copy(alpha = 0.85f),
                    style = Stroke(1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f))),
                )
            }
        }
        if (isToday) {
            Box(Modifier.size(42.dp).clip(CircleShape)
                .border(2.dp, Brand.Apricot, CircleShape))
        } else if (isSelected && !isActualPeriod) {
            Box(Modifier.size(42.dp).clip(CircleShape)
                .border(1.5.dp, Brand.Apricot.copy(alpha = 0.8f), CircleShape))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                dayNum.toString(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isToday || isActualPeriod) FontWeight.Bold else FontWeight.Normal,
                color = if (isActualPeriod) Brand.PlumInk
                else MaterialTheme.colorScheme.onSurface,
            )
            if (hasSymptoms) {
                Box(Modifier.size(5.dp).clip(CircleShape)
                    .background(if (isActualPeriod) Brand.PlumInk else Brand.RoseSoft))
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
    val categories = listOf("All") + Content.symptomCatalog.keys.toList() + "Sleep"
    val visible: List<Pair<String, String>> = if (category == "Sleep") emptyList()
    else Content.symptomCatalog
        .filterKeys { category == "All" || it == category }
        .flatMap { (cat, symptoms) -> symptoms.map { cat to it } }
        .filter { it.second.contains(query, ignoreCase = true) }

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
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 22.dp)) {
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
                                Text("‹ Yesterday")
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
                            if (saved) "Saved ✓ · only on this phone"
                            else "Changes save as you go · only on this phone",
                            color = Brand.Apricot,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Box(
                        Modifier.size(46.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close",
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
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            "Same as yesterday (${yesterdaySymptoms.take(3).joinToString(", ")}" +
                                if (yesterdaySymptoms.size > 3) "…)" else ")",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                }

                // Frequent-first: her own most-logged, before any catalogue.
                if (frequent.isNotEmpty() && category != "Sleep") {
                    Text("Often for you", color = Brand.Apricot,
                        style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        frequent.forEach { symptom ->
                            FilterChip(
                                selected = symptom in selected,
                                onClick = { toggle(symptom) },
                                label = { Text(symptom) },
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    categories.forEach { c ->
                        val sel = category == c
                        Box(
                            Modifier.clip(RoundedCornerShape(50))
                                .background(if (sel) Brand.RoseGold else MaterialTheme.colorScheme.surface)
                                .clickable { category = c }
                                .padding(horizontal = 22.dp, vertical = 13.dp),
                        ) {
                            Text(c, style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = if (sel) Brand.PlumInk else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (category != "Sleep") {
                    SearchPill(query, { query = it }, "Search symptoms")
                    Spacer(Modifier.height(16.dp))
                }
            }
            if (category != "Sleep" && visible.isEmpty()) {
                item {
                    EmptyState(
                        "No symptoms match “$query”",
                        "Try a shorter search, or pick a category above. Everything you log stays on this phone.",
                    )
                    Spacer(Modifier.height(16.dp))
                }
            } else if (category != "Sleep") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        visible.chunked(2).forEach { rowItems ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                rowItems.forEach { (cat, symptom) ->
                                    SymptomPill(
                                        glyph = symptomGlyph(cat, symptom),
                                        label = symptom,
                                        selected = symptom in selected,
                                        modifier = Modifier.weight(1f),
                                    ) { toggle(symptom) }
                                }
                                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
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
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    note, { note = it },
                    label = { Text("Note (optional)") },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(20.dp))
                RosePillButton("Done", onClick = onDismiss)
                Spacer(Modifier.height(14.dp))
                Text(
                    "Everything above is already saved, only on this phone.",
                    Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(30.dp))
            }
        }
    }
}

@Composable
private fun UnsetRow(label: String, sub: String, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(3.dp))
            Text(sub, style = MaterialTheme.typography.bodyLarge)
        }
        OutlinedButton(onClick = onAdd, shape = RoundedCornerShape(50)) {
            Text("Add", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun SymptomPill(
    glyph: String,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier.clip(RoundedCornerShape(50))
            .background(if (selected) Brand.RoseGold else MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(glyph, style = MaterialTheme.typography.bodyLarge,
            color = if (selected) Brand.PlumInk else Brand.RoseGold)
        Text(
            label, style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium, maxLines = 1,
            color = if (selected) Brand.PlumInk else MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun symptomGlyph(category: String, symptom: String): String = when {
    symptom == "Calm" -> "❀"
    symptom == "Good energy" -> "⚡"
    symptom == "Tender breasts" -> "♡"
    symptom.contains("cramps", true) || symptom == "Cramps" -> "≋"
    symptom == "Headache" -> "◎"
    symptom == "Bloating" -> "≈"
    symptom.contains("discharge", true) || symptom in listOf("Creamy", "Egg-white", "Watery", "Spotting", "None") -> "◐"
    symptom == "Back pain" -> "†"
    symptom == "Acne" -> "◍"
    symptom == "Cravings" -> "♛"
    category == "Mood" -> "☺"
    category == "Body" -> "✿"
    category == "Discharge" -> "◐"
    category == "Digestion" -> "≋"
    category == "Activity" -> "➶"
    category == "Intimacy" -> "♡"
    else -> "✦"
}
