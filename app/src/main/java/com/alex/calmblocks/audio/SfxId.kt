package com.alex.calmblocks.audio

/**
 * One entry per sound-effect asset id (PLAN.md Section 9).
 * Gameplay ids live in `assets/audio/sfx/<soft|retro>/`, UI ids in `assets/audio/sfx/ui/` (shared by both packs).
 * [variants] > 1 means files `<file>_v1.ogg` … `<file>_vN.ogg`, one picked at random per play.
 * [priority] is the SoundPool stream priority: clears > drop/lock > rotate > move.
 */
enum class SfxId(val file: String, val variants: Int = 1, val ui: Boolean = false, val priority: Int = 1) {
    MOVE("move", variants = 3, priority = 0),
    ROTATE("rotate", variants = 2, priority = 1),
    ROTATE_KICK("rotate_kick", priority = 1),
    HARD_DROP("hard_drop", priority = 2),
    LOCK("lock", priority = 2),
    HOLD("hold", priority = 1),
    HOLD_DENIED("hold_denied", priority = 1),
    CLEAR_1("clear_1", priority = 3),
    CLEAR_2("clear_2", priority = 3),
    CLEAR_3("clear_3", priority = 3),
    CLEAR_4("clear_4", priority = 3),
    TWIST("twist", priority = 3),
    B2B("b2b", priority = 3),
    PERFECT_CLEAR("perfect_clear", priority = 4),
    LEVEL_UP("level_up", priority = 3),
    GAME_OVER("game_over", priority = 4),
    NEW_BEST("new_best", priority = 4),
    UI_MOVE("ui_move", ui = true, priority = 1),
    UI_SELECT("ui_select", ui = true, priority = 1),
    UI_BACK("ui_back", ui = true, priority = 1),
    UI_TOGGLE("ui_toggle", ui = true, priority = 1);

    /** Asset file names (without directory) for every variant of this id. */
    fun fileNames(): List<String> =
        if (variants == 1) listOf("$file.ogg") else (1..variants).map { "${file}_v$it.ogg" }
}
