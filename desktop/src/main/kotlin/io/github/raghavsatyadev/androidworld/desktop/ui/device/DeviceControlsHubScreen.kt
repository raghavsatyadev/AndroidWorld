package io.github.raghavsatyadev.androidworld.desktop.ui.device

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsViewState
import io.github.raghavsatyadev.androidworld.core.application.remote.RemoteControlIntent
import io.github.raghavsatyadev.androidworld.core.application.remote.RemoteControlViewState
import io.github.raghavsatyadev.androidworld.core.domain.capture.CaptureLocation
import io.github.raghavsatyadev.androidworld.core.domain.devicecontext.ControlPolicy
import io.github.raghavsatyadev.androidworld.core.domain.foreground.ForegroundState
import io.github.raghavsatyadev.androidworld.core.domain.foreground.PackageDetails
import io.github.raghavsatyadev.androidworld.core.domain.foreground.ProcessInfo
import io.github.raghavsatyadev.androidworld.core.domain.packages.AppInfo
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.components.StableBusySlot
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import kotlin.time.Duration.Companion.minutes

/**
 * Secondary tab under Home ("Remote & Controls") housing the full D-pad remote, hardware keyboard,
 * detailed foreground-app lifecycle controls, and screenshot capture tools moved off the Hero Home.
 */
@Composable
fun DeviceControlsHubScreen(graph: AppGraph) {
    val facts by graph.deviceFacts.state.collectAsState()
    val currentAppVm = graph.currentApp
    val currentApp by currentAppVm.state.collectAsState()
    val remote by graph.remote.remote.state.collectAsState()
    val capture by graph.capture.state.collectAsState()

    DisposableEffect(currentAppVm, facts !is DeviceFactsViewState.NoDevice) {
        if (facts !is DeviceFactsViewState.NoDevice) {
            currentAppVm.setVisible(true)
            currentAppVm.setWindowFocused(true)
        }
        onDispose { currentAppVm.setVisible(false) }
    }

    DeviceControlsHubContent(
        hasDevice = facts !is DeviceFactsViewState.NoDevice,
        currentApp = currentApp,
        remote = remote,
        capture = capture,
        onRefreshCurrentApp = currentAppVm::refreshNow,
        onCurrentAppAction = currentAppVm::perform,
        onRemoteIntent = graph.remote.remote::handle,
        onCaptureIntent = graph.capture::handle,
    )
}

/** Stateless Remote & Controls hub preserving all power controls in a clean 2-column Bento layout. */
@Composable
fun DeviceControlsHubContent(
    hasDevice: Boolean,
    currentApp: CurrentAppViewState,
    remote: RemoteControlViewState,
    capture: CaptureViewState,
    onRefreshCurrentApp: () -> Unit,
    onCurrentAppAction: (CurrentAppAction, String) -> Unit,
    onRemoteIntent: (RemoteControlIntent) -> Unit,
    onCaptureIntent: (CaptureIntent) -> Unit,
) {
    if (!hasDevice) {
        EmptyState(
            "Connect a device to use Remote, Keyboard, and Foreground App controls.",
            icon = Icons.Outlined.PhoneAndroid,
        )
        return
    }

    val scrollState = rememberScrollState()
    ScrollbarBox(scrollState, Modifier.fillMaxSize()) { contentModifier ->
        BoxWithConstraints(contentModifier) {
            val wide = maxWidth >= 840.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = if (wide) Modifier.widthIn(max = 1320.dp).fillMaxWidth() else Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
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
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CaptureCard(state: CaptureViewState, onIntent: (CaptureIntent) -> Unit) {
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

@Preview(name = "Device Controls Hub Light", widthDp = 1200, heightDp = 820)
@Composable
private fun DeviceControlsHubLightPreview() {
    DeviceControlsHubPreview(dark = false)
}

@Preview(name = "Device Controls Hub Dark", widthDp = 1200, heightDp = 820)
@Composable
private fun DeviceControlsHubDarkPreview() {
    DeviceControlsHubPreview(dark = true)
}

@Composable
private fun DeviceControlsHubPreview(dark: Boolean) {
    val fg = ForegroundState.App(packageName = "com.example.shop.debug", activity = ".checkout.CheckoutActivity")
    PreviewSurface(dark = dark) {
        DeviceControlsHubContent(
            hasDevice = true,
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
            onRefreshCurrentApp = {},
            onCurrentAppAction = { _, _ -> },
            onRemoteIntent = {},
            onCaptureIntent = {},
        )
    }
}
