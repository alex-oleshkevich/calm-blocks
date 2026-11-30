package com.alex.calmblocks.core.game

import com.alex.calmblocks.core.model.Board
import com.alex.calmblocks.core.model.Cell
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.core.model.RunConfig
import com.alex.calmblocks.core.random.SevenBag
import com.alex.calmblocks.core.random.Xoshiro128
import com.alex.calmblocks.core.rules.Collision
import com.alex.calmblocks.core.rules.Srs

class Game private constructor(initial: GameState) {
    var state: GameState = initial
        private set

    private var viewFor: GameState? = null
    private var viewCache: GameView? = null
    private var boardFor: String? = null
    private var boardCache: List<PieceKind?> = emptyList()

    /** Cheap render view of the current state; cached until the next tick. */
    val view: GameView
        get() {
            val s = state
            val cached = viewCache
            if (cached != null && viewFor === s) return cached
            if (boardFor !== s.board) {
                boardCache = List(Board.SIZE) { i ->
                    val c = s.board[i]
                    if (c == Board.EMPTY_CELL) null else Board.kindAt(s.board, i % Board.WIDTH, i / Board.WIDTH)
                }
                boardFor = s.board
            }
            val a = s.active
            var active: List<Cell> = emptyList()
            var ghost: List<Cell> = emptyList()
            if (a != null) {
                active = Srs.cells(a)
                var gy = a.y
                while (Collision.fits(s.board, a.kind, a.rotation, a.x, gy - 1)) gy--
                ghost = Srs.cells(a.kind, a.rotation, a.x, gy)
            }
            val v = GameView(
                board = boardCache, active = active, activeKind = a?.kind, ghost = ghost,
                hold = s.hold, holdUsed = s.holdUsed, next = s.queue, score = s.score, level = s.level,
                lines = s.lines, status = s.status, ticks = s.ticks, dangerRows = Board.inDanger(s.board),
            )
            viewFor = s
            viewCache = v
            return v
        }

    fun tick(input: TickInput): List<GameEvent> {
        val s = state
        if (s.status != RunStatus.PLAYING) return emptyList()
        val runner = TickRunner(s, input)
        runner.run()
        state = runner.toState()
        return runner.events
    }

    fun stateHash(): String = StateHash.sha256Hex(state)

    companion object {
        const val QUEUE_SIZE = 5

        /**
         * [runId] is metadata (not part of the hash); pass a unique one to tell saved runs apart.
         * The default is derived from the seed so the core stays deterministic.
         */
        fun newRun(seed: Long, config: RunConfig, runId: String = "run-" + java.lang.Long.toHexString(seed)): Game {
            val rng = Xoshiro128.seeded(seed)
            val bag = SevenBag(rng, emptyList())
            val queue = List(QUEUE_SIZE) { bag.next() }
            return Game(
                GameState(
                    seed = seed, config = config, runId = runId, board = Board.EMPTY, active = null,
                    hold = null, holdUsed = false, queue = queue, bag = bag.remaining(), rng = rng.state(),
                    score = 0, level = config.startLevel, lines = 0, combo = -1, backToBack = false,
                    ticks = 0, status = RunStatus.PLAYING, dasDir = 0, dasCounter = 0,
                ),
            )
        }

        fun restore(state: GameState): Game = Game(state)
    }
}
