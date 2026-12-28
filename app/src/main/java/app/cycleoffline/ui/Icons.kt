package app.cycleoffline.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Selvane's own thin-line icon set (unslop pass 3).
 *
 * One set, one stroke (1.5 on a 24 grid), round caps and joins, no fill —
 * except [Heart], where fill *is* the state (liked / baby & mom). Icons take
 * the colour of their text role at the call site; they never carry their own
 * hue. Drawn in code, so no binary assets and no stock Material filled set.
 * Rendered at [IconSize] everywhere.
 */
object SelvaneIcons {

    /** The one icon size used across the app. */
    val IconSize = 20.dp

    private fun lineIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = IconSize,
            defaultHeight = IconSize,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.5f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    val Home: ImageVector = lineIcon("SelvaneHome") {
        moveTo(4f, 11f); lineTo(12f, 4f); lineTo(20f, 11f)
        moveTo(6f, 9.5f); lineTo(6f, 20f); lineTo(18f, 20f); lineTo(18f, 9.5f)
        moveTo(10f, 20f); lineTo(10f, 15f); lineTo(14f, 15f); lineTo(14f, 20f)
    }

    val Calendar: ImageVector = lineIcon("SelvaneCalendar") {
        moveTo(4f, 6f); lineTo(20f, 6f); lineTo(20f, 20f); lineTo(4f, 20f); close()
        moveTo(4f, 10f); lineTo(20f, 10f)
        moveTo(8f, 4f); lineTo(8f, 8f)
        moveTo(16f, 4f); lineTo(16f, 8f)
        // The signature moon-phase dot marks today inside the calendar.
        moveTo(12f, 13.5f); lineTo(12f, 13.6f)
    }

    val HeartOutline: ImageVector = lineIcon("SelvaneHeartOutline") { heartPath() }

    /** Filled heart — fill is the state (liked, baby & mom), not decoration. */
    val Heart: ImageVector = ImageVector.Builder(
        name = "SelvaneHeart",
        defaultWidth = IconSize,
        defaultHeight = IconSize,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.5f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = { heartPath() },
        )
    }.build()

    val Person: ImageVector = lineIcon("SelvanePerson") {
        moveTo(12f, 11f)
        curveTo(14.2f, 11f, 16f, 9.2f, 16f, 7f)
        curveTo(16f, 4.8f, 14.2f, 3f, 12f, 3f)
        curveTo(9.8f, 3f, 8f, 4.8f, 8f, 7f)
        curveTo(8f, 9.2f, 9.8f, 11f, 12f, 11f)
        moveTo(4.5f, 21f)
        curveTo(5.5f, 16.5f, 8.5f, 14.5f, 12f, 14.5f)
        curveTo(15.5f, 14.5f, 18.5f, 16.5f, 19.5f, 21f)
    }

    val Lock: ImageVector = lineIcon("SelvaneLock") {
        moveTo(5f, 11f); lineTo(19f, 11f); lineTo(19f, 20f); lineTo(5f, 20f); close()
        moveTo(8f, 11f); lineTo(8f, 8f)
        curveTo(8f, 5.8f, 9.8f, 4f, 12f, 4f)
        curveTo(14.2f, 4f, 16f, 5.8f, 16f, 8f)
        lineTo(16f, 11f)
        moveTo(12f, 14.5f); lineTo(12f, 16.5f)
    }

    val Search: ImageVector = lineIcon("SelvaneSearch") {
        moveTo(11f, 18f)
        curveTo(14.9f, 18f, 18f, 14.9f, 18f, 11f)
        curveTo(18f, 7.1f, 14.9f, 4f, 11f, 4f)
        curveTo(7.1f, 4f, 4f, 7.1f, 4f, 11f)
        curveTo(4f, 14.9f, 7.1f, 18f, 11f, 18f)
        moveTo(16.5f, 16.5f); lineTo(20.5f, 20.5f)
    }

    val Close: ImageVector = lineIcon("SelvaneClose") {
        moveTo(6f, 6f); lineTo(18f, 18f)
        moveTo(18f, 6f); lineTo(6f, 18f)
    }

    val ArrowForward: ImageVector = lineIcon("SelvaneArrowForward") {
        moveTo(4f, 12f); lineTo(19f, 12f)
        moveTo(14f, 6f); lineTo(20f, 12f); lineTo(14f, 18f)
    }

    val Refresh: ImageVector = lineIcon("SelvaneRefresh") {
        moveTo(20f, 12f)
        curveTo(20f, 16.4f, 16.4f, 20f, 12f, 20f)
        curveTo(7.6f, 20f, 4f, 16.4f, 4f, 12f)
        curveTo(4f, 7.6f, 7.6f, 4f, 12f, 4f)
        curveTo(14.5f, 4f, 16.7f, 5.1f, 18.2f, 6.8f)
        moveTo(18.5f, 3.5f); lineTo(18.5f, 7.5f); lineTo(14.5f, 7.5f)
    }

    val Check: ImageVector = lineIcon("SelvaneCheck") {
        moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 7f)
    }

    val CheckCircle: ImageVector = lineIcon("SelvaneCheckCircle") {
        moveTo(12f, 21f)
        curveTo(17f, 21f, 21f, 17f, 21f, 12f)
        curveTo(21f, 7f, 17f, 3f, 12f, 3f)
        curveTo(7f, 3f, 3f, 7f, 3f, 12f)
        curveTo(3f, 17f, 7f, 21f, 12f, 21f)
        moveTo(8.5f, 12.5f); lineTo(11f, 15f); lineTo(15.5f, 9.5f)
    }

    val Delete: ImageVector = lineIcon("SelvaneDelete") {
        moveTo(4f, 6.5f); lineTo(20f, 6.5f)
        moveTo(9.5f, 6.5f); lineTo(9.5f, 4.5f); lineTo(14.5f, 4.5f); lineTo(14.5f, 6.5f)
        moveTo(6f, 6.5f); lineTo(7f, 20f); lineTo(17f, 20f); lineTo(18f, 6.5f)
        moveTo(10f, 10.5f); lineTo(10.4f, 16.5f)
        moveTo(14f, 10.5f); lineTo(13.6f, 16.5f)
    }

    val Moon: ImageVector = lineIcon("SelvaneMoon") {
        moveTo(20f, 14.5f)
        curveTo(18.6f, 18.4f, 15.2f, 21f, 11.2f, 21f)
        curveTo(6.7f, 21f, 3f, 17.3f, 3f, 12.8f)
        curveTo(3f, 8.8f, 5.6f, 5.4f, 9.5f, 4f)
        curveTo(8.2f, 5.8f, 7.5f, 7.9f, 7.5f, 10.2f)
        curveTo(7.5f, 15f, 11.4f, 18.9f, 16.2f, 18.9f)
        curveTo(17.6f, 18.9f, 18.9f, 18.5f, 20f, 17.8f)
        close()
    }

    val Leaf: ImageVector = lineIcon("SelvaneLeaf") {
        moveTo(5f, 19f)
        curveTo(5f, 11f, 10f, 5.5f, 20f, 4f)
        curveTo(19.5f, 14f, 14f, 19f, 7f, 19f)
        moveTo(5f, 19f)
        curveTo(8f, 14f, 12f, 10f, 17f, 7f)
    }

    val Sound: ImageVector = lineIcon("SelvaneSound") {
        moveTo(4f, 10f); lineTo(8f, 10f); lineTo(13f, 5.5f); lineTo(13f, 18.5f)
        lineTo(8f, 14f); lineTo(4f, 14f); close()
        moveTo(16f, 9.5f)
        curveTo(17.2f, 10.8f, 17.2f, 13.2f, 16f, 14.5f)
        moveTo(18.5f, 7f)
        curveTo(20.6f, 9.4f, 20.6f, 14.6f, 18.5f, 17f)
    }

    val Chart: ImageVector = lineIcon("SelvaneChart") {
        moveTo(4f, 4f); lineTo(4f, 20f); lineTo(20f, 20f)
        moveTo(7.5f, 15.5f); lineTo(11f, 11f); lineTo(14f, 13.5f); lineTo(18f, 8f)
    }

    val ChevronDown: ImageVector = lineIcon("SelvaneChevronDown") {
        moveTo(6f, 9.5f); lineTo(12f, 15.5f); lineTo(18f, 9.5f)
    }

    val ChevronLeft: ImageVector = lineIcon("SelvaneChevronLeft") {
        moveTo(14.5f, 5f); lineTo(8f, 12f); lineTo(14.5f, 19f)
    }

    /** Quiet row chevron (Profile rows): same stroke/grid as ChevronLeft. */
    val ChevronRight: ImageVector = lineIcon("SelvaneChevronRight") {
        moveTo(9.5f, 5f); lineTo(16f, 12f); lineTo(9.5f, 19f)
    }

    /** Play triangle — outline only, same stroke as the rest of the set. */
    val Play: ImageVector = lineIcon("SelvanePlay") {
        moveTo(8f, 5f); lineTo(19f, 12f); lineTo(8f, 19f); close()
    }

    /** Pause bars — replaces the stop-square text glyph in soundscapes. */
    val Pause: ImageVector = lineIcon("SelvanePause") {
        moveTo(8f, 5f); lineTo(8f, 19f)
        moveTo(16f, 5f); lineTo(16f, 19f)
    }

    val Book: ImageVector = lineIcon("SelvaneBook") {
        moveTo(12f, 6f)
        curveTo(10f, 4.6f, 7.5f, 4f, 5f, 4f)
        lineTo(5f, 20f)
        curveTo(7.5f, 20f, 10f, 20.6f, 12f, 22f)
        curveTo(14f, 20.6f, 16.5f, 20f, 19f, 20f)
        lineTo(19f, 4f)
        curveTo(16.5f, 4f, 14f, 4.6f, 12f, 6f)
        moveTo(12f, 6f); lineTo(12f, 22f)
    }

    private fun PathBuilder.heartPath() {
        moveTo(12f, 20f)
        curveTo(6f, 16f, 3.5f, 12.8f, 3.5f, 9.3f)
        curveTo(3.5f, 6.4f, 5.7f, 4.5f, 8.2f, 4.5f)
        curveTo(9.8f, 4.5f, 11.2f, 5.3f, 12f, 6.5f)
        curveTo(12.8f, 5.3f, 14.2f, 4.5f, 15.8f, 4.5f)
        curveTo(18.3f, 4.5f, 20.5f, 6.4f, 20.5f, 9.3f)
        curveTo(20.5f, 12.8f, 18f, 16f, 12f, 20f)
        close()
    }
}
