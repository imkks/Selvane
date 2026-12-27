package app.cycleoffline.data

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AutoDownloadTest {

    private val bg = listOf("bg_period1", "bg_period2")
    private val audio = listOf("rain", "fire")
    private val avatars = listOf("sienna")

    @Test
    fun `off switch or not onboarded means no network plan`() {
        assertTrue(AutoDownload.plan(false, true, false, bg, audio, avatars).isEmpty)
        assertTrue(AutoDownload.plan(true, false, false, bg, audio, avatars).isEmpty)
    }

    @Test
    fun `unmetered downloads everything missing`() {
        val p = AutoDownload.plan(true, true, metered = false, bg, audio, avatars)
        assertTrue(p.syncContent)
        assertEquals(bg, p.backgroundIds)
        assertEquals(audio, p.soundscapeIds)
        assertEquals(avatars, p.avatarIds)
    }

    @Test
    fun `metered defers soundscapes and avatars but not content or backgrounds`() {
        val p = AutoDownload.plan(true, true, metered = true, bg, audio, avatars)
        assertTrue(p.syncContent)
        assertEquals(bg, p.backgroundIds)
        assertTrue(p.soundscapeIds.isEmpty())
        assertTrue(p.avatarIds.isEmpty())
    }

    @Test
    fun `manifest parser reads backgrounds and avatars, tolerates their absence`() {
        val withMedia = ResourceParsers.parseManifest(
            """
            {"schemaVersion":1,"locale":"en","soundscapes":[],"contentPacks":[],
             "backgrounds":[{"id":"bg_period1","path":"v1/backgrounds/bg_period1.webp","bytes":26704,"sha256":"abc"}],
             "avatars":[{"id":"sienna","path":"v1/avatars/vid_sienna.mp4","bytes":121571,"sha256":"def"}]}
            """.trimIndent(),
        )
        assertEquals(1, withMedia.backgrounds.size)
        assertEquals("bg_period1", withMedia.backgrounds.first().id)
        assertEquals(1, withMedia.avatars.size)
        assertEquals("sienna", withMedia.avatars.first().id)

        val without = ResourceParsers.parseManifest(
            """{"schemaVersion":1,"locale":"en","soundscapes":[],"contentPacks":[]}""",
        )
        assertTrue(without.backgrounds.isEmpty())
        assertTrue(without.avatars.isEmpty())
        assertFalse(without.soundscapes.isNotEmpty())
    }
}
