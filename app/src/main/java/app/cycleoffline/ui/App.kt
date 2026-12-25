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
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cycleoffline.data.Content
import app.cycleoffline.data.PinStore
import app.cycleoffline.data.Repository
import app.cycleoffline.health.CycleMath
import app.cycleoffline.health.CyclePhase
import app.cycleoffline.health.CyclePrediction
import app.cycleoffline.health.PregnancyMath
import app.cycleoffline.reminders.ReminderPlan
import app.cycleoffline.reminders.ReminderScheduler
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
)

val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
val shortFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(repo: Repository, pinStore: PinStore, settings: Settings, onSettings: (Settings) -> Unit) {
    val scope = rememberCoroutineScope()
    val cycles by repo.cycles.collectAsState(initial = emptyList())
    val symptomLogs by repo.symptoms.collectAsState(initial = emptyList())
    val weights by repo.weights.collectAsState(initial = emptyList())
    var tab by remember { mutableStateOf(0) }
    var showWellbeing by remember { mutableStateOf(false) }
    var logDate by remember { mutableStateOf<LocalDate?>(null) }
    val today = LocalDate.now()

    val lastStart = cycles.maxByOrNull { it.startEpochDay }
        ?.let { LocalDate.ofEpochDay(it.startEpochDay) } ?: today.minusDays(13)
    val historyLengths = cycles.mapNotNull { it.cycleLengthDays }
    val effectiveCycle = if (settings.smartCalculate && historyLengths.isNotEmpty())
        CycleMath.smartCycleLength(historyLengths, settings.cycleLength) else settings.cycleLength
    val prediction = CycleMath.predict(lastStart, effectiveCycle, settings.periodLength, settings.lutealLength, today)
    val context = LocalContext.current
    LaunchedEffect(settings, prediction) {
        ReminderPlan.save(
            context, settings.remindPeriod, settings.remindFertile, settings.remindDaily,
            settings.reminderHour, prediction.nextPeriodStart.toEpochDay(),
            prediction.fertileStart.toEpochDay(), effectiveCycle,
        )
        ReminderScheduler.rescheduleAll(context)
    }
    val dueDate = settings.dueEpochDay?.let { LocalDate.ofEpochDay(it) }
        ?: PregnancyMath.dueDateFromWeeksPregnant(24, 3, today)
    val gestational = PregnancyMath.gestationalAge(dueDate, today)

    if (!settings.onboarded) {
        Onboarding(settings) { mode, name, daysAgo, weeksPregnant, explore ->
            if (!explore && mode != Mode.PREGNANCY) {
                scope.launch { repo.logPeriodStart(today.minusDays(daysAgo.toLong()), settings.periodLength) }
            }
            onSettings(
                settings.copy(
                    mode = mode,
                    userName = name,
                    onboarded = true,
                    dueEpochDay = if (mode == Mode.PREGNANCY && !explore)
                        PregnancyMath.dueDateFromWeeksPregnant(weeksPregnant, 0, today).toEpochDay()
                    else settings.dueEpochDay,
                )
            )
        }
        return
    }

    // Wellbeing sits under Discover in the design; back returns to the tab that opened it.
    BackHandler(enabled = showWellbeing) { showWellbeing = false }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
            ) {
                listOf(
                    "Home" to Icons.Filled.Home, "Calendar" to Icons.Filled.DateRange,
                    "Discover" to Icons.Filled.Star, "Profile" to Icons.Filled.Person,
                ).forEachIndexed { i, (label, icon) ->
                    val selected = if (showWellbeing) i == 2 else tab == i
                    NavigationBarItem(
                        selected = selected,
                        onClick = { tab = i; showWellbeing = false },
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
            when {
                showWellbeing -> WellbeingScreen(
                    repo, settings,
                    onMode = { onSettings(settings.copy(mode = it)) },
                    onProfile = { showWellbeing = false; tab = 3 },
                    onBack = { showWellbeing = false },
                )
                tab == 0 -> HomeScreen(
                    settings, prediction, gestational, dueDate, repo,
                    onMode = { onSettings(settings.copy(mode = it)) },
                    onLog = { logDate = today },
                    onWellbeing = { showWellbeing = true },
                    onCalendar = { tab = 1 },
                    onProfile = { tab = 3 },
                    onPeriodStarted = {
                        scope.launch { repo.logPeriodStart(today, settings.periodLength) }
                    },
                )
                tab == 1 -> CalendarScreen(
                    settings, prediction, lastStart, effectiveCycle,
                    cycles.map { LocalDate.ofEpochDay(it.startEpochDay) },
                    symptomLogs.associate { LocalDate.ofEpochDay(it.dateEpochDay) to it.symptomsCsv },
                    onMode = { onSettings(settings.copy(mode = it)) },
                    onProfile = { tab = 3 },
                    onLogDay = { logDate = it },
                )
                tab == 2 -> DiscoverScreen(
                    repo, settings,
                    onMode = { onSettings(settings.copy(mode = it)) },
                    onProfile = { tab = 3 },
                    onWellbeing = { showWellbeing = true },
                )
                else -> ProfileScreen(repo, pinStore, settings, onSettings)
            }
        }
    }

    logDate?.let { date ->
        val existing = symptomLogs.firstOrNull { it.dateEpochDay == date.toEpochDay() }
        val latestWeight = weights.maxByOrNull { it.dateEpochDay }?.weightKg
        SymptomSheet(
            date = date,
            cycleDay = (ChronoUnit.DAYS.between(lastStart, date).toInt() + 1)
                .takeIf { it in 1..60 },
            initial = existing?.symptomsCsv?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            initialNote = existing?.note ?: "",
            initialWater = existing?.waterGlasses ?: 0,
            initialSleepHours = existing?.sleepHours ?: 7.5f,
            initialWeightKg = latestWeight ?: 62.4,
            unitsMetric = settings.unitsMetric,
            onDismiss = { logDate = null },
            onSave = { symptoms, note, water, sleepHours, weightKg ->
                scope.launch {
                    repo.saveSymptoms(date, symptoms, note.ifBlank { null }, water, sleepHours)
                    if (weightKg != null && weightKg != latestWeight) {
                        repo.saveWeight(date, weightKg,
                            if (settings.mode == Mode.PREGNANCY) gestational.weeks else null)
                    }
                }
                logDate = null
            },
        )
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
                Text(Brand.AppName, fontFamily = FontFamily.Serif, fontSize = 34.sp)
                Spacer(Modifier.height(34.dp))
                Text(
                    "Your cycle, kept only\nby you.",
                    fontFamily = FontFamily.Serif, fontSize = 42.sp, lineHeight = 50.sp,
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
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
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
                    Text("I am about ${weeks.toInt()} weeks pregnant", fontWeight = FontWeight.SemiBold)
                    Slider(weeks, { weeks = it }, valueRange = 1f..42f, steps = 40)
                    Text("Your due date is estimated from this — change it anytime in Profile.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("Last period started ${daysAgo.toInt()} days ago", fontWeight = FontWeight.SemiBold)
                    Slider(daysAgo, { daysAgo = it }, valueRange = 0f..40f, steps = 39)
                    Text("Predictions sharpen as you log each cycle.",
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
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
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
        Text(text, fontSize = 17.sp)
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
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, lineHeight = 19.sp)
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
            Text(centerTop, fontFamily = FontFamily.Serif, fontSize = 34.sp)
            Text(centerBottom, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Calendar — parity with selvane-calendar.png: header, serif title +
 * Offline Private dot, month pill, plum grid card (period filled rose,
 * fertile dashed violet, ovulation violet ring + star, today rose ring),
 * legend, selected-day card, rose Log symptoms pill, My cycles.
 * Real calendar maths (design sample weekday alignment was wrong — fixed).
 */
@Composable
private fun CalendarScreen(
    settings: Settings,
    prediction: CyclePrediction,
    lastStart: LocalDate,
    cycleLength: Int,
    cycleStarts: List<LocalDate>,
    symptomsByDay: Map<LocalDate, String>,
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    onLogDay: (LocalDate) -> Unit,
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val today = LocalDate.now()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(26.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Calendar", fontFamily = FontFamily.Serif, fontSize = 40.sp,
                    modifier = Modifier.weight(1f))
                Box(Modifier.size(9.dp).clip(CircleShape).background(Brand.RoseGold))
                Spacer(Modifier.size(8.dp))
                Text("Offline Private", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
            Spacer(Modifier.height(20.dp))
            // Month pill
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
                    fontFamily = FontFamily.Serif, fontSize = 21.sp,
                )
                MonthArrow("›", "Next month") { month = month.plusMonths(1) }
            }
            Spacer(Modifier.height(18.dp))
            PlumCard {
                Row(Modifier.fillMaxWidth()) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                        Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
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
                    Text("Period", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LegendItem {
                        Canvas(Modifier.size(16.dp)) {
                            drawCircle(Brand.Violet, style = Stroke(1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))))
                        }
                    }
                    Text("Fertile", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LegendItem {
                        Box(contentAlignment = Alignment.Center) {
                            Box(Modifier.size(16.dp).clip(CircleShape)
                                .border(1.5.dp, Brand.Violet, CircleShape))
                            Text("✦", color = Brand.Apricot, fontSize = 9.sp)
                        }
                    }
                    Text("Ovulation", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LegendItem {
                        Box(Modifier.size(16.dp).clip(CircleShape)
                            .border(2.dp, Brand.RoseGold, CircleShape))
                    }
                    Text("Today", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(18.dp))
            // Selected day card
            val selPhase = CycleMath.classifyDay(
                selected, lastStart, cycleLength, settings.periodLength, settings.lutealLength)
            val selCycleDay = (ChronoUnit.DAYS.between(lastStart, selected).toInt() + 1)
                .takeIf { it in 1..60 }
            PlumCard {
                Text(
                    buildString {
                        append(selected.format(DateTimeFormatter.ofPattern("EEEE d MMMM")))
                        if (selCycleDay != null) append(" – Day $selCycleDay")
                        if (selPhase != null) append(", ${phaseLabel(selPhase)}")
                    },
                    fontFamily = FontFamily.Serif, fontSize = 24.sp, lineHeight = 31.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Next period expected ${prediction.nextPeriodStart.format(DateTimeFormatter.ofPattern("d MMMM"))}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp,
                )
                val logged = symptomsByDay[selected]?.split(",")?.filter { it.isNotBlank() }.orEmpty()
                Spacer(Modifier.height(16.dp))
                if (logged.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        logged.forEach { s -> SmallChip(s) { onLogDay(selected) } }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SmallChip("☺  Mood") { onLogDay(selected) }
                        SmallChip("☾  Sleep") { onLogDay(selected) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Nothing logged for this day yet — tap Log symptoms to add how it felt.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(18.dp))
            RosePillButton("Log symptoms") { onLogDay(selected) }
            Spacer(Modifier.height(18.dp))
            if (cycleStarts.isEmpty()) {
                EmptyState(
                    "No cycles logged yet",
                    "When your period starts, log it from Home and your moonphase calendar begins here.",
                )
            } else {
                PlumCard {
                    Text("My cycles", fontFamily = FontFamily.Serif, fontSize = 21.sp)
                    Spacer(Modifier.height(10.dp))
                    cycleStarts.sortedDescending().take(8).forEach {
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.RoseGold))
                            Spacer(Modifier.size(12.dp))
                            Text("Started ${it.format(dateFmt)}", fontSize = 15.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Cycle length in use: $cycleLength days" +
                        if (settings.smartCalculate) " (smart-calculated from your history)" else "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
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
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DayCell(
    dayNum: Int,
    phase: CyclePhase?,
    isToday: Boolean,
    isSelected: Boolean,
    hasSymptoms: Boolean,
    onClick: () -> Unit,
) {
    Box(Modifier.size(44.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        when {
            phase == CyclePhase.PERIOD -> Box(
                Modifier.size(42.dp).clip(CircleShape).background(Brand.RoseGold)
            )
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
                .border(2.dp, Brand.RoseGold, CircleShape))
        } else if (isSelected && phase != CyclePhase.PERIOD) {
            Box(Modifier.size(42.dp).clip(CircleShape)
                .border(1.5.dp, Brand.Apricot.copy(alpha = 0.8f), CircleShape))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                dayNum.toString(),
                fontSize = 16.sp,
                fontWeight = if (isToday || phase == CyclePhase.PERIOD) FontWeight.Bold else FontWeight.Normal,
                color = if (phase == CyclePhase.PERIOD) Brand.PlumInk
                else MaterialTheme.colorScheme.onSurface,
            )
            if (hasSymptoms) {
                Box(Modifier.size(5.dp).clip(CircleShape)
                    .background(if (phase == CyclePhase.PERIOD) Brand.PlumInk else Brand.RoseSoft))
            }
        }
    }
}

/**
 * Log symptoms — parity with selvane-log-symptoms.png: sheet with drag
 * handle, serif 'Log today', close disc, raised-plum search, category
 * chips, two-column symptom pills (selected = rose fill), water / sleep /
 * weight steppers, note, rose Save today pill, privacy caption.
 * Sleep + weight persist to Room (sleepHours / weight_logs).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SymptomSheet(
    date: LocalDate,
    cycleDay: Int?,
    initial: Set<String>,
    initialNote: String,
    initialWater: Int,
    initialSleepHours: Float,
    initialWeightKg: Double,
    unitsMetric: Boolean,
    onDismiss: () -> Unit,
    onSave: (symptoms: Set<String>, note: String, water: Int, sleepHours: Float, weightKg: Double?) -> Unit,
) {
    var selected by remember(date) { mutableStateOf(initial) }
    var note by remember(date) { mutableStateOf(initialNote) }
    var water by remember(date) { mutableStateOf(initialWater) }
    var sleepMinutes by remember(date) { mutableStateOf((initialSleepHours * 60).toInt().coerceIn(0, 16 * 60)) }
    var weightKg by remember(date) { mutableStateOf(initialWeightKg) }
    var weightTouched by remember(date) { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("All") }
    val today = LocalDate.now()
    val categories = listOf("All") + Content.symptomCatalog.keys.toList()
    val visible: List<Pair<String, String>> = Content.symptomCatalog
        .filterKeys { category == "All" || it == category }
        .flatMap { (cat, symptoms) -> symptoms.map { cat to it } }
        .filter { it.second.contains(query, ignoreCase = true) }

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
                            if (date == today) "Log today" else "Log symptoms",
                            fontFamily = FontFamily.Serif, fontSize = 36.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            date.format(DateTimeFormatter.ofPattern("EEEE d MMMM")) +
                                (cycleDay?.let { " · Day $it" } ?: ""),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp,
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
                Spacer(Modifier.height(20.dp))
                SearchPill(query, { query = it }, "Search symptoms")
                Spacer(Modifier.height(16.dp))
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
                            Text(c, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                color = if (sel) Brand.PlumInk else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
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
                                        glyph = symptomGlyph(cat, symptom),
                                        label = symptom,
                                        selected = symptom in selected,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        selected = if (symptom in selected) selected - symptom else selected + symptom
                                    }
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
                    onMinus = { if (water > 0) water-- },
                    onPlus = { if (water < 16) water++ },
                    minusEnabled = water > 0, plusEnabled = water < 16,
                )
                Spacer(Modifier.height(12.dp))
                StepperRow(
                    label = "Sleep",
                    valueText = "${sleepMinutes / 60} h ${sleepMinutes % 60} m",
                    onMinus = { sleepMinutes = (sleepMinutes - 10).coerceAtLeast(0) },
                    onPlus = { sleepMinutes = (sleepMinutes + 10).coerceAtMost(16 * 60) },
                    minusEnabled = sleepMinutes > 0, plusEnabled = sleepMinutes < 16 * 60,
                )
                Spacer(Modifier.height(12.dp))
                StepperRow(
                    label = "Weight",
                    valueText = if (unitsMetric) "%.1f kg".format(weightKg)
                    else "%.1f lb".format(weightKg * 2.20462),
                    onMinus = { weightKg = (weightKg - 0.1).coerceAtLeast(30.0); weightTouched = true },
                    onPlus = { weightKg = (weightKg + 0.1).coerceAtMost(250.0); weightTouched = true },
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    note, { note = it },
                    label = { Text("Note (optional)") },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(20.dp))
                RosePillButton("Save today") {
                    onSave(selected, note, water, sleepMinutes / 60f,
                        if (weightTouched) weightKg else null)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "Saved only on this phone.",
                    Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                )
                Spacer(Modifier.height(30.dp))
            }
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
        Text(glyph, fontSize = 17.sp,
            color = if (selected) Brand.PlumInk else Brand.RoseGold)
        Text(
            label, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1,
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
