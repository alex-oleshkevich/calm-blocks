package com.alex.calmblocks.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.core.model.PieceKind

/**
 * One board cell, following design/COLOR_RESEARCH.md rules and the prototype's `block()`:
 * - FLAT: fill, gap 7 % of the cell (min 1 dp), radius 15 %, no outline, no bevel. Ghost = fill at [SkinTokens.ghostAlpha].
 * - OUTLINE (Neon): 1.5 dp stroke + 16 % fill; ghost = [SkinTokens.ghostAlpha] stroke, no fill.
 * - LCD: brick-game pixel (square frame + solid inner square) in the ink tone; ghost = frame only in the mid tone.
 *
 * [alpha] multiplies everything (fade-outs); the caller draws the board well.
 */
fun DrawScope.drawCell(
    t: SkinTokens,
    kind: PieceKind,
    topLeft: Offset,
    size: Float,
    ghost: Boolean = false,
    alpha: Float = 1f,
) {
    val col = t.pieces.getValue(kind)
    when (t.pieceStyle) {
        PieceStyle.OUTLINE -> {
            val g = size * .07f
            val w = size - 2f * g
            val lw = minOf(if (t.isDark) 1.5.dp.toPx() else 2.dp.toPx(), size * .14f)
            val r = CornerRadius(w * .08f)
            val tl = Offset(topLeft.x + g + lw / 2f, topLeft.y + g + lw / 2f)
            val s = Size(w - lw, w - lw)
            if (ghost) {
                drawRoundRect(col, tl, s, r, style = Stroke(lw), alpha = t.ghostAlpha * alpha)
            } else {
                drawRoundRect(col, tl, s, r, alpha = (if (t.isDark) .16f else .26f) * alpha)
                drawRoundRect(col, tl, s, r, style = Stroke(lw), alpha = alpha)
            }
        }

        PieceStyle.LCD -> {
            val tones = t.lcdTones ?: return
            // Brick-game LCD pixel: thin square frame, small gap, solid inner square; one ink tone, no marks.
            val g = maxOf(0.5.dp.toPx(), size * .02f)
            val w = size - 2f * g
            val tl = Offset(topLeft.x + g, topLeft.y + g)
            val f = w * .09f
            val ink = tones[3]
            if (ghost) {
                drawRect(tones[2], tl.copy(x = tl.x + f / 2f, y = tl.y + f / 2f), Size(w - f, w - f), alpha = alpha, style = Stroke(f))
            } else {
                drawRect(ink, tl.copy(x = tl.x + f / 2f, y = tl.y + f / 2f), Size(w - f, w - f), alpha = alpha, style = Stroke(f))
                val inner = f * 2f
                drawRect(ink, Offset(tl.x + inner, tl.y + inner), Size(w - 2f * inner, w - 2f * inner), alpha = alpha)
            }
        }

        PieceStyle.FLAT -> {
            val g = maxOf(1.dp.toPx(), size * .07f)
            val w = size - 2f * g
            val tl = Offset(topLeft.x + g, topLeft.y + g)
            drawRoundRect(col, tl, Size(w, w), CornerRadius(w * .15f), alpha = (if (ghost) t.ghostAlpha else 1f) * alpha)
        }
    }
}

/**
 * An effect patch (lock brighten, game-over grey, trail) over one cell in the cell's own shape: a square for Pocket LCD,
 * a frame for outline cells, a rounded square otherwise. [color] is a skin tone, never a fixed white.
 */
fun DrawScope.drawCellPatch(t: SkinTokens, topLeft: Offset, size: Float, color: Color, alpha: Float) {
    when (t.pieceStyle) {
        PieceStyle.LCD -> {
            val g = maxOf(0.5.dp.toPx(), size * .02f)
            drawRect(color, Offset(topLeft.x + g, topLeft.y + g), Size(size - 2f * g, size - 2f * g), alpha = alpha)
        }
        PieceStyle.OUTLINE -> {
            val g = size * .07f
            val w = size - 2f * g
            val lw = minOf(if (t.isDark) 1.5.dp.toPx() else 2.dp.toPx(), size * .14f)
            drawRoundRect(
                color, Offset(topLeft.x + g + lw / 2f, topLeft.y + g + lw / 2f), Size(w - lw, w - lw),
                CornerRadius(w * .08f), style = Stroke(lw), alpha = alpha,
            )
        }
        else -> {
            val g = maxOf(1.dp.toPx(), size * .07f)
            val w = size - 2f * g
            drawRoundRect(color, Offset(topLeft.x + g, topLeft.y + g), Size(w, w), CornerRadius(w * .15f), alpha = alpha)
        }
    }
}

/** Spawn-orientation cells (x, y) of each piece, as in the prototype's SHAPES. */
internal fun miniShape(kind: PieceKind): List<Pair<Int, Int>> = when (kind) {
    PieceKind.I -> listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0)
    PieceKind.O -> listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)
    PieceKind.T -> listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1)
    PieceKind.S -> listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1)
    PieceKind.Z -> listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1)
    PieceKind.J -> listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1)
    PieceKind.L -> listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1)
}

/**
 * A piece at spawn orientation, sized to its own bounds (I = 4x1 cells, O = 2x2...). Hold, Next, previews.
 * [kind] null reserves the 4x2 footprint and draws nothing.
 */
@Composable
fun PieceMini(kind: PieceKind?, cellDp: Dp, modifier: Modifier = Modifier) {
    if (kind == null) {
        Spacer(modifier.size(cellDp * 4, cellDp * 2))
        return
    }
    val t = LocalSkin.current
    val shape = miniShape(kind)
    val cols = shape.maxOf { it.first } + 1
    val rows = shape.maxOf { it.second } + 1
    Canvas(modifier.size(cellDp * cols, cellDp * rows)) {
        val s = cellDp.toPx()
        for ((x, y) in shape) drawCell(t, kind, Offset(x * s, y * s), s)
    }
}

/** The app logo: five flat blocks in the skin's piece colours (prototype `logo`). */
@Composable
fun CalmLogo(cellDp: Dp = 26.dp, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    Canvas(modifier.size(cellDp * 4, cellDp * 4)) {
        val s = cellDp.toPx()
        for ((x, y, k) in LOGO) drawCell(t, k, Offset(x * s, y * s), s)
    }
}

private val LOGO: List<Triple<Int, Int, PieceKind>> = listOf(
    Triple(0, 0, PieceKind.T), Triple(1, 0, PieceKind.T), Triple(2, 0, PieceKind.T), Triple(1, 1, PieceKind.T),
    Triple(0, 1, PieceKind.I), Triple(0, 2, PieceKind.I), Triple(0, 3, PieceKind.I),
    Triple(1, 2, PieceKind.O), Triple(2, 2, PieceKind.O), Triple(1, 3, PieceKind.O), Triple(2, 3, PieceKind.O),
    Triple(3, 1, PieceKind.L), Triple(3, 2, PieceKind.L), Triple(3, 3, PieceKind.L), Triple(2, 1, PieceKind.L),
)
