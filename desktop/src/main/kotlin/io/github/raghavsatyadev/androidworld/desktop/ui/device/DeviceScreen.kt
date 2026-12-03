package io.github.raghavsatyadev.androidworld.desktop.ui.device

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.capture.CaptureIntent
import io.github.raghavsatyadev.androidworld.core.application.capture.CaptureViewState
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppAction
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppDisplay
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppSnapshot
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppViewState
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsIntent
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsViewState
import io.github.raghavsatyadev.androidworld.core.application.remote.RemoteControlIntent
import io.github.raghavsatyadev.androidworld.core.application.remote.RemoteControlViewState
import io.github.raghavsatyadev.androidworld.core.domain.capture.CaptureLocation
import io.github.raghavsatyadev.androidworld.core.domain.devicecontext.ControlPolicy
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactId
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactState
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactValue
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactsSnapshot
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.foreground.ForegroundState
import io.github.raghavsatyadev.androidworld.core.domain.foreground.PackageDetails
import io.github.raghavsatyadev.androidworld.core.domain.foreground.ProcessInfo
import io.github.raghavsatyadev.androidworld.core.domain.packages.AppInfo
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.FactTile
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.components.StableBusySlot
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.HowToInstallLink
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.rememberMissingTool
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@Composable
fun DeviceScreen(graph: AppGraph) {
    val facts by graph.deviceFacts.state.collectAsState()
    val bar by graph.deviceBar.state.collectAsState()
    val currentAppVm = graph.currentApp
    val currentApp by currentAppVm.state.collectAsState()
    val remote by graph.remote.remote.state.collectAsState()
    val capture by graph.capture.state.collectAsState()
    val missingAdb = if (facts is DeviceFactsViewState.NoDevice) rememberMissingTool(graph, ToolId.Adb) else null

    DisposableEffect(currentAppVm, facts !is DeviceFactsViewState.NoDevice) {
        if (facts !is DeviceFactsViewState.NoDevice) {
            currentAppVm.setVisible(true)
            currentAppVm.setWindowFocused(true)
        }
        onDispose { currentAppVm.setVisible(false) }
    }

    DeviceScreenContent(
        facts = facts,
        hasKnownDevices = bar.picker.items.isNotEmpty(),
        missingAdb = missingAdb != null,
        currentApp = currentApp,
        remote = remote,
        capture = capture,
        onFactsIntent = graph.deviceFacts::handle,
        onRefreshCurrentApp = currentAppVm::refreshNow,
        onCurrentAppAction = currentAppVm::perform,
        onRemoteIntent = graph.remote.remote::handle,
        onCaptureIntent = graph.capture::handle,
        onCommandCopied = { graph.toast("Command copied") },
    )
}

/** Stateless device overview screen showing facts, current app, remote, keyboard, and screenshot controls. */
@Composable
fun DeviceScreenContent(
    facts: DeviceFactsViewState,
    hasKnownDevices: Boolean,
    missingAdb: Boolean,
    currentApp: CurrentAppViewState,
    remote: RemoteControlViewState,
    capture: CaptureViewState,
    onFactsIntent: (DeviceFactsIntent) -> Unit,
    onRefreshCurrentApp: () -> Unit,
    onCurrentAppAction: (CurrentAppAction, String) -> Unit,
    onRemoteIntent: (RemoteControlIntent) -> Unit,
    onCaptureIntent: (CaptureIntent) -> Unit,
    onCommandCopied: () -> Unit = {},
) {
    if (facts is DeviceFactsViewState.NoDevice) {
        val text = if (!hasKnownDevices) "Connect a device with USB debugging on, or start an emulator."
        else "Pick a device from the menu at the top right."
        if (missingAdb) {
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("adb was not found, so AndroidWorld cannot see any device.", style = MaterialTheme.typography.bodyLarge)
                HowToInstallLink(tool = ToolId.Adb, onCommandCopied = onCommandCopied)
            }
        } else {
            EmptyState(text, icon = Icons.Filled.PhoneAndroid)
        }
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FactsCard(facts, onFactsIntent)
        CurrentAppCardContent(currentApp, onRefreshCurrentApp, onCurrentAppAction)
        RemoteCardContent(remote, onPress = { onRemoteIntent(RemoteControlIntent.Press(it)) })
        KeyboardCardContent(remote, onRemoteIntent)
        CaptureCard(capture, onCaptureIntent)
    }
}

@Preview(name = "Device Light", widthDp = 1100, heightDp = 1100)
@Composable
private fun DeviceScreenLightPreview() {
    DeviceScreenPreview(dark = false)
}

@Preview(name = "Device Dark", widthDp = 1100, heightDp = 1100)
@Composable
private fun DeviceScreenDarkPreview() {
    DeviceScreenPreview(dark = true)
}

@Composable
private fun DeviceScreenPreview(dark: Boolean) {
    val fg = ForegroundState.App(packageName = "com.example.shop.debug", activity = ".checkout.CheckoutActivity")
    PreviewSurface(dark = dark) {
        DeviceScreenContent(
            facts = DeviceFactsViewState.Connected(
                DeviceFactsSnapshot(
                    serial = PreviewFixtures.pixelSerial,
                    facts = mapOf(
                        DeviceFactId.AndroidVersion to DeviceFactState.Available(DeviceFactValue.AndroidVersion("15", 35)),
                        DeviceFactId.Resolution to DeviceFactState.Available(DeviceFactValue.Resolution(1344, 2992)),
                        DeviceFactId.Density to DeviceFactState.Available(DeviceFactValue.Density(480)),
                        DeviceFactId.Battery to DeviceFactState.Available(DeviceFactValue.Battery(88, charging = true)),
                        DeviceFactId.Abi to DeviceFactState.Available(DeviceFactValue.Abi("arm64-v8a")),
                        DeviceFactId.Uptime to DeviceFactState.Available(DeviceFactValue.Uptime(4.hours + 22.minutes)),
                    ),
                ),
            ),
            hasKnownDevices = true,
            missingAdb = false,
            currentApp = CurrentAppViewState(
                display = CurrentAppDisplay.App(
                    snapshot = CurrentAppSnapshot(
                        foreground = fg,
                        details = PackageDetails("2.4.0-debug", 20400L, 26, 35, debuggable = true, system = false, emptyList()),
                        process = ProcessInfo(pid = 14820, runningFor = 18.minutes),
                        info = AppInfo("com.example.shop.debug", "Sample Shop", isDebuggable = true, icon = null),
                    ),
                    app = fg,
                    killed = false,
                ),
                deviceOnline = true,
            ),
            remote = RemoteControlViewState(enabled = true),
            capture = CaptureViewState(
                controlPolicy = ControlPolicy.Enabled,
                isCapturing = false,
                lastCapture = CaptureLocation("C:\\Users\\dev\\Pictures\\AndroidWorld\\pixel-20261129.png"),
            ),
            onFactsIntent = {},
            onRefreshCurrentApp = {},
            onCurrentAppAction = { _, _ -> },
            onRemoteIntent = {},
            onCaptureIntent = {},
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FactsCard(state: DeviceFactsViewState, onIntent: (DeviceFactsIntent) -> Unit) {
    SectionCard(
        title = "Device",
        trailing = {
            IconButton(onClick = { onIntent(DeviceFactsIntent.CopyReport) }) { Icon(Icons.Filled.ContentCopy, "Copy report") }
            IconButton(onClick = { onIntent(DeviceFactsIntent.Refresh) }) { Icon(Icons.Filled.Refresh, "Refresh facts") }
        },
    ) {
        when (state) {
            DeviceFactsViewState.Loading, DeviceFactsViewState.NoDevice -> LoadingIndicator(Modifier.size(48.dp))
            is DeviceFactsViewState.RecoverableError -> Text(state.message, color = MaterialTheme.colorScheme.error)
            is DeviceFactsViewState.Connected -> FactGrid(state.snapshot)
            is DeviceFactsViewState.Partial -> FactGrid(state.snapshot)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FactGrid(snapshot: DeviceFactsSnapshot) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DeviceFactId.entries.forEach { id ->
            FactTile(label = factLabel(id), value = factText(snapshot.facts[id]), modifier = Modifier.widthIn(min = 160.dp))
        }
    }
}

private fun factLabel(id: DeviceFactId) = when (id) {
    DeviceFactId.AndroidVersion -> "Android"
    DeviceFactId.Resolution -> "Resolution"
    DeviceFactId.Density -> "Density"
    DeviceFactId.Battery -> "Battery"
    DeviceFactId.Abi -> "ABI"
    DeviceFactId.Uptime -> "Uptime"
}

private fun factText(state: DeviceFactState?): String = when (state) {
    null, DeviceFactState.Loading -> "…"
    is DeviceFactState.Unavailable -> "—"
    is DeviceFactState.Available -> when (val v = state.value) {
        is DeviceFactValue.AndroidVersion -> "${v.release} (API ${v.sdk})"
        is DeviceFactValue.Resolution -> "${v.widthPx} × ${v.heightPx}"
        is DeviceFactValue.Density -> "${v.dpi} dpi"
        is DeviceFactValue.Battery -> "${v.levelPercent}%" + if (v.charging) " · charging" else ""
        is DeviceFactValue.Abi -> v.value
        is DeviceFactValue.Uptime -> v.duration.toComponents { d, h, m, _, _ -> if (d > 0) "${d}d ${h}h" else "${h}h ${m}m" }
    }
}

@Composable
private fun CaptureCard(state: CaptureViewState, onIntent: (CaptureIntent) -> Unit) {
    val enabled = state.controlPolicy is ControlPolicy.Enabled && !state.isCapturing
    SectionCard(title = "Screenshot") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onIntent(CaptureIntent.CaptureScreenshot) }, enabled = enabled) {
                Icon(Icons.Filled.PhotoCamera, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Capture")
            }
            FilledTonalButton(onClick = { onIntent(CaptureIntent.CaptureFullScreenshot) }, enabled = enabled) {
                Icon(Icons.Filled.Screenshot, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Full page")
            }
            StableBusySlot(busy = state.isCapturing, size = 40.dp, indicatorSize = 36.dp) {}
        }
        state.lastCapture?.let { last ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(last.displayPath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { onIntent(CaptureIntent.RevealLastCapture) }) {
                    Icon(Icons.Filled.FolderOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Show")
                }
            }
        }
    }
}
