package com.alex.calmblocks.ui.game

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowMetricsCalculator
import kotlinx.coroutines.flow.emptyFlow

/** Height / width from which the portrait layout is used (PLAN §8). */
private const val PORTRAIT_MIN_ASPECT = 1.4f

internal tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** The window's size and its system-bar / cutout insets, in px. */
private class WindowGeometry(val width: Int, val height: Int, val insets: Insets)

private fun Context.windowGeometry(): WindowGeometry {
    val metrics = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(activity() ?: this)
    val root = activity()?.window?.decorView?.let { ViewCompat.getRootWindowInsets(it) }
    val insets = root?.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()) ?: Insets.NONE
    return WindowGeometry(metrics.bounds.width(), metrics.bounds.height(), insets)
}

private fun portraitRule(width: Float, height: Float): Boolean = width > 0f && height / width >= PORTRAIT_MIN_ASPECT

/**
 * True when the side layout applies: the usable window (bounds minus system bars and cutouts) is not tall enough for
 * the portrait layout (height / width < 1.4, PLAN §8), so 4:3, 1:1 and landscape windows all get it.
 */
@Composable
fun rememberSideLayout(): Boolean {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) {
        val g = context.windowGeometry()
        val w = g.width - g.insets.left - g.insets.right
        val h = g.height - g.insets.top - g.insets.bottom
        !portraitRule(w.toFloat(), h.toFloat())
    }
}

/**
 * Where the game may draw: the whole window, or - when a fold or hinge separates the display - the larger side of it,
 * so the board is never split. [side] is the layout choice for that region; the paddings are the part of the window
 * to leave out (all zero on a plain window).
 */
@Immutable
data class GameRegion(val side: Boolean, val start: Dp, val top: Dp, val end: Dp, val bottom: Dp)

@Composable
fun rememberGameRegion(): GameRegion {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val activity = context.activity()
    val layoutFlow = remember(activity) {
        if (activity != null) WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity) else emptyFlow()
    }
    val layoutInfo by layoutFlow.collectAsState(null)
    return remember(context, configuration, density, layoutInfo) {
        val g = context.windowGeometry()
        val fold = layoutInfo?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull { it.isSeparating }
        var padStart = 0
        var padTop = 0
        var padEnd = 0
        var padBottom = 0
        if (fold != null) {
            val b = fold.bounds
            if (fold.orientation == FoldingFeature.Orientation.VERTICAL) {
                if (b.left >= g.width - b.right) padEnd = g.width - b.left else padStart = b.right
            } else {
                if (b.top >= g.height - b.bottom) padBottom = g.height - b.top else padTop = b.bottom
            }
        }
        // Insets only count on the sides the region still touches the window edge.
        val w = g.width - padStart - padEnd - (if (padStart == 0) g.insets.left else 0) - (if (padEnd == 0) g.insets.right else 0)
        val h = g.height - padTop - padBottom - (if (padTop == 0) g.insets.top else 0) - (if (padBottom == 0) g.insets.bottom else 0)
        with(density) {
            GameRegion(!portraitRule(w.toFloat(), h.toFloat()), padStart.toDp(), padTop.toDp(), padEnd.toDp(), padBottom.toDp())
        }
    }
}

/** Hides the system bars (swipe from the edge shows them briefly) while [hidden]; they come back when it ends or the screen is left. */
@Composable
fun ImmersiveWhile(hidden: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, hidden) {
        val window = view.context.activity()?.window
        if (window == null || !hidden) {
            onDispose { }
        } else {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
        }
    }
}
