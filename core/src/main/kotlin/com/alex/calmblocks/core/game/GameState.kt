package com.alex.calmblocks.core.game

import com.alex.calmblocks.core.model.ActivePiece
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.core.model.RunConfig
import com.alex.calmblocks.core.random.RngState
import kotlinx.serialization.Serializable

enum class RunStatus { PLAYING, TOPPED_OUT, GOAL_REACHED }

/** Immutable snapshot with everything needed to resume a run exactly. */
@Serializable
data class GameState(
    val seed: Long,
    val config: RunConfig,
    val runId: String,
    /** 400 chars, index y*10+x; see Board. */
    val board: String,
    val active: ActivePiece?,
    val hold: PieceKind?,
    val holdUsed: Boolean,
    /** The 5 upcoming pieces. */
    val queue: List<PieceKind>,
    /** Undealt pieces of the current bag. */
    val bag: List<PieceKind>,
    val rng: RngState,
    val score: Long,
    val level: Int,
    val lines: Int,
    /** -1 = no combo. */
    val combo: Int,
    val backToBack: Boolean,
    /** Consecutive placements that received the back-to-back bonus (0 = none yet). */
    val b2bChain: Int = 0,
    val ticks: Long,
    val status: RunStatus,
    /** Auto-repeat direction being charged (0 = none) and ticks charged. */
    val dasDir: Int,
    val dasCounter: Int,
)
