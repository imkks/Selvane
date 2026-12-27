package app.cycleoffline.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Selvane encrypted backup format v1 (documented in README):
 *
 * ```
 * SELVANE-BACKUP-1
 * kdf=PBKDF2WithHmacSHA256 iterations=210000 salt=<base64> iv=<base64>
 * cipher=AES/GCM/NoPadding
 * <base64 ciphertext>
 * ```
 * Plaintext payload is UTF-8 lines, tab-separated; free-text fields are
 * Base64 so notes/letters survive verbatim. Password never leaves the device.
 *
 * Payload v3 (Waves C/D, header SELVANE-DATA-3; v1/v2 payloads still
 * decode, and a v1/v2 restore keeps the on-phone postpartum/baby record
 * and wellbeing reminder choices): postpartum_baby codec field +
 * reminder_plan wellbeing keys.
 * Payload v2 (Wave A/B, header SELVANE-DATA-2; v1 payloads still decode):
 * kick end time, letter updated day + local photo path, baby-name
 * gender/added day, body_profile, and embedded letter photos.
 *
 * Letters + photos decision: letter photos are copied into app-private
 * storage (files/letter_photos, Repository.copyLetterPhoto) and, when the
 * snapshot is taken with a Context, the photo bytes are embedded base64 in
 * this encrypted payload (<=10MB per photo) and written back on restore.
 * The legacy external photoUri is carried as text only — bytes behind an
 * external URI are not ours to copy silently. Demo/explore rows are never
 * encoded, even if handed to the codec directly.
 */
object BackupCrypto {
    const val HEADER = "SELVANE-BACKUP-1"
    private const val ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    fun encrypt(plaintext: String, password: CharArray): String {
        require(password.size >= 8) { "Backup password must be at least 8 characters" }
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS), GCMParameterSpec(GCM_TAG_BITS, iv))
        val body = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val b64 = Base64.getEncoder()
        return buildString {
            appendLine(HEADER)
            appendLine("kdf=PBKDF2WithHmacSHA256 iterations=$ITERATIONS salt=${b64.encodeToString(salt)} iv=${b64.encodeToString(iv)}")
            appendLine("cipher=AES/GCM/NoPadding")
            append(b64.encodeToString(body))
        }
    }

    fun decrypt(envelope: String, password: CharArray): String {
        val lines = envelope.trim().lines().map { it.trim() }.filter { it.isNotEmpty() }
        require(lines.size >= 4 && lines[0] == HEADER) { "Not a Selvane backup file" }
        val params = lines[1].split(" ").mapNotNull {
            val i = it.indexOf('='); if (i > 0) it.substring(0, i) to it.substring(i + 1) else null
        }.toMap()
        require(lines[2] == "cipher=AES/GCM/NoPadding") { "Unsupported backup cipher" }
        val iterations = params["iterations"]?.toIntOrNull() ?: error("Missing KDF iterations")
        val salt = Base64.getDecoder().decode(params["salt"] ?: error("Missing salt"))
        val iv = Base64.getDecoder().decode(params["iv"] ?: error("Missing iv"))
        val body = Base64.getDecoder().decode(lines.drop(3).joinToString(""))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(GCM_TAG_BITS, iv))
        // AEADBadTagException on wrong password / tampered file — callers surface it.
        return String(cipher.doFinal(body), Charsets.UTF_8)
    }

    private fun key(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(bytes, "AES")
    }
}

/** Salted PBKDF2 PIN hashing. The PIN itself is never stored. */
object PinHash {
    private const val ITERATIONS = 120_000

    fun newSalt(): String = Base64.getEncoder().encodeToString(ByteArray(16).also(SecureRandom()::nextBytes))

    fun hash(pin: String, saltB64: String): String {
        val salt = Base64.getDecoder().decode(saltB64)
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun verify(pin: String, saltB64: String, expectedHashB64: String): Boolean =
        MessageDigest.isEqual(
            Base64.getDecoder().decode(hash(pin, saltB64)),
            Base64.getDecoder().decode(expectedHashB64),
        )
}

/** Full user-data snapshot carried inside the encrypted backup. */
data class BackupData(
    val settings: Map<String, String> = emptyMap(),
    val periodLogs: List<PeriodLogEntity> = emptyList(),
    val periodCycles: List<PeriodCycleEntity> = emptyList(),
    val symptomLogs: List<SymptomLogEntity> = emptyList(),
    val weightLogs: List<WeightLogEntity> = emptyList(),
    val kickSessions: List<KickSessionEntity> = emptyList(),
    val letters: List<LetterEntity> = emptyList(),
    val todos: List<MomTodoEntity> = emptyList(),
    val habits: List<HabitTaskEntity> = emptyList(),
    val habitHistory: List<TaskHistoryEntity> = emptyList(),
    val affirmationState: List<AffirmationStateEntity> = emptyList(),
    val articleState: List<ArticleStateEntity> = emptyList(),
    val babyNameFavorites: List<BabyNameFavoriteEntity> = emptyList(),
    val storiesSaved: List<StorySavedEntity> = emptyList(),
    val bodyProfile: BodyProfileEntity? = null,
    val letterPhotos: List<LetterPhotoBackup> = emptyList(),
    /** Wave D postpartum + baby record (payload v3). Null in older backups:
     *  restore then keeps whatever postpartum/baby record is on the phone. */
    val postpartumBaby: PostpartumBabyData? = null,
    /** Wave C reminder_plan wellbeing keys (affirmation/habit/evening,
     *  habit label, affirmation seen days + their times), stringified.
     *  Empty in older backups: restore then keeps current choices. */
    val reminderPlan: Map<String, String> = emptyMap(),
)

/** One letter photo embedded in the encrypted backup (base64 bytes). */
data class LetterPhotoBackup(
    val letterId: Long,
    val fileName: String,
    val base64: String,
)

object BackupCodec {
    private fun enc(s: String?): String =
        if (s == null) "~" else Base64.getEncoder().encodeToString(s.toByteArray(Charsets.UTF_8))
    private fun dec(s: String): String? =
        if (s == "~") null else String(Base64.getDecoder().decode(s), Charsets.UTF_8)
    private fun bool(b: Boolean) = if (b) "1" else "0"

    fun encode(data: BackupData): String = buildString {
        appendLine("SELVANE-DATA-3")
        // Demo/explore rows never enter a backup, even if passed in directly.
        data.settings.forEach { (k, v) -> appendLine("setting\t${enc(k)}\t${enc(v)}") }
        data.periodLogs.filterNot { it.isDemo }.forEach { appendLine("period_log\t${it.dateEpochDay}\t${enc(it.flow)}\t${enc(it.note)}") }
        data.periodCycles.filterNot { it.isDemo }.forEach { appendLine("period_cycle\t${it.id}\t${it.startEpochDay}\t${it.periodDays}\t${it.cycleLengthDays ?: "~"}") }
        data.symptomLogs.filterNot { it.isDemo }.forEach { appendLine("symptom_log\t${it.dateEpochDay}\t${enc(it.symptomsCsv)}\t${enc(it.note)}\t${it.waterGlasses}\t${it.sleepHours ?: "~"}") }
        data.weightLogs.filterNot { it.isDemo }.forEach { appendLine("weight_log\t${it.dateEpochDay}\t${it.weightKg}\t${it.pregnancyWeek ?: "~"}") }
        data.kickSessions.filterNot { it.isDemo }.forEach { appendLine("kick\t${it.id}\t${it.dateEpochDay}\t${it.count}\t${it.startedAtMillis}\t${it.endedAtMillis ?: "~"}") }
        data.letters.filterNot { it.isDemo }.forEach { appendLine("letter\t${it.id}\t${enc(it.title)}\t${enc(it.body)}\t${it.createdEpochDay}\t${enc(it.photoUri)}\t${it.updatedEpochDay ?: "~"}\t${enc(it.photoLocalPath)}") }
        data.todos.filterNot { it.isDemo }.forEach { appendLine("todo\t${it.id}\t${enc(it.title)}\t${enc(it.category)}\t${bool(it.done)}\t${bool(it.custom)}") }
        data.habits.filterNot { it.isDemo }.forEach { appendLine("habit\t${it.id}\t${enc(it.name)}\t${enc(it.colorHex)}\t${it.reminderMinutes ?: "~"}\t${bool(it.archived)}") }
        data.habitHistory.filterNot { it.isDemo }.forEach { appendLine("habit_history\t${it.id}\t${it.taskId}\t${it.dateEpochDay}\t${bool(it.done)}") }
        data.affirmationState.filterNot { it.isDemo }.forEach { appendLine("affirmation\t${enc(it.affirmationId)}\t${bool(it.liked)}") }
        data.articleState.filterNot { it.isDemo }.forEach { appendLine("article\t${enc(it.articleId)}\t${bool(it.saved)}\t${bool(it.read)}") }
        data.babyNameFavorites.filterNot { it.isDemo }.forEach { appendLine("baby_name\t${enc(it.name)}\t${enc(it.origin)}\t${enc(it.gender)}\t${it.addedEpochDay ?: "~"}") }
        data.storiesSaved.filterNot { it.isDemo }.forEach { appendLine("story\t${enc(it.storyId)}\t${it.savedEpochDay}") }
        data.bodyProfile?.let {
            appendLine("body_profile\t${it.heightCm ?: "~"}\t${it.prePregnancyWeightKg ?: "~"}\t${it.updatedAtMillis}")
        }
        // Only photos belonging to letters actually in this backup.
        val letterIds = data.letters.filterNot { it.isDemo }.map { it.id }.toSet()
        data.letterPhotos.filter { it.letterId in letterIds }.forEach {
            appendLine("letter_photo\t${it.letterId}\t${enc(it.fileName)}\t${it.base64}")
        }
        // Wave D: the whole postpartum/baby codec as one Base64 field.
        data.postpartumBaby?.let {
            appendLine("postpartum_baby\t${enc(PostpartumBabyCodec.serialize(it))}")
        }
        data.reminderPlan.forEach { (k, v) ->
            appendLine("reminder_plan\t${enc(k)}\t${enc(v)}")
        }
    }

    fun decode(payload: String): BackupData {
        val lines = payload.lines().filter { it.isNotBlank() }
        require(lines.firstOrNull() in setOf("SELVANE-DATA-1", "SELVANE-DATA-2", "SELVANE-DATA-3")) {
            "Unsupported Selvane backup payload"
        }
        val settings = mutableMapOf<String, String>()
        val periodLogs = mutableListOf<PeriodLogEntity>()
        val periodCycles = mutableListOf<PeriodCycleEntity>()
        val symptomLogs = mutableListOf<SymptomLogEntity>()
        val weightLogs = mutableListOf<WeightLogEntity>()
        val kicks = mutableListOf<KickSessionEntity>()
        val letters = mutableListOf<LetterEntity>()
        val todos = mutableListOf<MomTodoEntity>()
        val habits = mutableListOf<HabitTaskEntity>()
        val history = mutableListOf<TaskHistoryEntity>()
        val affirmations = mutableListOf<AffirmationStateEntity>()
        val articles = mutableListOf<ArticleStateEntity>()
        val names = mutableListOf<BabyNameFavoriteEntity>()
        val stories = mutableListOf<StorySavedEntity>()
        var bodyProfile: BodyProfileEntity? = null
        val letterPhotos = mutableListOf<LetterPhotoBackup>()
        var postpartumBaby: PostpartumBabyData? = null
        val reminderPlan = mutableMapOf<String, String>()
        fun optInt(s: String): Int? = if (s == "~") null else s.toInt()
        fun optLong(s: String): Long? = if (s == "~") null else s.toLong()
        fun optDouble(s: String): Double? = if (s == "~") null else s.toDouble()
        fun optFloat(s: String): Float? = if (s == "~") null else s.toFloat()
        for (line in lines.drop(1)) {
            val f = line.split("\t")
            when (f[0]) {
                "setting" -> settings[dec(f[1])!!] = dec(f[2])!!
                "period_log" -> periodLogs += PeriodLogEntity(f[1].toLong(), dec(f[2]), dec(f[3]))
                "period_cycle" -> periodCycles += PeriodCycleEntity(f[1].toLong(), f[2].toLong(), f[3].toInt(), optInt(f[4]))
                "symptom_log" -> symptomLogs += SymptomLogEntity(f[1].toLong(), dec(f[2])!!, dec(f[3]), f[4].toInt(), optFloat(f[5]))
                "weight_log" -> weightLogs += WeightLogEntity(f[1].toLong(), f[2].toDouble(), optInt(f[3]))
                // v1 lines simply lack the trailing v2 fields.
                "kick" -> kicks += KickSessionEntity(
                    f[1].toLong(), f[2].toLong(), f[3].toInt(), f[4].toLong(),
                    endedAtMillis = f.getOrNull(5)?.let { optLong(it) },
                )
                "letter" -> letters += LetterEntity(
                    f[1].toLong(), dec(f[2])!!, dec(f[3])!!, f[4].toLong(), dec(f[5]),
                    updatedEpochDay = f.getOrNull(6)?.let { optLong(it) },
                    photoLocalPath = f.getOrNull(7)?.let { dec(it) },
                )
                "todo" -> todos += MomTodoEntity(f[1].toLong(), dec(f[2])!!, dec(f[3])!!, f[4] == "1", f[5] == "1")
                "habit" -> habits += HabitTaskEntity(f[1].toLong(), dec(f[2])!!, dec(f[3])!!, optInt(f[4]), f[5] == "1")
                "habit_history" -> history += TaskHistoryEntity(f[1].toLong(), f[2].toLong(), f[3].toLong(), f[4] == "1")
                "affirmation" -> affirmations += AffirmationStateEntity(dec(f[1])!!, f[2] == "1")
                "article" -> articles += ArticleStateEntity(dec(f[1])!!, f[2] == "1", f[3] == "1")
                "baby_name" -> names += BabyNameFavoriteEntity(
                    dec(f[1])!!, dec(f[2])!!,
                    gender = f.getOrNull(3)?.let { dec(it) },
                    addedEpochDay = f.getOrNull(4)?.let { optLong(it) },
                )
                "story" -> stories += StorySavedEntity(dec(f[1])!!, f[2].toLong())
                "body_profile" -> bodyProfile = BodyProfileEntity(
                    id = 1, heightCm = optDouble(f[1]),
                    prePregnancyWeightKg = optDouble(f[2]),
                    updatedAtMillis = f[3].toLong(),
                )
                "letter_photo" -> letterPhotos += LetterPhotoBackup(f[1].toLong(), dec(f[2])!!, f[3])
                "postpartum_baby" -> postpartumBaby =
                    dec(f[1])?.let { PostpartumBabyCodec.deserialize(it) }
                "reminder_plan" -> reminderPlan[dec(f[1])!!] = dec(f[2])!!
                else -> error("Unknown backup record: ${f[0]}")
            }
        }
        return BackupData(
            settings = settings, periodLogs = periodLogs, periodCycles = periodCycles,
            symptomLogs = symptomLogs, weightLogs = weightLogs, kickSessions = kicks,
            letters = letters, todos = todos, habits = habits, habitHistory = history,
            affirmationState = affirmations, articleState = articles,
            babyNameFavorites = names, storiesSaved = stories,
            bodyProfile = bodyProfile, letterPhotos = letterPhotos,
            postpartumBaby = postpartumBaby, reminderPlan = reminderPlan,
        )
    }
}
