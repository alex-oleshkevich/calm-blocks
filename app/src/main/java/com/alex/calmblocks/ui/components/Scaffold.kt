package com.alex.calmblocks.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.alex.calmblocks.ui.theme.CalmText

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.audio.SfxId
import com.alex.calmblocks.input.InputKind
import com.alex.calmblocks.ui.game.rememberSideLayout
import com.alex.calmblocks.ui.theme.LocalInputKind
import com.alex.calmblocks.ui.theme.LocalSkin

private val MenuMaxWidth = 460.dp
private val Gutter = 160.dp

/** 48 dp tonal rounded-square back button. */
@Composable
fun BackButton(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val click = rememberUiClick(SfxId.UI_BACK, onBack)
    val t = LocalSkin.current
    val shape = RoundedCornerShape(t.radius(14.dp))
    Box(
        modifier
            .size(48.dp)
            .calmFocus(shape, FocusStyle.RING)
            .clip(shape)
            .background(t.tonal)
            .semantics { contentDescription = "Back" }
            .clickable(role = Role.Button, onClickLabel = "Back", onClick = click),
        contentAlignment = Alignment.Center,
    ) { Icon24(UiIcon.BACK) }
}

/**
 * Menu page: transparent over the root skin background.
 * Portrait = top bar (back arrow + title). Landscape = back arrow + title in a left gutter so the list gets the whole height.
 * [content] is a scrolling column, at most 460 dp wide and centred, groups 24 dp apart (set [scroll] false for a fixed layout
 * that fills the area). Rows are full-bleed; loose items (buttons, captions) add their own 20 dp side margin.
 * On a controller session the first item takes focus.
 */
@Composable
fun ScreenScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val t = LocalSkin.current
    val input = LocalInputKind.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
    ) {
        val land = rememberSideLayout()
        val requester = remember { FocusRequester() }
        var hasFocus by remember { mutableStateOf(false) }
        LaunchedEffect(input) {
            if (input != InputKind.TOUCH && !hasFocus) {
                androidx.compose.runtime.withFrameNanos { }
                runCatching { requester.requestFocus() }
            }
        }

        val scrollState = rememberScrollState()
        // Landscape: the back button and title own the left gutter; scroll and non-scroll content never sit under it.
        val startPad = if (land) Gutter else 0.dp
        // Scrolling pages end their viewport above a reserved strip (chevron + nav inset), so content never runs under the cue.
        val bottom = if (scroll) 16.dp else 16.dp + navBottom
        val top = if (land) 14.dp else 4.dp

        Column(Modifier.fillMaxSize()) {
            if (!land) {
                Row(
                    Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BackButton(onBack)
                    Text(
                        title,
                        style = CalmText.Title,
                        color = t.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            val body = Modifier
                .weight(1f)
                .fillMaxWidth()
                .focusRequester(requester)
                .onFocusChanged { hasFocus = it.hasFocus }
                .focusGroup()
            if (scroll) {
                Box(
                    body.scrollEdgeFade(scrollState, 32.dp).verticalScroll(scrollState).padding(start = startPad),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Column(
                        Modifier.widthIn(max = MenuMaxWidth).fillMaxWidth().padding(top = top, bottom = bottom),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        content = content,
                    )
                }
            } else {
                Column(body.padding(start = startPad, top = top, bottom = bottom), content = content)
            }
            if (scroll) Spacer(Modifier.height(24.dp + navBottom))
        }

        if (scroll && scrollState.canScrollForward) {
            // Explicit cue next to the edge fade: more rows below the fold.
            Icon24(
                UiIcon.CHEVRON_DOWN,
                Modifier.align(Alignment.BottomCenter).padding(bottom = navBottom + 2.dp),
                size = 20.dp,
                tint = t.textSecondary,
            )
        }

        if (land) {
            Column(
                Modifier.padding(start = 4.dp, top = 14.dp).widthIn(max = Gutter - 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BackButton(onBack)
                Text(
                    title,
                    style = CalmText.TitleLandscape,
                    color = t.textPrimary,
                    modifier = Modifier.padding(end = 12.dp).semantics { heading() },
                )
            }
        }
    }
}

/** Fades the scrolling content out over [edge] where it continues beyond the viewport (top once scrolled, bottom while more follows). */
private fun Modifier.scrollEdgeFade(state: ScrollState, edge: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val e = edge.toPx()
        if (state.canScrollBackward) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = e),
                size = androidx.compose.ui.geometry.Size(size.width, e),
                blendMode = BlendMode.DstIn,
            )
        }
        if (state.canScrollForward) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - e, endY = size.height),
                topLeft = Offset(0f, size.height - e),
                size = androidx.compose.ui.geometry.Size(size.width, e),
                blendMode = BlendMode.DstIn,
            )
        }
    }
