package com.alex.calmblocks.render

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import com.alex.calmblocks.data.Animations
import com.alex.calmblocks.data.SkinId
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.core.game.GameView
import com.alex.calmblocks.core.model.Board
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.ui.theme.LocalSettings
import com.alex.calmblocks.ui.theme.LocalSkin
import com.alex.calmblocks.ui.theme.SkinTokens
import com.alex.calmblocks.ui.theme.drawCell
import com.alex.calmblocks.ui.theme.drawCellPatch

/** The well's padding around the 10 x 20 cells, and its corner radius. */
val BoardPadding = 3.dp
private val WellRadius = 14.dp
private val BorderStroke = 1.25.dp

/** Outer width of the well for a cell size. */
fun boardWidth(cell: Dp): Dp = cell * Board.WIDTH + BoardPadding * 2

/** Outer height of the well for a cell size. */
fun boardHeight(cell: Dp): Dp = cell * Board.VISIBLE + BoardPadding * 2

/**
 * The board well and everything on it, drawn on one Canvas with [drawCell] for every cell.
 * [view] is read in the draw phase only, so a new game state repaints without recomposing anything.
 * Only rows 0-19 are visible; pieces above row 19 are clipped.
 */
@Composable
fun BoardView(view: () -> GameView?, fx: FeedbackFx, cell: Dp, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    val s = LocalSettings.current

    val fxActive = fx.active
    LaunchedEffect(fxActive) {
        if (fxActive) while (fx.active) withFrameNanos { fx.advance(it) }
    }

    val viewNow by rememberUpdatedState(view)
    val warn = s.dangerWarning
    // Derived, so the board only recomposes when danger starts or ends, not on every state change.
    val inDanger by remember(warn, fx) { derivedStateOf { warn && viewNow()?.dangerRows == true && !fx.greyed } }
    val dangerFade = animateFloatAsState(
        if (inDanger) 1f else 0f,
        tween(if (s.animations == Animations.REDUCED) 0 else 200),
        label = "danger",
    )
    Canvas(
        modifier
            .size(boardWidth(cell), boardHeight(cell))
            .semantics { contentDescription = "Game board" },
    ) {
        val cellPx = cell.toPx()
        val pad = BoardPadding.toPx()
        val v = view()
        drawWell(t, dangerFade.value, fx.levelAlpha(), s.skin)
        val tint = fx.tintAlpha()
        if (tint > 0f) drawRoundRect(t.accent, Offset.Zero, size, CornerRadius(WellRadius.toPx()), alpha = tint)
        if (v == null) return@Canvas
        val origin = Offset(pad, pad)
        if (s.gridLines) drawGrid(t, origin, cellPx)
        // Landing settle: the stack (not the frame) sinks 1 dp and springs back.
        translate(top = fx.settleOffset() * 1.dp.toPx()) {
            drawStack(t, v, origin, cellPx, fx)
            drawGreyStack(t, v, fx, origin, cellPx)
            drawLockBrighten(t, fx, origin, cellPx)
            drawTrail(t, fx, origin, cellPx)
            drawClearFade(t, fx, origin, cellPx)
        }
        // The falling piece and its ghost stay put while the stack settles.
        if (!fx.greyed) {
            if (s.ghostPiece && v.activeKind != null) drawGhost(t, v, origin, cellPx)
            drawActive(t, v, origin, cellPx)
        }
    }
}

private fun DrawScope.drawWell(t: SkinTokens, danger: Float, level: Float, skin: SkinId) {
    val r = WellRadius.toPx()
    // No fill: the well is the screen background. A thin tinted border marks it; cells stay clear of it.
    val stroke = BorderStroke.toPx()
    val base = t.frame
    // Danger: the same line shifts to a clearly different colour (no glow, no blur). Skins whose piece colours are
    // grey or whose tones are monochrome get their own cue: LCD full ink, Mono a warm neutral, High Contrast a plain red.
    val alarm = when {
        t.isLcd -> t.lcdTones?.getOrNull(3) ?: t.textPrimary
        skin == SkinId.HIGH_CONTRAST -> if (t.isDark) Color(0xFFFF6B5E) else Color(0xFFB3261E)
        skin == SkinId.MONO -> if (t.isDark) Color(0xFFD2A878) else Color(0xFF8A5A2B)
        else -> t.pieces.getValue(PieceKind.Z).copy(alpha = 0.55f)
    }
    // Level-up brightens the line to the accent once; the danger state wins while it is active.
    val calm = if (level > 0f) lerp(base, t.accent, level * (1f - danger)) else base
    val line = if (danger > 0f) lerp(calm, alarm, danger) else calm
    drawRoundRect(
        line,
        Offset(stroke / 2f, stroke / 2f),
        Size(size.width - stroke, size.height - stroke),
        CornerRadius(r - stroke / 2f),
        style = Stroke(stroke),
    )
}

private fun DrawScope.drawLockBrighten(t: SkinTokens, fx: FeedbackFx, origin: Offset, cell: Float) {
    val alpha = fx.lockAlpha()
    if (alpha <= 0f) return
    for (c in fx.lockedCells) {
        if (c.y >= Board.VISIBLE || c.y < 0) continue
        drawCellPatch(t, cellTopLeft(origin, cell, c.x, c.y), cell, if (t.isLcd) t.lcdTones!![0] else t.textPrimary, alpha)
    }
}

private fun DrawScope.drawGreyStack(t: SkinTokens, v: GameView, fx: FeedbackFx, origin: Offset, cell: Float) {
    val alpha = fx.greyAlpha()
    if (alpha <= 0f) return
    val grey = if (t.isLcd) t.lcdTones!![2] else lerp(t.bg, t.textTertiary, 0.6f)
    val board = v.board
    for (y in 0 until Board.VISIBLE) {
        val row = y * Board.WIDTH
        for (x in 0 until Board.WIDTH) {
            if (board[row + x] == null) continue
            drawCellPatch(t, cellTopLeft(origin, cell, x, y), cell, grey, alpha * 0.9f)
        }
    }
}

private fun DrawScope.drawGrid(t: SkinTokens, origin: Offset, cell: Float) {
    val color = t.textPrimary.copy(alpha = 0.07f)
    val hair = 1f
    val w = cell * Board.WIDTH
    val h = cell * Board.VISIBLE
    for (x in 1 until Board.WIDTH) {
        val px = origin.x + x * cell
        drawLine(color, Offset(px, origin.y), Offset(px, origin.y + h), hair)
    }
    for (y in 1 until Board.VISIBLE) {
        val py = origin.y + y * cell
        drawLine(color, Offset(origin.x, py), Offset(origin.x + w, py), hair)
    }
}

/** Cell position on screen: board y grows up from the floor, rows 0-19 are visible. */
private fun cellTopLeft(origin: Offset, cell: Float, x: Int, y: Int) =
    Offset(origin.x + x * cell, origin.y + (Board.VISIBLE - 1 - y) * cell)

private fun DrawScope.drawStack(t: SkinTokens, v: GameView, origin: Offset, cell: Float, fx: FeedbackFx) {
    val board = v.board
    val remaining = 1f - fx.dropProgress()
    for (y in 0 until Board.VISIBLE) {
        val row = y * Board.WIDTH
        for (x in 0 until Board.WIDTH) {
            val kind = board[row + x] ?: continue
            val at = cellTopLeft(origin, cell, x, y)
            // After a clear the rows above slide down from where they were (render-only).
            drawCell(t, kind, Offset(at.x, at.y - fx.dropRowsAt(y, remaining) * cell), cell)
        }
    }
}

private fun DrawScope.drawGhost(t: SkinTokens, v: GameView, origin: Offset, cell: Float) {
    val kind = v.activeKind ?: return
    for (g in v.ghost) {
        if (g.y >= Board.VISIBLE || v.active.any { it.x == g.x && it.y == g.y }) continue
        drawCell(t, kind, cellTopLeft(origin, cell, g.x, g.y), cell, ghost = true)
    }
}

private fun DrawScope.drawActive(t: SkinTokens, v: GameView, origin: Offset, cell: Float) {
    val kind = v.activeKind ?: return
    for (c in v.active) {
        if (c.y >= Board.VISIBLE || c.y < 0) continue
        drawCell(t, kind, cellTopLeft(origin, cell, c.x, c.y), cell)
    }
}

/** Faint column of the piece's colour above the landed piece, over the rows it fell through. */
private fun DrawScope.drawTrail(t: SkinTokens, fx: FeedbackFx, origin: Offset, cell: Float) {
    val alpha = fx.trailAlpha()
    if (alpha <= 0f) return
    val color = t.pieces.getValue(fx.trailKindValue)
    val rows = minOf(fx.trailDistance, 4) // short: only a hint of the drop
    val xs = fx.trailXs
    val tops = fx.trailTops
    for (i in xs.indices) {
        for (y in tops[i] + 1..minOf(tops[i] + rows, Board.VISIBLE - 1)) {
            drawCellPatch(t, cellTopLeft(origin, cell, xs[i], y), cell, color, alpha)
        }
    }
}

/** The cleared rows, at the positions they had before the clear, fading out on top of the already updated board. */
private fun DrawScope.drawClearFade(t: SkinTokens, fx: FeedbackFx, origin: Offset, cell: Float) {
    if (fx.clearAlpha() <= 0f) return
    for ((c, kind) in fx.clearedCells) {
        if (c.y >= Board.VISIBLE || c.y < 0) continue
        val alpha = fx.clearAlphaAt(c.x)
        if (alpha <= 0f) continue
        drawCell(t, kind, cellTopLeft(origin, cell, c.x, c.y), cell, alpha = alpha)
    }
}
