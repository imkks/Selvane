package app.cycleoffline.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Selvane shared components — Moonphase Plum parity layer.
 * Creative direction: your cycle as a moonphase, kept in a private night garden.
 * Tokens live in Theme.kt (Brand); this file owns the repeated shapes:
 * header + mode pill, moon-phase dots, night-garden backdrop, pill CTA,
 * raised-plum search, steppers, privacy note, designed empty state.
 */

/** Five moon-phase dots, centre dot lit rose — first-run / wellbeing motif. */
@Composable
fun MoonDots(modifier: Modifier = Modifier, litIndex: Int = 2) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        val colors = listOf(
            Brand.MutedPlum.copy(alpha = 0.6f), Brand.RoseGold.copy(alpha = 0.45f),
            Brand.RoseGold, Brand.RoseGold.copy(alpha = 0.45f), Brand.MutedPlum.copy(alpha = 0.6f),
        )
        colors.forEachIndexed { i, c ->
            Box(Modifier.size(if (i == litIndex) 11.dp else 8.dp).clip(CircleShape).background(c))
        }
    }
}

/** Quiet night-garden backdrop: faint orbit rings + stars behind a hero. */
@Composable
fun NightGarden(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.42f
            listOf(0.34f, 0.46f).forEach { frac ->
                drawCircle(
                    color = Brand.Ivory.copy(alpha = 0.05f),
                    radius = size.width * frac,
                    center = Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
                )
            }
            // Deterministic star field (no randomness — stable across recompositions)
            val stars = listOf(
                0.12f to 0.10f, 0.82f to 0.08f, 0.68f to 0.20f, 0.24f to 0.26f,
                0.90f to 0.34f, 0.08f to 0.44f, 0.55f to 0.06f, 0.38f to 0.14f,
            )
            stars.forEachIndexed { i, (fx, fy) ->
                drawCircle(
                    color = if (i % 3 == 0) Brand.Apricot.copy(alpha = 0.55f) else Brand.Ivory.copy(alpha = 0.35f),
                    radius = (if (i % 3 == 0) 2.2f else 1.5f).dp.toPx(),
                    center = Offset(size.width * fx, size.height * fy),
                )
            }
            // Crescent moon, top-right of the orbit
            val moon = Offset(cx + size.width * 0.30f, cy - size.height * 0.30f)
            drawCircle(Brand.Apricot.copy(alpha = 0.85f), radius = 13.dp.toPx(), center = moon)
            drawCircle(Brand.PlumInk, radius = 11.dp.toPx(), center = moon + Offset(6.dp.toPx(), -3.dp.toPx()))
        }
        content()
    }
}

/** Avatar initial disc (design: 'A' disc). Real initial from the user's name. */
@Composable
fun AvatarDisc(name: String, modifier: Modifier = Modifier, size: Int = 44) {
    val initial = name.trim().firstOrNull()?.uppercase() ?: "S"
    Box(
        modifier.size(size.dp).clip(CircleShape)
            .background(Brand.PlumDeep)
            .border(1.dp, Brand.RoseGold.copy(alpha = 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, fontFamily = FontFamily.Serif, fontSize = (size * 0.42f).sp, color = Brand.RoseSoft)
    }
}

/**
 * App header: avatar + Selvane wordmark + mode pill showing the CURRENT mode
 * (design flaw fix — pregnancy header must not say 'Period'). Pill is a real
 * mode switcher dropdown.
 */
@Composable
fun SelvaneHeader(
    settings: Settings,
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    centeredWordmark: Boolean = false,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (centeredWordmark) {
            AvatarDisc(settings.userName, Modifier.clickable(onClick = onProfile))
            Text(Brand.AppName, fontFamily = FontFamily.Serif, fontSize = 27.sp,
                color = MaterialTheme.colorScheme.onBackground)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AvatarDisc(settings.userName, Modifier.clickable(onClick = onProfile))
                Text(Brand.AppName, fontFamily = FontFamily.Serif, fontSize = 27.sp,
                    color = MaterialTheme.colorScheme.onBackground)
            }
        }
        Box {
            Row(
                Modifier.clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { menu = true }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(modePillLabel(settings.mode), color = Brand.RoseSoft,
                    fontWeight = FontWeight.Medium, fontSize = 15.sp)
                Text("⌄", color = Brand.RoseSoft, fontSize = 15.sp)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                Mode.values().forEach { m ->
                    DropdownMenuItem(
                        text = { Text(m.label + if (m == settings.mode) "  ✓" else "") },
                        onClick = { menu = false; onMode(m) },
                    )
                }
            }
        }
    }
}

fun modePillLabel(mode: Mode): String = when (mode) {
    Mode.PERIOD -> "Period"
    Mode.TTC -> "Conceiving"
    Mode.PREGNANCY -> "Pregnancy"
}

fun modeLongLabel(mode: Mode): String = when (mode) {
    Mode.PERIOD -> "Period tracking mode"
    Mode.TTC -> "Trying to conceive mode"
    Mode.PREGNANCY -> "Pregnancy tracking mode"
}

/** Full-width rose pill CTA (design: Get started / Save today / Log symptoms). */
@Composable
fun RosePillButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().height(62.dp)
            .clip(RoundedCornerShape(50))
            .background(if (enabled) Brand.RoseGold else Brand.RoseGold.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Brand.PlumInk, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Raised-plum pill search field (design flaw fix: never white). */
@Composable
fun SearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = Brand.Violet, modifier = Modifier.size(22.dp))
        Spacer(Modifier.size(12.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp,
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(Brand.RoseGold),
            modifier = Modifier.weight(1f).padding(vertical = 14.dp),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
                }
                inner()
            },
        )
        if (value.isNotEmpty()) {
            Icon(Icons.Filled.Close, contentDescription = "Clear search",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).clickable { onValueChange("") })
        }
    }
}

/** Eyebrow label: letterspaced caps in rose (design: TODAY'S AFFIRMATION etc.). */
@Composable
fun Eyebrow(text: String, color: Color = Brand.RoseGold) {
    Text(
        text.uppercase(),
        color = color,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 2.sp,
    )
}

/** Stepper row card (design: Water / Sleep / Weight with − + discs). */
@Composable
fun StepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    minusEnabled: Boolean = true,
    plusEnabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(3.dp))
            Text(valueText, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        }
        StepperDisc("−", "Decrease $label", minusEnabled, onMinus)
        Spacer(Modifier.size(12.dp))
        StepperDisc("+", "Increase $label", plusEnabled, onPlus)
    }
}

@Composable
private fun StepperDisc(
    glyph: String,
    desc: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(46.dp).clip(CircleShape)
            .background(Brand.PlumDeep.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, fontSize = 22.sp,
            color = if (enabled) Brand.RoseSoft else Brand.MutedPlum)
    }
}

/** Privacy caption with lock (design footer on Home / Pregnancy). */
@Composable
fun PrivacyNote(text: String = "Everything stays on your phone. No account, no cloud.") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Filled.Lock, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium)
    }
}

/** Designed empty state: moon dots + serif line + optional action. Never invented numbers. */
@Composable
fun EmptyState(title: String, body: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MoonDots()
        Spacer(Modifier.height(14.dp))
        Text(title, fontFamily = FontFamily.Serif, fontSize = 20.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            RosePillButton(actionLabel, onClick = onAction)
        }
    }
}

/** Botanical night-garden art for the Discover featured card (drawn, not copied imagery). */
@Composable
fun NightGardenArt(modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(Brush.verticalGradient(listOf(Brand.PlumDeep, Brand.RaisedPlum))),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // Stems rising from the bottom, moonflowers + buds — plum/violet/rose only, no green.
            val stems = listOf(0.18f, 0.34f, 0.50f, 0.66f, 0.82f)
            stems.forEachIndexed { i, fx ->
                val x = size.width * fx
                val topY = size.height * (0.18f + (i % 3) * 0.10f)
                drawLine(
                    color = Brand.Violet.copy(alpha = 0.45f),
                    start = Offset(x, size.height),
                    end = Offset(x + (i - 2) * 8.dp.toPx(), topY),
                    strokeWidth = 2.dp.toPx(),
                )
                // Flower: 5 petals around an apricot centre
                val cx = x + (i - 2) * 8.dp.toPx()
                for (p in 0 until 5) {
                    val a = Math.toRadians(p * 72.0 - 90.0)
                    drawCircle(
                        color = if (i % 2 == 0) Brand.Ivory.copy(alpha = 0.85f) else Brand.RoseSoft.copy(alpha = 0.8f),
                        radius = 7.dp.toPx(),
                        center = Offset(cx + (11.dp.toPx() * cos(a)).toFloat(), topY + (11.dp.toPx() * sin(a)).toFloat()),
                    )
                }
                drawCircle(Brand.Apricot, radius = 4.dp.toPx(), center = Offset(cx, topY))
                // Buds along the stem
                for (b in 1..3) {
                    val by = topY + (size.height - topY) * b / 4f
                    drawCircle(
                        color = Brand.Violet.copy(alpha = 0.7f),
                        radius = 3.5.dp.toPx(),
                        center = Offset(x + if (b % 2 == 0) 9.dp.toPx() else -9.dp.toPx(), by),
                    )
                }
            }
            // Crescent moon
            val moon = Offset(size.width * 0.86f, size.height * 0.16f)
            drawCircle(Brand.Apricot.copy(alpha = 0.9f), radius = 15.dp.toPx(), center = moon)
            drawCircle(Brand.PlumDeep, radius = 13.dp.toPx(), center = moon + Offset(7.dp.toPx(), -4.dp.toPx()))
        }
    }
}

/** Chevron row used across Profile (design: label … value ›). */
@Composable
fun SettingsRow(
    label: String,
    value: String? = null,
    labelColor: Color? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), fontSize = 16.sp,
            color = labelColor ?: MaterialTheme.colorScheme.onSurface)
        if (value != null) {
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
            Spacer(Modifier.size(8.dp))
        }
        if (trailing != null) trailing()
        else if (onClick != null) {
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}
