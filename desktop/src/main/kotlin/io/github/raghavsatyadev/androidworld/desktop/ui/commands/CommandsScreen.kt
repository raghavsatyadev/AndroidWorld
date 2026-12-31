package io.github.raghavsatyadev.androidworld.desktop.ui.commands

import io.github.raghavsatyadev.appkit.components.IconTooltip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.di.CommandsModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.core.application.commands.CommandBrowserIntent
import io.github.raghavsatyadev.androidworld.core.application.commands.CommandBrowserState
import io.github.raghavsatyadev.androidworld.core.application.commands.CommandRun
import io.github.raghavsatyadev.androidworld.core.application.commands.CurrentValue
import io.github.raghavsatyadev.androidworld.core.domain.commands.CommandCatalog

@Composable
fun CommandsScreen(module: CommandsModule) {
    val state by module.browser.state.collectAsState()
    CommandsScreenContent(state, module.browser::handle)
}

/** The command catalog: search, category chips, and one expandable card per command. Stateless. */
@Composable
fun CommandsScreenContent(state: CommandBrowserState, onIntent: (CommandBrowserIntent) -> Unit) {
    Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
        BrowserHeader(state, onIntent)
        if (state.entries.isEmpty()) {
            EmptyState("No command matches \"${state.query}\".", icon = Icons.Filled.Search)
            return@Column
        }
        val listState = rememberLazyListState()
        ScrollbarBox(listState, Modifier.fillMaxSize()) { contentModifier ->
            LazyColumn(
                state = listState,
                modifier = contentModifier,
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.entries, key = { it.id }) { entry ->
                    CommandEntryCard(
                        entry = entry,
                        state = state,
                        open = state.openId == entry.id,
                        onIntent = onIntent,
                        modifier = Modifier.widthIn(max = 960.dp).animateItem(),
                    )
                }
            }
        }
    }
}

@Preview(name = "Commands Light", widthDp = 1100, heightDp = 760)
@Composable
private fun CommandsScreenLightPreview() {
    PreviewSurface(dark = false) {
        CommandsScreenContent(state = sampleCommandsState(), onIntent = {})
    }
}

@Preview(name = "Commands Dark", widthDp = 1100, heightDp = 760)
@Composable
private fun CommandsScreenDarkPreview() {
    PreviewSurface(dark = true) {
        CommandsScreenContent(state = sampleCommandsState(), onIntent = {})
    }
}

private fun sampleCommandsState(): CommandBrowserState {
    val entries = CommandCatalog.entries.take(6)
    val firstId = entries.first().id
    return CommandBrowserState(
        serial = "emulator-5554",
        query = "",
        entries = entries,
        openId = firstId,
        currents = mapOf(firstId to CurrentValue.Known("Physical size: 1080x2400")),
        runs = mapOf(
            firstId to CommandRun(
                commandLine = "adb -s emulator-5554 shell wm size",
                running = false,
                output = "Physical size: 1080x2400",
                exitCode = 0,
            ),
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrowserHeader(state: CommandBrowserState, onIntent: (CommandBrowserIntent) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp).widthIn(max = 960.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            EnergyTextField(
                value = state.query,
                onValueChange = { onIntent(CommandBrowserIntent.Search(it)) },
                modifier = Modifier.weight(1f),
                placeholder = "Search commands",
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconTooltip("Clear search") {
                            EnergyIconButton(onClick = { onIntent(CommandBrowserIntent.Search("")) }, hue = EnergyHue.Cobalt) { Icon(Icons.Filled.Close, "Clear search") }
                        }
                    }
                },
                singleLine = true,
                hue = EnergyHue.Cobalt,
            )
            TargetDevice(state.serial)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EnergyChip(
                selected = state.category == null,
                onClick = { onIntent(CommandBrowserIntent.FilterCategory(null)) },
                hue = EnergyHue.Cobalt,
                label = { Text("All") },
            )
            state.categories.forEach { category ->
                EnergyChip(
                    selected = state.category == category,
                    onClick = { onIntent(CommandBrowserIntent.FilterCategory(if (state.category == category) null else category)) },
                    hue = EnergyHue.Cobalt,
                    label = { Text(category.label) },
                )
            }
        }
    }
}

/** Which device Run talks to, so a command never goes to a device the user didn't expect. */
@Composable
internal fun TargetDevice(serial: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.Terminal, null, tint = MaterialTheme.colorScheme.primary)
        Text(
            serial ?: "No device selected",
            style = if (serial != null) {
                MaterialTheme.typography.labelLarge.copy(fontFamily = AppMonoFontFamily)
            } else {
                MaterialTheme.typography.labelLarge
            },
            color = if (serial == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }
}
