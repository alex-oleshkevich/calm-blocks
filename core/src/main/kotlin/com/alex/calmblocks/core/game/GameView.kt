package com.alex.calmblocks.core.game

import com.alex.calmblocks.core.model.Cell
import com.alex.calmblocks.core.model.PieceKind

data class GameView(
    /** 10*40, index y*10+x. */
    val board: List<PieceKind?>,
    val active: List<Cell>,
    val activeKind: PieceKind?,
    val ghost: List<Cell>,
    val hold: PieceKind?,
    val holdUsed: Boolean,
    val next: List<PieceKind>,
    val score: Long,
    val level: Int,
    val lines: Int,
    val status: RunStatus,
    val ticks: Long,
    /** Any locked cell in the top 4 visible rows (or above). */
    val dangerRows: Boolean,
)
