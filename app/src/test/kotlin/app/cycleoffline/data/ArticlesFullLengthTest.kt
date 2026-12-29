package app.cycleoffline.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ceil

/**
 * v0.6.1 full-length articles: every one of the 64 unified articles
 * (54 long-form + 10 legacy a1-a10) is a real read, with structure,
 * honest reading time, no duplicated paragraphs, and body search.
 */
class ArticlesFullLengthTest {

    @Test
    fun corpusIs74UnifiedArticles() {
        assertEquals(74, Articles.all.size)
        val ids = Articles.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (legacy in listOf("a1", "a2", "a3", "a4", "a5", "a6", "a7", "a8", "a9", "a10")) {
            assertTrue("legacy $legacy missing from unified corpus", legacy in ids)
        }
    }

    @Test
    fun everyArticleIsFullLengthWithStructure() {
        for (article in Articles.all) {
            assertTrue(
                "${article.id} words ${article.wordCount} below 600 floor",
                article.wordCount >= 600,
            )
            assertTrue(
                "${article.id} words ${article.wordCount} above 1100 ceiling",
                article.wordCount <= 1100,
            )
            val headings = article.body.split("\n\n")
                .filter { it.trim().startsWith("## ") }
            assertTrue(
                "${article.id} needs 4-7 section headings, was ${headings.size}",
                headings.size in 4..7,
            )
            assertTrue(
                "${article.id} missing practical section",
                headings.any { it.contains("What you can do") },
            )
            assertTrue(
                "${article.id} missing clinician section",
                headings.any { it.contains("clinician") },
            )
            assertTrue("${article.id} exclamation in body", "!" !in article.body)
        }
    }

    @Test
    fun noDuplicatedParagraphsAcrossCorpus() {
        val seen = mutableMapOf<String, String>()
        for (article in Articles.all) {
            for (paragraph in article.body.split("\n\n")) {
                val text = paragraph.trim()
                if (text.length <= 80) continue
                val previous = seen.put(text, article.id)
                assertTrue(
                    "paragraph duplicated in $previous and ${article.id}: ${text.take(60)}",
                    previous == null,
                )
            }
        }
    }

    @Test
    fun readingTimeComputedFromActualWords() {
        for (article in Articles.all) {
            val expected = maxOf(1, ceil(article.wordCount / 170.0).toInt())
            assertEquals("${article.id} minutes", expected, article.minutes)
            assertTrue("${article.id} should read 4+ minutes", article.minutes >= 4)
        }
    }

    @Test
    fun searchCoversBodyText() {
        // A word that appears in bodies, not titles/categories.
        val hits = Articles.search("clinician")
        assertTrue("body search should find clinician sections", hits.size >= 60)
        assertTrue(Articles.search("hospital bag").isNotEmpty())
    }

    @Test
    fun metadataIntegrity() {
        for (article in Articles.all) {
            assertTrue(article.title.isNotBlank())
            assertTrue(article.category.isNotBlank())
            assertTrue(article.section.isNotBlank())
            assertTrue(article.phaseTags.isNotEmpty())
            assertTrue(article.symptomTags.isNotEmpty())
            assertTrue(article.referencesNote.isNotBlank())
            for (tag in article.symptomTags) {
                assertTrue(
                    "${article.id} symptom tag $tag not in catalog",
                    Symptoms67.byIconKey(tag) != null,
                )
            }
        }
        assertTrue(Articles.categories.size >= 8)
    }
}
