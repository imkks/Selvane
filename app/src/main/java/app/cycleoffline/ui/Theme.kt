package app.cycleoffline.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cycleoffline.R

/**
 * Selvane — Moonphase Plum (picked by Keshav, 26 Dec 2026).
 * Plum-ink #17101F, raised plum #241830, rose-gold #C98A7D,
 * muted violet #9B7EB8, apricot #E8C4A0, ivory #F3EBE3.
 * Serif headlines, pill shapes, orbital moon-phase ring. No green.
 * Reference: ~/workspace/femin-offline-design/.stitch/designs/selvane-home.png
 *
 * Wave 1 craft (UX-ROADMAP #6/#9, ux-audit-craft P0-1/P0-4/P1-4):
 *  - Real bundled type: Fraunces display serif + Inter UI sans (both OFL,
 *    see FONTS-LICENSE; binaries fetched by fetch-fonts.sh, gitignored).
 *  - Semantic colour: one job per colour (see the alias block in [Brand]).
 *  - Contrast fixes: MutedPlum lifted, light RoseDeep deepened — every
 *    text-on-surface pairing below is ≥4.5:1 (ratios in comments).
 */
object Brand {
    const val AppName = "Selvane"
    const val Tagline = "Your cycle, by moonlight. Private and fully offline."

    // ---- Raw palette (Moonphase Plum) -------------------------------------
    val PlumInk = Color(0xFF17101F)
    val RaisedPlum = Color(0xFF241830)
    val PlumDeep = Color(0xFF2E1E3D)
    val RoseGold = Color(0xFFC98A7D)
    val RoseSoft = Color(0xFFE0AC9E)
    val Violet = Color(0xFF9B7EB8)
    val Apricot = Color(0xFFE8C4A0)
    val Ivory = Color(0xFFF3EBE3)

    /** Secondary text on dark. 9.24:1 on RaisedPlum. */
    val IvoryDim = Color(0xFFC9BCCB)

    /**
     * Muted captions/meta on dark. Lifted from #8A7A96 (4.25:1 on raised
     * plum — audit P1-4 failure) to #9A8AA6: 5.25:1 on RaisedPlum,
     * 5.80:1 on PlumInk, 4.79:1 on PlumDeep. Text-safe on every dark surface.
     */
    val MutedPlum = Color(0xFF9A8AA6)
    val CardDark = RaisedPlum

    // ---- Semantic colour: one job per colour (audit P0-4) -----------------
    // Phase colours are ALWAYS paired with a distinct shape (see PhaseMarker
    // in Components.kt) so the ring/calendar read in greyscale and for
    // colour-vision deficiency. Colour alone never carries the meaning.

    /** Period days / period arc. Shape: filled disc. 5.94:1 on RaisedPlum. */
    val Period = RoseGold

    /** Fertile window. Shape: diamond. 4.86:1 on RaisedPlum. */
    val Fertile = Violet

    /**
     * Ovulation estimate. Shape: ring + four-point star. Ivory (the full
     * moon) — deliberately NOT apricot, which belongs to pregnancy/today.
     */
    val Ovulation = Ivory

    /** Pregnancy-mode accent (mode is felt before it is read). Shape: crescent. */
    val PregnancyAccent = Apricot

    /** Today marker. Shape: crescent ring. */
    val Today = Apricot

    /** Primary call to action ONLY (Save / Log / Get started). */
    val Cta = RoseGold

    /** Text/icons sitting on [Cta]. 6.56:1 on RoseGold. */
    val OnCta = PlumInk

    /** Selected state (chips, nav, toggles) — softer than the CTA so the two never compete. */
    val Selected = RoseSoft

    /**
     * Destructive actions ONLY (delete). A saturated red-rose, clearly
     * distinct from the muted period/CTA rose-gold. 5.60:1 on RaisedPlum,
     * 6.19:1 on PlumInk; PlumInk on Danger is 6.19:1.
     */
    val Danger = Color(0xFFE5736B)

    /** Positive confirmation (saved, done). Warm gold — no green in this palette. 8.50:1 on RaisedPlum. */
    val Success = Color(0xFFD9B36C)

    /** Decorative icon tint. Icons take a text-role colour, never their own hue. */
    val IconDim = IvoryDim

    // ---- Light mode: ivory ground, plum ink text, deeper accents ----------
    /**
     * Light-mode rose. Deepened from #A05F52 (4.19:1 on ivory — audit P1-4
     * failure) to #8F5044: 5.24:1 on Ivory, 5.75:1 on LightCard,
     * white on RoseDeep is 6.18:1.
     */
    val RoseDeep = Color(0xFF8F5044)

    /** Light-mode violet. 4.85:1 on Ivory. */
    val VioletDeep = Color(0xFF715C96)

    /** Light-mode danger. 5.42:1 on Ivory, white on it 6.39:1. */
    val DangerOnLight = Color(0xFFA63A3A)

    /** Light-mode pregnancy apricot (deepened to stay text-safe). 4.98:1 on Ivory. */
    val PregnancyOnLight = Color(0xFF8A5A2B)

    /** Light-mode semantic aliases (same jobs as the dark set above). */
    val PeriodOnLight = RoseDeep
    val FertileOnLight = VioletDeep
    val CtaOnLight = RoseDeep

    val LightCard = Color(0xFFFBF6EF)
    val LightVariant = Color(0xFFEEE1D6)
}

/**
 * Bundled type families (audit P0-1). Both are variable OFL fonts fetched by
 * fetch-fonts.sh into res/font (gitignored binaries; licenses in
 * FONTS-LICENSE). Variable files keep one file per family; weight is
 * selected per [Font] entry, and Android (minSdk 26) resolves the wght axis.
 * If a weight is unavailable on an old OEM build the platform falls back to
 * the nearest instance of the same family — never a crash, never a
 * different typeface.
 *
 * Use [DisplaySerif] for voice moments (wordmark, phase, week, affirmation,
 * article titles) and [UiSans] for data and controls. Screens should prefer
 * these / MaterialTheme.typography over FontFamily.Serif / Default.
 *
 * The wght axis is set explicitly per entry: Fraunces' default instance is
 * Black (wght 900), so relying on the file default would render every
 * headline at 900. Variation settings apply on API 26+ (our minSdk).
 * Fraunces keeps its default opsz 9 / WONK 1 character — sturdy, wonky
 * terminals that read as Selvane's signature at display sizes.
 */
@OptIn(ExperimentalTextApi::class)
object SelvaneFonts {
    /** Fraunces — high-contrast editorial display serif, the Selvane voice. */
    val DisplaySerif = FontFamily(
        Font(R.font.fraunces, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
        Font(R.font.fraunces, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.fraunces, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
        Font(R.font.fraunces, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    )

    /** Inter — UI sans for body, labels, data and controls. */
    val UiSans = FontFamily(
        Font(R.font.inter, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
        Font(R.font.inter, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
        Font(R.font.inter, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
        Font(R.font.inter, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    )
}

/** Tabular (fixed-width) numerals for dates, countdowns, weights, timers. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

private val DarkScheme = darkColorScheme(
    primary = Brand.Cta,
    onPrimary = Brand.OnCta,
    primaryContainer = Brand.PlumDeep,
    onPrimaryContainer = Brand.Ivory,
    secondary = Brand.Fertile,
    onSecondary = Brand.PlumInk,
    secondaryContainer = Brand.PlumDeep,
    onSecondaryContainer = Brand.Ivory,
    tertiary = Brand.PregnancyAccent,
    onTertiary = Brand.PlumInk,
    error = Brand.Danger,
    onError = Brand.PlumInk,
    background = Brand.PlumInk,
    onBackground = Brand.Ivory,
    surface = Brand.RaisedPlum,
    onSurface = Brand.Ivory,
    surfaceVariant = Brand.PlumDeep,
    onSurfaceVariant = Brand.IvoryDim,
    outline = Brand.MutedPlum,
    outlineVariant = Brand.PlumDeep,
)

private val LightScheme = lightColorScheme(
    primary = Brand.CtaOnLight,
    onPrimary = Color.White,
    primaryContainer = Brand.LightVariant,
    onPrimaryContainer = Brand.PlumInk,
    secondary = Brand.VioletDeep,
    onSecondary = Color.White,
    secondaryContainer = Brand.LightVariant,
    onSecondaryContainer = Brand.PlumInk,
    tertiary = Brand.PregnancyOnLight,
    onTertiary = Color.White,
    error = Brand.DangerOnLight,
    onError = Color.White,
    background = Brand.Ivory,
    onBackground = Brand.PlumInk,
    surface = Brand.LightCard,
    onSurface = Brand.PlumInk,
    surfaceVariant = Brand.LightVariant,
    onSurfaceVariant = Color(0xFF5C4A63),
    outline = Brand.MutedPlum,
    outlineVariant = Brand.LightVariant,
)

/**
 * Six-step type scale (audit P0-1): 56 / 40 / 28 / 21 / 16 / 14 (+12 caption).
 * Serif (Fraunces) for display/headline/title voice; Inter for body/label.
 * Numeral-bearing styles carry tabular figures so dates and countdowns
 * don't jitter as digits change.
 */
private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal,
        fontSize = 56.sp, lineHeight = 62.sp, fontFeatureSettings = "tnum",
    ),
    displayMedium = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal,
        fontSize = 40.sp, lineHeight = 46.sp, fontFeatureSettings = "tnum",
    ),
    headlineLarge = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal,
        fontSize = 40.sp, lineHeight = 46.sp, fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal,
        fontSize = 28.sp, lineHeight = 34.sp, fontFeatureSettings = "tnum",
    ),
    headlineSmall = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Medium,
        fontSize = 21.sp, lineHeight = 27.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Medium,
        fontSize = 21.sp, lineHeight = 27.sp, fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 22.sp, fontFeatureSettings = "tnum",
    ),
    titleSmall = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 19.sp, fontFeatureSettings = "tnum",
    ),
    bodyLarge = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 24.sp, fontFeatureSettings = "tnum",
    ),
    bodyMedium = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 21.sp, fontFeatureSettings = "tnum",
    ),
    bodySmall = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 17.sp, fontFeatureSettings = "tnum",
    ),
    labelLarge = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 19.sp, fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp,
        fontFeatureSettings = "tnum",
    ),
)

// Radius ladder (audit P1-2): controls 12, cards 24, sheets 28, heroes 36.
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun AppTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
