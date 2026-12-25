package app.cycleoffline.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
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
)

fun Settings.applyBackupMap(m: Map<String, String>): Settings = copy(
    mode = Mode.values().firstOrNull { it.key == m["mode"] } ?: mode,
    cycleLength = m["cycleLength"]?.toIntOrNull() ?: cycleLength,
    periodLength = m["periodLength"]?.toIntOrNull() ?: periodLength,
    lutealLength = m["lutealLength"]?.toIntOrNull() ?: lutealLength,
    dueEpochDay = m["dueEpochDay"]?.toLongOrNull(),
    heightCm = m["heightCm"]?.toDoubleOrNull() ?: heightCm,
    prePregnancyWeightKg = m["prePregnancyWeightKg"]?.toDoubleOrNull() ?: prePregnancyWeightKg,
    onboarded = true,
    darkTheme = m["darkTheme"]?.toBooleanStrictOrNull() ?: darkTheme,
    smartCalculate = m["smartCalculate"]?.toBooleanStrictOrNull() ?: smartCalculate,
    remindPeriod = m["remindPeriod"]?.toBooleanStrictOrNull() ?: remindPeriod,
    remindFertile = m["remindFertile"]?.toBooleanStrictOrNull() ?: remindFertile,
    remindDaily = m["remindDaily"]?.toBooleanStrictOrNull() ?: remindDaily,
    reminderHour = m["reminderHour"]?.toIntOrNull() ?: reminderHour,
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

    LaunchedEffect(Unit) { pinSet = pinStore.isPinSet() }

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
                    message = "Encrypted backup saved. Keep the password safe — without it the file can't be opened."
                } catch (e: Exception) {
                    message = "Export failed: ${e.message}"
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
                    message = "Import failed: ${e.message}"
                }
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        item {
            Spacer(Modifier.height(18.dp))
            Text("Profile", style = MaterialTheme.typography.headlineMedium)
            SectionCard("My goal") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mode.values().forEach { m ->
                        FilterChip(selected = settings.mode == m,
                            onClick = { onSettings(settings.copy(mode = m)) },
                            label = { Text(if (m == Mode.TTC) "TTC" else m.label) })
                    }
                }
                if (settings.mode == Mode.PREGNANCY) {
                    Spacer(Modifier.height(10.dp))
                    Text("Due date: ${settings.dueEpochDay?.let { LocalDate.ofEpochDay(it).format(dateFmt) } ?: "sample (24w3d)"}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            SectionCard("Cycle settings") {
                Text("Cycle length: ${settings.cycleLength} days")
                Slider(settings.cycleLength.toFloat(),
                    { onSettings(settings.copy(cycleLength = it.toInt())) }, valueRange = 21f..40f, steps = 18)
                Text("Period length: ${settings.periodLength} days")
                Slider(settings.periodLength.toFloat(),
                    { onSettings(settings.copy(periodLength = it.toInt())) }, valueRange = 2f..10f, steps = 7)
                Text("Luteal phase: ${settings.lutealLength} days")
                Slider(settings.lutealLength.toFloat(),
                    { onSettings(settings.copy(lutealLength = it.toInt())) }, valueRange = 9f..18f, steps = 8)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(settings.smartCalculate, { onSettings(settings.copy(smartCalculate = it)) })
                    Spacer(Modifier.size(10.dp))
                    Text("Smart-calculate from my history (ignores irregular cycles)")
                }
            }
            SectionCard("Reminders") {
                Text(
                    "Scheduled on this phone only — no account, no cloud, discreet wording.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                ReminderToggle("Period ahead (2 days before)", settings.remindPeriod) {
                    onSettings(settings.copy(remindPeriod = it))
                }
                ReminderToggle("Fertile window starts", settings.remindFertile) {
                    onSettings(settings.copy(remindFertile = it))
                }
                ReminderToggle("Daily insight", settings.remindDaily) {
                    onSettings(settings.copy(remindDaily = it))
                }
                Spacer(Modifier.height(6.dp))
                Text("Reminder time: ${"%02d:00".format(settings.reminderHour)}")
                Slider(settings.reminderHour.toFloat(),
                    { onSettings(settings.copy(reminderHour = it.toInt())) },
                    valueRange = 5f..22f, steps = 16)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Exact alarms aren't granted yet, so reminders may arrive a little late.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            SectionCard("App lock") {
                Text(
                    if (pinSet) "PIN lock is on. Selvane asks for your PIN when it opens."
                    else "Optional PIN lock for when Selvane opens. Only a salted hash is stored.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { pinDialog = true }) {
                    Text(if (pinSet) "Change or remove PIN" else "Set a PIN")
                }
            }
            SectionCard("Appearance") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(settings.darkTheme, { onSettings(settings.copy(darkTheme = it)) })
                    Spacer(Modifier.size(10.dp))
                    Text("Moonphase Plum dark theme")
                }
            }
            SectionCard("Privacy centre") {
                Text("• No internet permission — this app cannot send your data anywhere.\n" +
                    "• No account, no ads, no analytics, no trackers.\n" +
                    "• All logs live in a local database on this phone.\n" +
                    "• Backups are encrypted with your password (AES-GCM) to a file you choose.\n" +
                    "• Predictions are estimates, not medical advice or contraception.")
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { exportDialog = true }) { Text("Export backup") }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) { Text("Import backup") }
                }
            }
            SectionCard("About") {
                Text("${Brand.AppName} 0.2.0 — ${Brand.Tagline}\n" +
                    "Reminders are scheduled locally on this device. " +
                    "Content is original and bundled; nothing is downloaded.")
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pinDialog) {
        PinManageDialog(
            pinSet = pinSet,
            onDismiss = { pinDialog = false },
            onSet = { pin ->
                scope.launch {
                    pinStore.setPin(pin); pinSet = true; pinDialog = false
                    message = "PIN lock is on."
                }
            },
            onRemove = { current ->
                scope.launch {
                    if (pinStore.verify(current)) {
                        pinStore.clearPin(); pinSet = false; pinDialog = false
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
        Spacer(Modifier.size(10.dp))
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
