package io.github.raghavsatyadev.androidworld.desktop.ui.commands

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.commands.DumpsysState
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleDumpsysLines = listOf(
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

private val sampleDumpsysState = DumpsysState(
    serial = "emulator-5554",
    services = listOf("SurfaceFlinger", "accessibility", "activity", "battery", "connectivity", "display", "package", "window"),
    service = "battery",
    lines = sampleDumpsysLines,
    visible = sampleDumpsysLines.indices.toList(),
)

@Preview(name = "Dumpsys Light", widthDp = 1100, heightDp = 760)
@Composable
fun DumpsysScreenLightPreview() {
    PreviewSurface(dark = false) {
        DumpsysScreenContent(state = sampleDumpsysState, onIntent = {})
    }
}

@Preview(name = "Dumpsys Dark", widthDp = 1100, heightDp = 760)
@Composable
fun DumpsysScreenDarkPreview() {
    PreviewSurface(dark = true) {
        DumpsysScreenContent(state = sampleDumpsysState, onIntent = {})
    }
}
