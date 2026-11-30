package com.alex.calmblocks.loop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alex.calmblocks.AppGraph
import com.alex.calmblocks.audio.MusicTrack
import com.alex.calmblocks.core.game.Game
import com.alex.calmblocks.core.game.GameEvent
import com.alex.calmblocks.core.game.GameView
import com.alex.calmblocks.core.game.RunStatus
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.core.model.RunConfig
import com.alex.calmblocks.data.Animations
import com.alex.calmblocks.input.InputRouter
import com.alex.calmblocks.input.RouterEvent
import com.alex.calmblocks.render.FeedbackFx
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

enum class GamePhase { LOADING, LIVE, PAUSED, OVER }

/** What the HUD shows; equal values never invalidate the screen, so it only recomposes when a number or piece changes. */
data class Hud(
    val score: Long,
    val level: Int,
    val lines: Int,
    val hold: PieceKind?,
    val holdUsed: Boolean,
    val next: List<PieceKind>,
) {
    companion object {
        val EMPTY = Hud(0, 1, 0, null, false, emptyList())
    }
}

/** A short text beside the board ("Quad", "Twist"); [id] makes two equal labels in a row distinct. */
data class ClearLabel(val text: String, val id: Long)

/** The result card of a finished run. [goalReached] = the 150-line Marathon goal, otherwise topped out. */
data class GameResult(
    val goalReached: Boolean,
    val score: Long,
    val newBest: Boolean,
    val previousBest: Long,
    val lines: Int,
    val level: Int,
    val seconds: Long,
)

/**
 * Owns the running [Game]; scoped to the game's nav entry, so it survives recreation and a trip to Settings and back.
 * [tick] advances one logic tick (called by [GameLoop]); [publish] pushes the new state to the UI once per frame.
 */
class GameViewModel(
    private val graph: AppGraph,
    private val continueRun: Boolean,
    private val handle: SavedStateHandle,
) : ViewModel() {
    private val router get() = graph.router
    private val settings get() = graph.settingsStore.settings.value

    private var game: Game? = null

    var phase by mutableStateOf(GamePhase.LOADING)
        private set

    /** The render view of the current state. Read it in a draw scope only: it changes every frame. */
    var view by mutableStateOf<GameView?>(null)
        private set

    var hud by mutableStateOf(Hud.EMPTY)
        private set

    var label by mutableStateOf<ClearLabel?>(null)
        private set

    var result by mutableStateOf<GameResult?>(null)
        private set

    /** The last Save & exit failed; the pause sheet offers Try again / Exit without saving. */
    var saveFailed by mutableStateOf(false)
        private set

    var saving by mutableStateOf(false)
        private set

    val fx = FeedbackFx()

    /** The hint strip is showing; fades out once the player has moved, rotated and dropped. */
    var hintsVisible by mutableStateOf(false)
        private set

    private var movedOnce = false
    private var rotatedOnce = false
    private var droppedOnce = false

    private var labelJob: Job? = null
    private var labelId = 0L
    private var lastLevel = -1

    /** The run was restored from disk: its pause sheet is shown settled at once, without the fade-in. */
    var instantSheet by mutableStateOf(false)
        private set

    /** The player is on the way out: the lifecycle events of the closing screen must not pause or save again. */
    private var leaving = false

    init {
        // A recreated view model (process death) has `started` set: it reopens the saved run paused and never starts over it.
        val restored = handle.get<Boolean>(STARTED_KEY) == true
        handle[STARTED_KEY] = true
        viewModelScope.launch {
            if (restored) {
                val saved = graph.savedRunStore.load()
                if (saved != null) begin(Game.restore(saved), paused = true) else startNew(paused = true)
            } else if (continueRun) {
                val saved = graph.savedRunStore.load()
                if (saved != null) begin(Game.restore(saved)) else startNew()
            } else {
                // "New game" / "Play": the old checkpoint is replaced by this run's first checkpoint (pause, lock or stop).
                // It is not cleared here, so Home keeps showing its Continue summary while it fades out.
                startNew()
            }
        }
        viewModelScope.launch {
            graph.profileStore.ready.first { it }
            hintsVisible = !graph.profileStore.profile.value.hintsDone
        }
        viewModelScope.launch {
            graph.router.events.collect { e ->
                when (e) {
                    RouterEvent.PauseRequested, RouterEvent.ControllerDisconnected -> pause()
                    RouterEvent.RestartRequested -> if (phase == GamePhase.LIVE) restart()
                    is RouterEvent.MenuKeyPressed -> Unit
                }
            }
        }
        viewModelScope.launch { graph.audio.noisy.collect { pause() } }
    }

    // ---- Runs -------------------------------------------------------------------------------------------

    /** A fresh run: new seed, new run id, config from the current settings. */
    private fun startNew(paused: Boolean = false) {
        val s = settings
        val config = RunConfig(
            startLevel = s.startLevel,
            endless = s.endlessMarathon,
            autoRepeatDelayTicks = s.autoRepeatDelayTicks,
            autoRepeatRateTicks = s.autoRepeatRateTicks,
            softDropFactor = s.softDropFactor,
        )
        begin(Game.newRun(Random.nextLong(), config, UUID.randomUUID().toString()), paused)
    }

    private fun begin(g: Game, paused: Boolean = false) {
        game = g
        result = null
        saveFailed = false
        saving = false
        labelJob?.cancel()
        label = null
        fx.reset()
        router.clearHeld()
        lastLevel = g.state.level
        instantSheet = paused
        publish()
        apply(if (paused) GamePhase.PAUSED else GamePhase.LIVE)
        playMusicFor(g.state.level)
    }

    /** Restart = a new run (new run id), no confirmation. The old saved run is dropped first, so the new run's checkpoints are never wiped. */
    fun restart() {
        if (phase == GamePhase.LOADING) return
        game = null
        apply(GamePhase.LOADING)
        viewModelScope.launch {
            graph.appScope.launch { graph.savedRunStore.clear() }.join()
            startNew()
        }
    }

    /** The game screen came (back) on screen: put the router, music and music dimming back in step with the phase. */
    fun onShown() {
        val g = game ?: return
        apply(phase)
        if (phase != GamePhase.OVER) playMusicFor(g.state.level)
    }

    /** The player leaves the game screen for the menus. */
    fun onLeave() {
        leaving = true
        graph.audio.setPaused(false)
    }

    override fun onCleared() {
        graph.audio.setPaused(false)
    }

    // ---- Phases -----------------------------------------------------------------------------------------

    private fun apply(p: GamePhase) {
        phase = p
        router.mode = if (p == GamePhase.LIVE) InputRouter.Mode.GAME else InputRouter.Mode.MENU
        graph.audio.setPaused(p == GamePhase.PAUSED)
        if (p != GamePhase.LIVE) graph.feedback.onTick(false, false, settings)
    }

    fun pause() {
        if (leaving || phase != GamePhase.LIVE) return
        apply(GamePhase.PAUSED)
        fx.reset()
        game?.let { graph.savedRunStore.checkpoint(it.state) }
    }

    fun resume() {
        if (phase != GamePhase.PAUSED || saving) return
        saveFailed = false
        instantSheet = false
        apply(GamePhase.LIVE)
    }

    /** Activity `ON_STOP`: the process may be killed next, so queue the freshest checkpoint. */
    fun onStop() {
        val g = game ?: return
        if (leaving) return
        if (g.state.status == RunStatus.PLAYING) graph.savedRunStore.checkpoint(g.state)
    }

    /** Waits for the checkpoint to reach the disk, then calls [onSaved]; on failure the pause sheet offers a retry. */
    fun saveAndExit(onSaved: () -> Unit) {
        val g = game
        if (g == null) {
            onSaved()
            return
        }
        if (saving) return
        saving = true
        saveFailed = false
        viewModelScope.launch {
            graph.savedRunStore.checkpoint(g.state)
            val ok = graph.savedRunStore.flush()
            saving = false
            if (ok) onSaved() else saveFailed = true
        }
    }

    // ---- Ticking ----------------------------------------------------------------------------------------

    fun isLive(): Boolean = phase == GamePhase.LIVE

    /** One logic tick: drain input, step the core, hand the events to feedback, fx, hints and the saved run. */
    fun tick() {
        val g = game ?: return
        if (phase != GamePhase.LIVE) return
        val events = g.tick(router.drainTick())
        if (events.isNotEmpty()) onEvents(g, events)
        graph.feedback.onTick(true, g.view.dangerRows, settings)
        if (g.state.status != RunStatus.PLAYING && phase == GamePhase.LIVE) finish(g)
    }

    /** Pushes the current state to the UI. Cheap: the core caches its view per state. */
    fun publish() {
        val g = game ?: return
        val v = g.view
        view = v
        hud = Hud(v.score, v.level, v.lines, v.hold, v.holdUsed, v.next)
        if (v.level != lastLevel) {
            lastLevel = v.level
            if (phase == GamePhase.LIVE) playMusicFor(v.level)
        }
    }

    private fun onEvents(g: Game, events: List<GameEvent>) {
        val s = settings
        if (events.any { it is GameEvent.PieceSpawned }) graph.router.onPieceSpawned()
        val text = graph.feedback.onEvents(events, s, graph.controllers.connected.value?.deviceId)
        if (text != null) showLabel(text)
        fx.onEvents(events, animate = s.animations == Animations.STANDARD, hardDropTrail = s.hardDropTrail)
        if (hintsVisible) trackHints(events)
        if (g.state.status == RunStatus.PLAYING && events.any { it is GameEvent.Placed }) {
            graph.savedRunStore.checkpoint(g.state)
        }
    }

    private fun showLabel(text: String) {
        label = ClearLabel(text, ++labelId)
        labelJob?.cancel()
        labelJob = viewModelScope.launch {
            delay(LABEL_MS)
            label = null
        }
    }

    private fun trackHints(events: List<GameEvent>) {
        for (e in events) {
            when (e) {
                is GameEvent.Moved -> if (!e.byGravity && e.dx != 0) movedOnce = true
                is GameEvent.Rotated -> rotatedOnce = true
                is GameEvent.HardDropped -> droppedOnce = true
                else -> Unit
            }
        }
        if (movedOnce && rotatedOnce && droppedOnce) {
            hintsVisible = false
            graph.appScope.launch { graph.profileStore.markHintsDone() }
        }
    }

    private fun playMusicFor(level: Int) =
        graph.audio.setMusic(if (level >= 10) MusicTrack.PLAY_B else MusicTrack.PLAY_A)

    // ---- Game over --------------------------------------------------------------------------------------

    private fun finish(g: Game) {
        val s = g.state
        publish()
        apply(GamePhase.OVER)
        fx.reset()
        fx.gameOver(animate = settings.animations == Animations.STANDARD)
        graph.audio.setMusic(MusicTrack.GAME_OVER_STING)

        val previousBest = graph.profileStore.profile.value.best
        // Persist on the app scope: leaving the screen straight away must not lose the score.
        val persisted = graph.appScope.async {
            val newBest = graph.profileStore.finishRun(s.runId, s.score)
            graph.savedRunStore.clear()
            newBest
        }
        viewModelScope.launch {
            val newBest = persisted.await()
            graph.feedback.onGameOver(newBest, settings, graph.controllers.connected.value?.deviceId)
            delay(RESULT_DELAY_MS) // a beat to see the final board before the card
            result = GameResult(
                goalReached = s.status == RunStatus.GOAL_REACHED,
                score = s.score,
                newBest = newBest,
                previousBest = previousBest,
                lines = s.lines,
                level = s.level,
                seconds = s.ticks / TICKS_PER_SECOND,
            )
        }
    }

    private companion object {
        const val STARTED_KEY = "started"
        const val LABEL_MS = 900L
        const val RESULT_DELAY_MS = 450L
        const val TICKS_PER_SECOND = 60L
    }
}
