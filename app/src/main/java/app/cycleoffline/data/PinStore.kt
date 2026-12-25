package app.cycleoffline.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.pinDataStore by preferencesDataStore(name = "selvane_pin")

/** Optional app PIN. Only a salted PBKDF2 hash is stored, in DataStore. */
class PinStore(private val context: Context) {
    private val saltKey = stringPreferencesKey("pin_salt")
    private val hashKey = stringPreferencesKey("pin_hash")

    suspend fun isPinSet(): Boolean = context.pinDataStore.data.first()[hashKey] != null

    suspend fun setPin(pin: String) {
        require(pin.length in 4..8 && pin.all { it.isDigit() }) { "PIN must be 4–8 digits" }
        val salt = PinHash.newSalt()
        val hash = PinHash.hash(pin, salt)
        context.pinDataStore.edit { it[saltKey] = salt; it[hashKey] = hash }
    }

    suspend fun verify(pin: String): Boolean {
        val prefs = context.pinDataStore.data.first()
        val salt = prefs[saltKey] ?: return false
        val hash = prefs[hashKey] ?: return false
        return PinHash.verify(pin, salt, hash)
    }

    suspend fun clearPin() {
        context.pinDataStore.edit { it.remove(saltKey); it.remove(hashKey) }
    }
}
