package com.alex.calmblocks.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alex.calmblocks.audio.MusicTrack
import com.alex.calmblocks.data.Animations
import com.alex.calmblocks.input.InputRouter
import com.alex.calmblocks.ui.game.GameScreen
import com.alex.calmblocks.ui.home.HomeScreen
import com.alex.calmblocks.ui.settings.AboutScreen
import com.alex.calmblocks.ui.settings.ControllerMappingSettings
import com.alex.calmblocks.ui.settings.ControlsSettings
import com.alex.calmblocks.ui.settings.EffectsSettings
import com.alex.calmblocks.ui.settings.GameplaySettings
import com.alex.calmblocks.ui.settings.GraphicsSettings
import com.alex.calmblocks.ui.settings.HowToPlay
import com.alex.calmblocks.ui.settings.SettingsHome
import com.alex.calmblocks.ui.settings.SoundSettings
import com.alex.calmblocks.ui.theme.LocalAppGraph
import com.alex.calmblocks.ui.theme.LocalInputKind
import com.alex.calmblocks.ui.theme.LocalSettings
import com.alex.calmblocks.ui.theme.skinBackground

/** Navigation routes. Settings screens receive these through `onNavigate`. */
object Routes {
    const val HOME = "home"
    const val GAME = "game?continue={continue}"
    fun game(continueRun: Boolean) = "game?continue=$continueRun"
    const val SETTINGS = "settings"
    const val GRAPHICS = "settings/graphics"
    const val EFFECTS = "settings/effects"
    const val SOUND = "settings/sound"
    const val GAMEPLAY = "settings/gameplay"
    const val CONTROLS = "settings/controls"
    const val CONTROLLER_MAPPING = "settings/controls/mapping"
    const val HOW_TO_PLAY = "how-to-play"
    const val ABOUT = "about"
}

@Composable
fun AppRoot() {
    val graph = LocalAppGraph.current
    val nav = rememberNavController()
    val input by graph.router.lastInput.collectAsStateWithLifecycle()
    val still = LocalSettings.current.animations == Animations.REDUCED
    // Settings opened from the pause sheet keep the game's music (paused / ducked): the game stays on the back stack.
    val stack by nav.currentBackStack.collectAsState()
    val inGame = stack.any { it.destination.route?.startsWith("game") == true }

    // Menus run menu input and menu music; the game screen takes over both while it is up.
    LaunchedEffect(inGame) {
        if (!inGame) {
            graph.router.mode = InputRouter.Mode.MENU
            graph.audio.setMusic(MusicTrack.MENU)
        }
    }

    // Both screens are transparent over the same background: fade out first, then fade in, so nothing overlaps.
    val enter = if (still) EnterTransition.None else fadeIn(tween(160, delayMillis = 80))
    val exit = if (still) ExitTransition.None else fadeOut(tween(80))

    CompositionLocalProvider(LocalInputKind provides input) {
        Box(Modifier.fillMaxSize().skinBackground()) {
            NavHost(
                navController = nav,
                startDestination = Routes.HOME,
                enterTransition = { enter },
                exitTransition = { exit },
                popEnterTransition = { enter },
                popExitTransition = { exit },
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        onPlay = { continueRun -> nav.navigate(Routes.game(continueRun)) },
                        onSettings = { nav.navigate(Routes.SETTINGS) },
                    )
                }
                composable(
                    Routes.GAME,
                    arguments = listOf(navArgument("continue") { type = NavType.BoolType; defaultValue = false }),
                ) { e ->
                    GameScreen(
                        continueRun = e.arguments?.getBoolean("continue") ?: false,
                        onExit = { nav.popBackStack(Routes.HOME, inclusive = false) },
                        onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                    )
                }
                val back: () -> Unit = { nav.popBackStack() }
                val go: (String) -> Unit = { nav.navigate(it) }
                composable(Routes.SETTINGS) { SettingsHome(back, go) }
                composable(Routes.GRAPHICS) { GraphicsSettings(back, go) }
                composable(Routes.EFFECTS) { EffectsSettings(back, go) }
                composable(Routes.SOUND) { SoundSettings(back, go) }
                composable(Routes.GAMEPLAY) { GameplaySettings(back, go) }
                composable(Routes.CONTROLS) { ControlsSettings(back, go) }
                composable(Routes.CONTROLLER_MAPPING) { ControllerMappingSettings(back, go) }
                composable(Routes.HOW_TO_PLAY) { HowToPlay(back, go) }
                composable(Routes.ABOUT) { AboutScreen(back, go) }
            }
        }
    }
}
