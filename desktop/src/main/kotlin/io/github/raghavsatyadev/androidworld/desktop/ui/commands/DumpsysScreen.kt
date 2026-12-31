package io.github.raghavsatyadev.androidworld.desktop.ui.commands

import io.github.raghavsatyadev.appkit.components.IconTooltip

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.domain.text.countLabel
import io.github.raghavsatyadev.androidworld.desktop.di.CommandsModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.ErrorText
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.RefreshButton
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.core.application.commands.DumpsysIntent
import io.github.raghavsatyadev.androidworld.core.application.commands.DumpsysState

@Composable
fun DumpsysScreen(module: CommandsModule) {
    val state by module.dumpsys.state.collectAsState()
    DumpsysScreenContent(state, module.dumpsys::handle)
}

/** Services on the left; the chosen service's dump on the right, line by line and searchable. Stateless. */
@Composable
fun DumpsysScreenContent(state: DumpsysState, onIntent: (DumpsysIntent) -> Unit) {
    if (state.serial == null) {
        EmptyState("Pick a connected device to list its services.", icon = Icons.Filled.Storage)
        return
    }
    Row(Modifier.fillMaxSize()) {
        ServiceList(state, onIntent, Modifier.width(280.dp).fillMaxHeight())
        Box(Modifier.fillMaxHeight().width(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)))
        DumpPane(state, onIntent, Modifier.weight(1f).fillMaxHeight())
    }
}

@Preview(name = "Dumpsys Light", widthDp = 1100, heightDp = 760)
@Composable
private fun DumpsysScreenLightPreview() {
    PreviewSurface(dark = false) {
        DumpsysScreenContent(state = sampleDumpsysState(), onIntent = {})
    }
}

@Preview(name = "Dumpsys Dark", widthDp = 1100, heightDp = 760)
@Composable
private fun DumpsysScreenDarkPreview() {
    PreviewSurface(dark = true) {
        DumpsysScreenContent(state = sampleDumpsysState(), onIntent = {})
    }
}

private fun sampleDumpsysState(): DumpsysState {
    val lines = listOf(
        "Current Battery Service state:",
        "  AC powered: false",
        "  USB powered: true",
        "  Wireless powered: false",
        "  Max charging current: 500000",
        "  status: 2",
        "  health: 2",
        "  present: true",
        "  level: 84",
        "  scale: 100",
        "  temperature: 294",
        "  technology: Li-ion",
    )
    return DumpsysState(
        serial = "emulator-5554",
        services = listOf("SurfaceFlinger", "accessibility", "activity", "battery", "connectivity", "display", "package", "window"),
        service = "battery",
        lines = lines,
        visible = lines.indices.toList(),
    )
}

@Composable
private fun ServiceList(state: DumpsysState, onIntent: (DumpsysIntent) -> Unit, modifier: Modifier) {
    Column(modifier.padding(top = 16.dp)) {
        Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchField(state.serviceQuery, "Filter services", Modifier.weight(1f)) { onIntent(DumpsysIntent.FilterServices(it)) }
            RefreshButton { onIntent(DumpsysIntent.LoadServices) }
        }
        Text(
            "${countLabel(state.shownServices.size, "service")} on ${state.serial}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Box(Modifier.padding(horizontal = 16.dp)) { ErrorText(state.servicesError) }
        if (state.loadingServices && state.services.isEmpty()) {
            EmptyState("Listing services", loading = true)
            return@Column
        }
        val listState = rememberLazyListState()
        ScrollbarBox(listState, Modifier.fillMaxSize()) { contentModifier ->
            LazyColumn(state = listState, modifier = contentModifier, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
                items(state.shownServices, key = { it }) { service ->
                    val selected = service == state.service
                    GlassPanel(
                        shape = MaterialTheme.shapes.extraLarge,
                        hue = if (selected) EnergyHue.Cobalt else null,
                        glow = { if (selected) 0.40f else 0f },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).animateItem(),
                    ) {
                        Text(
                            service,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { onIntent(DumpsysIntent.Dump(service)) }.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DumpPane(state: DumpsysState, onIntent: (DumpsysIntent) -> Unit, modifier: Modifier) {
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                state.service?.let { "dumpsys $it" } ?: "Pick a service",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f),
            )
            if (state.dumping) {
                EnergyOpenRing(hue = EnergyHue.Cobalt, size = 26.dp)
                EnergySecondaryButton(onClick = { onIntent(DumpsysIntent.Cancel) }, hue = EnergyHue.Coral) { Text("Cancel") }
            } else if (state.lines.isNotEmpty()) {
                Text("${state.visible.size} of ${countLabel(state.lines.size, "line")}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SearchField(state.search, "Search this dump", Modifier.fillMaxWidth()) { onIntent(DumpsysIntent.SearchDump(it)) }
        ErrorText(state.dumpError)
        AnimatedContent(state.service, Modifier.weight(1f), transitionSpec = fadeThrough(), label = "dump") { service ->
            when {
                service == null -> EmptyState("Choose a service on the left to see its dump.", icon = Icons.Filled.Storage)
                state.dumping && state.lines.isEmpty() -> EmptyState("Dumping $service", loading = true)
                else -> DumpLines(state.lines, state.visible, service, state.search)
            }
        }
    }
}

@Composable
internal fun DumpLines(lines: List<String>, visible: List<Int>, service: String?, search: String) {
    val list = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()
    val rowStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val measuredMax = remember(lines, visible, rowStyle, density) {
        if (visible.isEmpty()) 0.dp
        else {
            val widestLine = visible.asSequence()
                .mapNotNull { lines.getOrNull(it) }
                .maxByOrNull(String::length)
                .orEmpty()
            val widthPx = textMeasurer.measure(widestLine, style = rowStyle, softWrap = false, maxLines = 1).size.width
            with(density) { widthPx.toDp() } + 24.dp
        }
    }
    LaunchedEffect(service, search) { list.scrollToItem(0) }
    GlassPanel(shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxSize()) {
        ScrollbarBox(list, Modifier.fillMaxSize()) { contentModifier ->
            BoxWithConstraints(contentModifier) {
                SelectionContainer {
                    LazyColumn(
                        state = list,
                        modifier = Modifier.fillMaxHeight()
                            .horizontalScroll(horizontalScrollState)
                            .width(maxOf(maxWidth, measuredMax)),
                        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 20.dp),
                    ) {
                        items(visible) { index ->
                            Text(
                                lines[index],
                                style = rowStyle,
                                softWrap = false,
                            )
                        }
                    }
                }
                HorizontalScrollbar(
                    adapter = rememberScrollbarAdapter(horizontalScrollState),
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchField(value: String, placeholder: String, modifier: Modifier, onValue: (String) -> Unit) {
    EnergyTextField(
        value = value,
        onValueChange = onValue,
        modifier = modifier,
        placeholder = placeholder,
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconTooltip("Clear") { EnergyIconButton(onClick = { onValue("") }, hue = EnergyHue.Cobalt) { Icon(Icons.Filled.Close, "Clear") } }
            }
        },
        singleLine = true,
        hue = EnergyHue.Cobalt,
    )
}
