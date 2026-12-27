package app.cycleoffline.ui

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import app.cycleoffline.R
import app.cycleoffline.data.AffirmationStreak
import app.cycleoffline.data.Articles
import app.cycleoffline.data.ConsultGuide
import app.cycleoffline.data.Guides
import app.cycleoffline.data.LongArticle
import app.cycleoffline.data.YogaUnit
import app.cycleoffline.data.YogaUnits
import app.cycleoffline.reminders.ReminderPreferences
import app.cycleoffline.data.Content
import app.cycleoffline.data.FileAmbientPlayer
import app.cycleoffline.data.HeartbeatPlayer
import app.cycleoffline.data.HeartbeatVariant
import app.cycleoffline.data.BodyProfileEntity
import app.cycleoffline.data.LetterEntity
import app.cycleoffline.data.durationMillis
import app.cycleoffline.data.WeightLogEntity
import app.cycleoffline.data.RemotePackStore
import app.cycleoffline.data.RemoteSoundscape
import app.cycleoffline.data.Repository
import app.cycleoffline.data.ResourcePacks
import app.cycleoffline.data.SoundEffects
import app.cycleoffline.data.StoryGuide
import app.cycleoffline.data.WeekCards
import app.cycleoffline.health.BmiMath
import app.cycleoffline.health.GestationalAge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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
    exploreMode: Boolean = false,
    onProfile: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val kicks by repo.kicks.collectAsState(initial = emptyList())
    val realWeights by repo.weights.collectAsState(initial = emptyList())
    val demoWeights by repo.weightsIncludingDemo.collectAsState(initial = emptyList())
    val weights = if (exploreMode) demoWeights else realWeights
    val realTodos by repo.todos.collectAsState(initial = emptyList())
    val demoTodos by repo.todosIncludingDemo.collectAsState(initial = emptyList())
    val todos = if (exploreMode) demoTodos else realTodos
    val realLetters by repo.letters.collectAsState(initial = emptyList())
    val demoLetters by repo.lettersIncludingDemo.collectAsState(initial = emptyList())
    val letters = if (exploreMode) demoLetters else realLetters
    // Real entered measurements (null = not entered); id=-1 is loading.
    val bodyProfile by repo.bodyProfile.collectAsState(initial = BodyProfileEntity(id = -1))
    val favNames by repo.babyNameFavs.collectAsState(initial = emptyList())
    // Kick session state is hoisted so the tool tile and the counter
    // section below always share one session. Start/end live on the
    // entity (startedAtMillis/endedAtMillis); the old prefs overlay is
    // read only to migrate sessions finished before that API existed.
    var kickSessionId by remember { mutableStateOf<Long?>(null) }
    var kickStartedAt by remember { mutableStateOf<Long?>(null) }
    var kickElapsedSec by remember { mutableStateOf(0L) }
    var kickStarting by remember { mutableStateOf(false) }
    var weightInput by remember { mutableStateOf("") }
    var weightError by remember { mutableStateOf<String?>(null) }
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
    // Legacy overlay (pre-API kick durations / letter edits). Read only
    // for one-time migration into Room below; nothing new is written.
    val toolsPrefs = remember {
        context.getSharedPreferences(PregnancyToolsPrefs.NAME, Context.MODE_PRIVATE)
    }
    // Migrate overlay kick durations: a session the old UI "ended" only
    // in prefs gets its real endedAtMillis, then the overlay keys go.
    LaunchedEffect(kicks) {
        kicks.filter { it.endedAtMillis == null }.forEach { session ->
            val seconds = toolsPrefs.getLong(
                PregnancyToolsPrefs.kickDurationKey(session.id), -1L,
            )
            if (seconds >= 0) {
                repo.finishKickSession(
                    session.id, session.startedAtMillis + seconds * 1000L,
                )
                toolsPrefs.edit()
                    .remove(PregnancyToolsPrefs.kickDurationKey(session.id))
                    .apply()
            }
        }
    }
    // Resume a kick session left running when the app was closed: the
    // newest unfinished row is the truth (overlay id is just a hint).
    LaunchedEffect(kicks) {
        if (kickSessionId == null) {
            val running = kicks.filter { it.endedAtMillis == null }
                .maxByOrNull { it.startedAtMillis }
            val overlayId = toolsPrefs.getLong(PregnancyToolsPrefs.ACTIVE_KICK_ID, -1L)
            val resume = kicks.firstOrNull {
                it.id == overlayId && it.endedAtMillis == null
            } ?: running
            if (resume != null) {
                kickSessionId = resume.id
                kickStartedAt = resume.startedAtMillis
            }
        }
    }
    // Legacy body values entered before body_profile existed: migrate
    // once, but only when the entered-flags say she typed them (so the
    // 165/60 defaults are never promoted to real measurements, while a
    // genuinely entered 165/60 does produce a band).
    LaunchedEffect(bodyProfile) {
        if (bodyProfile == null) {
            val bodyPrefs = context.getSharedPreferences(
                "selvane_profile_body", Context.MODE_PRIVATE,
            )
            val heightEntered = bodyPrefs.getBoolean("body_height_entered", false)
            val preWeightEntered = bodyPrefs.getBoolean("body_pre_weight_entered", false)
            if (heightEntered || preWeightEntered) {
                repo.saveBodyMeasurements(
                    heightCm = settings.heightCm.takeIf { heightEntered },
                    prePregnancyWeightKg = settings.prePregnancyWeightKg
                        .takeIf { preWeightEntered },
                )
            }
        }
    }
    LaunchedEffect(kickStartedAt) {
        val start = kickStartedAt
        if (start == null) {
            kickElapsedSec = 0L
        } else {
            while (true) {
                kickElapsedSec = ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }
    fun beginKickSession() {
        if (kickStarting || kickSessionId != null) return
        kickStarting = true
        scope.launch {
            try {
                val now = System.currentTimeMillis()
                val id = repo.startKickSession(LocalDate.now(), now)
                kickSessionId = id
                kickStartedAt = now
            } finally {
                kickStarting = false
            }
        }
    }
    fun countKick() {
        scope.launch {
            if (kickSessionId == null && !kickStarting) {
                kickStarting = true
                try {
                    val now = System.currentTimeMillis()
                    val id = repo.startKickSession(LocalDate.now(), now)
                    kickSessionId = id
                    kickStartedAt = now
                    repo.incrementKick(id)
                } finally {
                    kickStarting = false
                }
            } else if (kickSessionId != null) {
                repo.incrementKick(kickSessionId!!)
            }
        }
    }
    fun endKickSession() {
        val id = kickSessionId
        if (id != null) {
            scope.launch { repo.finishKickSession(id, System.currentTimeMillis()) }
            // Clear any legacy overlay keys for this session too.
            toolsPrefs.edit()
                .remove(PregnancyToolsPrefs.ACTIVE_KICK_ID)
                .remove(PregnancyToolsPrefs.ACTIVE_KICK_START)
                .remove(PregnancyToolsPrefs.kickDurationKey(id))
                .apply()
        }
        kickSessionId = null
        kickStartedAt = null
        kickElapsedSec = 0L
    }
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
                sub = if (kickSessionId != null) "Session running · ${formatDuration(kickElapsedSec)}"
                    else if (todayKicks > 0) "$todayKicks kicks today" else "Start session",
                modifier = Modifier.weight(1f),
            ) { countKick() }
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

        HeartbeatSection()
        SectionCard("Kick counter") {
            val activeCount = kicks.firstOrNull { it.id == kickSessionId }?.count ?: 0
            Text(
                "A quiet minute to notice movements, whenever it suits you. " +
                    "There is no number to reach here.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (kickSessionId != null) "$activeCount" else "$todayKicks",
                        style = MaterialTheme.typography.displaySmall.tabular(),
                    )
                    Text(
                        if (kickSessionId != null) "kicks this session" else "kicks today",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        formatDuration(kickElapsedSec),
                        style = MaterialTheme.typography.titleLarge.tabular(),
                    )
                    Text(
                        "session time",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            if (kickSessionId == null) {
                RosePillButton("Start a session") { beginKickSession() }
            } else {
                RosePillButton("Count a kick") { countKick() }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { endKickSession() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("End and save session") }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Babies have quieter and busier times. If movements feel " +
                    "different from your baby's usual pattern, talk to your " +
                    "clinician or maternity unit — you do not need to wait.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            val history = kicks.filter { it.count > 0 }
            if (history.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
                Eyebrow("Past sessions")
                Spacer(Modifier.height(8.dp))
                history.take(10).forEach { session ->
                    val seconds = session.durationMillis?.let { it / 1000L }
                        ?: toolsPrefs.getLong(
                            PregnancyToolsPrefs.kickDurationKey(session.id), -1L,
                        )
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            LocalDate.ofEpochDay(session.dateEpochDay).format(dateFmt),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (seconds >= 0) formatDuration(seconds) else "—",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(
                            "${session.count} kicks",
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                        )
                    }
                    HairlineDivider()
                }
                if (history.size > 10) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Showing the 10 most recent of ${history.size} sessions.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                    )
                }
            }
        }
        SectionCard("Weight tracker") {
            // Band only from real entered measurements in body_profile:
            // BmiMath.assess returns null when height/pre-weight were
            // never entered, and an entered 165 cm / 60 kg shows a band
            // like any other real pair. Settings defaults never count.
            val assessment = if (bodyProfile?.id == -1) null else BmiMath.assess(
                heightCm = bodyProfile?.heightCm,
                prePregnancyWeightKg = bodyProfile?.prePregnancyWeightKg,
                currentWeightKg = latestWeight,
                gestationalWeek = gestational.weeks,
            )
            val band = assessment?.expectedGainBandAtWeekKg
            val sortedWeights = remember(weights) { weights.sortedBy { it.dateEpochDay } }
            if (assessment != null && band != null) {
                val bmi = assessment.bmi
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        "Typical gain by week ${gestational.weeks}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f).alignByBaseline(),
                    )
                    Text(
                        "${formatWeight(band.start, settings.unitsMetric)}–" +
                            formatWeight(band.endInclusive, settings.unitsMetric),
                        style = MaterialTheme.typography.bodyLarge.tabular(),
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "A general range from your pre-pregnancy BMI of " +
                        "${"%.1f".format(bmi)}. Your clinician knows your " +
                        "situation; this curve is for noticing, not judging.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(
                    "Add your height and pre-pregnancy weight in Profile to " +
                        "see a typical gain range beside your curve. Until " +
                        "then, only your own entries are shown — no guessed band.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onProfile,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Open profile to add") }
            }
            Spacer(Modifier.height(16.dp))
            if (sortedWeights.isEmpty()) {
                Text(
                    "No weight logged yet — your first entry starts the curve.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                val latest = sortedWeights.last()
                val first = sortedWeights.first()
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            formatWeight(latest.weightKg, settings.unitsMetric),
                            style = MaterialTheme.typography.titleLarge.tabular(),
                        )
                        Text(
                            "latest · ${LocalDate.ofEpochDay(latest.dateEpochDay).format(shortFmt)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (sortedWeights.size > 1) {
                        Column(horizontalAlignment = Alignment.End) {
                            val change = latest.weightKg - first.weightKg
                            Text(
                                (if (change >= 0) "+" else "−") +
                                    formatWeight(kotlin.math.abs(change), settings.unitsMetric),
                                style = MaterialTheme.typography.titleLarge.tabular(),
                            )
                            Text(
                                "since ${LocalDate.ofEpochDay(first.dateEpochDay).format(shortFmt)}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                WeightChart(
                    weights = sortedWeights,
                    dueDate = dueDate,
                    currentWeek = gestational.weeks,
                    prePregnancyKg = assessment?.let { bodyProfile?.prePregnancyWeightKg },
                    heightCm = assessment?.let { bodyProfile?.heightCm },
                    unitsMetric = settings.unitsMetric,
                )
                Spacer(Modifier.height(20.dp))
                Eyebrow("History")
                Spacer(Modifier.height(8.dp))
                sortedWeights.asReversed().forEach { entry ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            LocalDate.ofEpochDay(entry.dateEpochDay).format(dateFmt),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        entry.pregnancyWeek?.let { week ->
                            Text(
                                "week $week",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium.tabular(),
                            )
                            Spacer(Modifier.width(16.dp))
                        }
                        Text(
                            formatWeight(entry.weightKg, settings.unitsMetric),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                        )
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .clickable {
                                    scope.launch {
                                        repo.deleteWeight(LocalDate.ofEpochDay(entry.dateEpochDay))
                                    }
                                }
                                .semantics {
                                    contentDescription =
                                        "Delete weight entry from " +
                                        LocalDate.ofEpochDay(entry.dateEpochDay).format(dateFmt)
                                    role = Role.Button
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                SelvaneIcons.Delete, contentDescription = null,
                                tint = Brand.MutedPlum,
                                modifier = Modifier.size(SelvaneIcons.IconSize),
                            )
                        }
                    }
                    HairlineDivider()
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    weightInput,
                    { weightInput = it; weightError = null },
                    label = {
                        Text(if (settings.unitsMetric) "Weight (kg)" else "Weight (lb)")
                    },
                    isError = weightError != null,
                    supportingText = weightError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        val entered = weightInput.trim().replace(',', '.').toDoubleOrNull()
                        val kg = entered?.let {
                            if (settings.unitsMetric) it else it / 2.20462
                        }
                        if (kg == null || kg !in 30.0..250.0) {
                            weightError = if (settings.unitsMetric) {
                                "Enter a weight between 30 and 250 kg."
                            } else {
                                "Enter a weight between 66 and 551 lb."
                            }
                        } else {
                            scope.launch {
                                repo.saveWeight(LocalDate.now(), kg, gestational.weeks)
                            }
                            weightInput = ""
                            weightError = null
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Log") }
            }
            Text(
                "Logging again today replaces today's entry.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        PregnancyTimelineSection(cardWeek)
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
        BabyNamesSection(repo, favNames)
        LettersSection(repo, letters)
    }
}

/**
 * Legacy overlay keys from before the Repository grew kick end/duration
 * and letter update/photo APIs. Read only for one-time migration into
 * Room (see PregnancyHome/LettersSection); nothing new is written here,
 * and delete-everything clears the whole file.
 */
private object PregnancyToolsPrefs {
    const val NAME = "selvane_pregnancy_tools"
    const val ACTIVE_KICK_ID = "active_kick_id"
    const val ACTIVE_KICK_START = "active_kick_start"
    fun kickDurationKey(sessionId: Long) = "kick_duration_$sessionId"
    fun letterTitleKey(letterId: Long) = "letter_title_$letterId"
    fun letterBodyKey(letterId: Long) = "letter_body_$letterId"
    fun letterPhotoKey(letterId: Long) = "letter_photo_$letterId"
}

private fun formatDuration(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0L)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

private fun formatWeight(kg: Double, unitsMetric: Boolean): String =
    if (unitsMetric) "%.1f kg".format(kg) else "%.1f lb".format(kg * 2.20462)

@Composable
private fun HairlineDivider() {
    Box(
        Modifier.fillMaxWidth().height(1.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
    )
}

/**
 * Heartbeat-like soothing sound. Honest copy: a bundled recording for
 * quiet moments, not a listen to the baby and not a health check.
 * Missing file degrades to a calm message, never a crash.
 */
@Composable
private fun HeartbeatSection() {
    val context = LocalContext.current
    var variant by rememberSaveable { mutableStateOf(HeartbeatVariant.SLOW) }
    var playing by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var unavailable by remember { mutableStateOf(false) }
    val available = remember(variant) { HeartbeatPlayer.isAvailable(context, variant) }

    DisposableEffect(Unit) {
        onDispose { HeartbeatPlayer.stop() }
    }

    SectionCard("A soothing sound") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .background(Brand.PlumDeep)
                    .border(1.dp, Brand.RoseGold.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SelvaneIcons.HeartOutline, contentDescription = null,
                    tint = Brand.Apricot, modifier = Modifier.size(SelvaneIcons.IconSize),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "A gentle heartbeat-like rhythm to rest with.",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "This is a soothing sound recorded for the app. It is not a " +
                "listen to your baby and it cannot check on them — it is " +
                "simply here for a quiet minute, whenever you want one.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            HeartbeatVariant.entries.forEach { option ->
                SelvaneChip(option.label, selected = variant == option) {
                    variant = option
                    unavailable = false
                    if (playing || paused) {
                        val ok = HeartbeatPlayer.play(context, option)
                        playing = ok
                        paused = false
                        unavailable = !ok
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        if (!available || unavailable) {
            Text(
                "This sound is not on this phone yet, so there is nothing " +
                    "to play. If content downloads are on in Profile, it " +
                    "may arrive with a future pack — downloads only bring " +
                    "content in, nothing of yours is sent.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else if (playing) {
            RosePillButton("Pause") {
                HeartbeatPlayer.pause()
                playing = false
                paused = true
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    HeartbeatPlayer.stop()
                    playing = false
                    paused = false
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Stop") }
        } else if (paused) {
            RosePillButton("Resume") {
                if (HeartbeatPlayer.resume()) {
                    playing = true
                    paused = false
                } else {
                    val ok = HeartbeatPlayer.play(context, variant)
                    playing = ok
                    paused = false
                    unavailable = !ok
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    HeartbeatPlayer.stop()
                    playing = false
                    paused = false
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Stop") }
        } else {
            RosePillButton("Play soothing sound") {
                val ok = HeartbeatPlayer.play(context, variant)
                playing = ok
                paused = false
                unavailable = !ok
            }
        }
    }
}

/**
 * Weight curve in the Moonphase Plum palette: hairline grid, rose-gold
 * line, apricot typical-gain band (only with real height/pre-weight).
 * Axis labels are real text under the canvas, tabular throughout.
 */
@Composable
private fun WeightChart(
    weights: List<WeightLogEntity>,
    dueDate: LocalDate,
    currentWeek: Int,
    prePregnancyKg: Double?,
    heightCm: Double?,
    unitsMetric: Boolean,
) {
    fun weekAt(entry: WeightLogEntity): Float {
        entry.pregnancyWeek?.let { return it.toFloat().coerceIn(0f, 42f) }
        val daysUntilDue = dueDate.toEpochDay() - entry.dateEpochDay
        return ((280L - daysUntilDue) / 7f).coerceIn(0f, 42f)
    }
    val points = weights.map { weekAt(it) to it.weightKg }
    val bmi = if (prePregnancyKg != null && heightCm != null) {
        runCatching { BmiMath.bmi(prePregnancyKg, heightCm) }.getOrNull()
    } else {
        null
    }
    val showBand = bmi != null && prePregnancyKg != null
    val xMin = if (showBand) 0f else (points.minOf { it.first } - 1f).coerceAtLeast(0f)
    val xMax = if (showBand) 42f else (points.maxOf { it.first } + 1f).coerceAtMost(42f)
        .coerceAtLeast(xMin + 1f)
    val bandTop = if (showBand) {
        prePregnancyKg!! + BmiMath.expectedGainBandAtWeekKg(bmi!!, 42).endInclusive
    } else {
        Double.NEGATIVE_INFINITY
    }
    val bandBottom = if (showBand) prePregnancyKg!! else Double.POSITIVE_INFINITY
    val yMin = minOf(points.minOf { it.second }, bandBottom) - 1.0
    val yMax = maxOf(points.maxOf { it.second }, bandTop) + 1.0
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    val bandColor = Brand.Apricot.copy(alpha = 0.16f)
    val latest = weights.last()
    val summary = "Weight chart, ${weights.size} entries. Latest " +
        "${formatWeight(latest.weightKg, unitsMetric)} on " +
        LocalDate.ofEpochDay(latest.dateEpochDay).format(dateFmt) +
        if (showBand) ", with a typical gain band for comparison." else "."

    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(
                formatWeight(yMax - 1.0, unitsMetric),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.tabular(),
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
            if (showBand) {
                Text(
                    "shaded band: typical gain",
                    color = Brand.Apricot,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            Modifier.fillMaxWidth().height(180.dp)
                .semantics { contentDescription = summary }
        ) {
            val left = 8.dp.toPx()
            val right = size.width - 8.dp.toPx()
            val top = 8.dp.toPx()
            val bottom = size.height - 8.dp.toPx()
            fun x(week: Float): Float =
                left + (week - xMin) / (xMax - xMin) * (right - left)
            fun y(kg: Double): Float =
                bottom - ((kg - yMin) / (yMax - yMin)).toFloat() * (bottom - top)
            // Hairline grid.
            for (i in 0..3) {
                val gy = top + (bottom - top) * i / 3f
                drawLine(gridColor, Offset(left, gy), Offset(right, gy), strokeWidth = 1.dp.toPx())
            }
            // Current week marker.
            if (currentWeek.toFloat() in xMin..xMax) {
                drawLine(
                    Brand.RoseGold.copy(alpha = 0.35f),
                    Offset(x(currentWeek.toFloat()), top),
                    Offset(x(currentWeek.toFloat()), bottom),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            // Typical-gain band.
            if (showBand) {
                val band = Path()
                var week = 0
                while (week <= 42) {
                    val upper = prePregnancyKg!! +
                        BmiMath.expectedGainBandAtWeekKg(bmi!!, week).endInclusive
                    if (week == 0) band.moveTo(x(0f), y(upper))
                    else band.lineTo(x(week.toFloat()), y(upper))
                    week += 2
                }
                week = 42
                while (week >= 0) {
                    val lower = prePregnancyKg!! +
                        BmiMath.expectedGainBandAtWeekKg(bmi!!, week).start
                    band.lineTo(x(week.toFloat()), y(lower))
                    week -= 2
                }
                band.close()
                drawPath(band, bandColor)
            }
            // Her curve.
            if (points.size > 1) {
                val line = Path()
                points.forEachIndexed { index, point ->
                    if (index == 0) line.moveTo(x(point.first), y(point.second))
                    else line.lineTo(x(point.first), y(point.second))
                }
                drawPath(
                    line, Brand.RoseGold,
                    style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            points.forEachIndexed { index, point ->
                val isLatest = index == points.lastIndex
                drawCircle(
                    if (isLatest) Brand.Apricot else Brand.RoseGold,
                    radius = if (isLatest) 5.dp.toPx() else 3.5.dp.toPx(),
                    center = Offset(x(point.first), y(point.second)),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(
                "Week ${xMin.toInt()}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.tabular(),
                modifier = Modifier.weight(1f),
            )
            Text(
                "Week ${xMax.toInt()}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.tabular(),
            )
        }
    }
}

/**
 * Week-by-week timeline from the 46 week cards: trimester groups,
 * current week highlighted, tap a week to read its card in place.
 */
@Composable
private fun PregnancyTimelineSection(currentWeek: Int) {
    val groups = remember {
        listOf(
            "First trimester" to (1..13),
            "Second trimester" to (14..27),
            "Third trimester" to (28..42),
            "After your due date" to (43..46),
        )
    }
    var openGroup by rememberSaveable(currentWeek) {
        mutableStateOf(groups.indexOfFirst { currentWeek in it.second }.coerceAtLeast(0))
    }
    var expandedWeek by rememberSaveable { mutableStateOf<Int?>(null) }

    SectionCard("Week by week") {
        Text(
            "Every week of the journey, in order. Your current week is " +
                "marked — tap any week to read its card.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
        groups.forEachIndexed { groupIndex, (label, range) ->
            val isOpen = openGroup == groupIndex
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clip(Radius.Control)
                    .clickable { openGroup = if (isOpen) -1 else groupIndex }
                    .padding(vertical = 12.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription =
                            "$label, weeks ${range.first} to ${range.last}" +
                            if (isOpen) ", expanded" else ", collapsed"
                        role = Role.Button
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Eyebrow(label)
                Spacer(Modifier.weight(1f))
                Text(
                    "Weeks ${range.first}–${range.last}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    SelvaneIcons.ChevronDown,
                    contentDescription = null,
                    tint = Brand.RoseSoft,
                    modifier = Modifier.size(SelvaneIcons.IconSize),
                )
            }
            if (isOpen) {
                range.forEach { week ->
                    val card = WeekCards.forWeek(week)
                    val isCurrent = week == currentWeek
                    val isExpanded = expandedWeek == week
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(Radius.Control)
                            .background(
                                if (isCurrent) Brand.PlumDeep
                                else MaterialTheme.colorScheme.surface
                            )
                            .border(
                                1.dp,
                                if (isCurrent) Brand.RoseGold.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.outlineVariant,
                                Radius.Control,
                            )
                            .clickable {
                                expandedWeek = if (isExpanded) null else week
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .semantics(mergeDescendants = !isExpanded) {
                                contentDescription =
                                    "Week $week, ${card.title}" +
                                    (if (isCurrent) ", this week" else "") +
                                    if (isExpanded) ", expanded" else ", collapsed"
                                role = Role.Button
                            }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(8.dp).clip(CircleShape)
                                    .background(
                                        if (isCurrent) Brand.Apricot else Brand.MutedPlum
                                    )
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Week $week · ${card.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    card.sizeComparison.replaceFirstChar {
                                        it.uppercase()
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (isCurrent) {
                                Text(
                                    "This week",
                                    color = Brand.Apricot,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Icon(
                                SelvaneIcons.ChevronDown,
                                contentDescription = null,
                                tint = Brand.MutedPlum,
                                modifier = Modifier.size(SelvaneIcons.IconSize),
                            )
                        }
                        if (isExpanded) {
                            Spacer(Modifier.height(12.dp))
                            Eyebrow("Your baby")
                            Spacer(Modifier.height(8.dp))
                            Text(card.baby, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(16.dp))
                            Eyebrow("Your body")
                            Spacer(Modifier.height(8.dp))
                            Text(card.mom, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(16.dp))
                            Eyebrow("A gentle tip")
                            Spacer(Modifier.height(8.dp))
                            Text(card.tip, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            HairlineDivider()
        }
    }
}

/**
 * Baby names: original Selvane list with search, origin and kind
 * filters, favourites toggle and A-to-Z sort. Favourites persist via
 * the Repository; the list itself is bundled and works offline.
 */
@Composable
private fun BabyNamesSection(
    repo: Repository,
    favNames: List<app.cycleoffline.data.BabyNameFavoriteEntity>,
) {
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var origin by rememberSaveable { mutableStateOf("All origins") }
    var kind by rememberSaveable { mutableStateOf("All kinds") }
    var favouritesOnly by rememberSaveable { mutableStateOf(false) }
    var sortAscending by rememberSaveable { mutableStateOf(true) }
    val origins = remember {
        listOf("All origins") + Content.babyNames.map { it.origin }.distinct().sorted()
    }
    val kinds = listOf("All kinds", "Girl", "Boy", "Gender-neutral")
    val favouriteNames = remember(favNames) { favNames.map { it.name }.toSet() }
    val visible = remember(query, origin, kind, favouritesOnly, sortAscending, favouriteNames) {
        val filtered = Content.babyNames.filter { name ->
            (origin == "All origins" || name.origin == origin) &&
                (kind == "All kinds" || name.kind == kind) &&
                (!favouritesOnly || name.name in favouriteNames) &&
                (query.isBlank() ||
                    name.name.contains(query, ignoreCase = true) ||
                    name.meaning.contains(query, ignoreCase = true) ||
                    name.origin.contains(query, ignoreCase = true))
        }
        if (sortAscending) filtered.sortedBy { it.name.lowercase() }
        else filtered.sortedByDescending { it.name.lowercase() }
    }
    var showCount by remember(query, origin, kind, favouritesOnly, sortAscending) {
        mutableStateOf(20)
    }

    SectionCard("Baby names") {
        Text(
            "An original starter list of ${Content.babyNames.size} names. " +
                "Tap the heart to keep a favourite — favourites stay on this phone.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))
        SearchPill(query, { query = it }, "Search names and meanings")
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            origins.forEach { option ->
                SelvaneChip(option, selected = origin == option) { origin = option }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            kinds.forEach { option ->
                SelvaneChip(option, selected = kind == option) { kind = option }
            }
            SelvaneChip("Favourites only", selected = favouritesOnly) {
                favouritesOnly = !favouritesOnly
            }
            SelvaneChip(
                if (sortAscending) "Sort A to Z" else "Sort Z to A",
                selected = true,
            ) { sortAscending = !sortAscending }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(
                "${visible.size} ${if (visible.size == 1) "name" else "names"}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                modifier = Modifier.weight(1f).alignByBaseline(),
            )
            Text(
                "${favouriteNames.size} kept",
                color = Brand.RoseGold,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                modifier = Modifier.alignByBaseline(),
            )
        }
        Spacer(Modifier.height(8.dp))
        if (visible.isEmpty()) {
            Text(
                if (favouritesOnly && favouriteNames.isEmpty()) {
                    "No favourites yet. Tap the heart on any name and it will wait here."
                } else {
                    "No names match that search. Try a shorter search or another origin."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    query = ""
                    origin = "All origins"
                    kind = "All kinds"
                    favouritesOnly = false
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Clear filters") }
        } else {
            visible.take(showCount).forEach { name ->
                val fav = name.name in favouriteNames
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(name.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${name.origin} · ${name.kind} · ${name.meaning}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .clickable {
                                scope.launch {
                                    repo.toggleBabyName(name.name, name.origin, !fav)
                                }
                            }
                            .semantics {
                                contentDescription = if (fav) {
                                    "Remove ${name.name} from favourites"
                                } else {
                                    "Keep ${name.name} as a favourite"
                                }
                                role = Role.Button
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (fav) SelvaneIcons.Heart else SelvaneIcons.HeartOutline,
                            contentDescription = null,
                            tint = Brand.RoseGold,
                            modifier = Modifier.size(SelvaneIcons.IconSize),
                        )
                    }
                }
                HairlineDivider()
            }
            if (visible.size > showCount) {
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showCount += 20 },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text("Show more names (${visible.size - showCount} left)")
                }
            }
        }
    }
}

/** A letter as shown: Repository row (legacy overlay shown only until migrated). */
private data class LetterView(
    val id: Long,
    val title: String,
    val body: String,
    val createdEpochDay: Long,
    val photoFile: File?,
)

private fun letterPhotoDir(context: Context): File =
    File(context.filesDir, "letter_photos").apply { mkdirs() }

/** Decode a letter photo downsampled for a thumbnail; null if unreadable. */
private fun decodeLetterThumbnail(file: File): androidx.compose.ui.graphics.ImageBitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, options)?.asImageBitmap()
    }.getOrNull()

private fun decodeOverlay(encoded: String?): String? = encoded?.let {
    runCatching {
        String(android.util.Base64.decode(it, android.util.Base64.NO_WRAP), Charsets.UTF_8)
    }.getOrNull()
}

/**
 * Letters to the baby: write, edit, attach a photo from the system
 * picker (copied into app-private storage via Repository.copyLetterPhoto,
 * stored as photoLocalPath so encrypted backup/delete cover it), remove
 * photo or letter with confirmation. Everything stays on this phone.
 * Edits/photos written by the old prefs overlay are migrated into Room
 * once, on first sight, and the overlay keys are then cleared.
 */
@Composable
private fun LettersSection(repo: Repository, letters: List<LetterEntity>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember {
        context.getSharedPreferences(PregnancyToolsPrefs.NAME, Context.MODE_PRIVATE)
    }
    var overlayVersion by remember { mutableStateOf(0) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var draftPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var removeExistingPhoto by rememberSaveable { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var letterToDelete by remember { mutableStateOf<LetterView?>(null) }
    var photoToRemove by remember { mutableStateOf<LetterView?>(null) }

    // One-time overlay -> Room migration. The overlay was display truth
    // before updateLetter/photoLocalPath existed, so its title/body/photo
    // win; keys are cleared as each letter is migrated.
    LaunchedEffect(letters) {
        letters.forEach { letter ->
            val overlayTitle = decodeOverlay(
                prefs.getString(PregnancyToolsPrefs.letterTitleKey(letter.id), null)
            )
            val overlayBody = decodeOverlay(
                prefs.getString(PregnancyToolsPrefs.letterBodyKey(letter.id), null)
            )
            val overlayPhoto = prefs.getString(
                PregnancyToolsPrefs.letterPhotoKey(letter.id), null,
            )?.let { File(letterPhotoDir(context), it) }?.takeIf { it.isFile }
            if (overlayTitle != null || overlayBody != null || overlayPhoto != null) {
                val oldPhoto = letter.photoLocalPath
                repo.updateLetter(
                    id = letter.id,
                    title = overlayTitle ?: letter.title,
                    body = overlayBody ?: letter.body,
                    photoLocalPath = overlayPhoto?.absolutePath,
                )
                if (overlayPhoto != null && oldPhoto != null &&
                    oldPhoto != overlayPhoto.absolutePath
                ) {
                    withContext(Dispatchers.IO) { File(oldPhoto).delete() }
                }
                prefs.edit()
                    .remove(PregnancyToolsPrefs.letterTitleKey(letter.id))
                    .remove(PregnancyToolsPrefs.letterBodyKey(letter.id))
                    .remove(PregnancyToolsPrefs.letterPhotoKey(letter.id))
                    .apply()
                overlayVersion++
            }
        }
    }
    val views = remember(letters, overlayVersion) {
        letters.map { letter ->
            val photoName = prefs.getString(
                PregnancyToolsPrefs.letterPhotoKey(letter.id), null,
            )
            val overlayPhoto = photoName?.let { File(letterPhotoDir(context), it) }
                ?.takeIf { it.isFile }
            val entityPhoto = (letter.photoLocalPath ?: letter.photoUri)
                ?.takeIf { it.startsWith("/") }
                ?.let { File(it) }
                ?.takeIf { it.isFile }
            LetterView(
                id = letter.id,
                title = decodeOverlay(
                    prefs.getString(PregnancyToolsPrefs.letterTitleKey(letter.id), null)
                ) ?: letter.title,
                body = decodeOverlay(
                    prefs.getString(PregnancyToolsPrefs.letterBodyKey(letter.id), null)
                ) ?: letter.body,
                createdEpochDay = letter.createdEpochDay,
                photoFile = overlayPhoto ?: entityPhoto,
            )
        }
    }
    val editingView = views.firstOrNull { it.id == editingId }
    val draftPhoto = draftPhotoPath?.let { File(it) }?.takeIf { it.isFile }
    val formPhoto = draftPhoto ?: editingView?.photoFile?.takeUnless { removeExistingPhoto }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copiedPath = repo.copyLetterPhoto(context, uri)
                val copied = copiedPath?.let { File(it) }
                    ?.takeIf { it.isFile && decodeLetterThumbnail(it) != null }
                if (copied == null) {
                    // Not really an image (or copy failed): remove the copy.
                    copiedPath?.let { path ->
                        withContext(Dispatchers.IO) { File(path).delete() }
                    }
                    photoError = "That photo could not be added. Try another one."
                } else {
                    // Replacing a draft photo: the old copy is ours to remove.
                    draftPhoto?.let { old ->
                        if (old.absolutePath != copied.absolutePath) {
                            withContext(Dispatchers.IO) { old.delete() }
                        }
                    }
                    draftPhotoPath = copied.absolutePath
                    removeExistingPhoto = false
                    photoError = null
                }
            }
        }
    }

    fun clearForm(deleteDraft: Boolean) {
        if (deleteDraft) {
            draftPhoto?.let { file -> scope.launch(Dispatchers.IO) { file.delete() } }
        }
        editingId = null
        title = ""
        body = ""
        draftPhotoPath = null
        removeExistingPhoto = false
        photoError = null
    }

    SectionCard("Letters to my baby") {
        Text(
            "A few lines tonight become a keepsake later. Letters and " +
                "photos stay only on this phone.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(16.dp))
        Eyebrow(if (editingId == null) "Write a letter" else "Edit letter")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            title, { title = it }, label = { Text("Title") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            body, { body = it }, label = { Text("Dear baby…") },
            modifier = Modifier.fillMaxWidth(), minLines = 3,
        )
        Spacer(Modifier.height(12.dp))
        if (formPhoto != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val thumbnail = remember(formPhoto.absolutePath, formPhoto.lastModified()) {
                    decodeLetterThumbnail(formPhoto)
                }
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail,
                        contentDescription = "Photo attached to this letter",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(72.dp).clip(Radius.Control),
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        "Photo attached",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        "Copied into Selvane's private storage on this phone.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Change photo") }
                TextButton(
                    onClick = {
                        if (draftPhoto != null) {
                            val file = draftPhoto
                            draftPhotoPath = null
                            scope.launch(Dispatchers.IO) { file.delete() }
                        } else {
                            removeExistingPhoto = true
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Remove photo") }
            }
        } else {
            OutlinedButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Add a photo") }
        }
        photoError?.let { message ->
            Spacer(Modifier.height(8.dp))
            Text(
                message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(16.dp))
        RosePillButton(
            if (editingId == null) "Save letter" else "Save changes",
            enabled = body.isNotBlank(),
        ) {
            val cleanTitle = title.trim().ifBlank { "A letter" }
            val cleanBody = body.trim()
            val editId = editingId
            val photoToAttach = draftPhoto
            scope.launch {
                if (editId != null) {
                    val oldPhoto = editingView?.photoFile
                    repo.updateLetter(
                        id = editId,
                        title = cleanTitle,
                        body = cleanBody,
                        photoLocalPath = photoToAttach?.absolutePath,
                        clearPhoto = removeExistingPhoto && photoToAttach == null,
                    )
                    // Replaced/removed photo copy is ours to delete.
                    if (oldPhoto != null &&
                        (photoToAttach != null || removeExistingPhoto) &&
                        oldPhoto.absolutePath != photoToAttach?.absolutePath
                    ) {
                        withContext(Dispatchers.IO) { oldPhoto.delete() }
                    }
                    prefs.edit()
                        .remove(PregnancyToolsPrefs.letterTitleKey(editId))
                        .remove(PregnancyToolsPrefs.letterBodyKey(editId))
                        .remove(PregnancyToolsPrefs.letterPhotoKey(editId))
                        .apply()
                    overlayVersion++
                } else {
                    // Returns the new id; the photo path rides on the row,
                    // so backup and delete cover it with no overlay.
                    repo.addLetter(
                        cleanTitle, cleanBody,
                        photoLocalPath = photoToAttach?.absolutePath,
                    )
                }
            }
            clearForm(deleteDraft = false)
        }
        if (editingId != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = { clearForm(deleteDraft = true) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Cancel editing") }
        }

        Spacer(Modifier.height(20.dp))
        if (views.isEmpty()) {
            Text(
                "No letters yet. The first one can be two lines long.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            Eyebrow("Your letters")
            Spacer(Modifier.height(12.dp))
            views.forEach { letter ->
                Row(verticalAlignment = Alignment.Top) {
                    val photo = letter.photoFile
                    if (photo != null) {
                        val thumbnail = remember(photo.absolutePath, photo.lastModified()) {
                            decodeLetterThumbnail(photo)
                        }
                        if (thumbnail != null) {
                            Image(
                                bitmap = thumbnail,
                                contentDescription = "Photo with ${letter.title}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(72.dp).clip(Radius.Control),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(letter.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            LocalDate.ofEpochDay(letter.createdEpochDay).format(dateFmt),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(letter.body, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            // Discard any unsaved draft photo before switching.
                            draftPhoto?.let { file ->
                                scope.launch(Dispatchers.IO) { file.delete() }
                            }
                            editingId = letter.id
                            title = letter.title
                            body = letter.body
                            draftPhotoPath = null
                            removeExistingPhoto = false
                            photoError = null
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Edit") }
                    if (letter.photoFile != null) {
                        TextButton(
                            onClick = { photoToRemove = letter },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Remove photo") }
                    }
                    TextButton(
                        onClick = { letterToDelete = letter },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
                HairlineDivider()
                Spacer(Modifier.height(12.dp))
            }
            Text(
                "Keepsake export: all your letters as one formatted text, " +
                    "shared or saved wherever you choose. Photos stay in " +
                    "the app, and nothing leaves the phone until you tap.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    val keepsake = WeekCards.lettersKeepsakeText(
                        views.sortedBy { it.createdEpochDay }.map { letter ->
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
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Share letters keepsake") }
        }
    }

    letterToDelete?.let { letter ->
        AlertDialog(
            onDismissRequest = { letterToDelete = null },
            title = { Text("Delete this letter") },
            text = {
                Text(
                    "“${letter.title}” and its photo will be removed from " +
                        "this phone. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val photo = letter.photoFile
                        scope.launch {
                            repo.deleteLetter(letter.id)
                            prefs.edit()
                                .remove(PregnancyToolsPrefs.letterTitleKey(letter.id))
                                .remove(PregnancyToolsPrefs.letterBodyKey(letter.id))
                                .remove(PregnancyToolsPrefs.letterPhotoKey(letter.id))
                                .apply()
                            if (photo != null) {
                                withContext(Dispatchers.IO) { photo.delete() }
                            }
                            overlayVersion++
                        }
                        if (editingId == letter.id) clearForm(deleteDraft = true)
                        letterToDelete = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Delete letter", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { letterToDelete = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Keep letter") }
            },
        )
    }
    photoToRemove?.let { letter ->
        AlertDialog(
            onDismissRequest = { photoToRemove = null },
            title = { Text("Remove this photo") },
            text = {
                Text(
                    "The photo copy kept with “${letter.title}” will be " +
                        "removed from this phone. The letter itself stays, " +
                        "and your original photo is untouched."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val photo = letter.photoFile
                        scope.launch {
                            repo.updateLetter(
                                id = letter.id, title = letter.title,
                                body = letter.body, clearPhoto = true,
                            )
                            prefs.edit()
                                .remove(PregnancyToolsPrefs.letterPhotoKey(letter.id))
                                .apply()
                            if (photo != null) {
                                withContext(Dispatchers.IO) { photo.delete() }
                            }
                            overlayVersion++
                        }
                        photoToRemove = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Remove photo", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { photoToRemove = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Keep photo") }
            },
        )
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
    initialConsult: Boolean = false,
    onConsultClosed: () -> Unit = {},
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
    var showConsult by rememberSaveable(initialConsult) { mutableStateOf(initialConsult) }
    // Wave E long articles + guides.
    var openArticle by remember { mutableStateOf<LongArticle?>(null) }
    var savedArticleIds by remember { mutableStateOf(SavedArticlesPrefs.load(context)) }
    var articleCategory by remember { mutableStateOf("All") }
    var expandedGuide by remember { mutableStateOf<String?>(null) }

    val savedStoryIds = remember(savedStories) { savedStories.map { it.storyId }.toSet() }
    val categories = remember(allStories) {
        (listOf("All", "Saved") +
            Content.articles.map { it.category } +
            allStories.map { it.category }).distinct()
    }
    val visible = Content.articles.filter { article ->
        val inCategory = when (category) {
            // Postpartum/baby have no legacy mode key: show the library.
            "All" -> settings.mode.key in article.modes ||
                settings.mode == Mode.POSTPARTUM || settings.mode == Mode.BABY
            "Saved" -> states.any { it.articleId == article.id && it.saved }
            else -> article.category.equals(category, ignoreCase = true)
        }
        inCategory && (query.isBlank() ||
            article.title.contains(query, true) || article.category.contains(query, true))
    }
    val visibleStories = remember(allStories, category, query, settings.mode, savedStoryIds) {
        allStories.filter { story ->
            val inCategory = when (category) {
                "All" -> settings.mode.key in story.modes ||
                    settings.mode == Mode.POSTPARTUM || settings.mode == Mode.BABY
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
            onBack = { showConsult = false; onConsultClosed() },
        )
        return
    }

    openArticle?.let { article ->
        ArticleReader(
            article = article,
            related = Articles.related(article),
            saved = article.id in savedArticleIds,
            onToggleSaved = {
                savedArticleIds = if (article.id in savedArticleIds)
                    savedArticleIds - article.id else savedArticleIds + article.id
                SavedArticlesPrefs.save(context, savedArticleIds)
            },
            onOpenRelated = { openArticle = it },
            onPhaseTag = { tag ->
                articleCategory = "All"
                query = phaseTagLabel(tag)
                openArticle = null
            },
            onBack = { openArticle = null },
        )
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.tab_discover),
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when (settings.mode) {
                    Mode.POSTPARTUM -> "Recovery reading, guides and quick stories, kept on this phone"
                    Mode.BABY -> "Baby reading, guides and quick stories, kept on this phone"
                    else -> "Articles, guides and ${allStories.size} quick stories, kept on this phone"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge.tabular(),
            )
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
        // Wave E long articles: search + category filter + saved shelf,
        // opening the full reader. Phase-relevant reading sorts first.
        item {
            Spacer(Modifier.height(Space.Lg))
            Eyebrow(
                stringResource(R.string.discover_articles) +
                    " · ${Articles.all.size} long reads",
            )
            Spacer(Modifier.height(Space.Sm))
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.Sm),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                (listOf("All", "Saved") + Articles.categories).forEach { c ->
                    SelvaneChip(c, selected = articleCategory == c) {
                        articleCategory = c
                    }
                }
            }
            Spacer(Modifier.height(Space.Xs))
        }
        val phaseTagForMode = when (settings.mode) {
            Mode.PREGNANCY -> "pregnancy"
            Mode.POSTPARTUM -> "postpartum"
            Mode.TTC -> "ttc"
            Mode.BABY -> "postpartum"
            Mode.PERIOD -> "period"
        }
        val visibleArticles = Articles.search(query)
            .filter { article ->
                when (articleCategory) {
                    "All" -> true
                    "Saved" -> article.id in savedArticleIds
                    else -> article.category.equals(articleCategory, ignoreCase = true)
                }
            }
            .sortedByDescending { phaseTagForMode in it.phaseTags }
        if (visibleArticles.isEmpty()) {
            item {
                EmptyState(
                    if (articleCategory == "Saved") "No saved articles yet"
                    else "No articles match",
                    if (articleCategory == "Saved")
                        "Save an article from its reader and it will wait for you here, offline."
                    else "Try another search or category — every article here is bundled in the app.",
                )
                Spacer(Modifier.height(Space.Md))
            }
        } else {
            items(visibleArticles, key = { "article-" + it.id }) { article ->
                ArticleRow(article = article, onClick = { openArticle = article })
            }
        }
        // Wave E guides shelf: short step-by-step cards, one open at a time.
        val visibleGuides = Guides.search(query)
        if (visibleGuides.isNotEmpty()) {
            item {
                Spacer(Modifier.height(Space.Lg))
                Eyebrow(
                    stringResource(R.string.discover_guides) +
                        " · ${visibleGuides.size} step-by-step",
                )
                Spacer(Modifier.height(Space.Sm))
            }
            items(visibleGuides, key = { "guide-" + it.id }) { guide ->
                GuideCardView(
                    guide = guide,
                    expanded = expandedGuide == guide.id,
                    onToggle = {
                        expandedGuide = if (expandedGuide == guide.id) null else guide.id
                    },
                )
                Spacer(Modifier.height(Space.Sm))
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
    exploreMode: Boolean = false,
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val liked by repo.affirmationState.collectAsState(initial = emptyList())
    val realHabits by repo.habits.collectAsState(initial = emptyList())
    val demoHabits by repo.habitsIncludingDemo.collectAsState(initial = emptyList())
    val habits = if (exploreMode) demoHabits else realHabits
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
    var affirmationSeenDays by remember {
        mutableStateOf(ReminderPreferences.affirmationSeenDays(context))
    }
    var editingHabit by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var deletingHabit by remember { mutableStateOf<Pair<Long, String>?>(null) }
    // Seeing today's affirmation counts, kindly: record once per open.
    LaunchedEffect(Unit) {
        ReminderPreferences.recordAffirmationSeen(context)
        affirmationSeenDays = ReminderPreferences.affirmationSeenDays(context)
    }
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
                        Spacer(Modifier.height(Space.Xs))
                        Text(
                            AffirmationStreak.message(
                                affirmationSeenDays, LocalDate.now(),
                            ),
                            color = Brand.Apricot,
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                        )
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
                            Text(
                                habit.name, style = MaterialTheme.typography.bodyLarge,
                                color = if (done) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { editingHabit = habit.id to habit.name },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Edit", style = MaterialTheme.typography.labelMedium) }
                            TextButton(
                                onClick = { deletingHabit = habit.id to habit.name },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    "Delete",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Expanded habit options: one tap adds, completion persists
                // in habit history like every other habit.
                val habitSuggestions = listOf(
                    "Drink a glass of water", "Ten-minute walk", "Vitamins",
                    "Stretch before bed", "Lights out by ten", "Morning daylight",
                    "Pelvic floor set", "Write one line", "No phone for an hour",
                    "Eat a proper breakfast",
                ).filter { suggestion ->
                    habits.none { it.name.equals(suggestion, ignoreCase = true) }
                }
                if (habitSuggestions.isNotEmpty()) {
                    Text(
                        "Small rituals to try",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Space.Xs))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        habitSuggestions.forEach { suggestion ->
                            SelvaneChip(suggestion, selected = false) {
                                scope.launch { repo.addHabit(suggestion) }
                            }
                        }
                    }
                    Spacer(Modifier.height(Space.Sm))
                }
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
                    sub = "${YogaUnits.all.size} short units · with cautions",
                    modifier = Modifier.weight(1f),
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
                YogaUnitsPanel(settings = settings)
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

    editingHabit?.let { (habitId, habitName) ->
        var draft by remember(habitId) { mutableStateOf(habitName) }
        AlertDialog(
            onDismissRequest = { editingHabit = null },
            title = { Text("Edit habit") },
            text = {
                OutlinedTextField(
                    draft, { draft = it.take(80) },
                    label = { Text("Habit") },
                    singleLine = true,
                    shape = Radius.Control,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch { repo.renameHabit(habitId, draft) }
                        editingHabit = null
                    },
                    enabled = draft.isNotBlank(),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingHabit = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Cancel") }
            },
        )
    }
    deletingHabit?.let { (habitId, habitName) ->
        AlertDialog(
            onDismissRequest = { deletingHabit = null },
            title = { Text("Delete this habit?") },
            text = {
                Text(
                    "\u201C$habitName\u201D and its completion history will be " +
                        "removed from this phone. Nothing else changes.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch { repo.deleteHabit(habitId) }
                        deletingHabit = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = { deletingHabit = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Keep it") }
            },
        )
    }
}

/** Wave C yoga units: tag-filtered list, pose-by-pose timer and cautions. */
@Composable
private fun YogaUnitsPanel(settings: Settings) {
    val defaultTag = remember(settings.mode, settings.dueEpochDay) {
        when (settings.mode) {
            Mode.POSTPARTUM, Mode.BABY -> "postpartum"
            Mode.PREGNANCY -> {
                val weeks = settings.dueEpochDay?.let { due ->
                    ((280 - (due - LocalDate.now().toEpochDay())) / 7).toInt()
                } ?: 20
                when {
                    weeks < 14 -> "trimester1"
                    weeks < 28 -> "trimester2"
                    else -> "trimester3"
                }
            }
            Mode.TTC -> "follicular"
            Mode.PERIOD -> "menstrual"
        }
    }
    var tag by remember(defaultTag) { mutableStateOf(defaultTag) }
    var openUnitId by remember { mutableStateOf<String?>(null) }
    var poseIndex by remember { mutableStateOf(0) }
    var secondsLeft by remember { mutableStateOf(0) }
    var timerRunning by remember { mutableStateOf(false) }

    fun tagLabel(t: String): String = when (t) {
        "trimester1" -> "First trimester"
        "trimester2" -> "Second trimester"
        "trimester3" -> "Third trimester"
        "menstrual" -> "Period days"
        "follicular" -> "Building phase"
        "ovulation" -> "Fertile window"
        "luteal" -> "Luteal phase"
        "postpartum" -> "Postpartum"
        else -> t
    }

    LaunchedEffect(timerRunning, secondsLeft) {
        if (timerRunning && secondsLeft > 0) {
            delay(1000)
            secondsLeft -= 1
            if (secondsLeft == 0) timerRunning = false
        }
    }

    PlumCard {
        Eyebrow("Gentle yoga · ${YogaUnits.all.size} units")
        Spacer(Modifier.height(Space.Sm))
        Text(
            "Gentle movement and breathing, not medical treatment. Every " +
                "pose carries its caution — stop with pain, dizziness, " +
                "bleeding, fluid loss or reduced baby movements, and " +
                "contact a clinician.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(Space.Md))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Space.Xs),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            YogaUnits.tags.forEach { t ->
                SelvaneChip(tagLabel(t), selected = tag == t) {
                    tag = t
                    openUnitId = null
                    timerRunning = false
                }
            }
        }
        Spacer(Modifier.height(Space.Md))
        YogaUnits.forTag(tag).forEach { unit ->
            YogaUnitRow(
                unit = unit,
                expanded = openUnitId == unit.id,
                poseIndex = poseIndex,
                secondsLeft = secondsLeft,
                timerRunning = timerRunning,
                onToggle = {
                    if (openUnitId == unit.id) {
                        openUnitId = null
                        timerRunning = false
                    } else {
                        openUnitId = unit.id
                        poseIndex = 0
                        secondsLeft = unit.poses.firstOrNull()?.seconds ?: 0
                        timerRunning = false
                    }
                },
                onPose = { index ->
                    poseIndex = index
                    secondsLeft = unit.poses.getOrNull(index)?.seconds ?: 0
                    timerRunning = false
                },
                onTimerToggle = {
                    if (secondsLeft == 0) {
                        secondsLeft = unit.poses.getOrNull(poseIndex)?.seconds ?: 0
                    }
                    timerRunning = !timerRunning
                },
            )
            Spacer(Modifier.height(Space.Sm))
        }
    }
}

@Composable
private fun YogaUnitRow(
    unit: YogaUnit,
    expanded: Boolean,
    poseIndex: Int,
    secondsLeft: Int,
    timerRunning: Boolean,
    onToggle: () -> Unit,
    onPose: (Int) -> Unit,
    onTimerToggle: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .clip(Radius.Card)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(Space.Card),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggle)
                .semantics(mergeDescendants = true) {
                    contentDescription =
                        if (expanded) "Collapse ${unit.title}" else "Open ${unit.title}"
                    role = Role.Button
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(unit.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${unit.minutes} minutes · ${unit.poses.size} poses",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
            }
            Icon(
                SelvaneIcons.ChevronDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(SelvaneIcons.IconSize),
            )
        }
        if (expanded) {
            val pose = unit.poses.getOrNull(poseIndex) ?: unit.poses.first()
            Spacer(Modifier.height(Space.Md))
            Eyebrow("Pose ${poseIndex + 1} of ${unit.poses.size}")
            Spacer(Modifier.height(Space.Xs))
            Text(pose.name, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(Space.Xs))
            Text(pose.instruction, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(Space.Sm))
            Text(
                "Caution: ${pose.caution}",
                color = Brand.Apricot,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Space.Md))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Space.Sm),
            ) {
                Text(
                    "${secondsLeft / 60}:${"%02d".format(secondsLeft % 60)}",
                    style = MaterialTheme.typography.headlineMedium.tabular(),
                    modifier = Modifier.weight(1f),
                )
                SelvaneChip(
                    if (timerRunning) "Pause" else "Start timer",
                    selected = timerRunning,
                ) { onTimerToggle() }
            }
            Spacer(Modifier.height(Space.Sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Space.Sm)) {
                TextButton(
                    onClick = { onPose((poseIndex - 1).coerceAtLeast(0)) },
                    enabled = poseIndex > 0,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Previous pose") }
                TextButton(
                    onClick = {
                        onPose((poseIndex + 1).coerceAtMost(unit.poses.lastIndex))
                    },
                    enabled = poseIndex < unit.poses.lastIndex,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Next pose") }
            }
            Spacer(Modifier.height(Space.Sm))
            unit.poses.forEachIndexed { index, p ->
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onPose(index) }
                        .padding(vertical = Space.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}. ${p.name}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (index == poseIndex) Brand.RoseSoft
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${p.seconds}s",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                }
            }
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
