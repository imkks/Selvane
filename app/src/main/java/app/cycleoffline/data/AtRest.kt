package app.cycleoffline.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * At-rest encryption for sensitive SharedPreferences values (Wave F).
 *
 * Platform APIs only, no new dependency: a random AES-256 key generated
 * inside the Android Keystore (hardware-backed where the device offers it,
 * never exportable, never leaves the phone) encrypts values with
 * AES/GCM/NoPadding and a fresh 12-byte IV per value. This is the same
 * shape EncryptedSharedPreferences used, without the deprecated Jetpack
 * Security library.
 *
 * Scope, deliberately narrow: this protects *preference* values (today:
 * personalization answers; PIN-adjacent flags can adopt it). It does NOT
 * encrypt the Room database — that decision, its risks and its migration
 * plan live in ENCRYPTION-DECISION.md at the repo root. Backup files are
 * unaffected either way: the backup codec is logical, not a file copy.
 *
 * Envelope format (stored as the preference string):
 *   `enc1:<base64 iv>:<base64 ciphertext+tag>`
 * Values without the prefix are legacy plaintext. [decryptOrNull] returns
 * null for them so callers can distinguish "not encrypted yet" from
 * "decryption failed"; [migratePlaintextValues] upgrades them in place.
 *
 * Failure semantics mirror PinStore: nothing here may crash cold start.
 * If the Keystore is unavailable (rare OEM breakage), [encryptOrNull]
 * returns null and the caller decides its fallback — PersonalizationStore
 * stores a clearly-prefixed `plain:` value rather than losing her answers,
 * and re-encrypts on a later write once the key works again. A value that
 * fails GCM authentication (tampered, or key invalidated by a lock-screen
 * change on some devices) decrypts to null and is treated as absent —
 * never as a crash, never as a lockout.
 */
object AtRestCrypto {
    const val PREFIX = "enc1:"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12

    fun isEncrypted(value: String?): Boolean = value?.startsWith(PREFIX) == true

    /**
     * Pure crypto core: takes any AES [SecretKey], so it is JVM-testable
     * with a generated key. The Android layer below supplies the
     * Keystore-held key. Uses java.util.Base64 (not android.util) for the
     * same reason; minSdk 26 has both.
     */
    fun encrypt(plaintext: String, key: SecretKey): String {
        val iv = ByteArray(IV_BYTES).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val body = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val b64 = java.util.Base64.getEncoder()
        return PREFIX + b64.encodeToString(iv) + ":" + b64.encodeToString(body)
    }

    /** Null on wrong key, tampering, or malformed envelope — never throws. */
    fun decryptOrNull(envelope: String, key: SecretKey): String? = runCatching {
        require(isEncrypted(envelope)) { "Not an at-rest envelope" }
        val parts = envelope.removePrefix(PREFIX).split(":")
        require(parts.size == 2) { "Malformed at-rest envelope" }
        val decoder = java.util.Base64.getDecoder()
        val iv = decoder.decode(parts[0])
        val body = decoder.decode(parts[1])
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(body), Charsets.UTF_8)
    }.getOrNull()
}

/**
 * Android Keystore key management + preference helpers.
 *
 * The key is NOT bound to biometric/PIN authentication
 * (`setUserAuthenticationRequired(false)`): reminders and widgets must be
 * able to read personalization hints while the phone is locked, and binding
 * would invalidate the key on every lock-screen change, silently orphaning
 * the data. The PIN remains a UI gate; this layer's job is narrower —
 * values are not readable as plaintext from a pulled prefs file, a device
 * backup, or another app's sandbox escape. It does not defend against an
 * attacker with the unlocked phone, and copy must never claim it does.
 */
object AtRest {
    private const val KEY_ALIAS = "selvane_at_rest_v1"
    private const val KEYSTORE = "AndroidKeyStore"

    /** Get-or-create the Keystore key. Null if the Keystore is unusable. */
    fun keyOrNull(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            ?: generateKey()
    }.getOrNull()

    private fun generateKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    /** Encrypt for storage, or null if no key is available right now. */
    fun encryptOrNull(plaintext: String): String? =
        keyOrNull()?.let { key -> runCatching { AtRestCrypto.encrypt(plaintext, key) }.getOrNull() }

    /**
     * Decrypt a stored value. Returns null when the value is legacy
     * plaintext (no envelope), the key is gone/invalidated, or the value
     * was tampered with — callers treat null as "absent", not an error.
     */
    fun decryptOrNull(stored: String?): String? {
        if (!AtRestCrypto.isEncrypted(stored)) return null
        val key = keyOrNull() ?: return null
        return AtRestCrypto.decryptOrNull(stored!!, key)
    }

    /**
     * Upgrade legacy plaintext values in [prefs] to encrypted envelopes, in
     * place. Only the named [keys] are touched; already-encrypted and
     * absent values are skipped. Returns how many values were migrated.
     * Safe to call on every launch: it is a no-op once migrated, and a
     * no-op (returning 0) while the Keystore is unavailable, so plaintext
     * is never destroyed before its replacement exists.
     *
     * Integrator note: call this for any prefs file adopting AtRest, e.g.
     * from Application/Activity start alongside the existing prefs reads.
     * Delete-everything must also clear the adopting prefs file (see
     * ENCRYPTION-DECISION.md §5) — the Keystore key itself may stay; with
     * no ciphertext left it protects nothing and harms nothing.
     */
    fun migratePlaintextValues(prefs: SharedPreferences, keys: Collection<String>): Int {
        val key = keyOrNull() ?: return 0
        var migrated = 0
        val editor = prefs.edit()
        for (name in keys) {
            val stored = runCatching { prefs.getString(name, null) }.getOrNull() ?: continue
            if (AtRestCrypto.isEncrypted(stored)) continue
            val plaintext = stored.removePrefix(PLAIN_FALLBACK_PREFIX)
            val envelope = runCatching { AtRestCrypto.encrypt(plaintext, key) }.getOrNull()
                ?: continue
            editor.putString(name, envelope)
            migrated++
        }
        if (migrated > 0) runCatching { editor.apply() }
        return migrated
    }

    /** Convenience overload by prefs-file name. */
    fun migratePlaintextValues(context: Context, prefsName: String, keys: Collection<String>): Int =
        runCatching {
            migratePlaintextValues(
                context.getSharedPreferences(prefsName, Context.MODE_PRIVATE), keys,
            )
        }.getOrDefault(0)

    /**
     * Marker for the documented availability fallback: if the Keystore
     * cannot produce a key at write time, callers may store
     * `plain:<value>` rather than lose the data, and
     * [migratePlaintextValues] will encrypt it on a later launch. The
     * prefix keeps the fallback visible in the file instead of silent.
     */
    const val PLAIN_FALLBACK_PREFIX = "plain:"

    /** True when [stored] is a fallback plaintext value awaiting migration. */
    fun isPlainFallback(stored: String?): Boolean =
        stored?.startsWith(PLAIN_FALLBACK_PREFIX) == true

    /** Read a stored value in any state: encrypted, fallback, or legacy. */
    fun readStored(stored: String?): String? = when {
        stored == null -> null
        AtRestCrypto.isEncrypted(stored) -> decryptOrNull(stored)
        isPlainFallback(stored) -> stored.removePrefix(PLAIN_FALLBACK_PREFIX)
        else -> stored // legacy plaintext, pre-AtRest
    }

    /** Encode for storage: encrypted when possible, marked fallback otherwise. */
    fun encodeForStorage(plaintext: String): String =
        encryptOrNull(plaintext) ?: (PLAIN_FALLBACK_PREFIX + plaintext)
}
