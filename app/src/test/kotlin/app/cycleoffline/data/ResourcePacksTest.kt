package app.cycleoffline.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class ResourcePacksTest {

    private fun assetFile(name: String): File {
        val candidates = listOf(
            File("src/main/assets/content/$name"),
            File("app/src/main/assets/content/$name"),
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Bundled asset $name not found from ${File(".").absolutePath}")
    }

    @Test
    fun `bundled English affirmations pack parses cleanly without duplicates`() {
        val categories = ResourceParsers.parseAffirmations(assetFile("affirmations_en.json").readText())
        assertEquals(44, categories.size)
        assertFalse(categories.any { it.id.endsWith(".1") }, "duplicate category must be removed")
        val total = categories.sumOf { it.items.size }
        assertTrue(total > 2000, "expected >2000 affirmations, got $total")
        assertEquals("Find Calm", categories.first().category)
    }

    @Test
    fun `bundled English stories pack parses 221 topics with slides and normalized categories`() {
        val stories = ResourceParsers.parseStories(assetFile("stories_en.json").readText())
        assertEquals(221, stories.size)
        assertTrue(stories.all { it.slides.isNotEmpty() })
        assertFalse(stories.any { it.category == "Emational Wellness" }, "category typo must be normalized")
        assertTrue(stories.any { "pregnancy" in it.modes })
        assertTrue(stories.any { "period" in it.modes })
    }

    @Test
    fun `bundled mom todos pack parses 53 cleaned checklist items`() {
        val todos = ResourceParsers.parseMomTodos(assetFile("mom_todos_en.json").readText())
        assertEquals(53, todos.size)
        todos.forEach { t ->
            assertFalse(t.title.contains("serverId"), "unfixed serverId corruption: ${t.title}")
            assertFalse(t.title.contains("gowni"), "unfixed typo: ${t.title}")
            assertFalse(t.title.contains("bosy"), "unfixed typo: ${t.title}")
            assertFalse(t.title.contains("Recieve"), "unfixed typo: ${t.title}")
        }
    }

    @Test
    fun `bundled week references pack covers all 46 pregnancy weeks`() {
        val refs = ResourceParsers.parseWeekReferences(assetFile("week_references_en.json").readText())
        assertEquals(46, refs.size)
        assertTrue(refs[1].orEmpty().isNotEmpty())
        assertTrue(refs[40].orEmpty().isNotEmpty())
    }

    @Test
    fun `cloudflare r2 manifest parser reads soundscapes and content packs`() {
        val sampleManifest = """
            {
              "schemaVersion": 1,
              "locale": "en",
              "soundscapes": [
                {
                  "id": "rain",
                  "title": "Gentle Rain",
                  "subtitle": "Steady rain",
                  "category": "Nature",
                  "loop": true,
                  "durationSec": 120.0,
                  "path": "v1/audio/wellbeing_rain.ogg",
                  "bytes": 1711551,
                  "sha256": "abc123"
                }
              ],
              "contentPacks": [
                {
                  "id": "affirmations",
                  "path": "v1/content/affirmations_en.json",
                  "bytes": 198200,
                  "sha256": "def456",
                  "description": "44 categories",
                  "bundledInApk": true
                }
              ]
            }
        """.trimIndent()
        val parsed = ResourceParsers.parseManifest(sampleManifest)
        assertEquals(1, parsed.schemaVersion)
        assertEquals("en", parsed.locale)
        assertEquals(1, parsed.soundscapes.size)
        assertEquals("rain", parsed.soundscapes.first().id)
        assertEquals(1, parsed.contentPacks.size)
        assertTrue(parsed.contentPacks.first().bundledInApk)
    }
}
