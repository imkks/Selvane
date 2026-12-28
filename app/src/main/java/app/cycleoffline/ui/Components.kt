package app.cycleoffline.ui

import android.provider.Settings as AndroidSettings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import app.cycleoffline.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Selvane shared components — Moonphase Plum parity layer.
 * Creative direction: your cycle as a moonphase, kept in a private night garden.
 * Tokens live in Theme.kt (Brand); this file owns the repeated shapes:
 * header + mode pill, moon-phase dots, night-garden backdrop, pill CTA,
 * raised-plum search, steppers, privacy note, designed empty state.
 *
 * Wave 1 craft (UX-ROADMAP #7/#9/#10, ux-audit-craft P0-2/P0-4/P0-5/P1-4):
 * motion + haptics language, shape-encoded phase markers, a living garden
 * driven by real logged data, 48dp touch targets and TalkBack semantics.
 * All existing public signatures are preserved; new params have defaults
 * that reproduce the previous look.
 */

// ---------------------------------------------------------------------------
// Motion + haptics language (audit P0-2)
// Three durations, one decelerate easing. Motion conveys meaning — ring
// sweep, moon travel, save bloom, mode cross-fade — and never loops or
// pulses. Everything respects reduced motion.
// ---------------------------------------------------------------------------

object SelvaneMotion {
    const val QuickMs = 160
    const val StandardMs = 320
    const val GentleMs = 480

    /** Single easing for the whole app: gentle decelerate, no bounce. */
    val Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun <T> spec(durationMs: Int = StandardMs): TweenSpec<T> =
        tween(durationMillis = durationMs, easing = Easing)
}

/**
 * True when the user has turned animations off system-wide
 * (Settings.Global.ANIMATOR_DURATION_SCALE == 0, e.g. "Remove animations"
 * accessibility setting or developer options). All Selvane motion helpers
 * check this and snap to their final state instead of animating.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            AndroidSettings.Global.getFloat(
                context.contentResolver,
                AndroidSettings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        } catch (e: Exception) {
            false
        }
    }
}

enum class SelvaneHaptic {
    /** Subtle tick: selection, stepper, chip, mode change. */
    Tick,

    /** Firmer confirmation: saved, period logged, week turned. */
    Confirm,
}

/**
 * Returns a haptic performer. Usage:
 * `val haptic = rememberSelvaneHaptics(); haptic(SelvaneHaptic.Tick)`
 * Crash-safe: haptics are best-effort and never throw into the UI.
 */
@Composable
fun rememberSelvaneHaptics(): (SelvaneHaptic) -> Unit {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) {
        { kind: SelvaneHaptic ->
            try {
                feedback.performHapticFeedback(
                    when (kind) {
                        SelvaneHaptic.Tick -> HapticFeedbackType.TextHandleMove
                        SelvaneHaptic.Confirm -> HapticFeedbackType.LongPress
                    },
                )
            } catch (e: Exception) {
                // Haptics must never take the UI down with them.
            }
        }
    }
}

/** Convenience for the common case: a single subtle tick. */
@Composable
fun rememberHapticTick(): () -> Unit {
    val haptics = rememberSelvaneHaptics()
    return remember(haptics) { { haptics(SelvaneHaptic.Tick) } }
}

/**
 * Animated 0f..1f fraction for ring arcs: sweeps in on first composition,
 * then travels smoothly whenever [target] changes (day rollover, mode
 * switch). Snaps instantly under reduced motion. Bounded — no infinite
 * animation, nothing leaks.
 */
@Composable
fun rememberRingSweep(
    target: Float,
    durationMs: Int = SelvaneMotion.GentleMs,
): State<Float> {
    val reduced = rememberReducedMotion()
    val clamped = target.coerceIn(0f, 1f)
    val anim = remember { Animatable(if (reduced) clamped else 0f) }
    LaunchedEffect(clamped, reduced, durationMs) {
        if (reduced) anim.snapTo(clamped)
        else anim.animateTo(clamped, SelvaneMotion.spec(durationMs))
    }
    return remember(anim) { derivedStateOf { anim.value } }
}

/** Animated angle (degrees) for the today-moon travelling around the ring. */
@Composable
fun rememberMoonTravel(
    targetDegrees: Float,
    durationMs: Int = SelvaneMotion.GentleMs,
): State<Float> {
    val reduced = rememberReducedMotion()
    val anim = remember { Animatable(targetDegrees) }
    LaunchedEffect(targetDegrees, reduced, durationMs) {
        if (reduced) anim.snapTo(targetDegrees)
        else anim.animateTo(targetDegrees, SelvaneMotion.spec(durationMs))
    }
    return remember(anim) { derivedStateOf { anim.value } }
}

/**
 * Cross-fade between states (mode switch, phase change, tab content).
 * Instant swap under reduced motion.
 */
@Composable
fun <T> SelvaneCrossFade(
    targetState: T,
    modifier: Modifier = Modifier,
    label: String = "selvaneCrossFade",
    content: @Composable (T) -> Unit,
) {
    val reduced = rememberReducedMotion()
    Crossfade(
        targetState = targetState,
        modifier = modifier,
        animationSpec = SelvaneMotion.spec(if (reduced) 0 else SelvaneMotion.StandardMs),
        label = label,
        content = content,
    )
}

/** Mode-switch cross-fade: ring centre / hero content re-colours per mode. */
@Composable
fun ModeCrossFade(
    mode: Mode,
    modifier: Modifier = Modifier,
    content: @Composable (Mode) -> Unit,
) {
    SelvaneCrossFade(targetState = mode, modifier = modifier, label = "modeCrossFade", content = content)
}

/** Accent colour a mode is felt by: period rose, conceiving violet, pregnancy apricot. */
fun modeAccent(mode: Mode): Color = when (mode) {
    Mode.PERIOD -> Brand.Period
    Mode.TTC -> Brand.Fertile
    Mode.PREGNANCY -> Brand.PregnancyAccent
    Mode.POSTPARTUM -> Brand.RoseSoft
    Mode.BABY -> Brand.Success
}

/**
 * Save bloom: a soft ring expanding once from the save control when
 * [trigger] increments (pass a save counter; 0 = never saved yet, no bloom).
 * Overlay it on the button: `Box { RosePillButton(...); SaveBloom(saves, Modifier.matchParentSize()) }`
 * Bounded single run, decorative for TalkBack, silent under reduced motion
 * (the haptic + copy carry the confirmation there).
 */
@Composable
fun SaveBloom(
    trigger: Int,
    modifier: Modifier = Modifier,
    color: Color = Brand.RoseSoft,
) {
    val reduced = rememberReducedMotion()
    val progress = remember { Animatable(0f) }
    var showing by remember { mutableStateOf(false) }
    LaunchedEffect(trigger, reduced) {
        if (trigger > 0 && !reduced) {
            showing = true
            progress.snapTo(0f)
            progress.animateTo(1f, SelvaneMotion.spec(SelvaneMotion.GentleMs))
            showing = false
        } else {
            showing = false
        }
    }
    if (showing) {
        Canvas(modifier.clearAndSetSemantics { }) {
            val p = progress.value.coerceIn(0f, 1f)
            val maxRadius = size.minDimension / 2f
            drawCircle(
                color = color.copy(alpha = (1f - p) * 0.65f),
                radius = maxRadius * (0.35f + 0.65f * p),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Shape-encoded phase markers (audit P0-4)
// One job per colour AND one shape per phase, so period / fertile /
// ovulation / pregnancy / today stay distinguishable in greyscale and for
// colour-vision deficiency: disc / diamond / ring+star / crescent / ring+dot.
// ---------------------------------------------------------------------------

enum class PhaseKind { Period, Fertile, Ovulation, Pregnancy, Today, Neutral }

fun PhaseKind.color(): Color = when (this) {
    PhaseKind.Period -> Brand.Period
    PhaseKind.Fertile -> Brand.Fertile
    PhaseKind.Ovulation -> Brand.Ovulation
    PhaseKind.Pregnancy -> Brand.PregnancyAccent
    PhaseKind.Today -> Brand.Today
    PhaseKind.Neutral -> Brand.MutedPlum
}

fun PhaseKind.label(): String = when (this) {
    PhaseKind.Period -> "Period"
    PhaseKind.Fertile -> "Fertile window"
    PhaseKind.Ovulation -> "Ovulation estimate"
    PhaseKind.Pregnancy -> "Pregnancy"
    PhaseKind.Today -> "Today"
    PhaseKind.Neutral -> "Cycle day"
}

/**
 * Small phase glyph with a shape unique to the phase. Decorative by default
 * (the neighbouring label carries the meaning); pass [contentDescription]
 * when the marker stands alone.
 */
@Composable
fun PhaseMarker(
    kind: PhaseKind,
    modifier: Modifier = Modifier,
    size: Dp = 12.dp,
    color: Color = kind.color(),
    contentDescription: String? = null,
) {
    val semantics = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier.clearAndSetSemantics { }
    }
    Canvas(modifier.size(size).then(semantics)) {
        val canvasSize = this.size
        val r = canvasSize.minDimension / 2f
        val c = center
        when (kind) {
            PhaseKind.Period -> drawCircle(color, radius = r * 0.82f, center = c)
            PhaseKind.Fertile -> {
                val diamond = Path().apply {
                    moveTo(c.x, c.y - r)
                    lineTo(c.x + r * 0.78f, c.y)
                    lineTo(c.x, c.y + r)
                    lineTo(c.x - r * 0.78f, c.y)
                    close()
                }
                drawPath(diamond, color)
            }
            PhaseKind.Ovulation -> {
                drawCircle(color, radius = r * 0.92f, center = c, style = Stroke(1.4.dp.toPx()))
                // Four-point star at the centre.
                val star = Path().apply {
                    val outer = r * 0.62f
                    val inner = r * 0.20f
                    for (i in 0 until 8) {
                        val radius = if (i % 2 == 0) outer else inner
                        val angle = Math.toRadians(i * 45.0 - 90.0)
                        val x = c.x + (radius * cos(angle)).toFloat()
                        val y = c.y + (radius * sin(angle)).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                drawPath(star, color)
            }
            PhaseKind.Pregnancy -> {
                // Crescent: disc with an offset disc cleared out of it.
                with(drawContext.canvas) {
                    saveLayer(Rect(Offset.Zero, canvasSize), Paint())
                    drawCircle(color, radius = r * 0.92f, center = c)
                    drawCircle(
                        Color.Transparent,
                        radius = r * 0.78f,
                        center = c + Offset(r * 0.55f, -r * 0.28f),
                        blendMode = BlendMode.Clear,
                    )
                    restore()
                }
            }
            PhaseKind.Today -> {
                drawCircle(color, radius = r * 0.92f, center = c, style = Stroke(1.8.dp.toPx()))
                drawCircle(color, radius = r * 0.30f, center = c)
            }
            PhaseKind.Neutral ->
                drawCircle(color, radius = r * 0.78f, center = c, style = Stroke(1.4.dp.toPx()))
        }
    }
}

/** Legend row: shape marker + label, spoken as one node. */
@Composable
fun PhaseLegendItem(
    kind: PhaseKind,
    label: String = kind.label(),
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.semantics(mergeDescendants = true) { contentDescription = label }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PhaseMarker(kind, size = 12.dp)
        Text(
            label, Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Calendar day cell with redundant shape encoding (audit P0-4/P1-4):
 * period = filled rose disc, fertile = dashed violet ring + diamond,
 * ovulation = ivory ring + star, pregnancy = apricot crescent ring,
 * today = apricot ring. 48dp minimum touch target, one TalkBack node
 * ("14, fertile window, today") instead of colour-only meaning.
 */
@Composable
fun SelvaneCalendarCell(
    day: Int,
    modifier: Modifier = Modifier,
    kind: PhaseKind? = null,
    isToday: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val spoken = contentDescription ?: buildString {
        append(day.toString())
        if (kind != null && kind != PhaseKind.Neutral) append(", ").append(kind.label().lowercase())
        if (isToday) append(", today")
        if (selected) append(", selected")
    }
    val haptic = rememberHapticTick()
    Box(
        modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .background(if (selected) Brand.PlumDeep else Color.Transparent)
            .then(
                if (onClick != null) {
                    Modifier.clickable(enabled = enabled) { haptic(); onClick() }
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) {
                this.contentDescription = spoken
                if (onClick != null) role = Role.Button
                if (!enabled) disabled()
                if (selected) stateDescription = "Selected"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            val canvasSize = this.size
        val r = canvasSize.minDimension / 2f - 4.dp.toPx()
            val alpha = if (enabled) 1f else 0.4f
            when (kind) {
                PhaseKind.Period ->
                    drawCircle(Brand.Period.copy(alpha = alpha), radius = r, center = center)
                PhaseKind.Fertile -> {
                    // Dashed ring: readable without colour.
                    val dashes = 8
                    for (i in 0 until dashes) {
                        drawArc(
                            color = Brand.Fertile.copy(alpha = alpha),
                            startAngle = i * (360f / dashes) + 6f,
                            sweepAngle = (360f / dashes) - 14f,
                            useCenter = false,
                            topLeft = Offset(center.x - r, center.y - r),
                            size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }
                PhaseKind.Ovulation ->
                    drawCircle(Brand.Ovulation.copy(alpha = alpha), radius = r, center = center, style = Stroke(2.dp.toPx()))
                PhaseKind.Pregnancy ->
                    drawArc(
                        color = Brand.PregnancyAccent.copy(alpha = alpha),
                        startAngle = -60f, sweepAngle = 300f, useCenter = false,
                        topLeft = Offset(center.x - r, center.y - r),
                        size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                else -> Unit
            }
            if (isToday) {
                drawCircle(
                    Brand.Today.copy(alpha = alpha),
                    radius = r + 2.dp.toPx(), center = center,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                day.toString(),
                style = MaterialTheme.typography.bodyLarge.tabular(),
                fontWeight = if (isToday || selected) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    !enabled -> Brand.MutedPlum
                    kind == PhaseKind.Period -> Brand.PlumInk
                    else -> MaterialTheme.colorScheme.onSurface
                },
            )
            if (kind == PhaseKind.Fertile || kind == PhaseKind.Ovulation || kind == PhaseKind.Pregnancy) {
                PhaseMarker(kind, size = 8.dp)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Living night garden (audit P0-5)
// The garden encodes real data: moon phase follows cycle position, lit
// stars / blooms count days logged. All positions are deterministic
// (seeded formulas, no randomness), so nothing flickers on recomposition.
// Defaults reproduce the previous decorative look exactly.
// ---------------------------------------------------------------------------

/** Deterministic pseudo-random fraction in [0,1) from a seed — stable forever. */
private fun seededFraction(seed: Int): Float {
    val v = sin(seed * 12.9898) * 43758.5453
    return (v - kotlin.math.floor(v)).toFloat()
}

/**
 * Five moon-phase dots, centre dot lit rose — first-run / wellbeing motif.
 * Drive it from real data: [phaseProgress] (0f..1f through the cycle) moves
 * the lit dot, or [litCount] (0..5, e.g. days logged this week) fills that
 * many dots. Decorative unless [contentDescription] is given.
 */
@Composable
fun MoonDots(
    modifier: Modifier = Modifier,
    litIndex: Int = 2,
    litCount: Int? = null,
    phaseProgress: Float? = null,
    contentDescription: String? = null,
) {
    val semantics = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier.clearAndSetSemantics { }
    }
    val effectiveLit = phaseProgress
        ?.let { (it.coerceIn(0f, 1f) * 4f).roundToInt() }
        ?: litIndex.coerceIn(0, 4)
    Row(
        modifier.then(semantics),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until 5) {
            val (color, dotSize) = if (litCount != null) {
                if (i < litCount.coerceIn(0, 5)) Brand.RoseGold to 12.dp
                else Brand.MutedPlum.copy(alpha = 0.35f) to 8.dp
            } else {
                when (abs(i - effectiveLit)) {
                    0 -> Brand.RoseGold to 12.dp
                    1 -> Brand.RoseGold.copy(alpha = 0.45f) to 8.dp
                    else -> Brand.MutedPlum.copy(alpha = 0.6f) to 8.dp
                }
            }
            Box(Modifier.size(dotSize).clip(CircleShape).background(color))
        }
    }
}

/**
 * Quiet night-garden backdrop: faint orbit rings + stars behind a hero.
 * Living version: [litCount] stars are lit (default 8 = previous look;
 * pass days logged this cycle, capped sensibly by the caller),
 * [bloomCount] small moonflowers grow along the bottom (pass days logged
 * or weeks turned), and [phaseProgress] (0f new → 0.5f half → 1f full)
 * sets the moon's illumination from real cycle position. Decorative
 * unless [contentDescription] is given.
 */
@Composable
fun NightGarden(
    modifier: Modifier = Modifier,
    litCount: Int = 8,
    bloomCount: Int = 0,
    phaseProgress: Float? = null,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    Box(modifier) {
        val semantics = if (contentDescription != null) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier.clearAndSetSemantics { }
        }
        Canvas(Modifier.fillMaxSize().then(semantics)) {
            val cx = size.width / 2f
            val cy = size.height * 0.42f
            listOf(0.34f, 0.46f).forEach { frac ->
                drawCircle(
                    color = Brand.Ivory.copy(alpha = 0.05f),
                    radius = size.width * frac,
                    center = Offset(cx, cy),
                    style = Stroke(1.dp.toPx()),
                )
            }
            // Deterministic star field (no randomness — stable across recompositions).
            // The first eight are the original hand-placed stars; any beyond
            // that come from a seeded formula, so litCount can grow with logs.
            val baseStars = listOf(
                0.12f to 0.10f, 0.82f to 0.08f, 0.68f to 0.20f, 0.24f to 0.26f,
                0.90f to 0.34f, 0.08f to 0.44f, 0.55f to 0.06f, 0.38f to 0.14f,
            )
            val stars = litCount.coerceIn(0, 40)
            for (i in 0 until stars) {
                val (fx, fy) = if (i < baseStars.size) {
                    baseStars[i]
                } else {
                    (0.04f + 0.92f * seededFraction(i * 2 + 1)) to
                        (0.04f + 0.52f * seededFraction(i * 2 + 2))
                }
                drawCircle(
                    color = if (i % 3 == 0) Brand.Apricot.copy(alpha = 0.4f) else Brand.Ivory.copy(alpha = 0.22f),
                    radius = (if (i % 3 == 0) 1.6f else 1.2f).dp.toPx(),
                    center = Offset(size.width * fx, size.height * fy),
                )
            }
            // Blooms along the bottom — one per logged day / week turned.
            val blooms = bloomCount.coerceIn(0, 14)
            for (i in 0 until blooms) {
                val fx = 0.06f + 0.88f * seededFraction(i * 3 + 11)
                val stemTop = size.height * (0.90f - 0.10f * seededFraction(i * 3 + 12))
                val x = size.width * fx
                drawLine(
                    color = Brand.Violet.copy(alpha = 0.28f),
                    start = Offset(x, size.height),
                    end = Offset(x, stemTop),
                    strokeWidth = 1.4.dp.toPx(),
                )
                for (p in 0 until 5) {
                    val a = Math.toRadians(p * 72.0 - 90.0)
                    drawCircle(
                        color = if (i % 2 == 0) Brand.Ivory.copy(alpha = 0.55f) else Brand.RoseSoft.copy(alpha = 0.5f),
                        radius = 4.dp.toPx(),
                        center = Offset(
                            x + (8.dp.toPx() * cos(a)).toFloat(),
                            stemTop + (8.dp.toPx() * sin(a)).toFloat(),
                        ),
                    )
                }
                drawCircle(Brand.Apricot.copy(alpha = 0.9f), radius = 2.4.dp.toPx(), center = Offset(x, stemTop))
            }
            // Moon, top-right of the orbit. phaseProgress drives illumination:
            // 0 = new (thin crescent), 0.5 = half, 1 = full.
            val moon = Offset(cx + size.width * 0.30f, cy - size.height * 0.30f)
            drawCircle(Brand.Apricot.copy(alpha = 0.85f), radius = 12.dp.toPx(), center = moon)
            val overlayOffset = if (phaseProgress == null) {
                Offset(8.dp.toPx(), -4.dp.toPx())
            } else {
                val p = phaseProgress.coerceIn(0f, 1f)
                Offset((-2f + p * 26f).dp.toPx(), (-3f * (1f - p)).dp.toPx())
            }
            drawCircle(Brand.PlumInk, radius = 12.dp.toPx(), center = moon + overlayOffset)
        }
        content()
    }
}

/**
 * Avatar initial disc. Real initial from the user's name; with no name
 * yet, Selvane's moon — never a hardcoded letter pretending to be hers.
 * Decorative (the row/header beside it carries the label).
 */
@Composable
fun AvatarDisc(name: String, modifier: Modifier = Modifier, size: Int = 44) {
    val initial = name.trim().firstOrNull()?.uppercase()
    Box(
        modifier.size(size.dp).clip(CircleShape)
            // Scheme roles, not raw Brand: in light mode the disc is
            // LightVariant with a RoseDeep initial (4.82:1); dark keeps
            // PlumDeep (primaryContainer there) with RoseGold (5.42:1).
            .background(MaterialTheme.colorScheme.primaryContainer)
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                CircleShape,
            )
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        if (initial != null) {
            Text(
                initial, color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                style = if (size >= 64) MaterialTheme.typography.displayMedium
                else MaterialTheme.typography.titleLarge,
                maxLines = 1,
            )
        } else {
            Icon(
                SelvaneIcons.Moon, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size((size / 2).dp),
            )
        }
    }
}

/**
 * App header (distill): avatar + mode pill only — no wordmark. The pill
 * shows the CURRENT mode (pregnancy header must not say 'Period') and is a
 * real mode switcher dropdown. 48dp touch targets throughout.
 *
 * [centeredWordmark] is kept for call-site compatibility and ignored:
 * there is no wordmark to centre any more.
 */
@Composable
fun SelvaneHeader(
    settings: Settings,
    onMode: (Mode) -> Unit,
    onProfile: () -> Unit,
    centeredWordmark: Boolean = false,
) {
    var menu by remember { mutableStateOf(false) }
    val haptic = rememberHapticTick()
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .clickable { haptic(); onProfile() }
                .semantics { contentDescription = "Profile"; role = Role.Button },
            contentAlignment = Alignment.Center,
        ) {
            AvatarDisc(settings.userName)
        }
        Spacer(Modifier.weight(1f))
        // Weight budget: the pill may take the leftover width but never
        // push the avatar off screen; its label ellipsizes first.
        Box(Modifier.weight(2f, fill = false)) {
            Row(
                Modifier.clip(Radius.Pill)
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { haptic(); menu = true }
                    .semantics {
                        contentDescription = "Mode: ${modePillLabel(settings.mode)}. Change mode"
                        role = Role.Button
                    }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PhaseMarker(
                    kind = when (settings.mode) {
                        Mode.PERIOD -> PhaseKind.Period
                        Mode.TTC -> PhaseKind.Fertile
                        Mode.PREGNANCY -> PhaseKind.Pregnancy
                        Mode.POSTPARTUM -> PhaseKind.Today
                        Mode.BABY -> PhaseKind.Neutral
                    },
                    size = 12.dp,
                )
                Text(
                    stringResource(
                        when (settings.mode) {
                            Mode.PERIOD -> R.string.mode_period
                            Mode.TTC -> R.string.mode_trying
                            Mode.PREGNANCY -> R.string.mode_pregnancy
                            Mode.POSTPARTUM -> R.string.mode_postpartum
                            Mode.BABY -> R.string.mode_baby
                        },
                    ),
                    Modifier.weight(1f, fill = false),
                    // primary, not raw RoseSoft (1.85:1 on the light
                    // card): RoseGold on dark, RoseDeep on light
                    // (5.75:1 on LightCard) — text-grade both themes.
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Icon(SelvaneIcons.ChevronDown, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(SelvaneIcons.IconSize))
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                Mode.values().forEach { m ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    when (m) {
                                        Mode.PERIOD -> R.string.mode_period
                                        Mode.TTC -> R.string.mode_trying_to_conceive
                                        Mode.PREGNANCY -> R.string.mode_pregnancy
                                        Mode.POSTPARTUM -> R.string.mode_postpartum
                                        Mode.BABY -> R.string.mode_baby
                                    },
                                ),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        },
                        // Separate trailing icon: the check can never be
                        // ellipsized away with a long mode label.
                        trailingIcon = if (m == settings.mode) {
                            {
                                Icon(
                                    SelvaneIcons.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(SelvaneIcons.IconSize),
                                )
                            }
                        } else null,
                        onClick = { menu = false; haptic(); onMode(m) },
                    )
                }
            }
        }
    }
}

fun modePillLabel(mode: Mode): String = when (mode) {
    Mode.PERIOD -> "Period"
    Mode.TTC -> "Trying"
    Mode.PREGNANCY -> "Pregnancy"
    Mode.POSTPARTUM -> "Postpartum"
    Mode.BABY -> "Baby"
}

fun modeLongLabel(mode: Mode): String = when (mode) {
    Mode.PERIOD -> "Period"
    Mode.TTC -> "Trying to conceive"
    Mode.PREGNANCY -> "Pregnancy"
    Mode.POSTPARTUM -> "Postpartum recovery"
    Mode.BABY -> "Baby"
}

/** Full-width rose pill CTA (design: Get started / Save today / Log symptoms). */
@Composable
fun RosePillButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val haptic = rememberHapticTick()
    Box(
        modifier.fillMaxWidth().height(56.dp)
            .clip(Radius.Pill)
            .background(if (enabled) Brand.Cta else Brand.Cta.copy(alpha = 0.4f))
            .clickable(enabled = enabled) { haptic(); onClick() }
            .semantics(mergeDescendants = true) {
                contentDescription = text
                role = Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, Modifier.padding(horizontal = 16.dp),
            color = Brand.OnCta, style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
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
    val haptic = rememberHapticTick()
    Row(
        modifier.fillMaxWidth().clip(Radius.Control)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, Radius.Control)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // onSurfaceVariant, not IconDim/IvoryDim (1.54:1 on ivory):
        // same colour on dark, deep plum on light.
        Icon(SelvaneIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(SelvaneIcons.IconSize))
        Spacer(Modifier.size(12.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .padding(vertical = 12.dp)
                .semantics { contentDescription = placeholder },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    Text(
                        // outline, not raw MutedPlum (2.98:1 on the
                        // light card): MutedPlum on dark (unchanged),
                        // OutlineOnLight on light (5.70:1 on LightCard)
                        // — quieter than entered text, still readable.
                        placeholder, color = MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                inner()
                }
            },
        )
        if (value.isNotEmpty()) {
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .clickable { haptic(); onValueChange("") }
                    .semantics { contentDescription = "Clear search"; role = Role.Button },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SelvaneIcons.Close, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Section label, kept quiet (distill): sentence case, small moon dot,
 * labelMedium. Use at most once per screen — group headers in lists are
 * plain muted text, not eyebrows.
 */
@Composable
fun Eyebrow(text: String, color: Color? = null) {
    // Default through the scheme, not raw RoseGold (2.40:1 on ivory):
    // primary is RoseGold on dark (unchanged) and RoseDeep on light
    // (5.24:1). Callers passing a colour pass a scheme role too
    // (e.g. secondary for violet), never a raw Brand colour.
    val resolved = color ?: MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
        // tertiary, not raw Apricot (1.39:1 on ivory): Apricot on
        // dark (unchanged), deepened apricot on light.
        Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)))
        Text(
            text,
            Modifier.weight(1f, fill = false),
            color = resolved,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}


/**
 * The one chip (unslop v0.4.6): pill is deliberate for chips, selection is
 * a quiet surface step + rose hairline — never a filled rose block, so the
 * primary CTA stays the only saturated element on screen. 48dp target.
 * Click handler is last, per the trailing-lambda rule.
 */
@Composable
fun SelvaneChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    enabled: Boolean = true,
    // Navigation/action chips (e.g. a table-of-contents jump) pass
    // selectable = false: [selected] then only styles the chip and
    // TalkBack must not announce a selection state it doesn't have.
    selectable: Boolean = true,
    onClick: () -> Unit,
) {
    val haptic = rememberHapticTick()
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(Radius.Pill)
            // Selected fill/border through the scheme: raw PlumDeep in
            // light mode put plum-ink label text on a plum ground
            // (1.21:1). primaryContainer is PlumDeep in dark (unchanged)
            // and LightVariant in light; the primary border is >=4.8:1
            // on both grounds, so selection never rests on a faint edge.
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                Radius.Pill,
            )
            .clickable(enabled = enabled) { haptic(); onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
                if (selectable) this.selected = selected
                if (!enabled) disabled()
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                leadingIcon, contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(SelvaneIcons.IconSize),
            )
        }
        Text(
            label,
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Back link with the thin-line chevron — replaces the "‹" text glyph. */
@Composable
fun BackLink(onBack: () -> Unit) {
    val haptic = rememberHapticTick()
    Row(
        Modifier.heightIn(min = 48.dp)
            .clip(Radius.Control)
            .clickable { haptic(); onBack() }
            .padding(end = 12.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "Back"
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // primary, not raw RoseSoft (1.69:1 on ivory): RoseGold on dark
        // (5.94:1 on RaisedPlum), RoseDeep on light (5.24:1 on Ivory) —
        // text-grade in both themes, icon well over the 3:1 floor.
        Icon(
            SelvaneIcons.ChevronLeft, contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(SelvaneIcons.IconSize),
        )
        Text(
            "Back", color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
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
        Modifier.fillMaxWidth().clip(Radius.Card)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = Space.Card, vertical = Space.Md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                label, color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                valueText, fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyLarge.tabular(),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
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
    val haptic = rememberHapticTick()
    Box(
        Modifier.size(48.dp).clip(CircleShape)
            .background(Brand.PlumDeep.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled) { haptic(); onClick() }
            .semantics(mergeDescendants = true) {
                contentDescription = desc
                role = Role.Button
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            glyph, style = MaterialTheme.typography.titleLarge,
            color = if (enabled) Brand.RoseSoft else Brand.MutedPlum,
        )
    }
}

/**
 * Privacy caption with lock — one quiet line (distill). Long text
 * ellipsizes visually; TalkBack still hears the whole line. Prefer the
 * default short form; most screens should not repeat it at all.
 */
@Composable
fun PrivacyNote(text: String = "Only on this phone") {
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = text },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            SelvaneIcons.Lock, contentDescription = null,
            tint = Brand.IconDim, modifier = Modifier.size(SelvaneIcons.IconSize),
        )
        Text(
            text, Modifier.weight(1f, fill = false),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Designed empty state: moon dots + serif line + optional action. Never invented numbers. */
@Composable
fun EmptyState(title: String, body: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().clip(Radius.Card)
            .background(MaterialTheme.colorScheme.surface)
            .padding(Space.Card),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MoonDots()
        Spacer(Modifier.height(16.dp))
        Text(
            title, style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            RosePillButton(actionLabel, onClick = onAction)
        }
    }
}

/**
 * Botanical night-garden art for the Discover featured card (drawn, not
 * copied imagery). Living version: [bloomCount] stems are in flower
 * (default 5 = previous look; pass e.g. trimester or weeks turned, 0..9),
 * [phaseProgress] sets the moon's illumination. Decorative unless
 * [contentDescription] is given.
 */
@Composable
fun NightGardenArt(
    modifier: Modifier = Modifier,
    bloomCount: Int = 3,
    phaseProgress: Float? = null,
    contentDescription: String? = null,
) {
    Box(
        modifier.clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(Brand.PlumDeep),
    ) {
        val semantics = if (contentDescription != null) {
            Modifier.semantics { this.contentDescription = contentDescription }
        } else {
            Modifier.clearAndSetSemantics { }
        }
        Canvas(Modifier.fillMaxSize().then(semantics)) {
            // Stems rising from the bottom, moonflowers + buds — plum/violet/rose only, no green.
            val count = bloomCount.coerceIn(0, 9)
            val stems = if (count == 3) {
                listOf(0.30f, 0.50f, 0.70f)
            } else {
                (0 until count).map { i ->
                    if (count == 1) 0.50f else 0.14f + 0.72f * i / (count - 1)
                }
            }
            stems.forEachIndexed { i, fx ->
                val x = size.width * fx
                val topY = size.height * (0.18f + (i % 3) * 0.10f)
                val lean = (i - (count - 1) / 2f) * 8.dp.toPx()
                drawLine(
                    color = Brand.Violet.copy(alpha = 0.35f),
                    start = Offset(x, size.height),
                    end = Offset(x + lean, topY),
                    strokeWidth = 2.dp.toPx(),
                )
                // Flower: 5 petals around an apricot centre
                val cx = x + lean
                for (p in 0 until 5) {
                    val a = Math.toRadians(p * 72.0 - 90.0)
                    drawCircle(
                        color = if (i % 2 == 0) Brand.Ivory.copy(alpha = 0.65f) else Brand.RoseSoft.copy(alpha = 0.6f),
                        radius = 6.dp.toPx(),
                        center = Offset(cx + (9.dp.toPx() * cos(a)).toFloat(), topY + (9.dp.toPx() * sin(a)).toFloat()),
                    )
                }
                drawCircle(Brand.Apricot, radius = 4.dp.toPx(), center = Offset(cx, topY))
            }
            // Crescent moon (illumination follows phaseProgress when given)
            val moon = Offset(size.width * 0.86f, size.height * 0.16f)
            drawCircle(Brand.Apricot.copy(alpha = 0.9f), radius = 12.dp.toPx(), center = moon)
            val overlayOffset = if (phaseProgress == null) {
                Offset(8.dp.toPx(), -4.dp.toPx())
            } else {
                val p = phaseProgress.coerceIn(0f, 1f)
                Offset((-2f + p * 30f).dp.toPx(), (-4f * (1f - p)).dp.toPx())
            }
            drawCircle(Brand.PlumDeep, radius = 10.dp.toPx(), center = moon + overlayOffset)
        }
    }
}

/**
 * The one value-column cap for every settings-style row (SettingsRow,
 * SelvaneToggleRow, and Profile's CheckRow/SliderBlock): a value may
 * take at most 45% of the row width, so the label always keeps the
 * majority and can wrap to two full lines instead of ellipsising
 * behind a long value at 360dp / fontScale 1.3. A row whose label is
 * short and wrappable while its value is the data (Cycle & dates)
 * may pass a larger fraction explicitly — the label's two-line wrap
 * is then the guarantee instead of the cap.
 */
internal const val RowValueMaxFraction = 0.45f

/**
 * Chevron row used across Profile: label left, then value + quiet
 * chevron as ONE group pinned to the right edge, so every chevron sits
 * in the same column whatever the value's length. The label is the only
 * weighted child — it takes the leftover width and may wrap to two
 * lines; the value is capped at [RowValueMaxFraction] of the row
 * (one line, ellipsised), so at 360dp / fontScale 1.3 the two can
 * never overlap or push the chevron off-row, and the label keeps
 * enough width to wrap in full rather than truncate.
 * ~56dp tall, whole row clickable, TalkBack hears "label, value" as
 * one button ([valueDescription] spells out a shortened value).
 *
 * PARAMETER ORDER IS LOAD-BEARING: [onClick] must stay LAST. Call sites use
 * trailing-lambda syntax — `SettingsRow("Cycle length", "28 days") { toggle() }`
 * — and Kotlin binds a trailing lambda to the last parameter. When [trailing]
 * was last (v0.4.2), those click handlers silently became trailing *content*,
 * executed during composition: toggleRow flipped state on every recomposition,
 * an infinite loop that crashed Profile instantly on tap. Named-argument
 * calls (`trailing = { Switch(...) }`) are unaffected by the order.
 */
@Composable
fun SettingsRow(
    label: String,
    value: String? = null,
    labelColor: Color? = null,
    valueDescription: String? = null,
    valueMaxFraction: Float = RowValueMaxFraction,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    // Chevron optical centre sits ~5dp above the text baseline (half
    // the x-height), so it lines up with the first line of a wrapped
    // label instead of floating at the two-line block's centre.
    val chevronBaselineOffset = with(LocalDensity.current) { 5.dp.roundToPx() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val valueMaxWidth = maxWidth * valueMaxFraction
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(
                if (onClick != null) {
                    Modifier.semantics(mergeDescendants = true) {
                        contentDescription = if (value != null) {
                            "$label, ${valueDescription ?: value}"
                        } else {
                            label
                        }
                        role = Role.Button
                    }
                } else {
                    Modifier.semantics(mergeDescendants = true) {
                        contentDescription = if (value != null) {
                            "$label, ${valueDescription ?: value}"
                        } else {
                            label
                        }
                    }
                },
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Label, value and chevron share the first line's baseline
        // (different type sizes would otherwise float against each
        // other, and a centred chevron drifts when the label wraps).
        Text(
            label, Modifier.weight(1f).alignByBaseline(),
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor ?: MaterialTheme.colorScheme.onSurface,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (value != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                value,
                Modifier.widthIn(max = valueMaxWidth).alignByBaseline(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = RowTextStyles.value,
                textAlign = TextAlign.End,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        } else if (onClick != null) {
            Spacer(Modifier.width(8.dp))
            // Fixed 20dp box at the row's right edge: one chevron column
            // down the whole screen, aligned with the identity row's.
            // alignBy puts its optical centre on the label's first
            // baseline, wrapped label or not.
            Box(
                Modifier.size(SelvaneIcons.IconSize)
                    .alignBy { it.measuredHeight / 2 + chevronBaselineOffset },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SelvaneIcons.ChevronRight, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(SelvaneIcons.IconSize),
                )
            }
        }
    }
    }
}
/**
 * The one toggle grammar (distill): label left (takes the leftover width,
 * may wrap to two lines rather than truncating a setting's name), an
 * optional quiet value (e.g. a reminder time) right-aligned before the
 * switch, and a standard Material switch (52×32dp track) pinned to the
 * right edge. ~56dp tall; the WHOLE row toggles (the switch itself is
 * display-only, onCheckedChange = null), and TalkBack hears one switch
 * named "label, value" with its on/off state ([valueDescription]
 * spells out a shortened value, and is spoken even when [value] is
 * hidden because the toggle is off). The optional sublabel sits under
 * the whole row, so label and value can share the first line's
 * baseline exactly as in [SettingsRow] instead of the value floating
 * at the centre of a label+sublabel block. Explanations live in
 * Privacy & terms, not under the row.
 *
 * [onChange] stays LAST for trailing-lambda call sites, same rule as
 * [SettingsRow].
 */
@Composable
fun SelvaneToggleRow(
    label: String,
    checked: Boolean,
    value: String? = null,
    enabled: Boolean = true,
    sublabel: String? = null,
    valueDescription: String? = null,
    onChange: (Boolean) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val valueMaxWidth = maxWidth * RowValueMaxFraction
    Column(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(
                value = checked, enabled = enabled, role = Role.Switch,
                onValueChange = onChange,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = when {
                    valueDescription != null -> "$label, $valueDescription"
                    value != null -> "$label, $value"
                    else -> label
                }
            }
            .padding(vertical = 8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Label and value share the first line's baseline (the
            // SettingsRow rule): different type sizes would otherwise
            // float against each other, and a wrapped label would
            // leave the value centred on the two-line block.
            Text(
                label, Modifier.weight(1f).alignByBaseline(),
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (value != null) {
                Spacer(Modifier.width(12.dp))
                Text(
                    value,
                    Modifier.widthIn(max = valueMaxWidth).alignByBaseline(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = RowTextStyles.value,
                    textAlign = TextAlign.End,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            // Standard switch size, right edge: 52×32dp track centred
            // in a 48dp-tall slot so the row rhythm matches the
            // chevron rows.
            Box(
                Modifier.size(width = 52.dp, height = 48.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Switch(
                    checked = checked, onCheckedChange = null, enabled = enabled,
                    modifier = Modifier.size(width = 52.dp, height = 32.dp),
                )
            }
        }
        if (sublabel != null) {
            Text(
                sublabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
}
