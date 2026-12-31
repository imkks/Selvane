package app.cycleoffline.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Selvane — Moonphase Plum (picked by Keshav, 26 Dec 2026).
 * Plum-ink #17101F, raised plum #241830, rose-gold #C98A7D,
 * muted violet #9B7EB8, apricot #E8C4A0, ivory #F3EBE3.
 * Serif headlines, orbital moon-phase ring. No green.
 * Unslop full pass (0.4.1): quiet chrome, richness only in the ring and
 * the check-in moon; 4dp spacing grid, nested radii, hairline borders.
 * Reference: ~/workspace/femin-offline-design/.stitch/designs/selvane-home.png
 *
 * Wave 1 craft (UX-ROADMAP #6/#9, ux-audit-craft P0-1/P0-4/P1-4):
 *  - System type (Keshav's call, 27 Dec 2026, v0.4.5): platform serif for
 *    display, platform sans for UI — no bundled fonts, no fetch, CI-clean.
 *    The exact look varies by phone/OEM.
 *  - Semantic colour: one job per colour (see the alias block in [Brand]).
 *  - Contrast fixes: MutedPlum lifted, light RoseDeep deepened — every
 *    text-on-surface pairing below is ≥4.5:1 (ratios in comments).
 */
object Brand {
    const val AppName = "Selvane"
    const val Tagline = "Your cycle, by moonlight"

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

    /** Hairline border on dark: ivory at 8%. Depth = surface step + hairline. */
    val HairlineDark = Ivory.copy(alpha = 0.08f)

    /** Hairline border on light: plum ink at 8%. */
    val HairlineLight = PlumInk.copy(alpha = 0.08f)

    /**
     * Light-mode outline. MutedPlum is only 2.71:1 on Ivory — below the
     * 3:1 floor for meaningful borders/icons — so light outlines take
     * this deeper plum: 5.20:1 on Ivory, 5.70:1 on LightCard,
     * 4.78:1 on LightVariant. (Dark keeps MutedPlum, 4.79:1+ there.)
     */
    val OutlineOnLight = Color(0xFF6E5A7E)

    // ---- Surface containers (Moonphase Plum ladder) ----------------------
    // Menus, sheets, dialogs and other Material surfaces read
    // surfaceContainer*, which otherwise fall back to the stock
    // Material purple-grey tonal palette — off-brand in both themes.
    // Dark ladder steps up from PlumInk through RaisedPlum/PlumDeep;
    // Ivory on the highest step is 11.53:1, IvoryDim 7.47:1.
    val ContainerDarkLowest = Color(0xFF120B18)
    val ContainerDarkLow = Color(0xFF1D1329)
    val ContainerDarkHigh = PlumDeep
    val ContainerDarkHighest = Color(0xFF38264A)

    // Light ladder steps down from warm white through LightCard to
    // LightVariant and one step deeper; PlumInk on the deepest step
    // is 13.0:1, onSurfaceVariant (#5C4A63) 5.62:1.
    val ContainerLightLowest = Color(0xFFFFFBF5)
    val ContainerLight = Color(0xFFF6EEE3)
    val ContainerLightHighest = Color(0xFFE6D5C6)
}


/** Theme choice (v0.7.3): System follows the phone; Light/Dark pin it. */
enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"), LIGHT("light", "Light"), DARK("dark", "Dark");
    companion object {
        fun fromKey(key: String?): ThemeMode? = entries.firstOrNull { it.key == key }
        /** Migration: explicit new key wins; legacy darkTheme Boolean pins
         *  Dark/Light so existing users keep their look; neither -> System. */
        fun migrate(key: String?, legacyDark: Boolean?): ThemeMode =
            fromKey(key) ?: when (legacyDark) {
                true -> DARK; false -> LIGHT; null -> SYSTEM
            }
    }
}
fun ThemeMode.resolveDark(systemDark: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemDark; ThemeMode.LIGHT -> false; ThemeMode.DARK -> true
}

/**
 * Semantic palette (v0.7.3 equal light theme; v0.7.4 variant B).
 * Light B (Keshav's pick): ivory ground, plum cards — dark asset art
 * melts edge-to-edge into plum card surfaces with ivory text, no ivory
 * veil; plum text and deepened rose live on the ivory ground; long
 * reading stays on a warm-white surface. Screens read [palette], never
 * raw Brand colours. Historic field names keep their dark-theme jobs
 * (RaisedPlum = card, Ivory = on-card text); the explicit Ground/Card
 * fields name the two contexts variant B separates, and the
 * *ContentColor helpers resolve accent/secondary text against the
 * surface she is actually reading on (LocalContentColor).
 */
data class SelvanePalette(
    val dark: Boolean,
    val PlumInk: Color, val RaisedPlum: Color, val PlumDeep: Color,
    val RoseGold: Color, val RoseSoft: Color, val Violet: Color,
    val Apricot: Color, val Ivory: Color, val IvoryDim: Color,
    val MutedPlum: Color, val IconDim: Color,
    val Period: Color, val Fertile: Color, val Ovulation: Color,
    val PregnancyAccent: Color, val Today: Color, val Cta: Color,
    val OnCta: Color, val Selected: Color, val Danger: Color,
    val Success: Color, val Hairline: Color,
    val Ground: Color, val OnGround: Color, val OnGroundDim: Color,
    val GroundAccent: Color, val Card: Color, val OnCard: Color,
    val OnCardDim: Color, val CardAccent: Color, val CardScrim: Color,
    val ReaderSurface: Color,
)
val DarkPalette = SelvanePalette(
    dark = true,
    PlumInk = Brand.PlumInk, RaisedPlum = Brand.RaisedPlum, PlumDeep = Brand.PlumDeep,
    RoseGold = Brand.RoseGold, RoseSoft = Brand.RoseSoft, Violet = Brand.Violet,
    Apricot = Brand.Apricot, Ivory = Brand.Ivory, IvoryDim = Brand.IvoryDim,
    MutedPlum = Brand.MutedPlum, IconDim = Brand.IconDim,
    Period = Brand.Period, Fertile = Brand.Fertile, Ovulation = Brand.Ovulation,
    PregnancyAccent = Brand.PregnancyAccent, Today = Brand.Today, Cta = Brand.Cta,
    OnCta = Brand.OnCta, Selected = Brand.Selected, Danger = Brand.Danger,
    Success = Brand.Success, Hairline = Brand.HairlineDark,
    Ground = Brand.PlumInk, OnGround = Brand.Ivory, OnGroundDim = Brand.IvoryDim,
    GroundAccent = Brand.RoseGold, Card = Brand.RaisedPlum, OnCard = Brand.Ivory,
    OnCardDim = Brand.IvoryDim, CardAccent = Brand.RoseGold,
    CardScrim = Brand.PlumInk, ReaderSurface = Brand.PlumInk,
)
val LightPalette = SelvanePalette(
    dark = false,
    // Variant B: PlumInk field is the ivory ground role; cards stay plum
    // so heroes/backgrounds/status art sit edge-to-edge with ivory text.
    PlumInk = Brand.Ivory, RaisedPlum = Brand.RaisedPlum, PlumDeep = Brand.PlumDeep,
    RoseGold = Brand.RoseGold, RoseSoft = Brand.RoseSoft, Violet = Brand.Violet,
    Apricot = Brand.Apricot, Ivory = Brand.Ivory, IvoryDim = Brand.IvoryDim,
    MutedPlum = Brand.MutedPlum, IconDim = Brand.IvoryDim,
    Period = Brand.Period, Fertile = Brand.Fertile, Ovulation = Brand.Ovulation,
    PregnancyAccent = Brand.PregnancyAccent, Today = Brand.Today,
    Cta = Brand.CtaOnLight, OnCta = Color.White,
    Selected = Brand.RoseGold, Danger = Brand.DangerOnLight,
    Success = Color(0xFF7A5A1E), Hairline = Brand.HairlineLight,
    Ground = Brand.Ivory, OnGround = Brand.PlumInk,
    OnGroundDim = Color(0xFF5C4A63), GroundAccent = Brand.RoseDeep,
    Card = Brand.RaisedPlum, OnCard = Brand.Ivory, OnCardDim = Brand.IvoryDim,
    CardAccent = Brand.RoseGold, CardScrim = Brand.PlumInk,
    ReaderSurface = Brand.LightCard,
)
/**
 * Current semantic palette, backed by snapshot state so Canvas draw
 * lambdas and plain helper functions can read it too (a CompositionLocal
 * cannot be read there). AppTheme sets it before composing children;
 * readers recompose when it flips. Defaults to dark for previews/tests.
 */
private var currentPalette by mutableStateOf(DarkPalette)
val palette: SelvanePalette get() = currentPalette

/** True when the inherited content colour is the light on-card ivory. */
@Composable
private fun onCardSurface(): Boolean {
    val c = LocalContentColor.current
    return palette.dark || c == Brand.Ivory || c == Brand.IvoryDim
}
/** Secondary text for the surface in context: ivory-dim on plum cards,
 *  plum-dim on the ivory ground / warm reader. Both >=4.5:1. */
@Composable fun secondaryContentColor(): Color =
    if (onCardSurface()) palette.OnCardDim else palette.OnGroundDim
/** Rose accent text/icons in context: rose-soft on plum, rose-deep on ivory. */
@Composable fun accentContentColor(): Color =
    if (onCardSurface()) Brand.RoseSoft else Brand.RoseDeep
@Composable fun roseGoldContentColor(): Color =
    if (onCardSurface()) Brand.RoseGold else Brand.RoseDeep
@Composable fun apricotContentColor(): Color =
    if (onCardSurface()) Brand.Apricot else Brand.PregnancyOnLight
@Composable fun violetContentColor(): Color =
    if (onCardSurface()) Brand.Violet else Brand.VioletDeep
@Composable fun dangerContentColor(): Color =
    if (onCardSurface()) Brand.Danger else Brand.DangerOnLight
@Composable fun successContentColor(): Color =
    if (onCardSurface()) Brand.Success else Color(0xFF7A5A1E)
@Composable fun iconContentColor(): Color = secondaryContentColor()
@Composable fun mutedContentColor(): Color =
    if (onCardSurface()) Brand.MutedPlum else Brand.OutlineOnLight

/**
 * Spacing tokens — everything on the 4dp grid (unslop pass 1).
 * Page edge 24, card padding 20, group gap 16, related gap 8, section 32.
 */
object Space {
    val Xxs = 4.dp
    val Xs = 8.dp
    val Sm = 12.dp
    val Md = 16.dp
    val Lg = 20.dp
    val Xl = 24.dp
    val Section = 32.dp
    val Xxl = 40.dp
    val Page = 24.dp
    val Card = 20.dp
}

/**
 * Radius ladder (unslop pass 7) — nested: inner = outer - padding.
 * Pill is deliberate only for the primary CTA and chips; cards and panels
 * get real radii so the eye can tell a surface from a control.
 */
object Radius {
    val Control = RoundedCornerShape(12.dp)
    val Card = RoundedCornerShape(16.dp)
    val Panel = RoundedCornerShape(20.dp)
    val SheetTop = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val Pill = RoundedCornerShape(50)
}

/**
 * System type families (Keshav's call, 27 Dec 2026): no bundled fonts and
 * no font fetch — DisplaySerif is the platform serif, UiSans the platform
 * sans. This removes the CI failure class entirely (gitignored TTFs absent
 * on clean checkouts) and ~1.2 MB from the APK. Trade-off, accepted: the
 * exact serif/sans look varies by phone/OEM, and weights are resolved (or
 * synthesized) by the platform.
 *
 * Use [DisplaySerif] for voice moments (wordmark, phase, week, affirmation,
 * article titles) and [UiSans] for data and controls. Screens should prefer
 * these aliases / MaterialTheme.typography so a future type change stays
 * one edit here.
 */
object SelvaneFonts {
    /** Platform serif — display/voice moments. */
    val DisplaySerif: FontFamily = FontFamily.Serif

    /** Platform sans — body, labels, data and controls. */
    val UiSans: FontFamily = FontFamily.SansSerif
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
    surfaceContainerLowest = Brand.ContainerDarkLowest,
    surfaceContainerLow = Brand.ContainerDarkLow,
    surfaceContainer = Brand.RaisedPlum,
    surfaceContainerHigh = Brand.ContainerDarkHigh,
    surfaceContainerHighest = Brand.ContainerDarkHighest,
    outline = Brand.MutedPlum,
    outlineVariant = Brand.HairlineDark,
)

private val LightScheme = lightColorScheme(
    // Variant B: ivory ground, plum card surfaces, ivory on-card text.
    // Dialogs/menus take the plum container ladder so Material text
    // roles stay correct; sheets set containerColor = background
    // (ivory) explicitly at their call sites.
    primary = Brand.CtaOnLight,
    onPrimary = Color.White,
    primaryContainer = Brand.PlumDeep,
    onPrimaryContainer = Brand.Ivory,
    secondary = Brand.VioletDeep,
    onSecondary = Color.White,
    secondaryContainer = Brand.PlumDeep,
    onSecondaryContainer = Brand.Ivory,
    tertiary = Brand.PregnancyOnLight,
    onTertiary = Color.White,
    error = Brand.DangerOnLight,
    onError = Color.White,
    background = Brand.Ivory,
    onBackground = Brand.PlumInk,
    surface = Brand.RaisedPlum,
    onSurface = Brand.Ivory,
    surfaceVariant = Brand.PlumDeep,
    onSurfaceVariant = Brand.IvoryDim,
    surfaceContainerLowest = Brand.ContainerDarkLowest,
    surfaceContainerLow = Brand.ContainerDarkLow,
    surfaceContainer = Brand.RaisedPlum,
    surfaceContainerHigh = Brand.ContainerDarkHigh,
    surfaceContainerHighest = Brand.ContainerDarkHighest,
    outline = Brand.OutlineOnLight,
    outlineVariant = Brand.HairlineLight,
)

/**
 * Type scale (v0.4.7, ai-design-check pass): stepped down one notch from
 * v0.4.6 at Keshav's direction ("big fonts") — 36 / 30 / 28 / 22 / 18 /
 * 16 / 14 / 12. Serif carries voice (display/headline/titleLarge), sans
 * carries data and controls. Line-height ratios: display ~1.17, title
 * ~1.27, body ~1.45. Every screen takes sizes from here via
 * MaterialTheme.typography; raw fontSize literals outside this file are
 * type-scale errors (see ai-design-check.json + DESIGN-CHECK.md).
 * Numeral-bearing styles carry tabular figures.
 */
private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal,
        fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = "tnum",
    ),
    displayMedium = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal,
        fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.25).sp, fontFeatureSettings = "tnum",
    ),
    displaySmall = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal,
        fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.25).sp, fontFeatureSettings = "tnum",
    ),
    headlineLarge = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal,
        fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.25).sp, fontFeatureSettings = "tnum",
    ),
    headlineMedium = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal,
        fontSize = 22.sp, lineHeight = 28.sp, fontFeatureSettings = "tnum",
    ),
    headlineSmall = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Medium,
        fontSize = 18.sp, lineHeight = 24.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Medium,
        fontSize = 18.sp, lineHeight = 24.sp, fontFeatureSettings = "tnum",
    ),
    titleMedium = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp, lineHeight = 22.sp, fontFeatureSettings = "tnum",
    ),
    titleSmall = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum",
    ),
    bodyLarge = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 23.sp, fontFeatureSettings = "tnum",
    ),
    bodyMedium = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum",
    ),
    bodySmall = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 17.sp, fontFeatureSettings = "tnum",
    ),
    labelLarge = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum",
    ),
    labelMedium = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp, fontFeatureSettings = "tnum",
    ),
    labelSmall = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Medium,
        fontSize = 12.sp, lineHeight = 16.sp,
        fontFeatureSettings = "tnum",
    ),
)

/**
 * Settings-row text steps (v0.7.1, Profile alignment pass): the value
 * sitting at the right edge of a row is 15sp — one step under the 16sp
 * bodyLarge label, one over 14sp bodyMedium prose — and a quiet group
 * header is 13sp. Defined here so raw sizes stay in Theme.kt; rows take
 * these roles instead of hand-picking sizes per screen.
 */
object RowTextStyles {
    val value = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 20.sp, fontFeatureSettings = "tnum",
    )
    val section = TextStyle(
        fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Medium,
        fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = "tnum",
    )
}

/**
 * One-pane reader text steps (v0.6.1): three persisted sizes for long
 * articles, all on the type scale (14/16/18) with generous line-height
 * for continuous reading. Defined here so raw sizes stay in Theme.kt.
 */
object ReaderTextStyles {
    val body = listOf(
        TextStyle(fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
        TextStyle(fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 25.sp),
        TextStyle(fontFamily = SelvaneFonts.UiSans, fontWeight = FontWeight.Normal, fontSize = 18.sp, lineHeight = 28.sp),
    )
    val heading = listOf(
        TextStyle(fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
        TextStyle(fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
        TextStyle(fontFamily = SelvaneFonts.DisplaySerif, fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp),
    )
}

// Radius ladder (unslop pass 7): control 12, card 16, panel 20.
private val AppShapes = Shapes(
    extraSmall = Radius.Control,
    small = Radius.Control,
    medium = Radius.Card,
    large = Radius.Panel,
    extraLarge = Radius.Panel,
)

@Composable
fun AppTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    currentPalette = if (dark) DarkPalette else LightPalette
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
