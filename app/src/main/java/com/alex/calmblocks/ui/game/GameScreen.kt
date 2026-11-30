package com.alex.calmblocks.ui.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.union
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.viewModelFactory
import com.alex.calmblocks.core.model.Board
import com.alex.calmblocks.data.Settings
import com.alex.calmblocks.input.gameGestures
import com.alex.calmblocks.loop.GameLoop
import com.alex.calmblocks.loop.GamePhase
import com.alex.calmblocks.loop.GameViewModel
import com.alex.calmblocks.render.BoardPadding
import com.alex.calmblocks.render.BoardView
import com.alex.calmblocks.render.boardHeight
import com.alex.calmblocks.render.boardWidth
import com.alex.calmblocks.ui.theme.LocalAppGraph
import com.alex.calmblocks.ui.theme.LocalSettings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.floor

/**
 * The game: HUD, board, first-game hints, and the pause / game-over overlays.
 * All state lives in [GameViewModel], scoped to this nav entry; this composable only lays it out and routes input.
 */
@Composable
fun GameScreen(continueRun: Boolean, onExit: () -> Unit, onOpenSettings: () -> Unit) {
    val graph = LocalAppGraph.current
    val vm: GameViewModel = viewModel(
        factory = viewModelFactory { initializer { GameViewModel(graph, continueRun, createSavedStateHandle()) } },
    )
    val settings = LocalSettings.current

    val leave = {
        vm.onLeave()
        onExit()
    }

    // Anything that takes the screen away pauses the run; coming back never resumes by itself.
    // A rotation recreates the activity: that is not "the screen was taken away".
    val activity = LocalContext.current.activity()
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (activity?.isChangingConfigurations != true) vm.pause() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.onStop() }

    // The loop runs only while the screen is resumed and the game is live; every restart begins with a clean accumulator.
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(vm) {
        vm.onShown()
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { vm.phase }.collectLatest { phase ->
                if (phase == GamePhase.LIVE) GameLoop.run(vm::isLive, vm::tick, vm::publish)
            }
        }
    }

    var cardReady by remember { mutableStateOf(false) }
    val cardUp = vm.phase == GamePhase.OVER && vm.result != null
    LaunchedEffect(cardUp) {
        if (cardUp) {
            delay(650)
            cardReady = true
        } else {
            cardReady = false
        }
    }

    BackHandler {
        when (vm.phase) {
            GamePhase.LIVE -> vm.pause()
            GamePhase.PAUSED -> if (!vm.saving) vm.resume()
            GamePhase.LOADING -> leave()
            // Not before the result card is up and past its input guard: an early B / Esc must not skip it.
            GamePhase.OVER -> if (cardReady) leave()
        }
    }

    // Losing window focus (multi-window, notification shade, system dialogs) pauses a live run; a blip shorter than
    // 300 ms (rotation, bars appearing) is ignored.
    val windowInfo = LocalWindowInfo.current
    LaunchedEffect(vm) {
        var hadFocus = false
        snapshotFlow { windowInfo.isWindowFocused }.collectLatest { focused ->
            if (focused) {
                hadFocus = true
            } else if (hadFocus) {
                delay(300)
                vm.pause()
            }
        }
    }
    val region = rememberGameRegion()
    val land = region.side
    // Landscape play is immersive; the bars return on pause, game over and when the screen is left.
    ImmersiveWhile(land && vm.phase == GamePhase.LIVE)

    // On a folded / hinged display the game keeps to one side of the separation.
    Box(Modifier.fillMaxSize().padding(start = region.start, top = region.top, end = region.end, bottom = region.bottom)) {
        // Bar sizes are measured whether or not the bars are showing, so the board never moves when they come and go.
        val gameInsets = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(gameInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                // Nothing in the game may ever hold focus: during play keys belong to the router, and under a sheet
                // focus stays inside the sheet. (Touch on Pause / Hold works without focus.)
                .focusProperties { canFocus = false }
                // Under a sheet the game is hidden from TalkBack too.
                .then(if (vm.phase == GamePhase.PAUSED || vm.phase == GamePhase.OVER) Modifier.clearAndSetSemantics { } else Modifier),
        ) {
            if (land) LandscapeGame(vm, settings) else PortraitGame(vm, settings)
        }

        PauseOverlay(
            visible = vm.phase == GamePhase.PAUSED,
            land = land,
            hud = vm.hud,
            saveFailed = vm.saveFailed,
            saving = vm.saving,
            onResume = vm::resume,
            onSettings = onOpenSettings,
            onRestart = vm::restart,
            onSaveAndExit = { vm.saveAndExit(leave) },
            onExitWithoutSaving = leave,
            instant = vm.instantSheet,
        )
        GameOverOverlay(
            land = land,
            result = if (vm.phase == GamePhase.OVER) vm.result else null,
            onPlayAgain = vm::restart,
            onHome = leave,
        )
    }
}

/** Largest whole-dp cell that fits [availW] x [availH] with the well's padding around 10 x 20 cells. */
private fun fitCell(availW: Dp, availH: Dp): Dp {
    val byW = (availW - BoardPadding * 2).value / Board.WIDTH
    val byH = (availH - BoardPadding * 2).value / Board.VISIBLE
    // PLAN §8: cells are 36 dp at most; on bigger windows the board stays that size, centred.
    return floor(minOf(byW, byH)).coerceIn(6f, 36f).dp
}

/** The strip under the board that always exists in portrait; the first-game hint and the clear label use it, so the board never resizes. */
private val PortraitHintStrip = 40.dp

@Composable
private fun PortraitGame(vm: GameViewModel, settings: Settings) {
    val router = LocalAppGraph.current.router
    val hud = vm.hud
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val scale = hudScale()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The board's width drives the HUD: the top row and the Hold / Next row span exactly the board.
        val topBar = 62.dp * scale
        val tiles = 70.dp * scale
        val bottom = PortraitHintStrip + 12.dp + navBottom
        val cell = fitCell(maxWidth - 32.dp, maxHeight - topBar - tiles - bottom - 8.dp)
        val boardW = boardWidth(cell)

        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                Modifier.width(boardW).height(topBar),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PauseButton(vm::pause)
                StatStack("Score", Numbers.format(hud.score), Modifier.weight(1f))
                StatStack("Level", hud.level.toString(), announce = true, highlight = true)
                StatStack("Lines", Numbers.format(hud.lines))
            }
            Row(
                Modifier.width(boardW).height(tiles).padding(top = 2.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HoldTile(hud.hold, hud.holdUsed, router::onGestureHold, Modifier.weight(1f).fillMaxHeight())
                NextTile(hud.next, settings.nextCount, Modifier.weight(1f).fillMaxHeight())
            }

            // Everything under the HUD is the gesture surface: tap rotates, swipes move and drop, an up-flick holds.
            Box(Modifier.weight(1f).fillMaxWidth().gameGestures(router, settings.swipeStepDp)) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                        BoardView(view = { vm.view }, fx = vm.fx, cell = cell)
                    }
                    Box(Modifier.fillMaxWidth().height(PortraitHintStrip), contentAlignment = Alignment.Center) {
                        FirstGameHint(vm.hintsVisible && vm.label == null, landscape = false)
                        ClearLabelChip(vm.label)
                    }
                    Spacer(Modifier.height(12.dp + navBottom))
                }
            }
        }
    }
}

@Composable
private fun LandscapeGame(vm: GameViewModel, settings: Settings) {
    val router = LocalAppGraph.current.router
    val hud = vm.hud
    val navBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val scale = hudScale()

    // The whole area is the gesture surface; the HUD's own buttons (Pause, Hold) keep their taps.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The gesture layer sits behind the HUD, so a tap on Hold or Pause never also rotates.
        Box(Modifier.fillMaxSize().gameGestures(router, settings.swipeStepDp))
        val gap = 16.dp
        val cell = minOf(
            fitCell(maxWidth, maxHeight - navBottom - 8.dp),
            fitCell(maxWidth - (SideTileWidth * scale + gap) * 2 - 16.dp, maxHeight),
        )
        val boardW = boardWidth(cell)
        // The side columns start exactly at the board's top edge (the board is centred in the room above the nav bar).
        val top = (maxHeight - navBottom - boardHeight(cell)) / 2
        // Both side columns have the same width, so board + columns sit exactly centred in the window.
        val colW = SideTileWidth * scale
        val leftEdge = (maxWidth - (colW * 2 + gap * 2 + boardW)) / 2
        // Pause sits above the Hold column's top-left corner when there is room there, else under the stats.
        val availH = maxHeight
        val pauseAbove = top >= 60.dp

        Row(Modifier.fillMaxSize().padding(bottom = navBottom), horizontalArrangement = Arrangement.Center) {
            Column(
                Modifier.width(colW).fillMaxHeight().padding(top = top),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HoldTile(hud.hold, hud.holdUsed, router::onGestureHold, Modifier.size(SideTileWidth, SideTileHeight * scale), alignEnd = true)
                StatStack("Score", Numbers.format(hud.score), horizontalAlignment = Alignment.End)
                StatStack("Level", hud.level.toString(), horizontalAlignment = Alignment.End, announce = true, highlight = true)
                StatStack("Lines", Numbers.format(hud.lines), horizontalAlignment = Alignment.End)
                if (!pauseAbove) PauseButton(vm::pause, Modifier.align(Alignment.End))
            }

            Box(Modifier.fillMaxHeight().width(boardW + gap * 2), contentAlignment = Alignment.Center) {
                BoardView(view = { vm.view }, fx = vm.fx, cell = cell)
            }

            Column(
                Modifier.width(colW).fillMaxHeight().padding(top = top),
                horizontalAlignment = Alignment.Start,
            ) {
                val count = settings.nextCount.coerceAtLeast(1)
                val nextHeight = if (count <= 1) SideTileHeight else 40.dp + (if (count <= 2) 34.dp else 30.dp) * count
                // Never taller than the room under the board's top edge, leaving the label slot and the first-game hint.
                val nextRoom = (availH - navBottom - top - landscapeBelowNext(scale)).coerceAtLeast(SideTileHeight)
                NextTile(hud.next, count, Modifier.size(SideTileWidth, minOf(nextHeight * scale, nextRoom)), landscape = true)
                Box(Modifier.padding(top = 8.dp).height(36.dp), contentAlignment = Alignment.CenterStart) {
                    ClearLabelChip(vm.label)
                }
                // Lives in the side column, so showing or hiding it never moves the board.
                FirstGameHint(vm.hintsVisible, landscape = true, modifier = Modifier.padding(top = 4.dp).widthIn(max = 124.dp))
            }
        }

        if (pauseAbove) {
            PauseButton(vm::pause, Modifier.align(Alignment.TopStart).offset(x = leftEdge + colW - SideTileWidth, y = top - 56.dp))
        }
    }
}

/** Room kept under the landscape Next tile: label slot (8 + 36 dp) plus the first-game hint (up to 4 lines, scaled with the HUD text). */
private fun landscapeBelowNext(scale: Float) = 52.dp + 80.dp * scale
