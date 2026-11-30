package com.alex.calmblocks.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalSkin
import com.alex.calmblocks.ui.theme.PieceMini
import com.alex.calmblocks.ui.theme.SkinTokens

internal val FrameStroke = 1.25.dp

/** Corner radius for menu shapes: [base] on every skin; Pocket LCD uses a soft [lcd] radius (cells stay square). */
internal fun SkinTokens.radius(base: Dp, lcd: Dp = 12.dp): Dp = if (isLcd) lcd else base

/** Draws the tinted frame (no fill) around the element: the menu counterpart of the board border. */
internal fun Modifier.frame(t: SkinTokens, radius: Dp = 14.dp): Modifier = drawBehind {
    val s = FrameStroke.toPx()
    val r = t.radius(radius).toPx()
    drawRoundRect(
        t.frame,
        Offset(s / 2f, s / 2f),
        Size(size.width - s, size.height - s),
        CornerRadius(maxOf(0f, r - s / 2f)),
        style = Stroke(s),
    )
}

/**
 * One menu "cell" (switch halves, slider steps): lit = accent, dim = tonal. Pocket LCD draws the brick-game pixel
 * (frame + solid inner square when lit, mid-tone frame when dim).
 */
internal fun DrawScope.drawMenuCell(t: SkinTokens, topLeft: Offset, size: Size, lit: Boolean, radius: Float) {
    val tones = t.lcdTones
    if (t.isLcd && tones != null) {
        val f = minOf(size.width, size.height) * .1f
        val ink = if (lit) tones[3] else tones[2]
        drawRect(ink, Offset(topLeft.x + f / 2f, topLeft.y + f / 2f), Size(size.width - f, size.height - f), style = Stroke(f))
        if (lit) {
            val i = f * 2f
            drawRect(ink, Offset(topLeft.x + i, topLeft.y + i), Size(size.width - 2f * i, size.height - 2f * i))
        }
    } else {
        drawRoundRect(if (lit) t.accent else t.tonal, topLeft, size, CornerRadius(radius))
        if (!lit && t.frame == t.textPrimary) {
            // High Contrast: an "off" cell needs an outline to read against the panel.
            val w = 1.5.dp.toPx()
            drawRoundRect(t.frame, Offset(topLeft.x + w / 2f, topLeft.y + w / 2f), Size(size.width - w, size.height - w), CornerRadius(radius), style = Stroke(w))
        }
    }
}

/** Board-style tinted frame around a group of content: no fill, thin tinted line, quiet inner padding. */
@Composable
fun FramedPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val t = LocalSkin.current
    Column(modifier.fillMaxWidth().background(t.panelFill, RoundedCornerShape(t.radius(14.dp))).frame(t, 14.dp).padding(vertical = 6.dp), content = content)
}

/** Framed tile with a piece pictogram (drawn with the active skin's cells), a display-weight title and a quiet subtitle. */
@Composable
fun SettingsTile(
    title: String,
    subtitle: String,
    piece: PieceKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalSkin.current
    val shape = RoundedCornerShape(t.radius(16.dp))
    val click = rememberUiClick(onClick = onClick)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Column(
        modifier
            .heightIn(min = 104.dp)
            .calmFocus(shape, FocusStyle.RING)
            .clip(shape)
            .background(if (pressed) t.tonal else t.panelFill)
            .frame(t, 16.dp)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = click)
            .padding(16.dp),
    ) {
        // Fixed-height pictogram slot (two rows of cells) so titles line up across a row of tiles.
        Box(Modifier.height(24.dp)) { PieceMini(piece, 12.dp) }
        Spacer(Modifier.height(14.dp))
        Text(title, style = CalmText.Row.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold), color = t.textPrimary)
        Text(subtitle, style = CalmText.Sub, color = t.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Framed slot: a small label over a big tabular value (Score / Level / Lines / Best). */
@Composable
fun StatSlot(label: String, value: String, modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    Column(
        modifier.frame(t, 12.dp).padding(horizontal = 12.dp, vertical = 8.dp).semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = CalmText.Label, color = t.textSecondary, textAlign = TextAlign.Center)
        Text(value, style = CalmText.Hud.copy(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold), color = t.textPrimary, textAlign = TextAlign.Center)
    }
}
