package io.github.raghavsatyadev.androidworld.desktop.ui.device

import io.github.raghavsatyadev.androidworld.desktop.ui.components.IconTooltip
import io.github.raghavsatyadev.androidworld.desktop.ui.components.luminousEnergyBorder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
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
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SemanticStatTile
import io.github.raghavsatyadev.androidworld.desktop.ui.components.StableBusySlot
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.HowToInstallLink
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.rememberMissingTool
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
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

/**
 * Stateless device overview: open hero + multi-hue semantic KPI Bento strip, paired into a 2-column
 * Bento workspace on wide desktop windows (`>= 840.dp`) with zero nested card-in-card borders.
 */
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
            EmptyState(text, icon = Icons.Outlined.PhoneAndroid)
        }
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = if (wide) Modifier.widthIn(max = 1360.dp).fillMaxWidth() else Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                DeviceHeroAndKpiStrip(facts = facts, wide = wide, onIntent = onFactsIntent)

                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            CurrentAppCardContent(currentApp, onRefreshCurrentApp, onCurrentAppAction)
                            CaptureCard(capture, onCaptureIntent)
                        }
                        Column(
                            modifier = Modifier.weight(1.06f),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            RemoteCardContent(remote, onPress = { onRemoteIntent(RemoteControlIntent.Press(it)) })
                            KeyboardCardContent(remote, onRemoteIntent)
                        }
                    }
                } else {
                    CurrentAppCardContent(currentApp, onRefreshCurrentApp, onCurrentAppAction)
                    RemoteCardContent(remote, onPress = { onRemoteIntent(RemoteControlIntent.Press(it)) })
                    KeyboardCardContent(remote, onRemoteIntent)
                    CaptureCard(capture, onCaptureIntent)
                }
            }
        }
    }
}

@Preview(name = "Device Bento Light", widthDp = 1200, heightDp = 840)
@Composable
private fun DeviceScreenLightPreview() {
    DeviceScreenPreview(dark = false)
}

@Preview(name = "Device Bento Dark", widthDp = 1200, heightDp = 840)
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

@Composable
private fun DeviceHeroAndKpiStrip(
    facts: DeviceFactsViewState,
    wide: Boolean,
    onIntent: (DeviceFactsIntent) -> Unit,
) {
    val snapshot = when (facts) {
        is DeviceFactsViewState.Connected -> facts.snapshot
        is DeviceFactsViewState.Partial -> facts.snapshot
        else -> null
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth()
                .luminousEnergyBorder(active = snapshot != null, shape = MaterialTheme.shapes.large),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = snapshot?.serial?.value ?: "Reading device…",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = AppMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Live telemetry & hardware profile",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconTooltip("Copy report") {
                    IconButton(
                        onClick = { onIntent(DeviceFactsIntent.CopyReport) },
                        modifier = Modifier.desktopHover(CircleShape),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, "Copy report", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                IconTooltip("Refresh facts") {
                    IconButton(
                        onClick = { onIntent(DeviceFactsIntent.Refresh) },
                        modifier = Modifier.desktopHover(CircleShape),
                    ) {
                        Icon(Icons.Outlined.Refresh, "Refresh facts", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        when (facts) {
            DeviceFactsViewState.Loading, DeviceFactsViewState.NoDevice -> {
                Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                    LoadingIndicator(Modifier.size(44.dp))
                }
            }
            is DeviceFactsViewState.RecoverableError -> {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(facts.message, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
            is DeviceFactsViewState.Connected -> KpiBentoGrid(facts.snapshot, wide)
            is DeviceFactsViewState.Partial -> KpiBentoGrid(facts.snapshot, wide)
        }
    }
}

@Composable
private fun KpiBentoGrid(snapshot: DeviceFactsSnapshot, wide: Boolean) {
    val tones = LocalSemanticColors.current
    val androidVal = (snapshot.facts[DeviceFactId.AndroidVersion] as? DeviceFactState.Available)?.value as? DeviceFactValue.AndroidVersion
    val batteryVal = (snapshot.facts[DeviceFactId.Battery] as? DeviceFactState.Available)?.value as? DeviceFactValue.Battery
    val resVal = (snapshot.facts[DeviceFactId.Resolution] as? DeviceFactState.Available)?.value as? DeviceFactValue.Resolution
    val densityVal = (snapshot.facts[DeviceFactId.Density] as? DeviceFactState.Available)?.value as? DeviceFactValue.Density
    val abiVal = (snapshot.facts[DeviceFactId.Abi] as? DeviceFactState.Available)?.value as? DeviceFactValue.Abi
    val uptimeVal = (snapshot.facts[DeviceFactId.Uptime] as? DeviceFactState.Available)?.value as? DeviceFactValue.Uptime

    val androidPrimary = androidVal?.let { "Android ${it.release}" } ?: fallbackFact(snapshot.facts[DeviceFactId.AndroidVersion])
    val androidSub = androidVal?.let { "API ${it.sdk}" } ?: "System release"

    val batteryPrimary = batteryVal?.let { "${it.levelPercent}%" } ?: fallbackFact(snapshot.facts[DeviceFactId.Battery])
    val batterySub = batteryVal?.let { if (it.charging) "Charging via cable" else "Discharging" }
    val batteryProgress = batteryVal?.let { it.levelPercent / 100f }

    val displayPrimary = resVal?.let { "${it.widthPx} × ${it.heightPx}" } ?: fallbackFact(snapshot.facts[DeviceFactId.Resolution])
    val displaySub = densityVal?.let { "${it.dpi} dpi density" } ?: "Screen geometry"

    val abiPrimary = abiVal?.value ?: fallbackFact(snapshot.facts[DeviceFactId.Abi])
    val uptimeSub = uptimeVal?.duration?.toComponents { d, h, m, _, _ ->
        if (d > 0) "Up ${d}d ${h}h" else "Up ${h}h ${m}m"
    } ?: "CPU architecture"

    if (wide) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SemanticStatTile(
                label = "Platform",
                value = androidPrimary,
                subtitle = androidSub,
                icon = Icons.Outlined.Android,
                tone = tones.emerald,
                modifier = Modifier.weight(1f),
            )
            SemanticStatTile(
                label = "Battery",
                value = batteryPrimary,
                subtitle = batterySub,
                progress = batteryProgress,
                icon = if (batteryVal?.charging == true) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                tone = tones.amber,
                modifier = Modifier.weight(1f),
            )
            SemanticStatTile(
                label = "Display",
                value = displayPrimary,
                subtitle = displaySub,
                icon = Icons.Outlined.AspectRatio,
                tone = tones.oceanSlate,
                modifier = Modifier.weight(1f),
            )
            SemanticStatTile(
                label = "ABI & Uptime",
                value = abiPrimary,
                subtitle = uptimeSub,
                icon = Icons.Outlined.Memory,
                tone = tones.heliotrope,
                monoValue = true,
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SemanticStatTile("Platform", androidPrimary, tones.emerald, Modifier.weight(1f), androidSub, Icons.Outlined.Android)
                SemanticStatTile(
                    "Battery",
                    batteryPrimary,
                    tones.amber,
                    Modifier.weight(1f),
                    batterySub,
                    if (batteryVal?.charging == true) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                    batteryProgress,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SemanticStatTile("Display", displayPrimary, tones.oceanSlate, Modifier.weight(1f), displaySub, Icons.Outlined.AspectRatio)
                SemanticStatTile("ABI & Uptime", abiPrimary, tones.heliotrope, Modifier.weight(1f), uptimeSub, Icons.Outlined.Memory, monoValue = true)
            }
        }
    }
}

private fun fallbackFact(state: DeviceFactState?): String = when (state) {
    null, DeviceFactState.Loading -> "…"
    is DeviceFactState.Unavailable -> "—"
    is DeviceFactState.Available -> state.value.toString()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CaptureCard(state: CaptureViewState, onIntent: (CaptureIntent) -> Unit) {
    val enabled = state.controlPolicy is ControlPolicy.Enabled && !state.isCapturing
    SectionCard(title = "Screenshot") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { onIntent(CaptureIntent.CaptureScreenshot) },
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
            ) {
                Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Capture")
            }
            FilledTonalButton(
                onClick = { onIntent(CaptureIntent.CaptureFullScreenshot) },
                enabled = enabled,
                shapes = ButtonDefaults.shapes(),
            ) {
                Icon(Icons.Rounded.Screenshot, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Full page")
            }
            StableBusySlot(busy = state.isCapturing, size = 36.dp, indicatorSize = 28.dp) {}
        }
        state.lastCapture?.let { last ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        last.displayPath,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.StartEllipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { onIntent(CaptureIntent.RevealLastCapture) },
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Icon(Icons.Outlined.FolderOpen, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Show")
                    }
                }
            }
        }
    }
}
