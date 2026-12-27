package app.cycleoffline.data

import android.content.Context
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit
import java.util.Base64

/**
 * Wave D — postpartum + baby modes: pure logic, state and persistence.
 *
 * Why its own SharedPreferences file: Data.kt is owned by another stream
 * this wave and the Room schema has no postpartum/baby tables yet, so —
 * mirroring the [ExploreModePrefs] pattern (MODE_PRIVATE + runCatching,
 * never crash the UI on a prefs failure) — everything here lives in
 * [PostpartumBabyStore.PREFS_NAME] as one serialized string produced by
 * [PostpartumBabyCodec]. The same codec string is what the integrator
 * embeds in the encrypted backup (see Backup.kt wiring note below), so
 * on-device storage and backup can never drift into two formats.
 *
 * Integrator notes (files this stream does not own):
 * - App.kt: extend `Mode` with POSTPARTUM("postpartum", "Postpartum") and
 *   BABY("baby", "Baby"), or map to/from [SelvaneMode5] via [SelvaneMode5.key].
 *   Every `when (mode)` in Components.kt/Profile.kt/Home.kt then needs the
 *   two new branches (accent, pill label, phase marker, tab set).
 * - Data.kt: add [PostpartumBabyStore.PREFS_NAME] to the prefs list in
 *   `Repository.wipeAllData`, or delete-everything will leave this record
 *   behind (the exact leak class Wave A fixed for other prefs files).
 * - Backup.kt: carry [PostpartumBabyCodec.serialize] output as one
 *   Base64 field in the payload; on restore pass the decoded string to
 *   [PostpartumBabyCodec.deserialize] and [PostpartumBabyStore.save].
 * - Reminders.kt: checkup dates come from [PostpartumMath.checkups];
 *   scheduling them is integrator work, nothing here posts notifications.
 *
 * Content rules honoured throughout: original copy only, no diagnosis or
 * medical claims, loss-sensitive wording on every mode transition, and
 * nothing here leaves the phone (no network, no analytics, no new deps).
 */

// ---------------------------------------------------------------------------
// The five modes and the switch matrix
// ---------------------------------------------------------------------------

/**
 * All five Selvane modes. [key] matches the persisted `Mode.key` strings in
 * App.kt for the existing three, so the integrator can extend that enum
 * with the same keys and old settings keep decoding.
 */
enum class SelvaneMode5(val key: String, val label: String) {
    PERIOD("period", "Period"),
    TTC("ttc", "Trying to conceive"),
    PREGNANCY("pregnancy", "Pregnancy"),
    POSTPARTUM("postpartum", "Postpartum"),
    BABY("baby", "Baby"),
    ;

    companion object {
        fun fromKey(key: String?): SelvaneMode5? = values().firstOrNull { it.key == key }
    }
}

/**
 * Mode switching is a change of lens, never a deletion. Every ordered pair
 * of the five modes is allowed — including same-to-same (a no-op) — and no
 * switch clears cycles, pregnancy history, postpartum logs or baby logs.
 * This is the keep-list promise from the audit ("gentle life-event flows,
 * non-destructive mode switching") extended across all five modes, and it
 * must hold on every entry point, including Profile chips.
 */
object ModeSwitchMatrix {

    /** True for all 25 ordered pairs. Kept as a function so call sites read as a policy check. */
    fun canSwitch(from: SelvaneMode5, to: SelvaneMode5): Boolean = true

    /**
     * Whether switching [from] -> [to] deletes anything. Always false; the
     * UI may state this plainly, and tests pin it for the whole matrix.
     */
    fun deletesDataOnSwitch(from: SelvaneMode5, to: SelvaneMode5): Boolean = false

    /**
     * One gentle sentence shown before/after a switch. Loss-sensitive:
     * leaving pregnancy never assumes a birth happened, entering postpartum
     * or baby never assumes how the pregnancy ended, and every note says
     * the existing record stays. Sentence case, no exclamation.
     */
    fun switchNote(from: SelvaneMode5, to: SelvaneMode5): String {
        if (from == to) return "You are already here. Nothing changes and nothing is deleted."
        return when (to) {
            SelvaneMode5.POSTPARTUM -> when (from) {
                SelvaneMode5.PREGNANCY ->
                    "However this chapter has unfolded, these weeks are for your recovery. " +
                        "Your pregnancy record stays exactly as it is."
                else ->
                    "Postpartum is a quiet place to follow your recovery, day by day. " +
                        "Everything you have logged so far stays."
            }
            SelvaneMode5.BABY -> when (from) {
                SelvaneMode5.PREGNANCY ->
                    "Baby mode keeps feeding, sleep and growth in one calm place. " +
                        "Your pregnancy record stays exactly as it is."
                SelvaneMode5.POSTPARTUM ->
                    "Your recovery record stays, and baby mode adds feeding, sleep and growth beside it."
                else ->
                    "Baby mode keeps feeding, sleep and growth in one calm place. " +
                        "Everything you have logged so far stays."
            }
            SelvaneMode5.PERIOD -> when (from) {
                SelvaneMode5.PREGNANCY ->
                    "Selvane will follow your cycle again, at your pace. " +
                        "Your pregnancy record stays exactly as it is, for as long as you want it here."
                SelvaneMode5.POSTPARTUM, SelvaneMode5.BABY ->
                    "When cycles return, Selvane can follow them again. " +
                        "Your postpartum and baby records stay exactly as they are."
                else ->
                    "Selvane will follow your cycle. Everything you have logged so far stays."
            }
            SelvaneMode5.TTC -> when (from) {
                SelvaneMode5.PREGNANCY ->
                    "Selvane will follow your cycle and fertile window again, at your pace. " +
                        "Your pregnancy record stays exactly as it is, for as long as you want it here."
                SelvaneMode5.POSTPARTUM, SelvaneMode5.BABY ->
                    "Selvane can follow your cycle and fertile window again. " +
                        "Your postpartum and baby records stay exactly as they are."
                else ->
                    "Selvane will follow your cycle and fertile window. " +
                        "Everything you have logged so far stays."
            }
            SelvaneMode5.PREGNANCY ->
                "Selvane will follow the pregnancy week by week. " +
                    "Everything you have logged so far stays."
        }
    }
}

// ---------------------------------------------------------------------------
// Postpartum state
// ---------------------------------------------------------------------------

/** Bleeding as she would describe it, lightest first. A log, not an assessment. */
enum class BleedingLevel(val key: String, val label: String) {
    NONE("none", "None"),
    SPOTTING("spotting", "Spotting"),
    LIGHT("light", "Light"),
    MEDIUM("medium", "Medium"),
    HEAVY("heavy", "Heavy"),
    ;

    companion object {
        fun fromKey(key: String?): BleedingLevel? = values().firstOrNull { it.key == key }
    }
}

/** Mood in her own words. "Not sure" is a real answer in these weeks. */
enum class PostpartumMood(val key: String, val label: String) {
    LOW("low", "Low"),
    TENDER("tender", "Tender"),
    STEADY("steady", "Steady"),
    BRIGHT("bright", "Bright"),
    NOT_SURE("not_sure", "Not sure"),
    ;

    companion object {
        fun fromKey(key: String?): PostpartumMood? = values().firstOrNull { it.key == key }
    }
}

/** One day of postpartum logging. Every field optional; a partial day is still a record. */
data class PostpartumDayLog(
    val dateEpochDay: Long,
    val bleeding: BleedingLevel? = null,
    val mood: PostpartumMood? = null,
    val sleepHours: Float? = null,
    val feedingCount: Int? = null,
    val note: String? = null,
) {
    /** Out-of-range values degrade to null/absent, never to a confident wrong number. */
    fun sanitized(): PostpartumDayLog = copy(
        sleepHours = sleepHours?.takeIf { it in 0f..24f },
        feedingCount = feedingCount?.takeIf { it in 0..40 },
        note = note?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
    )

    val isEmpty: Boolean
        get() = bleeding == null && mood == null && sleepHours == null &&
            feedingCount == null && note.isNullOrBlank()
}

/**
 * Postpartum record. [birthEpochDay] is the day the pregnancy ended in a
 * birth, as she chooses to record it; null means not set yet and the UI
 * asks gently instead of inventing a day count.
 */
data class PostpartumState(
    val birthEpochDay: Long? = null,
    val logs: List<PostpartumDayLog> = emptyList(),
) {
    fun logFor(date: LocalDate): PostpartumDayLog? =
        logs.firstOrNull { it.dateEpochDay == date.toEpochDay() }

    /** Insert or replace one day's log; an emptied log is removed rather than stored blank. */
    fun withLog(log: PostpartumDayLog): PostpartumState {
        val clean = log.sanitized()
        val rest = logs.filterNot { it.dateEpochDay == clean.dateEpochDay }
        val next = if (clean.isEmpty) rest else rest + clean
        return copy(logs = next.sortedBy { it.dateEpochDay })
    }
}

/** A gentle suggestion to see a clinician around a given postpartum day. */
data class CheckupSuggestion(
    val postpartumDay: Int,
    val date: LocalDate,
    val title: String,
    val body: String,
)

object PostpartumMath {

    /** The recovery arc Selvane writes daily notes for: days 1 to 41. */
    const val ARC_DAYS: Int = 41

    /** Days (1-based, birth day = day 1) when a check-in is commonly suggested. */
    val CHECKUP_DAYS: List<Int> = listOf(7, 21, 42)

    /**
     * Postpartum day number for [today]: the birth day itself is day 1.
     * Null when [today] is before the birth date — no negative day counts,
     * no invented numbers. Values past [ARC_DAYS] keep counting (42, 43…)
     * so the record stays truthful after the daily-note arc ends.
     */
    fun dayNumber(birthDate: LocalDate, today: LocalDate): Int? {
        val elapsed = ChronoUnit.DAYS.between(birthDate, today)
        return if (elapsed < 0) null else (elapsed + 1).toInt()
    }

    fun isWithinArc(day: Int): Boolean = day in 1..ARC_DAYS

    /** 0f..1f through the 41-day arc, clamped; for the moon/ring, not for judgement. */
    fun arcProgress(day: Int): Float =
        if (day <= 1) 0f else ((day - 1).toFloat() / (ARC_DAYS - 1)).coerceIn(0f, 1f)

    /**
     * Suggested check-in dates from the birth date. Wording stays a
     * suggestion to discuss with her own clinician — Selvane does not
     * assess recovery, and sooner is always an option if she is worried.
     */
    fun checkups(birthDate: LocalDate): List<CheckupSuggestion> = CHECKUP_DAYS.map { day ->
        val date = birthDate.plusDays((day - 1).toLong())
        when (day) {
            7 -> CheckupSuggestion(
                postpartumDay = day,
                date = date,
                title = "Around day 7, a first check-in",
                body = "Many clinicians like to see you in the first week or so, " +
                    "to hear how feeding, sleep and healing are going. " +
                    "If anything feels wrong before then, contact your clinician sooner.",
            )
            21 -> CheckupSuggestion(
                postpartumDay = day,
                date = date,
                title = "Around day 21, a midway check-in",
                body = "A good moment to talk through mood, sleep and how your body is feeling. " +
                    "Bring your notes from Selvane if that helps the conversation.",
            )
            else -> CheckupSuggestion(
                postpartumDay = day,
                date = date,
                title = "Around day 42, the six-week visit",
                body = "The visit many care plans end the postpartum chapter with. " +
                    "It is a chance to ask about anything still on your mind, " +
                    "including when cycles and contraception matter to you again.",
            )
        }
    }

    /** The next suggested check-in on or after [today], or null once all three have passed. */
    fun nextCheckup(birthDate: LocalDate, today: LocalDate): CheckupSuggestion? =
        checkups(birthDate).firstOrNull { !it.date.isBefore(today) }
}

// ---------------------------------------------------------------------------
// Baby state
// ---------------------------------------------------------------------------

/** One day of baby logging, as counts she can tap rather than timers she must run. */
data class BabyDayLog(
    val dateEpochDay: Long,
    val feedingCount: Int? = null,
    val sleepHours: Float? = null,
    val wetDiapers: Int? = null,
    val dirtyDiapers: Int? = null,
    val note: String? = null,
) {
    fun sanitized(): BabyDayLog = copy(
        feedingCount = feedingCount?.takeIf { it in 0..40 },
        sleepHours = sleepHours?.takeIf { it in 0f..24f },
        wetDiapers = wetDiapers?.takeIf { it in 0..30 },
        dirtyDiapers = dirtyDiapers?.takeIf { it in 0..30 },
        note = note?.trim()?.take(500)?.takeIf { it.isNotEmpty() },
    )

    val isEmpty: Boolean
        get() = feedingCount == null && sleepHours == null && wetDiapers == null &&
            dirtyDiapers == null && note.isNullOrBlank()
}

/** A growth measurement she recorded. Either value may stand alone. */
data class GrowthEntry(
    val dateEpochDay: Long,
    val weightKg: Double? = null,
    val lengthCm: Double? = null,
) {
    fun sanitized(): GrowthEntry = copy(
        weightKg = weightKg?.takeIf { it in 0.3..40.0 },
        lengthCm = lengthCm?.takeIf { it in 20.0..140.0 },
    )

    val isEmpty: Boolean get() = weightKg == null && lengthCm == null
}

/**
 * One milestone in the catalog. [gentleRange] is deliberately a wide,
 * ordinary-language window, and [note] says plainly that pace varies —
 * these are prompts for noticing, never a test a baby can fail.
 */
data class Milestone(
    val id: String,
    val label: String,
    val gentleRange: String,
    val note: String,
)

/** A milestone she has noticed, with the day she noticed it if she recorded one. */
data class MilestoneMark(
    val milestoneId: String,
    val dateEpochDay: Long? = null,
)

/**
 * Original milestone catalog, written for Selvane. Ranges are broad and
 * qualitative on purpose; the UI pairs the list with clinician copy
 * ("your clinician knows your baby; ask them about anything you wonder
 * about") rather than any assessment of its own.
 */
object MilestoneCatalog {
    val all: List<Milestone> = listOf(
        Milestone(
            "first_smile", "First social smile",
            "Often somewhere in the first two months",
            "A smile that answers yours. It may come and go at first.",
        ),
        Milestone(
            "head_steady", "Holds head steadier",
            "Often somewhere in months two to four",
            "Short, supported moments count. Tummy time in small doses helps many babies practise.",
        ),
        Milestone(
            "cooing", "Coos and babbles back",
            "Often somewhere in months two to five",
            "Sounds offered in reply to your voice, in whatever language home speaks.",
        ),
        Milestone(
            "rolls_over", "Rolls over",
            "Often somewhere in months three to six",
            "One direction usually comes before the other, sometimes weeks apart.",
        ),
        Milestone(
            "reaches_grasps", "Reaches and grasps",
            "Often somewhere in months three to six",
            "Hands find toys, cloth, and your hair with equal enthusiasm.",
        ),
        Milestone(
            "sits_supported", "Sits with support",
            "Often somewhere in months four to seven",
            "Propped and wobbly is still sitting practice.",
        ),
        Milestone(
            "first_foods", "Tastes first foods",
            "Often somewhere around the middle of the first year",
            "Your clinician can help you choose the moment that suits your baby.",
        ),
        Milestone(
            "sits_alone", "Sits without support",
            "Often somewhere in months five to eight",
            "A cushion nearby is a kindness while balance is new.",
        ),
        Milestone(
            "crawls_moves", "Crawls or finds another way to move",
            "Often somewhere in months six to ten",
            "Rolling, shuffling and scooting are all ways of getting there.",
        ),
        Milestone(
            "first_word_sounds", "First word-like sounds",
            "Often somewhere in months seven to twelve",
            "Mama, baba, dada — sounds with meaning arrive in their own order.",
        ),
        Milestone(
            "pulls_to_stand", "Pulls up to stand",
            "Often somewhere in months eight to twelve",
            "Furniture becomes a climbing frame. Bare feet grip well indoors.",
        ),
        Milestone(
            "first_steps", "First steps",
            "Often somewhere around the first birthday, before or after",
            "A few steps, then sitting down to think about it, is a classic beginning.",
        ),
    )

    fun byId(id: String): Milestone? = all.firstOrNull { it.id == id }
}

/** Baby record. Name and birth date are hers to add, change or leave blank. */
data class BabyState(
    val name: String = "",
    val birthEpochDay: Long? = null,
    val logs: List<BabyDayLog> = emptyList(),
    val growth: List<GrowthEntry> = emptyList(),
    val milestones: List<MilestoneMark> = emptyList(),
) {
    fun logFor(date: LocalDate): BabyDayLog? =
        logs.firstOrNull { it.dateEpochDay == date.toEpochDay() }

    fun withLog(log: BabyDayLog): BabyState {
        val clean = log.sanitized()
        val rest = logs.filterNot { it.dateEpochDay == clean.dateEpochDay }
        val next = if (clean.isEmpty) rest else rest + clean
        return copy(logs = next.sortedBy { it.dateEpochDay })
    }

    /** Insert or replace the growth entry for its date; emptied entries are removed. */
    fun withGrowth(entry: GrowthEntry): BabyState {
        val clean = entry.sanitized()
        val rest = growth.filterNot { it.dateEpochDay == clean.dateEpochDay }
        val next = if (clean.isEmpty) rest else rest + clean
        return copy(growth = next.sortedBy { it.dateEpochDay })
    }

    fun latestGrowth(): GrowthEntry? = growth.maxByOrNull { it.dateEpochDay }

    fun isMilestoneMarked(id: String): Boolean = milestones.any { it.milestoneId == id }

    /** Mark or unmark a milestone. Unmarking removes only the mark, nothing else. */
    fun withMilestone(id: String, marked: Boolean, date: LocalDate? = null): BabyState {
        val rest = milestones.filterNot { it.milestoneId == id }
        val next = if (marked) {
            rest + MilestoneMark(id, date?.toEpochDay())
        } else {
            rest
        }
        return copy(milestones = next)
    }
}

object BabyMath {

    /** Whole days old; the birth day is 0 days old. Null before the birth date. */
    fun ageDays(birthDate: LocalDate, today: LocalDate): Int? {
        val days = ChronoUnit.DAYS.between(birthDate, today)
        return if (days < 0) null else days.toInt()
    }

    /** Completed weeks of age, or null before the birth date. */
    fun ageWeeks(birthDate: LocalDate, today: LocalDate): Int? =
        ageDays(birthDate, today)?.div(7)

    /**
     * Calm age label: days in the first fortnight, weeks to about three
     * months, then months (with weeks while they still feel meaningful),
     * then years and months. Null before the birth date.
     */
    fun ageLabel(birthDate: LocalDate, today: LocalDate): String? {
        val days = ageDays(birthDate, today) ?: return null
        val period = Period.between(birthDate, today)
        return when {
            days == 0 -> "Born today"
            days == 1 -> "1 day old"
            days < 14 -> "$days days old"
            days < 84 -> {
                val weeks = days / 7
                if (weeks == 1) "1 week old" else "$weeks weeks old"
            }
            period.years < 1 -> {
                val months = period.months
                val weeks = period.days / 7
                buildString {
                    append(if (months == 1) "1 month" else "$months months")
                    if (weeks > 0) append(if (weeks == 1) ", 1 week" else ", $weeks weeks")
                    append(" old")
                }
            }
            else -> {
                val years = period.years
                val months = period.months
                buildString {
                    append(if (years == 1) "1 year" else "$years years")
                    if (months > 0) append(if (months == 1) ", 1 month" else ", $months months")
                    append(" old")
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Combined record, codec (storage + backup), and the prefs store
// ---------------------------------------------------------------------------

/** Everything Wave D owns, as one value the integrator can hoist in state. */
data class PostpartumBabyData(
    val postpartum: PostpartumState = PostpartumState(),
    val baby: BabyState = BabyState(),
)

/**
 * Line codec in the same spirit as the backup payload in Backup.kt:
 * tab-separated UTF-8 lines, free text Base64 so names and notes survive
 * verbatim, unknown or malformed lines skipped rather than fatal.
 *
 * Format v1:
 * ```
 * SELVANE-POSTPARTUM-BABY-1
 * postpartum_birth\t<epochDay or ->
 * postpartum_log\t<epochDay>\t<bleedingKey or ->\t<moodKey or ->\t<sleepHours or ->\t<feedingCount or ->\t<noteB64 or ->
 * baby_name\t<nameB64>
 * baby_birth\t<epochDay or ->
 * baby_log\t<epochDay>\t<feedingCount or ->\t<sleepHours or ->\t<wet or ->\t<dirty or ->\t<noteB64 or ->
 * baby_growth\t<epochDay>\t<weightKg or ->\t<lengthCm or ->
 * baby_milestone\t<milestoneId>\t<epochDay or ->
 * ```
 * Backup wiring: embed [serialize] output as a single Base64 field inside
 * the encrypted payload; restore via [deserialize]. A null return means
 * "not our format" and the caller keeps whatever it already has.
 */
object PostpartumBabyCodec {
    const val HEADER: String = "SELVANE-POSTPARTUM-BABY-1"
    private const val NONE: String = "-"

    fun serialize(data: PostpartumBabyData): String = buildString {
        appendLine(HEADER)
        appendLine("postpartum_birth\t${data.postpartum.birthEpochDay ?: NONE}")
        data.postpartum.logs.sortedBy { it.dateEpochDay }.forEach { log ->
            val clean = log.sanitized()
            appendLine(
                listOf(
                    "postpartum_log",
                    clean.dateEpochDay.toString(),
                    clean.bleeding?.key ?: NONE,
                    clean.mood?.key ?: NONE,
                    clean.sleepHours?.toString() ?: NONE,
                    clean.feedingCount?.toString() ?: NONE,
                    clean.note?.let { encodeText(it) } ?: NONE,
                ).joinToString("\t"),
            )
        }
        appendLine("baby_name\t${encodeText(data.baby.name.take(60))}")
        appendLine("baby_birth\t${data.baby.birthEpochDay ?: NONE}")
        data.baby.logs.sortedBy { it.dateEpochDay }.forEach { log ->
            val clean = log.sanitized()
            appendLine(
                listOf(
                    "baby_log",
                    clean.dateEpochDay.toString(),
                    clean.feedingCount?.toString() ?: NONE,
                    clean.sleepHours?.toString() ?: NONE,
                    clean.wetDiapers?.toString() ?: NONE,
                    clean.dirtyDiapers?.toString() ?: NONE,
                    clean.note?.let { encodeText(it) } ?: NONE,
                ).joinToString("\t"),
            )
        }
        data.baby.growth.sortedBy { it.dateEpochDay }.forEach { entry ->
            val clean = entry.sanitized()
            if (!clean.isEmpty) {
                appendLine(
                    listOf(
                        "baby_growth",
                        clean.dateEpochDay.toString(),
                        clean.weightKg?.toString() ?: NONE,
                        clean.lengthCm?.toString() ?: NONE,
                    ).joinToString("\t"),
                )
            }
        }
        data.baby.milestones.forEach { mark ->
            appendLine("baby_milestone\t${mark.milestoneId}\t${mark.dateEpochDay ?: NONE}")
        }
    }.trimEnd()

    fun deserialize(text: String): PostpartumBabyData? {
        val lines = text.trim().lines().map { it.trimEnd() }.filter { it.isNotEmpty() }
        if (lines.isEmpty() || lines[0].trim() != HEADER) return null

        var postpartumBirth: Long? = null
        val postpartumLogs = mutableListOf<PostpartumDayLog>()
        var babyName = ""
        var babyBirth: Long? = null
        val babyLogs = mutableListOf<BabyDayLog>()
        val growth = mutableListOf<GrowthEntry>()
        val milestones = mutableListOf<MilestoneMark>()

        lines.drop(1).forEach { line ->
            val parts = line.split("\t")
            runCatching {
                when (parts[0]) {
                    "postpartum_birth" -> postpartumBirth = parts.getOrNull(1)?.toLongOrNull()
                    "postpartum_log" -> {
                        val day = parts.getOrNull(1)?.toLongOrNull() ?: return@runCatching
                        postpartumLogs += PostpartumDayLog(
                            dateEpochDay = day,
                            bleeding = BleedingLevel.fromKey(parts.getOrNull(2)),
                            mood = PostpartumMood.fromKey(parts.getOrNull(3)),
                            sleepHours = parts.getOrNull(4)?.toFloatOrNull(),
                            feedingCount = parts.getOrNull(5)?.toIntOrNull(),
                            note = decodeText(parts.getOrNull(6)),
                        ).sanitized()
                    }
                    "baby_name" -> babyName = decodeText(parts.getOrNull(1))?.take(60) ?: ""
                    "baby_birth" -> babyBirth = parts.getOrNull(1)?.toLongOrNull()
                    "baby_log" -> {
                        val day = parts.getOrNull(1)?.toLongOrNull() ?: return@runCatching
                        babyLogs += BabyDayLog(
                            dateEpochDay = day,
                            feedingCount = parts.getOrNull(2)?.toIntOrNull(),
                            sleepHours = parts.getOrNull(3)?.toFloatOrNull(),
                            wetDiapers = parts.getOrNull(4)?.toIntOrNull(),
                            dirtyDiapers = parts.getOrNull(5)?.toIntOrNull(),
                            note = decodeText(parts.getOrNull(6)),
                        ).sanitized()
                    }
                    "baby_growth" -> {
                        val day = parts.getOrNull(1)?.toLongOrNull() ?: return@runCatching
                        val entry = GrowthEntry(
                            dateEpochDay = day,
                            weightKg = parts.getOrNull(2)?.toDoubleOrNull(),
                            lengthCm = parts.getOrNull(3)?.toDoubleOrNull(),
                        ).sanitized()
                        if (!entry.isEmpty) growth += entry
                    }
                    "baby_milestone" -> {
                        val id = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
                            ?: return@runCatching
                        milestones += MilestoneMark(id, parts.getOrNull(2)?.toLongOrNull())
                    }
                    else -> Unit // Unknown line from a newer version: skip, keep the rest.
                }
            }
        }

        return PostpartumBabyData(
            postpartum = PostpartumState(
                birthEpochDay = postpartumBirth,
                logs = postpartumLogs
                    .filterNot { it.isEmpty }
                    .distinctBy { it.dateEpochDay }
                    .sortedBy { it.dateEpochDay },
            ),
            baby = BabyState(
                name = babyName,
                birthEpochDay = babyBirth,
                logs = babyLogs
                    .filterNot { it.isEmpty }
                    .distinctBy { it.dateEpochDay }
                    .sortedBy { it.dateEpochDay },
                growth = growth
                    .distinctBy { it.dateEpochDay }
                    .sortedBy { it.dateEpochDay },
                milestones = milestones.distinctBy { it.milestoneId },
            ),
        )
    }

    private fun encodeText(text: String): String =
        Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8))

    private fun decodeText(value: String?): String? {
        if (value.isNullOrEmpty() || value == NONE) return null
        return runCatching {
            String(Base64.getDecoder().decode(value), Charsets.UTF_8)
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }
}

/**
 * On-device store, mirroring [ExploreModePrefs]: MODE_PRIVATE prefs,
 * runCatching everywhere, a prefs failure degrades to an empty record
 * rather than a crash. One key holds the whole [PostpartumBabyCodec]
 * string, so storage and backup share one format.
 *
 * Integrator: add [PREFS_NAME] to the wipe list in
 * `Repository.wipeAllData` (Data.kt) so delete-everything covers it.
 */
object PostpartumBabyStore {
    const val PREFS_NAME: String = "selvane_postpartum_baby"
    private const val KEY: String = "record_v1"

    fun load(context: Context): PostpartumBabyData = runCatching {
        val text = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY, null)
        text?.let { PostpartumBabyCodec.deserialize(it) } ?: PostpartumBabyData()
    }.getOrDefault(PostpartumBabyData())

    fun save(context: Context, data: PostpartumBabyData) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY, PostpartumBabyCodec.serialize(data))
                .apply()
        }
    }

    fun clear(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().clear().apply()
        }
    }
}
