package app.cycleoffline.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.pinDataStore by preferencesDataStore(name = "selvane_pin")

/**
 * Optional app PIN. Only a salted PBKDF2 hash is stored, in DataStore.
 *
 * Crash safety (Wave 2, Stream E): every operation is guarded so a corrupt
 * or unreadable DataStore can never crash or blank cold start, and the
 * 120k-iteration PBKDF2 work runs on [Dispatchers.Default], never the main
 * thread (callers launch from composition scopes, i.e. Main).
 *
 * Failure semantics, deliberately:
 * - [isPinSet] failing to read returns false (fail open). The alternative —
 *   a lock screen whose PIN can never verify because its hash is unreadable —
 *   bricks her out of her own record. Corrupting the DataStore already
 *   requires device-level access; a wrong PIN still never unlocks.
 * - [verify] failing for any reason returns false (fail closed per attempt).
 */
class PinStore(private val context: Context) {
    private val saltKey = stringPreferencesKey("pin_salt")
    private val hashKey = stringPreferencesKey("pin_hash")

    suspend fun isPinSet(): Boolean =
        runCatching { context.pinDataStore.data.first()[hashKey] != null }
            .getOrDefault(false)

    suspend fun setPin(pin: String) {
        require(pin.length in 4..8 && pin.all { it.isDigit() }) { "PIN must be 4–8 digits" }
        val salt = PinHash.newSalt()
        val hash = withContext(Dispatchers.Default) { PinHash.hash(pin, salt) }
        context.pinDataStore.edit { it[saltKey] = salt; it[hashKey] = hash }
    }

    suspend fun verify(pin: String): Boolean = runCatching {
        val prefs = context.pinDataStore.data.first()
        val salt = prefs[saltKey] ?: return false
        val hash = prefs[hashKey] ?: return false
        withContext(Dispatchers.Default) { PinHash.verify(pin, salt, hash) }
    }.getOrDefault(false)

    suspend fun clearPin() {
        runCatching {
            context.pinDataStore.edit { it.remove(saltKey); it.remove(hashKey) }
        }
    }
}
