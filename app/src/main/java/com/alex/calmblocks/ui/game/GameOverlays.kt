package com.alex.calmblocks.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.focusProperties
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alex.calmblocks.core.mode.Marathon
import com.alex.calmblocks.data.Animations
import com.alex.calmblocks.input.InputKind
import com.alex.calmblocks.loop.GameResult
import com.alex.calmblocks.loop.Hud
import com.alex.calmblocks.ui.components.StatSlot
import com.alex.calmblocks.ui.components.frame
import com.alex.calmblocks.ui.components.radius
import com.alex.calmblocks.ui.components.PrimaryButton
import com.alex.calmblocks.ui.components.QuietTextButton
import com.alex.calmblocks.ui.components.TonalButton
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalInputKind
import com.alex.calmblocks.ui.theme.LocalSettings
import com.alex.calmblocks.ui.theme.LocalSkin

/**
 * 55 % scrim with one centred tonal sheet; swallows every touch so nothing reaches the game underneath. The controller
 * legend sits under the sheet. With a controller or keyboard the sheet's first button takes focus when the sheet opens
 * and whenever a navigation / confirm key arrives while nothing in the sheet is focused (e.g. after touch use).
 */
@Composable
private fun OverlayFrame(
    visible: Boolean,
    land: Boolean,
    modifier: Modifier = Modifier,
    instant: Boolean = false,
    guardMs: Long = 0L,
    title: String,
    focusKey: Any? = null,
    onStart: (() -> Unit)? = null,
    sheet: @Composable (FocusRequester) -> Unit,
) {
    val t = LocalSkin.current
    val reduced = LocalSettings.current.animations == Animations.REDUCED
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reduced || instant) EnterTransition.None else fadeIn(tween(150)),
        exit = if (reduced) ExitTransition.None else fadeOut(tween(120)),
    ) {
        val first = remember { FocusRequester() }
        // Confirm keys whose key-down arrived on this sheet (after the guard): only those may activate on key-up.
        val armed = remember { mutableSetOf<Key>() }
        var sheetFocused by remember { mutableStateOf(false) }
        // Input guard: a player mashing keys or taps must not hit a button the instant the sheet appears.
        var blocked by remember { mutableStateOf(guardMs > 0) }
        LaunchedEffect(Unit) {
            if (guardMs > 0) {
                delay(guardMs)
                blocked = false
            }
        }
        val focusManager = LocalFocusManager.current
        // The primary button holds real focus from the moment the sheet opens (the ring only shows for key / pad input),
        // so the first D-pad Down already moves on to the next button.
        val input = LocalInputKind.current
        LaunchedEffect(input, focusKey, blocked) {
            if (input != InputKind.TOUCH) {
                // Wait for the content to be attached (past the enter transition's first frames); retry until it holds focus.
                repeat(8) {
                    if (sheetFocused) return@LaunchedEffect
                    withFrameNanos { }
                    withFrameNanos { }
                    runCatching { first.requestFocus() }
                }
            }
        }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(t.scrim)
                .pointerInput(Unit) { detectTapGestures { } }
                .onPreviewKeyEvent {
                    val e = it.nativeKeyEvent
                    if (blocked && it.key != Key.Back) return@onPreviewKeyEvent true
                    if (it.key in ConfirmKeys) {
                        // A press carried over from gameplay (held or auto-repeating) never activates anything.
                        if (it.type == KeyEventType.KeyDown && e.repeatCount == 0) armed.add(it.key)
                        else if (it.type == KeyEventType.KeyUp && !armed.remove(it.key)) return@onPreviewKeyEvent true
                        else if (it.type == KeyEventType.KeyDown && it.key !in armed) return@onPreviewKeyEvent true
                    }
                    if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when {
                        // Start resumes (a held Start auto-repeats; only the first press counts).
                        onStart != null && it.key == Key.ButtonStart && e.repeatCount == 0 -> {
                            onStart()
                            true
                        }
                        !sheetFocused && it.key in FocusKeys -> {
                            runCatching { first.requestFocus() }
                            // Confirm keys only focus; Down / Tab focus the first button and move on to the next one.
                            if (it.key == Key.DirectionDown || it.key == Key.Tab) focusManager.moveFocus(FocusDirection.Down)
                            true
                        }
                        else -> false
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = if (land) 440.dp else 300.dp)
                        .fillMaxWidth()
                        .onFocusChanged { sheetFocused = it.hasFocus }
                        .semantics { paneTitle = title; isTraversalGroup = true },
                ) {
                    // While the input guard runs, the buttons are hidden from accessibility too: no click-through.
                    Box(if (blocked) Modifier.clearAndSetSemantics { } else Modifier) { sheet(first) }
                }
            }
            if (blocked) {
                Box(
                    Modifier.matchParentSize().pointerInput(Unit) {
                        awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { c -> c.consume() } }
                    },
                )
            }
        }
    }
}

private val ConfirmKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.ButtonA, Key.Spacebar)

private val FocusKeys = setOf(
    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight, Key.DirectionCenter,
    Key.Enter, Key.NumPadEnter, Key.Tab, Key.ButtonA, Key.Spacebar,
)

@Composable
private fun Sheet(land: Boolean, content: @Composable () -> Unit) {
    val t = LocalSkin.current
    val shape = RoundedCornerShape(t.radius(20.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(t.bg)
            .background(t.sheet)
            .frame(t, 20.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (land) 20.dp else 24.dp, vertical = if (land) 16.dp else 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (land) 8.dp else 12.dp),
    ) { content() }
}

@Composable
private fun SheetTitle(text: String, description: String? = null) {
    val t = LocalSkin.current
    Text(
        text,
        style = CalmText.Dialog.copy(fontWeight = FontWeight.ExtraBold),
        color = t.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics {
            heading()
            if (description != null) contentDescription = description
        },
    )
}

@Composable
private fun SheetSubtitle(text: String) {
    val t = LocalSkin.current
    Text(text, style = CalmText.Value.copy(fontSize = 13.sp), color = t.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 4.dp))
}

/**
 * Pause: Resume (primary), Settings, Restart, Save & exit. Portrait is one column in that order; landscape puts
 * Settings and Restart side by side. A failed save swaps the buttons for Try again / Exit without saving.
 * Restart has no confirmation dialog; it sits away from Resume instead.
 */
@Composable
fun PauseOverlay(
    visible: Boolean,
    land: Boolean,
    hud: Hud,
    saveFailed: Boolean,
    saving: Boolean,
    onResume: () -> Unit,
    onSettings: () -> Unit,
    onRestart: () -> Unit,
    onSaveAndExit: () -> Unit,
    onExitWithoutSaving: () -> Unit,
    modifier: Modifier = Modifier,
    instant: Boolean = false,
) {
    OverlayFrame(
        visible = visible,
        land = land,
        modifier = modifier,
        onStart = if (saveFailed || saving) null else onResume,
        instant = instant,
        guardMs = 350L,
        title = "Paused",
        focusKey = saveFailed to saving,
    ) { first ->
        Sheet(land) {
            if (saveFailed) {
                SheetTitle("Couldn't save")
                SheetSubtitle("Your run wasn't saved.")
                PrimaryButton("Try again", onSaveAndExit, Modifier.fillMaxWidth().focusRequester(first), enabled = !saving)
                TonalButton("Exit without saving", onExitWithoutSaving, Modifier.fillMaxWidth(), enabled = !saving)
            } else {
                SheetTitle("Paused")
                SheetSubtitle("Level ${hud.level} \u00B7 ${Numbers.format(hud.score)} ${if (hud.score == 1L) "point" else "points"}")
                // Explicit D-pad order: Resume, Settings, Restart, Save & exit (landscape: Settings | Restart side by side).
                val settingsF = remember { FocusRequester() }
                val restartF = remember { FocusRequester() }
                val saveF = remember { FocusRequester() }
                PrimaryButton(
                    "Resume", onResume,
                    Modifier.fillMaxWidth().focusProperties { down = settingsF; next = settingsF }.focusRequester(first),
                    enabled = !saving,
                )
                if (land) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TonalButton(
                            "Settings", onSettings,
                            Modifier.weight(1f).focusProperties { up = first; right = restartF; down = restartF; next = restartF }.focusRequester(settingsF),
                            enabled = !saving,
                        )
                        TonalButton(
                            "Restart", onRestart,
                            Modifier.weight(1f).focusProperties { up = first; left = settingsF; down = saveF; next = saveF }.focusRequester(restartF),
                            enabled = !saving,
                        )
                    }
                } else {
                    TonalButton(
                        "Settings", onSettings,
                        Modifier.fillMaxWidth().focusProperties { up = first; down = restartF; next = restartF }.focusRequester(settingsF),
                        enabled = !saving,
                    )
                    TonalButton(
                        "Restart", onRestart,
                        Modifier.fillMaxWidth().focusProperties { up = settingsF; down = saveF; next = saveF }.focusRequester(restartF),
                        enabled = !saving,
                    )
                }
                QuietTextButton(
                    "Save & exit", onSaveAndExit,
                    Modifier.fillMaxWidth().focusProperties { up = restartF }.focusRequester(saveF),
                    enabled = !saving,
                )
            }
        }
    }
}

/** Game over / goal reached: result card with score, best, stats, Play again (primary) and Home. */
@Composable
fun GameOverOverlay(
    land: Boolean,
    result: GameResult?,
    onPlayAgain: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalSkin.current
    // Keep the last card while the overlay fades out; show it one frame late so it fades in.
    var last by remember { mutableStateOf<GameResult?>(null) }
    if (result != null) last = result
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(result != null) { visible = result != null }
    val r = last ?: return
    OverlayFrame(
        visible = visible,
        land = land,
        modifier = modifier,
        guardMs = 600L,
        title = if (r.goalReached) "${Marathon.GOAL_LINES} lines" else "Game over",
    ) { first ->
        Sheet(land) {
            val title = if (r.goalReached) "${Marathon.GOAL_LINES} lines" else "Game over"
            SheetTitle(
                title,
                description = "$title. Score ${Numbers.format(r.score)}${if (r.newBest) ", new best" else ""}",
            )
            if (r.newBest) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(t.accent.copy(alpha = 0.18f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) { Text("New best", style = CalmText.Label.copy(fontWeight = FontWeight.SemiBold), color = t.accentInk) }
            }
            Text(Numbers.format(r.score), style = CalmText.BigNumber.copy(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold), color = t.textPrimary, maxLines = 1)
            if (r.newBest) {
                if (r.previousBest > 0) SheetSubtitle("Previous best ${Numbers.format(r.previousBest)}")
            } else {
                SheetSubtitle("Best ${Numbers.format(r.previousBest)}")
            }
            // At large font scales the three slots stack, one per row, so no word ever breaks.
            if (LocalDensity.current.fontScale > 1.3f) {
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatSlot("Lines", Numbers.format(r.lines), Modifier.fillMaxWidth())
                    StatSlot("Level", r.level.toString(), Modifier.fillMaxWidth())
                    StatSlot("Time", formatTime(r.seconds), Modifier.fillMaxWidth())
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatSlot("Lines", Numbers.format(r.lines), Modifier.weight(1f))
                    StatSlot("Level", r.level.toString(), Modifier.weight(1f))
                    StatSlot("Time", formatTime(r.seconds), Modifier.weight(1f))
                }
            }
            if (land) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Play again", onPlayAgain, Modifier.weight(1f).focusRequester(first))
                    QuietTextButton("Home", onHome, Modifier.weight(1f))
                }
            } else {
                PrimaryButton("Play again", onPlayAgain, Modifier.fillMaxWidth().focusRequester(first))
                QuietTextButton("Home", onHome, Modifier.fillMaxWidth())
            }
        }
    }
}

/** m:ss, or h:mm:ss from one hour. */
internal fun formatTime(seconds: Long): String {
    val h = seconds / 3600
    val m = seconds % 3600 / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
