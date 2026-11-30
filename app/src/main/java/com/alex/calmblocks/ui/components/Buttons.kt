package com.alex.calmblocks.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.alex.calmblocks.ui.game.rememberSideLayout
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalSkin

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    container: Color,
    content: Color,
    minHeight: Dp,
    chunky: Boolean = true,
) {
    val click = rememberUiClick(onClick = onClick)
    val shape = RoundedCornerShape(LocalSkin.current.radius(if (chunky) 16.dp else 24.dp, lcd = 10.dp))
    Box(
        modifier
            .defaultMinSize(minWidth = 96.dp)
            .heightIn(min = minHeight)
            .alpha(if (enabled) 1f else 0.38f)
            .calmFocus(shape, FocusStyle.RING)
            .clip(shape)
            .background(container)
            .clickable(enabled = enabled, role = Role.Button, onClick = click)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = CalmText.Button.copy(fontSize = if (chunky) 17.sp else 15.sp, fontWeight = if (chunky) FontWeight.ExtraBold else FontWeight.SemiBold), color = content, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Chunky button height: 64 dp, 56 dp in the side layout. */
@Composable
private fun chunkyHeight(): Dp = if (rememberSideLayout()) 56.dp else 64.dp

/** The one main action of a screen: accent fill, chunky (64 dp, 56 dp in the side layout), text only. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t = LocalSkin.current
    PillButton(text, onClick, modifier, enabled, t.accent, t.onAccent, chunkyHeight())
}

/** Secondary action: tonal fill, chunky, text only. */
@Composable
fun TonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t = LocalSkin.current
    PillButton(text, onClick, modifier, enabled, t.tonal, t.textPrimary, chunkyHeight())
}

/** Tertiary action: no fill, accent-ink text, 48 dp high. */
@Composable
fun QuietTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t = LocalSkin.current
    PillButton(text, onClick, modifier, enabled, Color.Transparent, t.accentInk, 48.dp, chunky = false)
}
