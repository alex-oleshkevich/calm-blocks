package com.alex.calmblocks

import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.alex.calmblocks.input.InputKind
import com.alex.calmblocks.input.MenuKey
import com.alex.calmblocks.input.RouterEvent
import com.alex.calmblocks.ui.AppRoot
import com.alex.calmblocks.ui.theme.CalmBlocksTheme
import com.alex.calmblocks.ui.theme.LocalAppGraph
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val graph get() = application.graph

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updateOrientation()

        // Hold the splash until the skin, saved run and profile are known, so Home appears final on its first
        // frame; a slow disk never holds it past SPLASH_MAX_MS.
        val splashDeadline = SystemClock.uptimeMillis() + SPLASH_MAX_MS
        splash.setKeepOnScreenCondition {
            SystemClock.uptimeMillis() < splashDeadline &&
                (!graph.settingsStore.ready.value || !graph.savedRunStore.ready.value || !graph.profileStore.ready.value)
        }

        graph.controllers.onDisconnected = { graph.router.onControllerDisconnected() }

        lifecycleScope.launch {
            combine(graph.settingsStore.settings, graph.settingsStore.ready) { s, ready -> s.takeIf { ready } }
                .filterNotNull()
                .collect {
                    graph.audio.applySettings(it)
                    graph.router.settings = it
                }
        }
        lifecycleScope.launch {
            graph.router.events.collect { e ->
                if (e is RouterEvent.MenuKeyPressed) onMenuKey(e.key)
            }
        }

        setContent {
            val settings by graph.settingsStore.settings.collectAsStateWithLifecycle()
            CompositionLocalProvider(LocalAppGraph provides graph) {
                CalmBlocksTheme(settings) { AppRoot() }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        graph.audio.onStart()
        graph.controllers.start()
    }

    override fun onStop() {
        graph.controllers.stop()
        graph.audio.onStop()
        super.onStop()
    }

    private fun onMenuKey(key: MenuKey) {
        when (key) {
            MenuKey.CONFIRM -> {
                // Click the focused element: Compose treats D-pad centre as activation.
                val now = SystemClock.uptimeMillis()
                super.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 0))
                super.dispatchKeyEvent(KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER, 0))
            }
            MenuKey.BACK -> onBackPressedDispatcher.onBackPressed()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateOrientation()
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        updateOrientation()
    }

    /** Window size, not display rotation: right in multi-window too. */
    private fun updateOrientation() {
        val c = resources.configuration
        graph.router.landscape = c.screenWidthDp > c.screenHeightDp
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        graph.audio.onUserInteraction()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) graph.router.clearHeld()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        graph.router.onKeyEvent(event) || super.dispatchKeyEvent(event)

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean =
        graph.router.onMotionEvent(ev) || super.dispatchGenericMotionEvent(ev)

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) graph.router.noteInput(InputKind.TOUCH)
        return super.dispatchTouchEvent(ev)
    }
}

private const val SPLASH_MAX_MS = 1500L
