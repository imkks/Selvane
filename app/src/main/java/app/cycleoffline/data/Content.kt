package app.cycleoffline.data

/** Original placeholder content bundled with the app. Replace/expand with commissioned content. */

data class Article(val id: String, val title: String, val category: String, val minutes: Int, val body: String, val modes: Set<String>)
data class Affirmation(val id: String, val category: String, val text: String)
data class BabyName(val name: String, val origin: String, val meaning: String)

object Content {
    val articles = listOf(
        Article("a1", "Understanding your cycle phases", "Menstrual health", 4,
            "Your cycle has four broad phases. The period itself, a follicular phase as an egg matures, ovulation, and the luteal phase that follows. Tracking which phase you are in makes patterns in energy, mood and appetite easier to spot over a few months.", setOf("period", "ttc")),
        Article("a2", "What the fertile window really means", "Fertility", 5,
            "Pregnancy is most likely in the days just before ovulation and on the day itself, because sperm can survive for several days while an egg survives about a day. Estimates help with timing, but they are estimates — bodies vary from cycle to cycle.", setOf("ttc", "period")),
        Article("a3", "Gentle movement during your period", "Wellbeing", 3,
            "Light walking, stretching and heat can ease cramps for many people. Rest is also a valid choice. Notice what helps you personally and log it, so next month you have your own evidence.", setOf("period")),
        Article("a4", "First trimester, week by week", "Pregnancy", 6,
            "The first trimester is a time of rapid development and often of nausea and tiredness. Small frequent meals, rest when you can, and your first antenatal appointments are the main jobs. Ask your clinician anything that worries you.", setOf("pregnancy")),
        Article("a5", "Eating well without overthinking it", "Nutrition", 4,
            "Aim for variety: vegetables, protein, whole grains and enough water. A prenatal vitamin fills gaps, it does not replace food. If nausea is strong, eat what stays down and mention it at your next visit.", setOf("pregnancy", "ttc")),
        Article("a6", "Sleep when your hormones shift", "Mental health", 4,
            "Sleep often changes across the cycle and in pregnancy. A cool room, a regular wind-down, and morning light help more than any single trick. Persistent insomnia is worth raising with a clinician.", setOf("period", "pregnancy", "ttc")),
        Article("a7", "Preparing your hospital bag", "Birth preparation", 3,
            "Pack for three: you, your partner if present, and the baby. Documents, chargers, snacks, comfortable clothes, toiletries, and a going-home outfit. Keep it by the door from week 36.", setOf("pregnancy")),
        Article("a8", "Irregular cycles: when to check in", "Menstrual health", 5,
            "Occasional variation is common. Cycles that are consistently shorter than 21 days, longer than 35, or absent for three months deserve a conversation with a clinician, especially if you are trying to conceive.", setOf("period", "ttc")),
        Article("a9", "The fourth trimester", "Postpartum", 5,
            "Recovery after birth takes weeks, not days. Rest, feeding support, and help with everything else matter most. Low mood that does not lift is common and treatable — reach out early.", setOf("pregnancy")),
        Article("a10", "Hydration, simply", "Wellbeing", 2,
            "Thirst is a good guide for most people. Keep water where you can see it, drink with meals, and carry a bottle on walks. Logging glasses for a week shows your real baseline.", setOf("period", "pregnancy", "ttc")),
    )

    val affirmations = listOf(
        Affirmation("af1", "Calm", "I can take today one breath at a time."),
        Affirmation("af2", "Calm", "Rest is productive too."),
        Affirmation("af3", "Strength", "My body is doing remarkable work."),
        Affirmation("af4", "Strength", "I have handled hard days before; I can handle this one."),
        Affirmation("af5", "Trust", "I trust the timing of my own life."),
        Affirmation("af6", "Trust", "Not knowing yet is not the same as failing."),
        Affirmation("af7", "Kindness", "I speak to myself like someone I love."),
        Affirmation("af8", "Kindness", "Small steps still move me forward."),
        Affirmation("af9", "Hope", "Something good is quietly on its way."),
        Affirmation("af10", "Hope", "I am allowed to look forward to things."),
    )

    val babyNames = listOf(
        BabyName("Aarav", "Indian", "Peaceful sound"),
        BabyName("Anaya", "Indian", "Without a superior; caring"),
        BabyName("Mira", "Indian", "Ocean; devoted one"),
        BabyName("Kabir", "Indian", "Great"),
        BabyName("Elena", "Spanish", "Bright, shining light"),
        BabyName("Mateo", "Spanish", "Gift of God"),
        BabyName("Freya", "Scandinavian", "Noble lady"),
        BabyName("Soren", "Scandinavian", "Stern; thunder"),
        BabyName("Yuki", "Japanese", "Snow; happiness"),
        BabyName("Ren", "Japanese", "Lotus"),
        BabyName("Amara", "Arabic", "Eternal; grace"),
        BabyName("Omar", "Arabic", "Flourishing, long-lived"),
        BabyName("Clara", "German", "Bright, clear"),
        BabyName("Felix", "German", "Happy, fortunate"),
        BabyName("Ines", "Portuguese", "Pure"),
        BabyName("Rafael", "Portuguese", "God has healed"),
    )

    val symptomCatalog: Map<String, List<String>> = linkedMapOf(
        "Mood" to listOf("Calm", "Happy", "Sensitive", "Irritable", "Anxious", "Low"),
        "Body" to listOf("Cramps", "Headache", "Back pain", "Tender breasts", "Bloating", "Acne", "Fatigue", "Good energy"),
        "Discharge" to listOf("None", "Creamy", "Egg-white", "Watery", "Spotting"),
        "Digestion" to listOf("Nausea", "Cravings", "Constipation", "Heartburn"),
        "Activity" to listOf("Walk", "Yoga", "Workout", "Rest day"),
        "Intimacy" to listOf("Protected", "Unprotected", "No activity"),
    )

    fun weekCard(week: Int): Triple<String, String, String> {
        val baby = when {
            week < 14 -> "Major organs are forming and the heartbeat is established. Tiny movements begin, too small to feel yet."
            week < 28 -> "Senses are developing — hearing first. Kicks become a regular, reassuring rhythm to notice."
            else -> "Growth and fat stores build steadily. Lungs mature and movements have a pattern you will know well."
        }
        val mom = when {
            week < 14 -> "Tiredness and nausea are common. Rest and small meals help; most people feel a lift in the second trimester."
            week < 28 -> "Energy often returns. Backache and stretch marks may appear as your bump grows."
            else -> "Breathlessness, heartburn and broken sleep are common now. Short walks and side-sleeping can help."
        }
        val tip = when {
            week < 14 -> "Book your first antenatal visit and start a daily vitamin if you have not already."
            week < 28 -> "Plan the anatomy scan and start a short list of questions for each appointment."
            else -> "Pack the hospital bag, install the car seat, and agree who to call when labour starts."
        }
        return Triple(baby, mom, tip)
    }

    fun dailyInsight(phaseName: String, mode: String): String = when (mode) {
        "pregnancy" -> "A steady day is a good day. Notice kicks, drink water, and rest when your body asks."
        "ttc" -> when (phaseName) {
            "FERTILE", "OVULATION" -> "You are in the fertile window. Timing matters more than perfection."
            "PERIOD" -> "A new cycle begins. Note flow and symptoms to sharpen future predictions."
            else -> "Outside the fertile window — a good stretch for sleep, movement and patience."
        }
        else -> when (phaseName) {
            "PERIOD" -> "Be gentle with yourself today. Heat, rest and light movement can ease cramps."
            "OVULATION" -> "Ovulation is estimated today. Energy often peaks around now."
            "FERTILE" -> "Fertile window. Discharge and energy changes are useful signals to log."
            "LUTEAL" -> "The luteal phase can bring cravings and sensitivity. Plan lighter evenings."
            else -> "A building phase — good days for exercise and getting things done."
        }
    }
}
