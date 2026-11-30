package com.alex.calmblocks.core.game

import com.alex.calmblocks.core.mode.Marathon
import com.alex.calmblocks.core.model.ActivePiece
import com.alex.calmblocks.core.model.Board
import com.alex.calmblocks.core.model.Cell
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.core.model.Rotation
import com.alex.calmblocks.core.model.TSpin
import com.alex.calmblocks.core.random.SevenBag
import com.alex.calmblocks.core.random.Xoshiro128
import com.alex.calmblocks.core.rules.Collision
import com.alex.calmblocks.core.rules.Gravity
import com.alex.calmblocks.core.rules.LockDelay
import com.alex.calmblocks.core.rules.Scoring
import com.alex.calmblocks.core.rules.Srs
import com.alex.calmblocks.core.rules.TSpinDetector

/** One tick of the rules, in the order of PLAN Section 3: spawn, input, gravity + lock timer, lock. */
internal class TickRunner(s: GameState, private val input: TickInput) {
    val events = ArrayList<GameEvent>(4)

    private val base = s
    private val config = s.config
    private var board = s.board
    private var p: ActivePiece? = s.active
    private var hold = s.hold
    private var holdUsed = s.holdUsed
    private var queue = s.queue
    private var bag = s.bag
    private var rng = s.rng
    private var score = s.score
    private var level = s.level
    private var lines = s.lines
    private var combo = s.combo
    private var b2b = s.backToBack
    private var b2bChain = s.b2bChain
    private var status = s.status
    private var dasDir = s.dasDir
    private var dasCounter = s.dasCounter

    fun toState(): GameState = base.copy(
        board = board, active = p, hold = hold, holdUsed = holdUsed, queue = queue, bag = bag, rng = rng,
        score = score, level = level, lines = lines, combo = combo, backToBack = b2b, b2bChain = b2bChain,
        ticks = base.ticks + 1, status = status, dasDir = dasDir, dasCounter = dasCounter,
    )

    private val live get() = status == RunStatus.PLAYING

    /** True when the lock timer was (re)started this tick: that tick does not also count down. */
    private var timerFresh = false

    fun run() {
        // 1. Spawn
        if (p == null) spawnFromQueue()
        if (!live) return
        // 2. Input: hold, rotate, horizontal, soft-drop flag, hard drop
        if (input.hold) doHold()
        if (!live) return
        if (input.rotate != 0) rotate(if (input.rotate > 0) 1 else -1)
        horizontal()
        if (input.softSteps > 0) pushDown(input.softSteps)
        if (input.hardDrop) {
            hardDrop()
            return
        }
        // 3. Gravity, then lock timer
        gravity(input.softDrop)
        val a = p!!
        if (grounded(a)) {
            // After the 15th reset afterMove no longer restarts the timer, so the timer alone ends the piece.
            val t = if (timerFresh) a.lockTimer else a.lockTimer - 1
            if (t <= 0) lock(0) else p = a.copy(lockTimer = t)
        }
    }

    private fun grounded(a: ActivePiece) = !Collision.fits(board, a.kind, a.rotation, a.x, a.y - 1)

    // ---- spawn / hold ----

    private fun spawnFromQueue() {
        val kind = queue[0]
        val gen = Xoshiro128(rng)
        val b = SevenBag(gen, bag)
        queue = queue.subList(1, queue.size) + b.next()
        bag = b.remaining()
        rng = gen.state()
        spawn(kind)
    }

    private fun spawn(kind: PieceKind) {
        val y = Srs.spawnY(kind)
        var piece = ActivePiece(
            kind, Rotation.SPAWN, Srs.SPAWN_X, y, LockDelay.TICKS, 0, y, 0, false, -1,
        )
        events += GameEvent.PieceSpawned(kind)
        if (!Collision.fits(board, kind, Rotation.SPAWN, piece.x, y)) {
            p = piece
            status = RunStatus.TOPPED_OUT
            events += GameEvent.GameOver(TopOutReason.BLOCK_OUT)
            return
        }
        if (Collision.fits(board, kind, Rotation.SPAWN, piece.x, y - 1)) piece = piece.copy(y = y - 1, lowestY = y - 1)
        p = piece
    }

    private fun doHold() {
        if (holdUsed) {
            events += GameEvent.HoldDenied
            return
        }
        val cur = p!!.kind
        val old = hold
        hold = cur
        holdUsed = true
        events += GameEvent.Held(cur)
        if (old == null) spawnFromQueue() else spawn(old)
    }

    // ---- movement ----

    /** After any successful move or rotation: lowest-row bookkeeping, then a lock reset if grounded. */
    private fun afterMove() {
        var a = p!!
        if (a.y < a.lowestY) {
            // A row lower than any reached before: the count and the timer start over.
            a = a.copy(lowestY = a.y, resetsUsed = 0, lockTimer = LockDelay.TICKS)
            timerFresh = true
        }
        if (grounded(a) && a.resetsUsed < LockDelay.MAX_RESETS) {
            a = a.copy(lockTimer = LockDelay.TICKS, resetsUsed = a.resetsUsed + 1)
            timerFresh = true
        }
        p = a
    }

    private fun tryMove(dx: Int): Boolean {
        val a = p!!
        if (!Collision.fits(board, a.kind, a.rotation, a.x + dx, a.y)) return false
        p = a.copy(x = a.x + dx, rotated = false)
        afterMove()
        events += GameEvent.Moved(dx, byGravity = false, soft = false)
        return true
    }

    private fun rotate(dir: Int) {
        val a = p!!
        val to = a.rotation.turned(dir)
        val kicks = Srs.kicks(a.kind, a.rotation, to)
        if (kicks == null) return // O: never kicks and its shape never changes: no move, no reset, no event
        for (i in 0 until 5) {
            val nx = a.x + kicks[i * 2]
            val ny = a.y + kicks[i * 2 + 1]
            if (Collision.fits(board, a.kind, to, nx, ny)) {
                p = a.copy(rotation = to, x = nx, y = ny, rotated = true, lastKick = i)
                afterMove()
                events += GameEvent.Rotated(dir, i)
                return
            }
        }
        events += GameEvent.RotateBlocked
    }

    private fun horizontal() {
        val shift = input.shift
        if (shift != 0) {
            val d = if (shift > 0) 1 else -1
            var n = if (shift > 0) shift else -shift
            while (n-- > 0) {
                if (!tryMove(d)) { events += GameEvent.MoveBlocked; break }
            }
        }
        val d = input.dir
        if (d == 0) {
            dasDir = 0
            dasCounter = 0
        } else if (d != dasDir) {
            dasDir = d
            dasCounter = 0
            if (!tryMove(d)) events += GameEvent.MoveBlocked
        } else {
            dasCounter++
            val delay = config.autoRepeatDelayTicks
            if (dasCounter >= delay) {
                tryMove(d)
                dasCounter = delay - config.autoRepeatRateTicks
            }
        }
    }

    private fun gravity(soft: Boolean) {
        val a = p!!
        if (grounded(a)) {
            if (a.fallAcc != 0) p = a.copy(fallAcc = 0)
            return
        }
        val rate = if (soft) Gravity.softDrop(level, config.softDropFactor) else Gravity.perTick(level)
        var acc = a.fallAcc + rate
        var y = a.y
        var rows = 0
        while (acc >= Gravity.ONE) {
            if (Collision.fits(board, a.kind, a.rotation, a.x, y - 1)) {
                y--
                acc -= Gravity.ONE
                rows++
            } else {
                acc = 0
                break
            }
        }
        if (rows == 0) {
            p = a.copy(fallAcc = acc)
            return
        }
        p = if (y < a.lowestY) {
            timerFresh = true
            a.copy(y = y, fallAcc = acc, rotated = false, lowestY = y, resetsUsed = 0, lockTimer = LockDelay.TICKS)
        } else {
            a.copy(y = y, fallAcc = acc, rotated = false)
        }
        if (soft) score += rows.toLong() * Scoring.SOFT_DROP_PER_ROW
        events += GameEvent.Moved(0, byGravity = !soft, soft = soft)
    }

    /** Touch push: up to [rows] rows down immediately, +1 point per row moved; stops at the ground, never locks. */
    private fun pushDown(rows: Int) {
        val a = p!!
        var y = a.y
        while (y - a.y > -rows && Collision.fits(board, a.kind, a.rotation, a.x, y - 1)) y--
        val moved = a.y - y
        if (moved == 0) return
        p = if (y < a.lowestY) {
            timerFresh = true
            a.copy(y = y, rotated = false, lowestY = y, resetsUsed = 0, lockTimer = LockDelay.TICKS)
        } else {
            a.copy(y = y, rotated = false)
        }
        score += moved.toLong() * Scoring.SOFT_DROP_PER_ROW
        events += GameEvent.Moved(0, byGravity = false, soft = true)
    }

    private fun hardDrop() {
        var a = p!!
        var rows = 0
        while (Collision.fits(board, a.kind, a.rotation, a.x, a.y - rows - 1)) rows++
        if (rows > 0) a = a.copy(y = a.y - rows, rotated = false, lowestY = minOf(a.lowestY, a.y - rows))
        p = a
        score += rows.toLong() * Scoring.HARD_DROP_PER_ROW
        events += GameEvent.HardDropped(rows)
        lock(rows)
    }

    // ---- lock, clear, score ----

    private fun lock(hardDropRows: Int) {
        val a = p!!
        val offsets = Srs.offsets(a.kind, a.rotation)
        val cells = Srs.cells(a)
        val dangerBefore = Board.inDanger(board)
        p = null
        holdUsed = false

        if (cells.all { it.y >= Board.VISIBLE }) { // lock out, before any line removal
            board = Board.place(board, a.kind, offsets, a.x, a.y)
            status = RunStatus.TOPPED_OUT
            events += GameEvent.GameOver(TopOutReason.LOCK_OUT)
            return
        }

        val tSpin = TSpinDetector.detect(board, a)
        board = Board.place(board, a.kind, offsets, a.x, a.y)
        val rows = Board.fullRows(board)
        val n = rows.size
        val clearedCells = ArrayList<Pair<Cell, PieceKind>>(n * Board.WIDTH)
        for (y in rows) for (x in 0 until Board.WIDTH) clearedCells += Cell(x, y) to Board.kindAt(board, x, y)!!
        if (n > 0) board = Board.removeRows(board, rows)
        val perfect = n > 0 && board == Board.EMPTY

        val levelBefore = level
        val difficult = Scoring.isDifficult(n, tSpin)
        val b2bApplied = difficult && b2b
        if (n > 0) {
            combo++
            b2b = difficult
            b2bChain = if (!difficult) 0 else if (b2bApplied) b2bChain + 1 else 0
        } else {
            combo = -1
        }
        val points = Scoring.placement(n, tSpin, levelBefore, combo, b2bApplied, perfect)
        score += points
        lines += n
        level = Marathon.level(config.startLevel, lines)

        events += GameEvent.Placed(
            PlacementOutcome(
                kind = a.kind, cells = cells, hardDropRows = hardDropRows, clearedRows = rows,
                clearedCells = clearedCells, lines = n, tSpin = tSpin, backToBack = b2bApplied, b2bChain = b2bChain, combo = combo,
                perfectClear = perfect, points = points, levelBefore = levelBefore, levelAfter = level,
            ),
        )
        if (level > levelBefore) events += GameEvent.LevelUp(level)
        val dangerAfter = Board.inDanger(board)
        if (dangerAfter != dangerBefore) events += GameEvent.DangerChanged(dangerAfter)
        if (Marathon.goalReached(lines, config.endless)) {
            status = RunStatus.GOAL_REACHED
            events += GameEvent.GoalReached
        }
    }
}
