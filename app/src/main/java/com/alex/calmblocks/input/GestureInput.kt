package com.alex.calmblocks.input

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import kotlin.math.abs

private const val TAP_SLOP_DP = 8f
private const val TAP_MAX_MS = 200L
private const val FLICK_FRESH_MS = 50L
private const val VERTICAL_START_DP = 16f
private const val HARD_DROP_DP_PER_S = 1500f
private const val HARD_DROP_MIN_TRAVEL_DP = 48f
private const val HARD_DROP_MAX_ANGLE_TAN = 0.577f // tan 30 degrees: within 30 degrees of vertical
private const val HOLD_FLICK_DP_PER_S = 1200f

private enum class StrokeKind { UNDECIDED, HORIZONTAL, DOWN, UP }

/**
 * Gesture classifier (PLAN.md Section 7). Only the first finger counts; one stroke is one gesture, decided by the
 * first threshold it crosses:
 * - tap: rotate clockwise;
 * - horizontal drag: one cell per [swipeStepDp] of travel;
 * - downward drag: the piece follows the finger, one row per [swipeStepDp] of travel (a push: never locks, scores
 *   +1 per row); a quick downward release hard-drops only if the release velocity is >= 1500 dp/s, the travel is
 *   >= 48 dp, the stroke is within 30 degrees of vertical and it began after the current piece spawned;
 * - upward flick: hold.
 * A cancelled stroke does nothing.
 */
fun Modifier.gameGestures(router: InputRouter, swipeStepDp: Int): Modifier =
    pointerInput(router, swipeStepDp) { classify(router, swipeStepDp.toFloat()) }

private suspend fun PointerInputScope.classify(router: InputRouter, stepDp: Float) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        router.noteInput(InputKind.TOUCH)
        val id = down.id
        val start = down.position
        val startTime = down.uptimeMillis
        val spawnAtStart = router.spawnGeneration
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var stroke = StrokeKind.UNDECIDED
        var stepsDone = 0
        var lastMoveUptime = down.uptimeMillis
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == id } ?: return@awaitEachGesture
            tracker.addPosition(change.uptimeMillis, change.position)
            val dx = (change.position.x - start.x) / density
            val dy = (change.position.y - start.y) / density

            // Cancelled (consumed): not a lift. A lift that ends off the surface is still a lift.
            if (!change.pressed && change.isConsumed) {
                return@awaitEachGesture
            }
            if (!change.pressed) {
                // A flick needs a fresh sample: a lift long after the last movement has no throw in it.
                val fresh = change.uptimeMillis - lastMoveUptime <= FLICK_FRESH_MS
                val vy = if (fresh) tracker.calculateVelocity().y / density else 0f
                when (stroke) {
                    StrokeKind.UNDECIDED ->
                        if (kotlin.math.hypot(dx, dy) < TAP_SLOP_DP && change.uptimeMillis - startTime <= TAP_MAX_MS) {
                            router.onGestureRotate(1)
                        }
                    StrokeKind.DOWN ->
                        if (vy >= HARD_DROP_DP_PER_S && dy >= HARD_DROP_MIN_TRAVEL_DP &&
                            abs(dx) <= dy * HARD_DROP_MAX_ANGLE_TAN
                        ) {
                            router.onGestureHardDrop(spawnAtStart)
                        }
                    StrokeKind.UP -> if (vy < -HOLD_FLICK_DP_PER_S) router.onGestureHold()
                    StrokeKind.HORIZONTAL -> Unit
                }
                return@awaitEachGesture
            }

            lastMoveUptime = change.uptimeMillis
            when (stroke) {
                StrokeKind.UNDECIDED -> {
                    val h = abs(dx) / stepDp
                    val v = abs(dy) / VERTICAL_START_DP
                    if (h >= 1f && h >= v) {
                        stroke = StrokeKind.HORIZONTAL
                        val steps = (dx / stepDp).toInt()
                        if (steps != 0) router.onGestureShift(steps)
                        stepsDone = steps
                    } else if (v >= 1f) {
                        stroke = if (dy > 0) StrokeKind.DOWN else StrokeKind.UP
                    }
                }
                StrokeKind.HORIZONTAL -> {
                    val steps = (dx / stepDp).toInt()
                    if (steps != stepsDone) {
                        router.onGestureShift(steps - stepsDone)
                        stepsDone = steps
                    }
                }
                StrokeKind.DOWN -> {
                    // Rows only accumulate: dragging back up does not undo a push.
                    val steps = (dy / stepDp).toInt()
                    // A new piece ended this stroke's pushing: it began on the old one.
                    if (steps > stepsDone && router.spawnGeneration == spawnAtStart) {
                        router.onGestureSoftSteps(steps - stepsDone)
                        stepsDone = steps
                    }
                }
                StrokeKind.UP -> Unit
            }
        }
    }
}
