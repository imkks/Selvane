package app.cycleoffline.ui

import androidx.compose.ui.graphics.Color
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.pow

class ThemeModeTest {
    @Test fun `migration keeps existing users pinned`() {
        assertEquals(ThemeMode.DARK, ThemeMode.migrate(null, true))
        assertEquals(ThemeMode.LIGHT, ThemeMode.migrate(null, false))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.migrate(null, null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.migrate("system", true))
        assertEquals(ThemeMode.LIGHT, ThemeMode.migrate("light", true))
        assertEquals(ThemeMode.DARK, ThemeMode.migrate("bogus", true))
    }
    @Test fun `resolve follows system only in system mode`() {
        assertTrue(ThemeMode.SYSTEM.resolveDark(true))
        assertTrue(!ThemeMode.SYSTEM.resolveDark(false))
        assertTrue(!ThemeMode.LIGHT.resolveDark(true))
        assertTrue(ThemeMode.DARK.resolveDark(false))
    }
    private fun lum(c: Color): Double {
        fun f(x: Float) = if (x <= 0.03928f) x / 12.92 else ((x + 0.055) / 1.055).pow(2.4)
        return 0.2126 * f(c.red) + 0.7152 * f(c.green) + 0.0722 * f(c.blue)
    }
    private fun ratio(a: Color, b: Color): Double {
        val (x, y) = lum(a) to lum(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }
    @Test fun `both palettes pass text contrast`() {
        for (p in listOf(DarkPalette, LightPalette)) {
            // Variant B separates ground and card contexts; each text
            // role must pass on the surface it actually sits on.
            assertTrue(ratio(p.OnGround, p.Ground) >= 4.5, "ground text ${p.dark}")
            assertTrue(ratio(p.OnGroundDim, p.Ground) >= 4.5, "ground secondary ${p.dark}")
            assertTrue(ratio(p.GroundAccent, p.Ground) >= 4.5, "ground accent ${p.dark}")
            assertTrue(ratio(p.OnCard, p.Card) >= 4.5, "card text ${p.dark}")
            assertTrue(ratio(p.OnCardDim, p.Card) >= 4.5, "card secondary ${p.dark}")
            assertTrue(ratio(p.CardAccent, p.Card) >= 4.5, "card accent ${p.dark}")
            assertTrue(ratio(p.OnGround, p.ReaderSurface) >= 4.5, "reader text ${p.dark}")
            assertTrue(ratio(p.OnGroundDim, p.ReaderSurface) >= 4.5, "reader secondary ${p.dark}")
            assertTrue(ratio(p.OnCta, p.Cta) >= 4.5, "on CTA ${p.dark}")
            assertTrue(ratio(p.CardScrim, p.RoseGold) >= 4.5, "plum on rose fill ${p.dark}")
            assertTrue(ratio(p.Ivory, p.Card) >= 4.5, "ivory on card ${p.dark}")
            assertTrue(ratio(p.IvoryDim, p.Card) >= 4.5, "ivory dim on card ${p.dark}")
        }
        // Light-only ground roles (deepened accents on ivory).
        assertTrue(ratio(Brand.VioletDeep, Brand.Ivory) >= 4.5, "violet on ivory")
        assertTrue(ratio(Brand.PregnancyOnLight, Brand.Ivory) >= 4.5, "apricot on ivory")
        assertTrue(ratio(Brand.DangerOnLight, Brand.Ivory) >= 4.5, "danger on ivory")
        assertTrue(ratio(Brand.RoseSoft, Brand.RaisedPlum) >= 4.5, "rose soft on plum card")
        assertTrue(ratio(Brand.Apricot, Brand.RaisedPlum) >= 4.5, "apricot on plum card")
        assertTrue(ratio(Brand.Violet, Brand.RaisedPlum) >= 4.5, "violet on plum card")
    }
}
