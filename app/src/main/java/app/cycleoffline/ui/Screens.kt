package app.cycleoffline.ui

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cycleoffline.data.ConsultGuide
import app.cycleoffline.data.Content
import app.cycleoffline.data.FileAmbientPlayer
import app.cycleoffline.data.RemotePackStore
import app.cycleoffline.data.RemoteSoundscape
import app.cycleoffline.data.Repository
import app.cycleoffline.data.ResourcePacks
import app.cycleoffline.data.SoundEffects
import app.cycleoffline.data.StoryGuide
import app.cycleoffline.data.WeekCards
import app.cycleoffline.health.BmiMath
import app.cycleoffline.health.GestationalAge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private fun trimesterLabel(t: Int): String = when (t) {
    1 -> "First trimester"; 2 -> "Second trimester"; else -> "Third trimester"
}

/**
 * Pregnancy Home — parity with selvane-pregnancy-home.png: greeting,
 * serif Week N, trimester · days-to-go, orbital countdown ring with
 * moon dots, size card, YOUR BABY / YOUR BODY / TODAY'S TIP cards,
 * kick + weight tool tiles, privacy note. Tools below keep every
 * existing feature (kicks, weight/BMI, to-dos, names, letters).
 * Header (avatar/wordmark/mode pill) is rendered by HomeScreen;
 * pill shows current mode — design flaw fixed there.
 */
@Composable
fun PregnancyHome(
    settings: Settings,
    gestational: GestationalAge,
    dueDate: LocalDate,
    repo: Repository,
    onProfile: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val kicks by repo.kicks.collectAsState(initial = emptyList())
    val weights by repo.weights.collectAsState(initial = emptyList())
    val todos by repo.todos.collectAsState(initial = emptyList())
    val letters by repo.letters.collectAsState(initial = emptyList())
    val favNames by repo.babyNameFavs.collectAsState(initial = emptyList())
    var kickSessionId by remember { mutableStateOf<Long?>(null) }
    var weightInput by remember { mutableStateOf("") }
    var letterTitle by remember { mutableStateOf("") }
    var letterBody by remember { mutableStateOf("") }
    var todoInput by remember { mutableStateOf("") }
    val context = LocalContext.current
    // Week card for the current week, clamped so out-of-range dates can
    // never crash or index past the 46 cards.
    val cardWeek = gestational.weeks.coerceIn(1, 46)
    val weekCard = WeekCards.forWeek(cardWeek)
    val (baby, mom, tip) = Triple(weekCard.baby, weekCard.mom, weekCard.tip)
    val oneLiner = WeekCards.oneLiner(LocalDate.now().dayOfYear)
    // Week-turning reveal: shown once when the week has advanced past the
    // last week she actually saw (persisted), dismissible, never on first run.
    val prefs = remember {
        context.getSharedPreferences("selvane_pregnancy", Context.MODE_PRIVATE)
    }
    val lastSeenWeek = remember { prefs.getInt("last_seen_week", 0) }
    var showWeekReveal by rememberSaveable {
        mutableStateOf(lastSeenWeek in 1 until cardWeek)
    }
    LaunchedEffect(cardWeek) {
        // First run or due-date change moving the week backwards: quietly
        // re-baseline instead of celebrating a week that did not turn.
        if (lastSeenWeek == 0 || cardWeek < lastSeenWeek) {
            prefs.edit().putInt("last_seen_week", cardWeek).apply()
        }
    }
    val todayKicks = kicks.filter { it.dateEpochDay == LocalDate.now().toEpochDay() }.sumOf { it.count }
    val latestWeight = weights.maxByOrNull { it.dateEpochDay }?.weightKg
    Column {
        Text(
            LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM")) +
                if (settings.userName.isNotBlank()) " · ${settings.userName}" else "",
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(8.dp))
        Text("Week ${gestational.weeks}", style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(4.dp))
        Text(
            "${trimesterLabel(gestational.trimester)} · ${gestational.daysUntilDue} days to go",
            color = Brand.RoseGold, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(12.dp))
        PregnancyRing(gestational, dueDate)
        Spacer(Modifier.height(20.dp))
        AnimatedVisibility(
            visible = showWeekReveal,
            enter = fadeIn(SelvaneMotion.spec(SelvaneMotion.GentleMs)) + expandVertically(SelvaneMotion.spec(SelvaneMotion.GentleMs)),
        ) {
            Column {
                PlumCard {
                    Eyebrow("A new week turns")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Week ${weekCard.week} — ${weekCard.title}",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(weekCard.baby, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "A few lines in a letter tonight will be a keepsake later.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    RosePillButton("Thank you") {
                        prefs.edit().putInt("last_seen_week", cardWeek).apply()
                        showWeekReveal = false
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        // Daily one-liner, rotating by day of year.
        PlumCard {
            Eyebrow("For today")
            Spacer(Modifier.height(12.dp))
            Text(
                "“$oneLiner”",                style = MaterialTheme.typography.titleLarge,
            )
        }
        Spacer(Modifier.height(16.dp))
        // Size card
        PlumCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        weekCard.sizeComparison.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${weekCard.title} · due ${dueDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy"))}",
                        color = Brand.RoseGold, style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Box(
                    Modifier.size(64.dp).clip(CircleShape)
                        .background(Brand.PlumDeep)
                        .border(1.dp, Brand.RoseGold.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(SelvaneIcons.Moon, contentDescription = null, tint = Brand.Apricot, modifier = Modifier.size(28.dp)) }
            }
        }
        Spacer(Modifier.height(16.dp))
        EyebrowCard("Your baby", baby)
        Spacer(Modifier.height(16.dp))
        EyebrowCard("Your body", mom)
        Spacer(Modifier.height(16.dp))
        EyebrowCard("Today's tip", tip)
        val weekRefs = remember(cardWeek) { ResourcePacks.weekReferences(context)[cardWeek].orEmpty() }
        var refsExpanded by rememberSaveable(cardWeek) { mutableStateOf(false) }
        if (weekRefs.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            PlumCard(Modifier.clickable { refsExpanded = !refsExpanded }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("Clinical references (${weekRefs.size})")
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (refsExpanded) "Hide" else "Show",
                        color = Brand.RoseSoft,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.Medium,
                    )
                }
                if (refsExpanded) {
                    Spacer(Modifier.height(8.dp))
                    weekRefs.forEach { ref ->
                        Text(
                            "• ${ref.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        // Partner share card: plain-text summary via the system share sheet,
        // only when she taps. No weight, kicks or other health data included.
        PlumCard {
            Eyebrow("Share this week")
            Spacer(Modifier.height(12.dp))
            Text(
                "Send a partner or someone close a short week-${weekCard.week} note. " +
                    "Only the text below is shared, and only when you tap.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                WeekCards.partnerShareText(
                    weekCard, gestational.daysUntilDue,
                    dueDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy")),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            RosePillButton("Share with partner") {
                sharePlainText(
                    context,
                    "Week ${weekCard.week} — ${weekCard.title}",
                    WeekCards.partnerShareText(
                        weekCard, gestational.daysUntilDue,
                        dueDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy")),
                    ),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ToolCard(
                icon = SelvaneIcons.HeartOutline, title = "Kick counter",
                sub = if (todayKicks > 0) "$todayKicks kicks today" else "Start session",
                modifier = Modifier.weight(1f),
            ) {
                scope.launch {
                    val id = kickSessionId ?: repo.startKickSession(LocalDate.now()).also { kickSessionId = it }
                    repo.incrementKick(id)
                }
            }
            ToolCard(
                icon = SelvaneIcons.Chart, title = "Weight tracker",
                sub = latestWeight?.let {
                    if (settings.unitsMetric) "%.1f kg".format(it) else "%.1f lb".format(it * 2.20462)
                } ?: "Log your weight",
                modifier = Modifier.weight(1f),
            ) { onProfile() }
        }
        Spacer(Modifier.height(20.dp))
        PrivacyNote()
        Spacer(Modifier.height(8.dp))

        SectionCard("Kick counter") {
            Text("$todayKicks kicks today", style = MaterialTheme.typography.bodyLarge.tabular())
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = {
                    scope.launch {
                        val id = kickSessionId ?: repo.startKickSession(LocalDate.now()).also { kickSessionId = it }
                        repo.incrementKick(id)
                    }
                }) { Text("Count a kick") }
                OutlinedButton(onClick = { kickSessionId = null }) { Text("End session") }
            }
        }
        SectionCard("Weight tracker") {
            val bmi = BmiMath.bmi(settings.prePregnancyWeightKg, settings.heightCm)
            val band = BmiMath.expectedGainBandAtWeekKg(bmi, gestational.weeks)
            Text("Healthy gain by week ${gestational.weeks}: ${"%.1f".format(band.start)}–${"%.1f".format(band.endInclusive)} kg (BMI ${"%.1f".format(bmi)})", style = MaterialTheme.typography.bodyLarge.tabular())
            if (weights.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("No weight logged yet — your first entry starts the curve.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
            weights.takeLast(5).forEach {
                Text("• ${LocalDate.ofEpochDay(it.dateEpochDay).format(shortFmt)} — ${it.weightKg} kg",
                    style = MaterialTheme.typography.bodyMedium.tabular())
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(weightInput, { weightInput = it }, label = { Text("Weight (kg)") },
                    modifier = Modifier.weight(1f))
                Button(onClick = {
                    weightInput.toDoubleOrNull()?.let { kg ->
                        scope.launch { repo.saveWeight(LocalDate.now(), kg, gestational.weeks) }
                        weightInput = ""
                    }
                }) { Text("Log") }
            }
        }
        var todoCategory by rememberSaveable { mutableStateOf("All") }
        val todoCategories = remember(todos) {
            listOf("All") + todos.map { it.category }.distinct()
        }
        val filteredTodos = remember(todos, todoCategory) {
            if (todoCategory == "All") todos else todos.filter { it.category == todoCategory }
        }
        val doneTodosCount = remember(todos) { todos.count { it.done } }
        SectionCard("To-do list") {
            if (todos.isEmpty()) {
                Text("All clear. Add anything you want to remember below.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(
                    "$doneTodosCount of ${todos.size} completed",
                    color = Brand.RoseGold,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    todoCategories.forEach { cat ->
                        SelvaneChip(cat, selected = todoCategory == cat) { todoCategory = cat }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            filteredTodos.forEach { todo ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(todo.done, { checked ->
                        scope.launch { repo.setTodoDone(todo.id, checked) }
                        if (checked) SoundEffects.playSmallSuccess(context)
                    })
                    Column {
                        Text(todo.title)
                        Text(todo.category, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(todoInput, { todoInput = it }, label = { Text("Add your own") },
                    modifier = Modifier.weight(1f))
                Button(onClick = {
                    if (todoInput.isNotBlank()) { scope.launch { repo.addTodo(todoInput.trim()) }; todoInput = "" }
                }) { Text("Add") }
            }
        }
        SectionCard("Baby names") {
            Text("Tap the heart to keep a favourite. Original starter list — expand offline anytime.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Content.babyNames.forEach { name ->
                val fav = favNames.any { it.name == name.name }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(name.name, style = MaterialTheme.typography.titleMedium)
                        Text("${name.origin} · ${name.meaning}", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { scope.launch { repo.toggleBabyName(name.name, name.origin, !fav) } }) {
                        Icon(
                            if (fav) SelvaneIcons.Heart else SelvaneIcons.HeartOutline,
                            contentDescription = if (fav) "Remove favourite" else "Keep as favourite",
                            tint = Brand.RoseGold, modifier = Modifier.size(SelvaneIcons.IconSize),
                        )
                    }
                }
            }
        }
        SectionCard("Letters to my baby") {
            if (letters.isEmpty()) {
                Text("No letters yet. A few lines tonight become a keepsake later.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
            }
            letters.forEach { letter ->
                Text(letter.title, style = MaterialTheme.typography.titleMedium)
                Text(letter.body, style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = { scope.launch { repo.deleteLetter(letter.id) } }) { Text("Delete") }
            }
            if (letters.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Keepsake export: all your letters as one formatted text, " +
                        "shared or saved wherever you choose. Nothing leaves the phone until you tap.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = {
                    val keepsake = WeekCards.lettersKeepsakeText(
                        letters.sortedBy { it.createdEpochDay }.map { letter ->
                            Triple(
                                letter.title, letter.body,
                                LocalDate.ofEpochDay(letter.createdEpochDay)
                                    .format(DateTimeFormatter.ofPattern("d MMMM yyyy")),
                            )
                        }
                    )
                    if (keepsake.isNotBlank()) {
                        sharePlainText(context, "Letters to my baby", keepsake)
                    }
                }) { Text("Share letters keepsake") }
                Spacer(Modifier.height(8.dp))
            }
            OutlinedTextField(letterTitle, { letterTitle = it }, label = { Text("Title") },
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(letterBody, { letterBody = it }, label = { Text("Dear baby…") },
                modifier = Modifier.fillMaxWidth(), minLines = 3)
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                if (letterBody.isNotBlank()) {
                    scope.launch { repo.addLetter(letterTitle.ifBlank { "A letter" }, letterBody) }
                    letterTitle = ""; letterBody = ""
                }
            }) { Text("Save letter") }
        }
    }
}

/**
 * User-initiated plain-text share via the Android share sheet. Wrapped so a
 * device with no suitable app (or a dismissed sheet) can never crash us.
 */
private fun sharePlainText(context: Context, subject: String, body: String) {
    try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(send, subject))
    } catch (e: Exception) {
        // No app can handle the share, or the sheet was unavailable.
        // Sharing is optional; failing quietly beats crashing.
    }
}

/** Entry card for the offline consult guide (Discover + Wellbeing). */
@Composable
private fun ConsultEntryCard(onOpen: () -> Unit) {
    PlumCard(Modifier.clickable(onClick = onOpen)) {
        Eyebrow("Written answers, kept offline")
        Spacer(Modifier.height(12.dp))
        Text(
            "Questions at 2am, answered calmly",
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "${ConsultGuide.all.size} written answers across period, conceiving, " +
                "pregnancy and wellbeing — searchable, offline, no paywall. " +
                "General information only, not a clinician.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            "Open guide", color = Brand.RoseGold,
            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun EyebrowCard(eyebrow: String, body: String) {
    PlumCard {
        Eyebrow(eyebrow)
        Spacer(Modifier.height(12.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun ToolCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier.clickable(onClick = onClick),
        shape = Radius.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.fillMaxHeight().padding(Space.Card)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
                Icon(icon, contentDescription = null, tint = Brand.RoseSoft, modifier = Modifier.size(SelvaneIcons.IconSize))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(4.dp))
            Text(sub, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Orbital pregnancy countdown ring: rose progress arc, moon dots, serif centre. */
@Composable
private fun PregnancyRing(gestational: GestationalAge, dueDate: LocalDate) {
    val progress = (gestational.totalDays / 280f).coerceIn(0f, 1f)
    val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(272.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val inset = 16.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                drawArc(track, -90f, 360f, false, topLeft, arcSize, style = Stroke(1.4.dp.toPx()))
                drawArc(
                    Brand.RoseGold, -90f, 360f * progress, false,
                    topLeft, arcSize, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                )
                val center = Offset(size.width / 2, size.height / 2)
                val radius = arcSize.width / 2
                for (i in 0 until 8) {
                    val a = Math.toRadians(-90.0 + i * 45.0)
                    drawCircle(
                        Brand.MutedPlum.copy(alpha = 0.6f), radius = 4.dp.toPx(),
                        center = Offset(center.x + (radius * cos(a)).toFloat(),
                            center.y + (radius * sin(a)).toFloat()),
                    )
                }
                val a = Math.toRadians(-90.0 + progress * 360.0)
                val pos = Offset(center.x + (radius * cos(a)).toFloat(),
                    center.y + (radius * sin(a)).toFloat())
                drawCircle(Brand.RoseGold, radius = 8.dp.toPx(), center = pos)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${gestational.weeks} weeks + ${gestational.days} days",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Due ${dueDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy"))}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

/**
 * Discover — parity with selvane-discover.png: header, serif title,
 * 'Guides that work offline', raised-plum search (white-field flaw fixed),
 * scrollable category chips, featured night-garden card with bookmark,
 * editorial article rows with arrows, saved section, empty state.
 */
@Composable
fun DiscoverScreen(
    repo: Repository,
    settings: Settings,
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    onWellbeing: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val states by repo.articleState.collectAsState(initial = emptyList())
    val savedStories by repo.savedStories.collectAsState(initial = emptyList())
    val allStories = remember { ResourcePacks.stories(context) }
    var category by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf<String?>(null) }
    var openStory by remember { mutableStateOf<StoryGuide?>(null) }
    var showConsult by rememberSaveable { mutableStateOf(false) }

    val savedStoryIds = remember(savedStories) { savedStories.map { it.storyId }.toSet() }
    val categories = remember(allStories) {
        (listOf("All", "Saved") +
            Content.articles.map { it.category } +
            allStories.map { it.category }).distinct()
    }
    val visible = Content.articles.filter { article ->
        val inCategory = when (category) {
            "All" -> settings.mode.key in article.modes
            "Saved" -> states.any { it.articleId == article.id && it.saved }
            else -> article.category.equals(category, ignoreCase = true)
        }
        inCategory && (query.isBlank() ||
            article.title.contains(query, true) || article.category.contains(query, true))
    }
    val visibleStories = remember(allStories, category, query, settings.mode, savedStoryIds) {
        allStories.filter { story ->
            val inCategory = when (category) {
                "All" -> settings.mode.key in story.modes
                "Saved" -> story.id in savedStoryIds
                else -> story.category.equals(category, ignoreCase = true)
            }
            inCategory && (query.isBlank() ||
                story.title.contains(query, true) ||
                story.category.contains(query, true) ||
                story.slides.any { it.text.contains(query, true) })
        }
    }
    val featured = visible.firstOrNull()
    val rest = visible.drop(1)

    val activeStory = openStory
    if (activeStory != null) {
        StoryReaderScreen(
            story = activeStory,
            saved = activeStory.id in savedStoryIds,
            onToggleSave = {
                scope.launch { repo.toggleStorySaved(activeStory.id, activeStory.id !in savedStoryIds) }
            },
            onBack = { openStory = null },
        )
        return
    }

    if (showConsult) {
        ConsultScreen(
            initialTopic = ConsultGuide.topicForMode(settings.mode.key),
            onBack = { showConsult = false },
        )
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(24.dp))
            Text("Discover", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text("Guides and ${allStories.size} quick stories, kept on this phone",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(20.dp))
            SearchPill(query, { query = it }, "Search guides & stories")
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                categories.forEach { c ->
                    SelvaneChip(c, selected = category == c) { category = c }
                }
            }
            Spacer(Modifier.height(20.dp))
            ConsultEntryCard { showConsult = true }
            Spacer(Modifier.height(20.dp))
        }
        if (visibleStories.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Eyebrow("Quick stories · ${visibleStories.size}")
                    Spacer(Modifier.weight(1f))
                    Text(
                        "Tap to read",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    visibleStories.take(24).forEach { story ->
                        val isSaved = story.id in savedStoryIds
                        Card(
                            Modifier.width(236.dp).clickable { openStory = story },
                            shape = Radius.Panel,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        ) {
                            Column(Modifier.padding(Space.Card)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        story.category,
                                        color = Brand.RoseGold,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                    )
                                    if (isSaved) {
                                        Icon(
                                            SelvaneIcons.Heart,
                                            contentDescription = "Saved",
                                            tint = Brand.RoseGold,
                                            modifier = Modifier.size(SelvaneIcons.IconSize),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    story.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 3,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    story.slides.first().text,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                )
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    "${story.slides.size} card" +
                                        (if (story.slides.size == 1) "" else "s") +
                                        " · ${story.minutes} min",
                                    color = Brand.Apricot,
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        if (featured == null && visibleStories.isEmpty()) {
            item {
                EmptyState(
                    if (category == "Saved") "Nothing saved yet" else "No guides found",
                    if (category == "Saved")
                        "Tap the heart on any guide or story and it will wait for you here, offline."
                    else "Try another search or category — every guide here is bundled in the app.",
                )
                Spacer(Modifier.height(16.dp))
            }
        } else if (featured != null) {
            item {
                val state = states.firstOrNull { it.articleId == featured.id }
                Card(
                    Modifier.fillMaxWidth().clickable {
                        val opening = expanded != featured.id
                        expanded = if (opening) featured.id else null
                        if (opening) scope.launch {
                            repo.setArticleState(featured.id, state?.saved == true, true)
                        }
                    },
                    shape = Radius.Card,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Box {
                        NightGardenArt(Modifier.fillMaxWidth().height(120.dp))
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(16.dp)
                                .size(48.dp).clip(CircleShape)
                                .background(Brand.PlumInk.copy(alpha = 0.55f))
                                .clickable {
                                    scope.launch {
                                        repo.setArticleState(featured.id, !(state?.saved == true), state?.read == true)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (state?.saved == true) SelvaneIcons.Heart else SelvaneIcons.HeartOutline,
                                contentDescription = if (state?.saved == true) "Saved" else "Save guide",
                                tint = Brand.RoseGold, modifier = Modifier.size(SelvaneIcons.IconSize),
                            )
                        }
                    }
                    Column(Modifier.padding(Space.Card)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.RoseGold))
                            Spacer(Modifier.size(12.dp))
                            Eyebrow(featured.category)
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(featured.title, style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "${featured.minutes} minutes" +
                                if (state?.read == true) " · read" else "",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                        )
                        if (expanded == featured.id) {
                            Spacer(Modifier.height(16.dp))
                            Text(featured.body, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            items(rest) { article ->
                val state = states.firstOrNull { it.articleId == article.id }
                Column(
                    Modifier.fillMaxWidth().clickable {
                        val opening = expanded != article.id
                        expanded = if (opening) article.id else null
                        if (opening) scope.launch {
                            repo.setArticleState(article.id, state?.saved == true, true)
                        }
                    }.padding(vertical = 20.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(article.title, style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "${article.category} · ${article.minutes} min" +
                                    if (state?.saved == true) " · Saved" else "" +
                                    if (state?.read == true) " · Read" else "",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Icon(SelvaneIcons.ArrowForward, contentDescription = "Read",
                            tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(SelvaneIcons.IconSize))
                    }
                    if (expanded == article.id) {
                        Spacer(Modifier.height(12.dp))
                        Text(article.body, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = {
                            scope.launch {
                                repo.setArticleState(article.id, !(state?.saved == true), state?.read == true)
                            }
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
                                Icon(
                                    if (state?.saved == true) SelvaneIcons.Heart else SelvaneIcons.HeartOutline,
                                    contentDescription = null, tint = Brand.RoseGold,
                                    modifier = Modifier.size(SelvaneIcons.IconSize),
                                )
                                Text(if (state?.saved == true) "Saved" else "Save for later", color = Brand.RoseGold)
                            }
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)))
            }
        }
        item {
            Spacer(Modifier.height(20.dp))
            PlumCard {
                Eyebrow("Small rituals")
                Spacer(Modifier.height(12.dp))
                Text("Affirmations, breath, habits and gentle yoga — kept in your night garden.",
                    style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(16.dp))
                RosePillButton("Open Wellbeing") { onWellbeing() }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun StoryReaderScreen(
    story: StoryGuide,
    saved: Boolean,
    onToggleSave: () -> Unit,
    onBack: () -> Unit,
) {
    var slideIndex by rememberSaveable(story.id) { mutableStateOf(0) }
    val safeIdx = slideIndex.coerceIn(0, (story.slides.size - 1).coerceAtLeast(0))
    val slide = story.slides[safeIdx]

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable(onClick = onToggleSave),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (saved) SelvaneIcons.Heart else SelvaneIcons.HeartOutline,
                        contentDescription = if (saved) "Saved" else "Save story",
                        tint = Brand.RoseGold,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Eyebrow("${story.category} · ${safeIdx + 1} of ${story.slides.size}")
            Spacer(Modifier.height(12.dp))
            Text(story.title, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            if (story.slides.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    story.slides.indices.forEach { idx ->
                        Box(
                            Modifier.weight(1f).height(4.dp).clip(Radius.Pill)
                                .background(
                                    if (idx <= safeIdx) Brand.RoseGold
                                    else MaterialTheme.colorScheme.surface,
                                )
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Card(
                Modifier.fillMaxWidth(),
                shape = Radius.Panel,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Box(
Modifier.background(Brand.PlumDeep) // unslop: no gradients
                ) {
                    Column(Modifier.padding(Space.Card)) {
                        Text(slide.title, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(12.dp))
                        Text(slide.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            if (story.slides.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { if (safeIdx > 0) slideIndex = safeIdx - 1 },
                        enabled = safeIdx > 0,
                        modifier = Modifier.weight(1f),
                    ) { Text("Previous") }
                    Button(
                        onClick = {
                            if (safeIdx < story.slides.lastIndex) slideIndex = safeIdx + 1 else onBack()
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text(if (safeIdx < story.slides.lastIndex) "Next card" else "Done") }
                }
                Spacer(Modifier.height(16.dp))
            }
            if (story.references.isNotEmpty()) {
                PlumCard {
                    Eyebrow("Clinical references (${story.references.size})")
                    Spacer(Modifier.height(12.dp))
                    story.references.forEach { ref ->
                        Text(
                            "• ${ref.title}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Wellbeing — parity with selvane-wellbeing.png: serif title + moon dots,
 * affirmation hero (gradient, heart, New affirmation), breath card with
 * ring + Begin pill, habits card (real streak/progress/checklist),
 * gentle yoga + ambient sounds tiles. Ambient plays generated on-device
 * noise (rain / night garden / ocean) — no files, no network.
 */
@Composable
fun WellbeingScreen(
    repo: Repository,
    settings: Settings,
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val liked by repo.affirmationState.collectAsState(initial = emptyList())
    val habits by repo.habits.collectAsState(initial = emptyList())
    val history by repo.habitHistory.collectAsState(initial = emptyList())
    val affirmationCategories = remember { ResourcePacks.affirmationCategories(context) }
    val allAffirmations = remember(affirmationCategories) {
        affirmationCategories.flatMap { it.items }.ifEmpty { Content.affirmations }
    }
    var selectedAffCategory by rememberSaveable { mutableStateOf("All") }
    var habitInput by remember { mutableStateOf("") }
    var breathing by remember { mutableStateOf(false) }
    var breathSoundOn by rememberSaveable { mutableStateOf(true) }
    var breathPhase by remember { mutableStateOf("Ready") }
    var breathCycle by remember { mutableStateOf(0) }
    var affirmationIndex by rememberSaveable {
        mutableStateOf((LocalDate.now().toEpochDay() % allAffirmations.size.coerceAtLeast(1)).toInt())
    }
    var yogaOpen by remember { mutableStateOf(false) }
    var soundscapesOpen by remember { mutableStateOf(false) }
    var showConsult by rememberSaveable { mutableStateOf(false) }
    // Prefix "synth:" for built-in offline noise, "r2:<id>" for downloaded studio tracks.
    var activeSoundKey by remember { mutableStateOf<String?>(null) }
    var activeSoundLabel by remember { mutableStateOf<String?>(null) }
    var r2Soundscapes by remember { mutableStateOf(RemotePackStore.cachedSoundscapes(context)) }
    var downloadedIds by remember { mutableStateOf(RemotePackStore.downloadedSoundscapeIds(context)) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var cdnStatus by remember { mutableStateOf<String?>(null) }
    val today = LocalDate.now().toEpochDay()

    fun stopAllAmbient() {
        AmbientNoise.stop()
        FileAmbientPlayer.stop()
        activeSoundKey = null
        activeSoundLabel = null
    }

    LaunchedEffect(breathing, breathSoundOn) {
        if (!breathing) {
            breathPhase = "Ready"
            SoundEffects.stop()
            return@LaunchedEffect
        }
        while (breathing) {
            breathPhase = "Breathe in"
            if (breathSoundOn) SoundEffects.playInhale(context)
            delay(4000)
            if (!breathing) break
            breathPhase = "Hold"
            if (breathSoundOn) SoundEffects.playBreathCue(context)
            delay(4000)
            if (!breathing) break
            breathPhase = "Breathe out"
            if (breathSoundOn) SoundEffects.playExhale(context)
            delay(6000)
            breathCycle++
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            AmbientNoise.stop()
            FileAmbientPlayer.stop()
            SoundEffects.stop()
        }
    }

    val likedIds = remember(liked) { liked.filter { it.liked }.map { it.affirmationId }.toSet() }
    val activeAffirmations = remember(allAffirmations, affirmationCategories, selectedAffCategory, likedIds) {
        when (selectedAffCategory) {
            "All" -> allAffirmations
            "Liked" -> allAffirmations.filter { it.id in likedIds }.ifEmpty { allAffirmations }
            else -> affirmationCategories.firstOrNull { it.category == selectedAffCategory }?.items
                ?: allAffirmations
        }
    }
    val affirmation = activeAffirmations[affirmationIndex.mod(activeAffirmations.size.coerceAtLeast(1))]
    val isLiked = affirmation.id in likedIds
    val doneToday = habits.count { h -> history.any { it.taskId == h.id && it.dateEpochDay == today } }
    val streak = run {
        val days = history.map { it.dateEpochDay }.toSet()
        var s = 0; var d = if (today in days) today else today - 1
        while (d in days) { s++; d-- }
        s
    }
    val reducedMotion = rememberReducedMotion()
    val breathScale by animateFloatAsState(
        targetValue = if (reducedMotion) 1f else when (breathPhase) { "Breathe in" -> 1.08f; "Hold" -> 1.08f; "Breathe out" -> 0.96f; else -> 1f },
        animationSpec = tween(
            durationMillis = when (breathPhase) {
                "Breathe in" -> 4000; "Breathe out" -> 6000; else -> SelvaneMotion.GentleMs
            },
            easing = SelvaneMotion.Easing,
        ),
        label = "breathScale",
    )

    if (showConsult) {
        ConsultScreen(initialTopic = "Wellbeing", onBack = { showConsult = false })
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack)
                Spacer(Modifier.weight(1f))
                            }
            Text("Wellbeing", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text("Small rituals, only for you",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(16.dp))
            // Affirmation category chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                val affChips = remember(affirmationCategories, likedIds.size) {
                    buildList {
                        add("All")
                        if (likedIds.isNotEmpty()) add("Liked")
                        addAll(affirmationCategories.map { it.category })
                    }
                }
                affChips.forEach { chip ->
                    SelvaneChip(chip, selected = selectedAffCategory == chip) {
                        selectedAffCategory = chip
                        affirmationIndex = 0
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            // Affirmation hero
            Card(
                Modifier.fillMaxWidth(), shape = Radius.Panel,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Box(Modifier.background(Brand.PlumDeep)) {
                    Column(Modifier.padding(Space.Card)) {
                        Eyebrow("Today's affirmation · ${activeAffirmations.size} in set")
                        Spacer(Modifier.height(16.dp))
                        Text("“${affirmation.text}”", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(20.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .background(Brand.PlumInk.copy(alpha = 0.45f))
                                    .clickable {
                                        scope.launch { repo.setAffirmationLiked(affirmation.id, !isLiked) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (isLiked) SelvaneIcons.Heart else SelvaneIcons.HeartOutline,
                                    contentDescription = if (isLiked) "Liked" else "Like affirmation",
                                    tint = Brand.RoseSoft, modifier = Modifier.size(SelvaneIcons.IconSize),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Row(
                                Modifier.heightIn(min = 48.dp).clip(Radius.Pill)
                                    .background(Brand.PlumInk.copy(alpha = 0.45f))
                                    .clickable { affirmationIndex++ }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(SelvaneIcons.Refresh, contentDescription = null,
                                    tint = Brand.RoseGold, modifier = Modifier.size(SelvaneIcons.IconSize))
                                Text("New affirmation", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            // Breath card
            PlumCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Breathe with the moon", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("In for 4 · hold 4 · out for 6" +
                            if (breathCycle > 0) " · $breathCycle cycles done" else "",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    }
                    SelvaneChip(
                        if (breathSoundOn) "Cues on" else "Cues off",
                        selected = breathSoundOn,
                    ) { breathSoundOn = !breathSoundOn }
                }
                Spacer(Modifier.height(24.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(192.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(
                                Brand.PlumDeep.copy(alpha = 0.5f),
                                radius = size.width / 2 * 0.72f * breathScale,
                            )
                            drawCircle(
                                Brand.RoseGold.copy(alpha = 0.55f),
                                radius = size.width / 2 * 0.72f * breathScale,
                                style = Stroke(1.5.dp.toPx()),
                            )
                        }
                        Text(breathPhase, color = Brand.RoseGold, style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(24.dp))
                RosePillButton(if (breathing) "Stop" else "Begin") { breathing = !breathing }
            }
            Spacer(Modifier.height(24.dp))
            // Habits card
            PlumCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Today's habits", style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f))
                    if (streak > 0) {
                        Text("$streak day streak", color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium.tabular())
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (habits.isEmpty()) {
                    Text("No habits yet. Add one small ritual below — a walk, vitamins, lights out early.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        Text("$doneToday of ${habits.size} completed",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium.tabular(),
                            modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { if (habits.isEmpty()) 0f else doneToday.toFloat() / habits.size },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = Brand.RoseGold,
                        trackColor = Brand.PlumDeep,
                    )
                    Spacer(Modifier.height(16.dp))
                    habits.forEach { habit ->
                        val done = history.any { it.taskId == habit.id && it.dateEpochDay == today }
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    val becomingDone = !done
                                    scope.launch { repo.setHabitDone(habit.id, LocalDate.now(), becomingDone) }
                                    if (becomingDone) {
                                        if (doneToday + 1 >= habits.size) SoundEffects.playHabitComplete(context)
                                        else SoundEffects.playSmallSuccess(context)
                                    }
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(32.dp).clip(CircleShape)
                                    .background(if (done) Brand.RoseGold else androidx.compose.ui.graphics.Color.Transparent)
                                    .border(1.4.dp,
                                        if (done) Brand.RoseGold else Brand.MutedPlum, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (done) Icon(SelvaneIcons.Check, contentDescription = "Done",
                                    tint = Brand.PlumInk, modifier = Modifier.size(SelvaneIcons.IconSize))
                            }
                            Spacer(Modifier.size(16.dp))
                            Text(habit.name, style = MaterialTheme.typography.bodyLarge,
                                color = if (done) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(habitInput, { habitInput = it }, label = { Text("New habit") },
                        shape = Radius.Control, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (habitInput.isNotBlank()) {
                            scope.launch { repo.addHabit(habitInput.trim()) }; habitInput = ""
                        }
                    }) { Text("Add") }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ToolCard(
                    icon = SelvaneIcons.Leaf, title = "Gentle yoga",
                    sub = "12 minutes · gentle in pregnancy", modifier = Modifier.weight(1f),
                ) { yogaOpen = !yogaOpen }
                ToolCard(
                    icon = SelvaneIcons.Sound, title = "Soundscapes",
                    sub = activeSoundLabel?.let { "Playing: $it" } ?: "Offline & studio audio",
                    modifier = Modifier.weight(1f),
                ) { soundscapesOpen = !soundscapesOpen }
            }
            if (soundscapesOpen) {
                Spacer(Modifier.height(16.dp))
                SoundscapesPanel(
                    activeSoundKey = activeSoundKey,
                    r2Soundscapes = r2Soundscapes,
                    downloadedIds = downloadedIds,
                    downloadingId = downloadingId,
                    cdnStatus = cdnStatus,
                    onPlayOffline = { name ->
                        val key = "synth:$name"
                        if (activeSoundKey == key) {
                            stopAllAmbient()
                        } else {
                            FileAmbientPlayer.stop()
                            AmbientNoise.play(name)
                            activeSoundKey = key
                            activeSoundLabel = name
                        }
                    },
                    onPlayOrDownloadR2 = { track ->
                        val key = "r2:${track.id}"
                        if (activeSoundKey == key) {
                            stopAllAmbient()
                        } else if (track.id in downloadedIds) {
                            AmbientNoise.stop()
                            val ok = FileAmbientPlayer.play(RemotePackStore.cachedAudioFile(context, track.id), track.loop)
                            if (ok) {
                                activeSoundKey = key
                                activeSoundLabel = track.title
                                cdnStatus = null
                            } else {
                                cdnStatus = "Could not play ${track.title}. Try downloading again."
                            }
                        } else {
                            downloadingId = track.id
                            cdnStatus = "Downloading ${track.title}…"
                            scope.launch {
                                val res = RemotePackStore.downloadSoundscape(context, track)
                                downloadingId = null
                                res.onSuccess { file ->
                                    downloadedIds = RemotePackStore.downloadedSoundscapeIds(context)
                                    AmbientNoise.stop()
                                    if (FileAmbientPlayer.play(file, track.loop)) {
                                        activeSoundKey = key
                                        activeSoundLabel = track.title
                                    }
                                    cdnStatus = "${track.title} saved for offline playback."
                                }.onFailure { err ->
                                    cdnStatus = err.message ?: "Download unavailable right now."
                                }
                            }
                        }
                    },
                    onRemoveR2 = { track ->
                        if (activeSoundKey == "r2:${track.id}") stopAllAmbient()
                        RemotePackStore.deleteSoundscape(context, track.id)
                        downloadedIds = RemotePackStore.downloadedSoundscapeIds(context)
                    },
                    onRefreshCdn = {
                        cdnStatus = "Checking the catalog…"
                        scope.launch {
                            RemotePackStore.fetchManifest(context)
                                .onSuccess { manifest ->
                                    if (manifest.soundscapes.isNotEmpty()) {
                                        r2Soundscapes = manifest.soundscapes
                                    }
                                    // Also refresh bundled content packs (OTA),
                                    // previously dead code; failures here don't
                                    // fail the catalog refresh.
                                    val updated = RemotePackStore.syncBundledContentPacks(context)
                                        .getOrDefault(0)
                                    cdnStatus = "Catalog up to date (${manifest.soundscapes.size} studio tracks" +
                                        if (updated > 0) ", $updated content pack(s) updated)." else ")."
                                }
                                .onFailure { err ->
                                    cdnStatus = err.message ?: "Could not reach the catalog."
                                }
                        }
                    },
                )
            }
            if (yogaOpen) {
                Spacer(Modifier.height(16.dp))
                PlumCard {
                    Eyebrow("Gentle sequence")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Cat-cow (1 min) · Side stretch (2 min) · Supported squat (2 min) · " +
                            "Wall calf stretch (2 min) · Seated breathing (3 min) · Rest on your side (2 min).\n\n" +
                            "Move within comfort and stop if anything hurts.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            if (activeSoundLabel != null) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Playing: $activeSoundLabel",
                        color = Brand.RoseGold,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { stopAllAmbient() }) { Text("Stop", color = Brand.RoseSoft) }
                }
            }
            Spacer(Modifier.height(16.dp))
            ConsultEntryCard { showConsult = true }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun SoundscapesPanel(
    activeSoundKey: String?,
    r2Soundscapes: List<RemoteSoundscape>,
    downloadedIds: Set<String>,
    downloadingId: String?,
    cdnStatus: String?,
    onPlayOffline: (String) -> Unit,
    onPlayOrDownloadR2: (RemoteSoundscape) -> Unit,
    onRemoveR2: (RemoteSoundscape) -> Unit,
    onRefreshCdn: () -> Unit,
) {
    PlumCard {
        Eyebrow("On this phone")
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            listOf("Rain", "Night garden", "Ocean").forEach { name ->
                val playing = activeSoundKey == "synth:$name"
                SelvaneChip(
                    name,
                    selected = playing,
                    leadingIcon = if (playing) SelvaneIcons.Pause else SelvaneIcons.Play,
                ) { onPlayOffline(name) }
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Eyebrow("Studio soundscapes")
            Spacer(Modifier.weight(1f))
            if (RemotePackStore.isCdnConfigured) {
                TextButton(onClick = onRefreshCdn, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Refresh", color = Brand.RoseSoft, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (RemotePackStore.isCdnConfigured)
                "Downloaded once, then kept on this phone for offline listening."
            else
                "Studio tracks will appear here when downloads are available.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (!cdnStatus.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(cdnStatus, color = Brand.Apricot, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(12.dp))
        r2Soundscapes.forEach { track ->
            val downloaded = track.id in downloadedIds
            val playing = activeSoundKey == "r2:${track.id}"
            val busy = downloadingId == track.id
            val sizeLabel = if (track.bytes >= 1_000_000L) "%.1f MB".format(track.bytes / 1_048_576.0)
            else "${(track.bytes / 1024L).coerceAtLeast(1)} KB"
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${track.subtitle} · $sizeLabel" + if (downloaded) " · On this phone" else "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                }
                if (downloaded) {
                    TextButton(onClick = { onRemoveR2(track) }) {
                        Text("Remove", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    }
                }
                SelvaneChip(
                    when {
                        busy -> "Getting"
                        playing -> "Stop"
                        downloaded -> "Play"
                        else -> "Get"
                    },
                    selected = playing,
                    leadingIcon = when {
                        busy -> null
                        playing -> SelvaneIcons.Pause
                        else -> SelvaneIcons.Play
                    },
                    enabled = !busy,
                ) { onPlayOrDownloadR2(track) }
            }
        }
    }
}

/** On-device generated ambient noise (filtered pink-ish noise). No files, no network. */
object AmbientNoise {
    private var track: AudioTrack? = null
    private var thread: Thread? = null
    @Volatile private var running = false

    fun play(kind: String) {
        stop()
        val sampleRate = 22050
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuffer, sampleRate))
            .build()
        track = t
        running = true
        // Low-pass coefficient per soundscape: rain brighter, ocean slow swell.
        val alpha = when (kind) { "Rain" -> 0.28; "Ocean" -> 0.05; else -> 0.12 }
        thread = Thread {
            val random = Random(42)
            var last = 0.0
            var phase = 0.0
            val buffer = ShortArray(1024)
            t.play()
            while (running) {
                for (i in buffer.indices) {
                    val white = random.nextDouble(-1.0, 1.0)
                    last += alpha * (white - last)
                    phase += 2 * Math.PI * 0.08 / sampleRate
                    val swell = if (kind == "Ocean") 0.55 + 0.45 * sin(phase) else 1.0
                    buffer[i] = (last * 9000 * swell).toInt().coerceIn(-32767, 32767).toShort()
                }
                if (t.write(buffer, 0, buffer.size) < 0) break
            }
        }.apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
        track?.let { runCatching { it.pause(); it.flush(); it.release() } }
        track = null
    }
}
