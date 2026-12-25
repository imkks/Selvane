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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cycleoffline.data.ConsultGuide
import app.cycleoffline.data.Content
import app.cycleoffline.data.WeekCards
import app.cycleoffline.data.Repository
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
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"; else -> "Good night"
    }

    Column {
        Text(
            greeting + if (settings.userName.isNotBlank()) ", ${settings.userName}" else "",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp,
        )
        Spacer(Modifier.height(6.dp))
        Text("Week ${gestational.weeks}", fontFamily = SelvaneFonts.DisplaySerif, fontSize = 52.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            "${trimesterLabel(gestational.trimester)} · ${gestational.daysUntilDue} days to go",
            color = Brand.RoseGold, fontSize = 16.sp, fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(10.dp))
        PregnancyRing(gestational, dueDate)
        Spacer(Modifier.height(18.dp))
        AnimatedVisibility(
            visible = showWeekReveal,
            enter = fadeIn(tween(600)) + expandVertically(tween(600)),
        ) {
            Column {
                PlumCard {
                    Eyebrow("A new week turns")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Week ${weekCard.week} — ${weekCard.title}",
                        fontFamily = SelvaneFonts.DisplaySerif,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(weekCard.baby, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "A few lines in a letter tonight will be a keepsake later.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    RosePillButton("Lovely, thank you") {
                        prefs.edit().putInt("last_seen_week", cardWeek).apply()
                        showWeekReveal = false
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
        // Daily one-liner, rotating by day of year.
        PlumCard {
            Eyebrow("For today")
            Spacer(Modifier.height(10.dp))
            Text(
                "“$oneLiner”", fontFamily = SelvaneFonts.DisplaySerif,
                style = MaterialTheme.typography.titleLarge,
            )
        }
        Spacer(Modifier.height(14.dp))
        // Size card
        PlumCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "About the size of ${weekCard.sizeComparison}",
                        fontSize = 17.sp, fontWeight = FontWeight.Medium, lineHeight = 23.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${weekCard.title} · due ${dueDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy"))}",
                        color = Brand.RoseGold, fontSize = 15.sp,
                    )
                }
                Box(
                    Modifier.size(64.dp).clip(CircleShape)
                        .background(Brand.PlumDeep)
                        .border(1.dp, Brand.RoseGold.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("◍", color = Brand.RoseGold, fontSize = 28.sp) }
            }
        }
        Spacer(Modifier.height(14.dp))
        EyebrowCard("Your baby", baby)
        Spacer(Modifier.height(14.dp))
        EyebrowCard("Your body", mom)
        Spacer(Modifier.height(14.dp))
        EyebrowCard("Today's tip", tip)
        Spacer(Modifier.height(14.dp))
        // Partner share card: plain-text summary via the system share sheet,
        // only when she taps. No weight, kicks or other health data included.
        PlumCard {
            Eyebrow("Share this week")
            Spacer(Modifier.height(10.dp))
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
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ToolCard(
                glyph = "◉", title = "Kick counter",
                sub = if (todayKicks > 0) "$todayKicks kicks today" else "Start session",
                modifier = Modifier.weight(1f),
            ) {
                scope.launch {
                    val id = kickSessionId ?: repo.startKickSession(LocalDate.now()).also { kickSessionId = it }
                    repo.incrementKick(id)
                }
            }
            ToolCard(
                glyph = "▣", title = "Weight tracker",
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
            Text("Kicks logged today: $todayKicks")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
            Text("Healthy gain by week ${gestational.weeks}: ${"%.1f".format(band.start)}–${"%.1f".format(band.endInclusive)} kg (BMI ${"%.1f".format(bmi)})")
            if (weights.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("No weight logged yet — your first entry starts the curve.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
            weights.takeLast(5).forEach {
                Text("• ${LocalDate.ofEpochDay(it.dateEpochDay).format(shortFmt)} — ${it.weightKg} kg")
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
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
        SectionCard("To-do list") {
            if (todos.isEmpty()) {
                Text("All clear. Add anything you want to remember below.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
            }
            todos.forEach { todo ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(todo.done, { scope.launch { repo.setTodoDone(todo.id, it) } })
                    Column {
                        Text(todo.title)
                        Text(todo.category, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(todoInput, { todoInput = it }, label = { Text("Add your own") },
                    modifier = Modifier.weight(1f))
                Button(onClick = {
                    if (todoInput.isNotBlank()) { scope.launch { repo.addTodo(todoInput.trim()) }; todoInput = "" }
                }) { Text("Add") }
            }
        }
        SectionCard("Baby names") {
            Text("Tap ♥ to keep a favourite. Original starter list — expand offline anytime.")
            Spacer(Modifier.height(8.dp))
            Content.babyNames.forEach { name ->
                val fav = favNames.any { it.name == name.name }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(name.name, fontWeight = FontWeight.SemiBold)
                        Text("${name.origin} · ${name.meaning}", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { scope.launch { repo.toggleBabyName(name.name, name.origin, !fav) } }) {
                        Text(if (fav) "♥" else "♡")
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
                Text(letter.title, fontWeight = FontWeight.SemiBold)
                Text(letter.body)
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
                Spacer(Modifier.height(10.dp))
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
        Eyebrow("Ask Selvane · offline guide")
        Spacer(Modifier.height(10.dp))
        Text(
            "Questions at 2am, answered calmly",
            fontFamily = SelvaneFonts.DisplaySerif,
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
        Spacer(Modifier.height(14.dp))
        Text(
            "Open the guide →", color = Brand.RoseGold,
            fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
        )
    }
}

@Composable
private fun EyebrowCard(eyebrow: String, body: String) {
    PlumCard {
        Eyebrow(eyebrow)
        Spacer(Modifier.height(12.dp))
        Text(body, fontSize = 16.sp, lineHeight = 24.sp)
    }
}

@Composable
private fun ToolCard(glyph: String, title: String, sub: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(20.dp)) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(Brand.PlumDeep),
                contentAlignment = Alignment.Center,
            ) { Text(glyph, color = Brand.RoseGold, fontSize = 22.sp) }
            Spacer(Modifier.height(16.dp))
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = Brand.RoseGold, fontSize = 14.sp)
        }
    }
}

/** Orbital pregnancy countdown ring: rose progress arc, moon dots, serif centre. */
@Composable
private fun PregnancyRing(gestational: GestationalAge, dueDate: LocalDate) {
    val progress = (gestational.totalDays / 280f).coerceIn(0f, 1f)
    val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(300.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val inset = 14.dp.toPx()
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                drawArc(track, -90f, 360f, false, topLeft, arcSize, style = Stroke(1.5.dp.toPx()))
                drawArc(
                    Brand.RoseGold, -90f, 360f * progress, false,
                    topLeft, arcSize, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round),
                )
                val center = Offset(size.width / 2, size.height / 2)
                val radius = arcSize.width / 2
                for (i in 0 until 8) {
                    val a = Math.toRadians(-90.0 + i * 45.0)
                    drawCircle(
                        Brand.MutedPlum.copy(alpha = 0.6f), radius = 3.dp.toPx(),
                        center = Offset(center.x + (radius * cos(a)).toFloat(),
                            center.y + (radius * sin(a)).toFloat()),
                    )
                }
                val a = Math.toRadians(-90.0 + progress * 360.0)
                val pos = Offset(center.x + (radius * cos(a)).toFloat(),
                    center.y + (radius * sin(a)).toFloat())
                drawCircle(Brand.RoseGold.copy(alpha = 0.25f), radius = 14.dp.toPx(), center = pos)
                drawCircle(Brand.RoseGold, radius = 7.dp.toPx(), center = pos)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${gestational.weeks} weeks + ${gestational.days} days",
                    fontFamily = SelvaneFonts.DisplaySerif, fontSize = 27.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Due ${dueDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy"))}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp,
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
    val scope = rememberCoroutineScope()
    val states by repo.articleState.collectAsState(initial = emptyList())
    var category by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf<String?>(null) }
    var showConsult by rememberSaveable { mutableStateOf(false) }
    val categories = listOf("All", "Saved") + Content.articles.map { it.category }.distinct()
    val visible = Content.articles.filter { article ->
        val inCategory = when (category) {
            "All" -> settings.mode.key in article.modes
            "Saved" -> states.any { it.articleId == article.id && it.saved }
            else -> article.category == category
        }
        inCategory && (query.isBlank() ||
            article.title.contains(query, true) || article.category.contains(query, true))
    }
    val featured = visible.firstOrNull()
    val rest = visible.drop(1)

    if (showConsult) {
        ConsultScreen(
            initialTopic = ConsultGuide.topicForMode(settings.mode.key),
            onBack = { showConsult = false },
        )
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(26.dp))
            Text("Discover", fontFamily = SelvaneFonts.DisplaySerif, fontSize = 42.sp)
            Spacer(Modifier.height(6.dp))
            Text("Guides that work offline",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
            Spacer(Modifier.height(20.dp))
            SearchPill(query, { query = it }, "Search guides")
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
            Spacer(Modifier.height(20.dp))
            ConsultEntryCard { showConsult = true }
            Spacer(Modifier.height(20.dp))
        }
        if (featured == null) {
            item {
                EmptyState(
                    if (category == "Saved") "Nothing saved yet" else "No guides found",
                    if (category == "Saved")
                        "Tap the bookmark on any guide and it will wait for you here, offline."
                    else "Try another search or category — every guide here is bundled in the app.",
                )
                Spacer(Modifier.height(16.dp))
            }
        } else {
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
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                ) {
                    Box {
                        NightGardenArt(Modifier.fillMaxWidth().height(240.dp))
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(16.dp)
                                .size(44.dp).clip(CircleShape)
                                .background(Brand.PlumInk.copy(alpha = 0.55f))
                                .clickable {
                                    scope.launch {
                                        repo.setArticleState(featured.id, !(state?.saved == true), state?.read == true)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (state?.saved == true) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (state?.saved == true) "Saved" else "Save guide",
                                tint = Brand.RoseGold, modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Column(Modifier.padding(24.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(Brand.RoseGold))
                            Spacer(Modifier.size(10.dp))
                            Eyebrow(featured.category)
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(featured.title, fontFamily = SelvaneFonts.DisplaySerif,
                            fontSize = 30.sp, lineHeight = 37.sp)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "${featured.minutes} min read · Saved for offline" +
                                if (state?.read == true) " · Read" else "",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                        )
                        if (expanded == featured.id) {
                            Spacer(Modifier.height(14.dp))
                            Text(featured.body, fontSize = 16.sp, lineHeight = 24.sp)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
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
                    }.padding(vertical = 18.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(article.title, fontFamily = SelvaneFonts.DisplaySerif,
                                fontSize = 23.sp, lineHeight = 29.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "${article.category} · ${article.minutes} min" +
                                    if (state?.saved == true) " · Saved" else "" +
                                    if (state?.read == true) " · Read" else "",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Read",
                            tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                    }
                    if (expanded == article.id) {
                        Spacer(Modifier.height(12.dp))
                        Text(article.body, fontSize = 16.sp, lineHeight = 24.sp)
                        Spacer(Modifier.height(10.dp))
                        TextButton(onClick = {
                            scope.launch {
                                repo.setArticleState(article.id, !(state?.saved == true), state?.read == true)
                            }
                        }) { Text(if (state?.saved == true) "♥ Saved" else "♡ Save for later", color = Brand.RoseGold) }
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
                Spacer(Modifier.height(10.dp))
                Text("Affirmations, breath, habits and gentle yoga — kept in your night garden.",
                    fontFamily = SelvaneFonts.DisplaySerif, fontSize = 21.sp, lineHeight = 27.sp)
                Spacer(Modifier.height(16.dp))
                RosePillButton("Open Wellbeing") { onWellbeing() }
            }
            Spacer(Modifier.height(28.dp))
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
    val scope = rememberCoroutineScope()
    val liked by repo.affirmationState.collectAsState(initial = emptyList())
    val habits by repo.habits.collectAsState(initial = emptyList())
    val history by repo.habitHistory.collectAsState(initial = emptyList())
    var habitInput by remember { mutableStateOf("") }
    var breathing by remember { mutableStateOf(false) }
    var breathPhase by remember { mutableStateOf("READY") }
    var breathCycle by remember { mutableStateOf(0) }
    var affirmationIndex by remember {
        mutableStateOf((LocalDate.now().toEpochDay() % Content.affirmations.size).toInt())
    }
    var yogaOpen by remember { mutableStateOf(false) }
    var showConsult by rememberSaveable { mutableStateOf(false) }
    var ambient by remember { mutableStateOf<String?>(null) }
    val today = LocalDate.now().toEpochDay()

    LaunchedEffect(breathing) {
        if (!breathing) { breathPhase = "READY"; return@LaunchedEffect }
        while (breathing) {
            breathPhase = "BREATHE IN"; delay(4000)
            if (!breathing) break
            breathPhase = "HOLD"; delay(4000)
            if (!breathing) break
            breathPhase = "BREATHE OUT"; delay(6000)
            breathCycle++
        }
    }
    DisposableEffect(Unit) { onDispose { AmbientNoise.stop() } }

    val affirmation = Content.affirmations[affirmationIndex % Content.affirmations.size]
    val isLiked = liked.any { it.affirmationId == affirmation.id && it.liked }
    val doneToday = habits.count { h -> history.any { it.taskId == h.id && it.dateEpochDay == today } }
    val streak = run {
        val days = history.map { it.dateEpochDay }.toSet()
        var s = 0; var d = if (today in days) today else today - 1
        while (d in days) { s++; d-- }
        s
    }
    val breathScale by animateFloatAsState(
        targetValue = when (breathPhase) { "BREATHE IN" -> 1.18f; "HOLD" -> 1.18f; "BREATHE OUT" -> 0.92f; else -> 1f },
        animationSpec = tween(durationMillis = when (breathPhase) {
            "BREATHE IN" -> 4000; "BREATHE OUT" -> 6000; else -> 600
        }),
        label = "breathScale",
    )

    if (showConsult) {
        ConsultScreen(initialTopic = "Wellbeing", onBack = { showConsult = false })
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("‹ Back", color = Brand.RoseSoft) }
                Spacer(Modifier.weight(1f))
                MoonDots()
            }
            Text("Wellbeing", fontFamily = SelvaneFonts.DisplaySerif, fontSize = 42.sp)
            Spacer(Modifier.height(6.dp))
            Text("Small rituals, only for you",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
            Spacer(Modifier.height(22.dp))
            // Affirmation hero
            Card(
                Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Box(
                    Modifier.background(
                        Brush.linearGradient(listOf(Brand.PlumDeep, Brand.RaisedPlum))
                    )
                ) {
                    Column(Modifier.padding(24.dp)) {
                        Eyebrow("Today's affirmation")
                        Spacer(Modifier.height(16.dp))
                        Text("“${affirmation.text}”", fontFamily = SelvaneFonts.DisplaySerif,
                            fontSize = 27.sp, lineHeight = 35.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(affirmation.category,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        Spacer(Modifier.height(20.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(50.dp).clip(CircleShape)
                                    .background(Brand.PlumInk.copy(alpha = 0.45f))
                                    .clickable {
                                        scope.launch { repo.setAffirmationLiked(affirmation.id, !isLiked) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = if (isLiked) "Liked" else "Like affirmation",
                                    tint = Brand.RoseSoft, modifier = Modifier.size(22.dp),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Row(
                                Modifier.clip(RoundedCornerShape(50))
                                    .background(Brand.PlumInk.copy(alpha = 0.45f))
                                    .clickable { affirmationIndex++ }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null,
                                    tint = Brand.RoseGold, modifier = Modifier.size(17.dp))
                                Text("New affirmation", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            // Breath card
            PlumCard {
                Text("Breathe with the moon", fontFamily = SelvaneFonts.DisplaySerif, fontSize = 26.sp)
                Spacer(Modifier.height(6.dp))
                Text("4-4-6 guided breathing · 3 minutes" +
                    if (breathCycle > 0) " · $breathCycle cycles done" else "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                Spacer(Modifier.height(24.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(
                                Brand.RoseGold.copy(alpha = 0.25f),
                                radius = size.width / 2 * breathScale,
                                style = Stroke(1.5.dp.toPx()),
                            )
                            drawCircle(
                                Brand.PlumDeep.copy(alpha = 0.75f),
                                radius = size.width / 2 * 0.72f * breathScale,
                            )
                            drawCircle(
                                Brand.RoseGold.copy(alpha = 0.55f),
                                radius = size.width / 2 * 0.72f * breathScale,
                                style = Stroke(1.5.dp.toPx()),
                            )
                        }
                        Text(breathPhase, color = Brand.RoseGold, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                    }
                }
                Spacer(Modifier.height(24.dp))
                RosePillButton(if (breathing) "Stop" else "Begin") { breathing = !breathing }
            }
            Spacer(Modifier.height(16.dp))
            // Habits card
            PlumCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Today's habits", fontFamily = SelvaneFonts.DisplaySerif, fontSize = 26.sp,
                        modifier = Modifier.weight(1f))
                    if (streak > 0) {
                        Box(
                            Modifier.clip(RoundedCornerShape(50)).background(Brand.PlumDeep)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text("$streak day streak", color = Brand.Violet,
                                fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (habits.isEmpty()) {
                    Text("No habits yet. Add one small ritual below — a walk, vitamins, lights out early.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        Text("$doneToday of ${habits.size} completed",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                            modifier = Modifier.weight(1f))
                        Text("${if (habits.isEmpty()) 0 else doneToday * 100 / habits.size}%",
                            color = Brand.RoseGold, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { if (habits.isEmpty()) 0f else doneToday.toFloat() / habits.size },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                        color = Brand.RoseGold,
                        trackColor = Brand.PlumDeep,
                    )
                    Spacer(Modifier.height(14.dp))
                    habits.forEach { habit ->
                        val done = history.any { it.taskId == habit.id && it.dateEpochDay == today }
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    scope.launch { repo.setHabitDone(habit.id, LocalDate.now(), !done) }
                                }
                                .padding(vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(30.dp).clip(CircleShape)
                                    .background(if (done) Brand.RoseGold else androidx.compose.ui.graphics.Color.Transparent)
                                    .border(1.5.dp,
                                        if (done) Brand.RoseGold else Brand.MutedPlum, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (done) Icon(Icons.Filled.Check, contentDescription = "Done",
                                    tint = Brand.PlumInk, modifier = Modifier.size(17.dp))
                            }
                            Spacer(Modifier.size(16.dp))
                            Text(habit.name, fontSize = 16.sp,
                                color = if (done) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(habitInput, { habitInput = it }, label = { Text("New habit") },
                        shape = RoundedCornerShape(50), modifier = Modifier.weight(1f))
                    Button(onClick = {
                        if (habitInput.isNotBlank()) {
                            scope.launch { repo.addHabit(habitInput.trim()) }; habitInput = ""
                        }
                    }) { Text("Add") }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ToolCard(
                    glyph = "✿", title = "Gentle yoga",
                    sub = "12 min, trimester friendly", modifier = Modifier.weight(1f),
                ) { yogaOpen = !yogaOpen }
                ToolCard(
                    glyph = "☾", title = "Ambient sounds",
                    sub = ambient?.let { "Playing: $it" } ?: "Rain, Night garden",
                    modifier = Modifier.weight(1f),
                ) {
                    val next = when (ambient) {
                        null -> "Rain"; "Rain" -> "Night garden"; "Night garden" -> "Ocean"; else -> null
                    }
                    ambient = next
                    if (next == null) AmbientNoise.stop() else AmbientNoise.play(next)
                }
            }
            if (yogaOpen) {
                Spacer(Modifier.height(14.dp))
                PlumCard {
                    Eyebrow("Gentle sequence")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Cat-cow (1 min) · Side stretch (2 min) · Supported squat (2 min) · " +
                            "Wall calf stretch (2 min) · Seated breathing (3 min) · Rest on your side (2 min).\n\n" +
                            "Move within comfort and stop if anything hurts. Illustrated sequences " +
                            "ship with the content pack.",
                        fontSize = 15.sp, lineHeight = 22.sp,
                    )
                }
            }
            if (ambient != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "♪ $ambient — generated on this phone, tap the tile to change or stop.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                )
            }
            Spacer(Modifier.height(16.dp))
            ConsultEntryCard { showConsult = true }
            Spacer(Modifier.height(28.dp))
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
