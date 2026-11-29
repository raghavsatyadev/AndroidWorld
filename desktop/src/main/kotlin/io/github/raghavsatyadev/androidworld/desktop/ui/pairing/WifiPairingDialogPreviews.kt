package io.github.raghavsatyadev.androidworld.desktop.ui.pairing

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.wifi.WifiPairStep
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

@Preview(name = "WifiPairing QR Light", widthDp = 640, heightDp = 560)
@Composable
fun WifiPairingQrLightPreview() {
    PreviewSurface(dark = false) {
        WifiPairingDialogContent(
            selectedTab = 0,
            onSelectTab = {},
            step = WifiPairStep.WaitingForScan(
                qrPayload = "WIFI:T:ADB;S:studio-demo-1234;P:987654;;",
                serviceName = "studio-demo-1234",
                polls = 3,
            ),
            onStartQr = {},
            onPair = { _, _, _ -> },
            onClose = {},
        )
    }
}

@Preview(name = "WifiPairing Code Dark", widthDp = 640, heightDp = 560)
@Composable
fun WifiPairingCodeDarkPreview() {
    PreviewSurface(dark = true) {
        WifiPairingDialogContent(
            selectedTab = 1,
            onSelectTab = {},
            step = WifiPairStep.Idle,
            onStartQr = {},
            onPair = { _, _, _ -> },
            onClose = {},
        )
    }
}
