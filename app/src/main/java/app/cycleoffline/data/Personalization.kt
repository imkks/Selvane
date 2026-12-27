package app.cycleoffline.data

import android.content.Context

/**
 * Optional personalization questionnaire (Wave F, audit gap #9).
 *
 * Selvane's 1-screen start stays exactly as it is. After she has seen first
 * value (Home), she may answer up to ten gentle questions — every one
 * skippable, none required, no funnel, no dark patterns: skipping is as
 * easy as answering, "prefer not to say" is offered where the topic is
 * tender, and nothing here is a medical claim or a diagnosis. Answers only
 * tune what Selvane already does on this phone: which insights it tries
 * first, how reminders are worded and timed, and what the setup checklist
 * suggests. Nothing leaves the phone; answers are stored encrypted at rest
 * (see AtRest.kt) in their own prefs file.
 *
 * Mode is passed as its persisted key ("period" / "ttc" / "pregnancy",
 * Mode.key in ui/App.kt) so the data layer does not depend on the UI layer.
 * Unknown keys degrade to period behaviour, never a crash.
 */

// ---- Answer vocabularies (stable persisted keys — never rename) -----------

enum class Regularity(val key: String) {
    MOSTLY_REGULAR("mostly_regular"),
    VARIES_A_LITTLE("varies_a_little"),
    VARIES_A_LOT("varies_a_lot"),
    NOT_SURE("not_sure"),
    PREFER_NOT_TO_SAY("prefer_not_to_say");

    companion object {
        fun fromKey(key: String?): Regularity? = entries.firstOrNull { it.key == key }
    }
}

enum class CycleLengthRange(val key: String) {
    UNDER_24("under_24"),
    DAYS_24_28("days_24_28"),
    DAYS_29_35("days_29_35"),
    OVER_35("over_35"),
    NOT_SURE("not_sure");

    companion object {
        fun fromKey(key: String?): CycleLengthRange? = entries.firstOrNull { it.key == key }
    }
}

enum class StressLevel(val key: String) {
    MOSTLY_CALM("mostly_calm"),
    SOME_STRESS("some_stress"),
    A_LOT_LATELY("a_lot_lately"),
    PREFER_NOT_TO_SAY("prefer_not_to_say");

    companion object {
        fun fromKey(key: String?): StressLevel? = entries.firstOrNull { it.key == key }
    }
}

enum class Supplements(val key: String) {
    TAKING_SOME("taking_some"),
    THINKING_ABOUT_IT("thinking_about_it"),
    NOT_FOR_ME("not_for_me"),
    PREFER_NOT_TO_SAY("prefer_not_to_say");

    companion object {
        fun fromKey(key: String?): Supplements? = entries.firstOrNull { it.key == key }
    }
}

enum class FirstPregnancy(val key: String) {
    FIRST("first"),
    NOT_FIRST("not_first"),
    PREFER_NOT_TO_SAY("prefer_not_to_say");

    companion object {
        fun fromKey(key: String?): FirstPregnancy? = entries.firstOrNull { it.key == key }
    }
}

enum class TimeTrying(val key: String) {
    JUST_STARTING("just_starting"),
    A_FEW_MONTHS("a_few_months"),
    SIX_TO_TWELVE_MONTHS("six_to_twelve_months"),
    OVER_A_YEAR("over_a_year"),
    PREFER_NOT_TO_SAY("prefer_not_to_say");

    companion object {
        fun fromKey(key: String?): TimeTrying? = entries.firstOrNull { it.key == key }
    }
}

/** What she would like Selvane to lean toward. Multi-select, all optional. */
enum class PersonalFocus(val key: String) {
    UNDERSTAND_MY_CYCLE("understand_my_cycle"),
    EASE_PMS("ease_pms"),
    TRYING_TO_CONCEIVE("trying_to_conceive"),
    PREGNANCY_WEEK_BY_WEEK("pregnancy_week_by_week"),
    SLEEP_AND_REST("sleep_and_rest"),
    MOOD_AND_CALM("mood_and_calm"),
    GENTLE_MOVEMENT("gentle_movement");

    companion object {
        fun fromKey(key: String?): PersonalFocus? = entries.firstOrNull { it.key == key }
    }
}

enum class SleepPattern(val key: String) {
    SLEEPING_WELL("sleeping_well"),
    UNEVEN("uneven"),
    STRUGGLING("struggling"),
    PREFER_NOT_TO_SAY("prefer_not_to_say");

    companion object {
        fun fromKey(key: String?): SleepPattern? = entries.firstOrNull { it.key == key }
    }
}

enum class MovementLevel(val key: String) {
    MOST_DAYS("most_days"),
    A_FEW_TIMES_A_WEEK("a_few_times_a_week"),
    RARELY_RIGHT_NOW("rarely_right_now"),
    PREFER_NOT_TO_SAY("prefer_not_to_say");

    companion object {
        fun fromKey(key: String?): MovementLevel? = entries.firstOrNull { it.key == key }
    }
}

enum class ReminderPreference(val key: String) {
    GENTLE_NUDGES("gentle_nudges"),
    ONLY_THE_IMPORTANT_ONES("only_the_important_ones"),
    NO_REMINDERS("no_reminders"),
    DECIDE_LATER("decide_later");

    companion object {
        fun fromKey(key: String?): ReminderPreference? = entries.firstOrNull { it.key == key }
    }
}

/**
 * Her answers. Every field is nullable: null means skipped or not asked,
 * and every consumer must behave well with all-null (the skippable
 * default). [completedEpochDay] is set when she finishes or skips the
 * whole pass, so Home never nags her to do it again; [dismissed] records
 * "not now" from the checklist card with the same effect.
 */
data class PersonalAnswers(
    val regularity: Regularity? = null,
    val cycleLengthRange: CycleLengthRange? = null,
    val stress: StressLevel? = null,
    val supplements: Supplements? = null,
    val firstPregnancy: FirstPregnancy? = null,
    val timeTrying: TimeTrying? = null,
    val focus: Set<PersonalFocus> = emptySet(),
    val sleep: SleepPattern? = null,
    val movement: MovementLevel? = null,
    val reminderPreference: ReminderPreference? = null,
    val completedEpochDay: Long? = null,
    val dismissed: Boolean = false,
) {
    /** How many questions she actually answered (focus counts once). */
    val answeredCount: Int
        get() = listOfNotNull(
            regularity, cycleLengthRange, stress, supplements, firstPregnancy,
            timeTrying, sleep, movement, reminderPreference,
        ).size + if (focus.isEmpty()) 0 else 1

    /** True once the pass is finished, skipped wholesale, or dismissed. */
    val settled: Boolean get() = completedEpochDay != null || dismissed
}

// ---- Question catalog -------------------------------------------------------

/** One selectable answer in the questionnaire UI. [key] is the enum key. */
data class PersonalOption(val key: String, val label: String)

/**
 * One questionnaire step. [modes] holds Mode keys the question applies to;
 * empty means every mode. Copy is original, sentence case, and makes no
 * medical claim — questions ask about her experience, never diagnose it.
 */
data class PersonalQuestion(
    val id: String,
    val prompt: String,
    val helper: String,
    val options: List<PersonalOption>,
    val multiSelect: Boolean = false,
    val modes: Set<String> = emptySet(),
) {
    fun appliesTo(modeKey: String): Boolean = modes.isEmpty() || modeKey in modes
}

object PersonalizationQuestions {
    const val MODE_PERIOD = "period"
    const val MODE_TTC = "ttc"
    const val MODE_PREGNANCY = "pregnancy"

    val all: List<PersonalQuestion> = listOf(
        PersonalQuestion(
            id = "regularity",
            prompt = "How regular does your cycle feel?",
            helper = "A rough sense is plenty. Selvane learns from what you log, and estimates stay estimates.",
            options = listOf(
                PersonalOption(Regularity.MOSTLY_REGULAR.key, "Mostly regular"),
                PersonalOption(Regularity.VARIES_A_LITTLE.key, "It varies a little"),
                PersonalOption(Regularity.VARIES_A_LOT.key, "It varies a lot"),
                PersonalOption(Regularity.NOT_SURE.key, "I'm not sure yet"),
                PersonalOption(Regularity.PREFER_NOT_TO_SAY.key, "Prefer not to say"),
            ),
            modes = setOf(MODE_PERIOD, MODE_TTC),
        ),
        PersonalQuestion(
            id = "cycle_length",
            prompt = "About how long is your cycle, most months?",
            helper = "From the first day of one period to the first day of the next. Skip it if you're unsure — logging will teach Selvane.",
            options = listOf(
                PersonalOption(CycleLengthRange.UNDER_24.key, "Under 24 days"),
                PersonalOption(CycleLengthRange.DAYS_24_28.key, "24 to 28 days"),
                PersonalOption(CycleLengthRange.DAYS_29_35.key, "29 to 35 days"),
                PersonalOption(CycleLengthRange.OVER_35.key, "Over 35 days"),
                PersonalOption(CycleLengthRange.NOT_SURE.key, "Not sure"),
            ),
            modes = setOf(MODE_PERIOD, MODE_TTC),
        ),
        PersonalQuestion(
            id = "focus",
            prompt = "What would you like Selvane to lean toward?",
            helper = "Pick any that fit, or none. This only changes what surfaces first on Home.",
            options = listOf(
                PersonalOption(PersonalFocus.UNDERSTAND_MY_CYCLE.key, "Understanding my cycle"),
                PersonalOption(PersonalFocus.EASE_PMS.key, "Easing the days before my period"),
                PersonalOption(PersonalFocus.TRYING_TO_CONCEIVE.key, "Trying to conceive"),
                PersonalOption(PersonalFocus.PREGNANCY_WEEK_BY_WEEK.key, "Pregnancy, week by week"),
                PersonalOption(PersonalFocus.SLEEP_AND_REST.key, "Sleep and rest"),
                PersonalOption(PersonalFocus.MOOD_AND_CALM.key, "Mood and calm"),
                PersonalOption(PersonalFocus.GENTLE_MOVEMENT.key, "Gentle movement"),
            ),
            multiSelect = true,
        ),
        PersonalQuestion(
            id = "stress",
            prompt = "How has stress been lately?",
            helper = "Only so check-ins and insights can be gentler when life is full. Nothing is scored.",
            options = listOf(
                PersonalOption(StressLevel.MOSTLY_CALM.key, "Mostly calm"),
                PersonalOption(StressLevel.SOME_STRESS.key, "Some stress"),
                PersonalOption(StressLevel.A_LOT_LATELY.key, "A lot lately"),
                PersonalOption(StressLevel.PREFER_NOT_TO_SAY.key, "Prefer not to say"),
            ),
        ),
        PersonalQuestion(
            id = "sleep",
            prompt = "How is your sleep, most nights?",
            helper = "Selvane can keep evenings quieter and surface rest ideas first.",
            options = listOf(
                PersonalOption(SleepPattern.SLEEPING_WELL.key, "Sleeping well"),
                PersonalOption(SleepPattern.UNEVEN.key, "Uneven"),
                PersonalOption(SleepPattern.STRUGGLING.key, "Struggling"),
                PersonalOption(SleepPattern.PREFER_NOT_TO_SAY.key, "Prefer not to say"),
            ),
        ),
        PersonalQuestion(
            id = "movement",
            prompt = "How much movement fits your days right now?",
            helper = "No targets and no streaks to break — just so suggestions match your real life.",
            options = listOf(
                PersonalOption(MovementLevel.MOST_DAYS.key, "Most days"),
                PersonalOption(MovementLevel.A_FEW_TIMES_A_WEEK.key, "A few times a week"),
                PersonalOption(MovementLevel.RARELY_RIGHT_NOW.key, "Rarely right now"),
                PersonalOption(MovementLevel.PREFER_NOT_TO_SAY.key, "Prefer not to say"),
            ),
        ),
        PersonalQuestion(
            id = "supplements",
            prompt = "Are supplements part of your routine?",
            helper = "Selvane can offer a quiet daily reminder if you'd like one. It never recommends products.",
            options = listOf(
                PersonalOption(Supplements.TAKING_SOME.key, "Yes, I take some"),
                PersonalOption(Supplements.THINKING_ABOUT_IT.key, "Thinking about it"),
                PersonalOption(Supplements.NOT_FOR_ME.key, "Not for me"),
                PersonalOption(Supplements.PREFER_NOT_TO_SAY.key, "Prefer not to say"),
            ),
        ),
        PersonalQuestion(
            id = "first_pregnancy",
            prompt = "Is this your first pregnancy?",
            helper = "So week-by-week notes can explain more, or less, as suits you.",
            options = listOf(
                PersonalOption(FirstPregnancy.FIRST.key, "Yes, my first"),
                PersonalOption(FirstPregnancy.NOT_FIRST.key, "Not my first"),
                PersonalOption(FirstPregnancy.PREFER_NOT_TO_SAY.key, "Prefer not to say"),
            ),
            modes = setOf(MODE_PREGNANCY),
        ),
        PersonalQuestion(
            id = "time_trying",
            prompt = "How long have you been trying?",
            helper = "Only so Selvane's tone matches where you are. There is no timeline here, and no judgement.",
            options = listOf(
                PersonalOption(TimeTrying.JUST_STARTING.key, "Just starting"),
                PersonalOption(TimeTrying.A_FEW_MONTHS.key, "A few months"),
                PersonalOption(TimeTrying.SIX_TO_TWELVE_MONTHS.key, "Six to twelve months"),
                PersonalOption(TimeTrying.OVER_A_YEAR.key, "Over a year"),
                PersonalOption(TimeTrying.PREFER_NOT_TO_SAY.key, "Prefer not to say"),
            ),
            modes = setOf(MODE_TTC),
        ),
        PersonalQuestion(
            id = "reminders",
            prompt = "How do reminders feel to you?",
            helper = "You can change this any time in Profile. Selvane never sends anything off this phone.",
            options = listOf(
                PersonalOption(ReminderPreference.GENTLE_NUDGES.key, "Gentle nudges are welcome"),
                PersonalOption(ReminderPreference.ONLY_THE_IMPORTANT_ONES.key, "Only the important ones"),
                PersonalOption(ReminderPreference.NO_REMINDERS.key, "No reminders, thanks"),
                PersonalOption(ReminderPreference.DECIDE_LATER.key, "I'll decide later"),
            ),
        ),
    )

    /** Questions for a mode, in ask order. period sees 8, TTC 9, pregnancy 7. */
    fun forMode(modeKey: String): List<PersonalQuestion> =
        all.filter { it.appliesTo(modeKey) }

    /** Apply one answer (by question id + option keys) to [answers]. */
    fun applyAnswer(
        answers: PersonalAnswers,
        questionId: String,
        selectedKeys: Set<String>,
    ): PersonalAnswers {
        val first = selectedKeys.firstOrNull()
        return when (questionId) {
            "regularity" -> answers.copy(regularity = Regularity.fromKey(first))
            "cycle_length" -> answers.copy(cycleLengthRange = CycleLengthRange.fromKey(first))
            "focus" -> answers.copy(
                focus = selectedKeys.mapNotNull { PersonalFocus.fromKey(it) }.toSet(),
            )
            "stress" -> answers.copy(stress = StressLevel.fromKey(first))
            "sleep" -> answers.copy(sleep = SleepPattern.fromKey(first))
            "movement" -> answers.copy(movement = MovementLevel.fromKey(first))
            "supplements" -> answers.copy(supplements = Supplements.fromKey(first))
            "first_pregnancy" -> answers.copy(firstPregnancy = FirstPregnancy.fromKey(first))
            "time_trying" -> answers.copy(timeTrying = TimeTrying.fromKey(first))
            "reminders" -> answers.copy(reminderPreference = ReminderPreference.fromKey(first))
            else -> answers
        }
    }

    /** Currently selected option keys for [questionId], for pre-filling UI. */
    fun selectedKeys(answers: PersonalAnswers, questionId: String): Set<String> =
        when (questionId) {
            "regularity" -> setOfNotNull(answers.regularity?.key)
            "cycle_length" -> setOfNotNull(answers.cycleLengthRange?.key)
            "focus" -> answers.focus.map { it.key }.toSet()
            "stress" -> setOfNotNull(answers.stress?.key)
            "sleep" -> setOfNotNull(answers.sleep?.key)
            "movement" -> setOfNotNull(answers.movement?.key)
            "supplements" -> setOfNotNull(answers.supplements?.key)
            "first_pregnancy" -> setOfNotNull(answers.firstPregnancy?.key)
            "time_trying" -> setOfNotNull(answers.timeTrying?.key)
            "reminders" -> setOfNotNull(answers.reminderPreference?.key)
            else -> emptySet()
        }
}

// ---- Plan summary + insight hints (original, gentle, no medical claims) ----

/**
 * The "your plan" moment after the questionnaire: 3–5 short lines in
 * Selvane's voice reflecting her answers back as what the app will do.
 * Works with all-null answers (she skipped everything) — the plan is then
 * simply the calm default, stated plainly. Never diagnostic, never a
 * promise about her body; predictions are always framed as estimates.
 */
fun planSummary(answers: PersonalAnswers, modeKey: String): List<String> {
    val lines = mutableListOf<String>()
    when (modeKey) {
        PersonalizationQuestions.MODE_PREGNANCY -> {
            lines += when (answers.firstPregnancy) {
                FirstPregnancy.FIRST ->
                    "Week by week, Selvane will explain what's changing and what's commonly felt, in plain words."
                FirstPregnancy.NOT_FIRST ->
                    "Week by week, Selvane will keep notes brief and practical — you've walked this road before."
                else ->
                    "Week by week, Selvane will share what's changing and what to expect, at your pace."
            }
            lines += "Your due-date countdown, appointments and letters stay together on Home."
        }
        PersonalizationQuestions.MODE_TTC -> {
            lines += when (answers.timeTrying) {
                TimeTrying.JUST_STARTING ->
                    "Selvane will estimate your fertile window each cycle and explain how it got there."
                TimeTrying.A_FEW_MONTHS ->
                    "Selvane will keep estimating your fertile window and quietly learn from each cycle you log."
                TimeTrying.SIX_TO_TWELVE_MONTHS, TimeTrying.OVER_A_YEAR ->
                    "Selvane will keep your record steady and your estimates honest, without cheerleading or pressure."
                else ->
                    "Selvane will estimate your fertile window each cycle and show its working."
            }
            lines += "Estimates are estimates — Selvane will always say how sure it is."
        }
        else -> {
            lines += when (answers.regularity) {
                Regularity.VARIES_A_LOT ->
                    "Because your cycle varies, Selvane will show prediction ranges rather than single dates, and say how confident it is."
                Regularity.VARIES_A_LITTLE ->
                    "Selvane will show your likely period window as a small range, and narrow it as you log."
                Regularity.MOSTLY_REGULAR ->
                    "Selvane will predict from your own rhythm and flag anything that drifts from it."
                else ->
                    "As you log, Selvane will learn your rhythm and predict from it — ranges first, certainty never faked."
            }
            when (answers.cycleLengthRange) {
                CycleLengthRange.OVER_35 ->
                    lines += "Longer cycles are welcome here; nothing about your predictions assumes 28 days."
                CycleLengthRange.UNDER_24 ->
                    lines += "Shorter cycles are welcome here; nothing about your predictions assumes 28 days."
                else -> Unit
            }
        }
    }

    if (PersonalFocus.EASE_PMS in answers.focus) {
        lines += "In the days before your period, Selvane will surface rest and comfort first."
    }
    if (PersonalFocus.SLEEP_AND_REST in answers.focus || answers.sleep == SleepPattern.STRUGGLING) {
        lines += "Evenings will lean quiet: a short check-in, then rest."
    }
    if (PersonalFocus.MOOD_AND_CALM in answers.focus || answers.stress == StressLevel.A_LOT_LATELY) {
        lines += "Check-ins will stay short and kind, and calm content will surface before anything else."
    }
    if (PersonalFocus.GENTLE_MOVEMENT in answers.focus ||
        answers.movement == MovementLevel.RARELY_RIGHT_NOW
    ) {
        lines += "Movement ideas will stay gentle and optional — no targets, no broken streaks."
    }
    if (answers.supplements == Supplements.TAKING_SOME) {
        lines += "If you'd like, a quiet daily reminder can keep your supplements on track."
    }
    lines += when (answers.reminderPreference) {
        ReminderPreference.GENTLE_NUDGES ->
            "Reminders will be gentle nudges, worded discreetly, and easy to switch off."
        ReminderPreference.ONLY_THE_IMPORTANT_ONES ->
            "Only the important reminders will reach you — period, fertile window, appointments."
        ReminderPreference.NO_REMINDERS ->
            "No reminders. Selvane will simply be here when you open it."
        else ->
            "Reminders stay off until you ask for them in Profile."
    }
    lines += "All of this stays on this phone. You can change or erase these answers any time."
    // Cap at 6 without ever cutting the reminder choice or the privacy
    // line (always the last two): trim from the middle instead.
    return if (lines.size <= 6) lines else lines.take(4) + lines.takeLast(2)
}

/**
 * Short hints for Home and reminders, derived from her answers. Each hint
 * is a plain sentence the integrator can show as-is (insight card, rail
 * subtitle, reminder-priming copy) or map to behaviour by keyword. Empty
 * when she skipped everything — Home then shows its calm default, and no
 * hint ever invents an answer she didn't give.
 */
fun insightHints(answers: PersonalAnswers): List<String> {
    val hints = mutableListOf<String>()
    when (answers.regularity) {
        Regularity.VARIES_A_LOT ->
            hints += "Your cycle varies, so Selvane shows ranges and confidence, not single dates."
        Regularity.NOT_SURE ->
            hints += "Logging a few period starts will teach Selvane your rhythm."
        else -> Unit
    }
    if (answers.stress == StressLevel.A_LOT_LATELY) {
        hints += "Life sounds full lately — today's check-in can be one tap."
    }
    if (answers.sleep == SleepPattern.STRUGGLING || answers.sleep == SleepPattern.UNEVEN) {
        hints += "Rest first tonight: a short wind-down is waiting in Wellbeing."
    }
    if (answers.movement == MovementLevel.RARELY_RIGHT_NOW) {
        hints += "A five-minute stretch counts. Gentle movement ideas are in Wellbeing."
    }
    if (answers.supplements == Supplements.TAKING_SOME) {
        hints += "A quiet supplement reminder can be switched on in Profile."
    }
    if (PersonalFocus.EASE_PMS in answers.focus) {
        hints += "Comfort ideas for the days before your period are gathered in Discover."
    }
    if (PersonalFocus.UNDERSTAND_MY_CYCLE in answers.focus) {
        hints += "Tap \"why this date\" any time to see how a prediction was made."
    }
    if (answers.timeTrying == TimeTrying.OVER_A_YEAR ||
        answers.timeTrying == TimeTrying.SIX_TO_TWELVE_MONTHS
    ) {
        hints += "Your record is here whenever you want it — no timelines, no pressure."
    }
    if (answers.firstPregnancy == FirstPregnancy.FIRST) {
        hints += "New to this? Each week card explains the changes in plain words."
    }
    when (answers.reminderPreference) {
        ReminderPreference.GENTLE_NUDGES ->
            hints += "Gentle reminders are welcome — set their times in Profile."
        ReminderPreference.NO_REMINDERS -> Unit // respect it: no reminder hints
        else -> Unit
    }
    return hints
}

// ---- Serialization (pure, JVM-testable) -------------------------------------

/**
 * Line format, one `key=value` per answer, enum keys only — no free text
 * ever enters this file. Unknown keys/values are ignored on decode, so a
 * future version can add questions without breaking older installs, and a
 * corrupt value degrades to "skipped", never a crash.
 */
object PersonalAnswersCodec {
    fun encode(answers: PersonalAnswers): String = buildString {
        appendLine("selvane-personal-1")
        answers.regularity?.let { appendLine("regularity=${it.key}") }
        answers.cycleLengthRange?.let { appendLine("cycle_length=${it.key}") }
        answers.stress?.let { appendLine("stress=${it.key}") }
        answers.supplements?.let { appendLine("supplements=${it.key}") }
        answers.firstPregnancy?.let { appendLine("first_pregnancy=${it.key}") }
        answers.timeTrying?.let { appendLine("time_trying=${it.key}") }
        if (answers.focus.isNotEmpty()) {
            appendLine("focus=${answers.focus.joinToString(",") { it.key }}")
        }
        answers.sleep?.let { appendLine("sleep=${it.key}") }
        answers.movement?.let { appendLine("movement=${it.key}") }
        answers.reminderPreference?.let { appendLine("reminders=${it.key}") }
        answers.completedEpochDay?.let { appendLine("completed=$it") }
        if (answers.dismissed) appendLine("dismissed=1")
    }.trimEnd()

    fun decode(text: String?): PersonalAnswers {
        if (text.isNullOrBlank()) return PersonalAnswers()
        var answers = PersonalAnswers()
        for (line in text.lines()) {
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim()
            val value = line.substring(eq + 1).trim()
            answers = when (key) {
                "regularity" -> answers.copy(regularity = Regularity.fromKey(value))
                "cycle_length" -> answers.copy(cycleLengthRange = CycleLengthRange.fromKey(value))
                "stress" -> answers.copy(stress = StressLevel.fromKey(value))
                "supplements" -> answers.copy(supplements = Supplements.fromKey(value))
                "first_pregnancy" -> answers.copy(firstPregnancy = FirstPregnancy.fromKey(value))
                "time_trying" -> answers.copy(timeTrying = TimeTrying.fromKey(value))
                "focus" -> answers.copy(
                    focus = value.split(",").mapNotNull { PersonalFocus.fromKey(it.trim()) }.toSet(),
                )
                "sleep" -> answers.copy(sleep = SleepPattern.fromKey(value))
                "movement" -> answers.copy(movement = MovementLevel.fromKey(value))
                "reminders" -> answers.copy(reminderPreference = ReminderPreference.fromKey(value))
                "completed" -> answers.copy(completedEpochDay = value.toLongOrNull())
                "dismissed" -> answers.copy(dismissed = value == "1")
                else -> answers
            }
        }
        return answers
    }
}

// ---- Store ------------------------------------------------------------------

/**
 * Own prefs file (`selvane_personalization`), mirroring ExploreModePrefs'
 * shape, with the single answers value encrypted at rest via [AtRest].
 * Every operation is guarded: a corrupt file or unavailable Keystore
 * degrades to default answers, never a crash or a blank cold start.
 *
 * Integrator hooks:
 * - Delete-everything must clear this file too (add the name to the wipe
 *   list in Repository.wipeAllData) — see ENCRYPTION-DECISION.md §5.
 * - Backup: answers are deliberately NOT in the backup codec yet; adding
 *   them is a payload-v3 decision for the integrator (they re-ask in a
 *   minute, and keeping them out keeps old backups byte-compatible).
 */
object PersonalizationStore {
    const val PREFS_NAME = "selvane_personalization"
    private const val KEY_ANSWERS = "answers_v1"

    fun load(context: Context): PersonalAnswers = runCatching {
        val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ANSWERS, null)
        PersonalAnswersCodec.decode(AtRest.readStored(stored))
    }.getOrDefault(PersonalAnswers())

    fun save(context: Context, answers: PersonalAnswers) {
        runCatching {
            val encoded = AtRest.encodeForStorage(PersonalAnswersCodec.encode(answers))
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_ANSWERS, encoded).apply()
        }
    }

    /** Erase answers entirely (Profile "erase my answers", delete-everything). */
    fun clear(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().clear().apply()
        }
    }

    /** Upgrade a fallback/legacy plaintext value to encrypted, if present. */
    fun migrateIfNeeded(context: Context): Int =
        AtRest.migratePlaintextValues(context, PREFS_NAME, listOf(KEY_ANSWERS))
}
