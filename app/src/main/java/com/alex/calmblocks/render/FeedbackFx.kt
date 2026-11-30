package com.alex.calmblocks.render

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.alex.calmblocks.core.game.GameEvent
import com.alex.calmblocks.core.model.Cell
import com.alex.calmblocks.core.model.PieceKind

/**
 * The short board effects (PLAN §8): cleared rows fading out (250 ms for a quad, 180 ms otherwise), a 60 ms brighten of
 * the locked cells, the hard-drop trail, a 400 ms board tint on a perfect clear and the 600 ms grey-out of the stack at
 * game over. Purely visual; the board reads the alphas while drawing and [BoardView] advances the clock while [active].
 * Nothing but the game-over grey is started when animations are Reduced, and that one is then applied instantly.
 */
@Stable
class FeedbackFx {
    /** True while an effect is running; the board composable drives [advance] on every frame until it turns false. */
    var active by mutableStateOf(false)
        private set

    /** Frame clock of the running effects. Read in the draw phase so the board repaints on each frame. */
    var nowNanos by mutableLongStateOf(0L)
        private set

    /** The run is over: the stack stays grey and the danger tint is gone. */
    var greyed by mutableStateOf(false)
        private set

    private var clearStart = 0L
    private var clearDuration = CLEAR_NANOS
    private var clearCells: List<Pair<Cell, PieceKind>> = emptyList()

    private var trailStart = 0L
    private var trailCells: List<Cell> = emptyList()
    private var trailKind = PieceKind.I
    private var trailRows = 0
    var trailXs = IntArray(0)
        private set
    var trailTops = IntArray(0)
        private set

    private var lockStart = 0L
    private var lockCells: List<Cell> = emptyList()

    private var tintStart = 0L
    private var tintOn = false

    private var greyStart = 0L

    private var settleStart = 0L
    private var settleOn = false

    private var dropStart = 0L
    private var dropClearedRows: IntArray = IntArray(0)

    private var levelStart = 0L
    private var levelOn = false

    fun onEvents(events: List<GameEvent>, animate: Boolean, hardDropTrail: Boolean) {
        if (!animate) return
        for (e in events) {
            if (e is GameEvent.LevelUp) {
                levelStart = System.nanoTime()
                levelOn = true
                nowNanos = levelStart
                active = true
                continue
            }
            if (e !is GameEvent.Placed) continue
            val o = e.outcome
            val now = System.nanoTime()
            // A new placement ends whatever the previous one still had running, so nothing mid-slide is misplaced.
            clearCells = emptyList()
            dropClearedRows = IntArray(0)
            trailCells = emptyList()
            if (o.hardDropRows > 0) {
                settleStart = now
                settleOn = true
            }
            if (o.clearedCells.isNotEmpty()) {
                clearCells = o.clearedCells
                clearDuration = if (o.lines >= 4) QUAD_NANOS else CLEAR_NANOS
                clearStart = now
                // The rows above slide down once the sweep is mostly done.
                dropClearedRows = o.clearedRows.sorted().toIntArray()
                dropStart = now + (clearDuration * 0.6f).toLong()
            }
            if (hardDropTrail && o.hardDropRows > 0) {
                trailCells = o.cells
                trailKind = o.kind
                trailRows = o.hardDropRows
                trailStart = now
                // Columns of the piece and the top row of each, computed once here (not per frame).
                val cols = o.cells.map { it.x }.distinct()
                trailXs = IntArray(cols.size) { cols[it] }
                trailTops = IntArray(cols.size) { i -> o.cells.filter { it.x == cols[i] }.maxOf { it.y } }
            }
            lockCells = if (o.clearedRows.isEmpty()) o.cells else o.cells.filter { it.y !in o.clearedRows }
            lockStart = now
            if (o.perfectClear) {
                tintOn = true
                tintStart = now
            }
            nowNanos = now
            active = true
        }
    }

    /** The run ended: fade the stack to grey (instantly when [animate] is false) and keep it grey. */
    fun gameOver(animate: Boolean) {
        val now = System.nanoTime()
        greyed = true
        greyStart = if (animate) now else now - GREY_NANOS.toLong()
        nowNanos = now
        active = true
    }

    /** Called once per frame by the board while [active]. */
    fun advance(frameNanos: Long) {
        nowNanos = frameNanos
        val busy = clearAlpha() > 0f || dropProgress() < 1f && dropClearedRows.isNotEmpty() || settleOffset() > 0f || levelAlpha() > 0f || trailAlpha() > 0f || lockAlpha() > 0f || tintAlpha() > 0f || (greyed && greyAlpha() < 1f)
        if (!busy) {
            clearCells = emptyList()
            trailCells = emptyList()
            lockCells = emptyList()
            tintOn = false
            settleOn = false
            levelOn = false
            dropClearedRows = IntArray(0)
            active = false
        }
    }

    /** Drops everything at once (pause, restart, game over). */
    fun reset() {
        clearCells = emptyList()
        trailCells = emptyList()
        lockCells = emptyList()
        tintOn = false
        settleOn = false
        levelOn = false
        dropClearedRows = IntArray(0)
        greyed = false
        active = false
    }

    /** The cleared cells with their pre-clear positions, and their current opacity (1 → 0). Empty when idle. */
    val clearedCells: List<Pair<Cell, PieceKind>> get() = clearCells

    /** 1 while the row sweep is running, 0 when idle. */
    fun clearAlpha(): Float =
        if (clearCells.isEmpty() || nowNanos - clearStart >= clearDuration) 0f else 1f

    /**
     * Opacity of a cleared cell in column [x]: the sweep starts at the centre columns and moves outward; the first half of
     * the duration is the start delay (by distance from the centre), the second half is each cell's own fade.
     */
    fun clearAlphaAt(x: Int): Float {
        if (clearCells.isEmpty()) return 0f
        val dist = kotlin.math.abs(x - 4.5f) / 4.5f
        val half = clearDuration / 2f
        val p = (nowNanos - clearStart - dist * half) / half
        return (1f - p.coerceAtLeast(0f)).coerceIn(0f, 1f)
    }

    /** 0..1 progress of the post-clear drop of the rows above (ease-out); 1 when idle. */
    fun dropProgress(): Float {
        if (dropClearedRows.isEmpty()) return 1f
        val p = ((nowNanos - dropStart) / DROP_NANOS).coerceIn(0f, 1f)
        return 1f - (1f - p) * (1f - p) * (1f - p)
    }

    /** Rows the cells at (new) board row [y] still have to fall, given the [remaining] share (1 - [dropProgress]) of the slide. */
    fun dropRowsAt(y: Int, remaining: Float): Float {
        val rows = dropClearedRows
        if (rows.isEmpty() || remaining <= 0f) return 0f
        var k = 0
        for (i in rows.indices) if (rows[i] - i <= y) k++
        return k * remaining
    }

    /** Landing settle: 0..1..0 over 80 ms (down, then spring back); multiply by 1 dp. */
    fun settleOffset(): Float {
        if (!settleOn) return 0f
        val p = ((nowNanos - settleStart) / SETTLE_NANOS).coerceAtLeast(0f)
        if (p >= 1f) return 0f
        return if (p < 0.5f) p * 2f else (1f - p) * 2f
    }

    /** Level-up: 1 → 0 over 600 ms; the board border blends towards the accent by this much. */
    fun levelAlpha(): Float {
        if (!levelOn) return 0f
        val p = ((nowNanos - levelStart) / LEVEL_NANOS).coerceAtLeast(0f)
        return if (p >= 1f) 0f else 1f - p
    }

    /** The locked piece's cells, the piece kind, how many rows it fell. */
    val trailPiece: List<Cell> get() = trailCells
    val trailKindValue: PieceKind get() = trailKind
    val trailDistance: Int get() = trailRows

    fun trailAlpha(): Float {
        if (trailCells.isEmpty()) return 0f
        val p = ((nowNanos - trailStart) / TRAIL_NANOS).coerceAtLeast(0f)
        return (TRAIL_PEAK * (1f - p)).coerceIn(0f, TRAIL_PEAK).let { if (p >= 1f) 0f else it }
    }

    /** The locked piece's cells that stay on the board, brightened for a moment. */
    val lockedCells: List<Cell> get() = lockCells

    fun lockAlpha(): Float {
        if (lockCells.isEmpty()) return 0f
        val p = ((nowNanos - lockStart) / LOCK_NANOS).coerceAtLeast(0f)
        return if (p >= 1f) 0f else (LOCK_PEAK * (1f - p)).coerceIn(0f, LOCK_PEAK)
    }

    /** Strength of the board-wide tint after a perfect clear (0 when idle). */
    fun tintAlpha(): Float {
        if (!tintOn) return 0f
        val p = ((nowNanos - tintStart) / TINT_NANOS).coerceAtLeast(0f)
        return if (p >= 1f) 0f else (TINT_PEAK * (1f - p)).coerceIn(0f, TINT_PEAK)
    }

    /** How grey the stack is: 0 while playing, 1 once the game-over fade has finished. */
    fun greyAlpha(): Float {
        if (!greyed) return 0f
        return ((nowNanos - greyStart) / GREY_NANOS).coerceIn(0f, 1f)
    }

    private companion object {
        const val CLEAR_NANOS = 150_000_000f
        const val QUAD_NANOS = 250_000_000f
        const val TRAIL_NANOS = 120_000_000f
        const val TRAIL_PEAK = 0.22f
        const val LOCK_NANOS = 60_000_000f
        const val LOCK_PEAK = 0.3f
        const val TINT_NANOS = 400_000_000f
        const val TINT_PEAK = 0.16f
        const val GREY_NANOS = 600_000_000f
        const val DROP_NANOS = 120_000_000f
        const val SETTLE_NANOS = 80_000_000f
        const val LEVEL_NANOS = 600_000_000f
    }
}
