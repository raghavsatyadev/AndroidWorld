package io.github.raghavsatyadev.androidworld.desktop.ui.content

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollbarAdapter
import io.github.raghavsatyadev.appkit.components.IconTooltip

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.content.ContentNotice
import io.github.raghavsatyadev.androidworld.core.application.content.ContentViewerIntent
import io.github.raghavsatyadev.androidworld.core.application.content.ContentViewerState
import io.github.raghavsatyadev.androidworld.core.domain.content.PimTable
import io.github.raghavsatyadev.androidworld.core.domain.content.PimTableData
import io.github.raghavsatyadev.androidworld.desktop.di.ContentModule
import io.github.raghavsatyadev.androidworld.desktop.platform.saveCsvWithDialog
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.StableBusySlot
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.Caption
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.ChoiceGroup
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.RefreshButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun ContentScreen(module: ContentModule) {
    val state by module.viewer.state.collectAsState()
    val scope = rememberCoroutineScope()
    var exported by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.table, state.serial) { exported = null }
    ContentScreenContent(
        state = state,
        exported = exported,
        onIntent = module.viewer::handle,
        onExport = {
            val fileName = state.csvFileName()
            val csvData = state.csv()
            scope.launch {
                exported = try {
                    saveCsvWithDialog(fileName, csvData)?.let { "Saved ${it.absolutePath}" }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    "Couldn't save: ${e.message}"
                }
            }
        },
    )
}

/** Table picker, search and export on top; the chosen provider's rows below. Stateless. */
@Composable
fun ContentScreenContent(state: ContentViewerState, exported: String?, onIntent: (ContentViewerIntent) -> Unit, onExport: () -> Unit) {
    if (state.serial == null) {
        EmptyState("Pick a connected device to read its contacts, messages, calls and calendar.", icon = Icons.Filled.Contacts)
        return
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ChoiceGroup(PimTable.entries, state.table, { it.label }, { onIntent(ContentViewerIntent.Select(it)) })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SearchField(state.search, "Search ${state.table.noun}", Modifier.weight(1f)) { onIntent(ContentViewerIntent.Search(it)) }
            StableBusySlot(busy = state.loading) { RefreshButton { onIntent(ContentViewerIntent.Refresh) } }
            EnergySecondaryButton(onClick = onExport, enabled = state.visible.isNotEmpty(), hue = EnergyHue.Aqua) {
                Icon(Icons.Filled.FileDownload, null, Modifier.size(18.dp))
                Text("Export CSV", Modifier.padding(start = 8.dp))
            }
        }
        val total = state.data.rows.size
        val count = if (state.search.isBlank()) "$total ${if (total == 1) "row" else "rows"}" else "${state.visible.size} of $total rows"
        Caption(listOfNotNull("$count · ${state.table.spec.uri} on ${state.serial}", exported).joinToString(" · "))
        when (val notice = state.notice) {
            null -> if (state.loading && state.data.rows.isEmpty()) EmptyState("Reading ${state.table.noun}", loading = true) else Table(state)
            else -> Notice(notice, state.table)
        }
    }
}

@Preview(name = "Content Light", widthDp = 1100, heightDp = 760)
@Composable
private fun ContentScreenLightPreview() {
    PreviewSurface(dark = false) {
        ContentScreenContent(
            state = sampleContentState(),
            exported = null,
            onIntent = {},
            onExport = {},
        )
    }
}

@Preview(name = "Content Dark", widthDp = 1100, heightDp = 760)
@Composable
private fun ContentScreenDarkPreview() {
    PreviewSurface(dark = true) {
        ContentScreenContent(
            state = sampleContentState(),
            exported = "Saved C:\\Users\\dev\\Downloads\\emulator-5554-contacts.csv",
            onIntent = {},
            onExport = {},
        )
    }
}

private fun sampleContentState(): ContentViewerState {
    val rows = listOf(
        listOf("Aarav Mehta", "+1 415 555 0142", "aarav.mehta@example.com", "2026-11-28 18:30"),
        listOf("Priya Nair", "+1 650 555 0198", "priya@example.org", "2026-11-27 09:12"),
        listOf("QA Test Bot", "+1 212 555 0105", "qa@androidworld.dev", "2026-11-25 16:45"),
    )
    return ContentViewerState(
        serial = "emulator-5554",
        table = PimTable.Contacts,
        loading = false,
        notice = null,
        data = PimTableData(
            headers = listOf("Name", "Phones", "Emails", "Updated"),
            rows = rows,
        ),
        visible = rows.indices.toList(),
    )
}

@Composable
private fun Notice(notice: ContentNotice, table: PimTable) {
    when (notice) {
        ContentNotice.NoDevice -> EmptyState("Pick a connected device from the menu at the top right.", icon = Icons.Filled.Contacts)
        ContentNotice.Empty -> EmptyState("No ${table.noun} on this device.", icon = Icons.Filled.Contacts)
        is ContentNotice.PermissionDenied -> EmptyState(
            "adb shell isn't allowed to read ${table.noun} on this device.\n${notice.message}",
            icon = Icons.Filled.Lock,
        )
        is ContentNotice.ProviderMissing -> EmptyState(
            "This device has no provider for ${table.noun}.\n${notice.message}",
            icon = Icons.Filled.Contacts,
        )
        is ContentNotice.Failed -> EmptyState("Couldn't read ${table.noun}: ${notice.message}", icon = Icons.Filled.Contacts)
    }
}

/** Wide text columns (messages, descriptions) get more room; the rest share a fixed width. */
private fun columnWidth(header: String): Dp = when (header) {
    "Message", "Description" -> 420.dp
    "Name", "Title", "Emails", "Phones", "Location" -> 240.dp
    else -> 170.dp
}

@Composable
private fun Table(state: ContentViewerState) {
    val list = rememberLazyListState()
    LaunchedEffect(state.table, state.search) { list.scrollToItem(0) }
    val headers = state.data.headers
    GlassPanel(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxSize()) {
        val across = rememberScrollState()
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.padding(end = 14.dp, bottom = 12.dp).horizontalScroll(across).padding(top = 8.dp)) {
                TableRow(headers, headers, header = true)
                EnergyDivider(Modifier.width(headers.sumOf { columnWidth(it).value.toDouble() }.toFloat().dp + 24.dp))
                SelectionContainer {
                    LazyColumn(state = list, contentPadding = PaddingValues(bottom = 8.dp)) {
                        items(state.visible) { index -> TableRow(headers, state.data.rows[index], header = false) }
                    }
                }
            }
            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(list),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 4.dp, bottom = 14.dp),
            )
            HorizontalScrollbar(
                adapter = rememberScrollbarAdapter(across),
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 4.dp, end = 14.dp, bottom = 2.dp),
            )
        }
    }
}

@Composable
private fun TableRow(headers: List<String>, cells: List<String>, header: Boolean) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
        headers.forEachIndexed { i, column ->
            Text(
                cells.getOrElse(i) { "" },
                style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                fontWeight = if (header) FontWeight.SemiBold else null,
                maxLines = if (header) 1 else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(columnWidth(column)).padding(end = 12.dp),
            )
        }
    }
}

@Composable
private fun SearchField(value: String, placeholder: String, modifier: Modifier, onValue: (String) -> Unit) {
    EnergyTextField(
        value = value,
        onValueChange = onValue,
        modifier = modifier.fillMaxWidth(),
        placeholder = placeholder,
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconTooltip("Clear") { EnergyIconButton(onClick = { onValue("") }, hue = EnergyHue.Aqua) { Icon(Icons.Filled.Close, "Clear") } }
            }
        },
        singleLine = true,
        hue = EnergyHue.Aqua,
    )
}
