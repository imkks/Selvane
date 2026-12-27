package app.cycleoffline.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import javax.crypto.KeyGenerator

class PersonalizationTest {

    private fun full() = PersonalAnswers(
        regularity = Regularity.VARIES_A_LOT,
        cycleLengthRange = CycleLengthRange.OVER_35,
        stress = StressLevel.A_LOT_LATELY,
        supplements = Supplements.TAKING_SOME,
        firstPregnancy = FirstPregnancy.FIRST,
        timeTrying = TimeTrying.OVER_A_YEAR,
        focus = setOf(PersonalFocus.EASE_PMS, PersonalFocus.SLEEP_AND_REST),
        sleep = SleepPattern.STRUGGLING,
        movement = MovementLevel.RARELY_RIGHT_NOW,
        reminderPreference = ReminderPreference.ONLY_THE_IMPORTANT_ONES,
        completedEpochDay = 20_000L,
        dismissed = false,
    )

    // ---- Codec round-trip ---------------------------------------------------

    @Test
    fun `answers codec round-trips every field`() {
        assertEquals(full(), PersonalAnswersCodec.decode(PersonalAnswersCodec.encode(full())))
    }

    @Test
    fun `empty answers round-trip to defaults`() {
        val empty = PersonalAnswers()
        assertEquals(empty, PersonalAnswersCodec.decode(PersonalAnswersCodec.encode(empty)))
        assertEquals(empty, PersonalAnswersCodec.decode(null))
        assertEquals(empty, PersonalAnswersCodec.decode(""))
        assertEquals(empty, PersonalAnswersCodec.decode("garbage\nwithout equals"))
    }

    @Test
    fun `unknown keys and values degrade to skipped, never crash`() {
        val decoded = PersonalAnswersCodec.decode(
            "selvane-personal-1\nregularity=from_the_future\nnew_question=whatever\n" +
                "stress=some_stress\nfocus=ease_pms,unknown_focus\ncompleted=not_a_number",
        )
        assertNull(decoded.regularity)
        assertEquals(StressLevel.SOME_STRESS, decoded.stress)
        assertEquals(setOf(PersonalFocus.EASE_PMS), decoded.focus)
        assertNull(decoded.completedEpochDay)
    }

    // ---- Skippable defaults ---------------------------------------------------

    @Test
    fun `skipping everything is a settled, usable state`() {
        val skipped = PersonalAnswers(completedEpochDay = 20_000L)
        assertEquals(0, skipped.answeredCount)
        assertTrue(skipped.settled)
        assertFalse(PersonalAnswers().settled)
        assertTrue(PersonalAnswers(dismissed = true).settled)
        // Plan still reads as a calm default; hints invent nothing.
        val plan = planSummary(skipped, "period")
        assertTrue(plan.size in 3..6, "plan lines: ${plan.size}")
        assertTrue(insightHints(skipped).isEmpty())
    }

    @Test
    fun `question catalog is mode-scoped and every question is skippable`() {
        val period = PersonalizationQuestions.forMode("period")
        val ttc = PersonalizationQuestions.forMode("ttc")
        val pregnancy = PersonalizationQuestions.forMode("pregnancy")
        assertEquals(8, period.size)
        assertEquals(9, ttc.size)
        assertEquals(7, pregnancy.size)
        assertTrue(period.none { it.id == "first_pregnancy" || it.id == "time_trying" })
        assertTrue(ttc.any { it.id == "time_trying" })
        assertTrue(pregnancy.any { it.id == "first_pregnancy" })
        // Unknown mode keys degrade to the shared questions, never crash.
        assertTrue(PersonalizationQuestions.forMode("postpartum").isNotEmpty())
        // Applying an empty selection (skip) clears that answer only.
        val cleared = PersonalizationQuestions.applyAnswer(full(), "stress", emptySet())
        assertNull(cleared.stress)
        assertEquals(Regularity.VARIES_A_LOT, cleared.regularity)
    }

    @Test
    fun `apply and read back selections, including multi-select focus`() {
        var answers = PersonalAnswers()
        answers = PersonalizationQuestions.applyAnswer(
            answers, "focus", setOf("mood_and_calm", "gentle_movement"),
        )
        answers = PersonalizationQuestions.applyAnswer(
            answers, "reminders", setOf("no_reminders"),
        )
        assertEquals(
            setOf(PersonalFocus.MOOD_AND_CALM, PersonalFocus.GENTLE_MOVEMENT),
            answers.focus,
        )
        assertEquals(
            setOf("mood_and_calm", "gentle_movement"),
            PersonalizationQuestions.selectedKeys(answers, "focus"),
        )
        assertEquals(2, answers.answeredCount)
    }

    // ---- Plan summary ---------------------------------------------------------

    @Test
    fun `plan reflects answers and mode`() {
        val periodPlan = planSummary(full(), "period").joinToString(" ")
        assertTrue(periodPlan.contains("ranges"), periodPlan)
        assertTrue(periodPlan.contains("Longer cycles are welcome"), periodPlan)
        assertTrue(periodPlan.contains("Only the important reminders"), periodPlan)

        val ttcPlan = planSummary(full(), "ttc").joinToString(" ")
        assertTrue(ttcPlan.contains("without cheerleading or pressure"), ttcPlan)
        assertTrue(ttcPlan.contains("Estimates are estimates"), ttcPlan)

        val pregnancyPlan = planSummary(full(), "pregnancy").joinToString(" ")
        assertTrue(pregnancyPlan.contains("plain words"), pregnancyPlan)

        // Different answers produce a different plan; no-reminders is honoured.
        val quiet = planSummary(
            PersonalAnswers(reminderPreference = ReminderPreference.NO_REMINDERS), "period",
        ).joinToString(" ")
        assertTrue(quiet.contains("No reminders"), quiet)
        assertNotEquals(periodPlan, quiet)
    }

    @Test
    fun `plan and hints make no medical claims`() {
        val banned = listOf(
            "diagnos", "treat", "cure", "prevent pregnancy", "contracept",
            "you should take", "dosage", "fertility treatment", "guarantee",
        )
        for (mode in listOf("period", "ttc", "pregnancy")) {
            val text = (planSummary(full(), mode) + insightHints(full()))
                .joinToString(" ").lowercase()
            banned.forEach { assertFalse(text.contains(it), "$mode plan contains '$it'") }
        }
    }

    @Test
    fun `hints follow answers and respect no-reminders`() {
        val hints = insightHints(full())
        assertTrue(hints.any { it.contains("ranges and confidence") }, hints.toString())
        assertTrue(hints.any { it.contains("supplement reminder") }, hints.toString())
        assertTrue(hints.any { it.contains("no timelines") }, hints.toString())

        val noReminders = insightHints(
            PersonalAnswers(
                supplements = Supplements.TAKING_SOME,
                reminderPreference = ReminderPreference.NO_REMINDERS,
            ),
        )
        // The supplement hint is about a setting she can choose, phrased as
        // an option; no hint pushes reminders at someone who declined them.
        assertTrue(noReminders.none { it.contains("welcome") }, noReminders.toString())
    }
}

/**
 * Pure-crypto core of AtRest (key passed in) — JVM-testable. The Android
 * Keystore wrapper (AtRest.keyOrNull / migratePlaintextValues) needs a
 * device or instrumented test; AndroidKeyStore does not exist on the JVM.
 */
class AtRestCryptoTest {

    private fun aesKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

    @Test
    fun `encrypt decrypt round-trips and hides plaintext`() {
        val key = aesKey()
        val secret = "regularity=varies_a_lot\nstress=a_lot_lately"
        val envelope = AtRestCrypto.encrypt(secret, key)
        assertTrue(AtRestCrypto.isEncrypted(envelope))
        assertFalse(envelope.contains("varies_a_lot"), "plaintext leaked: $envelope")
        assertEquals(secret, AtRestCrypto.decryptOrNull(envelope, key))
        // Fresh IV per value: same plaintext encrypts differently.
        assertNotEquals(envelope, AtRestCrypto.encrypt(secret, key))
    }

    @Test
    fun `wrong key, tampering and malformed values decrypt to null`() {
        val key = aesKey()
        val envelope = AtRestCrypto.encrypt("answers", key)
        assertNull(AtRestCrypto.decryptOrNull(envelope, aesKey()))
        val tampered = envelope.dropLast(4) + "AAAA"
        assertNull(AtRestCrypto.decryptOrNull(tampered, key))
        assertNull(AtRestCrypto.decryptOrNull("plain:answers", key))
        assertNull(AtRestCrypto.decryptOrNull("enc1:not-base64!!:also-not", key))
        assertNull(AtRestCrypto.decryptOrNull("", key))
        assertFalse(AtRestCrypto.isEncrypted(null))
        assertFalse(AtRestCrypto.isEncrypted("regularity=mostly_regular"))
    }
}
