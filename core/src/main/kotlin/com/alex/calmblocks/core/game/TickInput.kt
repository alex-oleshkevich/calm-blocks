package com.alex.calmblocks.core.game

import kotlinx.serialization.Serializable

@Serializable
data class TickInput(
    /** Held direction: -1 left, 0 none, +1 right (auto-repeat by the game using RunConfig). */
    val dir: Int = 0,
    /** Discrete cell steps from touch drags this tick (negative = left), no auto-repeat. */
    val shift: Int = 0,
    /** Rows to push the piece down this tick (touch drag), applied at once; stops at the ground, never locks. */
    val softSteps: Int = 0,
    /** Held. */
    val softDrop: Boolean = false,
    /** -1 ccw, +1 cw, edge-triggered. */
    val rotate: Int = 0,
    /** Edge. */
    val hold: Boolean = false,
    /** Edge. */
    val hardDrop: Boolean = false,
)
