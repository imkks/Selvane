package app.cycleoffline.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import app.cycleoffline.R
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.cycleoffline.biometricReady
import app.cycleoffline.data.BackupCodec
import app.cycleoffline.data.BodyProfileEntity
import app.cycleoffline.data.ExploreModePrefs
import app.cycleoffline.data.ModeSwitchMatrix
import app.cycleoffline.data.PersonalAnswers
import app.cycleoffline.data.PersonalizationStore
import app.cycleoffline.data.PostpartumBabyStore
import app.cycleoffline.data.planSummary
import app.cycleoffline.data.BackupCrypto
import app.cycleoffline.data.PinStore
import app.cycleoffline.data.Repository
import app.cycleoffline.health.PregnancyMath
import app.cycleoffline.data.RemotePackStore
import app.cycleoffline.health.BmiMath
import app.cycleoffline.reminders.ReminderPlan
import app.cycleoffline.reminders.ReminderPreferences
import app.cycleoffline.reminders.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pregnancy reminders (Wave B): Profile toggles go through Stream 3's
 * [ReminderPreferences] API, which persists in the "reminder_plan"
 * preferences file ([ReminderPlan.PREFS]) and reschedules immediately.
 * Keys there: pregWeekly (default on), pregDaily, pregVitamin,
 * appointmentEnabled, appointmentEpochDay, plus per-type hour/minute.
 * They only ever fire in pregnancy mode with a due date; leaving pregnancy
 * pauses them and keeps her choices for if she returns. The same key names
 * are carried in encrypted backups (see export/import below).
 */
/**
 * Body-input "actually entered" flags, in their own preferences file.
 * Settings.heightCm / prePregnancyWeightKg carry 165 cm / 60 kg defaults
 * with no entered marker, so without these flags Profile cannot tell her
 * real numbers from defaults — and BMI must never be shown from defaults.
 * The flags are also written into encrypted backups (see export/import).
 */
private const val EXPLORE_PAUSED_MESSAGE =
    "You're exploring sample data, so settings, reminders and PIN are " +
        "paused here — nothing has changed your real record. Exit the " +
        "sample to make changes for real."

private const val BODY_PREFS = "selvane_profile_body"
private const val KEY_HEIGHT_ENTERED = "body_height_entered"
private const val KEY_PRE_WEIGHT_ENTERED = "body_pre_weight_entered"

/**
 * Set by delete-everything and deliberately kept afterwards (it holds no
 * personal data): a belt-and-braces marker that demo/sample data must
 * never re-seed over a deleted record. The primary guard is Data's
 * explore-mode gate (seedIfEmpty seeds nothing without explicit explore).
 */
private const val PRIVACY_PREFS = "selvane_privacy"
private const val KEY_DEMO_SEED_DISABLED = "demo_seed_disabled"

/**
 * Left-aligned text links sit on the page grid: Material's default
 * TextButton content padding insets the text 12dp from the row labels
 * above it, so links that belong to the column (fingerprint, discreet
 * wording, clear appointment, sheet "Not now", sample exit) drop the
 * horizontal inset and keep only vertical breathing room. The 48dp
 * minimum height at each call site keeps the touch target.
 */
private val LeftGridTextButtonPadding =
    PaddingValues(horizontal = 0.dp, vertical = 8.dp)

// Validation ranges match BodyMath and the persistence coercion in
// MainActivity.loadSettings (height 80-250 cm, weight 20-350 kg) so a
// saved value can never silently change on reload.
private const val HEIGHT_MIN_CM = 80.0
private const val HEIGHT_MAX_CM = 250.0
private const val WEIGHT_MIN_KG = 20.0
private const val WEIGHT_MAX_KG = 350.0
private const val LB_PER_KG = 2.20462
private const val CM_PER_INCH = 2.54

private fun formatHeight(cm: Double, metric: Boolean): String =
    if (metric) "${cm.roundToInt()} cm"
    else {
        val totalInches = (cm / CM_PER_INCH).roundToInt()
        "${totalInches / 12} ft ${totalInches % 12} in"
    }

private fun formatWeight(kg: Double, metric: Boolean): String =
    if (metric) String.format(Locale.US, "%.1f kg", kg)
    else String.format(Locale.US, "%.1f lb", kg * LB_PER_KG)

private fun formatReminderTime(hour: Int, minute: Int): String =
    "%d:%02d %s".format(
        if (hour % 12 == 0) 12 else hour % 12, minute,
        if (hour < 12) "AM" else "PM",
    )

private fun parseDecimal(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()

private fun decimalDraft(value: Double): String =
    String.format(Locale.US, "%.1f", value).removeSuffix(".0")

fun Settings.toBackupMap(): Map<String, String> = mapOf(
    "mode" to mode.key,
    "cycleLength" to cycleLength.toString(),
    "periodLength" to periodLength.toString(),
    "lutealLength" to lutealLength.toString(),
    "dueEpochDay" to (dueEpochDay?.toString() ?: ""),
    "heightCm" to heightCm.toString(),
    "prePregnancyWeightKg" to prePregnancyWeightKg.toString(),
    "themeMode" to themeMode.key,
    // Legacy key kept so older builds restoring this backup keep the look.
    "darkTheme" to (themeMode != ThemeMode.LIGHT).toString(),
    "smartCalculate" to smartCalculate.toString(),
    "remindPeriod" to remindPeriod.toString(),
    "remindFertile" to remindFertile.toString(),
    "remindDaily" to remindDaily.toString(),
    "reminderHour" to reminderHour.toString(),
    "userName" to userName,
    "unitsMetric" to unitsMetric.toString(),
    "discreetMode" to discreetMode.toString(),
    "autoDownload" to autoDownload.toString(),
    "biometricUnlock" to biometricUnlock.toString(),
    "hideFromRecents" to hideFromRecents.toString(),
)

fun Settings.applyBackupMap(m: Map<String, String>): Settings = copy(
    mode = Mode.values().firstOrNull { it.key == m["mode"] } ?: mode,
    // Coerced to the Profile slider ranges: an out-of-range restored value
    // would crash Material3 Slider when this screen composes.
    cycleLength = (m["cycleLength"]?.toIntOrNull() ?: cycleLength).coerceIn(21, 40),
    periodLength = (m["periodLength"]?.toIntOrNull() ?: periodLength).coerceIn(2, 10),
    lutealLength = (m["lutealLength"]?.toIntOrNull() ?: lutealLength).coerceIn(9, 18),
    dueEpochDay = m["dueEpochDay"]?.toLongOrNull(),
    heightCm = (m["heightCm"]?.toDoubleOrNull() ?: heightCm).coerceIn(80.0, 250.0),
    prePregnancyWeightKg = (m["prePregnancyWeightKg"]?.toDoubleOrNull()
        ?: prePregnancyWeightKg).coerceIn(20.0, 350.0),
    onboarded = true,
    themeMode = ThemeMode.migrate(m["themeMode"], m["darkTheme"]?.toBooleanStrictOrNull()),
    smartCalculate = m["smartCalculate"]?.toBooleanStrictOrNull() ?: smartCalculate,
    remindPeriod = m["remindPeriod"]?.toBooleanStrictOrNull() ?: remindPeriod,
    remindFertile = m["remindFertile"]?.toBooleanStrictOrNull() ?: remindFertile,
    remindDaily = m["remindDaily"]?.toBooleanStrictOrNull() ?: remindDaily,
    reminderHour = (m["reminderHour"]?.toIntOrNull() ?: reminderHour).coerceIn(5, 22),
    userName = m["userName"] ?: userName,
    unitsMetric = m["unitsMetric"]?.toBooleanStrictOrNull() ?: unitsMetric,
    discreetMode = m["discreetMode"]?.toBooleanStrictOrNull() ?: discreetMode,
    autoDownload = m["autoDownload"]?.toBooleanStrictOrNull() ?: autoDownload,
    biometricUnlock = m["biometricUnlock"]?.toBooleanStrictOrNull() ?: biometricUnlock,
    hideFromRecents = m["hideFromRecents"]?.toBooleanStrictOrNull() ?: hideFromRecents,
)

/**
 * Sample-record banner for Profile: settings/reminders/PIN writes are
 * paused in explore (guarded at every write below), while restoring a
 * backup or deleting everything still works — those end explore.
 */
@Composable
private fun ExploreProfileBanner(onExitExplore: () -> Unit) {
    PlumCard {
        Text(
            "Sample record",
            style = MaterialTheme.typography.titleLarge,
            // tertiary = Apricot on dark, deepened apricot on light
            // (5.46:1 on LightCard); raw Apricot is 1.39:1 on ivory.
            color = MaterialTheme.colorScheme.tertiary,
        )
        Spacer(Modifier.height(Space.Xs))
        Text(
            "You're looking around with sample data. Settings, " +
                "reminders and PIN are paused here so nothing changes " +
                "your real record, and no reminders are scheduled. " +
                "Restoring a backup or deleting everything still works.",
            style = MaterialTheme.typography.bodyLarge,
        )
        TextButton(
            onClick = onExitExplore,
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = LeftGridTextButtonPadding,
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    repo: Repository,
    pinStore: PinStore,
    settings: Settings,
    personalAnswers: PersonalAnswers = PersonalAnswers(),
    onOpenQuestions: () -> Unit = {},
    onAnswersErased: () -> Unit = {},
    exploreMode: Boolean = false,
    onExitExplore: () -> Unit = {},
    // Restore/wipe end explore from here; AppRoot keeps its state in step.
    onExploreChanged: (Boolean) -> Unit = {},
    // Last, so trailing-lambda call sites keep binding here.
    onSettingsRaw: (Settings) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    // Explore is look-only in Profile too: every settings write below
    // goes through this guard (restore/wipe call onSettingsRaw
    // directly — those are how she leaves explore for real).
    val onSettings: (Settings) -> Unit = { next ->
        if (exploreMode) message = EXPLORE_PAUSED_MESSAGE
        else onSettingsRaw(next)
    }
    fun explorePaused(): Boolean {
        if (!exploreMode) return false
        message = EXPLORE_PAUSED_MESSAGE
        return true
    }
    var pinSet by remember { mutableStateOf(false) }
    var pinDialog by remember { mutableStateOf(false) }
    var exportDialog by remember { mutableStateOf(false) }
    var pendingExportPassword by remember { mutableStateOf<CharArray?>(null) }
    var pendingImportText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { pinSet = runCatching { pinStore.isPinSet() }.getOrDefault(false) }

    // Vault report data: her real record, counted live from Room.
    val periodLogs by repo.periodLogs.collectAsState(initial = null)
    val symptomLogs by repo.symptoms.collectAsState(initial = null)
    val weightLogs by repo.weights.collectAsState(initial = null)
    val letters by repo.letters.collectAsState(initial = null)
    val cycles by repo.cycles.collectAsState(initial = null)
    // id = -1 means "still loading"; a loaded null means never entered.
    val bodyProfile by repo.bodyProfile.collectAsState(initial = BodyProfileEntity(id = -1))
    val vaultLoaded = periodLogs != null && symptomLogs != null &&
        weightLogs != null && letters != null && cycles != null
    val recordCount = (periodLogs?.size ?: 0) + (symptomLogs?.size ?: 0) +
        (weightLogs?.size ?: 0) + (letters?.size ?: 0)
    val trackedDays = remember(periodLogs, symptomLogs, weightLogs) {
        (periodLogs.orEmpty().map { it.dateEpochDay } +
            symptomLogs.orEmpty().map { it.dateEpochDay } +
            weightLogs.orEmpty().map { it.dateEpochDay }).toSet()
    }
    val firstDay = trackedDays.minOrNull()
        ?: cycles.orEmpty().minOfOrNull { it.startEpochDay }
    val vaultPrefs = remember { context.getSharedPreferences("vault", Context.MODE_PRIVATE) }
    var lastExportDay by remember {
        mutableStateOf(runCatching { vaultPrefs.getLong("lastExportEpochDay", -1L) }.getOrDefault(-1L).takeIf { it >= 0 })
    }
    var exportPromptDismissedDay by remember {
        mutableStateOf(runCatching { vaultPrefs.getLong("exportPromptDismissedEpochDay", -1L) }.getOrDefault(-1L).takeIf { it >= 0 })
    }
    val todayEpochDay = LocalDate.now().toEpochDay()
    // Export as care, not nag: only once the record is worth keeping, at most
    // a gentle card, and "Not now" silences it for a month.
    val showExportPrompt = vaultLoaded && recordCount >= 10 &&
        (exportPromptDismissedDay == null || todayEpochDay - exportPromptDismissedDay!! >= 30) &&
        (if (lastExportDay == null) trackedDays.size >= 14
         else todayEpochDay - lastExportDay!! >= 90)

    // Body inputs: entered-flags distinguish her numbers from the 165 cm /
    // 60 kg Settings defaults. A non-default value (e.g. restored from an
    // older backup without flags) also counts as entered.
    val bodyPrefs = remember { context.getSharedPreferences(BODY_PREFS, Context.MODE_PRIVATE) }
    var heightEntered by remember {
        mutableStateOf(bodyPrefs.getBoolean(KEY_HEIGHT_ENTERED, false) || settings.heightCm != 165.0)
    }
    var preWeightEntered by remember {
        mutableStateOf(bodyPrefs.getBoolean(KEY_PRE_WEIGHT_ENTERED, false) || settings.prePregnancyWeightKg != 60.0)
    }

    // Pregnancy reminders: one state object read through Stream 3's API;
    // every setter persists + reschedules, then we re-read the truth.
    var pregReminders by remember { mutableStateOf(ReminderPreferences.read(context)) }
    fun setPregReminder(type: String, enabled: Boolean) {
        if (explorePaused()) return
        ReminderPreferences.setEnabled(context, type, enabled)
        pregReminders = ReminderPreferences.read(context)
    }

    // Real body measurements: body_profile table is the truth (null = not
    // entered, no defaults). Legacy Settings values count only when the
    // entered-flag/non-default check says she actually typed them, and are
    // migrated into the table once.
    val legacyHeightCm = settings.heightCm.takeIf { heightEntered }
    val legacyPreWeightKg = settings.prePregnancyWeightKg.takeIf { preWeightEntered }
    LaunchedEffect(bodyProfile) {
        if (!exploreMode && bodyProfile == null &&
            (legacyHeightCm != null || legacyPreWeightKg != null)) {
            runCatching { repo.saveBodyMeasurements(legacyHeightCm, legacyPreWeightKg) }
        }
    }
    val realHeightCm = bodyProfile?.heightCm ?: legacyHeightCm
    val realPreWeightKg = bodyProfile?.prePregnancyWeightKg ?: legacyPreWeightKg

    // Permission state is re-read on every ON_RESUME: she may grant or
    // revoke notifications / exact alarms in system settings and come
    // back, and a value read once at composition would lie to her.
    fun readNotificationsGranted(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
    var notificationsGranted by remember { mutableStateOf(readNotificationsGranted()) }
    var exactAlarmsGranted by remember {
        mutableStateOf(ReminderScheduler.canScheduleExact(context))
    }
    val lifecycleOwner = remember(context) { context as? LifecycleOwner }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsGranted = readNotificationsGranted()
                exactAlarmsGranted = ReminderScheduler.canScheduleExact(context)
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose { lifecycleOwner?.lifecycle?.removeObserver(observer) }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsGranted = granted
        message = if (granted) "Notifications allowed — reminders will appear on this phone."
        else "Notifications are off, so reminders can't appear. You can allow them in system settings."
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val password = pendingExportPassword
        pendingExportPassword = null
        if (uri != null && password != null) {
            scope.launch {
                try {
                    val envelope = withContext(Dispatchers.Default) {
                        BackupCrypto.encrypt(BackupCodec.encode(repo.snapshot(
                            settings.toBackupMap() + mapOf(
                                KEY_HEIGHT_ENTERED to heightEntered.toString(),
                                KEY_PRE_WEIGHT_ENTERED to preWeightEntered.toString(),
                                ReminderPreferences.KEY_WEEKLY to
                                    pregReminders.weeklyEnabled.toString(),
                                ReminderPreferences.KEY_DAILY to
                                    pregReminders.dailyEnabled.toString(),
                                ReminderPreferences.KEY_VITAMIN to
                                    pregReminders.vitaminEnabled.toString(),
                                ReminderPreferences.KEY_APPOINTMENT_ENABLED to
                                    pregReminders.appointmentEnabled.toString(),
                                ReminderPreferences.KEY_APPOINTMENT_DAY to
                                    (pregReminders.appointment?.toLocalDate()
                                        ?.toEpochDay()?.toString() ?: ""),
                            ),
                            // Context embeds letter photos (<=10MB each)
                            // in the encrypted backup.
                            context = context,
                        )), password)
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(envelope.toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open the chosen file")
                    }
                    val exportDay = LocalDate.now().toEpochDay()
                    vaultPrefs.edit().putLong("lastExportEpochDay", exportDay).apply()
                    lastExportDay = exportDay
                    message = "Encrypted backup saved. Keep the password safe — without it the file can't be opened."
                } catch (e: Exception) {
                    message = "That copy could not be saved"
                } finally {
                    password.fill(' ')
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    pendingImportText = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                            ?: error("Could not read the chosen file")
                    }
                } catch (e: Exception) {
                    message = "That backup could not be opened"
                }
            }
        }
    }

    var expandedRow by remember { mutableStateOf<String?>(null) }
    // Distill navigation: one sheet or one sub-screen at a time, both
    // owned here so every existing dialog/callback stays reachable.
    var sheet by remember { mutableStateOf<ProfileSheet?>(null) }
    var subScreen by remember { mutableStateOf<ProfileSubScreen?>(null) }
    BackHandler(enabled = subScreen != null) { subScreen = null }
    var nameDialog by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }
    fun toggleRow(row: String) { expandedRow = if (expandedRow == row) null else row }
    // A dismissed sheet must not reopen with a stale expanded row.
    LaunchedEffect(sheet) { if (sheet == null) expandedRow = null }

    // Safe mode switching (audit bypass fix). Profile previously wrote
    // settings.mode directly from the header pill and the mode chips,
    // skipping the flows every other screen uses. This mirrors AppRoot's
    // requestMode exactly, inside Profile because App.kt owns that copy:
    // leaving pregnancy opens the gentle end-of-pregnancy flow, entering
    // pregnancy without a due date asks for a due/LMP date first, and
    // period <-> trying is a plain non-destructive switch. No path here
    // deletes logs, letters, weights or history.
    var endFlowTarget by remember { mutableStateOf<Mode?>(null) }
    var showEndFlow by remember { mutableStateOf(false) }
    var showPregnancyStart by remember { mutableStateOf(false) }
    var confirmPregnancyReturn by remember { mutableStateOf(false) }
    var switchNote by remember { mutableStateOf<String?>(null) }
    var showDueEdit by remember { mutableStateOf(false) }
    var dateTarget by remember { mutableStateOf<ProfileDateTarget?>(null) }
    var pickedDueDate by remember { mutableStateOf<LocalDate?>(null) }
    var pregnancyStartByLmp by remember { mutableStateOf(false) }
    fun requestMode(target: Mode) {
        if (explorePaused()) return
        when {
            target == settings.mode -> Unit
            settings.mode == Mode.PREGNANCY -> {
                endFlowTarget = target
                showEndFlow = true
            }
            target == Mode.PREGNANCY && settings.dueEpochDay == null ->
                showPregnancyStart = true
            target == Mode.PREGNANCY -> confirmPregnancyReturn = true
            else -> {
                // Safe, non-destructive switch (ModeSwitchMatrix: all 25
                // pairs allowed, nothing deleted). Postpartum/baby
                // transitions state that plainly, once.
                if (target == Mode.POSTPARTUM || target == Mode.BABY ||
                    settings.mode == Mode.POSTPARTUM || settings.mode == Mode.BABY
                ) {
                    switchNote = ModeSwitchMatrix.switchNote(
                        settings.mode.toMode5(), target.toMode5(),
                    )
                }
                onSettings(settings.copy(mode = target))
            }
        }
    }

    // Values for the quiet main rows, computed once from the same state
    // the sheets edit.
    val latestWeight = weightLogs.orEmpty().maxByOrNull { it.dateEpochDay }
    val bmiValue = if (realHeightCm != null &&
        (latestWeight?.weightKg ?: realPreWeightKg) != null
    ) {
        runCatching {
            BmiMath.bmi(latestWeight?.weightKg ?: realPreWeightKg!!, realHeightCm)
        }.getOrNull()
    } else null
    val anyCycleReminder = settings.remindPeriod ||
        settings.remindFertile || settings.remindDaily
    val enabledReminderCount =
        listOf(settings.remindPeriod, settings.remindFertile, settings.remindDaily)
            .count { it } +
            listOf(
                pregReminders.affirmationEnabled, pregReminders.habitEnabled,
                pregReminders.eveningEnabled,
            ).count { it } +
            if (settings.mode == Mode.PREGNANCY) {
                listOf(
                    pregReminders.weeklyEnabled, pregReminders.dailyEnabled,
                    pregReminders.vitaminEnabled,
                    pregReminders.appointmentEnabled &&
                        pregReminders.appointment != null,
                ).count { it }
            } else 0
    val notificationsGrantedMain = notificationsGranted

    when (subScreen) {
        ProfileSubScreen.REMINDERS -> {
            // Reminders sub-screen: one toggle grammar everywhere
            // (label + time + switch). Pregnancy toggles exist only in
            // pregnancy mode; explanations live in Privacy & terms.
            // notificationsGranted / exactAlarmsGranted are the
            // ON_RESUME-refreshed state from above, not one-off reads.
            val cycleTime = formatReminderTime(settings.reminderHour, 0)
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
            ) {
                Spacer(Modifier.height(20.dp))
                BackLink { subScreen = null }
                Spacer(Modifier.height(8.dp))
                Text("Reminders", style = MaterialTheme.typography.headlineLarge)
                if (exploreMode) {
                    Spacer(Modifier.height(12.dp))
                    ExploreProfileBanner(onExitExplore)
                }
                if (!notificationsGranted || !exactAlarmsGranted) {
                    Spacer(Modifier.height(12.dp))
                    if (!notificationsGranted) {
                        Text(
                            "Notifications aren't allowed, so reminders " +
                                "can't appear on this phone yet.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            enabled = !exploreMode,
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermission.launch(
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("Allow notifications") }
                    }
                    if (!exactAlarmsGranted) {
                        if (!notificationsGranted) Spacer(Modifier.height(12.dp))
                        Text(
                            "Exact alarms aren't granted yet, so reminders " +
                                "may arrive a little late.",
                            color = secondaryContentColor(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            enabled = !exploreMode,
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    context.startActivity(
                                        Intent(
                                            AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        ).setData(
                                            Uri.parse("package:${context.packageName}"),
                                        ),
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("Allow exact alarms") }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (settings.discreetMode) {
                    Text(
                        "Wording is discreet.",
                        color = secondaryContentColor(),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    // Hint only; the full explanation lives in the pane.
                    TextButton(
                        onClick = { subScreen = ProfileSubScreen.PRIVACY },
                        modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = LeftGridTextButtonPadding,
                    ) {
                        Text(
                            "Reminders show their full wording — " +
                                "make them discreet",
                        )
                    }
                }
                GroupLabel("Cycle")
                SelvaneToggleRow("Period in two days", settings.remindPeriod,
                    cycleTime.takeIf { settings.remindPeriod },
                    enabled = !exploreMode) {
                    onSettings(settings.copy(remindPeriod = it))
                }
                DividerLine()
                SelvaneToggleRow("Fertile window starts", settings.remindFertile,
                    cycleTime.takeIf { settings.remindFertile },
                    enabled = !exploreMode) {
                    onSettings(settings.copy(remindFertile = it))
                }
                DividerLine()
                SelvaneToggleRow(
                    stringResource(R.string.reminder_daily_log),
                    settings.remindDaily, cycleTime.takeIf { settings.remindDaily },
                    enabled = !exploreMode,
                ) { onSettings(settings.copy(remindDaily = it)) }
                if (anyCycleReminder && !exploreMode) {
                    // Same Earlier/Later grammar as every other reminder
                    // time — no slider, no giant value. The three cycle
                    // toggles above share this one time (shown on each
                    // row); it steps by the hour, clamped 5 AM–10 PM.
                    ReminderTimeStepper(
                        hour = settings.reminderHour.coerceIn(5, 22),
                        minute = 0,
                        label = "All cycle reminders",
                        stepMinutes = 60,
                        clampMinutes = (5 * 60)..(22 * 60),
                        onChange = { h, _ ->
                            onSettings(settings.copy(reminderHour = h))
                        },
                    )
                }

                GroupLabel("Wellbeing")
                SelvaneToggleRow(
                    stringResource(R.string.reminder_affirmation),
                    pregReminders.affirmationEnabled,
                    formatReminderTime(
                        pregReminders.affirmationHour, pregReminders.affirmationMinute,
                    ).takeIf { pregReminders.affirmationEnabled },
                    enabled = !exploreMode,
                ) { setPregReminder(ReminderPlan.TYPE_AFFIRMATION, it) }
                if (pregReminders.affirmationEnabled && !exploreMode) {
                    ReminderTimeStepper(
                        hour = pregReminders.affirmationHour,
                        minute = pregReminders.affirmationMinute,
                        onChange = { h, m ->
                            ReminderPreferences.setTime(
                                context, ReminderPlan.TYPE_AFFIRMATION, h, m,
                            )
                            pregReminders = ReminderPreferences.read(context)
                        },
                    )
                }
                DividerLine()
                SelvaneToggleRow(
                    stringResource(R.string.reminder_habit),
                    pregReminders.habitEnabled,
                    formatReminderTime(pregReminders.habitHour, pregReminders.habitMinute)
                        .takeIf { pregReminders.habitEnabled },
                    enabled = !exploreMode,
                ) { setPregReminder(ReminderPlan.TYPE_HABIT, it) }
                if (pregReminders.habitEnabled && !exploreMode) {
                    ReminderTimeStepper(
                        hour = pregReminders.habitHour,
                        minute = pregReminders.habitMinute,
                        onChange = { h, m ->
                            ReminderPreferences.setTime(
                                context, ReminderPlan.TYPE_HABIT, h, m,
                            )
                            pregReminders = ReminderPreferences.read(context)
                        },
                    )
                    var habitLabelDraft by remember(pregReminders.habitLabel) {
                        mutableStateOf(pregReminders.habitLabel ?: "")
                    }
                    OutlinedTextField(
                        habitLabelDraft,
                        { habitLabelDraft = it.take(60) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                        label = { Text("Habit name (optional)") },
                        singleLine = true,
                        shape = Radius.Control,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            ReminderPreferences.setHabitLabel(context, habitLabelDraft)
                            pregReminders = ReminderPreferences.read(context)
                            message = "Habit name saved, only on this phone."
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Save") }
                    Spacer(Modifier.height(8.dp))
                }
                DividerLine()
                SelvaneToggleRow(
                    stringResource(R.string.reminder_evening),
                    pregReminders.eveningEnabled,
                    formatReminderTime(pregReminders.eveningHour, pregReminders.eveningMinute)
                        .takeIf { pregReminders.eveningEnabled },
                    enabled = !exploreMode,
                ) { setPregReminder(ReminderPlan.TYPE_EVENING, it) }
                if (pregReminders.eveningEnabled && !exploreMode) {
                    ReminderTimeStepper(
                        hour = pregReminders.eveningHour,
                        minute = pregReminders.eveningMinute,
                        onChange = { h, m ->
                            ReminderPreferences.setTime(
                                context, ReminderPlan.TYPE_EVENING, h, m,
                            )
                            pregReminders = ReminderPreferences.read(context)
                        },
                    )
                }

                if (settings.mode == Mode.PREGNANCY) {
                    GroupLabel(stringResource(R.string.profile_pregnancy_reminders))
                    SelvaneToggleRow(
                        "Weekly milestone", pregReminders.weeklyEnabled,
                        formatReminderTime(pregReminders.weeklyHour, pregReminders.weeklyMinute)
                            .takeIf { pregReminders.weeklyEnabled },
                        enabled = !exploreMode,
                    ) { setPregReminder(ReminderPlan.TYPE_PREG_WEEKLY, it) }
                    if (pregReminders.weeklyEnabled && !exploreMode) {
                        ReminderTimeStepper(
                            hour = pregReminders.weeklyHour,
                            minute = pregReminders.weeklyMinute,
                            onChange = { h, m ->
                                ReminderPreferences.setTime(
                                    context, ReminderPlan.TYPE_PREG_WEEKLY, h, m,
                                )
                                pregReminders = ReminderPreferences.read(context)
                            },
                        )
                    }
                    DividerLine()
                    SelvaneToggleRow(
                        "Daily pregnancy note", pregReminders.dailyEnabled,
                        formatReminderTime(pregReminders.dailyHour, pregReminders.dailyMinute)
                            .takeIf { pregReminders.dailyEnabled },
                        enabled = !exploreMode,
                    ) { setPregReminder(ReminderPlan.TYPE_PREG_DAILY, it) }
                    if (pregReminders.dailyEnabled && !exploreMode) {
                        ReminderTimeStepper(
                            hour = pregReminders.dailyHour,
                            minute = pregReminders.dailyMinute,
                            onChange = { h, m ->
                                ReminderPreferences.setTime(
                                    context, ReminderPlan.TYPE_PREG_DAILY, h, m,
                                )
                                pregReminders = ReminderPreferences.read(context)
                            },
                        )
                    }
                    DividerLine()
                    SelvaneToggleRow(
                        "Vitamin reminder", pregReminders.vitaminEnabled,
                        formatReminderTime(pregReminders.vitaminHour, pregReminders.vitaminMinute)
                            .takeIf { pregReminders.vitaminEnabled },
                        enabled = !exploreMode,
                    ) { setPregReminder(ReminderPlan.TYPE_PREG_VITAMIN, it) }
                    if (pregReminders.vitaminEnabled && !exploreMode) {
                        ReminderTimeStepper(
                            hour = pregReminders.vitaminHour,
                            minute = pregReminders.vitaminMinute,
                            onChange = { h, m ->
                                ReminderPreferences.setTime(
                                    context, ReminderPlan.TYPE_PREG_VITAMIN, h, m,
                                )
                                pregReminders = ReminderPreferences.read(context)
                            },
                        )
                    }
                    DividerLine()
                    // Value = when the reminder actually arrives:
                    // day before normally, two hours before near-term,
                    // none when under two hours away or past.
                    val appointmentCopy =
                        appointmentReminderCopy(pregReminders.appointment)
                    SelvaneToggleRow(
                        "Appointment reminder", pregReminders.appointmentEnabled,
                        if (!pregReminders.appointmentEnabled) null
                        else appointmentCopy.first,
                        enabled = !exploreMode,
                        sublabel = appointmentCopy.second,
                        // Value is short ("Day before"); the full
                        // timing (with the clock time) is spoken.
                        valueDescription = appointmentCopy.third,
                    ) { setPregReminder(ReminderPlan.TYPE_APPOINTMENT, it) }
                    if (pregReminders.appointmentEnabled) {
                        SettingsRow(
                            "Appointment date",
                            pregReminders.appointment?.let { appt ->
                                appt.toLocalDate().format(dateFmt)
                            } ?: "Not set",
                        ) { if (!explorePaused()) dateTarget = ProfileDateTarget.APPOINTMENT }
                        pregReminders.appointment?.let { appt ->
                            // This stepper edits the appointment's own
                            // time; the reminder follows it a day earlier.
                            ReminderTimeStepper(
                                hour = appt.hour,
                                minute = appt.minute,
                                label = "Appointment time · " +
                                    formatReminderTime(appt.hour, appt.minute),
                                onChange = { h, m ->
                                    if (!exploreMode) ReminderPreferences.setAppointment(
                                        context, appt.toLocalDate(), h, m,
                                    )
                                    pregReminders =
                                        ReminderPreferences.read(context)
                                },
                            )
                        }
                        if (pregReminders.appointment != null) {
                            TextButton(
                                onClick = {
                                    if (!explorePaused()) ReminderPreferences.clearAppointment(context)
                                    pregReminders = ReminderPreferences.read(context)
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                                contentPadding = LeftGridTextButtonPadding,
                            ) { Text("Clear appointment date") }
                        }
                    }
                }

                // Bottom breathing room only: the Scaffold already
                // pads content clear of the navigation bar, so 28dp
                // (not 96) keeps the last row off the bar's top edge
                // without a screen of dead scroll.
                Spacer(Modifier.height(28.dp))
            }
        }
        ProfileSubScreen.PRIVACY -> {
            // Privacy, discretion & terms pane: every verbose explanation
            // that used to sit on Profile lives here, once. Sections are
            // collapsible (Discretion open first, its toggles reachable
            // without scrolling reading matter); TOC chips expand and
            // jump to a section instead of dumping the whole pane on her.
            val privacyScroll = rememberScrollState()
            val sectionOffsets = remember { mutableMapOf<String, Int>() }
            var expandedSections by remember {
                mutableStateOf(setOf("discretion"))
            }
            fun sectionAnchor(key: String) = Modifier.onGloballyPositioned {
                sectionOffsets[key] = it.positionInParent().y.toInt()
            }
            fun toggleSection(key: String) {
                expandedSections = if (key in expandedSections) {
                    expandedSections - key
                } else {
                    expandedSections + key
                }
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(privacyScroll)
                    .padding(horizontal = 24.dp),
            ) {
                Spacer(Modifier.height(20.dp))
                BackLink { subScreen = null }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Privacy, discretion & terms",
                    style = MaterialTheme.typography.headlineLarge,
                )
                Spacer(Modifier.height(12.dp))
                if (exploreMode) ExploreProfileBanner(onExitExplore)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "discretion" to "Discretion",
                        "phone" to "On this phone",
                        "data" to "Your data",
                        "predictions" to "Predictions",
                        "terms" to "Terms",
                        "about" to "About",
                    ).forEach { (key, label) ->
                        // Jump chips, not choices: selectable = false so
                        // TalkBack hears a button, not a selection state.
                        // The highlight only mirrors "section is open".
                        SelvaneChip(
                            label,
                            selected = key in expandedSections,
                            selectable = false,
                        ) {
                            // Expanding never moves this section's own
                            // header, so the recorded offset stays true.
                            expandedSections = expandedSections + key
                            sectionOffsets[key]?.let { offset ->
                                scope.launch { privacyScroll.animateScrollTo(offset) }
                            }
                        }
                    }
                }

                Box(sectionAnchor("discretion")) {
                    PaneSection(
                        stringResource(R.string.profile_discretion),
                        expanded = "discretion" in expandedSections,
                    ) { toggleSection("discretion") }
                }
                if ("discretion" in expandedSections) {
                    PrivacyToggle(
                        label = "Discreet notifications",
                        explanation = "Reminders say only \u201CA quiet note from Selvane\u201D — " +
                            "nothing about periods or fertile days, even on the lock screen. " +
                            "A habit name shows in the reminder itself, never on the " +
                            "lock screen and never in discreet mode.",
                        checked = settings.discreetMode,
                        enabled = !exploreMode,
                    ) { onSettings(settings.copy(discreetMode = it)) }
                    DividerLine()
                    PrivacyToggle(
                        label = "Hide from recent apps",
                        explanation = "Selvane won't appear in recent apps, and screenshots " +
                            "are blocked while this is on. Open it again from its icon.",
                        checked = settings.hideFromRecents,
                        enabled = !exploreMode,
                    ) { onSettings(settings.copy(hideFromRecents = it)) }
                    DividerLine()
                    PrivacyToggle(
                        label = "Auto-download content",
                        // The nothing-leaves promise is stated once, in
                        // Your data — not repeated under every toggle.
                        explanation = "New stories, backgrounds and soundscapes download " +
                            "automatically from Selvane's server (big files on " +
                            "Wi-Fi only). Downloads only — your record is never sent.",
                        checked = settings.autoDownload,
                        enabled = !exploreMode,
                    ) { onSettings(settings.copy(autoDownload = it)) }
                    DividerLine()
                    val biometricAvailable = remember { biometricReady(context) }
                    PrivacyToggle(
                        label = "Fingerprint or face",
                        explanation = when {
                            settings.biometricUnlock && !pinSet ->
                                "Saved on, but it can't work without a PIN — " +
                                    "set a PIN lock on Profile, or turn this off."
                            settings.biometricUnlock && !biometricAvailable ->
                                "Saved on, but this phone has no fingerprint " +
                                    "or face set up, so your PIN does the job."
                            !pinSet -> "Set a PIN lock on Profile first — fingerprint " +
                                "or face sits beside it, never instead of it."
                            !biometricAvailable -> "This phone has no fingerprint or face " +
                                "set up, so your PIN does the job."
                            else -> "Fingerprint or face opens Selvane. " +
                                "Your PIN always works too."
                        },
                        // Checked shows the stored choice, never a masked one;
                        // turning it off is always allowed.
                        checked = settings.biometricUnlock,
                        enabled = !exploreMode &&
                            ((pinSet && biometricAvailable) ||
                                settings.biometricUnlock),
                    ) { onSettings(settings.copy(biometricUnlock = it)) }
                }

                Box(sectionAnchor("phone")) {
                    PaneSection(
                        "On this phone",
                        expanded = "phone" in expandedSections,
                    ) { toggleSection("phone") }
                }
                if ("phone" in expandedSections) {
                    // Vault report: proof, not slogan — every number is
                    // counted from her record or read from Android itself.
                    val monthName = LocalDate.now().month
                        .getDisplayName(TextStyle.FULL, Locale.getDefault())
                    Text(
                        "$monthName, on this phone",
                        // tertiary: Apricot on dark, deepened apricot
                        // on light (4.98:1 on Ivory).
                        color = MaterialTheme.colorScheme.tertiary,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(4.dp))
                    val dbBytes = remember {
                        runCatching { context.getDatabasePath("cycle-offline.db").length() }
                            .getOrDefault(0L)
                    }
                    // Requested is not held: read both lists from
                    // Android, keyed on the resume-refreshed grant
                    // state so revoking in system settings shows here.
                    val permissionLists = remember(
                        notificationsGranted, exactAlarmsGranted,
                    ) {
                        runCatching {
                            @Suppress("DEPRECATION")
                            val info = context.packageManager.getPackageInfo(
                                context.packageName, PackageManager.GET_PERMISSIONS,
                            )
                            val requested =
                                info.requestedPermissions?.toList().orEmpty()
                            val flags = info.requestedPermissionsFlags
                            val granted = requested.filterIndexed { index, permission ->
                                when (permission) {
                                    // Special-access permissions: the
                                    // scheduler/notification checks are
                                    // the truth, not the install flag.
                                    Manifest.permission.SCHEDULE_EXACT_ALARM ->
                                        exactAlarmsGranted
                                    Manifest.permission.POST_NOTIFICATIONS ->
                                        notificationsGranted
                                    else -> flags != null && index < flags.size &&
                                        flags[index] and
                                        android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
                                }
                            }
                            requested to granted
                        }.getOrDefault(emptyList<String>() to emptyList())
                    }
                    val (requestedPermissions, grantedPermissions) = permissionLists
                    VaultRow(
                        "Held on this phone",
                        if (!vaultLoaded) "Counting…"
                        else "$recordCount records" +
                            if (dbBytes > 0) " · ${formatBytes(dbBytes)}" else "",
                    )
                    VaultRow(
                        "Days you've tracked",
                        if (!vaultLoaded) "Counting…"
                        else buildString {
                            append("${trackedDays.size}")
                            firstDay?.let {
                                append(" · since ${LocalDate.ofEpochDay(it).format(shortFmt)}")
                            }
                        },
                    )
                    // Just the number: the promise behind it is stated
                    // once, in Your data below. Downloads are inbound
                    // and disclosed there (and in the cache row below).
                    VaultRow("Your record sent anywhere", "0 bytes")
                    val cdnCachedBytes = remember {
                        runCatching { RemotePackStore.cachedBytes(context) }
                            .getOrDefault(0L)
                    }
                    if (cdnCachedBytes > 0L) {
                        VaultRow("Downloaded media cache", formatBytes(cdnCachedBytes))
                    }
                    VaultRow(
                        "Last encrypted export",
                        lastExportDay?.let { LocalDate.ofEpochDay(it).format(dateFmt) }
                            ?: "None yet",
                    )
                    VaultRow(
                        "Permissions granted",
                        grantedPermissions.map { humanPermission(it) }
                            .ifEmpty { listOf("None") }.joinToString(" · "),
                    )
                    VaultRow(
                        "Permissions requested",
                        requestedPermissions.map { humanPermission(it) }
                            .ifEmpty { listOf("None") }.joinToString(" · "),
                    )
                }

                Box(sectionAnchor("data")) {
                    PaneSection(
                        "Your data",
                        expanded = "data" in expandedSections,
                    ) { toggleSection("data") }
                }
                if ("data" in expandedSections) {
                    // The one statement of the promise; downloads, the
                    // vault row and the entry row no longer repeat it.
                    PaneText(stringResource(R.string.privacy_nothing_leaves))
                    // Inbound is disclosed plainly: content packs come
                    // from Selvane's server; the record never goes out.
                    PaneText(stringResource(R.string.privacy_downloads_body))
                    PaneText(
                        "Your name is used only for greetings here. Your " +
                            "setup answers can be revisited or erased from Profile.",
                    )
                    // No backup paragraph: export/import explain
                    // themselves in the Backup sheet and its dialogs.
                    PaneText(
                        "Switching mode never deletes your logs, letters or " +
                            "history. Pregnancy reminders pause when you leave " +
                            "pregnancy, and your choices are kept for if you return.",
                    )
                }

                Box(sectionAnchor("predictions")) {
                    PaneSection(
                        "How predictions work",
                        expanded = "predictions" in expandedSections,
                    ) { toggleSection("predictions") }
                }
                if ("predictions" in expandedSections) {
                    PaneText(
                        "Predictions come from the cycle, period and luteal lengths " +
                            "you set under Cycle & dates. With smart-calculate on, " +
                            "Selvane learns from your history instead and ignores " +
                            "irregular cycles.",
                    )
                    PaneText(
                        "A due date is worked out as 280 days from the " +
                            "first day of your last period. Change it whenever your " +
                            "dates change.",
                    )
                    PaneText(
                        "BMI is worked out from the height and weight you enter, " +
                            "and only then — Selvane never guesses it from sample " +
                            "numbers.",
                    )
                }

                Box(sectionAnchor("terms")) {
                    PaneSection(
                        "Terms",
                        expanded = "terms" in expandedSections,
                    ) { toggleSection("terms") }
                }
                if ("terms" in expandedSections) {
                    PaneText(stringResource(R.string.privacy_predictions_estimate))
                    PaneText(
                        "Stories, articles and soundscapes are general " +
                            "information for your personal use in Selvane — " +
                            "they don't replace care from your own clinician.",
                    )
                    PaneText(
                        "Delete everything removes your logs, letters, weights, " +
                            "answers, PIN and reminders from this phone and returns " +
                            "Selvane to first-run. Encrypted backups you exported, " +
                            "and photos in your phone's gallery, are not touched.",
                    )
                }

                Box(sectionAnchor("about")) {
                    PaneSection(
                        "About",
                        expanded = "about" in expandedSections,
                    ) { toggleSection("about") }
                }
                if ("about" in expandedSections) {
                    PaneText(
                        "${Brand.AppName} ${app.cycleoffline.BuildConfig.VERSION_NAME} — ${Brand.Tagline}",
                    )
                }
                Spacer(Modifier.height(28.dp))
            }
        }
        null -> {
            // Profile proper (distill): identity + three quiet groups of
            // rows, no cards, no header. Detail lives in sheets and the
            // two sub-screens above.
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
            ) {
                Spacer(Modifier.height(20.dp))
                Text(
                    stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineLarge,
                )
                Spacer(Modifier.height(8.dp))
                if (exploreMode) ExploreProfileBanner(onExitExplore)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .clickable { if (!explorePaused()) nameDialog = true }
                        .semantics(mergeDescendants = true) {
                            contentDescription =
                                settings.userName.ifBlank { "Add your name" } +
                                ", " + modeLongLabel(settings.mode) +
                                if (vaultLoaded) ", $recordCount records" else "" +
                                ". Edit your name"
                            role = Role.Button
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AvatarDisc(settings.userName, size = 52)
                    Column(Modifier.weight(1f)) {
                        Text(
                            settings.userName.ifBlank { "Add your name" },
                            color = if (settings.userName.isBlank()) {
                                secondaryContentColor()
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (!vaultLoaded) modeLongLabel(settings.mode)
                            else modeLongLabel(settings.mode) + " · " +
                                if (recordCount == 1) "1 record"
                                else "$recordCount records",
                            color = secondaryContentColor(),
                            style = RowTextStyles.value,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // Same fixed chevron box/column as SettingsRow.
                    Box(
                        Modifier.size(SelvaneIcons.IconSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            SelvaneIcons.ChevronRight, contentDescription = null,
                            tint = secondaryContentColor(),
                            modifier = Modifier.size(SelvaneIcons.IconSize),
                        )
                    }
                }

                GroupLabel("Tracking")
                SettingsRow("Tracking mode", modePillLabel(settings.mode)) {
                    if (!explorePaused()) sheet = ProfileSheet.MODE
                }
                DividerLine()
                SettingsRow(
                    "Cycle & dates",
                    if (settings.mode == Mode.PREGNANCY && settings.dueEpochDay != null)
                        "Due " + LocalDate.ofEpochDay(settings.dueEpochDay!!)
                            .format(shortFmt)
                    // One line, units attached: "28d cycle · 5d period".
                    // Luteal length lives in the sheet (and in the
                    // spoken description below), not squeezed in here.
                    else "${settings.cycleLength}d cycle · " +
                        "${settings.periodLength}d period",
                    valueDescription =
                        if (settings.mode == Mode.PREGNANCY &&
                            settings.dueEpochDay != null
                        ) null
                        else "Cycle ${settings.cycleLength} days, " +
                            "period ${settings.periodLength} days, " +
                            "luteal ${settings.lutealLength} days",
                    // The value is the data and the label is short
                    // enough to wrap in full ("Cycle &" / "dates") at
                    // 360dp x1.3, so this row trades the 45% cap for
                    // the label-wrap guarantee and the value stays
                    // on one line instead of ellipsising.
                    valueMaxFraction = 0.62f,
                ) { if (!explorePaused()) sheet = ProfileSheet.CYCLE }
                DividerLine()
                SettingsRow(
                    "Reminders",
                    when {
                        enabledReminderCount == 0 -> "Off"
                        // Short value ("3 on · muted") fits the 45%
                        // cap at 360dp x1.3 without ellipsising; the
                        // full wording is spoken via valueDescription.
                        !notificationsGrantedMain ->
                            "$enabledReminderCount on · muted"
                        else -> "$enabledReminderCount on"
                    },
                    valueDescription =
                        if (enabledReminderCount > 0 &&
                            !notificationsGrantedMain
                        ) {
                            "$enabledReminderCount reminders on, but " +
                                "notifications are off, so they can't " +
                                "appear on this phone"
                        } else null,
                ) { subScreen = ProfileSubScreen.REMINDERS }

                GroupLabel("You")
                SettingsRow(
                    "Body",
                    when {
                        bmiValue != null ->
                            "BMI " + String.format(Locale.US, "%.1f", bmiValue)
                        realHeightCm != null ->
                            formatHeight(realHeightCm, settings.unitsMetric)
                        else -> "Not set"
                    },
                ) { if (!explorePaused()) sheet = ProfileSheet.BODY }
                DividerLine()
                SettingsRow(
                    "Your answers",
                    if (personalAnswers.answeredCount > 0)
                        "${personalAnswers.answeredCount} answered"
                    else "None yet",
                ) { if (!explorePaused()) sheet = ProfileSheet.ANSWERS }

                GroupLabel("General")
                // v0.7.3 deliberate migration: System/Light/Dark.
                // Legacy darkTheme Boolean migrates to a pinned
                // Dark/Light; backups carry both keys (see toBackupMap).
                Text(
                    "Theme",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = Space.Page, vertical = Space.Xs),
                )
                Row(
                    Modifier.padding(horizontal = Space.Page, vertical = Space.Xs),
                    horizontalArrangement = Arrangement.spacedBy(Space.Xs),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        SelvaneChip(
                            label = mode.label,
                            selected = settings.themeMode == mode,
                            enabled = !exploreMode,
                        ) { onSettings(settings.copy(themeMode = mode)) }
                    }
                }
                DividerLine()
                SettingsRow(
                    "Units",
                    if (settings.unitsMetric) "kg, cm" else "lb, ft/in",
                ) { if (!explorePaused()) sheet = ProfileSheet.UNITS }

                GroupLabel("Privacy & data")
                SettingsRow(
                    "Privacy, discretion & terms",
                    // Short value: the label is the long one here and
                    // must wrap in full at 360dp x1.3; the spoken
                    // description still names everything inside.
                    "Discretion",
                    valueDescription = "Discretion, downloads, fingerprint",
                ) { subScreen = ProfileSubScreen.PRIVACY }
                DividerLine()
                SettingsRow(
                    "Backup",
                    // Short values that fit the 45% cap at 360dp x1.3
                    // without ellipsising; the nudge ("worth a copy")
                    // is spoken in full via valueDescription.
                    when {
                        lastExportDay != null && showExportPrompt ->
                            LocalDate.ofEpochDay(lastExportDay!!)
                                .format(shortFmt) + " · copy due"
                        lastExportDay != null ->
                            "Exported " + LocalDate.ofEpochDay(lastExportDay!!)
                                .format(shortFmt)
                        showExportPrompt -> "Copy due"
                        else -> "No export yet"
                    },
                    valueDescription = when {
                        lastExportDay != null && showExportPrompt ->
                            "Last export " +
                                LocalDate.ofEpochDay(lastExportDay!!)
                                    .format(shortFmt) +
                                ", worth making a copy"
                        showExportPrompt ->
                            "No export yet, worth making a copy"
                        else -> null
                    },
                ) { sheet = ProfileSheet.BACKUP }
                DividerLine()
                // Chevron row, not a toggle: tapping opens PIN setup /
                // change / remove, it never flips the lock directly.
                SettingsRow("PIN lock", if (pinSet) "On" else "Off") {
                    if (!explorePaused()) pinDialog = true
                }
                // Fingerprint/face lives in the privacy pane, beside the
                // other discretion toggles — say so where PIN is managed.
                TextButton(
                    onClick = { subScreen = ProfileSubScreen.PRIVACY },
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = LeftGridTextButtonPadding,
                ) {
                    Text(
                        if (settings.biometricUnlock)
                            "Fingerprint or face is on — manage it in " +
                                "Privacy, discretion & terms"
                        else
                            "Fingerprint or face sits beside your PIN, in " +
                                "Privacy, discretion & terms",
                    )
                }

                Spacer(Modifier.height(32.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(
                        onClick = { deleteDialog = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Delete everything", color = MaterialTheme.colorScheme.error)
                    }
                }
                // Bottom breathing room: Scaffold padding already
                // clears the navigation bar (see Reminders).
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    sheet?.let { current ->
        ModalBottomSheet(
            onDismissRequest = { sheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
            ) {
                when (current) {
                    ProfileSheet.MODE -> {
                        SheetTitle("Tracking mode")
                        Mode.values().forEach { m ->
                            CheckRow(
                                modeLongLabel(m),
                                checked = settings.mode == m,
                            ) {
                                if (m != settings.mode) {
                                    sheet = null
                                    requestMode(m)
                                }
                            }
                            if (m != Mode.values().last()) DividerLine()
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Nothing is deleted.",
                            color = secondaryContentColor(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    ProfileSheet.CYCLE -> {
                        SheetTitle("Cycle & dates")
                        SliderBlock(
                            label = "Cycle length",
                            valueText = "${settings.cycleLength} days",
                            value = settings.cycleLength.coerceIn(21, 40).toFloat(),
                            valueRange = 21f..40f, steps = 18,
                        ) { onSettings(settings.copy(cycleLength = it.toInt())) }
                        SliderBlock(
                            label = "Period length",
                            valueText = "${settings.periodLength} days",
                            value = settings.periodLength.coerceIn(2, 10).toFloat(),
                            valueRange = 2f..10f, steps = 7,
                        ) { onSettings(settings.copy(periodLength = it.toInt())) }
                        SliderBlock(
                            label = "Luteal phase",
                            valueText = "${settings.lutealLength} days",
                            value = settings.lutealLength.coerceIn(9, 18).toFloat(),
                            valueRange = 9f..18f, steps = 8,
                        ) { onSettings(settings.copy(lutealLength = it.toInt())) }
                        DividerLine()
                        SelvaneToggleRow(
                            "Smart-calculate",
                            settings.smartCalculate,
                            enabled = !exploreMode,
                            sublabel = "Learn from my history, " +
                                "ignoring irregular cycles",
                        ) { onSettings(settings.copy(smartCalculate = it)) }
                        if (settings.mode == Mode.PREGNANCY ||
                            settings.dueEpochDay != null
                        ) {
                            DividerLine()
                            SettingsRow(
                                "Due date",
                                settings.dueEpochDay?.let {
                                    LocalDate.ofEpochDay(it).format(dateFmt)
                                } ?: "Not set",
                            ) {
                                sheet = null
                                showDueEdit = true
                            }
                        }
                    }
                    ProfileSheet.BODY -> {
                        SheetTitle("Body")
                        BodySheetContent(
                            settings = settings,
                            heightCm = realHeightCm,
                            preWeightKg = realPreWeightKg,
                            latestWeightKg = latestWeight?.weightKg,
                            latestWeightDay = latestWeight?.dateEpochDay,
                            expandedRow = expandedRow,
                            onToggleRow = ::toggleRow,
                            onSaveHeight = { cm ->
                                bodyPrefs.edit()
                                    .putBoolean(KEY_HEIGHT_ENTERED, true).apply()
                                heightEntered = true
                                scope.launch {
                                    runCatching {
                                        repo.saveBodyMeasurements(cm, realPreWeightKg)
                                    }
                                }
                                // Mirror into Settings for screens still reading it.
                                onSettings(settings.copy(heightCm = cm))
                                expandedRow = null
                            },
                            onRemoveHeight = {
                                bodyPrefs.edit()
                                    .putBoolean(KEY_HEIGHT_ENTERED, false).apply()
                                heightEntered = false
                                scope.launch {
                                    runCatching {
                                        repo.saveBodyMeasurements(null, realPreWeightKg)
                                    }
                                }
                                onSettings(settings.copy(heightCm = 165.0))
                                expandedRow = null
                            },
                            onSavePreWeight = { kg ->
                                bodyPrefs.edit()
                                    .putBoolean(KEY_PRE_WEIGHT_ENTERED, true).apply()
                                preWeightEntered = true
                                scope.launch {
                                    runCatching {
                                        repo.saveBodyMeasurements(realHeightCm, kg)
                                    }
                                }
                                onSettings(settings.copy(prePregnancyWeightKg = kg))
                                expandedRow = null
                            },
                            onRemovePreWeight = {
                                bodyPrefs.edit()
                                    .putBoolean(KEY_PRE_WEIGHT_ENTERED, false).apply()
                                preWeightEntered = false
                                scope.launch {
                                    runCatching {
                                        repo.saveBodyMeasurements(realHeightCm, null)
                                    }
                                }
                                onSettings(settings.copy(prePregnancyWeightKg = 60.0))
                                expandedRow = null
                            },
                            onLogCurrentWeight = { kg ->
                                val week = if (settings.mode == Mode.PREGNANCY) {
                                    settings.dueEpochDay?.let {
                                        runCatching {
                                            PregnancyMath.gestationalAge(
                                                LocalDate.ofEpochDay(it),
                                            ).weeks
                                        }.getOrNull()
                                    }
                                } else null
                                scope.launch {
                                    runCatching {
                                        repo.saveWeight(LocalDate.now(), kg, week)
                                    }.onFailure {
                                        message = "That weight couldn't be saved. " +
                                            "Please try again."
                                    }
                                }
                                expandedRow = null
                            },
                        )
                    }
                    ProfileSheet.ANSWERS -> {
                        SheetTitle(stringResource(R.string.profile_personalization))
                        Text(
                            if (personalAnswers.answeredCount > 0)
                                stringResource(R.string.profile_personalization_body) +
                                    " ${personalAnswers.answeredCount} answered so far."
                            else stringResource(R.string.profile_personalization_body),
                            color = secondaryContentColor(),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                        )
                        if (personalAnswers.settled) {
                            Spacer(Modifier.height(12.dp))
                            planSummary(
                                personalAnswers,
                                when (settings.mode) {
                                    Mode.TTC -> "ttc"
                                    Mode.PREGNANCY, Mode.POSTPARTUM, Mode.BABY ->
                                        "pregnancy"
                                    Mode.PERIOD -> "period"
                                },
                            ).take(3).forEach { line ->
                                Text(
                                    "· $line",
                                    color = secondaryContentColor(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = {
                                if (!explorePaused()) {
                                    sheet = null
                                    onOpenQuestions()
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(
                                if (personalAnswers.settled) "Revisit my answers"
                                else "Answer a few questions",
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (personalAnswers.answeredCount > 0 ||
                            personalAnswers.settled
                        ) {
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                onClick = {
                                    if (explorePaused()) return@TextButton
                                    PersonalizationStore.clear(context)
                                    onAnswersErased()
                                    sheet = null
                                    message = "Your answers were erased from this phone."
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(
                                    stringResource(
                                        R.string.profile_personalization_erase,
                                    ),
                                )
                            }
                        }
                    }
                    ProfileSheet.BACKUP -> {
                        SheetTitle("Backup")
                        if (showExportPrompt) {
                            Text(
                                "$recordCount records, all on this one phone. " +
                                    "Keep an encrypted copy somewhere safe, in " +
                                    "case the phone is lost?",
                                color = secondaryContentColor(),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                contentPadding = LeftGridTextButtonPadding,
                                onClick = {
                                    vaultPrefs.edit()
                                        .putLong(
                                            "exportPromptDismissedEpochDay",
                                            todayEpochDay,
                                        )
                                        .apply()
                                    exportPromptDismissedDay = todayEpochDay
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Not now") }
                            Spacer(Modifier.height(8.dp))
                        }
                        SettingsRow("Export my data", "encrypted file") {
                            if (!explorePaused()) {
                                sheet = null
                                exportDialog = true
                            }
                        }
                        DividerLine()
                        Text(
                            "Importing replaces the data currently in " +
                                "Selvane. Export a copy first if you want " +
                                "to keep what's here.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        SettingsRow("Import data") {
                            sheet = null
                            importLauncher.launch(arrayOf("*/*"))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Last encrypted export: " + (
                                lastExportDay?.let {
                                    LocalDate.ofEpochDay(it).format(dateFmt)
                                } ?: "none yet"
                                ),
                            color = secondaryContentColor(),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                        )
                    }
                    ProfileSheet.UNITS -> {
                        SheetTitle("Units")
                        CheckRow(
                            "Metric", value = "kg, cm",
                            checked = settings.unitsMetric,
                        ) {
                            onSettings(settings.copy(unitsMetric = true))
                            sheet = null
                        }
                        DividerLine()
                        CheckRow(
                            "Imperial", value = "lb, ft/in",
                            checked = !settings.unitsMetric,
                        ) {
                            onSettings(settings.copy(unitsMetric = false))
                            sheet = null
                        }
                    }
                }
                // Sheet bottom breathing room; the sheet itself
                // already sits above the navigation bar.
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showPregnancyStart) {
        AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
            onDismissRequest = { showPregnancyStart = false; pickedDueDate = null },
            title = { Text("A new chapter") },
            text = {
                Column {
                    Text(
                        "Selvane won't invent a due date. Tell it your due date, " +
                            "or the first day of your last period, and it will " +
                            "walk from there. Your cycle history stays exactly as it is.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SelvaneChip("Due date", selected = !pregnancyStartByLmp) {
                            pregnancyStartByLmp = false; pickedDueDate = null
                        }
                        SelvaneChip("Last period", selected = pregnancyStartByLmp) {
                            pregnancyStartByLmp = true; pickedDueDate = null
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = {
                            dateTarget = if (pregnancyStartByLmp)
                                ProfileDateTarget.START_LMP else ProfileDateTarget.START_DUE
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(
                            if (pregnancyStartByLmp) "Pick last period date"
                            else "Pick due date"
                        )
                    }
                    pickedDueDate?.let { due ->
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Due around ${due.format(dateFmt)} — an estimate, " +
                                "280 days from your last period. You can change " +
                                "it anytime in Profile.",
                            color = secondaryContentColor(),
                            style = MaterialTheme.typography.bodyMedium.tabular(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val due = pickedDueDate ?: return@TextButton
                        showPregnancyStart = false
                        pickedDueDate = null
                        onSettings(settings.copy(
                            mode = Mode.PREGNANCY, dueEpochDay = due.toEpochDay()))
                    },
                    enabled = pickedDueDate != null,
                ) { Text("Begin pregnancy tracking") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showPregnancyStart = false; pickedDueDate = null
                }) { Text("Not now") }
            },
        )
    }

    if (confirmPregnancyReturn) {
        AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
            onDismissRequest = { confirmPregnancyReturn = false },
            title = { Text("Return to pregnancy mode?") },
            text = {
                Text(
                    "Your saved due date is " +
                        (settings.dueEpochDay?.let {
                            LocalDate.ofEpochDay(it).format(dateFmt)
                        } ?: "not set") +
                        ". Nothing else changes, and nothing is deleted.",
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmPregnancyReturn = false
                    onSettings(settings.copy(mode = Mode.PREGNANCY))
                }) { Text("Return to pregnancy") }
            },
            dismissButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        confirmPregnancyReturn = false
                        showDueEdit = true
                    }) { Text("Change due date") }
                    TextButton(onClick = { confirmPregnancyReturn = false }) {
                        Text("Not now")
                    }
                }
            },
        )
    }

    if (showDueEdit) {
        val currentDue = settings.dueEpochDay?.let { LocalDate.ofEpochDay(it) }
        AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
            onDismissRequest = { showDueEdit = false },
            title = { Text("Due date") },
            text = {
                Column {
                    if (currentDue != null) {
                        Row(Modifier.fillMaxWidth()) {
                            Text("Due date", Modifier.weight(1f).alignByBaseline(),
                                style = MaterialTheme.typography.bodyLarge)
                            Text(currentDue.format(dateFmt), Modifier.alignByBaseline(),
                                style = MaterialTheme.typography.bodyLarge.tabular())
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth()) {
                            Text("Last period", Modifier.weight(1f).alignByBaseline(),
                                style = MaterialTheme.typography.bodyLarge)
                            Text(
                                currentDue.minusDays(PregnancyMath.FULL_TERM_DAYS.toLong())
                                    .format(dateFmt),
                                Modifier.alignByBaseline(),
                                color = secondaryContentColor(),
                                style = MaterialTheme.typography.bodyLarge.tabular(),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        "A due date is an estimate: 280 days from the first day " +
                            "of your last period. Pick either date and Selvane " +
                            "works out the other. Choosing a date saves it.",
                        color = secondaryContentColor(),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { dateTarget = ProfileDateTarget.EDIT_DUE },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Pick due date") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { dateTarget = ProfileDateTarget.EDIT_LMP },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Pick last period date") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDueEdit = false }) { Text("Done") }
            },
        )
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
    if (showEndFlow) {
        EndOfPregnancyDialog(
            suggestedNext = endFlowTarget,
            onDismiss = { showEndFlow = false },
            onComplete = { nextMode, clearDue, rest ->
                showEndFlow = false
                // Pregnancy reminders pause outside pregnancy mode (the
                // scheduler gates on mode + due date) and her choices are
                // kept for if she returns — nothing to clear here.
                if (clearDue) {
                    runCatching {
                        context.getSharedPreferences("selvane_pregnancy", Context.MODE_PRIVATE)
                            .edit().remove("last_seen_week").apply()
                    }
                }
                if (nextMode == Mode.POSTPARTUM || nextMode == Mode.BABY) {
                    // Start counting from today if no birth date yet;
                    // correctable anytime from Home.
                    val record = PostpartumBabyStore.load(context)
                    val todayEpoch = LocalDate.now().toEpochDay()
                    PostpartumBabyStore.save(
                        context,
                        record.copy(
                            postpartum = if (record.postpartum.birthEpochDay == null)
                                record.postpartum.copy(birthEpochDay = todayEpoch)
                            else record.postpartum,
                            baby = if (record.baby.birthEpochDay == null)
                                record.baby.copy(birthEpochDay = todayEpoch)
                            else record.baby,
                        ),
                    )
                }
                // "Just rest" turns every reminder off — daily and
                // all preference types too, not just period/fertile.
                val nextSettings = settings.copy(
                    mode = nextMode,
                    dueEpochDay = if (clearDue) null else settings.dueEpochDay,
                    remindPeriod = if (rest) false else settings.remindPeriod,
                    remindFertile = if (rest) false else settings.remindFertile,
                    remindDaily = if (rest) false else settings.remindDaily,
                )
                onSettings(
                    if (rest) turnAllRemindersOff(context, nextSettings)
                    else nextSettings,
                )
            },
        )
    }

    dateTarget?.let { target ->
        val today = LocalDate.now()
        val initial = when (target) {
            ProfileDateTarget.APPOINTMENT ->
                pregReminders.appointment?.toLocalDate() ?: today
            ProfileDateTarget.EDIT_DUE ->
                settings.dueEpochDay?.let { LocalDate.ofEpochDay(it) } ?: today.plusDays(280)
            ProfileDateTarget.EDIT_LMP ->
                settings.dueEpochDay?.let {
                    LocalDate.ofEpochDay(it).minusDays(PregnancyMath.FULL_TERM_DAYS.toLong())
                } ?: today
            ProfileDateTarget.START_DUE -> pickedDueDate ?: today.plusDays(280)
            ProfileDateTarget.START_LMP -> today
        }
        SelvaneDatePickerDialog(
            title = when (target) {
                ProfileDateTarget.APPOINTMENT -> "Next appointment"
                ProfileDateTarget.EDIT_DUE, ProfileDateTarget.START_DUE -> "Estimated due date"
                ProfileDateTarget.EDIT_LMP, ProfileDateTarget.START_LMP ->
                    "Last period started"
            },
            initial = initial,
            minDate = when (target) {
                ProfileDateTarget.APPOINTMENT -> today
                ProfileDateTarget.EDIT_DUE, ProfileDateTarget.START_DUE ->
                    today.minusDays(28)
                ProfileDateTarget.EDIT_LMP, ProfileDateTarget.START_LMP ->
                    today.minusDays(294)
            },
            maxDate = when (target) {
                ProfileDateTarget.APPOINTMENT -> today.plusDays(400)
                ProfileDateTarget.EDIT_DUE, ProfileDateTarget.START_DUE ->
                    today.plusDays(294)
                ProfileDateTarget.EDIT_LMP, ProfileDateTarget.START_LMP -> today
            },
            supporting = when (target) {
                ProfileDateTarget.APPOINTMENT ->
                    "A reminder arrives the day before at the same time — " +
                        "or two hours before if you set it nearer the day. " +
                        "Under two hours away, no reminder is scheduled."
                ProfileDateTarget.EDIT_DUE, ProfileDateTarget.START_DUE ->
                    "Estimated from a 280-day count. Change it anytime."
                ProfileDateTarget.EDIT_LMP, ProfileDateTarget.START_LMP ->
                    "Your estimated due date is 280 days after this date."
            },
            onDismiss = { dateTarget = null },
            onPick = { picked ->
                dateTarget = null
                when (target) {
                    ProfileDateTarget.APPOINTMENT -> {
                        if (explorePaused()) {
                            // Paused in explore; banner explains.
                        } else if (picked.isBefore(today)) {
                            message = "That date has passed. Pick today or a future date."
                        } else {
                            val existing = pregReminders.appointment
                            ReminderPreferences.setAppointment(
                                context, picked,
                                existing?.hour ?: 9, existing?.minute ?: 0,
                            )
                            pregReminders = ReminderPreferences.read(context)
                        }
                    }
                    ProfileDateTarget.START_DUE, ProfileDateTarget.EDIT_DUE,
                    ProfileDateTarget.START_LMP, ProfileDateTarget.EDIT_LMP -> {
                        val due = if (target == ProfileDateTarget.START_LMP ||
                            target == ProfileDateTarget.EDIT_LMP
                        ) PregnancyMath.dueDateFromLmp(picked) else picked
                        // Same sane window the app keeps a due date in, with
                        // a little room for an overdue arrival.
                        if (due.isBefore(today.minusDays(28)) ||
                            due.isAfter(today.plusDays(294))
                        ) {
                            message = "That date looks out of range. " +
                                "Check it and try again — nothing was changed."
                        } else if (target == ProfileDateTarget.START_DUE ||
                            target == ProfileDateTarget.START_LMP
                        ) {
                            pickedDueDate = due
                        } else {
                            showDueEdit = false
                            onSettings(settings.copy(dueEpochDay = due.toEpochDay()))
                            message = "Due date saved as ${due.format(dateFmt)} — an estimate."
                        }
                    }
                }
            },
        )
    }

    if (nameDialog) {
        var draft by remember { mutableStateOf(settings.userName) }
        AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
            onDismissRequest = { nameDialog = false },
            title = { Text("Your name") },
            text = {
                Column {
                    Text("Used only for greetings on this phone.",
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(draft, { draft = it.take(30) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                        label = { Text("Name") },
                        placeholder = { Text("Add your name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSettings(settings.copy(userName = draft.trim())); nameDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { nameDialog = false }) { Text("Cancel") } },
        )
    }

    if (deleteDialog) {
        var typed by remember { mutableStateOf("") }
        var deleting by remember { mutableStateOf(false) }
        AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
            onDismissRequest = { if (!deleting) deleteDialog = false },
            title = { Text("Delete everything?") },
            text = {
                Column {
                    Text(
                        "This permanently deletes, from this phone: your cycle, " +
                            "symptom and weight logs; letters and their photos, " +
                            "kick sessions, " +
                            "to-dos and habits; saved and liked items; your name, " +
                            "mode, due date, height and weights; your PIN and " +
                            "fingerprint setting; all reminders; and downloaded " +
                            "stories, backgrounds and soundscapes. Selvane returns " +
                            "to first-run with auto-download off, and sample data " +
                            "will not be added back.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Encrypted backups you exported, and photos in your " +
                            "phone's gallery, are not touched. This cannot be undone.",
                        color = secondaryContentColor(),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        typed, { typed = it.take(10) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                        label = { Text("Type DELETE to confirm") },
                        singleLine = true,
                        enabled = !deleting,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleting = true
                        scope.launch {
                            // A half-finished wipe is the worst outcome: run to
                            // completion even if Profile leaves composition.
                            withContext(NonCancellable) {
                                // Complete wipe: all Room tables (incl. body
                                // profile + demo rows), PIN via callback,
                                // settings/reminder_plan/selvane_pregnancy/
                                // vault/selvane_pregnancy_tools/
                                // selvane_profile_body prefs (settings rewritten
                                // first-run, auto-download off, explore off),
                                // downloaded packs + letter photos + caches,
                                // alarms 4101-4107 + posted notifications.
                                val report = repo.wipeAllData(context, pinStore::clearPin)
                                pinSet = false
                                // Invalidate the in-memory content-pack cache too.
                                runCatching { RemotePackStore.clearAllDownloads(context) }
                                // The wipe itself clears selvane_profile_body,
                                // selvane_pregnancy_tools and every reminder
                                // alarm (4101-4107). Only the no-personal-data
                                // privacy marker is (re)set afterwards.
                                context.getSharedPreferences(PRIVACY_PREFS, Context.MODE_PRIVATE)
                                    .edit().putBoolean(KEY_DEMO_SEED_DISABLED, true).apply()
                                lastExportDay = null; exportPromptDismissedDay = null
                                heightEntered = false; preWeightEntered = false
                                pregReminders = ReminderPreferences.read(context)
                                if (report.complete) {
                                    deleteDialog = false
                                    // Wipe ends explore too: AppRoot's
                                    // scope, answers and any open sheet
                                    // must match the wiped pref at once.
                                    onExploreChanged(false)
                                    onAnswersErased()
                                    sheet = null
                                    subScreen = null
                                    // First-run, auto-download off. Demo data
                                    // cannot re-seed: explore mode is off and
                                    // seedIfEmpty seeds nothing without it.
                                    onSettingsRaw(Settings(
                                        onboarded = false,
                                        themeMode = settings.themeMode,
                                        autoDownload = false,
                                    ))
                                } else {
                                    deleting = false
                                    message = "Deleting didn't finish (" +
                                        report.failures.joinToString("; ") +
                                        "). Please try again."
                                }
                            }
                        }
                    },
                    enabled = typed.trim().equals("DELETE", ignoreCase = true) && !deleting,
                ) {
                    Text(
                        if (deleting) "Deleting…" else "Delete everything",
                        // error role: Danger on dark, DangerOnLight on
                        // light (5.42:1 on Ivory; raw Danger is 2.54:1).
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteDialog = false },
                    enabled = !deleting,
                ) { Text("Keep my data") }
            },
        )
    }
    if (pinDialog) {
        PinManageDialog(
            pinSet = pinSet,
            onDismiss = { pinDialog = false },
            onSet = { pin ->
                if (explorePaused()) { pinDialog = false; return@PinManageDialog }
                scope.launch {
                    runCatching { pinStore.setPin(pin) }
                        .onSuccess {
                            pinSet = true; pinDialog = false
                            message = "PIN lock is on."
                        }
                        .onFailure { message = "The PIN couldn't be saved. Please try again." }
                }
            },
            onRemove = { current ->
                if (explorePaused()) { pinDialog = false; return@PinManageDialog }
                scope.launch {
                    if (pinStore.verify(current)) {
                        pinStore.clearPin(); pinSet = false; pinDialog = false
                        // No PIN, no biometric: it only ever sits beside one.
                        if (settings.biometricUnlock) {
                            onSettings(settings.copy(biometricUnlock = false))
                        }
                        message = "PIN lock removed."
                    } else message = "That PIN didn't match."
                }
            },
            onVerify = { current, done ->
                scope.launch { done(pinStore.verify(current)) }
            },
        )
    }

    if (exportDialog) {
        PasswordDialog(
            title = "Export encrypted backup",
            body = "Choose a backup password (at least 8 characters). " +
                "You'll pick where to save the file next. Without this password the backup can't be opened.",
            confirmLabel = "Choose file",
            requireConfirm = true,
            onDismiss = { exportDialog = false },
            onConfirm = { password ->
                exportDialog = false
                pendingExportPassword = password.toCharArray()
                exportLauncher.launch("selvane-backup-${LocalDate.now()}.selvane")
            },
        )
    }

    pendingImportText?.let { text ->
        PasswordDialog(
            title = "Import backup",
            body = "Enter the backup password. Importing replaces the data currently in Selvane.",
            confirmLabel = "Import",
            requireConfirm = false,
            onDismiss = { pendingImportText = null },
            onConfirm = { password ->
                pendingImportText = null
                scope.launch {
                    try {
                        val data = withContext(Dispatchers.Default) {
                            BackupCodec.decode(BackupCrypto.decrypt(text, password.toCharArray()))
                        }
                        // Context writes embedded letter photos back to
                        // app storage and repoints the letters at them.
                        repo.restore(data, context)
                        // A restored record is a real profile, never
                        // explore — tell AppRoot so its scope/UI match
                        // the pref immediately, and close Profile's
                        // sheet/sub-screen over the restored record.
                        ExploreModePrefs.setExplore(context, false)
                        onExploreChanged(false)
                        sheet = null
                        subScreen = null
                        // Body-entered flags and pregnancy reminders ride in
                        // the backup map beside the Settings fields.
                        val restoredHeight = data.bodyProfile?.heightCm != null ||
                            (data.settings[KEY_HEIGHT_ENTERED]?.toBooleanStrictOrNull()
                                ?: data.settings.containsKey("heightCm"))
                        val restoredPreWeight = data.bodyProfile?.prePregnancyWeightKg != null ||
                            (data.settings[KEY_PRE_WEIGHT_ENTERED]?.toBooleanStrictOrNull()
                                ?: data.settings.containsKey("prePregnancyWeightKg"))
                        bodyPrefs.edit()
                            .putBoolean(KEY_HEIGHT_ENTERED, restoredHeight)
                            .putBoolean(KEY_PRE_WEIGHT_ENTERED, restoredPreWeight)
                            .apply()
                        heightEntered = restoredHeight
                        preWeightEntered = restoredPreWeight
                        fun restoredReminder(key: String): Boolean =
                            data.settings[key]?.toBooleanStrictOrNull() ?: false
                        ReminderPreferences.setEnabled(
                            context, ReminderPlan.TYPE_PREG_WEEKLY,
                            restoredReminder(ReminderPreferences.KEY_WEEKLY))
                        ReminderPreferences.setEnabled(
                            context, ReminderPlan.TYPE_PREG_DAILY,
                            restoredReminder(ReminderPreferences.KEY_DAILY))
                        ReminderPreferences.setEnabled(
                            context, ReminderPlan.TYPE_PREG_VITAMIN,
                            restoredReminder(ReminderPreferences.KEY_VITAMIN))
                        ReminderPreferences.setEnabled(
                            context, ReminderPlan.TYPE_APPOINTMENT,
                            restoredReminder(ReminderPreferences.KEY_APPOINTMENT_ENABLED))
                        val restoredApptDay =
                            data.settings[ReminderPreferences.KEY_APPOINTMENT_DAY]
                                ?.toLongOrNull()
                        if (restoredApptDay != null) {
                            ReminderPreferences.setAppointment(
                                context, LocalDate.ofEpochDay(restoredApptDay), 9, 0)
                            // setAppointment enables it; restore her toggle too.
                            ReminderPreferences.setEnabled(
                                context, ReminderPlan.TYPE_APPOINTMENT,
                                restoredReminder(ReminderPreferences.KEY_APPOINTMENT_ENABLED))
                        } else {
                            ReminderPreferences.clearAppointment(context)
                        }
                        pregReminders = ReminderPreferences.read(context)
                        onSettingsRaw(settings.applyBackupMap(data.settings))
                        message = "Backup imported. Welcome back."
                    } catch (e: Exception) {
                        message = "Import failed — wrong password or damaged file."
                    }
                }
            },
        )
    }

    message?.let { msg ->
        AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
            onDismissRequest = { message = null },
            title = { Text(Brand.AppName) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("Got it") } },
        )
    }
}

private enum class ProfileSheet { MODE, CYCLE, BODY, ANSWERS, BACKUP, UNITS }

private enum class ProfileSubScreen { REMINDERS, PRIVACY }

private enum class ProfileDateTarget { START_DUE, START_LMP, EDIT_DUE, EDIT_LMP, APPOINTMENT }

private enum class ProfilePregnancyEnding { ARRIVED, ENDED, EXPLORING }

/**
 * Gentle end-of-pregnancy flow for Profile, mirroring AppRoot's sheet:
 * arrived / ended (loss-sensitive) / just switching views. Nothing is
 * deleted on any path; the due date is cleared only when she says the
 * pregnancy has ended or her baby has arrived, never when exploring.
 */
@Composable
private fun EndOfPregnancyDialog(
    suggestedNext: Mode?,
    onDismiss: () -> Unit,
    onComplete: (nextMode: Mode, clearDue: Boolean, rest: Boolean) -> Unit,
) {
    var step by remember { mutableStateOf(0) }
    var ending by remember { mutableStateOf<ProfilePregnancyEnding?>(null) }
    var next by remember { mutableStateOf(suggestedNext ?: Mode.PERIOD) }
    var rest by remember { mutableStateOf(false) }
    AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
        onDismissRequest = onDismiss,
        title = {
            Text(when (step) {
                0 -> "Before anything changes"
                1 -> when (ending) {
                    ProfilePregnancyEnding.ARRIVED -> "Your baby is here"
                    ProfilePregnancyEnding.ENDED -> "I'm so sorry"
                    else -> "Just looking around"
                }
                else -> "What would feel right now?"
            })
        },
        text = {
            Column {
                when (step) {
                    0 -> {
                        Text(
                            "Whatever has happened, take your time. Nothing you " +
                                "choose here deletes anything — your letters, notes " +
                                "and history stay safely on this phone.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(16.dp))
                        listOf(
                            "My baby has arrived" to ProfilePregnancyEnding.ARRIVED,
                            "My pregnancy has ended" to ProfilePregnancyEnding.ENDED,
                            "I'm just switching views for now" to
                                ProfilePregnancyEnding.EXPLORING,
                        ).forEach { (label, value) ->
                            OutlinedButton(
                                onClick = { ending = value; step = 1 },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text(label) }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                    1 -> {
                        Text(
                            when (ending) {
                                ProfilePregnancyEnding.ARRIVED ->
                                    "Your pregnancy letters and notes are kept as a " +
                                        "keepsake, and the week-by-week countdown will " +
                                        "quietly stop. Rest and recovery come first. " +
                                        "Postpartum mode follows your recovery, and " +
                                        "baby mode keeps feeding, sleep and growth."
                                ProfilePregnancyEnding.ENDED ->
                                    "Thank you for trusting Selvane with this. There " +
                                        "is no right way to feel, and nothing you need " +
                                        "to do here. Your letters and notes stay kept, " +
                                        "privately, for as long as you want them. The " +
                                        "countdown will stop, so nothing here keeps " +
                                        "counting. Please lean on people you trust, " +
                                        "and your clinician, for support and follow-up " +
                                        "care. If you ever have heavy bleeding, fever, " +
                                        "or severe pain, seek care promptly."
                                else ->
                                    "That's fine. Your due date and pregnancy data " +
                                        "stay exactly as they are, and you can come " +
                                        "back to pregnancy mode anytime."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    else -> {
                        Text(
                            "You can change this anytime. Nothing is deleted " +
                                "either way, and pregnancy reminders will pause.",
                            color = secondaryContentColor(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(16.dp))
                        if (ending == ProfilePregnancyEnding.ARRIVED ||
                            ending == ProfilePregnancyEnding.EXPLORING
                        ) {
                            SelvaneChip(
                                "Postpartum recovery",
                                selected = !rest && next == Mode.POSTPARTUM,
                                modifier = Modifier.fillMaxWidth(),
                            ) { next = Mode.POSTPARTUM; rest = false }
                            Spacer(Modifier.height(8.dp))
                            SelvaneChip(
                                "Baby",
                                selected = !rest && next == Mode.BABY,
                                modifier = Modifier.fillMaxWidth(),
                            ) { next = Mode.BABY; rest = false }
                            Spacer(Modifier.height(8.dp))
                        }
                        SelvaneChip(
                            "Track my period",
                            selected = !rest && next == Mode.PERIOD,
                            modifier = Modifier.fillMaxWidth(),
                        ) { next = Mode.PERIOD; rest = false }
                        if (ending != ProfilePregnancyEnding.ARRIVED) {
                            Spacer(Modifier.height(8.dp))
                            SelvaneChip(
                                "Trying to conceive",
                                selected = !rest && next == Mode.TTC,
                                modifier = Modifier.fillMaxWidth(),
                            ) { next = Mode.TTC; rest = false }
                        }
                        Spacer(Modifier.height(8.dp))
                        SelvaneChip(
                            "Just rest",
                            selected = rest,
                            modifier = Modifier.fillMaxWidth(),
                        ) { rest = true }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Just rest means period tracking with reminders off, " +
                                "quiet until you say otherwise.",
                            color = secondaryContentColor(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (step) {
                1 -> TextButton(onClick = { step = 2 }) { Text("Continue") }
                2 -> TextButton(onClick = {
                    onComplete(
                        if (rest) Mode.PERIOD else next,
                        ending != ProfilePregnancyEnding.EXPLORING,
                        rest,
                    )
                }) { Text("Done") }
                else -> Unit
            }
        },
        dismissButton = {
            TextButton(onClick = {
                if (step == 0) onDismiss() else step -= 1
            }) { Text(if (step == 0) "Not now" else "Back") }
        },
    )
}

/**
 * Height, weight before pregnancy, current weight and BMI.
 *
 * Values are stored metric (body_profile via Repository.saveBodyMeasurements,
 * mirrored into Settings for legacy readers, and weight_logs via
 * Repository.saveWeight); imperial is display/input only.
 * BMI is shown only when height was actually entered and a real weight
 * exists — the 165 cm / 60 kg Settings defaults never produce a number.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BodySheetContent(
    settings: Settings,
    heightCm: Double?,
    preWeightKg: Double?,
    latestWeightKg: Double?,
    latestWeightDay: Long?,
    expandedRow: String?,
    onToggleRow: (String) -> Unit,
    onSaveHeight: (Double) -> Unit,
    onRemoveHeight: () -> Unit,
    onSavePreWeight: (Double) -> Unit,
    onRemovePreWeight: () -> Unit,
    onLogCurrentWeight: (Double) -> Unit,
) {
    val metric = settings.unitsMetric
    val heightEntered = heightCm != null
    val preWeightEntered = preWeightKg != null
    fun cleanDecimal(v: String): String {
        val filtered = v.filter { it.isDigit() || it == '.' || it == ',' }
        val firstDot = filtered.indexOfFirst { it == '.' || it == ',' }
        return if (firstDot < 0) filtered.take(6)
        else filtered.substring(0, firstDot + 1) +
            filtered.substring(firstDot + 1).filter { it.isDigit() }.take(2)
    }
    fun weightRangeText(): String =
        if (metric) "between ${WEIGHT_MIN_KG.roundToInt()} and ${WEIGHT_MAX_KG.roundToInt()} kg"
        else "between ${(WEIGHT_MIN_KG * LB_PER_KG).roundToInt()} and " +
            "${(WEIGHT_MAX_KG * LB_PER_KG).roundToInt()} lb"
    fun parseWeightKg(text: String): Double? {
        val entered = parseDecimal(text) ?: return null
        val kg = if (metric) entered else entered / LB_PER_KG
        return kg.takeIf { it in WEIGHT_MIN_KG..WEIGHT_MAX_KG }
    }

    SettingsRow(
        "Height",
        heightCm?.let { formatHeight(it, metric) } ?: "Not set",
    ) { onToggleRow("height") }
    if (expandedRow == "height") {
        var cmDraft by remember(metric, heightEntered) {
            mutableStateOf(if (metric) heightCm?.let { decimalDraft(it) } ?: "" else "")
        }
        var ftDraft by remember(metric, heightEntered) {
            mutableStateOf(
                if (!metric) heightCm?.let {
                    ((it / CM_PER_INCH).roundToInt() / 12).toString()
                } ?: "" else ""
            )
        }
        var inDraft by remember(metric, heightEntered) {
            mutableStateOf(
                if (!metric) heightCm?.let {
                    ((it / CM_PER_INCH).roundToInt() % 12).toString()
                } ?: "" else ""
            )
        }
        var error by remember(metric) { mutableStateOf<String?>(null) }
        Column(Modifier.padding(bottom = 16.dp)) {
            if (metric) {
                OutlinedTextField(
                    cmDraft, { cmDraft = cleanDecimal(it) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                    label = { Text("Height in centimetres") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        ftDraft, { ftDraft = it.filter { c -> c.isDigit() }.take(1) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                        label = { Text("Feet") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    )
                    OutlinedTextField(
                        inDraft, { inDraft = cleanDecimal(it) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                        label = { Text("Inches") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    )
                }
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                    val cm = if (metric) parseDecimal(cmDraft)
                    else {
                        val ft = ftDraft.toIntOrNull()
                        val inches = parseDecimal(inDraft)
                        if (ft == null || inches == null || inches >= 12.0) null
                        else (ft * 12 + inches) * CM_PER_INCH
                    }
                    if (cm == null || cm !in HEIGHT_MIN_CM..HEIGHT_MAX_CM) {
                        error = if (metric)
                            "Enter a height between ${HEIGHT_MIN_CM.roundToInt()} and " +
                                "${HEIGHT_MAX_CM.roundToInt()} cm."
                        else "Enter a height between 3 ft 4 in and 7 ft 3 in, " +
                            "with inches under 12."
                    } else onSaveHeight(cm)
                }) { Text("Save height") }
                if (heightEntered) {
                    TextButton(onClick = onRemoveHeight, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove") }
                }
            }
        }
    }
    DividerLine()
    SettingsRow(
        "Weight before pregnancy",
        preWeightKg?.let { formatWeight(it, metric) } ?: "Not set",
    ) { onToggleRow("preWeight") }
    if (expandedRow == "preWeight") {
        var draft by remember(metric, preWeightEntered) {
            mutableStateOf(
                preWeightKg?.let {
                    decimalDraft(if (metric) it else it * LB_PER_KG)
                } ?: ""
            )
        }
        var error by remember(metric) { mutableStateOf<String?>(null) }
        Column(Modifier.padding(bottom = 16.dp)) {
            Text(
                "Used only for BMI and pregnancy weight reference on this phone.",
                color = secondaryContentColor(),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                draft, { draft = cleanDecimal(it) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                label = { Text(if (metric) "Weight in kilograms" else "Weight in pounds") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                    val kg = parseWeightKg(draft)
                    if (kg == null) error = "Enter a weight ${weightRangeText()}."
                    else onSavePreWeight(kg)
                }) { Text("Save weight") }
                if (preWeightEntered) {
                    TextButton(onClick = onRemovePreWeight, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove") }
                }
            }
        }
    }
    DividerLine()
    SettingsRow(
        "Current weight",
        latestWeightKg?.let { kg ->
            formatWeight(kg, metric) + (latestWeightDay?.let { day ->
                " · " + LocalDate.ofEpochDay(day).format(shortFmt)
            } ?: "")
        } ?: "Not logged",
    ) { onToggleRow("currentWeight") }
    if (expandedRow == "currentWeight") {
        var draft by remember(metric, latestWeightKg) {
            mutableStateOf(
                latestWeightKg?.let {
                    decimalDraft(if (metric) it else it * LB_PER_KG)
                } ?: ""
            )
        }
        var error by remember(metric) { mutableStateOf<String?>(null) }
        Column(Modifier.padding(bottom = 16.dp)) {
            Text(
                "Logged for today. Logging again today replaces today's entry.",
                color = secondaryContentColor(),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                draft, { draft = cleanDecimal(it) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                label = { Text(if (metric) "Weight in kilograms" else "Weight in pounds") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(12.dp))
            Button(modifier = Modifier.heightIn(min = 48.dp), onClick = {
                val kg = parseWeightKg(draft)
                if (kg == null) error = "Enter a weight ${weightRangeText()}."
                else onLogCurrentWeight(kg)
            }) { Text("Log today's weight") }
        }
    }
    DividerLine()
    val bmiWeightKg = latestWeightKg ?: preWeightKg
    val bmi = if (heightCm != null && bmiWeightKg != null) {
        runCatching { BmiMath.bmi(bmiWeightKg, heightCm) }.getOrNull()
    } else null
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .padding(vertical = 8.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = if (bmi != null)
                    "BMI ${String.format(Locale.US, "%.1f", bmi)}"
                else "BMI not shown yet. Add your height and a weight."
            },
    ) {
        Text("BMI", Modifier.weight(1f).alignByBaseline(),
            style = MaterialTheme.typography.bodyLarge)
        if (bmi != null) {
            Text(
                String.format(Locale.US, "%.1f", bmi),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.titleMedium.tabular(),
            )
        } else {
            Text(
                // Short like every other row value; the line below
                // the row already says what to add and why.
                "Not set",
                Modifier.alignByBaseline(),
                color = secondaryContentColor(),
                style = RowTextStyles.value,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Text(
        if (bmi != null)
            "From your height and " +
                (if (latestWeightKg != null) "latest logged weight."
                else "weight before pregnancy.")
        else "Add your height and a weight to see BMI here.",
        color = secondaryContentColor(),
        style = MaterialTheme.typography.bodyMedium,
    )
}

/**
 * The one reminder-time grammar: Earlier / Later steppers under their
 * toggle row, which already shows the time — so no repeated "At …"
 * line here. [label] is only for a time shared by several rows (cycle)
 * or easily confused with another (appointment). Default steps are
 * half an hour, wrapping the day; [clampMinutes] instead stops at its
 * ends (cycle time, hourly 5 AM–10 PM) and disables the dead button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderTimeStepper(
    hour: Int,
    minute: Int,
    label: String? = null,
    stepMinutes: Int = 30,
    clampMinutes: IntRange? = null,
    // onChange stays last for trailing-lambda call sites.
    onChange: (hour: Int, minute: Int) -> Unit,
) {
    val totalMinutes = hour * 60 + minute
    fun shift(deltaMinutes: Int) {
        val shifted = if (clampMinutes != null) {
            (totalMinutes + deltaMinutes).coerceIn(clampMinutes)
        } else {
            ((totalMinutes + deltaMinutes) % 1440 + 1440) % 1440
        }
        onChange(shifted / 60, shifted % 60)
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        if (label != null) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium.tabular(),
                color = secondaryContentColor(),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { shift(-stepMinutes) },
                enabled = clampMinutes == null || totalMinutes > clampMinutes.first,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Earlier") }
            OutlinedButton(
                onClick = { shift(stepMinutes) },
                enabled = clampMinutes == null || totalMinutes < clampMinutes.last,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Later") }
        }
    }
}

@Composable
private fun PasswordDialog(
    title: String, body: String, confirmLabel: String, requireConfirm: Boolean,
    onDismiss: () -> Unit, onConfirm: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(body, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    password, { password = it }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface), label = { Text("Backup password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (requireConfirm) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        confirm, { confirm = it }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface), label = { Text("Repeat password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    password.length < 8 -> error = "Use at least 8 characters."
                    requireConfirm && password != confirm -> error = "Passwords don't match."
                    else -> onConfirm(password)
                }
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun PinManageDialog(
    pinSet: Boolean,
    onDismiss: () -> Unit,
    onSet: (String) -> Unit,
    onRemove: (String) -> Unit,
    onVerify: (String, (Boolean) -> Unit) -> Unit,
) {
    var current by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    fun valid(pin: String) = pin.length in 4..8 && pin.all { it.isDigit() }
    AlertDialog(
            containerColor = palette.ReaderSurface, titleContentColor = palette.OnGround, textContentColor = palette.OnGroundDim,
        onDismissRequest = onDismiss,
        title = { Text(if (pinSet) "Change or remove PIN" else "Set a PIN") },
        text = {
            Column {
                if (pinSet) {
                    OutlinedTextField(
                        current, { current = it.filter { c -> c.isDigit() }.take(8) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                        label = { Text("Current PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    newPin, { newPin = it.filter { c -> c.isDigit() }.take(8) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                    label = { Text("New PIN (4–8 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    confirm, { confirm = it.filter { c -> c.isDigit() }.take(8) }, colors = OutlinedTextFieldDefaults.colors(focusedTextColor = palette.OnGround, unfocusedTextColor = palette.OnGround, focusedBorderColor = palette.GroundAccent, unfocusedBorderColor = palette.OnGroundDim, focusedLabelColor = palette.GroundAccent, unfocusedLabelColor = palette.OnGroundDim, cursorColor = palette.GroundAccent, focusedContainerColor = palette.ReaderSurface, unfocusedContainerColor = palette.ReaderSurface),
                    label = { Text("Repeat new PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    !valid(newPin) -> error = "PIN must be 4–8 digits."
                    newPin != confirm -> error = "PINs don't match."
                    pinSet -> onVerify(current) { ok ->
                        if (ok) onSet(newPin) else error = "Current PIN didn't match."
                    }
                    else -> onSet(newPin)
                }
            }) { Text("Save PIN") }
        },
        dismissButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (pinSet) {
                    TextButton(onClick = {
                        if (valid(current)) onRemove(current) else error = "Enter your current PIN to remove it."
                    }) { Text("Remove PIN") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}


@Composable
private fun DividerLine() {
    Box(Modifier.fillMaxWidth().height(1.dp)
        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)))
}

@Composable
private fun VaultRow(label: String, value: String) {
    // Stacked on purpose: vault values (permission lists) are long and
    // must wrap in full, never ellipsise into a right-edge column.
    Column(
        Modifier.fillMaxWidth().padding(vertical = 8.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label, $value"
            },
    ) {
        Text(
            label, style = MaterialTheme.typography.bodyLarge,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        Text(
            value, color = secondaryContentColor(),
            style = RowTextStyles.value,
        )
    }
}

@Composable
private fun PrivacyToggle(
    label: String,
    explanation: String,
    checked: Boolean,
    enabled: Boolean = true,
    // onChange stays last: call sites use trailing-lambda syntax.
    onChange: (Boolean) -> Unit,
) {
    Column(Modifier.padding(vertical = 4.dp)) {
        SelvaneToggleRow(label, checked, enabled = enabled, onChange = onChange)
        Text(
            explanation, color = secondaryContentColor(),
            style = MaterialTheme.typography.bodyMedium,
        )
        Spacer(Modifier.height(8.dp))
    }
}

/** Quiet group header on Profile / Reminders — sentence case, not an eyebrow. */
@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        Modifier.padding(top = 24.dp, bottom = 4.dp),
        color = secondaryContentColor(),
        style = RowTextStyles.section,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun SheetTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.headlineMedium,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.height(16.dp))
}

/**
 * Slider with its value beside the label, set in the same 15sp row-
 * value style (and under the same 45% cap) as every other row value
 * in Profile — one value size down the whole screen, not a larger
 * serif number competing with the sheet title.
 */
@Composable
private fun SliderBlock(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    // onChange stays last for trailing-lambda call sites.
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val valueMaxWidth = maxWidth * RowValueMaxFraction
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    label, Modifier.weight(1f).alignByBaseline(),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    valueText,
                    Modifier.widthIn(max = valueMaxWidth)
                        .alignByBaseline(),
                    color = secondaryContentColor(),
                    style = RowTextStyles.value,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Slider(value, onChange, valueRange = valueRange, steps = steps)
    }
}

/** Single-choice row (mode / units): label left, quiet value, check right. */
@Composable
private fun CheckRow(
    label: String,
    value: String? = null,
    checked: Boolean,
    // onClick stays last for trailing-lambda call sites.
    onClick: () -> Unit,
) {
    // Check optical centre sits ~5dp above the text baseline (half
    // the x-height), same rule as SettingsRow's chevron.
    val checkBaselineOffset = with(LocalDensity.current) { 5.dp.roundToPx() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val valueMaxWidth = maxWidth * RowValueMaxFraction
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = label +
                    (value?.let { ", $it" } ?: "") +
                    if (checked) ", selected" else ""
                role = Role.RadioButton
                selected = checked
            }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Label and value share the first line's baseline (the
        // SettingsRow rule), so a wrapped label never leaves the
        // value floating at the two-line block's centre.
        Text(
            label, Modifier.weight(1f).alignByBaseline(),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (value != null) {
            Text(
                value,
                // Same 45% cap as SettingsRow (was a fixed 140dp).
                Modifier.widthIn(max = valueMaxWidth).alignByBaseline(),
                color = secondaryContentColor(),
                style = RowTextStyles.value,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        // Fixed check column at the right edge, present or not, so
        // values end on one line down the sheet.
        Box(
            Modifier.size(SelvaneIcons.IconSize)
                .alignBy { it.measuredHeight / 2 + checkBaselineOffset },
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    SelvaneIcons.Check, contentDescription = null,
                    // primary: RoseGold on dark (unchanged), RoseDeep
                    // on light (5.24:1; raw RoseGold is 2.40:1 there).
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(SelvaneIcons.IconSize),
                )
            }
        }
    }
    }
}

/**
 * Collapsible section header for the privacy pane: the whole row is
 * the 56dp toggle, TalkBack hears expanded/collapsed, chevron flips.
 * Same section rhythm as [GroupLabel] (24dp above, 4dp below) so
 * Profile and the privacy pane space their groups identically.
 */
@Composable
private fun PaneSection(title: String, expanded: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .clickable(onClick = onToggle)
            .semantics(mergeDescendants = true) {
                contentDescription = title
                role = Role.Button
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            }
            .padding(top = 24.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        // Fixed chevron box/column, same as SettingsRow; tint through
        // the scheme (IconDim is IvoryDim — 1.54:1 on ivory — while
        // onSurfaceVariant is that same colour on dark and a deep
        // plum, 6.81:1, on light).
        Box(
            Modifier.size(SelvaneIcons.IconSize),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                SelvaneIcons.ChevronDown, contentDescription = null,
                tint = secondaryContentColor(),
                modifier = Modifier.size(SelvaneIcons.IconSize)
                    .graphicsLayer { rotationZ = if (expanded) 180f else 0f },
            )
        }
    }
}

@Composable
private fun PaneText(text: String) {
    Text(
        text,
        Modifier.padding(bottom = 12.dp),
        color = secondaryContentColor(),
        style = MaterialTheme.typography.bodyMedium,
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

/** Plain words for the permissions Selvane holds, for the vault report. */
private fun humanPermission(permission: String): String = when (permission) {
    Manifest.permission.POST_NOTIFICATIONS -> "Notifications"
    Manifest.permission.SCHEDULE_EXACT_ALARM -> "Exact alarms"
    Manifest.permission.RECEIVE_BOOT_COMPLETED -> "Restart reminders after reboot"
    Manifest.permission.USE_BIOMETRIC -> "Fingerprint / face unlock"
    Manifest.permission.INTERNET -> "Internet (downloads only)"
    Manifest.permission.ACCESS_NETWORK_STATE -> "Wi-Fi or mobile data check"
    else -> permission.substringAfterLast('.').lowercase().replace('_', ' ')
}
