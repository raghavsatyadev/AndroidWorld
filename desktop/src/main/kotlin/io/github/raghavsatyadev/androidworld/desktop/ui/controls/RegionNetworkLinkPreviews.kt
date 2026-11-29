package io.github.raghavsatyadev.androidworld.desktop.ui.controls

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.DeepLinkLauncherState
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.HandlersState
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.LinkHandlers
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.RecentDeviceLink
import io.github.raghavsatyadev.androidworld.core.application.locale.DeviceLocaleState
import io.github.raghavsatyadev.androidworld.core.application.locale.LocaleViewState
import io.github.raghavsatyadev.androidworld.core.application.locale.LocationViewState
import io.github.raghavsatyadev.androidworld.core.application.network.NetworkThrottleViewState
import io.github.raghavsatyadev.androidworld.core.application.network.ProxyViewState
import io.github.raghavsatyadev.androidworld.core.application.network.ThrottleAvailability
import io.github.raghavsatyadev.androidworld.core.domain.location.GeoPoint
import io.github.raghavsatyadev.androidworld.core.domain.network.NetworkInterfaceCandidate
import io.github.raghavsatyadev.androidworld.core.domain.network.NetworkThrottle
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyEndpoint
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyHost
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyHostResult
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyPort
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyPortResult
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyReadState
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleLocaleState = LocaleViewState(
    locale = DeviceLocaleState(current = "ar-XB", original = "en-US"),
    loading = false,
)

private val sampleLocationState = LocationViewState(
    emulator = true,
    current = "Tokyo" to GeoPoint.of(35.6762, 139.6503)!!,
)

private val sampleEndpoint = ProxyEndpoint(
    host = (ProxyHost.parse("192.168.1.42") as ProxyHostResult.Valid).host,
    port = (ProxyPort.parse(8888) as ProxyPortResult.Valid).port,
)

private val sampleProxyState = ProxyViewState(
    serial = PreviewFixtures.pixelSerial,
    readState = ProxyReadState.Active(sampleEndpoint),
    isDeviceEligible = true,
    hostInput = "192.168.1.42",
    portInput = "8888",
    recents = listOf(sampleEndpoint),
    ipChoices = listOf(
        NetworkInterfaceCandidate("wlan0", "Wi-Fi", "192.168.1.42", isUp = true, isLoopback = false),
    ),
)

private val sampleThrottleState = NetworkThrottleViewState(
    availability = ThrottleAvailability.Emulator,
    current = NetworkThrottle.Lte,
)

private val sampleDeepLinkState = DeepLinkLauncherState(
    serial = PreviewFixtures.pixelSerial,
    uri = "myapp://product/42?ref=home",
    packageName = "com.example.shop.debug",
    coldStart = true,
    handlers = HandlersState.Ready(
        LinkHandlers.OpensDirectly(
            handler = "com.example.shop.debug/.ProductActivity",
            matches = listOf("com.example.shop.debug/.ProductActivity"),
        ),
    ),
    preview = "adb -s emulator-5554 shell am start -S -a android.intent.action.VIEW -d \"myapp://product/42?ref=home\" com.example.shop.debug",
    terminalCommand = "adb -s emulator-5554 shell am start -S -a android.intent.action.VIEW -d \"myapp://product/42?ref=home\" com.example.shop.debug",
    history = listOf(
        RecentDeviceLink("myapp://product/42?ref=home", "com.example.shop.debug", 1_764_410_000_000L, "com.example.shop.debug"),
        RecentDeviceLink("https://shop.example.com/cart", "", 1_764_390_000_000L, "com.example.shop.debug"),
    ),
)

@Preview(name = "Region Light", widthDp = 1040, heightDp = 960)
@Composable
fun RegionScreenLightPreview() {
    PreviewSurface(dark = false) {
        RegionScreenContent(
            eligible = true,
            locale = sampleLocaleState,
            location = sampleLocationState,
            onLocaleIntent = {},
            onLocationIntent = {},
        )
    }
}

@Preview(name = "Region Dark", widthDp = 1040, heightDp = 960)
@Composable
fun RegionScreenDarkPreview() {
    PreviewSurface(dark = true) {
        RegionScreenContent(
            eligible = true,
            locale = sampleLocaleState,
            location = sampleLocationState,
            onLocaleIntent = {},
            onLocationIntent = {},
        )
    }
}

@Preview(name = "Network Light", widthDp = 1040, heightDp = 920)
@Composable
fun NetworkScreenLightPreview() {
    PreviewSurface(dark = false) {
        NetworkScreenContent(
            eligible = true,
            proxy = sampleProxyState,
            throttle = sampleThrottleState,
            onProxyIntent = {},
            onThrottleIntent = {},
        )
    }
}

@Preview(name = "Network Dark", widthDp = 1040, heightDp = 920)
@Composable
fun NetworkScreenDarkPreview() {
    PreviewSurface(dark = true) {
        NetworkScreenContent(
            eligible = true,
            proxy = sampleProxyState,
            throttle = sampleThrottleState,
            onProxyIntent = {},
            onThrottleIntent = {},
        )
    }
}

@Preview(name = "Links Light", widthDp = 1040, heightDp = 820)
@Composable
fun LinkLauncherScreenLightPreview() {
    PreviewSurface(dark = false) {
        LinkLauncherScreenContent(
            eligible = true,
            state = sampleDeepLinkState,
            onIntent = {},
            onCopy = { _, _ -> },
        )
    }
}

@Preview(name = "Links Dark", widthDp = 1040, heightDp = 820)
@Composable
fun LinkLauncherScreenDarkPreview() {
    PreviewSurface(dark = true) {
        LinkLauncherScreenContent(
            eligible = true,
            state = sampleDeepLinkState,
            onIntent = {},
            onCopy = { _, _ -> },
        )
    }
}
