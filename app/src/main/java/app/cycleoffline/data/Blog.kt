package app.cycleoffline.data

import android.content.Context
import java.time.LocalDate

/**
 * Blog layer over the article corpus (v0.7.2): Selvane as a place to
 * browse and learn, not only a tracker. Everything here is local and
 * deterministic — no analytics, no view counts, nothing leaves the
 * phone. Only real, readable articles are ever listed; the 221-topic
 * editorial backlog stays a writer tool, never placeholder cards.
 */

/** Reader-facing blog categories. Every category has real articles. */
enum class BlogCategory(val label: String) {
    PERIOD("Period"),
    TTC("Trying to conceive"),
    PREGNANCY("Pregnancy"),
    POSTPARTUM("Postpartum"),
    WELLBEING("Wellbeing"),
    NUTRITION("Nutrition"),
    MYTHS("Myths & facts"),
    RELATIONSHIPS("Relationships"),
}

object Blog {
    /** Primary blog category for an article, from its editorial
     *  category first and phase tags as the fallback. */
    fun categoryOf(article: LongArticle): BlogCategory = when (article.category) {
        "Menstrual health" -> BlogCategory.PERIOD
        "Fertility" -> BlogCategory.TTC
        "Pregnancy", "Birth preparation" -> BlogCategory.PREGNANCY
        "Postpartum" -> BlogCategory.POSTPARTUM
        "Nutrition" -> BlogCategory.NUTRITION
        "Myths & facts" -> BlogCategory.MYTHS
        "Intimacy", "Relationships" -> BlogCategory.RELATIONSHIPS
        "Wellbeing", "Mental health", "Sleep", "Movement" -> BlogCategory.WELLBEING
        else -> when {
            "postpartum" in article.phaseTags -> BlogCategory.POSTPARTUM
            "pregnancy" in article.phaseTags -> BlogCategory.PREGNANCY
            "ttc" in article.phaseTags -> BlogCategory.TTC
            "period" in article.phaseTags -> BlogCategory.PERIOD
            else -> BlogCategory.WELLBEING
        }
    }

    fun articlesIn(category: BlogCategory): List<LongArticle> =
        Articles.all.filter { categoryOf(it) == category }

    /** Categories that actually have reading — never an empty chip. */
    val categories: List<BlogCategory> =
        BlogCategory.entries.filter { articlesIn(it).isNotEmpty() }

    /** One-line dek: first sentence of the intro, trimmed for a card. */
    fun dek(article: LongArticle): String {
        val intro = article.body.substringBefore("\n\n").trim()
        val sentence = intro.substringBefore(". ").let {
            if (it.length < intro.length) "$it." else it
        }
        return if (sentence.length <= 120) sentence
        else sentence.take(117).trimEnd() + "…"
    }

    /**
     * Today's read: rotates deterministically by date through the
     * whole corpus, biased to the reader's mode so a pregnant reader
     * meets pregnancy reading first — but every article stays
     * browsable by everyone. Same pick all day, on every device.
     */
    fun todaysRead(modeKey: String, date: LocalDate = LocalDate.now()): LongArticle {
        val preferred = preferredCategories(modeKey)
        val pool = Articles.all.sortedWith(
            compareBy<LongArticle> {
                val i = preferred.indexOf(categoryOf(it))
                if (i < 0) Int.MAX_VALUE else i
            }.thenBy { it.id },
        )
        val day = date.toEpochDay()
        return pool[((day % pool.size) + pool.size).toInt() % pool.size]
    }

    /** Mode-aware ordering for the blog home: relevant first, all shown. */
    fun orderedFor(modeKey: String, articles: List<LongArticle> = Articles.all): List<LongArticle> {
        val preferred = preferredCategories(modeKey)
        return articles.sortedWith(
            compareBy<LongArticle> {
                val i = preferred.indexOf(categoryOf(it))
                if (i < 0) Int.MAX_VALUE else i
            }.thenBy { it.title },
        )
    }

    fun preferredCategories(modeKey: String): List<BlogCategory> = when (modeKey) {
        "pregnancy" -> listOf(
            BlogCategory.PREGNANCY, BlogCategory.NUTRITION,
            BlogCategory.RELATIONSHIPS, BlogCategory.WELLBEING,
            BlogCategory.POSTPARTUM, BlogCategory.MYTHS,
            BlogCategory.PERIOD, BlogCategory.TTC,
        )
        "postpartum", "baby" -> listOf(
            BlogCategory.POSTPARTUM, BlogCategory.RELATIONSHIPS,
            BlogCategory.WELLBEING, BlogCategory.NUTRITION,
            BlogCategory.MYTHS, BlogCategory.PREGNANCY,
            BlogCategory.PERIOD, BlogCategory.TTC,
        )
        "ttc" -> listOf(
            BlogCategory.TTC, BlogCategory.PERIOD, BlogCategory.MYTHS,
            BlogCategory.NUTRITION, BlogCategory.RELATIONSHIPS,
            BlogCategory.WELLBEING, BlogCategory.PREGNANCY,
            BlogCategory.POSTPARTUM,
        )
        else -> listOf(
            BlogCategory.PERIOD, BlogCategory.WELLBEING,
            BlogCategory.MYTHS, BlogCategory.NUTRITION,
            BlogCategory.RELATIONSHIPS, BlogCategory.TTC,
            BlogCategory.PREGNANCY, BlogCategory.POSTPARTUM,
        )
    }
}

/** A curated reading path: a short sequence with a reason to read it. */
data class ReadingPath(
    val id: String,
    val title: String,
    val subtitle: String,
    val articleIds: List<String>,
) {
    val articles: List<LongArticle>
        get() = articleIds.mapNotNull { id -> Articles.all.firstOrNull { it.id == id } }
}

object ReadingPaths {
    val all: List<ReadingPath> = listOf(
        ReadingPath(
            "path-cycle", "Understand your cycle in 5 reads",
            "The sequence, the signs, and what deserves care",
            listOf("article-01", "a1", "article-06", "article-05", "article-03"),
        ),
        ReadingPath(
            "path-ttc", "Trying to conceive, calmly",
            "The window, the wait, and keeping your life",
            listOf("article-04", "article-07", "article-08", "blog-10", "article-14"),
        ),
        ReadingPath(
            "path-trimester1", "First trimester essentials",
            "The invisible marathon, appointments and food",
            listOf("article-19", "a4", "article-20", "article-23", "blog-03"),
        ),
        ReadingPath(
            "path-birth", "Getting ready for birth",
            "Choices, the bag, and the first days",
            listOf("article-22", "article-25", "a7", "article-26"),
        ),
        ReadingPath(
            "path-postpartum", "Postpartum recovery",
            "Healing, feeding, mood and help that helps",
            listOf("article-26", "blog-09", "article-27", "article-28", "blog-08"),
        ),
        ReadingPath(
            "path-myths", "Myths, retired gently",
            "What is true, what is not, and why it matters",
            listOf("blog-02", "blog-03", "blog-10", "article-04"),
        ),
        ReadingPath(
            "path-nourish", "Eating enough, without the fear list",
            "Iron, protein and plates that work in real kitchens",
            listOf("article-14", "article-15", "blog-05", "blog-04", "a5"),
        ),
        ReadingPath(
            "path-together", "Together, through it",
            "Partners, family and asking for what you need",
            listOf("article-48", "blog-06", "blog-07", "blog-08", "article-36"),
        ),
    )
}

/**
 * Local reading state: progress per article (0f..1f), recently read
 * order, and finished dates for a gentle streak. Prefs only, wiped
 * by delete-everything with the saved-articles prefs file.
 */
object ReadingStatePrefs {
    const val PREFS_NAME = "selvane_saved_articles"
    private const val KEY_PROGRESS = "reading_progress"
    private const val KEY_RECENT = "reading_recent"
    private const val KEY_FINISHED_DAYS = "reading_finished_days"

    fun loadProgress(context: Context): Map<String, Float> = runCatching {
        val raw = prefs(context).getString(KEY_PROGRESS, "") ?: ""
        raw.split(";").mapNotNull { entry ->
            val parts = entry.split("=")
            val value = parts.getOrNull(1)?.toFloatOrNull() ?: return@mapNotNull null
            if (parts[0].isBlank()) null else parts[0] to value.coerceIn(0f, 1f)
        }.toMap()
    }.getOrDefault(emptyMap())

    fun saveProgress(context: Context, articleId: String, fraction: Float) {
        runCatching {
            val updated = loadProgress(context) + (articleId to fraction.coerceIn(0f, 1f))
            prefs(context).edit()
                .putString(KEY_PROGRESS, updated.entries.joinToString(";") { "${it.key}=${it.value}" })
                .apply()
        }
    }

    fun loadRecent(context: Context): List<String> = runCatching {
        (prefs(context).getString(KEY_RECENT, "") ?: "")
            .split(",").filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    fun recordOpened(context: Context, articleId: String) {
        runCatching {
            val updated = (listOf(articleId) + loadRecent(context).filter { it != articleId })
                .take(20)
            prefs(context).edit().putString(KEY_RECENT, updated.joinToString(",")).apply()
        }
    }

    fun recordFinished(context: Context, date: LocalDate = LocalDate.now()) {
        runCatching {
            val days = loadFinishedDays(context) + date.toEpochDay()
            prefs(context).edit()
                .putString(KEY_FINISHED_DAYS, days.sorted().joinToString(","))
                .apply()
        }
    }

    fun loadFinishedDays(context: Context): Set<Long> = runCatching {
        (prefs(context).getString(KEY_FINISHED_DAYS, "") ?: "")
            .split(",").mapNotNull { it.toLongOrNull() }.toSet()
    }.getOrDefault(emptySet())

    /** Gentle streak: consecutive days ending today or yesterday.
     *  Missing a day resets quietly — no guilt copy anywhere. */
    fun streakDays(context: Context, today: LocalDate = LocalDate.now()): Int {
        val days = loadFinishedDays(context)
        var cursor = today.toEpochDay()
        if (cursor !in days) cursor -= 1
        var streak = 0
        while (cursor in days) {
            streak++
            cursor--
        }
        return streak
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}

/**
 * Status-card deck: the primary way an article is read (Keshav:
 * "when an article is being read its in cards by swipe or taping
 * left like in status so its short as well"). One short idea per
 * card, 6-10 cards, hook first, practical + clinician cards kept,
 * end card leads to the full one-pane article. Card text is the
 * article's own section openings condensed to whole sentences —
 * never truncated mid-sentence, never a wall of text.
 */
data class StatusCard(
    val kind: Kind,
    val heading: String,
    val text: String,
) {
    enum class Kind { HOOK, SECTION, PRACTICAL, CLINICIAN, END }
    val wordCount: Int get() = text.split(Regex("\\s+")).count { it.isNotBlank() }
}

object StatusDecks {
    const val MAX_CARD_WORDS = 40

    fun deckFor(article: LongArticle): List<StatusCard> {
        val paragraphs = article.body.split("\n\n").map { it.trim() }
            .filter { it.isNotEmpty() }
        val cards = mutableListOf<StatusCard>()
        cards += StatusCard(
            StatusCard.Kind.HOOK,
            article.title,
            Blog.dek(article),
        )
        var heading: String? = null
        val sectionBodies = mutableListOf<Pair<String, MutableList<String>>>()
        for (paragraph in paragraphs.drop(1)) {
            if (paragraph.startsWith("## ")) {
                heading = paragraph.removePrefix("## ").trim()
                sectionBodies += heading to mutableListOf()
            } else if (heading != null) {
                sectionBodies.last().second += paragraph
            }
        }
        for ((sectionHeading, body) in sectionBodies) {
            val kind = when {
                sectionHeading.contains("What you can do") -> StatusCard.Kind.PRACTICAL
                sectionHeading.contains("clinician") -> StatusCard.Kind.CLINICIAN
                else -> StatusCard.Kind.SECTION
            }
            cards += StatusCard(kind, sectionHeading, condense(body))
        }
        cards += StatusCard(
            StatusCard.Kind.END,
            "Want the full story?",
            "This was the short version. The full article has the detail, " +
                "the nuance and the references note — about ${article.minutes} minutes.",
        )
        return cards
    }

    /** Whole sentences from the section opening, up to the word cap.
     *  Always at least the first sentence, even if it runs long. */
    private fun condense(paragraphs: List<String>): String {
        val text = paragraphs.joinToString(" ").replace(Regex("\\s+"), " ").trim()
        if (text.isEmpty()) return ""
        val sentences = text.split(Regex("(?<=[.!?])\\s+")).filter { it.isNotBlank() }
        val picked = mutableListOf<String>()
        var words = 0
        for (sentence in sentences) {
            val count = sentence.split(Regex("\\s+")).count { it.isNotBlank() }
            if (picked.isNotEmpty() && words + count > MAX_CARD_WORDS) break
            if (picked.isEmpty() && count > MAX_CARD_WORDS) {
                // One long opening sentence: keep its first complete
                // clause so the card stays short and grammatical.
                val clauses = sentence.split(Regex("(?<=[,;:])\\s+"))
                var clauseWords = 0
                val kept = mutableListOf<String>()
                for (clause in clauses) {
                    val clauseCount = clause.split(Regex("\\s+"))
                        .count { it.isNotBlank() }
                    if (kept.isNotEmpty() && clauseWords + clauseCount > MAX_CARD_WORDS) break
                    kept += clause
                    clauseWords += clauseCount
                }
                val joined = kept.joinToString(" ").trimEnd(',', ';', ':')
                return if (joined.endsWith(".") || joined.endsWith("!") ||
                    joined.endsWith("?")
                ) joined else "$joined."
            }
            picked += sentence
            words += count
            if (words >= MAX_CARD_WORDS) break
        }
        return picked.joinToString(" ")
    }
}
