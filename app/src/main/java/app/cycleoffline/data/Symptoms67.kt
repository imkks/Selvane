package app.cycleoffline.data

/**
 * Wave E symptom catalog: 30 -> 67 loggable entries with stable ids.
 *
 * MIGRATION / HISTORY NOTE FOR THE INTEGRATOR (read before wiring):
 * Logged history is stored as label strings, not ids — see
 * [Repository.saveSymptoms] in Data.kt, which joins the selected labels
 * into `symptomsCsv`. The 30 legacy labels from [Content.symptomCatalog]
 * are preserved VERBATIM below (same spelling, same categories), so every
 * existing log row still resolves to exactly one entry here by label.
 * Ids are new and stable from this wave onward: never renumber, only
 * append. If storage later migrates to ids, map legacy rows by label via
 * [Symptoms67.byLabel] and keep this file's ids as the canonical set.
 *
 * New in this wave: structured pregnancy-test results (ids 60-63, so a
 * test is data, not a note), flow levels, sleep, and pregnancy-body
 * entries including reduced movements.
 */
data class SymptomDef(
    val id: Int,
    val label: String,
    val category: String,
    /** Stable slug for icons and for article symptomTags. Never rename. */
    val iconKey: String,
)

object Symptoms67 {
    val all: List<SymptomDef> = listOf(
        SymptomDef(1, "Calm", "Mood", "calm"),
        SymptomDef(2, "Happy", "Mood", "happy"),
        SymptomDef(3, "Sensitive", "Mood", "sensitive"),
        SymptomDef(4, "Irritable", "Mood", "irritable"),
        SymptomDef(5, "Anxious", "Mood", "anxious"),
        SymptomDef(6, "Low", "Mood", "low"),
        SymptomDef(7, "Tearful", "Mood", "tearful"),
        SymptomDef(8, "Overwhelmed", "Mood", "overwhelmed"),
        SymptomDef(9, "Focused", "Mood", "focused"),
        SymptomDef(10, "Restless", "Mood", "restless"),
        SymptomDef(11, "Cramps", "Body", "cramps"),
        SymptomDef(12, "Headache", "Body", "headache"),
        SymptomDef(13, "Back pain", "Body", "back-pain"),
        SymptomDef(14, "Tender breasts", "Body", "tender-breasts"),
        SymptomDef(15, "Bloating", "Body", "bloating"),
        SymptomDef(16, "Acne", "Body", "acne"),
        SymptomDef(17, "Fatigue", "Body", "fatigue"),
        SymptomDef(18, "Good energy", "Body", "good-energy"),
        SymptomDef(19, "Pelvic pain", "Body", "pelvic-pain"),
        SymptomDef(20, "Joint ache", "Body", "joint-ache"),
        SymptomDef(21, "Swelling", "Body", "swelling"),
        SymptomDef(22, "Dizziness", "Body", "dizziness"),
        SymptomDef(23, "Hot flush", "Body", "hot-flush"),
        SymptomDef(24, "Night sweats", "Body", "night-sweats"),
        SymptomDef(25, "None", "Discharge", "discharge-none"),
        SymptomDef(26, "Creamy", "Discharge", "creamy-discharge"),
        SymptomDef(27, "Egg-white", "Discharge", "egg-white-discharge"),
        SymptomDef(28, "Watery", "Discharge", "watery-discharge"),
        SymptomDef(29, "Spotting", "Discharge", "spotting"),
        SymptomDef(30, "Sticky", "Discharge", "sticky-discharge"),
        SymptomDef(31, "Unusual odour", "Discharge", "unusual-odour"),
        SymptomDef(32, "Vaginal itching", "Discharge", "vaginal-itching"),
        SymptomDef(33, "Nausea", "Digestion", "nausea"),
        SymptomDef(34, "Cravings", "Digestion", "cravings"),
        SymptomDef(35, "Constipation", "Digestion", "constipation"),
        SymptomDef(36, "Heartburn", "Digestion", "heartburn"),
        SymptomDef(37, "Diarrhoea", "Digestion", "diarrhoea"),
        SymptomDef(38, "Low appetite", "Digestion", "low-appetite"),
        SymptomDef(39, "Gas", "Digestion", "gas"),
        SymptomDef(40, "Walk", "Activity", "walk"),
        SymptomDef(41, "Yoga", "Activity", "yoga"),
        SymptomDef(42, "Workout", "Activity", "workout"),
        SymptomDef(43, "Rest day", "Activity", "rest-day"),
        SymptomDef(44, "Swimming", "Activity", "swimming"),
        SymptomDef(45, "Strength training", "Activity", "strength"),
        SymptomDef(46, "Stretching", "Activity", "stretching"),
        SymptomDef(47, "Protected", "Intimacy", "protected-sex"),
        SymptomDef(48, "Unprotected", "Intimacy", "unprotected-sex"),
        SymptomDef(49, "No activity", "Intimacy", "no-intimacy"),
        SymptomDef(50, "Low desire", "Intimacy", "low-desire"),
        SymptomDef(51, "Pain during sex", "Intimacy", "pain-during-sex"),
        SymptomDef(52, "Vaginal dryness", "Intimacy", "vaginal-dryness"),
        SymptomDef(53, "Poor sleep", "Sleep", "poor-sleep"),
        SymptomDef(54, "Vivid dreams", "Sleep", "vivid-dreams"),
        SymptomDef(55, "Woke often", "Sleep", "woke-often"),
        SymptomDef(56, "Light flow", "Flow", "light-flow"),
        SymptomDef(57, "Medium flow", "Flow", "medium-flow"),
        SymptomDef(58, "Heavy flow", "Flow", "heavy-flow"),
        SymptomDef(59, "Clots", "Flow", "clots"),
        SymptomDef(60, "Pregnancy test: negative", "Pregnancy test", "test-negative"),
        SymptomDef(61, "Pregnancy test: positive", "Pregnancy test", "test-positive"),
        SymptomDef(62, "Pregnancy test: faint line", "Pregnancy test", "test-faint"),
        SymptomDef(63, "Pregnancy test: unclear", "Pregnancy test", "test-unclear"),
        SymptomDef(64, "Baby movements felt", "Pregnancy body", "baby-movements"),
        SymptomDef(65, "Reduced movements", "Pregnancy body", "reduced-movements"),
        SymptomDef(66, "Braxton Hicks", "Pregnancy body", "braxton-hicks"),
        SymptomDef(67, "Leaking fluid", "Pregnancy body", "leaking-fluid"),
    )

    /** Category names in display order (legacy shelves first). */
    val categories: List<String> = all.map { it.category }.distinct()

    private val byIdMap: Map<Int, SymptomDef> = all.associateBy { it.id }
    private val byLabelMap: Map<String, SymptomDef> =
        all.associateBy { it.label.lowercase() }
    private val byIconKeyMap: Map<String, SymptomDef> =
        all.associateBy { it.iconKey }

    fun byId(id: Int): SymptomDef? = byIdMap[id]

    /** Legacy-history lookup: exact label, case-insensitive. */
    fun byLabel(label: String): SymptomDef? = byLabelMap[label.trim().lowercase()]

    fun byIconKey(iconKey: String): SymptomDef? = byIconKeyMap[iconKey]

    fun byCategory(category: String): List<SymptomDef> =
        all.filter { it.category.equals(category, ignoreCase = true) }

    /** Case-insensitive search over label and category. Blank returns all. */
    fun search(query: String): List<SymptomDef> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return all
        return all.filter {
            it.label.lowercase().contains(q) || it.category.lowercase().contains(q)
        }
    }

    /**
     * Frequent-first ordering for the symptom sheet: entries in
     * [frequentLabels] (the user's most-logged legacy labels) come first
     * in that order, then the rest of the catalog in category order.
     * Unknown labels are ignored, so stale history cannot crash the sheet.
     */
    fun frequentFirst(frequentLabels: List<String>): List<SymptomDef> {
        val frequent = frequentLabels.mapNotNull { byLabel(it) }.distinct()
        return frequent + all.filter { it !in frequent }
    }
}

