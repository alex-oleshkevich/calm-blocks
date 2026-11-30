package com.alex.calmblocks.data

import kotlinx.serialization.Serializable

/**
 * Every user setting, exactly the Settings table in PLAN.md Section 8.
 * Stored as one JSON document by SettingsStore; unknown or missing keys fall back to these defaults.
 */
@Serializable
data class Settings(
    // Graphics
    val skin: SkinId = SkinId.SLATE,
    val appearance: Appearance = Appearance.SYSTEM,
    val gridLines: Boolean = false,
    // Effects
    val animations: Animations = Animations.STANDARD,
    val hardDropTrail: Boolean = true,
    val clearLabels: Boolean = true,
    val dangerWarning: Boolean = true,
    /** A soft double-tick vibration every 2 s while the stack is near the top. */
    val dangerHeartbeat: Boolean = false,
    val vibration: Vibration = Vibration.NORMAL,
    /** Vibrate on line clear, stronger with more lines. */
    val clearVibration: Boolean = true,
    /** Combo / back-to-back streaks vibrate stronger. */
    val streakBoost: Boolean = true,
    val controllerRumble: Boolean = true,
    // Sound
    /** Background music on/off; off by default. */
    val music: Boolean = false,
    val musicVolume: Float = 0.7f,
    val sfxVolume: Float = 0.85f,
    val soundStyle: SoundStyle = SoundStyle.AUTO,
    val keepMyMusic: Boolean = true,
    // Gameplay
    val ghostPiece: Boolean = true,
    val nextCount: Int = 1,
    val startLevel: Int = 1,
    val endlessMarathon: Boolean = false,
    // Controls
    /** Horizontal drag distance per cell, in dp (Low 32 / Medium 24 / High 16). */
    val swipeStepDp: Int = 24,
    val okButton: OkButton = OkButton.BOTTOM,
    val hardDropOnDpadUp: Boolean = true,
    /** Fine-tune movement; copied into RunConfig when a run starts (applies from the next game). */
    val autoRepeatDelayTicks: Int = 10,
    val autoRepeatRateTicks: Int = 2,
    val softDropFactor: Int = 20,
    /**
     * Remaps keyed by InputDevice.descriptor for controllers, or [KEYBOARD_PROFILE] for every keyboard. Each profile has a
     * portrait map and an optional separate landscape map.
     */
    val controllerProfiles: Map<String, ControllerProfile> = emptyMap(),
)

/** Matte Slate (default, borderless), Neon Minimal, Pocket LCD, Aurora Glass, Mono (one piece colour), High Contrast. Tokens: design/COLOR_RESEARCH.md. */
@Serializable
enum class SkinId { SLATE, NEON, LCD, AURORA, MONO, HIGH_CONTRAST }

@Serializable
enum class Appearance { SYSTEM, LIGHT, DARK }

@Serializable
enum class Animations { STANDARD, REDUCED }

@Serializable
enum class Vibration { OFF, LIGHT, NORMAL }

/** AUTO follows the skin: Pocket LCD → RETRO; every other skin → SOFT. */
@Serializable
enum class SoundStyle { AUTO, SOFT, RETRO }

/** Which face button confirms in menus: BOTTOM (Xbox style, South) or RIGHT (Nintendo style, East). */
@Serializable
enum class OkButton { BOTTOM, RIGHT }

/** Gameplay actions a controller button can be remapped to. */
@Serializable
enum class PadAction { MOVE_LEFT, MOVE_RIGHT, SOFT_DROP, HARD_DROP, ROTATE_CW, ROTATE_CCW, HOLD, PAUSE, RESTART }

/** Android keyCode → action overrides for one controller or the keyboard; absent keys use the default table. */
@Serializable
data class ControllerProfile(
    val okButton: OkButton? = null,
    /** Portrait map (also used in landscape while [remapLandscape] is null). */
    val remap: Map<Int, PadAction> = emptyMap(),
    /** Landscape map; null = landscape uses the portrait map. */
    val remapLandscape: Map<Int, PadAction>? = null,
)

/** controllerProfiles key used for every keyboard (keyboard remaps are shared by all keyboards). */
const val KEYBOARD_PROFILE = "keyboard"
