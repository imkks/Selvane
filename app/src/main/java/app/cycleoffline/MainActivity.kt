package app.cycleoffline

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import app.cycleoffline.data.AppDatabase
import app.cycleoffline.data.PinStore
import app.cycleoffline.data.Repository
import app.cycleoffline.ui.AppRoot
import app.cycleoffline.ui.AppTheme
import app.cycleoffline.ui.Brand
import app.cycleoffline.ui.Mode
import app.cycleoffline.ui.Settings
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = Repository(AppDatabase.get(this))
        val pinStore = PinStore(this)
        lifecycleScope.launch { repo.seedIfEmpty() }

        var settings by mutableStateOf(loadSettings(this))
        // null = still checking, true = locked, false = unlocked / no PIN.
        var locked by mutableStateOf<Boolean?>(null)
        lifecycleScope.launch { locked = pinStore.isPinSet() }

        setContent {
            AppTheme(dark = settings.darkTheme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when (locked) {
                        null -> Unit // brief check; splash background shows
                        true -> PinLockScreen(pinStore) { locked = false }
                        false -> AppRoot(repo, pinStore, settings) { updated ->
                            settings = updated
                            saveSettings(this, updated)
                        }
                    }
                }
            }
        }
    }

    private fun loadSettings(context: Context): Settings {
        val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        return Settings(
            mode = Mode.values().firstOrNull { it.key == p.getString("mode", "period") } ?: Mode.PERIOD,
            cycleLength = p.getInt("cycleLength", 28),
            periodLength = p.getInt("periodLength", 5),
            lutealLength = p.getInt("lutealLength", 14),
            dueEpochDay = if (p.contains("dueEpochDay")) p.getLong("dueEpochDay", 0) else null,
            heightCm = p.getFloat("heightCm", 165f).toDouble(),
            prePregnancyWeightKg = p.getFloat("preWeight", 60f).toDouble(),
            onboarded = p.getBoolean("onboarded", false),
            darkTheme = p.getBoolean("darkTheme", true),
            smartCalculate = p.getBoolean("smartCalculate", true),
            remindPeriod = p.getBoolean("remindPeriod", false),
            remindFertile = p.getBoolean("remindFertile", false),
            remindDaily = p.getBoolean("remindDaily", false),
            reminderHour = p.getInt("reminderHour", 9),
            userName = p.getString("userName", "") ?: "",
            unitsMetric = p.getBoolean("unitsMetric", true),
        )
    }

    private fun saveSettings(context: Context, s: Settings) {
        context.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
            .putString("mode", s.mode.key)
            .putInt("cycleLength", s.cycleLength)
            .putInt("periodLength", s.periodLength)
            .putInt("lutealLength", s.lutealLength)
            .apply {
                if (s.dueEpochDay != null) putLong("dueEpochDay", s.dueEpochDay) else remove("dueEpochDay")
            }
            .putFloat("heightCm", s.heightCm.toFloat())
            .putFloat("preWeight", s.prePregnancyWeightKg.toFloat())
            .putBoolean("onboarded", s.onboarded)
            .putBoolean("darkTheme", s.darkTheme)
            .putBoolean("smartCalculate", s.smartCalculate)
            .putBoolean("remindPeriod", s.remindPeriod)
            .putBoolean("remindFertile", s.remindFertile)
            .putBoolean("remindDaily", s.remindDaily)
            .putInt("reminderHour", s.reminderHour)
            .putString("userName", s.userName)
            .putBoolean("unitsMetric", s.unitsMetric)
            .apply()
    }
}

@androidx.compose.runtime.Composable
private fun PinLockScreen(pinStore: PinStore, onUnlocked: () -> Unit) {
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("☾", color = Brand.Apricot, fontSize = 52.sp)
        Spacer(Modifier.height(12.dp))
        Text(Brand.AppName, fontFamily = FontFamily.Serif, fontSize = 38.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            "Enter your PIN to continue.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8); error = null },
            label = { Text("PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                scope.launch {
                    if (pinStore.verify(pin)) onUnlocked()
                    else { error = "That PIN didn't match. Try again."; pin = "" }
                }
            },
            enabled = pin.length >= 4,
            modifier = Modifier.fillMaxWidth().height(54.dp),
        ) { Text("Unlock") }
        Spacer(Modifier.height(16.dp))
        Text(
            "Everything stays on your phone. No account, no cloud.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
