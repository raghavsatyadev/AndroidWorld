package io.github.raghavsatyadev.androidworld.desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarPresentation
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DevicePickerItem
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DevicePickerState
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsViewState
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpSession
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionKind
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionState
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactId
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactState
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactValue
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactsSnapshot
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Area
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Location
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Section
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AndroidWorldTheme

private val sampleDeviceBar = DeviceBarViewState(
    bar = DeviceBarPresentation.Online(PreviewFixtures.sampleEmulatorDevice, onlineCount = 2),
    picker = DevicePickerState(
        isOpen = false,
        items = listOf(
            DevicePickerItem(
                serial = PreviewFixtures.pixelSerial,
                model = "Pixel_9_Pro_API_35",
                product = "sdk_gphone64_arm64",
                connectionKind = DeviceConnectionKind.Emulator,
                connectionState = DeviceConnectionState.Online,
                isSelected = true,
            ),
            DevicePickerItem(
                serial = PreviewFixtures.phoneSerial,
                model = "SM_S928B",
                product = "e3qxxx",
                connectionKind = DeviceConnectionKind.Usb,
                connectionState = DeviceConnectionState.Online,
                isSelected = false,
            ),
        ),
    ),
)

private val sampleMcpStatus = McpStatus(
    access = McpAccess.FullControl,
    port = 49152,
    sessions = listOf(McpSession(id = "s1", clientName = "Claude Code", lastCall = "ui_tree")),
    toolCount = 24,
)

@Composable
private fun AppShellPreview(dark: Boolean, location: Location) {
    PreviewSurface(dark) {
        AppShellContent(
            location = location,
            mcpStatus = sampleMcpStatus,
            deviceBarState = sampleDeviceBar,
            onOpenArea = {},
            onSelectSection = {},
            onDeviceBarIntent = {},
        ) {
            Box(Modifier.padding(24.dp)) {
                SectionCard(title = "${location.area.label} · ${location.section.label}") {
                    val facts = DeviceFactsViewState.Connected(
                        DeviceFactsSnapshot(
                            serial = PreviewFixtures.pixelSerial,
                            facts = mapOf(
                                DeviceFactId.AndroidVersion to DeviceFactState.Available(DeviceFactValue.AndroidVersion("15", 35)),
                                DeviceFactId.Resolution to DeviceFactState.Available(DeviceFactValue.Resolution(1344, 2992)),
                            ),
                        ),
                    )
                    Text("Connected to ${PreviewFixtures.sampleEmulatorDevice.displayName} (${facts.snapshot.serial.value})")
                }
            }
        }
    }
}

@Preview(name = "AppShell Light", widthDp = 1280, heightDp = 840)
@Composable
fun AppShellLightPreview() {
    AppShellPreview(dark = false, location = Location(Area.Controls, Section.Display))
}

@Preview(name = "AppShell Dark", widthDp = 1280, heightDp = 840)
@Composable
fun AppShellDarkPreview() {
    AppShellPreview(dark = true, location = Location(Area.Device, Section.Overview))
}

@Preview(name = "DeviceBar Light", widthDp = 420, heightDp = 80)
@Composable
fun DeviceBarLightPreview() {
    AndroidWorldTheme(dark = false) {
        Surface {
            DeviceBarContent(state = sampleDeviceBar, onIntent = {})
        }
    }
}

@Preview(name = "DeviceBar Dark", widthDp = 420, heightDp = 80)
@Composable
fun DeviceBarDarkPreview() {
    AndroidWorldTheme(dark = true) {
        Surface {
            DeviceBarContent(state = sampleDeviceBar, onIntent = {})
        }
    }
}
