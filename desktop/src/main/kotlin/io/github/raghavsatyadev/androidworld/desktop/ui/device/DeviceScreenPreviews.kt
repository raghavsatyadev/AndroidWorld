package io.github.raghavsatyadev.androidworld.desktop.ui.device

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.capture.CaptureViewState
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppDisplay
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppSnapshot
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppViewState
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsViewState
import io.github.raghavsatyadev.androidworld.core.application.remote.RemoteControlViewState
import io.github.raghavsatyadev.androidworld.core.domain.capture.CaptureLocation
import io.github.raghavsatyadev.androidworld.core.domain.devicecontext.ControlPolicy
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactId
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactState
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactValue
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactsSnapshot
import io.github.raghavsatyadev.androidworld.core.domain.foreground.ForegroundState
import io.github.raghavsatyadev.androidworld.core.domain.foreground.PackageDetails
import io.github.raghavsatyadev.androidworld.core.domain.foreground.ProcessInfo
import io.github.raghavsatyadev.androidworld.core.domain.packages.AppInfo
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

private val sampleFactsState = DeviceFactsViewState.Connected(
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
)

private val sampleForegroundApp = ForegroundState.App(
    packageName = "com.example.shop.debug",
    activity = ".checkout.CheckoutActivity",
)

private val sampleCurrentAppState = CurrentAppViewState(
    display = CurrentAppDisplay.App(
        snapshot = CurrentAppSnapshot(
            foreground = sampleForegroundApp,
            details = PackageDetails(
                versionName = "2.4.0-debug",
                versionCode = 20400L,
                minSdk = 26,
                targetSdk = 35,
                debuggable = true,
                system = false,
                runtimePermissions = emptyList(),
            ),
            process = ProcessInfo(pid = 14820, runningFor = 18.minutes),
            info = AppInfo(
                packageName = "com.example.shop.debug",
                label = "Sample Shop",
                isDebuggable = true,
                icon = null,
            ),
        ),
        app = sampleForegroundApp,
        killed = false,
    ),
    deviceOnline = true,
)

private val sampleRemoteState = RemoteControlViewState(enabled = true)

private val sampleCaptureState = CaptureViewState(
    controlPolicy = ControlPolicy.Enabled,
    isCapturing = false,
    lastCapture = CaptureLocation("C:\\Users\\Raghav\\Pictures\\AndroidWorld\\pixel-20261129.png"),
)

@Preview(name = "Device Light", widthDp = 1100, heightDp = 1100)
@Composable
fun DeviceScreenLightPreview() {
    PreviewSurface(dark = false) {
        DeviceScreenContent(
            facts = sampleFactsState,
            hasKnownDevices = true,
            missingAdb = false,
            currentApp = sampleCurrentAppState,
            remote = sampleRemoteState,
            capture = sampleCaptureState,
            onFactsIntent = {},
            onRefreshCurrentApp = {},
            onCurrentAppAction = { _, _ -> },
            onRemoteIntent = {},
            onCaptureIntent = {},
        )
    }
}

@Preview(name = "Device Dark", widthDp = 1100, heightDp = 1100)
@Composable
fun DeviceScreenDarkPreview() {
    PreviewSurface(dark = true) {
        DeviceScreenContent(
            facts = sampleFactsState,
            hasKnownDevices = true,
            missingAdb = false,
            currentApp = sampleCurrentAppState,
            remote = sampleRemoteState,
            capture = sampleCaptureState,
            onFactsIntent = {},
            onRefreshCurrentApp = {},
            onCurrentAppAction = { _, _ -> },
            onRemoteIntent = {},
            onCaptureIntent = {},
        )
    }
}
