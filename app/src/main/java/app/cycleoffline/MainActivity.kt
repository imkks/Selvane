package app.cycleoffline

import android.app.ActivityManager
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import app.cycleoffline.data.AppDatabase
import app.cycleoffline.data.PinStore
import app.cycleoffline.data.Repository
import app.cycleoffline.ui.AppRoot
import app.cycleoffline.ui.AppTheme
import app.cycleoffline.ui.Brand
import app.cycleoffline.ui.Mode
import app.cycleoffline.ui.Settings
import app.cycleoffline.ui.ThemeMode
import app.cycleoffline.ui.palette
import app.cycleoffline.ui.resolveDark
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Cold-start crash-safety contract (Wave 2, Stream E — Homefolio crashed on
 * opening; Selvane must not):
 * - Nothing in onCreate may throw past this class. Settings load, database
 *   creation, seeding and the PIN check are each guarded and degrade to a
 *   usable screen: defaults, a branded loading state, a retry screen, or
 *   (only if the PIN store itself is unreadable) an unlocked app — never a
 *   blank window, never a crash loop.
 * - No heavy work on the main thread: seeding and the PIN check are
 *   coroutines; PBKDF2 runs off-main inside PinStore; settings are one small
 *   SharedPreferences read, range-coerced so downstream sliders/math can
 *   never receive a value that crashes them.
 * - Biometric unlock is an overlay on the PIN, never a replacement: any
 *   biometric error, cancel, lockout or missing hardware falls back to PIN.
 *
 * FragmentActivity (not ComponentActivity) because BiometricPrompt requires
 * it; activity-compose's setContent is a ComponentActivity extension and
 * FragmentActivity extends ComponentActivity, so Compose is unaffected.
 */
class MainActivity : FragmentActivity() {

    private var settings by mutableStateOf(Settings())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = loadSettings(this)
        applyPrivacyWindow(settings)

        val pinStore = PinStore(this)
        // Database construction is lazy (no I/O until first query), but guard
        // it anyway: a failure here must show a retry screen, not a crash.
        val repo = runCatching { Repository(AppDatabase.get(this), this) }.getOrNull()
        lifecycleScope.launch {
            runCatching { app.cycleoffline.data.ResourcePacks.warmUp(applicationContext) }
            if (repo != null) {
                runCatching {
                    val presetTodos = app.cycleoffline.data.ResourcePacks.momTodos(applicationContext)
                    // Safe on every launch: seeds nothing unless she explicitly
                    // chose explore mode; real starter content is seeded only
                    // from onboarding completion (AppRoot), never here.
                    repo.seedIfEmpty(
                        presetTodos,
                        exploreMode = app.cycleoffline.data.ExploreModePrefs
                            .isExplore(applicationContext),
                    )
                }
            }
        }

        // null = still checking, true = locked, false = unlocked / no PIN.
        var locked by mutableStateOf<Boolean?>(null)
        lifecycleScope.launch {
            // PinStore already fails safe; the timeout covers a hung read so
            // the branded loading state can never become a permanent blank.
            locked = withTimeoutOrNull(4_000) { pinStore.isPinSet() } ?: false
        }

        setContent {
            // Auto-download: once per process, only after PIN unlock and
            // onboarding, only if the toggle is on. Background + silent.
            LaunchedEffect(locked, settings.onboarded, settings.autoDownload) {
                if (locked == false) {
                    app.cycleoffline.data.AutoDownload.runOnce(
                        applicationContext, settings.autoDownload, settings.onboarded,
                    )
                }
            }
            val dark = settings.themeMode.resolveDark(isSystemInDarkTheme())
            // System bars suit the resolved theme, not just the phone's:
            // dark icons on ivory, light icons on plum.
            val view = androidx.compose.ui.platform.LocalView.current
            LaunchedEffect(dark) {
                runCatching {
                    val controller = androidx.core.view.WindowCompat
                        .getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !dark
                    controller.isAppearanceLightNavigationBars = !dark
                }
            }
            AppTheme(dark = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when {
                        repo == null -> StartupErrorScreen { recreate() }
                        locked == null -> BrandedLoadingScreen()
                        locked == true -> PinLockScreen(
                            pinStore = pinStore,
                            biometricEnabled = settings.biometricUnlock,
                        ) { locked = false }
                        else -> AppRoot(repo, pinStore, settings) { updated ->
                            settings = updated
                            saveSettings(this, updated)
                            applyPrivacyWindow(updated)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The task can be recreated (e.g. after exclusion from recents), so
        // re-assert the privacy window whenever we come to the foreground.
        applyPrivacyWindow(settings)
    }

    /**
     * Hide-from-recents, runtime-toggleable:
     * - FLAG_SECURE blanks the recents thumbnail and blocks screenshots /
     *   screen recording while on (explained honestly in Profile).
     * - AppTask.setExcludeFromRecents removes Selvane from the recents list
     *   entirely. (The manifest android:excludeFromRecents attribute cannot
     *   be toggled at runtime, so it is deliberately not used.)
     * Both are guarded: some OEM builds throw on task manipulation.
     */
    private fun applyPrivacyWindow(s: Settings) {
        runCatching {
            if (s.hideFromRecents) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        runCatching {
            val am = getSystemService(ActivityManager::class.java)
            am?.appTasks?.firstOrNull()?.setExcludeFromRecents(s.hideFromRecents)
        }
    }

    private fun loadSettings(context: Context): Settings = runCatching {
        val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        Settings(
            mode = Mode.values().firstOrNull { it.key == p.getString("mode", "period") } ?: Mode.PERIOD,
            // Coerced to the Profile slider ranges: an out-of-range value
            // (old version, restored backup, corrupt prefs) would crash
            // Material3 Slider on composition.
            cycleLength = p.getInt("cycleLength", 28).coerceIn(21, 40),
            periodLength = p.getInt("periodLength", 5).coerceIn(2, 10),
            lutealLength = p.getInt("lutealLength", 14).coerceIn(9, 18),
            dueEpochDay = if (p.contains("dueEpochDay")) p.getLong("dueEpochDay", 0) else null,
            heightCm = p.getFloat("heightCm", 165f).toDouble().coerceIn(80.0, 250.0),
            prePregnancyWeightKg = p.getFloat("preWeight", 60f).toDouble().coerceIn(20.0, 350.0),
            onboarded = p.getBoolean("onboarded", false),
            themeMode = ThemeMode.migrate(
                p.getString("themeMode", null),
                if (p.contains("darkTheme")) p.getBoolean("darkTheme", true) else null,
            ),
            smartCalculate = p.getBoolean("smartCalculate", true),
            remindPeriod = p.getBoolean("remindPeriod", false),
            remindFertile = p.getBoolean("remindFertile", false),
            remindDaily = p.getBoolean("remindDaily", false),
            reminderHour = p.getInt("reminderHour", 9).coerceIn(5, 22),
            userName = p.getString("userName", "") ?: "",
            unitsMetric = p.getBoolean("unitsMetric", true),
            discreetMode = p.getBoolean("discreetMode", false),
            biometricUnlock = p.getBoolean("biometricUnlock", false),
            hideFromRecents = p.getBoolean("hideFromRecents", false),
            autoDownload = p.getBoolean("autoDownload", true),
        )
    }.getOrDefault(Settings())

    private fun saveSettings(context: Context, s: Settings) {
        runCatching {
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
                .putString("themeMode", s.themeMode.key)
                .putBoolean("darkTheme", s.themeMode != ThemeMode.LIGHT)
                .putBoolean("smartCalculate", s.smartCalculate)
                .putBoolean("remindPeriod", s.remindPeriod)
                .putBoolean("remindFertile", s.remindFertile)
                .putBoolean("remindDaily", s.remindDaily)
                .putInt("reminderHour", s.reminderHour)
                .putString("userName", s.userName)
                .putBoolean("unitsMetric", s.unitsMetric)
                .putBoolean("discreetMode", s.discreetMode)
                .putBoolean("biometricUnlock", s.biometricUnlock)
                .putBoolean("hideFromRecents", s.hideFromRecents)
                .putBoolean("autoDownload", s.autoDownload)
                .apply()
        }
    }
}

/** True only when this phone has biometric hardware with something enrolled. */
internal fun biometricReady(context: Context): Boolean = runCatching {
    BiometricManager.from(context)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
        BiometricManager.BIOMETRIC_SUCCESS
}.getOrDefault(false)

@Composable
private fun BrandedLoadingScreen() {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.material3.Icon(app.cycleoffline.ui.SelvaneIcons.Moon, contentDescription = null, tint = palette.Apricot, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(16.dp))
        Text(Brand.AppName, style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(24.dp))
        CircularProgressIndicator(color = palette.RoseGold)
        Spacer(Modifier.height(16.dp))
        Text(
            "Opening your garden…",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StartupErrorScreen(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.material3.Icon(app.cycleoffline.ui.SelvaneIcons.Moon, contentDescription = null, tint = palette.Apricot, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(16.dp))
        Text(Brand.AppName, style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(16.dp))
        Text(
            "Selvane couldn't open your record just now. " +
                "Nothing has been changed or deleted — please try again.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Try again") }
    }
}

@Composable
private fun PinLockScreen(
    pinStore: PinStore,
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    // Biometric is offered only when she turned it on AND this phone can do
    // it right now (hardware present, fingerprint/face enrolled). Otherwise
    // the PIN screen is simply the PIN screen — no dead button, no error.
    val biometricAvailable = remember(biometricEnabled) {
        biometricEnabled && activity != null && biometricReady(context)
    }

    fun launchBiometric() {
        val host = activity ?: return
        runCatching {
            val prompt = BiometricPrompt(
                host,
                ContextCompat.getMainExecutor(host),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult,
                    ) {
                        onUnlocked()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        // Cancel, lockout, no hardware, anything: PIN is
                        // always here. Never unlock, never crash.
                        note = when (errorCode) {
                            BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                            BiometricPrompt.ERROR_USER_CANCELED,
                            BiometricPrompt.ERROR_CANCELED,
                            -> null // she chose the PIN; say nothing
                            BiometricPrompt.ERROR_LOCKOUT,
                            BiometricPrompt.ERROR_LOCKOUT_PERMANENT,
                            -> "Biometrics are resting after a few tries. Your PIN still works."
                            else -> "That didn't work — your PIN still does."
                        }
                    }
                    // onAuthenticationFailed: a single non-match; the system
                    // prompt stays up for another try, so nothing to do.
                },
            )
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock Selvane")
                    .setSubtitle("Or use your PIN — it's always here.")
                    .setNegativeButtonText("Use PIN")
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    .setConfirmationRequired(false)
                    .build(),
            )
        }.onFailure {
            note = "Biometric unlock isn't available right now. Your PIN still works."
        }
    }

    // Offer biometrics once, as soon as the lock screen appears.
    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable) launchBiometric()
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.material3.Icon(app.cycleoffline.ui.SelvaneIcons.Moon, contentDescription = null, tint = palette.Apricot, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(16.dp))
        Text(Brand.AppName, style = MaterialTheme.typography.displayLarge)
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
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        note?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            modifier = Modifier.fillMaxWidth().height(56.dp),
        ) { Text("Unlock") }
        if (biometricAvailable) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { note = null; launchBiometric() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Use fingerprint or face") }
        }
    }
}
