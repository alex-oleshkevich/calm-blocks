package com.alex.calmblocks.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alex.calmblocks.R
import com.alex.calmblocks.ui.components.PrimaryButton
import com.alex.calmblocks.ui.components.QuietTextButton
import com.alex.calmblocks.ui.components.TonalButton
import com.alex.calmblocks.ui.components.autoFocus
import com.alex.calmblocks.ui.game.rememberSideLayout
import com.alex.calmblocks.ui.theme.CalmLogo
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalAppGraph
import com.alex.calmblocks.ui.theme.LocalSkin
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import com.alex.calmblocks.core.model.PieceKind
import com.alex.calmblocks.ui.theme.drawCell
import kotlin.math.ceil
import java.text.NumberFormat

/**
 * Logo, name, best score; Play (or Continue + New game) and Settings.
 * Play / Continue / New game start the game at once: no countdown.
 */
@Composable
fun HomeScreen(onPlay: (continueRun: Boolean) -> Unit, onSettings: () -> Unit) {
    val graph = LocalAppGraph.current
    val t = LocalSkin.current
    val profile by graph.profileStore.profile.collectAsStateWithLifecycle()
    val saved by graph.savedRunStore.hasRun.collectAsStateWithLifecycle()
    val numbers = NumberFormat.getIntegerInstance()
    var confirmNew by remember { mutableStateOf(false) }
    LaunchedEffect(confirmNew) {
        if (confirmNew) {
            delay(3000)
            confirmNew = false
        }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)),
    ) {
        val land = rememberSideLayout()
        val brand: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CalmLogo(cellDp = if (land) 30.dp else 36.dp, modifier = Modifier.padding(bottom = 10.dp))
                Text(
                    stringResource(R.string.app_name),
                    style = CalmText.Brand.copy(fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 40.sp),
                    color = t.textPrimary,
                    textAlign = TextAlign.Center,
                )
                if (profile.best > 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Canvas(Modifier.size(12.dp)) { drawCell(t, PieceKind.I, Offset.Zero, size.width) }
                        Text("Best ${numbers.format(profile.best)}", style = CalmText.Value.copy(fontWeight = FontWeight.Bold), color = t.textSecondary)
                    }
                }
            }
        }

        val actions: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val run = saved
                Text("Marathon", style = CalmText.Sub, color = t.textSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (run != null) {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        PrimaryButton("Continue", { onPlay(true) }, Modifier.fillMaxWidth().autoFocus())
                        Text(
                            "Level ${run.level} \u00B7 ${numbers.format(run.score)} ${if (run.score == 1L) "point" else "points"}",
                            style = CalmText.Sub,
                            color = t.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    // Discarding the run takes a second press within 3 s; the game screen clears the old run itself.
                    Spacer(Modifier.height(8.dp))
                    QuietTextButton(
                        if (confirmNew) "Tap again to discard your run" else "New game",
                        { if (confirmNew) onPlay(false) else confirmNew = true },
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                    )
                } else {
                    PrimaryButton("Play", { onPlay(false) }, Modifier.fillMaxWidth().autoFocus())
                }
                TonalButton("Settings", onSettings, Modifier.fillMaxWidth())
            }
        }

        val area = maxHeight
        val bottomReserve = StackCell * StackRows + 16.dp
        // Static decorative stack along the bottom edge, above the navigation bar.
        HomeStack(Modifier.align(Alignment.BottomStart).padding(bottom = navBottom))
        // Everything scrolls when it does not fit (font scale 2.0); otherwise it fills the window.
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            if (land) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = area).padding(start = 60.dp, end = 60.dp, top = 20.dp, bottom = bottomReserve + navBottom),
                    horizontalArrangement = Arrangement.spacedBy(40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { brand() }
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) { actions() }
                }
            } else {
                // The brand is anchored from the top, so it never moves when Continue appears or goes away.
                Column(
                    Modifier.fillMaxWidth().heightIn(min = area).padding(start = 26.dp, end = 26.dp, top = 30.dp, bottom = bottomReserve + navBottom),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(area * 0.12f))
                    brand()
                    Spacer(Modifier.weight(1f).heightIn(min = 24.dp))
                    actions()
                }
            }
        }
    }
}

private val StackCell = 16.dp
private const val StackRows = 3

/** Static mini stack (no animation): three rows of skin cells, the bottom one nearly full, the others sparse. */
@Composable
private fun HomeStack(modifier: Modifier = Modifier) {
    val t = LocalSkin.current
    val kinds = PieceKind.values()
    Canvas(modifier.fillMaxWidth().height(StackCell * StackRows)) {
        val cell = StackCell.toPx()
        val cols = ceil(size.width / cell).toInt()
        val below = BooleanArray(cols) { true }
        val thresholds = intArrayOf(236, 96, 30)
        for (row in 0 until StackRows) {
            for (x in 0 until cols) {
                val h = (((x + 1) * 73856093) xor ((row + 1) * 19349663) xor 0x5bd1e995) ushr 3 and 0xff
                val filled = below[x] && h < thresholds[row]
                below[x] = filled
                if (filled) drawCell(t, kinds[h % kinds.size], Offset(x * cell, size.height - (row + 1) * cell), cell)
            }
        }
    }
}
