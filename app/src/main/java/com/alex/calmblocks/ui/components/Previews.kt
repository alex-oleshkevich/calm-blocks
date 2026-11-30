package com.alex.calmblocks.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.data.Appearance
import com.alex.calmblocks.data.SkinId
import com.alex.calmblocks.ui.theme.drawCell
import com.alex.calmblocks.ui.theme.skinTokens

import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.ui.theme.SkinTokens

/** A mid-game stack for previews (the prototype's PLAY grid): 20 rows, '.' = empty. */
val PreviewBoard: List<String> = List(15) { ".........." } + listOf(".SS.......", "SS...OO.L.", "JZZ..OO.L.", "JJZZ.TLLL.", "IIIIZTTJJ.")

private val PREVIEW_ACTIVE = listOf(4 to 6, 3 to 7, 4 to 7, 5 to 7)

private fun kindOf(c: Char): PieceKind = PieceKind.valueOf(c.toString())

/** Draws [PreviewBoard] plus a ghost and a T piece with [t]; used by skin tiles and the Gameplay live preview. */
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPreviewBoard(
    t: SkinTokens,
    cell: Float,
    ghost: Boolean = true,
    fill: Boolean = false,
) {
    // Like the real board: no well fill, only a thin tinted border (LCD mid tone, otherwise accent).
    val border = if (fill) t.board else (t.lcdTones?.getOrNull(2) ?: t.accent).copy(alpha = if (t.isLcd) 1f else 0.32f)
    if (fill) drawRect(border, size = androidx.compose.ui.geometry.Size(cell * 10, cell * 20))
    else drawRect(border, size = androidx.compose.ui.geometry.Size(cell * 10, cell * 20), style = androidx.compose.ui.graphics.drawscope.Stroke(maxOf(1f, cell * 0.12f)))
    if (ghost) {
        var d = 0
        while (PREVIEW_ACTIVE.all { (x, y) -> y + d + 1 < 20 && PreviewBoard[y + d + 1][x] == '.' }) d++
        for ((x, y) in PREVIEW_ACTIVE) drawCell(t, PieceKind.T, Offset(x * cell, (y + d) * cell), cell, ghost = true)
    }
    PreviewBoard.forEachIndexed { y, row ->
        row.forEachIndexed { x, ch ->
            if (ch != '.') drawCell(t, kindOf(ch), Offset(x * cell, y * cell), cell)
        }
    }
    for ((x, y) in PREVIEW_ACTIVE) drawCell(t, PieceKind.T, Offset(x * cell, y * cell), cell)
}

/** Static mini board in a given skin ([fill] false skips the board well so it sits on the surface behind); independent of the active skin. */
@Composable
fun BoardPreview(t: SkinTokens, cellDp: Dp, modifier: Modifier = Modifier, ghost: Boolean = true, fill: Boolean = false) {
    Canvas(modifier.size(cellDp * 10, cellDp * 20)) { drawPreviewBoard(t, cellDp.toPx(), ghost, fill) }
}

private fun Modifier.skinFill(t: SkinTokens): Modifier {
    val g = t.bgGradient ?: return background(t.bg)
    return background(Brush.linearGradient(listOf(g.first, g.second)))
}

/** Art for a skin tile: that skin's background with its board inside (6 dp cells by default). */
@Composable
fun SkinPreview(skin: SkinId, dark: Boolean, modifier: Modifier = Modifier, cellDp: Dp = 6.dp) {
    val t = remember(skin, dark) { skinTokens(skin, dark) }
    Box(modifier.clip(RoundedCornerShape(10.dp)).skinFill(t).padding(6.dp)) {
        BoardPreview(t, cellDp, ghost = true)
    }
}

/** Mini phone in a skin's colours for appearance tiles: accent bar over two quiet text bars. */
@Composable
fun MiniPhone(skin: SkinId, dark: Boolean, modifier: Modifier = Modifier, width: Dp = 40.dp) {
    val t = remember(skin, dark) { skinTokens(skin, dark) }
    Column(
        modifier.width(width).height(70.dp).clip(RoundedCornerShape(9.dp)).skinFill(t).padding(horizontal = 5.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(3.dp)).background(t.accent))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(3.dp)).background(t.textPrimary.copy(alpha = 0.22f)))
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(3.dp)).background(t.textPrimary.copy(alpha = 0.22f)))
    }
}

/** Art for Appearance tiles: SYSTEM = a light and a dark phone side by side. */
@Composable
fun AppearancePreview(skin: SkinId, appearance: Appearance, modifier: Modifier = Modifier) {
    when (appearance) {
        Appearance.SYSTEM -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            MiniPhone(skin, dark = false, width = 30.dp)
            MiniPhone(skin, dark = true, width = 30.dp)
        }
        Appearance.LIGHT -> MiniPhone(skin, dark = false, modifier = modifier)
        Appearance.DARK -> MiniPhone(skin, dark = true, modifier = modifier)
    }
}
