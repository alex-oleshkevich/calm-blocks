package com.alex.calmblocks.core.model

import kotlinx.serialization.Serializable

/**
 * The falling piece. (x, y) is the bottom-left of its bounding box (3x3, 4x4 for I).
 * Lock/gravity bookkeeping lives here so a snapshot resumes exactly.
 */
@Serializable
data class ActivePiece(
    val kind: PieceKind,
    val rotation: Rotation,
    val x: Int,
    val y: Int,
    /** Grounded ticks left before locking. */
    val lockTimer: Int,
    /** Lock resets used in the current lowest-row interval. */
    val resetsUsed: Int,
    /** Lowest box row reached so far. */
    val lowestY: Int,
    /** Q16.16 fall accumulator. */
    val fallAcc: Int,
    /** True while the last successful movement was a rotation. */
    val rotated: Boolean,
    /** Kick index (0-4) of the last successful rotation, -1 if none. */
    val lastKick: Int,
)
