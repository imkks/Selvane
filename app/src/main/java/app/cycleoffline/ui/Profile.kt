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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cycleoffline.biometricReady
import app.cycleoffline.data.BackupCodec
import app.cycleoffline.data.BackupCrypto
import app.cycleoffline.data.PinStore
import app.cycleoffline.data.Repository
import app.cycleoffline.health.PregnancyMath
import app.cycleoffline.reminders.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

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
    heightCm = m["heightCm"]?.toDoubleOrNull() ?: heightCm,
    prePregnancyWeightKg = m["prePregnancyWeightKg"]?.toDoubleOrNull() ?: prePregnancyWeightKg,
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

@Composable
fun ProfileScreen(
    repo: Repository,
    pinStore: PinStore,
    settings: Settings,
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
                        BackupCrypto.encrypt(BackupCodec.encode(repo.snapshot(settings.toBackupMap())), password)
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

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        item {
            Spacer(Modifier.height(20.dp))
            SelvaneHeader(settings, onSettingsMode(settings, onSettings), {})
            Spacer(Modifier.height(24.dp))
            Text("Profile", style = MaterialTheme.typography.headlineLarge)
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
                Text("Cycle & preferences",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                SettingsRow("Tracking mode", modePillLabel(settings.mode)) { toggleRow("mode") }
                if (expandedRow == "mode") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 16.dp)) {
                        Mode.values().forEach { m ->
                            FilterChip(selected = settings.mode == m,
                                onClick = { onSettings(settings.copy(mode = m)) },
                                label = { Text(m.label) })
                        }
                    }
                    if (settings.mode == Mode.PREGNANCY) {
                        Text("Due date: ${settings.dueEpochDay?.let { LocalDate.ofEpochDay(it).format(dateFmt) } ?: "sample (24w3d)"}",
                            style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(vertical = 12.dp)) {
                            OutlinedButton(onClick = {
                                onSettings(settings.copy(dueEpochDay =
                                    PregnancyMath.dueDateFromWeeksPregnant(12, 0).toEpochDay()))
                            }) { Text("Set 12 weeks") }
                            OutlinedButton(onClick = {
                                onSettings(settings.copy(dueEpochDay =
                                    PregnancyMath.dueDateFromWeeksPregnant(30, 0).toEpochDay()))
                            }) { Text("Set 30 weeks") }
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
                val anyReminder = settings.remindPeriod || settings.remindFertile || settings.remindDaily
                SettingsRow(
                    "Reminders",
                    if (anyReminder) "On · ${"%d:00 %s".format(
                        if (settings.reminderHour % 12 == 0) 12 else settings.reminderHour % 12,
                        if (settings.reminderHour < 12) "AM" else "PM")}" else "Off",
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
                        ReminderToggle("Daily note", settings.remindDaily) {
                            onSettings(settings.copy(remindDaily = it))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Reminder time: ${"%02d:00".format(settings.reminderHour)}")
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
                SettingsRow("Units", if (settings.unitsMetric) "kg, cm" else "lb, in") {
                    onSettings(settings.copy(unitsMetric = !settings.unitsMetric))
                }
                DividerLine()
                SettingsRow("Dark theme", trailing = {
                    Switch(settings.darkTheme, { onSettings(settings.copy(darkTheme = it)) })
                })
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
                        Text("Privacy centre", style = MaterialTheme.typography.headlineMedium,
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
                Text("Discretion",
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
        AlertDialog(
            onDismissRequest = { deleteDialog = false },
            title = { Text("Delete everything?") },
            text = {
                Text("This permanently deletes all logs, letters, habits and saved items on this phone, " +
                    "and returns Selvane to first-run. Encrypted backups you exported are not touched. " +
                    "This cannot be undone.")
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteDialog = false
                    scope.launch {
                        runCatching {
                            repo.deleteAllData()
                            pinStore.clearPin(); pinSet = false
                            vaultPrefs.edit().clear().apply()
                            lastExportDay = null; exportPromptDismissedDay = null
                            onSettings(Settings(onboarded = false, darkTheme = settings.darkTheme))
                        }.onSuccess {
                            message = "Everything was deleted from this phone."
                        }.onFailure {
                            message = "Deleting didn't finish. Please try again."
                        }
                    }
                }) { Text("Delete everything", color = Brand.RoseGold) }
            },
            dismissButton = { TextButton(onClick = { deleteDialog = false }) { Text("Keep my data") } },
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
                        repo.restore(data)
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

@Composable
private fun ReminderToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(checked, onChange)
        Spacer(Modifier.size(12.dp))
        Text(label)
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


private fun onSettingsMode(settings: Settings, onSettings: (Settings) -> Unit): (Mode) -> Unit =
    { mode -> onSettings(settings.copy(mode = mode)) }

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
