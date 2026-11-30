package com.alex.calmblocks.input

/** Gameplay actions every input source resolves to. */
enum class GameAction { LEFT, RIGHT, SOFT_DROP, HARD_DROP, ROTATE_CW, ROTATE_CCW, HOLD, PAUSE, RESTART }

/** The kind of input the player used last; decides touch UI versus button prompts. */
enum class InputKind { TOUCH, CONTROLLER, KEYBOARD }

/** Menu-level keys produced by controllers and keyboards. D-pad / arrows are left to Compose focus handling. */
enum class MenuKey { CONFIRM, BACK }
