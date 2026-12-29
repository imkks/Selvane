package app.cycleoffline.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** v0.7.2 blog/status-card layer: categories, today's read, paths. */
class BlogTest {

    @Test
    fun everyBlogCategoryHasRealArticles() {
        assertEquals(BlogCategory.entries.size, Blog.categories.size)
        for (category in Blog.categories) {
            assertTrue(
                "${category.label} has too few articles",
                Blog.articlesIn(category).size >= 3,
            )
        }
        // Every article lands in exactly one blog category.
        val total = Blog.categories.sumOf { Blog.articlesIn(it).size }
        assertEquals(Articles.all.size, total)
    }

    @Test
    fun newBlogArticlesPresent() {
        val ids = Articles.all.map { it.id }.toSet()
        for (n in 1..10) {
            val id = "blog-" + n.toString().padStart(2, '0')
            assertTrue("$id missing", id in ids)
        }
        assertTrue(Blog.articlesIn(BlogCategory.MYTHS).size >= 3)
        assertTrue(Blog.articlesIn(BlogCategory.RELATIONSHIPS).size >= 4)
    }

    @Test
    fun todaysReadIsDeterministicAndRotates() {
        val date = LocalDate.of(2026, 12, 29)
        assertEquals(
            Blog.todaysRead("period", date).id,
            Blog.todaysRead("period", date).id,
        )
        val picks = (0L..13L).map { Blog.todaysRead("pregnancy", date.plusDays(it)).id }
        assertTrue("today's read should rotate", picks.toSet().size > 7)
    }

    @Test
    fun modeOrderingPutsRelevantFirstButShowsAll() {
        val ordered = Blog.orderedFor("pregnancy")
        assertEquals(Articles.all.size, ordered.size)
        assertEquals(BlogCategory.PREGNANCY, Blog.categoryOf(ordered.first()))
        val postpartum = Blog.orderedFor("postpartum")
        assertEquals(BlogCategory.POSTPARTUM, Blog.categoryOf(postpartum.first()))
    }

    @Test
    fun readingPathsResolveToRealArticles() {
        assertTrue(ReadingPaths.all.size >= 6)
        for (path in ReadingPaths.all) {
            assertEquals(
                "${path.id} has unresolved article ids",
                path.articleIds.size, path.articles.size,
            )
            assertTrue("${path.id} too short", path.articles.size >= 4)
        }
    }

    @Test
    fun dekIsOneShortLine() {
        for (article in Articles.all) {
            val dek = Blog.dek(article)
            assertTrue("${article.id} dek empty", dek.isNotBlank())
            assertTrue("${article.id} dek too long: ${dek.length}", dek.length <= 121)
            assertTrue("${article.id} dek multiline", "\n" !in dek)
        }
    }

    @Test
    fun everyArticleHasCompleteStatusDeck() {
        for (article in Articles.all) {
            val deck = StatusDecks.deckFor(article)
            assertTrue(
                "${article.id} deck ${deck.size} cards outside 6..10",
                deck.size in 6..10,
            )
            assertEquals(StatusCard.Kind.HOOK, deck.first().kind)
            assertEquals(StatusCard.Kind.END, deck.last().kind)
            assertTrue(
                "${article.id} missing practical card",
                deck.any { it.kind == StatusCard.Kind.PRACTICAL },
            )
            assertTrue(
                "${article.id} missing clinician card",
                deck.any { it.kind == StatusCard.Kind.CLINICIAN },
            )
            for (card in deck) {
                assertTrue("${article.id} empty card", card.text.isNotBlank())
                assertTrue(
                    "${article.id} card over word cap: ${card.wordCount}",
                    card.wordCount <= StatusDecks.MAX_CARD_WORDS,
                )
            }
        }
    }
}
