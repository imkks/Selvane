package app.cycleoffline.ui

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.rotate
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
import app.cycleoffline.data.Articles
import app.cycleoffline.data.Blog
import app.cycleoffline.data.BlogCategory
import app.cycleoffline.data.DailyContent
import app.cycleoffline.data.ReadingPath
import app.cycleoffline.data.ReadingPaths
import app.cycleoffline.data.ReadingStatePrefs
import app.cycleoffline.data.ConsultGuide
import app.cycleoffline.data.GuideCard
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

/** Plain section heading — the distilled screens spend no eyebrows. */
@Composable
private fun SectionHeading(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge)
}

/** One slim navigation row: title, optional quiet meta, chevron-right. */
@Composable
private fun SlimNavRow(
    title: String,
    meta: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = Space.Sm)
            .semantics(mergeDescendants = true) {
                contentDescription = title
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            if (meta != null) {
                Spacer(Modifier.height(Space.Xxs))
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.size(Space.Sm))
        ChevronRight()
    }
    HairlineDivider()
}

/** "See all" / "+ N more" quiet expander row. */
@Composable
private fun SeeAllRow(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = Space.Sm)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleMedium,
            color = Brand.RoseSoft,
            modifier = Modifier.weight(1f),
        )
        ChevronRight()
    }
}

/** The consult entry, distilled to a single row. */
@Composable
private fun AskSelvaneRow(onOpen: () -> Unit) {
    SlimNavRow("Ask Selvane — questions at 2am", onClick = onOpen)
}

/** Three drawn dots for overflow buttons — never a text glyph. */
@Composable
private fun MoreDots() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(3) {
            Box(
                Modifier.size(4.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant),
            )
        }
    }
}

@Composable
private fun OverflowButton(description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) { MoreDots() }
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
 * Discover as visual decks, not a blog list (Keshav: cards like insta,
 * swipe the content as status). Header, quiet search, today's read as
 * a full-width visual card, then swipeable decks: continue reading,
 * one deck per blog category (mode-aware order, everything browsable
 * in every mode), reading paths, today gently (affirmation, plus the
 * pregnancy daily note when a due date makes it real), stories,
 * guides, saved and recently read. Opening an article starts its
 * status-card deck; the full one-pane article is one tap from there.
 * Search and the see-all views stay calm list rows for scanning.
 */
@Composable
fun DiscoverScreen(
    repo: Repository,
    settings: Settings,
    initialConsult: Boolean = false,
    onConsultClosed: () -> Unit = {},
    initialArticleId: String? = null,
    onInitialArticleConsumed: () -> Unit = {},
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    onWellbeing: () -> Unit,
    onReaderOpenChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val states by repo.articleState.collectAsState(initial = emptyList())
    val savedStories by repo.savedStories.collectAsState(initial = emptyList())
    val allStories = remember { ResourcePacks.stories(context) }
    var query by remember { mutableStateOf("") }
    var openStory by remember { mutableStateOf<StoryGuide?>(null) }
    var showConsult by rememberSaveable(initialConsult) { mutableStateOf(initialConsult) }
    var openArticle by remember { mutableStateOf<LongArticle?>(null) }
    // Cards first; the full article is the secondary read.
    var readingFull by remember { mutableStateOf(false) }
    // Related-article trail: back from a related article returns to
    // the article it was opened from, not all the way to the decks.
    var articleHistory by remember { mutableStateOf<List<LongArticle>>(emptyList()) }
    var savedArticleIds by remember { mutableStateOf(SavedArticlesPrefs.load(context)) }
    // Exact phase filter from an article's "More on …" link: a slug
    // held as state, never typed into the search box.
    var phaseFilter by remember { mutableStateOf<String?>(null) }
    var openGuide by remember { mutableStateOf<GuideCard?>(null) }
    var expandedSearchGroups by remember(query) { mutableStateOf<Set<String>>(emptySet()) }
    // See-all views behind the decks: "saved" / "stories" / "guides",
    // a whole category, or one reading path. Null is the deck home.
    var subView by remember { mutableStateOf<String?>(null) }
    var categoryView by remember { mutableStateOf<BlogCategory?>(null) }
    var pathView by remember { mutableStateOf<ReadingPath?>(null) }
    var listVisibleCount by remember(subView, categoryView, pathView, phaseFilter) {
        mutableStateOf(20)
    }
    // Local reading state: progress, recent order, gentle streak.
    var progressMap by remember {
        mutableStateOf(ReadingStatePrefs.loadProgress(context))
    }
    var recentIds by remember { mutableStateOf(ReadingStatePrefs.loadRecent(context)) }
    var streak by remember { mutableStateOf(ReadingStatePrefs.streakDays(context)) }
    fun refreshReadingState() {
        progressMap = ReadingStatePrefs.loadProgress(context)
        recentIds = ReadingStatePrefs.loadRecent(context)
        streak = ReadingStatePrefs.streakDays(context)
    }

    val savedStoryIds = remember(savedStories) { savedStories.map { it.storyId }.toSet() }
    // Mode-relevant story categories, most relevant first. No story is
    // tagged postpartum/baby, so those modes fall back to this curated
    // set (feeding, mood, nourishment…) — never all 221, never acne.
    val storyCategoryPriority = when (settings.mode) {
        Mode.PERIOD -> listOf(
            "Menstrual Health", "Mental Health", "Emotional Wellness",
            "Nutrition", "Hydration", "Intimacy & Relationships",
            "Body & Intimate Health", "Personal Development",
            "Birth Control", "Fertility",
        )
        Mode.TTC -> listOf(
            "Fertility", "Menstrual Health", "Mental Health",
            "Emotional Wellness", "Nutrition", "Hydration",
            "Intimacy & Relationships", "Pregnancy Test", "Pregnancy",
            "Personal Development",
        )
        Mode.PREGNANCY -> listOf(
            "Pregnancy", "Birth Preparation", "Breastfeeding",
            "Mental Health", "Emotional Wellness", "Nutrition",
            "Hydration", "Intimacy & Relationships",
            "Body & Intimate Health", "Personal Development",
        )
        Mode.POSTPARTUM -> listOf(
            "Breastfeeding", "Mental Health", "Emotional Wellness",
            "Nutrition", "Hydration", "Intimacy & Relationships",
            "Body & Intimate Health", "Personal Development",
        )
        Mode.BABY -> listOf(
            "Breastfeeding", "Mental Health", "Emotional Wellness",
            "Nutrition", "Hydration", "Intimacy & Relationships",
            "Personal Development",
        )
    }
    val storyPool = remember(allStories, settings.mode) {
        if (settings.mode == Mode.POSTPARTUM || settings.mode == Mode.BABY) {
            allStories.filter { it.category in storyCategoryPriority }
        } else {
            allStories.filter { settings.mode.key in it.modes }
        }
    }
    // Deck order: popular first, then mode-category relevance; skin
    // and weight stories never lead the deck even when flagged popular.
    val deckStories = remember(storyPool, storyCategoryPriority) {
        storyPool.sortedWith(
            compareBy<StoryGuide> {
                if (it.category in setOf(
                        "Acne Management", "Skincare", "Facial Yoga", "Weight Loss",
                    )
                ) {
                    1
                } else {
                    0
                }
            }.thenBy { if (it.popular) 0 else 1 }
                .thenBy {
                    storyCategoryPriority.indexOf(it.category)
                        .let { i -> if (i < 0) Int.MAX_VALUE else i }
                },
        )
    }
    val searching = query.isNotBlank()
    // Searching is global: anything in the corpus is findable by name,
    // whatever the mode; mode-relevant hits simply rank first.
    val searchArticles = if (searching) {
        Blog.orderedFor(settings.mode.key, Articles.search(query))
    } else {
        emptyList()
    }
    val searchStories = if (searching) {
        val poolIds = storyPool.map { it.id }.toSet()
        allStories.filter { story ->
            story.title.contains(query, true) ||
                story.category.contains(query, true) ||
                story.slides.any { it.text.contains(query, true) }
        }.sortedByDescending { it.id in poolIds }
    } else {
        emptyList()
    }
    val searchGuides = if (searching) Guides.search(query) else emptyList()

    val todaysRead = remember(settings.mode) { Blog.todaysRead(settings.mode.key) }
    val categoryOrder = remember(settings.mode) {
        Blog.preferredCategories(settings.mode.key).filter { it in Blog.categories }
    }
    val articleById = remember { Articles.all.associateBy { it.id } }
    val continueReading = remember(progressMap, recentIds) {
        val recentRank = recentIds.withIndex().associate { it.value to it.index }
        Articles.all
            .filter { article ->
                val progress = progressMap[article.id] ?: 0f
                progress > 0.02f && progress < 0.95f
            }
            .sortedBy { recentRank[it.id] ?: Int.MAX_VALUE }
    }
    val recentlyRead = remember(recentIds, continueReading) {
        val continuing = continueReading.map { it.id }.toSet()
        recentIds.mapNotNull { articleById[it] }
            .filter { it.id !in continuing }
            .take(10)
    }
    val savedArticles = remember(savedArticleIds, recentIds) {
        val recentRank = recentIds.withIndex().associate { it.value to it.index }
        savedArticleIds.mapNotNull { articleById[it] }
            .sortedWith(
                compareBy<LongArticle> { recentRank[it.id] ?: Int.MAX_VALUE }
                    .thenBy { it.title },
            )
    }
    val savedStoryList = remember(allStories, savedStoryIds) {
        allStories.filter { it.id in savedStoryIds }
    }
    // Today, gently: the affirmation rotates by date; the daily note
    // joins only in pregnancy, where the due date makes the day real
    // (Discover has no cycle phase, and none is invented here).
    val todayEpochDay = LocalDate.now().toEpochDay()
    val affirmation = remember(todayEpochDay) {
        Content.affirmations.takeIf { it.isNotEmpty() }?.let { list ->
            list[((todayEpochDay % list.size) + list.size).toInt() % list.size]
        }
    }
    val dailyNote = remember(settings.mode, settings.dueEpochDay, todayEpochDay) {
        val due = settings.dueEpochDay
        if (settings.mode == Mode.PREGNANCY && due != null) {
            val day = (280 - (due - todayEpochDay) + 1).toInt().coerceIn(1, 294)
            DailyContent.pregnancyDay(day)
        } else {
            null
        }
    }

    fun clearSubViews() {
        subView = null
        categoryView = null
        pathView = null
        phaseFilter = null
    }

    // One-pane reading: App hides the bottom tab bar while any reader
    // (article, story, guide, consult) is open; hoisted list state
    // restores the exact Discover scroll position on back.
    val discoverListState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(openArticle, openStory, openGuide, showConsult) {
        onReaderOpenChanged(openArticle != null || openStory != null || openGuide != null || showConsult)
    }
    // Coming back from a reader: decks reflect the progress just made.
    LaunchedEffect(openArticle) {
        if (openArticle == null) refreshReadingState()
    }
    // Legacy saved short articles (a1-a10, Room article_state) now live
    // in the unified corpus: carry their saved flag into reader prefs.
    LaunchedEffect(states) {
        val legacySaved = states.filter { it.saved }.map { it.articleId }
            .filter { id -> Articles.all.any { it.id == id } }.toSet()
        if (legacySaved.isNotEmpty() && !savedArticleIds.containsAll(legacySaved)) {
            savedArticleIds = savedArticleIds + legacySaved
            SavedArticlesPrefs.save(context, savedArticleIds)
        }
    }

    // Opening from a deck starts a fresh trail in the card reader;
    // opening a related article pushes the current one onto it.
    fun openArticleFromList(article: LongArticle) {
        articleHistory = emptyList()
        readingFull = false
        openArticle = article
    }
    fun openRelatedArticle(current: LongArticle, next: LongArticle) {
        if (next.id != current.id) articleHistory = articleHistory + current
        readingFull = false
        openArticle = next
    }
    fun backFromArticle() {
        openArticle = articleHistory.lastOrNull()
        articleHistory = articleHistory.dropLast(1)
        readingFull = false
    }
    fun toggleSaved(article: LongArticle) {
        savedArticleIds = if (article.id in savedArticleIds) {
            savedArticleIds - article.id
        } else {
            savedArticleIds + article.id
        }
        SavedArticlesPrefs.save(context, savedArticleIds)
    }

    // Deep link from Home's Read today row: open straight into cards.
    LaunchedEffect(initialArticleId) {
        val target = initialArticleId?.let { articleById[it] }
        if (target != null) {
            openArticleFromList(target)
            onInitialArticleConsumed()
        }
    }

    // System back closes whichever reader or see-all view is open
    // instead of leaving Discover. The readers register their own
    // handlers inside, which win while they are composed; this covers
    // the story reader and is the fallback for the rest.
    BackHandler(
        enabled = openGuide != null || openStory != null || showConsult ||
            openArticle != null || subView != null || categoryView != null ||
            pathView != null || phaseFilter != null || searching,
    ) {
        when {
            openGuide != null -> openGuide = null
            openStory != null -> openStory = null
            showConsult -> {
                showConsult = false
                onConsultClosed()
            }
            openArticle != null -> backFromArticle()
            searching -> query = ""
            else -> clearSubViews()
        }
    }

    openGuide?.let { guide ->
        GuideReader(guide = guide, onBack = { openGuide = null })
        return
    }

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
        if (readingFull) {
            ArticleReader(
                article = article,
                related = Articles.related(article),
                saved = article.id in savedArticleIds,
                onToggleSaved = { toggleSaved(article) },
                onOpenRelated = { next -> openRelatedArticle(article, next) },
                onPhaseTag = { tag ->
                    // Exact phase list under a labelled heading; the slug
                    // stays in state, never in the search box.
                    clearSubViews()
                    phaseFilter = tag
                    articleHistory = emptyList()
                    readingFull = false
                    openArticle = null
                },
                // Back from the full article returns to its cards.
                onBack = { readingFull = false },
            )
        } else {
            StatusCardReader(
                article = article,
                related = Articles.related(article),
                saved = article.id in savedArticleIds,
                onToggleSaved = { toggleSaved(article) },
                onOpenRelated = { next -> openRelatedArticle(article, next) },
                onReadFull = { readingFull = true },
                onBack = { backFromArticle() },
                initialProgress = progressMap[article.id] ?: 0f,
            )
        }
        return
    }

    LazyColumn(state = discoverListState, modifier = Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(Space.Lg))
            SelvaneHeader(settings, onMode, onProfile)
            Spacer(Modifier.height(Space.Lg))
            Text(
                stringResource(R.string.tab_discover),
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(Modifier.height(Space.Md))
            SearchPill(
                query,
                {
                    query = it
                    if (it.isNotBlank()) phaseFilter = null
                },
                "Search articles, stories, guides",
            )
            Spacer(Modifier.height(Space.Lg))
        }

        when {
            searching -> {
                if (searchArticles.isEmpty() && searchStories.isEmpty() &&
                    searchGuides.isEmpty()
                ) {
                    item {
                        EmptyState(
                            "Nothing matches that yet",
                            "Try a shorter search.",
                        )
                    }
                }
                if (searchArticles.isNotEmpty()) {
                    val expanded = "articles" in expandedSearchGroups
                    val shown = if (expanded) searchArticles else searchArticles.take(5)
                    item { SectionHeading("Articles"); Spacer(Modifier.height(Space.Xs)) }
                    items(shown, key = { "article-" + it.id }) { article ->
                        ArticleRow(article = article, onClick = { openArticleFromList(article) })
                    }
                    if (!expanded && searchArticles.size > 5) {
                        item {
                            SeeAllRow("+ ${searchArticles.size - 5} more articles") {
                                expandedSearchGroups = expandedSearchGroups + "articles"
                            }
                            Spacer(Modifier.height(Space.Lg))
                        }
                    } else {
                        item { Spacer(Modifier.height(Space.Lg)) }
                    }
                }
                if (searchStories.isNotEmpty()) {
                    val expanded = "stories" in expandedSearchGroups
                    val shown = if (expanded) searchStories else searchStories.take(5)
                    item { SectionHeading("Stories"); Spacer(Modifier.height(Space.Xs)) }
                    items(shown, key = { "story-" + it.id }) { story ->
                        SlimNavRow(
                            story.title,
                            "${story.category} · ${story.minutes} min",
                        ) { openStory = story }
                    }
                    if (!expanded && searchStories.size > 5) {
                        item {
                            SeeAllRow("+ ${searchStories.size - 5} more stories") {
                                expandedSearchGroups = expandedSearchGroups + "stories"
                            }
                            Spacer(Modifier.height(Space.Lg))
                        }
                    } else {
                        item { Spacer(Modifier.height(Space.Lg)) }
                    }
                }
                if (searchGuides.isNotEmpty()) {
                    val expanded = "guides" in expandedSearchGroups
                    val shown = if (expanded) searchGuides else searchGuides.take(5)
                    item { SectionHeading("Guides"); Spacer(Modifier.height(Space.Xs)) }
                    items(shown, key = { "guide-" + it.id }) { guide ->
                        GuideCardView(
                            guide = guide,
                            expanded = false,
                            onToggle = { openGuide = guide },
                        )
                    }
                    if (!expanded && searchGuides.size > 5) {
                        item {
                            SeeAllRow("+ ${searchGuides.size - 5} more guides") {
                                expandedSearchGroups = expandedSearchGroups + "guides"
                            }
                        }
                    }
                }
            }
            phaseFilter != null -> {
                val phase = phaseFilter ?: ""
                val phaseArticles = Articles.byPhase(phase)
                item {
                    BackLink { phaseFilter = null }
                    Spacer(Modifier.height(Space.Sm))
                    SectionHeading(phaseTagLabel(phase))
                    Spacer(Modifier.height(Space.Xs))
                    Text(
                        "Articles for this phase",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Space.Sm))
                }
                items(
                    phaseArticles.take(listVisibleCount),
                    key = { "article-" + it.id },
                ) { article ->
                    ArticleRow(article = article, onClick = { openArticleFromList(article) })
                }
                if (phaseArticles.size > listVisibleCount) {
                    item { SeeAllRow("Show more") { listVisibleCount += 20 } }
                }
            }
            categoryView != null -> {
                val category = categoryView ?: BlogCategory.WELLBEING
                val categoryArticles = Blog.orderedFor(
                    settings.mode.key, Blog.articlesIn(category),
                )
                item {
                    BackLink { categoryView = null }
                    Spacer(Modifier.height(Space.Sm))
                    SectionHeading(category.label)
                    Spacer(Modifier.height(Space.Xs))
                    Text(
                        "${categoryArticles.size} reads, short cards first",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                    )
                    Spacer(Modifier.height(Space.Sm))
                }
                items(categoryArticles, key = { "article-" + it.id }) { article ->
                    ArticleRow(article = article, onClick = { openArticleFromList(article) })
                }
            }
            pathView != null -> {
                val path = pathView ?: ReadingPaths.all.first()
                val pathArticles = path.articles
                val finishedCount = pathArticles.count {
                    (progressMap[it.id] ?: 0f) >= 0.95f
                }
                item {
                    BackLink { pathView = null }
                    Spacer(Modifier.height(Space.Sm))
                    SectionHeading(path.title)
                    Spacer(Modifier.height(Space.Xs))
                    Text(
                        path.subtitle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(Space.Xs))
                    Text(
                        "$finishedCount of ${pathArticles.size} read",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall.tabular(),
                    )
                    Spacer(Modifier.height(Space.Sm))
                }
                items(pathArticles, key = { "path-article-" + it.id }) { article ->
                    PathArticleRow(
                        article = article,
                        index = pathArticles.indexOf(article),
                        progress = progressMap[article.id] ?: 0f,
                    ) { openArticleFromList(article) }
                }
            }
            subView == "saved" -> {
                item {
                    BackLink { subView = null }
                    Spacer(Modifier.height(Space.Sm))
                    SectionHeading("Saved")
                    Spacer(Modifier.height(Space.Sm))
                }
                if (savedArticles.isEmpty() && savedStoryList.isEmpty()) {
                    item {
                        EmptyState(
                            "Nothing saved yet",
                            "Save an article or story and it will wait for you here.",
                        )
                    }
                }
                if (savedArticles.isNotEmpty()) {
                    item { SectionHeading("Articles"); Spacer(Modifier.height(Space.Xs)) }
                    items(savedArticles, key = { "article-" + it.id }) { article ->
                        ArticleRow(article = article, onClick = { openArticleFromList(article) })
                    }
                    item { Spacer(Modifier.height(Space.Lg)) }
                }
                if (savedStoryList.isNotEmpty()) {
                    item { SectionHeading("Stories"); Spacer(Modifier.height(Space.Xs)) }
                    items(savedStoryList, key = { "story-" + it.id }) { story ->
                        SlimNavRow(
                            story.title,
                            "${story.category} · ${story.minutes} min",
                        ) { openStory = story }
                    }
                }
            }
            subView == "stories" -> {
                item {
                    BackLink { subView = null }
                    Spacer(Modifier.height(Space.Sm))
                    SectionHeading("Stories")
                    Spacer(Modifier.height(Space.Sm))
                }
                if (deckStories.isEmpty()) {
                    item {
                        EmptyState(
                            "No stories here yet",
                            "Try another search.",
                        )
                    }
                }
                items(
                    deckStories.take(listVisibleCount),
                    key = { "story-" + it.id },
                ) { story ->
                    SlimNavRow(
                        story.title,
                        "${story.category} · ${story.minutes} min",
                    ) { openStory = story }
                }
                if (deckStories.size > listVisibleCount) {
                    item { SeeAllRow("Show more") { listVisibleCount += 20 } }
                }
            }
            subView == "guides" -> {
                item {
                    BackLink { subView = null }
                    Spacer(Modifier.height(Space.Sm))
                    SectionHeading("Guides")
                    Spacer(Modifier.height(Space.Sm))
                }
                items(Guides.all, key = { "guide-" + it.id }) { guide ->
                    GuideCardView(
                        guide = guide,
                        expanded = false,
                        onToggle = { openGuide = guide },
                    )
                }
            }
            else -> {
                // Today's read: the one big visual card.
                item {
                    TodayReadCard(
                        article = todaysRead,
                        saved = todaysRead.id in savedArticleIds,
                    ) { openArticleFromList(todaysRead) }
                    if (streak >= 2) {
                        Spacer(Modifier.height(Space.Sm))
                        Text(
                            "Reading streak · $streak days",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(Space.Section))
                }
                if (continueReading.isNotEmpty()) {
                    item {
                        DeckHeading("Continue reading")
                        Spacer(Modifier.height(Space.Sm))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Space.Md),
                        ) {
                            items(continueReading, key = { "continue-" + it.id }) { article ->
                                ArticleDeckCard(
                                    article = article,
                                    saved = article.id in savedArticleIds,
                                    progress = progressMap[article.id],
                                ) { openArticleFromList(article) }
                            }
                        }
                        Spacer(Modifier.height(Space.Section))
                    }
                }
                // One swipeable deck per category, relevant first,
                // every deck open to every mode.
                categoryOrder.forEach { category ->
                    val deckArticles = Blog.orderedFor(
                        settings.mode.key, Blog.articlesIn(category),
                    )
                    item(key = "deck-" + category.name) {
                        DeckHeading(category.label) { categoryView = category }
                        Spacer(Modifier.height(Space.Sm))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Space.Md),
                        ) {
                            items(deckArticles, key = { "deck-article-" + it.id }) { article ->
                                ArticleDeckCard(
                                    article = article,
                                    saved = article.id in savedArticleIds,
                                    progress = progressMap[article.id]
                                        ?.takeIf { it > 0.02f && it < 0.95f },
                                ) { openArticleFromList(article) }
                            }
                        }
                        Spacer(Modifier.height(Space.Section))
                    }
                }
                item {
                    DeckHeading("Reading paths")
                    Spacer(Modifier.height(Space.Sm))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.Md),
                    ) {
                        items(ReadingPaths.all, key = { "path-" + it.id }) { path ->
                            val pathArticles = path.articles
                            PathDeckCard(
                                path = path,
                                finishedCount = pathArticles.count {
                                    (progressMap[it.id] ?: 0f) >= 0.95f
                                },
                                totalCount = pathArticles.size,
                            ) { pathView = path }
                        }
                    }
                    Spacer(Modifier.height(Space.Section))
                }
                if (affirmation != null || dailyNote != null) {
                    item {
                        DeckHeading("Today, gently")
                        Spacer(Modifier.height(Space.Sm))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Space.Md),
                        ) {
                            if (dailyNote != null) {
                                item(key = "daily-note") {
                                    DailyNoteDeckCard(dailyNote)
                                }
                            }
                            if (affirmation != null) {
                                item(key = "affirmation") {
                                    AffirmationDeckCard(
                                        text = affirmation.text,
                                        category = affirmation.category,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(Space.Section))
                    }
                }
                if (deckStories.isNotEmpty()) {
                    item {
                        DeckHeading("Stories") { subView = "stories" }
                        Spacer(Modifier.height(Space.Sm))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Space.Md),
                        ) {
                            items(
                                deckStories.take(20),
                                key = { "deck-story-" + it.id },
                            ) { story ->
                                StoryDeckCard(
                                    story = story,
                                    saved = story.id in savedStoryIds,
                                ) { openStory = story }
                            }
                        }
                        Spacer(Modifier.height(Space.Section))
                    }
                }
                if (Guides.all.isNotEmpty()) {
                    item {
                        DeckHeading("Guides") { subView = "guides" }
                        Spacer(Modifier.height(Space.Sm))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Space.Md),
                        ) {
                            items(Guides.all, key = { "deck-guide-" + it.id }) { guide ->
                                GuideDeckCard(guide = guide) { openGuide = guide }
                            }
                        }
                        Spacer(Modifier.height(Space.Section))
                    }
                }
                if (savedArticles.isNotEmpty()) {
                    item {
                        DeckHeading("Saved") { subView = "saved" }
                        Spacer(Modifier.height(Space.Sm))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Space.Md),
                        ) {
                            items(savedArticles, key = { "saved-" + it.id }) { article ->
                                ArticleDeckCard(
                                    article = article,
                                    saved = true,
                                    progress = progressMap[article.id]
                                        ?.takeIf { it > 0.02f && it < 0.95f },
                                ) { openArticleFromList(article) }
                            }
                        }
                        Spacer(Modifier.height(Space.Section))
                    }
                }
                if (recentlyRead.isNotEmpty()) {
                    item {
                        DeckHeading("Recently read")
                        Spacer(Modifier.height(Space.Sm))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(Space.Md),
                        ) {
                            items(recentlyRead, key = { "recent-" + it.id }) { article ->
                                ArticleDeckCard(
                                    article = article,
                                    saved = article.id in savedArticleIds,
                                    progress = null,
                                ) { openArticleFromList(article) }
                            }
                        }
                        Spacer(Modifier.height(Space.Section))
                    }
                }
                item {
                    AskSelvaneRow { showConsult = true }
                }
            }
        }
        item { Spacer(Modifier.height(Space.Section)) }
    }
}

/** Deck heading with an optional quiet see-all. */
@Composable
private fun DeckHeading(title: String, onSeeAll: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
        )
        if (onSeeAll != null) {
            Box(
                Modifier.heightIn(min = 48.dp)
                    .clip(Radius.Pill)
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = Space.Sm)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "See all: $title"
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "See all",
                    style = MaterialTheme.typography.labelLarge,
                    color = Brand.RoseSoft,
                )
            }
        }
    }
}

/** Art under a plum scrim, shared by every visual deck card. */
@Composable
private fun DeckArtBackdrop(artId: String, topAlpha: Float = 0.35f) {
    val art = rememberArtBitmap(artId)
    Box(Modifier.fillMaxSize().background(Brand.PlumDeep)) {
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(
                        Brand.PlumInk.copy(alpha = topAlpha),
                        Brand.PlumInk.copy(alpha = 0.94f),
                    ),
                ),
            ),
        )
    }
}

/** Today's read: one full-width visual hero card. */
@Composable
private fun TodayReadCard(article: LongArticle, saved: Boolean, onClick: () -> Unit) {
    val category = Blog.categoryOf(article)
    Box(
        Modifier.fillMaxWidth().height(340.dp)
            .clip(Radius.Panel)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Today's read: ${article.title}. " +
                    Blog.dek(article) + " ${article.minutes} minutes."
                role = Role.Button
            },
    ) {
        DeckArtBackdrop(articleArtId(article), topAlpha = 0.25f)
        Column(
            Modifier.fillMaxSize().padding(Space.Card),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Today's read · ${category.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Brand.RoseSoft,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (saved) {
                    Icon(
                        SelvaneIcons.Heart,
                        contentDescription = "Saved",
                        tint = Brand.RoseGold,
                        modifier = Modifier.size(SelvaneIcons.IconSize),
                    )
                }
            }
            Spacer(Modifier.height(Space.Sm))
            Text(
                article.title,
                style = MaterialTheme.typography.headlineMedium,
                color = Brand.Ivory,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Sm))
            Text(
                Blog.dek(article),
                style = MaterialTheme.typography.bodyMedium,
                color = Brand.IvoryDim,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Md))
            Text(
                "${article.minutes} min · swipe through the short version",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = Brand.IvoryDim,
            )
        }
    }
}

/** One visual article card in a swipeable deck. */
@Composable
private fun ArticleDeckCard(
    article: LongArticle,
    saved: Boolean,
    progress: Float?,
    onClick: () -> Unit,
) {
    val category = Blog.categoryOf(article)
    Box(
        Modifier.width(248.dp).height(320.dp)
            .clip(Radius.Panel)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Read article: ${article.title}. " +
                    Blog.dek(article) + " ${article.minutes} minutes, " +
                    category.label + "."
                role = Role.Button
            },
    ) {
        DeckArtBackdrop(articleArtId(article))
        Column(
            Modifier.fillMaxSize().padding(Space.Card),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    category.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = Brand.RoseSoft,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (saved) {
                    Icon(
                        SelvaneIcons.Heart,
                        contentDescription = "Saved",
                        tint = Brand.RoseGold,
                        modifier = Modifier.size(SelvaneIcons.IconSize),
                    )
                }
            }
            Spacer(Modifier.height(Space.Sm))
            Text(
                article.title,
                style = MaterialTheme.typography.titleLarge,
                color = Brand.Ivory,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Xs))
            Text(
                Blog.dek(article),
                style = MaterialTheme.typography.bodyMedium,
                color = Brand.IvoryDim,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Md))
            Text(
                if (progress != null) {
                    "Resume · ${(progress * 100).toInt()}% read"
                } else {
                    "${article.minutes} min · ${category.label}"
                },
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = Brand.IvoryDim,
                maxLines = 1,
            )
            if (progress != null) {
                Spacer(Modifier.height(Space.Sm))
                Box(
                    Modifier.fillMaxWidth().height(Space.Xxs)
                        .clip(Radius.Pill)
                        .background(Brand.Ivory.copy(alpha = 0.25f)),
                ) {
                    Box(
                        Modifier.fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(Space.Xxs)
                            .background(Brand.RoseGold),
                    )
                }
            }
        }
    }
}

/** One story card in the stories deck. */
@Composable
private fun StoryDeckCard(story: StoryGuide, saved: Boolean, onClick: () -> Unit) {
    val artIds = listOf(
        "hero_menstrual", "hero_follicular", "hero_ovulation",
        "hero_luteal", "onboarding_welcome",
    )
    val artId = artIds[(story.id.hashCode() and Int.MAX_VALUE) % artIds.size]
    Box(
        Modifier.width(220.dp).height(300.dp)
            .clip(Radius.Panel)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Read story: ${story.title}"
                role = Role.Button
            },
    ) {
        DeckArtBackdrop(artId)
        Column(
            Modifier.fillMaxSize().padding(Space.Card),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    story.category,
                    style = MaterialTheme.typography.labelMedium,
                    color = Brand.RoseSoft,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (saved) {
                    Icon(
                        SelvaneIcons.Heart,
                        contentDescription = "Saved",
                        tint = Brand.RoseGold,
                        modifier = Modifier.size(SelvaneIcons.IconSize),
                    )
                }
            }
            Spacer(Modifier.height(Space.Sm))
            Text(
                story.title,
                style = MaterialTheme.typography.titleLarge,
                color = Brand.Ivory,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Md))
            Text(
                "${story.slides.size} card" +
                    (if (story.slides.size == 1) "" else "s") +
                    " · ${story.minutes} min",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = Brand.IvoryDim,
            )
        }
    }
}

/** One guide card in the guides deck: quiet surface, same shape language. */
@Composable
private fun GuideDeckCard(guide: GuideCard, onClick: () -> Unit) {
    Card(
        Modifier.width(232.dp).height(200.dp).clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Open guide: ${guide.title}"
                role = Role.Button
            },
        shape = Radius.Panel,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            Modifier.fillMaxSize().padding(Space.Card),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(
                "Guide · ${guide.steps.size} steps",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(Space.Sm))
            Text(
                guide.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Xs))
            Text(
                guide.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

/** One reading-path card with progress ticks. */
@Composable
private fun PathDeckCard(
    path: ReadingPath,
    finishedCount: Int,
    totalCount: Int,
    onClick: () -> Unit,
) {
    val firstArticle = path.articles.firstOrNull()
    Box(
        Modifier.width(272.dp).height(220.dp)
            .clip(Radius.Panel)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Reading path: ${path.title}. " +
                    "$finishedCount of $totalCount read."
                role = Role.Button
            },
    ) {
        DeckArtBackdrop(
            firstArticle?.let { articleArtId(it) } ?: "onboarding_welcome",
            topAlpha = 0.45f,
        )
        Column(
            Modifier.fillMaxSize().padding(Space.Card),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(
                "Reading path",
                style = MaterialTheme.typography.labelMedium,
                color = Brand.RoseSoft,
            )
            Spacer(Modifier.height(Space.Sm))
            Text(
                path.title,
                style = MaterialTheme.typography.titleLarge,
                color = Brand.Ivory,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Xs))
            Text(
                path.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = Brand.IvoryDim,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Md))
            Row(
                horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                modifier = Modifier.fillMaxWidth(),
            ) {
                repeat(totalCount.coerceAtLeast(1)) { index ->
                    Box(
                        Modifier.weight(1f).height(Space.Xxs).clip(Radius.Pill)
                            .background(
                                if (index < finishedCount) Brand.RoseGold
                                else Brand.Ivory.copy(alpha = 0.25f),
                            ),
                    )
                }
            }
            Spacer(Modifier.height(Space.Sm))
            Text(
                "$finishedCount of $totalCount read",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = Brand.IvoryDim,
            )
        }
    }
}

/** One row inside a reading path: tick when finished, number until then. */
@Composable
private fun PathArticleRow(
    article: LongArticle,
    index: Int,
    progress: Float,
    onClick: () -> Unit,
) {
    val finished = progress >= 0.95f
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = Space.Sm)
            .semantics(mergeDescendants = true) {
                contentDescription = "Read article: ${article.title}" +
                    when {
                        finished -> ". Finished."
                        progress > 0.02f -> ". ${(progress * 100).toInt()} percent read."
                        else -> "."
                    }
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (finished) {
            Icon(
                SelvaneIcons.CheckCircle,
                contentDescription = null,
                tint = Brand.RoseGold,
                modifier = Modifier.size(SelvaneIcons.IconSize),
            )
        } else {
            Text(
                "${index + 1}",
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(SelvaneIcons.IconSize),
            )
        }
        Spacer(Modifier.size(Space.Md))
        Column(Modifier.weight(1f)) {
            Text(
                article.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Xxs))
            Text(
                "${article.minutes} min · ${Blog.categoryOf(article).label}" +
                    if (!finished && progress > 0.02f) {
                        " · ${(progress * 100).toInt()}% read"
                    } else {
                        ""
                    },
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        ChevronRight()
    }
    HairlineDivider()
}

/** The day's affirmation as a quiet card in the same deck language. */
@Composable
private fun AffirmationDeckCard(text: String, category: String) {
    Card(
        Modifier.width(272.dp).height(220.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Today's affirmation: $text"
            },
        shape = Radius.Panel,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            Modifier.fillMaxSize().padding(Space.Card),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Icon(
                SelvaneIcons.Moon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(SelvaneIcons.IconSize),
            )
            Spacer(Modifier.height(Space.Md))
            Text(
                text,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 4,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Sm))
            Text(
                "Affirmation · $category",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The pregnancy daily note as a card beside the affirmation. */
@Composable
private fun DailyNoteDeckCard(note: app.cycleoffline.data.DailyNote) {
    Card(
        Modifier.width(272.dp).height(220.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Daily note: ${note.title}. ${note.body}"
            },
        shape = Radius.Panel,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            Modifier.fillMaxSize().padding(Space.Card),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Text(
                "Daily note",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(Space.Sm))
            Text(
                note.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Space.Xs))
            Text(
                note.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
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
    var referencesOpen by remember(story.id) { mutableStateOf(false) }
    val safeIdx = slideIndex.coerceIn(0, (story.slides.size - 1).coerceAtLeast(0))
    val slide = story.slides[safeIdx]

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(Space.Lg))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(48.dp).clip(CircleShape)
                        .clickable(onClick = onToggleSave)
                        .semantics(mergeDescendants = true) {
                            contentDescription = if (saved) "Saved. Tap to remove" else "Save story"
                            role = Role.Button
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (saved) SelvaneIcons.Heart else SelvaneIcons.HeartOutline,
                        contentDescription = null,
                        tint = Brand.RoseGold,
                        modifier = Modifier.size(SelvaneIcons.IconSize),
                    )
                }
            }
            Spacer(Modifier.height(Space.Sm))
            Text(
                "${story.category} · ${safeIdx + 1} of ${story.slides.size}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.tabular(),
            )
            Spacer(Modifier.height(Space.Sm))
            Text(story.title, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(Space.Md))
            if (story.slides.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Space.Xs),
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
                Spacer(Modifier.height(Space.Lg))
            }
            // Flattened: the slide is plain text on the page, no card.
            Text(slide.title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(Space.Sm))
            Text(slide.text, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(Space.Lg))
            if (story.slides.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.Sm), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { if (safeIdx > 0) slideIndex = safeIdx - 1 },
                        enabled = safeIdx > 0,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Previous") }
                    Button(
                        onClick = {
                            if (safeIdx < story.slides.lastIndex) slideIndex = safeIdx + 1 else onBack()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text(if (safeIdx < story.slides.lastIndex) "Next card" else "Done") }
                }
            } else {
                RosePillButton("Done") { onBack() }
            }
            Spacer(Modifier.height(Space.Md))
            if (story.references.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { referencesOpen = !referencesOpen }
                        .padding(vertical = Space.Sm)
                        .semantics(mergeDescendants = true) {
                            contentDescription =
                                if (referencesOpen) "Collapse references" else "References"
                            role = Role.Button
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "References",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        SelvaneIcons.ChevronDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(SelvaneIcons.IconSize)
                            .rotate(if (referencesOpen) 180f else 0f),
                    )
                }
                if (referencesOpen) {
                    story.references.forEach { ref ->
                        Text(
                            ref.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = Space.Xxs),
                        )
                    }
                    Spacer(Modifier.height(Space.Sm))
                }
                HairlineDivider()
            }
            // Always visible at the end of the story.
            Spacer(Modifier.height(Space.Md))
            DisclaimerLine()
            Spacer(Modifier.height(Space.Section))
        }
    }
}

/**
 * Wellbeing today, distilled: title, the affirmation (quote, heart,
 * refresh, theme sheet), compact breath, habits as check + name, and
 * Yoga / Soundscapes rows that open their own screens. No chip wall,
 * no counts, no streak, no consult card, no back link.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    // Default is the mode-curated pool ("For you"), never all 2,373.
    var selectedAffCategory by rememberSaveable { mutableStateOf("For you") }
    var habitInput by remember { mutableStateOf("") }
    var breathing by remember { mutableStateOf(false) }
    var breathSoundOn by rememberSaveable { mutableStateOf(true) }
    var breathPhase by remember { mutableStateOf("Ready") }
    var affirmationIndex by rememberSaveable {
        mutableStateOf((LocalDate.now().toEpochDay() % allAffirmations.size.coerceAtLeast(1)).toInt())
    }
    var yogaOpen by remember { mutableStateOf(false) }
    var editingHabit by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var deletingHabit by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var habitMenu by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var themeSheet by remember { mutableStateOf(false) }
    var allThemesExpanded by remember { mutableStateOf(false) }
    var addHabitSheet by remember { mutableStateOf(false) }
    // Seeing today's affirmation counts, kindly: record once per open.
    LaunchedEffect(Unit) {
        ReminderPreferences.recordAffirmationSeen(context)
    }
    var soundscapesOpen by remember { mutableStateOf(false) }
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
    // The themes curated for where she is — the default pool.
    val curatedThemeNames = remember(settings.mode) {
        when (settings.mode) {
            Mode.PERIOD -> listOf(
                "Find Calm", "Self Care", "Body Positivity",
                "Love Yourself", "Start Your Day", "Ending of Day",
            )
            Mode.TTC -> listOf(
                "Manifest Fertility", "Find Calm", "Self Care",
                "Grow as a Couple", "Practice Gratitude", "Think Positive",
            )
            Mode.PREGNANCY -> listOf(
                "Enjoy Your Pregnancy", "Find Calm", "Self Care",
                "Body Positivity", "Focus on Your Health", "Practice Gratitude",
            )
            Mode.POSTPARTUM, Mode.BABY -> listOf(
                "Navigate Postpartum", "Self Care", "Find Calm",
                "Love Yourself", "Ending of Day", "Practice Gratitude",
            )
        }
    }
    val curatedAffirmations = remember(affirmationCategories, curatedThemeNames, allAffirmations) {
        affirmationCategories
            .filter { it.category in curatedThemeNames }
            .flatMap { it.items }
            .ifEmpty { allAffirmations }
    }
    // A theme from another mode (e.g. Enjoy Your Pregnancy after
    // switching to Period) is an orphan: reset to the curated pool.
    // "All affirmations" and "Liked" are mode-independent and survive
    // the switch; a restored legacy "All" resets to curated too.
    LaunchedEffect(settings.mode) {
        if (selectedAffCategory !in listOf("For you", "All affirmations", "Liked") &&
            selectedAffCategory !in curatedThemeNames
        ) {
            selectedAffCategory = "For you"
            affirmationIndex = 0
        }
    }
    // Unliking the last liked affirmation empties "Liked": fall back
    // to the curated pool AND say so — the theme label must not keep
    // reading "Liked" over curated affirmations.
    LaunchedEffect(likedIds) {
        if (selectedAffCategory == "Liked" && likedIds.isEmpty()) {
            selectedAffCategory = "For you"
            affirmationIndex = 0
        }
    }
    val activeAffirmations = remember(
        allAffirmations, affirmationCategories, curatedAffirmations,
        selectedAffCategory, likedIds,
    ) {
        when (selectedAffCategory) {
            "For you" -> curatedAffirmations
            "All affirmations" -> allAffirmations
            "Liked" -> allAffirmations.filter { it.id in likedIds }
                .ifEmpty { curatedAffirmations }
            else -> affirmationCategories
                .firstOrNull { it.category == selectedAffCategory }?.items
                ?: curatedAffirmations
        }
    }
    val affirmation = activeAffirmations[affirmationIndex.mod(activeAffirmations.size.coerceAtLeast(1))]
    val isLiked = affirmation.id in likedIds
    val doneToday = habits.count { h -> history.any { it.taskId == h.id && it.dateEpochDay == today } }
    // At most eight themes in the sheet's first view, curated for
    // where she is; the full list lives behind "All themes".
    val themes = remember(affirmationCategories, curatedThemeNames, likedIds.isNotEmpty()) {
        val available = affirmationCategories.map { it.category }
        buildList {
            add("For you")
            if (likedIds.isNotEmpty()) add("Liked")
            addAll(curatedThemeNames.filter { it in available })
            if (size < 3) addAll(available.filter { it !in this })
        }.take(8)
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

    BackHandler(enabled = yogaOpen || soundscapesOpen) {
        yogaOpen = false
        soundscapesOpen = false
    }
    if (yogaOpen) {
        YogaUnitsPanel(settings = settings, onBack = { yogaOpen = false })
        return
    }
    if (soundscapesOpen) {
        SoundscapesPanel(
            activeSoundKey = activeSoundKey,
            r2Soundscapes = r2Soundscapes,
            downloadedIds = downloadedIds,
            downloadingId = downloadingId,
            cdnStatus = cdnStatus,
            onBack = { soundscapesOpen = false },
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
                            cdnStatus = null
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
                            // Also refresh bundled content packs (OTA);
                            // failures here don't fail the catalog refresh.
                            RemotePackStore.syncBundledContentPacks(context)
                            cdnStatus = null
                        }
                        .onFailure { err ->
                            cdnStatus = err.message ?: "Could not reach the catalog."
                        }
                }
            },
        )
        return
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(Space.Lg))
            Text("Wellbeing", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(Space.Md))
            // Affirmation: quote, heart, refresh, theme.
            Card(
                Modifier.fillMaxWidth(), shape = Radius.Panel,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Box(Modifier.background(Brand.PlumDeep)) {
                    Column(Modifier.padding(Space.Card)) {
                        Text("“${affirmation.text}”", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(Space.Md))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .background(Brand.PlumInk.copy(alpha = 0.45f))
                                    .clickable {
                                        scope.launch { repo.setAffirmationLiked(affirmation.id, !isLiked) }
                                    }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription =
                                            if (isLiked) "Liked. Tap to unlike" else "Like affirmation"
                                        role = Role.Button
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (isLiked) SelvaneIcons.Heart else SelvaneIcons.HeartOutline,
                                    contentDescription = null,
                                    tint = Brand.RoseSoft, modifier = Modifier.size(SelvaneIcons.IconSize),
                                )
                            }
                            Spacer(Modifier.size(Space.Xs))
                            Box(
                                Modifier.size(48.dp).clip(CircleShape)
                                    .background(Brand.PlumInk.copy(alpha = 0.45f))
                                    .clickable { affirmationIndex++ }
                                    .semantics(mergeDescendants = true) {
                                        contentDescription = "New affirmation"
                                        role = Role.Button
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    SelvaneIcons.Refresh, contentDescription = null,
                                    tint = Brand.RoseGold, modifier = Modifier.size(SelvaneIcons.IconSize),
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(
                                onClick = { themeSheet = true },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    when {
                                        // Liked-but-empty shows the curated
                                        // pool; label it as such.
                                        selectedAffCategory == "For you" ||
                                            (selectedAffCategory == "Liked" &&
                                                likedIds.isEmpty()) -> "Theme"
                                        selectedAffCategory == "All affirmations" ->
                                            "Theme · All themes"
                                        else -> "Theme · $selectedAffCategory"
                                    },
                                    color = Brand.RoseSoft,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(Space.Lg))
            // Breath, compact: title, pattern, ring, one filled CTA.
            // The cues toggle is visible (quietly) before Begin too,
            // so sound is a choice made before starting, not during.
            PlumCard {
                Text("Breathe", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.Xxs))
                Text(
                    "In 4 · hold 4 · out 6",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
                Spacer(Modifier.height(Space.Md))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(144.dp), contentAlignment = Alignment.Center) {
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
                        Text(
                            breathPhase, color = Brand.RoseGold,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Spacer(Modifier.height(Space.Md))
                RosePillButton(if (breathing) "Stop" else "Begin") { breathing = !breathing }
                run {
                    Spacer(Modifier.height(Space.Xs))
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { breathSoundOn = !breathSoundOn }
                            .semantics(mergeDescendants = true) {
                                contentDescription =
                                    if (breathSoundOn) "Breath cues on. Tap to turn off"
                                    else "Breath cues off. Tap to turn on"
                                role = Role.Button
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Cues",
                            style = if (breathing) {
                                MaterialTheme.typography.bodyLarge
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                            color = if (breathing) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            if (breathSoundOn) "On" else "Off",
                            color = Brand.RoseSoft,
                            style = if (breathing) {
                                MaterialTheme.typography.bodyLarge
                            } else {
                                MaterialTheme.typography.bodyMedium
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(Space.Lg))
            // Habits: check + name. Edit/delete live in the overflow sheet.
            SectionHeading("Habits")
            Spacer(Modifier.height(Space.Xs))
            if (habits.isEmpty()) {
                Text(
                    "No habits yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(Space.Xs))
            }
            habits.forEach { habit ->
                val done = history.any { it.taskId == habit.id && it.dateEpochDay == today }
                // Semantics are split: the check+name area is one merged
                // button, the overflow is its own separate button — a
                // merged outer row would swallow the overflow node.
                Row(
                    Modifier.fillMaxWidth().padding(vertical = Space.Xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    Modifier.weight(1f)
                        .heightIn(min = 48.dp)
                        .combinedClickable(
                            onClick = {
                                val becomingDone = !done
                                scope.launch { repo.setHabitDone(habit.id, LocalDate.now(), becomingDone) }
                                if (becomingDone) {
                                    if (doneToday + 1 >= habits.size) SoundEffects.playHabitComplete(context)
                                    else SoundEffects.playSmallSuccess(context)
                                }
                            },
                            onLongClick = { habitMenu = habit.id to habit.name },
                        )
                        .semantics(mergeDescendants = true) {
                            contentDescription =
                                if (done) "${habit.name}, done. Tap to undo"
                                else "${habit.name}. Tap to mark done"
                            role = Role.Button
                        },
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape)
                            .background(if (done) Brand.RoseGold else androidx.compose.ui.graphics.Color.Transparent)
                            .border(
                                1.4.dp,
                                if (done) Brand.RoseGold else Brand.MutedPlum, CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (done) Icon(
                            SelvaneIcons.Check, contentDescription = null,
                            tint = Brand.PlumInk, modifier = Modifier.size(SelvaneIcons.IconSize),
                        )
                    }
                    Spacer(Modifier.size(Space.Md))
                    Text(
                        habit.name, style = MaterialTheme.typography.bodyLarge,
                        color = if (done) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                  }
                    OverflowButton("More for ${habit.name}") {
                        habitMenu = habit.id to habit.name
                    }
                }
                HairlineDivider()
            }
            SlimNavRow("Add habit") { addHabitSheet = true }
            Spacer(Modifier.height(Space.Lg))
            // Opening Yoga/Soundscapes stops the breath session:
            // its cues must not keep sounding over the next screen,
            // and returning shows Ready/Begin, never a surprise
            // auto-resume. Flipping [breathing] cancels the loop;
            // stopping the cues here silences one already playing.
            SlimNavRow(
                "Yoga",
                meta = "Gentle units for where you are",
            ) {
                breathing = false
                breathPhase = "Ready"
                SoundEffects.stop()
                yogaOpen = true
            }
            SlimNavRow(
                "Soundscapes",
                meta = activeSoundLabel?.let { "Playing $it" }
                    ?: "Rain, ocean and studio tracks",
            ) {
                breathing = false
                breathPhase = "Ready"
                SoundEffects.stop()
                soundscapesOpen = true
            }
            Spacer(Modifier.height(Space.Section))
        }
    }

    if (themeSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                themeSheet = false
                allThemesExpanded = false
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Space.Page),
            ) {
                Text("Theme", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.Sm))
                // One row style for curated, escape and full-list rows.
                // [value] is what gets selected; [label] is what she sees.
                val themeRow: @Composable (String, String) -> Unit = { value, label ->
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                selectedAffCategory = value
                                affirmationIndex = 0
                                themeSheet = false
                                allThemesExpanded = false
                            }
                            .padding(vertical = Space.Sm)
                            .semantics(mergeDescendants = true) {
                                contentDescription = label
                                role = Role.Button
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        if (selectedAffCategory == value) {
                            Icon(
                                SelvaneIcons.Check, contentDescription = "Selected",
                                tint = Brand.RoseGold,
                                modifier = Modifier.size(SelvaneIcons.IconSize),
                            )
                        }
                    }
                    HairlineDivider()
                }
                themes.forEach { theme -> themeRow(theme, theme) }
                if (!allThemesExpanded) {
                    // Escape hatch: the curated eight are the default
                    // view, not a cage — every theme is one tap further.
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { allThemesExpanded = true }
                            .padding(vertical = Space.Sm)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "All themes"
                                role = Role.Button
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "All themes",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Brand.RoseSoft,
                            modifier = Modifier.weight(1f),
                        )
                        ChevronRight()
                    }
                    HairlineDivider()
                } else {
                    themeRow("All affirmations", "All affirmations")
                    affirmationCategories
                        .map { it.category }
                        .filter { it !in themes }
                        .forEach { theme -> themeRow(theme, theme) }
                }
                Spacer(Modifier.height(Space.Section))
            }
        }
    }

    if (addHabitSheet) {
        val habitSuggestions = listOf(
            "Drink a glass of water", "Ten-minute walk", "Vitamins",
            "Stretch before bed", "Lights out by ten", "Morning daylight",
            "Pelvic floor set", "Write one line", "No phone for an hour",
            "Eat a proper breakfast",
        ).filter { suggestion ->
            habits.none { it.name.equals(suggestion, ignoreCase = true) }
        }.take(6)
        ModalBottomSheet(
            onDismissRequest = { addHabitSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.Page)) {
                Text("Add habit", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.Md))
                habitSuggestions.forEach { suggestion ->
                    SlimNavRow(suggestion) {
                        scope.launch { repo.addHabit(suggestion) }
                        addHabitSheet = false
                    }
                }
                Spacer(Modifier.height(Space.Md))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Space.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        habitInput, { habitInput = it },
                        label = { Text("Your own habit") },
                        singleLine = true,
                        shape = Radius.Control,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            if (habitInput.isNotBlank()) {
                                scope.launch { repo.addHabit(habitInput.trim()) }
                                habitInput = ""
                                addHabitSheet = false
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Add") }
                }
                Spacer(Modifier.height(Space.Section))
            }
        }
    }

    habitMenu?.let { (habitId, habitName) ->
        ModalBottomSheet(
            onDismissRequest = { habitMenu = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.Page)) {
                Text(habitName, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.Sm))
                SlimNavRow("Edit habit") {
                    habitMenu = null
                    editingHabit = habitId to habitName
                }
                SlimNavRow("Delete habit") {
                    habitMenu = null
                    deletingHabit = habitId to habitName
                }
                Spacer(Modifier.height(Space.Section))
            }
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
                    "“$habitName” and its completion history will be " +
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

/**
 * Yoga as its own screen: back + title, one safety line, focus behind
 * a Change sheet (not a chip wall), units as plain rows. Per-pose
 * cautions stay exactly where they were.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YogaUnitsPanel(settings: Settings, onBack: () -> Unit) {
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
    var focusSheet by remember { mutableStateOf(false) }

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

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(Space.Lg))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack)
                Spacer(Modifier.size(Space.Sm))
                Text("Yoga", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(Space.Sm))
            Text(
                "Stop with pain, dizziness, bleeding, fluid loss or reduced " +
                    "baby movements — and contact a clinician.",
                color = Brand.Apricot,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(Space.Md))
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { focusSheet = true }
                    .padding(vertical = Space.Sm)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Focus: ${tagLabel(tag)}. Tap to change"
                        role = Role.Button
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Focus · ${tagLabel(tag)}",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "Change",
                    color = Brand.RoseSoft,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            HairlineDivider()
        }
        items(YogaUnits.forTag(tag), key = { it.id }) { unit ->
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
        }
        item { Spacer(Modifier.height(Space.Section)) }
    }

    if (focusSheet) {
        ModalBottomSheet(
            onDismissRequest = { focusSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.Page)) {
                Text("Focus", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.Sm))
                YogaUnits.tags.forEach { t ->
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                tag = t
                                openUnitId = null
                                timerRunning = false
                                focusSheet = false
                            }
                            .padding(vertical = Space.Sm)
                            .semantics(mergeDescendants = true) {
                                contentDescription = tagLabel(t)
                                role = Role.Button
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            tagLabel(t),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        if (tag == t) {
                            Icon(
                                SelvaneIcons.Check, contentDescription = "Selected",
                                tint = Brand.RoseGold,
                                modifier = Modifier.size(SelvaneIcons.IconSize),
                            )
                        }
                    }
                    HairlineDivider()
                }
                Spacer(Modifier.height(Space.Section))
            }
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
    var allPosesOpen by remember(unit.id, expanded) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(onClick = onToggle)
                .padding(vertical = Space.Sm)
                .semantics(mergeDescendants = true) {
                    contentDescription =
                        if (expanded) "Collapse ${unit.title}" else "Open ${unit.title}"
                    role = Role.Button
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    unit.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(Space.Xxs))
                Text(
                    "${unit.minutes} min · ${unit.poses.size} poses",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.size(Space.Sm))
            if (expanded) {
                Icon(
                    SelvaneIcons.ChevronDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(SelvaneIcons.IconSize).rotate(180f),
                )
            } else {
                ChevronRight()
            }
        }
        if (expanded) {
            val pose = unit.poses.getOrNull(poseIndex) ?: unit.poses.first()
            Spacer(Modifier.height(Space.Sm))
            Text(
                "Pose ${poseIndex + 1} of ${unit.poses.size}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall.tabular(),
            )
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
            Spacer(Modifier.height(Space.Xs))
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
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { allPosesOpen = !allPosesOpen }
                    .padding(vertical = Space.Sm)
                    .semantics(mergeDescendants = true) {
                        contentDescription =
                            if (allPosesOpen) "Collapse all poses" else "All poses"
                        role = Role.Button
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "All poses",
                    style = MaterialTheme.typography.titleMedium,
                    color = Brand.RoseSoft,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    SelvaneIcons.ChevronDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(SelvaneIcons.IconSize)
                        .rotate(if (allPosesOpen) 180f else 0f),
                )
            }
            if (allPosesOpen) {
                unit.poses.forEachIndexed { index, p ->
                    Row(
                        Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onPose(index) }
                            .padding(vertical = Space.Xs)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "Pose ${index + 1}: ${p.name}"
                                role = Role.Button
                            },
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
            Spacer(Modifier.height(Space.Sm))
        }
    }
    HairlineDivider()
}

/**
 * Soundscapes as its own screen: title, one meta line (size shown
 * before any download tap), play. Refresh and remove live in
 * overflow sheets. No duplicate "Playing" row — the playing row
 * shows pause.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoundscapesPanel(
    activeSoundKey: String?,
    r2Soundscapes: List<RemoteSoundscape>,
    downloadedIds: Set<String>,
    downloadingId: String?,
    cdnStatus: String?,
    onBack: () -> Unit,
    onPlayOffline: (String) -> Unit,
    onPlayOrDownloadR2: (RemoteSoundscape) -> Unit,
    onRemoveR2: (RemoteSoundscape) -> Unit,
    onRefreshCdn: () -> Unit,
) {
    var catalogMenu by remember { mutableStateOf(false) }
    var trackMenu by remember { mutableStateOf<RemoteSoundscape?>(null) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.Page)) {
        item {
            Spacer(Modifier.height(Space.Lg))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BackLink(onBack)
                Spacer(Modifier.size(Space.Sm))
                Text(
                    "Soundscapes",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (RemotePackStore.isCdnConfigured) {
                    OverflowButton("Catalog options") { catalogMenu = true }
                }
            }
            if (!cdnStatus.isNullOrBlank()) {
                Spacer(Modifier.height(Space.Xs))
                Text(
                    cdnStatus,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Spacer(Modifier.height(Space.Md))
        }
        items(listOf("Rain", "Night garden", "Ocean"), key = { it }) { name ->
            val playing = activeSoundKey == "synth:$name"
            SoundscapeRow(
                title = name,
                meta = "On this phone",
                playing = playing,
                busy = false,
                playDescription = if (playing) "Stop $name" else "Play $name",
                onPlay = { onPlayOffline(name) },
                onOverflow = null,
            )
        }
        if (r2Soundscapes.isNotEmpty()) {
            item {
                Spacer(Modifier.height(Space.Lg))
                SectionHeading("Studio")
                Spacer(Modifier.height(Space.Xs))
            }
            items(r2Soundscapes, key = { it.id }) { track ->
                val downloaded = track.id in downloadedIds
                val playing = activeSoundKey == "r2:${track.id}"
                val busy = downloadingId == track.id
                SoundscapeRow(
                    title = track.title,
                    // Size up front, before the download tap — not
                    // only inside the overflow sheet.
                    meta = listOf(
                        soundscapeSizeLabel(track.bytes),
                        if (downloaded) "On this phone" else track.subtitle,
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    playing = playing,
                    busy = busy,
                    playDescription = when {
                        busy -> "Getting ${track.title}"
                        playing -> "Stop ${track.title}"
                        downloaded -> "Play ${track.title}"
                        else -> "Get and play ${track.title}"
                    },
                    onPlay = { onPlayOrDownloadR2(track) },
                    onOverflow = { trackMenu = track },
                )
            }
        } else if (!RemotePackStore.isCdnConfigured) {
            item {
                Spacer(Modifier.height(Space.Lg))
                Text(
                    "Studio tracks will appear here when downloads are available.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item { Spacer(Modifier.height(Space.Section)) }
    }

    if (catalogMenu) {
        ModalBottomSheet(
            onDismissRequest = { catalogMenu = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.Page)) {
                Text("Catalog", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.Sm))
                SlimNavRow("Refresh catalog") {
                    catalogMenu = false
                    onRefreshCdn()
                }
                Spacer(Modifier.height(Space.Section))
            }
        }
    }

    trackMenu?.let { track ->
        val downloaded = track.id in downloadedIds
        val sizeLabel = soundscapeSizeLabel(track.bytes)
        ModalBottomSheet(
            onDismissRequest = { trackMenu = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = Space.Page)) {
                Text(track.title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(Space.Xs))
                Text(
                    listOf(track.subtitle, sizeLabel, if (downloaded) "On this phone" else null)
                        .filterNotNull()
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
                Spacer(Modifier.height(Space.Sm))
                if (downloaded) {
                    SlimNavRow("Remove download") {
                        trackMenu = null
                        onRemoveR2(track)
                    }
                }
                Spacer(Modifier.height(Space.Section))
            }
        }
    }
}

private fun soundscapeSizeLabel(bytes: Long): String =
    if (bytes >= 1_000_000L) {
        "%.1f MB".format(bytes / 1_048_576.0)
    } else {
        "${(bytes / 1024L).coerceAtLeast(1)} KB"
    }

@Composable
private fun SoundscapeRow(
    title: String,
    meta: String? = null,
    playing: Boolean,
    busy: Boolean,
    playDescription: String,
    onPlay: () -> Unit,
    onOverflow: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (playing) Brand.RoseSoft else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            if (!meta.isNullOrBlank()) {
                Spacer(Modifier.height(Space.Xxs))
                Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
        }
        if (busy) {
            Text(
                "Getting…",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.size(Space.Sm))
        }
        Box(
            Modifier.size(48.dp)
                .clip(CircleShape)
                .clickable(enabled = !busy, onClick = onPlay)
                .semantics(mergeDescendants = true) {
                    contentDescription = playDescription
                    role = Role.Button
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (playing) SelvaneIcons.Pause else SelvaneIcons.Play,
                contentDescription = null,
                tint = if (playing) Brand.RoseGold else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(SelvaneIcons.IconSize),
            )
        }
        if (onOverflow != null) {
            OverflowButton("More for $title", onOverflow)
        }
    }
    HairlineDivider()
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
