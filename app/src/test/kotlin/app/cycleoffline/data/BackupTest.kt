package app.cycleoffline.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import javax.crypto.AEADBadTagException

class BackupTest {

    private fun sample() = BackupData(
        settings = mapOf("mode" to "pregnancy", "cycleLength" to "29", "remindDaily" to "true"),
        periodLogs = listOf(PeriodLogEntity(20000, "heavy", "note with\ttabs\nand lines ☾")),
        periodCycles = listOf(PeriodCycleEntity(3, 19980, 5, 29)),
        symptomLogs = listOf(SymptomLogEntity(20010, "Calm,Good energy", null, 6, 7.5f)),
        weightLogs = listOf(WeightLogEntity(20010, 61.8, 24)),
        kickSessions = listOf(KickSessionEntity(2, 20010, 12, 123456789L, endedAtMillis = 123456789L + 600_000L)),
        letters = listOf(LetterEntity(1, "Dear baby", "Line one\nLine two — with punctuation!", 20001, null, updatedEpochDay = 20005, photoLocalPath = "/data/files/letter_photos/letter_1.jpg")),
        todos = listOf(MomTodoEntity(4, "Pack bag", "Hospital bag", done = true, custom = false)),
        habits = listOf(HabitTaskEntity(5, "Walk", "#C98A7D", 540, archived = false)),
        habitHistory = listOf(TaskHistoryEntity(6, 5, 20010, done = true)),
        affirmationState = listOf(AffirmationStateEntity("aff-1", liked = true)),
        articleState = listOf(ArticleStateEntity("art-1", saved = true, read = false)),
        babyNameFavorites = listOf(BabyNameFavoriteEntity("Mira", "Indian", gender = "girl", addedEpochDay = 20002)),
        storiesSaved = listOf(StorySavedEntity("story-1", 20009)),
        bodyProfile = BodyProfileEntity(1, 165.0, 60.0, 123456789L),
        letterPhotos = listOf(LetterPhotoBackup(1, "letter_1.jpg", "aGVsbG8td29ybGQ=")),
    )

    @Test
    fun `backup codec round-trips every table`() {
        val original = sample()
        assertEquals(original, BackupCodec.decode(BackupCodec.encode(original)))
    }

    @Test
    fun `encrypted backup round-trips with the right password`() {
        val payload = BackupCodec.encode(sample())
        val envelope = BackupCrypto.encrypt(payload, "correct horse battery".toCharArray())
        assertTrue(envelope.startsWith("SELVANE-BACKUP-1"))
        assertFalse(envelope.contains("Dear baby"), "plaintext must not leak into the envelope")
        val restored = BackupCrypto.decrypt(envelope, "correct horse battery".toCharArray())
        assertEquals(sample(), BackupCodec.decode(restored))
    }

    @Test
    fun `wrong password fails authentication`() {
        val envelope = BackupCrypto.encrypt("secret payload", "right-password".toCharArray())
        assertThrows(AEADBadTagException::class.java) {
            BackupCrypto.decrypt(envelope, "wrong-password".toCharArray())
        }
    }

    @Test
    fun `short backup passwords are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupCrypto.encrypt("x", "short".toCharArray())
        }
    }

    @Test
    fun `pin hash verifies only the right pin`() {
        val salt = PinHash.newSalt()
        val hash = PinHash.hash("2468", salt)
        assertTrue(PinHash.verify("2468", salt, hash))
        assertFalse(PinHash.verify("2469", salt, hash))
        assertFalse(hash.contains("2468"))
    }

    @Test
    fun `v1 payload still decodes`() {
        fun b64(text: String) =
            java.util.Base64.getEncoder().encodeToString(text.toByteArray())
        val v1 = listOf(
            "SELVANE-DATA-1",
            "period_cycle\t3\t19980\t5\t29",
            "kick\t2\t20010\t12\t123456789",
            "letter\t1\t${b64("Hi")}\t${b64("Body")}\t20001\t~",
            "baby_name\t${b64("Mira")}\t${b64("Indian")}",
        ).joinToString("\n")
        val data = BackupCodec.decode(v1)
        assertEquals(1, data.periodCycles.size)
        assertEquals(null, data.kickSessions.single().endedAtMillis)
        assertEquals(null, data.letters.single().photoLocalPath)
        assertEquals(null, data.babyNameFavorites.single().gender)
        assertEquals(null, data.bodyProfile)
        assertTrue(data.letterPhotos.isEmpty())
    }

    @Test
    fun `demo rows never enter a backup`() {
        val withDemo = sample().copy(
            periodCycles = sample().periodCycles +
                PeriodCycleEntity(9, 19900, 5, 28, isDemo = true),
            letters = sample().letters +
                LetterEntity(9, "Demo letter", "seed", 20001, isDemo = true),
            letterPhotos = sample().letterPhotos + LetterPhotoBackup(9, "demo.jpg", "AAAA"),
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(withDemo))
        assertEquals(sample().periodCycles, decoded.periodCycles)
        assertEquals(sample().letters, decoded.letters)
        assertEquals(sample().letterPhotos, decoded.letterPhotos)
    }
}
