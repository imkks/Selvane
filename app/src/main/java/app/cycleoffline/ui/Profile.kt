package app.cycleoffline.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.cycleoffline.R
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    "darkTheme" to darkTheme.toString(),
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
    darkTheme = m["darkTheme"]?.toBooleanStrictOrNull() ?: darkTheme,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    repo: Repository,
    pinStore: PinStore,
    settings: Settings,
    personalAnswers: PersonalAnswers = PersonalAnswers(),
    onOpenQuestions: () -> Unit = {},
    onAnswersErased: () -> Unit = {},
    // Last, so trailing-lambda call sites keep binding here.
    onSettings: (Settings) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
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
        if (bodyProfile == null && (legacyHeightCm != null || legacyPreWeightKg != null)) {
            runCatching { repo.saveBodyMeasurements(legacyHeightCm, legacyPreWeightKg) }
        }
    }
    val realHeightCm = bodyProfile?.heightCm ?: legacyHeightCm
    val realPreWeightKg = bodyProfile?.prePregnancyWeightKg ?: legacyPreWeightKg

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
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
    var nameDialog by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }
    fun toggleRow(row: String) { expandedRow = if (expandedRow == row) null else row }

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

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, ::requestMode, {})
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.profile_title),
                style = MaterialTheme.typography.headlineLarge,
            )
            Spacer(Modifier.height(20.dp))
            // Identity card
            Card(
                Modifier.fillMaxWidth().clickable { nameDialog = true },
                shape = Radius.Card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Box(
                    Modifier.background(MaterialTheme.colorScheme.surface)
                ) {
                    Column(Modifier.padding(Space.Card)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AvatarDisc(settings.userName, size = 64)
                            Spacer(Modifier.size(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    settings.userName.ifBlank { "Your name" },
                                    style = MaterialTheme.typography.headlineMedium,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(modeLongLabel(settings.mode),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                            }
                                                    }
                        Spacer(Modifier.height(20.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(SelvaneIcons.Lock, contentDescription = null,
                                tint = Brand.RoseGold, modifier = Modifier.size(SelvaneIcons.IconSize))
                            Text(
                                when {
                                    !vaultLoaded -> "Your record, on this phone"
                                    recordCount == 0 -> "Your record begins here"
                                    recordCount == 1 -> "1 record · kept on this phone"
                                    else -> "$recordCount records · kept on this phone"
                                },
                                color = Brand.Apricot,
                                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Tap to edit your name — it never leaves this phone.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            // Cycle & preferences
            PlumCard {
                Text(stringResource(R.string.profile_cycle_preferences),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                SettingsRow("Tracking mode", modePillLabel(settings.mode)) { toggleRow("mode") }
                if (expandedRow == "mode") {
                    Column(Modifier.padding(bottom = 16.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Mode.values().forEach { m ->
                                SelvaneChip(modePillLabel(m), selected = settings.mode == m) {
                                    requestMode(m)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Switching mode never deletes your logs, letters or history. " +
                                "Leaving pregnancy asks gently first, and entering it " +
                                "asks for a due date or last period.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (settings.mode == Mode.PREGNANCY) {
                            DividerLine()
                            SettingsRow(
                                "Due date",
                                settings.dueEpochDay?.let {
                                    LocalDate.ofEpochDay(it).format(dateFmt)
                                } ?: "Not set",
                            ) { showDueEdit = true }
                            Text(
                                "An estimate, worked out as 280 days from the first " +
                                    "day of your last period. Change it whenever your " +
                                    "dates change.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                DividerLine()
                SettingsRow("Cycle length", "${settings.cycleLength} days") { toggleRow("cycle") }
                if (expandedRow == "cycle") {
                    Slider(settings.cycleLength.coerceIn(21, 40).toFloat(),
                        { onSettings(settings.copy(cycleLength = it.toInt())) },
                        valueRange = 21f..40f, steps = 18)
                    Row(verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 12.dp)) {
                        Switch(settings.smartCalculate, { onSettings(settings.copy(smartCalculate = it)) })
                        Spacer(Modifier.size(12.dp))
                        Text("Smart-calculate from my history (ignores irregular cycles)",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
                DividerLine()
                SettingsRow("Period length", "${settings.periodLength} days") { toggleRow("period") }
                if (expandedRow == "period") {
                    Slider(settings.periodLength.coerceIn(2, 10).toFloat(),
                        { onSettings(settings.copy(periodLength = it.toInt())) },
                        valueRange = 2f..10f, steps = 7)
                }
                DividerLine()
                SettingsRow("Luteal phase", "${settings.lutealLength} days") { toggleRow("luteal") }
                if (expandedRow == "luteal") {
                    Slider(settings.lutealLength.coerceIn(9, 18).toFloat(),
                        { onSettings(settings.copy(lutealLength = it.toInt())) },
                        valueRange = 9f..18f, steps = 8)
                }
                DividerLine()
                val anyReminder = settings.remindPeriod || settings.remindFertile || settings.remindDaily ||
                    pregReminders.affirmationEnabled || pregReminders.habitEnabled ||
                    pregReminders.eveningEnabled ||
                    (settings.mode == Mode.PREGNANCY &&
                        (pregReminders.weeklyEnabled || pregReminders.dailyEnabled ||
                            pregReminders.vitaminEnabled ||
                            (pregReminders.appointmentEnabled &&
                                pregReminders.appointment != null)))
                val anyCycleReminder = settings.remindPeriod ||
                    settings.remindFertile || settings.remindDaily
                SettingsRow(
                    "Reminders",
                    when {
                        anyCycleReminder -> "On · ${"%d:00 %s".format(
                            if (settings.reminderHour % 12 == 0) 12 else settings.reminderHour % 12,
                            if (settings.reminderHour < 12) "AM" else "PM")}"
                        anyReminder -> "On"
                        else -> "Off"
                    },
                ) { toggleRow("reminders") }
                if (expandedRow == "reminders") {
                    Column(Modifier.padding(bottom = 16.dp)) {
                        Text(
                            if (settings.discreetMode)
                                "Wording is discreet: reminders say only \u201CA quiet note from Selvane.\u201D"
                            else "Reminders name what they're about. Discreet wording is under Discretion, below.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        ReminderToggle("Period in two days", settings.remindPeriod) {
                            onSettings(settings.copy(remindPeriod = it))
                        }
                        ReminderToggle("Fertile window starts", settings.remindFertile) {
                            onSettings(settings.copy(remindFertile = it))
                        }
                        ReminderToggle(
                            stringResource(R.string.reminder_daily_log),
                            settings.remindDaily,
                        ) {
                            onSettings(settings.copy(remindDaily = it))
                        }
                        Spacer(Modifier.height(16.dp))
                        DividerLine()
                        Spacer(Modifier.height(16.dp))
                        Text(stringResource(R.string.profile_pregnancy_reminders),
                            style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (settings.mode == Mode.PREGNANCY)
                                "On this phone only. Weekly milestone starts on; the rest are yours to choose."
                            else "Available in pregnancy mode — switch mode above " +
                                "whenever that chapter begins. Nothing is deleted by switching.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                        val pregRemindersEnabled = settings.mode == Mode.PREGNANCY
                        ReminderToggle(
                            "Weekly milestone", pregReminders.weeklyEnabled,
                            enabled = pregRemindersEnabled,
                            explanation = "A note when a new week begins, at " +
                                formatReminderTime(pregReminders.weeklyHour, pregReminders.weeklyMinute) + ".",
                        ) {
                            setPregReminder(ReminderPlan.TYPE_PREG_WEEKLY, it)
                        }
                        ReminderToggle(
                            "Daily pregnancy note", pregReminders.dailyEnabled,
                            enabled = pregRemindersEnabled,
                            explanation = "One short note for the day at " +
                                formatReminderTime(pregReminders.dailyHour, pregReminders.dailyMinute) + ", nothing more.",
                        ) {
                            setPregReminder(ReminderPlan.TYPE_PREG_DAILY, it)
                        }
                        ReminderToggle(
                            "Vitamin reminder", pregReminders.vitaminEnabled,
                            enabled = pregRemindersEnabled,
                            explanation = "A daily nudge at " +
                                formatReminderTime(pregReminders.vitaminHour, pregReminders.vitaminMinute) + ".",
                        ) {
                            setPregReminder(ReminderPlan.TYPE_PREG_VITAMIN, it)
                        }
                        ReminderToggle(
                            "Appointment reminder", pregReminders.appointmentEnabled,
                            enabled = pregRemindersEnabled,
                            explanation = "The day before an appointment you set, at the same time.",
                        ) {
                            setPregReminder(ReminderPlan.TYPE_APPOINTMENT, it)
                        }
                        if (pregRemindersEnabled && pregReminders.appointmentEnabled) {
                            SettingsRow(
                                "Next appointment",
                                pregReminders.appointment?.let { appt ->
                                    appt.toLocalDate().format(dateFmt) + " · " +
                                        "%d:%02d %s".format(
                                            if (appt.hour % 12 == 0) 12 else appt.hour % 12,
                                            appt.minute,
                                            if (appt.hour < 12) "AM" else "PM")
                                } ?: "Not set",
                            ) { dateTarget = ProfileDateTarget.APPOINTMENT }
                            if (pregReminders.appointment != null) {
                                TextButton(onClick = {
                                    ReminderPreferences.clearAppointment(context)
                                    pregReminders = ReminderPreferences.read(context)
                                }) { Text("Clear appointment date") }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        DividerLine()
                        Spacer(Modifier.height(16.dp))
                        Text(
                            stringResource(R.string.profile_wellbeing_reminders),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "For every mode. Discreet wording applies here too.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        ReminderToggle(
                            stringResource(R.string.reminder_affirmation),
                            pregReminders.affirmationEnabled,
                            explanation = "One kind sentence at " +
                                formatReminderTime(
                                    pregReminders.affirmationHour,
                                    pregReminders.affirmationMinute,
                                ) + ".",
                        ) { setPregReminder(ReminderPlan.TYPE_AFFIRMATION, it) }
                        if (pregReminders.affirmationEnabled) {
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
                        ReminderToggle(
                            stringResource(R.string.reminder_habit),
                            pregReminders.habitEnabled,
                            explanation = "A gentle nudge at " +
                                formatReminderTime(
                                    pregReminders.habitHour, pregReminders.habitMinute,
                                ) + ", for one small ritual.",
                        ) { setPregReminder(ReminderPlan.TYPE_HABIT, it) }
                        if (pregReminders.habitEnabled) {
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    habitLabelDraft,
                                    { habitLabelDraft = it.take(60) },
                                    label = { Text("Habit name (optional)") },
                                    singleLine = true,
                                    shape = Radius.Control,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = {
                                        ReminderPreferences.setHabitLabel(
                                            context, habitLabelDraft,
                                        )
                                        pregReminders =
                                            ReminderPreferences.read(context)
                                        message = "Habit name saved, only on this phone."
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) { Text("Save") }
                            }
                            Text(
                                "Shown in the reminder itself, never on the " +
                                    "lock screen and never in discreet mode.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        ReminderToggle(
                            stringResource(R.string.reminder_evening),
                            pregReminders.eveningEnabled,
                            explanation = "Sixty quiet seconds to close the day, at " +
                                formatReminderTime(
                                    pregReminders.eveningHour,
                                    pregReminders.eveningMinute,
                                ) + ".",
                        ) { setPregReminder(ReminderPlan.TYPE_EVENING, it) }
                        if (pregReminders.eveningEnabled) {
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
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Period, fertile and daily log reminder time: " +
                                "%02d:00".format(settings.reminderHour) +
                                ". Pregnancy reminders use the times above.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Slider(settings.reminderHour.coerceIn(5, 22).toFloat(),
                            { onSettings(settings.copy(reminderHour = it.toInt())) },
                            valueRange = 5f..22f, steps = 16)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    message = "Notifications are allowed on this Android version."
                                }
                            }) { Text("Allow notifications") }
                            if (!ReminderScheduler.canScheduleExact(context)) {
                                OutlinedButton(onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        context.startActivity(
                                            Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                                .setData(Uri.parse("package:${context.packageName}"))
                                        )
                                    }
                                }) { Text("Allow exact alarms") }
                            }
                        }
                        if (!ReminderScheduler.canScheduleExact(context)) {
                            Spacer(Modifier.height(8.dp))
                            Text("Exact alarms aren't granted yet, so reminders may arrive a little late.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                DividerLine()
                SettingsRow("Units", if (settings.unitsMetric) "kg, cm" else "lb, ft/in") {
                    onSettings(settings.copy(unitsMetric = !settings.unitsMetric))
                }
                DividerLine()
                SettingsRow("Dark theme", trailing = {
                    Switch(settings.darkTheme, { onSettings(settings.copy(darkTheme = it)) })
                })
            }
            Spacer(Modifier.height(20.dp))
            // Your body: real inputs only — BMI is never shown from defaults.
            val latestWeight = weightLogs.orEmpty().maxByOrNull { it.dateEpochDay }
            BodyCard(
                settings = settings,
                heightCm = realHeightCm,
                preWeightKg = realPreWeightKg,
                latestWeightKg = latestWeight?.weightKg,
                latestWeightDay = latestWeight?.dateEpochDay,
                expandedRow = expandedRow,
                onToggleRow = ::toggleRow,
                onUnitsMetric = { onSettings(settings.copy(unitsMetric = it)) },
                onSaveHeight = { cm ->
                    bodyPrefs.edit().putBoolean(KEY_HEIGHT_ENTERED, true).apply()
                    heightEntered = true
                    scope.launch {
                        runCatching { repo.saveBodyMeasurements(cm, realPreWeightKg) }
                    }
                    // Mirror into Settings for screens still reading it.
                    onSettings(settings.copy(heightCm = cm))
                    expandedRow = null
                },
                onRemoveHeight = {
                    bodyPrefs.edit().putBoolean(KEY_HEIGHT_ENTERED, false).apply()
                    heightEntered = false
                    scope.launch {
                        runCatching { repo.saveBodyMeasurements(null, realPreWeightKg) }
                    }
                    onSettings(settings.copy(heightCm = 165.0))
                    expandedRow = null
                },
                onSavePreWeight = { kg ->
                    bodyPrefs.edit().putBoolean(KEY_PRE_WEIGHT_ENTERED, true).apply()
                    preWeightEntered = true
                    scope.launch {
                        runCatching { repo.saveBodyMeasurements(realHeightCm, kg) }
                    }
                    onSettings(settings.copy(prePregnancyWeightKg = kg))
                    expandedRow = null
                },
                onRemovePreWeight = {
                    bodyPrefs.edit().putBoolean(KEY_PRE_WEIGHT_ENTERED, false).apply()
                    preWeightEntered = false
                    scope.launch {
                        runCatching { repo.saveBodyMeasurements(realHeightCm, null) }
                    }
                    onSettings(settings.copy(prePregnancyWeightKg = 60.0))
                    expandedRow = null
                },
                onLogCurrentWeight = { kg ->
                    val week = if (settings.mode == Mode.PREGNANCY) {
                        settings.dueEpochDay?.let {
                            runCatching {
                                PregnancyMath.gestationalAge(LocalDate.ofEpochDay(it)).weeks
                            }.getOrNull()
                        }
                    } else null
                    scope.launch {
                        runCatching { repo.saveWeight(LocalDate.now(), kg, week) }
                            .onFailure { message = "That weight couldn't be saved. Please try again." }
                    }
                    expandedRow = null
                },
            )
            Spacer(Modifier.height(20.dp))
            // Personalization (Wave F): revisit or erase her answers.
            // Answers are encrypted at rest on this phone; the database
            // itself is not yet encrypted (see ENCRYPTION-DECISION.md).
            PlumCard {
                Text(
                    stringResource(R.string.profile_personalization),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (personalAnswers.answeredCount > 0)
                        stringResource(R.string.profile_personalization_body) +
                            " ${personalAnswers.answeredCount} answered so far."
                    else stringResource(R.string.profile_personalization_body),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                )
                if (personalAnswers.settled) {
                    Spacer(Modifier.height(12.dp))
                    planSummary(
                        personalAnswers,
                        when (settings.mode) {
                            Mode.TTC -> "ttc"
                            Mode.PREGNANCY, Mode.POSTPARTUM, Mode.BABY -> "pregnancy"
                            Mode.PERIOD -> "period"
                        },
                    ).take(3).forEach { line ->
                        Text(
                            "· $line",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = onOpenQuestions,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            if (personalAnswers.settled) "Revisit my answers"
                            else "Answer a few questions",
                        )
                    }
                    if (personalAnswers.answeredCount > 0 || personalAnswers.settled) {
                        TextButton(
                            onClick = {
                                PersonalizationStore.clear(context)
                                onAnswersErased()
                                message = "Your answers were erased from this phone."
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.profile_personalization_erase))
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            // Privacy centre
            Card(
                Modifier.fillMaxWidth()
                    .border(1.dp, Brand.RoseGold.copy(alpha = 0.35f), Radius.Card),
                shape = Radius.Card,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            ) {
                Column(Modifier.padding(Space.Card)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                        stringResource(R.string.privacy_centre_title),
                        style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.weight(1f))
                        Icon(SelvaneIcons.Lock, contentDescription = null,
                            tint = Brand.RoseGold, modifier = Modifier.size(SelvaneIcons.IconSize))
                    }
                    Spacer(Modifier.height(8.dp))
                    // Monthly vault report: proof, not slogan — every number
                    // below is counted from her record or read from Android
                    // itself, and she can verify the permissions in Settings.
                    val monthName = LocalDate.now().month
                        .getDisplayName(TextStyle.FULL, Locale.getDefault())
                    Text("$monthName, on this phone",
                        color = Brand.Apricot, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(12.dp))
                    val dbBytes = remember {
                        runCatching { context.getDatabasePath("cycle-offline.db").length() }
                            .getOrDefault(0L)
                    }
                    val heldPermissions = remember {
                        runCatching {
                            @Suppress("DEPRECATION")
                            context.packageManager
                                .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
                                .requestedPermissions?.toList().orEmpty()
                        }.getOrDefault(emptyList())
                    }
                    val hasInternet = Manifest.permission.INTERNET in heldPermissions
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
                    VaultRow(
                        "Sent anywhere",
                        if (hasInternet) "0 bytes of your data — downloads only bring content in, nothing of yours goes out"
                        else "0 bytes — Selvane has no internet permission",
                    )
                    val cdnCachedBytes = remember {
                        runCatching { app.cycleoffline.data.RemotePackStore.cachedBytes(context) }
                            .getOrDefault(0L)
                    }
                    if (cdnCachedBytes > 0L) {
                        VaultRow(
                            "Downloaded media cache",
                            formatBytes(cdnCachedBytes),
                        )
                    }
                    VaultRow(
                        "Last encrypted export",
                        lastExportDay?.let { LocalDate.ofEpochDay(it).format(dateFmt) }
                            ?: "None yet",
                    )
                    VaultRow(
                        "Permissions held",
                        heldPermissions.map { humanPermission(it) }
                            .ifEmpty { listOf("None") }.joinToString(" · "),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Predictions are estimates, not medical advice or contraception.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(20.dp))
            // Discretion: privacy she can feel, each toggle explained honestly.
            PlumCard {
                Text(stringResource(R.string.profile_discretion),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                PrivacyToggle(
                    label = "Discreet notifications",
                    explanation = "Reminders say only \u201CA quiet note from Selvane\u201D — " +
                        "nothing about periods or fertile days, even on the lock screen.",
                    checked = settings.discreetMode,
                ) { onSettings(settings.copy(discreetMode = it)) }
                DividerLine()
                PrivacyToggle(
                    label = "Hide from recent apps",
                    explanation = "Selvane won't appear in recent apps, and screenshots " +
                        "are blocked while this is on. Open it again from its icon.",
                    checked = settings.hideFromRecents,
                ) { onSettings(settings.copy(hideFromRecents = it)) }
                DividerLine()
                PrivacyToggle(
                    label = "Auto-download content",
                    explanation = "New stories, backgrounds and soundscapes download " +
                        "automatically (big files on Wi-Fi only). Nothing of yours is " +
                        "ever sent — downloads only bring content in.",
                    checked = settings.autoDownload,
                ) { onSettings(settings.copy(autoDownload = it)) }
                DividerLine()
                val biometricAvailable = remember { biometricReady(context) }
                PrivacyToggle(
                    label = "Fingerprint or face",
                    explanation = when {
                        !pinSet -> "Set a PIN below first — fingerprint or face sits " +
                            "beside it, never instead of it."
                        !biometricAvailable -> "This phone has no fingerprint or face " +
                            "set up, so your PIN does the job."
                        else -> "Fingerprint or face opens Selvane. " +
                            "Your PIN always works too."
                    },
                    checked = settings.biometricUnlock && pinSet && biometricAvailable,
                    enabled = pinSet && biometricAvailable,
                ) { onSettings(settings.copy(biometricUnlock = it)) }
            }
            if (showExportPrompt) {
                Spacer(Modifier.height(20.dp))
                Card(
                    Modifier.fillMaxWidth(),
                    shape = Radius.Card,
                    colors = CardDefaults.cardColors(containerColor = Brand.PlumDeep),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                ) {
                    Column(Modifier.padding(Space.Card)) {
                        Text("Your garden is growing",
                            style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "$recordCount records, all on this one phone. " +
                                "Keep an encrypted copy somewhere safe, in case the phone is lost?",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = { exportDialog = true }) { Text("Export a copy") }
                            TextButton(onClick = {
                                vaultPrefs.edit()
                                    .putLong("exportPromptDismissedEpochDay", todayEpochDay)
                                    .apply()
                                exportPromptDismissedDay = todayEpochDay
                            }) { Text("Not now") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            // Data actions
            PlumCard {
                SettingsRow("Export my data", onClick = { exportDialog = true }, trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("encrypted file", color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                        Icon(SelvaneIcons.ArrowForward, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(SelvaneIcons.IconSize))
                    }
                })
                DividerLine()
                SettingsRow("Import data") { importLauncher.launch(arrayOf("*/*")) }
                DividerLine()
                SettingsRow("PIN lock", trailing = {
                    Switch(checked = pinSet, onCheckedChange = { pinDialog = true })
                })
                DividerLine()
                SettingsRow("Delete everything", labelColor = Brand.Danger,
                    onClick = { deleteDialog = true }, trailing = {
                        Icon(SelvaneIcons.Delete, contentDescription = "Delete everything",
                            tint = Brand.Danger, modifier = Modifier.size(SelvaneIcons.IconSize))
                    })
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "${Brand.AppName} ${app.cycleoffline.BuildConfig.VERSION_NAME} — ${Brand.Tagline}",
                Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(28.dp))
        }
    }

    if (showPregnancyStart) {
        AlertDialog(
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                Row {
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyLarge.tabular(),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        "A due date is an estimate: 280 days from the first day " +
                            "of your last period. Pick either date and Selvane " +
                            "works out the other. Choosing a date saves it.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                onSettings(settings.copy(
                    mode = nextMode,
                    dueEpochDay = if (clearDue) null else settings.dueEpochDay,
                    remindPeriod = if (rest) false else settings.remindPeriod,
                    remindFertile = if (rest) false else settings.remindFertile,
                ))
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
                    "A reminder arrives the day before, at the same time."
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
                        if (picked.isBefore(today)) {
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
            onDismissRequest = { nameDialog = false },
            title = { Text("Your name") },
            text = {
                Column {
                    Text("Used only for greetings on this phone.",
                        style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(draft, { draft = it.take(30) },
                        label = { Text("Name") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        typed, { typed = it.take(10) },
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
                                    // First-run, auto-download off. Demo data
                                    // cannot re-seed: explore mode is off and
                                    // seedIfEmpty seeds nothing without it.
                                    onSettings(Settings(
                                        onboarded = false,
                                        darkTheme = settings.darkTheme,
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
                        color = Brand.Danger,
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
                        // A restored record is a real profile, never explore.
                        ExploreModePrefs.setExplore(context, false)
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
                        onSettings(settings.applyBackupMap(data.settings))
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
            onDismissRequest = { message = null },
            title = { Text(Brand.AppName) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("Got it") } },
        )
    }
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun BodyCard(
    settings: Settings,
    heightCm: Double?,
    preWeightKg: Double?,
    latestWeightKg: Double?,
    latestWeightDay: Long?,
    expandedRow: String?,
    onToggleRow: (String) -> Unit,
    onUnitsMetric: (Boolean) -> Unit,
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

    PlumCard {
        Text("Your body",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelvaneChip("Metric", selected = metric) { onUnitsMetric(true) }
            SelvaneChip("Imperial", selected = !metric) { onUnitsMetric(false) }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (metric) "Centimetres and kilograms." else "Feet, inches and pounds.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        DividerLine()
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
                        cmDraft, { cmDraft = cleanDecimal(it) },
                        label = { Text("Height in centimetres") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            ftDraft, { ftDraft = it.filter { c -> c.isDigit() }.take(1) },
                            label = { Text("Feet") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        )
                        OutlinedTextField(
                            inDraft, { inDraft = cleanDecimal(it) },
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    draft, { draft = cleanDecimal(it) },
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    draft, { draft = cleanDecimal(it) },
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
            Modifier.fillMaxWidth().padding(vertical = 12.dp)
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
                    "Add height and a weight",
                    Modifier.alignByBaseline(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Text(
            if (bmi != null)
                "From your height and " +
                    (if (latestWeightKg != null) "latest logged weight. "
                    else "weight before pregnancy. ") +
                    "For reference only, not medical advice."
            else "Selvane won't guess this from sample numbers. " +
                "Add your height and a weight above and it will appear here.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Half-hour stepper for a wellbeing reminder time (48dp targets). */
@Composable
private fun ReminderTimeStepper(
    hour: Int,
    minute: Int,
    onChange: (hour: Int, minute: Int) -> Unit,
) {
    fun shift(deltaMinutes: Int) {
        val total = ((hour * 60 + minute + deltaMinutes) % 1440 + 1440) % 1440
        onChange(total / 60, total % 60)
    }
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "At ${formatReminderTime(hour, minute)}",
            style = MaterialTheme.typography.bodyMedium.tabular(),
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = { shift(-30) },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Earlier") }
        OutlinedButton(
            onClick = { shift(30) },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Later") }
    }
}

@Composable
private fun ReminderToggle(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    explanation: String? = null,
    // onChange stays last: call sites use trailing-lambda syntax.
    onChange: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
            Spacer(Modifier.size(12.dp))
            Text(
                label,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        if (explanation != null) {
            Text(
                explanation,
                Modifier.padding(start = 64.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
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
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(body, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    password, { password = it }, label = { Text("Backup password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (requireConfirm) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        confirm, { confirm = it }, label = { Text("Repeat password") },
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
        onDismissRequest = onDismiss,
        title = { Text(if (pinSet) "Change or remove PIN" else "Set a PIN") },
        text = {
            Column {
                if (pinSet) {
                    OutlinedTextField(
                        current, { current = it.filter { c -> c.isDigit() }.take(8) },
                        label = { Text("Current PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(
                    newPin, { newPin = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("New PIN (4–8 digits)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    confirm, { confirm = it.filter { c -> c.isDigit() }.take(8) },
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
            Row {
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
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(SelvaneIcons.CheckCircle, contentDescription = null,
            tint = Brand.RoseGold, modifier = Modifier.size(SelvaneIcons.IconSize))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PrivacyToggle(
    label: String,
    explanation: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Column(Modifier.padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
        }
        Spacer(Modifier.height(4.dp))
        Text(explanation, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium)
    }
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
