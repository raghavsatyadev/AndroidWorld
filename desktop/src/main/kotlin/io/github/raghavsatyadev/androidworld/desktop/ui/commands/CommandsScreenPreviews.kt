package io.github.raghavsatyadev.androidworld.desktop.ui.commands

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.commands.CommandBrowserState
import io.github.raghavsatyadev.androidworld.core.application.commands.CommandRun
import io.github.raghavsatyadev.androidworld.core.application.commands.CurrentValue
import io.github.raghavsatyadev.androidworld.core.domain.commands.CommandCatalog
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleEntries = CommandCatalog.entries.take(6)

private val sampleCommandsState = CommandBrowserState(
    serial = "emulator-5554",
    query = "",
    entries = sampleEntries,
    openId = sampleEntries.first().id,
    currents = mapOf(sampleEntries.first().id to CurrentValue.Known("Physical size: 1080x2400")),
    runs = mapOf(
        sampleEntries.first().id to CommandRun(
            commandLine = "adb -s emulator-5554 shell wm size",
            running = false,
            output = "Physical size: 1080x2400",
            exitCode = 0,
        ),
    ),
)

@Preview(name = "Commands Light", widthDp = 1100, heightDp = 760)
@Composable
fun CommandsScreenLightPreview() {
    PreviewSurface(dark = false) {
        CommandsScreenContent(state = sampleCommandsState, onIntent = {})
    }
}

@Preview(name = "Commands Dark", widthDp = 1100, heightDp = 760)
@Composable
fun CommandsScreenDarkPreview() {
    PreviewSurface(dark = true) {
        CommandsScreenContent(state = sampleCommandsState, onIntent = {})
    }
}
