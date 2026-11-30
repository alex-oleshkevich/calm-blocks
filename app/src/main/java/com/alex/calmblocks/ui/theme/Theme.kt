package com.alex.calmblocks.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.alex.calmblocks.AppGraph
import com.alex.calmblocks.data.Appearance
import com.alex.calmblocks.data.Settings
import com.alex.calmblocks.input.InputKind
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Tokens of the active skin and mode. Colours never come from anywhere else. */
val LocalSkin = staticCompositionLocalOf { skinTokens(com.alex.calmblocks.data.SkinId.SLATE, true) }

/** Live settings (animations, vibration...). Provided by [CalmBlocksTheme]. */
val LocalSettings = staticCompositionLocalOf { Settings() }

/** What the player used last; drives focus indication and controller hints. Provided by AppRoot. */
val LocalInputKind = compositionLocalOf { InputKind.TOUCH }

/** App-wide singletons. Provided by MainActivity. */
val LocalAppGraph = staticCompositionLocalOf<AppGraph> { error("AppGraph not provided") }

/** Text styles with the app's weights; numbers are tabular everywhere (see [Typography] below). */
object CalmText {
    val Title = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")
    val TitleLandscape = TextStyle(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum")
    val Row = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
    val RowCategory = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val Sub = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, fontFeatureSettings = "tnum")
    val Label = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
    val Button = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val Segment = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val Value = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, fontFeatureSettings = "tnum")
    val Brand = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val Hud = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp, fontFeatureSettings = "tnum")
    val HudScore = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp, fontFeatureSettings = "tnum")
    val Dialog = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
    val BigNumber = TextStyle(fontSize = 42.sp, fontWeight = FontWeight.SemiBold, lineHeight = 44.sp, fontFeatureSettings = "tnum")
}

private fun TextStyle.tn() = copy(fontFeatureSettings = "tnum")

private val CalmTypography: Typography = Typography().let {
    it.copy(
        displayLarge = it.displayLarge.tn(), displayMedium = it.displayMedium.tn(), displaySmall = it.displaySmall.tn(),
        headlineLarge = it.headlineLarge.tn(), headlineMedium = it.headlineMedium.tn(), headlineSmall = it.headlineSmall.tn(),
        titleLarge = it.titleLarge.tn(), titleMedium = it.titleMedium.tn(), titleSmall = it.titleSmall.tn(),
        bodyLarge = it.bodyLarge.tn(), bodyMedium = it.bodyMedium.tn(), bodySmall = it.bodySmall.tn(),
        labelLarge = it.labelLarge.tn(), labelMedium = it.labelMedium.tn(), labelSmall = it.labelSmall.tn(),
    )
}

/** Maps skin tokens onto a Material 3 colour scheme so stock components follow the skin. */
fun SkinTokens.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    val s1 = surface1.compositeOver(bg)
    val s2 = surface2.compositeOver(bg)
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accent.copy(alpha = 0.24f).compositeOver(bg),
        onPrimaryContainer = textPrimary,
        secondary = accentInk,
        onSecondary = onAccent,
        secondaryContainer = s2,
        onSecondaryContainer = textPrimary,
        tertiary = accentInk,
        onTertiary = onAccent,
        background = bg,
        onBackground = textPrimary,
        surface = bg,
        onSurface = textPrimary,
        surfaceVariant = s1,
        onSurfaceVariant = textSecondary,
        surfaceTint = accent,
        surfaceContainerLowest = board,
        surfaceContainerLow = s1,
        surfaceContainer = s1,
        surfaceContainerHigh = s2,
        surfaceContainerHighest = s2,
        outline = textTertiary,
        outlineVariant = divider.compositeOver(bg),
        scrim = scrim,
        error = pieces.getValue(com.alex.calmblocks.core.model.PieceKind.Z),
    )
}

/**
 * Skin + appearance → M3 theme. [Appearance.SYSTEM] follows the system dark setting.
 * Also keeps the system bar icons and the window background in step with the skin.
 */
@Composable
fun CalmBlocksTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.appearance) {
        Appearance.SYSTEM -> isSystemInDarkTheme()
        Appearance.LIGHT -> false
        Appearance.DARK -> true
    }
    val tokens = remember(settings.skin, dark) { skinTokens(settings.skin, dark) }
    val scheme = remember(tokens) { tokens.toColorScheme() }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(tokens.bg.toArgb()))
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !tokens.isDark
            controller.isAppearanceLightNavigationBars = !tokens.isDark
        }
    }

    CompositionLocalProvider(
        LocalSkin provides tokens,
        LocalSettings provides settings,
        LocalContentColor provides tokens.textPrimary,
        LocalTextStyle provides CalmText.Row,
    ) {
        MaterialTheme(colorScheme = scheme, typography = CalmTypography, content = content)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * The skin's background: flat colour, or Aurora's static two-stop gradient at 160 deg (CSS convention,
 * so it matches the prototype). Put it once at the root; screens stay transparent.
 */
@Composable
fun Modifier.skinBackground(): Modifier {
    val t = LocalSkin.current
    val g = t.bgGradient ?: return background(t.bg)
    return drawBehind {
        val a = Math.toRadians(160.0)
        val dx = sin(a).toFloat()
        val dy = -cos(a).toFloat()
        val len = abs(size.width * dx) + abs(size.height * dy)
        val c = Offset(size.width / 2f, size.height / 2f)
        val half = Offset(dx * len / 2f, dy * len / 2f)
        drawRect(Brush.linearGradient(listOf(g.first, g.second), start = c - half, end = c + half))
    }
}
