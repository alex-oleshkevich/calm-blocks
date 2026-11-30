package com.alex.calmblocks.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alex.calmblocks.R
import com.alex.calmblocks.ui.components.FramedPanel
import com.alex.calmblocks.ui.components.IconTile
import com.alex.calmblocks.ui.components.ListRow
import com.alex.calmblocks.ui.components.MenuGroup
import com.alex.calmblocks.ui.components.ScreenScaffold
import com.alex.calmblocks.ui.components.UiIcon
import com.alex.calmblocks.ui.theme.CalmLogo
import com.alex.calmblocks.ui.theme.CalmText
import com.alex.calmblocks.ui.theme.LocalSkin
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries

private const val PAGE_MAIN = 0
private const val PAGE_CREDITS = 1
private const val PAGE_LICENSES = 2
private const val PAGE_PRIVACY = 3

/** Logo, name, version and three sub-pages (Credits, Open-source licenses, Privacy), all inside this route. */
@Composable
fun AboutScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(PAGE_MAIN) }
    val up: () -> Unit = { if (page == PAGE_MAIN) onBack() else page = PAGE_MAIN }
    BackHandler(enabled = page != PAGE_MAIN) { page = PAGE_MAIN }
    when (page) {
        PAGE_CREDITS -> TextPage(
            "Credits", up,
            "The music and sound effects are original and were generated for this game.\n\n" +
                "The app is built with open-source software; see Open-source licenses.",
        )
        PAGE_PRIVACY -> TextPage("Privacy", up, "This game collects no data. Your settings and scores stay on this device.")
        PAGE_LICENSES -> ScreenScaffold("Open-source licenses", up, scroll = false) {
            val libs by produceLibraries(R.raw.aboutlibraries)
            val list = libs?.libraries.orEmpty()
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.TopCenter) {
                FramedPanel(Modifier.widthIn(max = 460.dp).fillMaxHeight()) {
                    LazyColumn(Modifier.fillMaxSize()) {
                        itemsIndexed(list, key = { _, lib -> lib.uniqueId }) { i, lib ->
                            val meta = listOfNotNull(lib.artifactVersion, lib.licenses.firstOrNull()?.name).joinToString(" \u00b7 ")
                            ListRow(lib.name, meta.ifEmpty { null }, divider = i > 0)
                        }
                    }
                }
            }
        }
        else -> AboutMain(up) { page = it }
    }
}

@Composable
private fun AboutMain(onBack: () -> Unit, open: (Int) -> Unit) {
    val t = LocalSkin.current
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    ScreenScaffold("About", onBack) {
        Column(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CalmLogo(16.dp)
            Text(stringResource(R.string.app_name), style = CalmText.Dialog.copy(fontSize = 20.sp), color = t.textPrimary)
            if (version.isNotEmpty()) Text("Version $version", style = CalmText.Sub, color = t.textSecondary)
        }
        MenuGroup {
            ListRow("Credits", null, { Chevron() }, { open(PAGE_CREDITS) }, leading = { IconTile(UiIcon.HEART) })
            ListRow("Open-source licenses", null, { Chevron() }, { open(PAGE_LICENSES) }, leading = { IconTile(UiIcon.DOC) }, divider = true)
            ListRow("Privacy", null, { Chevron() }, { open(PAGE_PRIVACY) }, leading = { IconTile(UiIcon.SHIELD) }, divider = true)
        }
        Text(
            "No ads \u00b7 No tracking",
            style = CalmText.Sub.copy(fontWeight = FontWeight.Medium),
            color = t.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TextPage(title: String, onBack: () -> Unit, body: String) {
    val t = LocalSkin.current
    ScreenScaffold(title, onBack) {
        MenuGroup {
            Text(
                body,
                style = CalmText.Row.copy(fontWeight = FontWeight.Normal, lineHeight = 22.sp),
                color = t.textPrimary,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}
