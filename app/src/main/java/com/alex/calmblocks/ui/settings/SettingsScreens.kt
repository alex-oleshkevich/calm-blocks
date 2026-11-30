package com.alex.calmblocks.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import com.alex.calmblocks.ui.game.rememberSideLayout
import com.alex.calmblocks.ui.components.SettingsTile
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alex.calmblocks.audio.HapticKind
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.data.Animations
import com.alex.calmblocks.data.Appearance
import com.alex.calmblocks.data.SkinId
import com.alex.calmblocks.data.SoundStyle
import com.alex.calmblocks.data.Vibration
import com.alex.calmblocks.haptics.Haptics
import com.alex.calmblocks.ui.Routes
import com.alex.calmblocks.ui.components.AppearancePreview
import com.alex.calmblocks.ui.components.BoardPreview
import com.alex.calmblocks.ui.components.ChoiceTile
import com.alex.calmblocks.ui.components.ChoiceTiles
import com.alex.calmblocks.ui.components.FocusStyle
import com.alex.calmblocks.ui.components.Icon24
import com.alex.calmblocks.ui.components.IconTile
import com.alex.calmblocks.ui.components.ListRow
import com.alex.calmblocks.ui.components.MenuGroup
import com.alex.calmblocks.ui.components.ScreenScaffold
import com.alex.calmblocks.ui.components.SegmentedRow
import com.alex.calmblocks.ui.components.SkinPreview
import com.alex.calmblocks.ui.components.StepperRow
import com.alex.calmblocks.ui.components.SwitchRow
import com.alex.calmblocks.ui.components.UiIcon
import com.alex.calmblocks.ui.components.calmFocus
import com.alex.calmblocks.ui.components.radius
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalAppGraph
import com.alex.calmblocks.ui.theme.LocalSettings
import com.alex.calmblocks.ui.theme.LocalSkin
import com.alex.calmblocks.ui.theme.PieceMini
import kotlin.math.roundToInt

private class HomeTile(val title: String, val subtitle: String, val piece: PieceKind, val route: String)

private val HomeTiles = listOf(
    HomeTile("Graphics", "Skin, light & dark", PieceKind.O, Routes.GRAPHICS),
    HomeTile("Effects", "Motion, vibration", PieceKind.T, Routes.EFFECTS),
    HomeTile("Sound", "Music, effects", PieceKind.I, Routes.SOUND),
    HomeTile("Gameplay", "Ghost, next pieces", PieceKind.L, Routes.GAMEPLAY),
    HomeTile("Controls", "Swipe, controller", PieceKind.S, Routes.CONTROLS),
    HomeTile("How to play", "Quick guide", PieceKind.J, Routes.HOW_TO_PLAY),
    HomeTile("About", "Version, privacy", PieceKind.Z, Routes.ABOUT),
)

/** Every page takes `onBack` (up one level) and `onNavigate(route)` (see [Routes]). Home is a tile grid: 2 columns portrait, 3 in the side layout. */
@Composable
fun SettingsHome(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val columns = if (rememberSideLayout()) 3 else 2
    ScreenScaffold("Settings", onBack) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HomeTiles.chunked(columns).forEach { rowTiles ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rowTiles.forEach { tile ->
                        SettingsTile(
                            tile.title, tile.subtitle, tile.piece, { onNavigate(tile.route) },
                            Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                    repeat(columns - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

// ---- Graphics ---------------------------------------------------------------------------------------------

@Composable
fun GraphicsSettings(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val s = LocalSettings.current
    val t = LocalSkin.current
    val up = rememberSettingsUpdater()
    ScreenScaffold("Graphics", onBack) {
        MenuGroup("Skin") {
            ChoiceTiles(
                tiles = SkinId.entries.map { id -> ChoiceTile(id.label(), art = { SkinPreview(id, t.isDark) }) },
                selectedIndex = s.skin.ordinal,
                onSelect = { i -> up { it.copy(skin = SkinId.entries[i]) } },
                columns = 3,
                artHeight = 100.dp,
            )
        }
        MenuGroup("Appearance") {
            val modes = listOf(Appearance.SYSTEM to "System", Appearance.LIGHT to "Light", Appearance.DARK to "Dark")
            ChoiceTiles(
                tiles = modes.map { (m, label) -> ChoiceTile(label, art = { AppearancePreview(s.skin, m) }) },
                selectedIndex = s.appearance.ordinal,
                onSelect = { i -> up { it.copy(appearance = modes[i].first) } },
                artHeight = 70.dp,
            )
        }
        MenuGroup {
            SwitchRow("Grid lines", s.gridLines, { v -> up { it.copy(gridLines = v) } })
        }
    }
}

// ---- Effects ----------------------------------------------------------------------------------------------

@Composable
fun EffectsSettings(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val graph = LocalAppGraph.current
    val s = LocalSettings.current
    val up = rememberSettingsUpdater()
    val pad by graph.controllers.connected.collectAsStateWithLifecycle()
    val rumbleSupported = remember(pad) { pad?.let { Haptics.padSupportsRumble(it.deviceId) } == true }
    ScreenScaffold("Effects", onBack) {
        MenuGroup("Animations") {
            SegmentedRow(
                options = listOf("Standard", "Reduced"),
                selectedIndex = s.animations.ordinal,
                onSelect = { i -> up { it.copy(animations = Animations.entries[i]) } },
                subtitle = "Reduced turns off trails and fades.",
            )
        }
        MenuGroup {
            SwitchRow("Hard-drop trail", s.hardDropTrail, { v -> up { it.copy(hardDropTrail = v) } })
            SwitchRow(
                "Line clear labels", s.clearLabels, { v -> up { it.copy(clearLabels = v) } },
                subtitle = "Quad, Twist, All clear", divider = true,
            )
            SwitchRow(
                "Danger warning", s.dangerWarning, { v -> up { it.copy(dangerWarning = v) } },
                subtitle = "Soft edge tint and a gentle buzz when the stack gets high", divider = true,
            )
        }
        MenuGroup("Vibration") {
            SegmentedRow(
                options = listOf("Off", "Light", "Normal"),
                selectedIndex = s.vibration.ordinal,
                onSelect = { i ->
                    val v = Vibration.entries[i]
                    up { it.copy(vibration = v) }
                    graph.haptics.play(HapticKind.CLEAR_2, v)
                },
                subtitle = "A short buzz when a piece lands or a line clears.",
            )
            if (s.vibration != Vibration.OFF) {
                SwitchRow(
                    "Vibrate on line clear", s.clearVibration,
                    { v ->
                        up { it.copy(clearVibration = v) }
                        if (v) graph.haptics.previewClear(2, false, s.copy(clearVibration = true))
                    },
                    subtitle = "Stronger for more lines", divider = true,
                )
                if (s.clearVibration) {
                    SwitchRow(
                        "Streaks vibrate stronger", s.streakBoost,
                        { v ->
                            up { it.copy(streakBoost = v) }
                            if (v) graph.haptics.previewClear(2, true, s.copy(streakBoost = true))
                        },
                        subtitle = "Combos and back-to-back clears", divider = true,
                    )
                }
            }
            if (s.vibration != Vibration.OFF) {
                SwitchRow(
                    "Danger heartbeat", s.dangerHeartbeat,
                    { v ->
                        up { it.copy(dangerHeartbeat = v) }
                        if (v) graph.haptics.previewHeartbeat(s.copy(dangerHeartbeat = true))
                    },
                    subtitle = "A soft double tick while the stack is near the top", divider = true,
                )
            }
            if (rumbleSupported) {
                SwitchRow(
                    "Controller rumble", s.controllerRumble,
                    { v ->
                        up { it.copy(controllerRumble = v) }
                        if (v) pad?.let { graph.haptics.rumble(it.deviceId, HapticKind.QUAD) }
                    },
                    subtitle = "Only for the big moments", divider = s.vibration != Vibration.OFF,
                )
            }
        }
    }
}

// ---- Sound ------------------------------------------------------------------------------------------------

@Composable
fun SoundSettings(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val graph = LocalAppGraph.current
    val s = LocalSettings.current
    val t = LocalSkin.current
    val up = rememberSettingsUpdater()
    LaunchedEffect(Unit) { graph.audio.preparePreview() }
    val styles = listOf(
        Triple(SoundStyle.AUTO, "Auto", UiIcon.PALETTE),
        Triple(SoundStyle.SOFT, "Soft", UiIcon.SPARKLE),
        Triple(SoundStyle.RETRO, "Retro", UiIcon.BUTTONS),
    )
    val styleNote = mapOf(SoundStyle.AUTO to "Follows skin", SoundStyle.SOFT to "Mellow", SoundStyle.RETRO to "Chiptune")
    ScreenScaffold("Sound", onBack) {
        MenuGroup {
            SwitchRow(
                "Music", s.music, { v -> up { it.copy(music = v) } },
                subtitle = if (s.music) null else "Off by default",
                leading = { Icon24(UiIcon.MUSIC, size = 18.dp, tint = t.textSecondary) },
            )
            if (s.music) {
                SettingSlider(
                    "Music volume", s.musicVolume, { v -> up { it.copy(musicVolume = v) } },
                    valueText = { "${(it * 100).roundToInt()}%" }, icon = UiIcon.MUSIC, divider = true,
                )
            }
            SettingSlider(
                "Sound effects", s.sfxVolume, { v -> up { it.copy(sfxVolume = v) } },
                valueText = { "${(it * 100).roundToInt()}%" }, icon = UiIcon.SOUND, divider = true,
            )
        }
        MenuGroup("Sound style") {
            ChoiceTiles(
                tiles = styles.map { (style, label, icon) ->
                    ChoiceTile(
                        label = label,
                        sublabel = styleNote[style],
                        art = { Icon24(icon, size = 36.dp, tint = LocalSkin.current.textSecondary, strokeWidth = 1.6f) },
                        action = { ListenAction(label) { graph.audio.preview(style) } },
                    )
                },
                selectedIndex = s.soundStyle.ordinal,
                onSelect = { i -> up { it.copy(soundStyle = styles[i].first) } },
                artHeight = 40.dp,
            )
        }
        if (s.music) {
            MenuGroup {
                SwitchRow(
                    "Keep my music playing", s.keepMyMusic, { v -> up { it.copy(keepMyMusic = v) } },
                    subtitle = "Game music stays quiet if another app is playing",
                )
            }
        }
    }
}

/** Quiet "Listen" text action inside a sound-style tile (48 dp target, own focus stop). */
@Composable
private fun ListenAction(name: String, onClick: () -> Unit) {
    val t = LocalSkin.current
    Box(
        Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 72.dp)
            .calmFocus(CircleShape, FocusStyle.INSET)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = "Listen to $name sounds", onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("Listen", style = CalmText.Segment, color = t.accentInk)
    }
}

// ---- Gameplay ---------------------------------------------------------------------------------------------

private val PreviewHold = PieceKind.Z
private val PreviewNext = listOf(PieceKind.L, PieceKind.S, PieceKind.O, PieceKind.I, PieceKind.J)

@Composable
fun GameplaySettings(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val s = LocalSettings.current
    val t = LocalSkin.current
    val up = rememberSettingsUpdater()
    ScreenScaffold("Gameplay", onBack) {
        val border = when {
            t.isLcd -> t.lcdTones?.getOrNull(2) ?: t.textSecondary
            s.skin == SkinId.HIGH_CONTRAST -> t.textPrimary
            else -> t.accent.copy(alpha = 0.32f)
        }
        val side = rememberSideLayout()
        val cell = if (side) 7.dp else 12.dp
        val mini = if (side) 5.dp else if (s.nextCount >= 5) 4.5.dp else 5.5.dp
        val boardW = cell * 10 + 12.dp
        val board: @Composable () -> Unit = {
            Box(Modifier.border(1.25.dp, border, RoundedCornerShape(t.radius(14.dp))).padding(6.dp)) {
                BoardPreview(t, cell, ghost = s.ghostPiece, fill = false)
            }
        }
        val hold: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Hold", style = CalmText.Label, color = t.textSecondary)
                PieceMini(PreviewHold, mini)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
                .semantics(mergeDescendants = true) { contentDescription = "Preview of your gameplay settings" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (side) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Top) {
                    board()
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        hold()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Next", style = CalmText.Label, color = t.textSecondary)
                            PreviewNext.take(s.nextCount).forEach { PieceMini(it, mini) }
                        }
                    }
                }
            } else {
                // Same arrangement as the game screen: Hold left, Next right, above the board.
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.width(boardW), verticalAlignment = Alignment.Top) {
                        hold()
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Next", style = CalmText.Label, color = t.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                PreviewNext.take(s.nextCount).forEach { PieceMini(it, mini) }
                            }
                        }
                    }
                    board()
                }
            }
        }
        MenuGroup {
            SwitchRow(
                "Ghost piece", s.ghostPiece, { v -> up { it.copy(ghostPiece = v) } },
                subtitle = "Shows where the piece will land",
            )
            StepperRow(
                "Next pieces", s.nextCount, { v -> up { it.copy(nextCount = v) } }, 1..5,
                subtitle = "Upcoming pieces shown", divider = true,
            )
            StepperRow(
                "Starting level", s.startLevel, { v -> up { it.copy(startLevel = v) } }, 1..15,
                subtitle = "Higher starts faster", divider = true,
            )
        }
        MenuGroup("Marathon") {
            SwitchRow(
                "Endless mode", s.endlessMarathon, { v -> up { it.copy(endlessMarathon = v) } },
                subtitle = "Keep playing after 150 lines",
            )
        }
    }
}

// ---- Controls ---------------------------------------------------------------------------------------------

private val SwipeSteps = listOf(32, 24, 16)

@Composable
fun ControlsSettings(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val graph = LocalAppGraph.current
    val s = LocalSettings.current
    val t = LocalSkin.current
    val up = rememberSettingsUpdater()
    val pad by graph.controllers.connected.collectAsStateWithLifecycle()
    var fineTune by rememberSaveable { mutableStateOf(false) }
    val sensitivity = when {
        s.swipeStepDp >= 28 -> 0
        s.swipeStepDp >= 20 -> 1
        else -> 2
    }
    ScreenScaffold("Controls", onBack) {
        MenuGroup("Touch") {
            SegmentedRow(
                options = listOf("Low", "Medium", "High"),
                selectedIndex = sensitivity,
                onSelect = { i -> up { it.copy(swipeStepDp = SwipeSteps[i]) } },
                title = "Swipe sensitivity",
            )
        }
        MenuGroup("Controller") {
            ListRow(
                "Button mapping",
                pad?.let { "${it.name} connected" } ?: "No controller connected",
                { Chevron() },
                { onNavigate(Routes.CONTROLLER_MAPPING) },
                leading = { IconTile(UiIcon.PAD) },
            )
            SwitchRow(
                "Hard drop on D-pad up", s.hardDropOnDpadUp, { v -> up { it.copy(hardDropOnDpadUp = v) } },
                subtitle = "Turn off if you drop pieces by accident", divider = true,
            )
        }
        MenuGroup {
            ListRow(
                "Fine-tune movement",
                "For experienced players",
                { Icon24(if (fineTune) UiIcon.CHEVRON_UP else UiIcon.CHEVRON_DOWN, size = 18.dp) },
                { fineTune = !fineTune },
                modifier = Modifier.semantics {
                    if (fineTune) collapse { fineTune = false; true } else expand { fineTune = true; true }
                },
            )
            if (fineTune) {
                SettingSlider(
                    "Hold before sliding", s.autoRepeatDelayTicks.toFloat(),
                    { v -> up { it.copy(autoRepeatDelayTicks = v.roundToInt()) } },
                    valueText = { "${ticksToMs(it.roundToInt())} ms" },
                    range = 3f..20f, steps = 16,
                    subtitle = "How long to hold before the piece starts sliding", divider = true,
                )
                SettingSlider(
                    "Sliding speed", s.autoRepeatRateTicks.toFloat(),
                    { v -> up { it.copy(autoRepeatRateTicks = v.roundToInt()) } },
                    valueText = { "${ticksToMs(it.roundToInt())} ms" },
                    range = 1f..8f, steps = 6, divider = true,
                )
                SettingSlider(
                    "Soft drop speed", s.softDropFactor.toFloat(),
                    { v -> up { it.copy(softDropFactor = v.roundToInt()) } },
                    valueText = { "${it.roundToInt()}\u00d7" },
                    range = 5f..40f, steps = 6, divider = true,
                )
            }
        }
        if (fineTune) Caption("Applies from the next game.")
    }
}

private fun ticksToMs(ticks: Int): Int = (ticks * 1000f / 60f).roundToInt()
