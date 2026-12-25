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
        kickSessions = listOf(KickSessionEntity(2, 20010, 12, 123456789L)),
        letters = listOf(LetterEntity(1, "Dear baby", "Line one\nLine two — with punctuation!", 20001, null)),
        todos = listOf(MomTodoEntity(4, "Pack bag", "Hospital bag", done = true, custom = false)),
        habits = listOf(HabitTaskEntity(5, "Walk", "#C98A7D", 540, archived = false)),
        habitHistory = listOf(TaskHistoryEntity(6, 5, 20010, done = true)),
        affirmationState = listOf(AffirmationStateEntity("aff-1", liked = true)),
        articleState = listOf(ArticleStateEntity("art-1", saved = true, read = false)),
        babyNameFavorites = listOf(BabyNameFavoriteEntity("Mira", "Indian")),
        storiesSaved = listOf(StorySavedEntity("story-1", 20009)),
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
}
