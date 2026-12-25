package app.cycleoffline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import app.cycleoffline.data.PinStore
import app.cycleoffline.reminders.ReminderPlan
import app.cycleoffline.reminders.ReminderScheduler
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cycleoffline.data.Content
import app.cycleoffline.data.Repository
import app.cycleoffline.health.CycleMath
import app.cycleoffline.health.CyclePhase
import app.cycleoffline.health.PregnancyMath
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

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
)

val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
val shortFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(repo: Repository, pinStore: PinStore, settings: Settings, onSettings: (Settings) -> Unit) {
    val scope = rememberCoroutineScope()
    val cycles by repo.cycles.collectAsState(initial = emptyList())
    val symptomLogs by repo.symptoms.collectAsState(initial = emptyList())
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
        Onboarding(settings, onSettings) { daysAgo ->
            scope.launch { repo.logPeriodStart(today.minusDays(daysAgo.toLong()), settings.periodLength) }
        }
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                listOf("Home" to Icons.Filled.Home, "Calendar" to Icons.Filled.DateRange,
                    "Discover" to Icons.Filled.Search, "Profile" to Icons.Filled.Person)
                    .forEachIndexed { i, (label, icon) ->
                        NavigationBarItem(
                            selected = tab == i && !showWellbeing,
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
                showWellbeing -> WellbeingScreen(repo) { showWellbeing = false }
                tab == 0 -> HomeScreen(
                    settings, prediction, gestational, dueDate, repo,
                    onMode = { onSettings(settings.copy(mode = it)) },
                    onLog = { logDate = today },
                    onWellbeing = { showWellbeing = true },
                    onCalendar = { tab = 1 },
                    onPeriodStarted = {
                        scope.launch { repo.logPeriodStart(today, settings.periodLength) }
                    },
                )
                tab == 1 -> CalendarScreen(
                    lastStart, effectiveCycle, settings, cycles.map { LocalDate.ofEpochDay(it.startEpochDay) },
                    symptomLogs.associate { LocalDate.ofEpochDay(it.dateEpochDay) to it.symptomsCsv },
                    onLogDay = { logDate = it },
                )
                tab == 2 -> DiscoverScreen(repo, settings.mode)
                else -> ProfileScreen(repo, pinStore, settings, onSettings)
            }
        }
    }

    logDate?.let { date ->
        val existing = symptomLogs.firstOrNull { it.dateEpochDay == date.toEpochDay() }
        SymptomSheet(
            date = date,
            initial = existing?.symptomsCsv?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            initialNote = existing?.note ?: "",
            initialWater = existing?.waterGlasses ?: 0,
            onDismiss = { logDate = null },
            onSave = { symptoms, note, water ->
                scope.launch { repo.saveSymptoms(date, symptoms, note.ifBlank { null }, water) }
                logDate = null
            },
        )
    }
}

@Composable
private fun Onboarding(settings: Settings, onSettings: (Settings) -> Unit, onLastPeriodDaysAgo: (Int) -> Unit) {
    var mode by remember { mutableStateOf(settings.mode) }
    var daysAgo by remember { mutableStateOf(13f) }
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("☾", color = Brand.Apricot, fontSize = 44.sp)
        Spacer(Modifier.height(10.dp))
        Text(Brand.AppName, style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text(Brand.Tagline, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text("No account. No ads. No internet permission — your data never leaves this phone.",
            style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(28.dp))
        Text("What would you like to track?", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Mode.values().forEach { m ->
            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) },
                modifier = Modifier.padding(end = 8.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text("Last period started ${daysAgo.toInt()} days ago")
        Slider(value = daysAgo, onValueChange = { daysAgo = it }, valueRange = 0f..40f, steps = 39)
        Spacer(Modifier.height(24.dp))
        Button(onClick = {
            onLastPeriodDaysAgo(daysAgo.toInt())
            onSettings(settings.copy(mode = mode, onboarded = true))
        }, modifier = Modifier.fillMaxWidth()) { Text("Start tracking") }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { onSettings(settings.copy(mode = mode, onboarded = true)) },
            modifier = Modifier.fillMaxWidth()) { Text("Explore with sample data") }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            content()
        }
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
            Text(centerTop, fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, fontSize = 34.sp)
            Text(centerBottom, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun CalendarScreen(
    lastStart: LocalDate,
    cycleLength: Int,
    settings: Settings,
    cycleStarts: List<LocalDate>,
    symptomsByDay: Map<LocalDate, String>,
    onLogDay: (LocalDate) -> Unit,
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    val today = LocalDate.now()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { month = month.minusMonths(1) }) { Text("‹") }
                Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                    style = MaterialTheme.typography.headlineMedium)
                OutlinedButton(onClick = { month = month.plusMonths(1) }) { Text("›") }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val first = month.atDay(1)
            val lead = first.dayOfWeek.value - 1
            val days = month.lengthOfMonth()
            val cells = lead + days
            val rows = (cells + 6) / 7
            Column {
                for (r in 0 until rows) {
                    Row(Modifier.fillMaxWidth()) {
                        for (c in 0 until 7) {
                            val idx = r * 7 + c
                            val dayNum = idx - lead + 1
                            Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp),
                                contentAlignment = Alignment.Center) {
                                if (dayNum in 1..days) {
                                    val date = month.atDay(dayNum)
                                    val phase = CycleMath.classifyDay(date, lastStart, cycleLength,
                                        settings.periodLength, settings.lutealLength)
                                    val bg = when (phase) {
                                        CyclePhase.PERIOD -> Brand.Period
                                        CyclePhase.OVULATION -> Brand.Apricot
                                        CyclePhase.FERTILE -> Brand.Fertile.copy(alpha = 0.35f)
                                        else -> Color.Transparent
                                    }
                                    Box(
                                        Modifier.size(38.dp).clip(CircleShape).background(bg)
                                            .clickable { selected = date },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(dayNum.toString(),
                                                fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal,
                                                color = if (phase == CyclePhase.PERIOD || phase == CyclePhase.OVULATION)
                                                    Brand.PlumInk else MaterialTheme.colorScheme.onSurface)
                                            if (symptomsByDay.containsKey(date)) {
                                                Box(Modifier.size(5.dp).clip(CircleShape).background(Brand.RoseSoft))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("● Period   ● Fertile   ● Ovulation   · dot = symptoms logged",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            SectionCard(selected.format(dateFmt)) {
                val phase = CycleMath.classifyDay(selected, lastStart, cycleLength,
                    settings.periodLength, settings.lutealLength)
                Text(phase?.let { phaseLabel(it) } ?: "No prediction marker")
                symptomsByDay[selected]?.takeIf { it.isNotBlank() }?.let {
                    Spacer(Modifier.height(6.dp)); Text("Logged: ${it.replace(",", ", ")}")
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = { onLogDay(selected) }) { Text("Log for this day") }
            }
            SectionCard("My cycles") {
                if (cycleStarts.isEmpty()) Text("No cycles logged yet.")
                cycleStarts.sortedDescending().take(8).forEach {
                    Text("• Started ${it.format(dateFmt)}")
                }
                Text("Smart cycle length in use: $cycleLength days",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SymptomSheet(
    date: LocalDate,
    initial: Set<String>,
    initialNote: String,
    initialWater: Int,
    onDismiss: () -> Unit,
    onSave: (Set<String>, String, Int) -> Unit,
) {
    var selected by remember(date) { mutableStateOf(initial) }
    var note by remember(date) { mutableStateOf(initialNote) }
    var water by remember(date) { mutableStateOf(initialWater) }
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            item {
                Text("Log — ${date.format(dateFmt)}", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(query, { query = it }, label = { Text("Search symptoms") },
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            }
            Content.symptomCatalog.forEach { (category, symptoms) ->
                val visible = symptoms.filter { it.contains(query, ignoreCase = true) }
                if (visible.isNotEmpty()) {
                    item { Text(category, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp)) }
                    item {
                        Column {
                            visible.chunked(3).forEach { rowItems ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowItems.forEach { s ->
                                        FilterChip(
                                            selected = s in selected,
                                            onClick = { selected = if (s in selected) selected - s else selected + s },
                                            label = { Text(s) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(14.dp))
                Text("Water: $water glasses")
                Slider(value = water.toFloat(), onValueChange = { water = it.toInt() },
                    valueRange = 0f..12f, steps = 11)
                OutlinedTextField(note, { note = it }, label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                Button(onClick = { onSave(selected, note, water) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Save log")
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}
