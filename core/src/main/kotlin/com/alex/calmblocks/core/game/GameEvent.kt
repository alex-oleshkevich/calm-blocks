package com.alex.calmblocks.core.game

import com.alex.calmblocks.core.model.Cell
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.core.model.TSpin

enum class TopOutReason { BLOCK_OUT, LOCK_OUT }

data class PlacementOutcome(
    val kind: PieceKind,
    val cells: List<Cell>,
    /** 0 = no hard drop. */
    val hardDropRows: Int,
    val clearedRows: List<Int>,
    val clearedCells: List<Pair<Cell, PieceKind>>,
    val lines: Int,
    val tSpin: TSpin,
    /** True when the back-to-back bonus was applied to this placement. */
    val backToBack: Boolean,
    /** Back-to-back chain length: bonuses applied in a row including this one (0 when [backToBack] is false). */
    val b2bChain: Int,
    /** Combo counter after this placement (-1 = none). */
    val combo: Int,
    val perfectClear: Boolean,
    /** Placement points (clear, combo, perfect clear); drop points are not included. */
    val points: Long,
    val levelBefore: Int,
    val levelAfter: Int,
)

sealed interface GameEvent {
    data class PieceSpawned(val kind: PieceKind) : GameEvent
    data class Moved(val dx: Int, val byGravity: Boolean, val soft: Boolean) : GameEvent
    data object MoveBlocked : GameEvent
    data class Rotated(val dir: Int, val kickIndex: Int) : GameEvent
    data object RotateBlocked : GameEvent
    /** [kind] is the piece that went into the hold slot. */
    data class Held(val kind: PieceKind) : GameEvent
    data object HoldDenied : GameEvent
    data class HardDropped(val rows: Int) : GameEvent
    data class Placed(val outcome: PlacementOutcome) : GameEvent
    data class LevelUp(val level: Int) : GameEvent
    data class DangerChanged(val inDanger: Boolean) : GameEvent
    data class GameOver(val reason: TopOutReason) : GameEvent
    data object GoalReached : GameEvent
}
