package com.alex.calmblocks.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.ui.theme.LocalSkin

/** The prototype's line icons (24 x 24 grid, round caps). Menus and in-game buttons only; text buttons carry no icon. */
enum class UiIcon(val stroke: String, val fill: String? = null) {
    BACK("M15 5l-7 7 7 7"),
    CHEVRON("M9 5l7 7-7 7"),
    CHEVRON_DOWN("M6 9l6 6 6-6"),
    CHEVRON_UP("M6 15l6-6 6 6"),
    CHECK("M5 12.5l4.5 4.5L19 7.5"),
    PAUSE("M9 6v12M15 6v12"),
    PALETTE("M12 3a9 9 0 1 0 0 18c1.4 0 2-.9 2-1.9 0-1.2-1-1.6-1-2.6S13.8 15 15 15h2a4 4 0 0 0 4-4c0-4.4-4-8-9-8zM6.5 11.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0M9 7.3a1 1 0 1 0 2 0a1 1 0 1 0 -2 0M14 7.6a1 1 0 1 0 2 0a1 1 0 1 0 -2 0"),
    HELP("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M9.6 9.4a2.5 2.5 0 1 1 3.4 2.4c-.7.3-1 .9-1 1.6M12 16.8h.01"),
    INFO("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 11v5.5M12 7.6h.01"),
    PAD("M7.5 7.5h9a4.5 4.5 0 0 1 4.4 5.4l-.7 3.4a2.2 2.2 0 0 1-3.9.9L14.8 15H9.2l-1.5 2.2a2.2 2.2 0 0 1-3.9-.9l-.7-3.4A4.5 4.5 0 0 1 7.5 7.5zM8.5 10.5v3M7 12h3M15.5 11h.01M17.3 12.8h.01"),
    SOUND("M4.5 9.5h3l4.5-4v13l-4.5-4h-3zM15.5 9a4 4 0 0 1 0 6M18 6.5a7.5 7.5 0 0 1 0 11"),
    BLOCKS("M5.6 4h3.8a1.6 1.6 0 0 1 1.6 1.6v3.8a1.6 1.6 0 0 1-1.6 1.6H5.6A1.6 1.6 0 0 1 4 9.4V5.6A1.6 1.6 0 0 1 5.6 4zM14.6 4h3.8A1.6 1.6 0 0 1 20 5.6v3.8a1.6 1.6 0 0 1-1.6 1.6h-3.8A1.6 1.6 0 0 1 13 9.4V5.6A1.6 1.6 0 0 1 14.6 4zM5.6 13h3.8a1.6 1.6 0 0 1 1.6 1.6v3.8a1.6 1.6 0 0 1-1.6 1.6H5.6A1.6 1.6 0 0 1 4 18.4v-3.8A1.6 1.6 0 0 1 5.6 13z"),
    CW("M18.4 9A7 7 0 1 0 19 13.5M19.2 4.5V9h-4.5"),
    HAND("M9 11V5.5a1.5 1.5 0 0 1 3 0V10m0-1.5a1.5 1.5 0 0 1 3 0V11m0-1a1.5 1.5 0 0 1 3 0v4.5a6 6 0 0 1-6 6h-.5a6 6 0 0 1-5-2.7L4.2 15a1.5 1.5 0 0 1 2.4-1.8L9 15.5"),
    LEFT_RIGHT("M4 12h16M9 7l-5 5 5 5M15 7l5 5-5 5"),
    UP("M12 19V5M6 11l6-6 6 6"),
    DOWN_ARROW("M12 5v14M6 13l6 6 6-6"),
    MUSIC("M9 18V6.5l10-2V16M4 18a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0M14 16a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0"),
    SHIELD("M12 3l7 3v5c0 4.5-3 8-7 10-4-2-7-5.5-7-10V6z"),
    HEART("M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.6-7 10-7 10z"),
    DOC("M7 3h7l4 4v14H7zM14 3v4h4M10 12h5M10 16h5"),
    BUTTONS("M9 7a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M3.5 15.5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M14.5 15.5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0"),
    SPARKLE("M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8zM19 15l.8 2.2L22 18l-2.2.8L19 21l-.8-2.2L16 18l2.2-.8z"),
}

private val parsed = HashMap<UiIcon, Pair<Path?, Path?>>()

private fun UiIcon.paths(): Pair<Path?, Path?> = parsed.getOrPut(this) {
    val parser = PathParser()
    val s = if (stroke.isEmpty()) null else parser.parsePathString(stroke).toPath()
    val f = fill?.let { PathParser().parsePathString(it).toPath() }
    s to f
}

/** Draws [icon] at [size] in [tint] (default: primary text) with a 2-unit stroke on the 24 grid. */
@Composable
fun Icon24(
    icon: UiIcon,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    tint: Color = LocalSkin.current.textPrimary,
    strokeWidth: Float = 2f,
) {
    val (stroke, fill) = remember(icon) { icon.paths() }
    Canvas(modifier.size(size)) {
        scale(this.size.minDimension / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            stroke?.let {
                drawPath(it, tint, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            fill?.let { drawPath(it, tint, style = Fill) }
        }
    }
}
