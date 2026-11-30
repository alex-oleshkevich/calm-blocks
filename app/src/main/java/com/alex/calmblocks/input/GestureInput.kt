package com.alex.calmblocks.input

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
private const val DOUBLE_TAP_MS = 220L
private const val DOUBLE_TAP_RADIUS_DP = 48f
private const val VERTICAL_START_DP = 16f
private const val HARD_DROP_DP_PER_S = 1500f
private const val HARD_DROP_MIN_TRAVEL_DP = 48f
private const val HARD_DROP_MAX_ANGLE_TAN = 0.577f // tan 30 degrees: within 30 degrees of vertical
private const val HOLD_FLICK_DP_PER_S = 1200f

private enum class StrokeKind { UNDECIDED, HORIZONTAL, DOWN, UP }

/**
 * Gesture classifier (PLAN.md Section 7). Only the first finger counts; one stroke is one gesture, decided by the
 * first threshold it crosses:
 * - tap: rotate clockwise anywhere in the upper two thirds; a tap in the bottom third waits up to 220 ms for a
 *   second tap within 48 dp (also in the bottom third): a double tap hard-drops (same spawn guard: the first tap must
 *   have begun on the current piece), otherwise the pending rotation runs after the wait (at once if the next touch
 *   is anything but that second tap, or becomes a swipe);
 * - horizontal drag: one cell per [swipeStepDp] of travel;
 * - downward drag: the piece follows the finger, one row per [swipeStepDp] of travel (a push: never locks, scores
 *   +1 per row); a quick downward release hard-drops only if the release velocity is >= 1500 dp/s, the travel is
 *   >= 48 dp, the stroke is within 30 degrees of vertical and it began after the current piece spawned;
 * - upward flick: hold.
 * A cancelled stroke does nothing.
 */
fun Modifier.gameGestures(router: InputRouter, swipeStepDp: Int): Modifier =
    pointerInput(router, swipeStepDp) { classify(router, swipeStepDp.toFloat()) }

private suspend fun PointerInputScope.classify(router: InputRouter, stepDp: Float) = coroutineScope {
    val scope = this
    var pending: Job? = null // delayed rotation of a lower-third tap
    var pendingPos = Offset.Zero
    var pendingSpawn = 0
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        router.noteInput(InputKind.TOUCH)
        val id = down.id
        val start = down.position
        val startTime = down.uptimeMillis
        val spawnAtStart = router.spawnGeneration
        val lower = start.y >= size.height * 2f / 3f
        var secondOfPair = false
        var dropSpawn = 0
        pending?.let { job ->
            pending = null
            if (job.isActive) {
                job.cancel()
                val near = (start - pendingPos).getDistance() / density <= DOUBLE_TAP_RADIUS_DP
                if (lower && near) {
                    secondOfPair = true
                    dropSpawn = pendingSpawn
                } else {
                    router.onGestureRotate(1, pendingSpawn)
                }
            }
        }
        // The second touch of a pair either drops (clean tap) or releases the pending rotation (finally below).
        var pairOpen = secondOfPair
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var stroke = StrokeKind.UNDECIDED
        var stepsDone = 0
        var lastMoveUptime = down.uptimeMillis
        try {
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
                        StrokeKind.UNDECIDED -> {
                            val moved = kotlin.math.hypot(dx, dy)
                            if (moved < TAP_SLOP_DP && change.uptimeMillis - startTime <= TAP_MAX_MS) {
                                if (pairOpen) {
                                    pairOpen = false
                                    router.onGestureHardDrop(dropSpawn)
                                } else if (lower) {
                                    pendingPos = start
                                    pendingSpawn = spawnAtStart
                                    pending = scope.launch {
                                        delay(DOUBLE_TAP_MS)
                                        router.onGestureRotate(1, spawnAtStart)
                                    }
                                } else {
                                    router.onGestureRotate(1)
                                }
                            }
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
                        if (stroke != StrokeKind.UNDECIDED && pairOpen) {
                            // The second touch became a swipe: the first tap's rotation happens first.
                            pairOpen = false
                            router.onGestureRotate(1, dropSpawn)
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
        } finally {
            // Cancelled, vanished or too slow to be a tap: the first tap still rotates.
            if (pairOpen) router.onGestureRotate(1, dropSpawn)
        }
    }
}
