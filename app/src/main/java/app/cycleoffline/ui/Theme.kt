package app.cycleoffline.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
 * Serif headlines, pill shapes, orbital moon-phase ring. No green.
 * Reference: ~/workspace/femin-offline-design/.stitch/designs/selvane-home.png
 */
object Brand {
    const val AppName = "Selvane"
    const val Tagline = "Your cycle, by moonlight. Private and fully offline."
    val PlumInk = Color(0xFF17101F)
    val RaisedPlum = Color(0xFF241830)
    val PlumDeep = Color(0xFF2E1E3D)
    val RoseGold = Color(0xFFC98A7D)
    val RoseSoft = Color(0xFFE0AC9E)
    val Violet = Color(0xFF9B7EB8)
    val Apricot = Color(0xFFE8C4A0)
    val Ivory = Color(0xFFF3EBE3)
    val IvoryDim = Color(0xFFC9BCCB)
    val MutedPlum = Color(0xFF8A7A96)
    val CardDark = RaisedPlum
    val Fertile = Violet
    val Period = RoseGold
    // Light mode: ivory ground, plum ink text, deeper rose for contrast.
    val RoseDeep = Color(0xFFA05F52)
    val VioletDeep = Color(0xFF715C96)
    val LightCard = Color(0xFFFBF6EF)
    val LightVariant = Color(0xFFEEE1D6)
}

private val DarkScheme = darkColorScheme(
    primary = Brand.RoseGold,
    onPrimary = Brand.PlumInk,
    primaryContainer = Brand.PlumDeep,
    onPrimaryContainer = Brand.Ivory,
    secondary = Brand.Violet,
    onSecondary = Brand.PlumInk,
    tertiary = Brand.Apricot,
    onTertiary = Brand.PlumInk,
    background = Brand.PlumInk,
    onBackground = Brand.Ivory,
    surface = Brand.RaisedPlum,
    onSurface = Brand.Ivory,
    surfaceVariant = Brand.PlumDeep,
    onSurfaceVariant = Brand.IvoryDim,
    outline = Brand.MutedPlum,
)

private val LightScheme = lightColorScheme(
    primary = Brand.RoseDeep,
    onPrimary = Color.White,
    primaryContainer = Brand.LightVariant,
    onPrimaryContainer = Brand.PlumInk,
    secondary = Brand.VioletDeep,
    onSecondary = Color.White,
    tertiary = Brand.RoseGold,
    onTertiary = Brand.PlumInk,
    background = Brand.Ivory,
    onBackground = Brand.PlumInk,
    surface = Brand.LightCard,
    onSurface = Brand.PlumInk,
    surfaceVariant = Brand.LightVariant,
    onSurfaceVariant = Color(0xFF5C4A63),
    outline = Brand.MutedPlum,
)

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 56.sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 36.sp, lineHeight = 42.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp),
)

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
