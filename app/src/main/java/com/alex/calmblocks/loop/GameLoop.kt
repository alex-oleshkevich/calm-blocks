package com.alex.calmblocks.loop

import androidx.compose.runtime.withFrameNanos

/**
 * Fixed 60 Hz logic on top of the display's frames (PLAN.md Section 2, Game loop).
 *
 * Each frame adds its elapsed time to an accumulator and runs whole ticks, at most [MAX_TICKS_PER_FRAME]; whatever is
 * still left after that is discarded, so a long stall slows the game for one frame instead of spiralling.
 * The timestamp and accumulator start at zero on every [run], so pause, `ON_STOP` and any resume never make the game jump ahead.
 */
object GameLoop {
    const val TICK_NANOS = 16_666_667L
    const val MAX_TICKS_PER_FRAME = 5

    /**
     * Runs until cancelled or until [isLive] turns false. [tick] advances the game by one logic tick;
     * [onFrame] is called after any frame that ticked, to publish the new state once.
     */
    suspend fun run(isLive: () -> Boolean, tick: () -> Unit, onFrame: () -> Unit) {
        var last = 0L
        var accumulator = 0L
        var first = true
        while (isLive()) {
            withFrameNanos { now ->
                if (first) {
                    first = false
                    last = now
                }
                accumulator += now - last
                last = now
                var ticks = 0
                while (accumulator >= TICK_NANOS && ticks < MAX_TICKS_PER_FRAME && isLive()) {
                    tick()
                    accumulator -= TICK_NANOS
                    ticks++
                }
                if (accumulator >= TICK_NANOS) accumulator = 0L
                if (ticks > 0) onFrame()
            }
        }
    }
}
