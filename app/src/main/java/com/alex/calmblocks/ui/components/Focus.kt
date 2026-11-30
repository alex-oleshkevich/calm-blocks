package com.alex.calmblocks.ui.components

import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.alex.calmblocks.data.Vibration
import com.alex.calmblocks.ui.theme.LocalSettings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.alex.calmblocks.audio.SfxId
import com.alex.calmblocks.input.InputKind
import com.alex.calmblocks.ui.theme.LocalAppGraph
import com.alex.calmblocks.ui.theme.LocalInputKind
import com.alex.calmblocks.ui.theme.LocalSkin

/** How the focused element is marked (never a glow; at most one 2 dp accent stroke). */
enum class FocusStyle {
    /** The ring language of buttons, around a list row: 2 dp accent outline inset from the row's edges. */
    ROW,

    /** 2 dp accent outline 3 dp outside the element: pill buttons, tiles. */
    RING,

    /** 2 dp accent outline inside the element: segments, stepper buttons. */
    INSET,
}

/**
 * Controller/keyboard focus indication (2 dp accent outline; rows inset it, buttons float it 3 dp outside). Shown only when the last input was not touch.
 * Place it BEFORE the clickable/focusable it should observe: `Modifier.calmFocus(shape, style).clickable { }`.
 * Plays the focus-move sound when focus arrives from a controller or keyboard.
 */
@Composable
fun Modifier.calmFocus(shape: Shape = RectangleShape, style: FocusStyle = FocusStyle.ROW): Modifier {
    val t = LocalSkin.current
    val input = LocalInputKind.current
    val audio = LocalAppGraph.current.audio
    var focused by remember { mutableStateOf(false) }
    val show = focused && input != InputKind.TOUCH
    return this
        .onFocusChanged { s ->
            val now = s.hasFocus
            if (now && !focused && input != InputKind.TOUCH) audio.playUi(SfxId.UI_MOVE)
            focused = now
        }
        .drawBehind {
            if (!show) return@drawBehind
            val stroke = 2.dp.toPx()
            when (style) {
                FocusStyle.ROW -> {
                    val inset = 12.dp.toPx() // same inset as the row dividers and the pressed fill
                    drawRoundRect(
                        t.accent,
                        Offset(inset, stroke),
                        Size(size.width - 2f * inset, size.height - 2f * stroke),
                        CornerRadius(t.radius(14.dp).toPx()),
                        style = Stroke(stroke),
                    )
                }
                FocusStyle.RING -> drawOutlineStroke(shape, size, 3.dp.toPx() + stroke / 2f, stroke, t.accent, this)
                FocusStyle.INSET -> drawOutlineStroke(shape, size, -stroke / 2f, stroke, t.accent, this)
            }
        }
}

private fun drawOutlineStroke(
    shape: Shape,
    size: Size,
    grow: Float,
    stroke: Float,
    color: androidx.compose.ui.graphics.Color,
    scope: androidx.compose.ui.graphics.drawscope.DrawScope,
) {
    val outline = shape.createOutline(size, scope.layoutDirection, scope)
    val style = Stroke(stroke)
    when (outline) {
        is Outline.Rectangle -> {
            val r = outline.rect
            val rr = RoundRect(r.left, r.top, r.right, r.bottom, CornerRadius.Zero)
            scope.drawRoundRectStroke(rr, grow, color, style)
        }
        is Outline.Rounded -> scope.drawRoundRectStroke(outline.roundRect, grow, color, style)
        is Outline.Generic -> Unit
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundRectStroke(
    rr: RoundRect,
    grow: Float,
    color: androidx.compose.ui.graphics.Color,
    style: Stroke,
) {
    fun r(c: CornerRadius) = CornerRadius(maxOf(0f, c.x + grow), maxOf(0f, c.y + grow))
    val g = RoundRect(
        rr.left - grow, rr.top - grow, rr.right + grow, rr.bottom + grow,
        r(rr.topLeftCornerRadius), r(rr.topRightCornerRadius), r(rr.bottomRightCornerRadius), r(rr.bottomLeftCornerRadius),
    )
    drawPath(Path().apply { addRoundRect(g) }, color, style = style)
}

/**
 * Takes initial focus on a controller/keyboard session (first item focused), once the layout exists.
 * Apply to the first focusable BEFORE its clickable: `Modifier.autoFocus().calmFocus().clickable {}`.
 */
@Composable
fun Modifier.autoFocus(): Modifier {
    val requester = remember { FocusRequester() }
    val input = LocalInputKind.current
    LaunchedEffect(input) {
        if (input != InputKind.TOUCH) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { requester.requestFocus() }
        }
    }
    return focusRequester(requester)
}

/** Click handler that plays the select sound and a light system haptic (not when Vibration is Off) first. */
@Composable
fun rememberUiClick(sound: SfxId = SfxId.UI_SELECT, onClick: () -> Unit): () -> Unit {
    val audio = LocalAppGraph.current.audio
    val haptic = LocalHapticFeedback.current
    val vibration by rememberUpdatedState(LocalSettings.current.vibration)
    val current by rememberUpdatedState(onClick)
    return remember(audio, sound, haptic) {
        {
            audio.playUi(sound)
            if (vibration != Vibration.OFF) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            current()
        }
    }
}
