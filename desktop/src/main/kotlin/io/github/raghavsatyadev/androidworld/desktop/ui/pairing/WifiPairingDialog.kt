package io.github.raghavsatyadev.androidworld.desktop.ui.pairing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.wifi.MdnsDiscoveryState
import io.github.raghavsatyadev.androidworld.core.application.wifi.QrPairingIntent
import io.github.raghavsatyadev.androidworld.core.application.wifi.WifiPairStep
import io.github.raghavsatyadev.androidworld.core.domain.wifi.MdnsService
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiEndpoint
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiEndpointResult
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

@Composable
fun WifiPairingDialogHost(graph: AppGraph) {
    var open by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(0) }
    val pairing = graph.remote.pairing
    val step by pairing.state.collectAsState()
    val discovery by pairing.discovery.collectAsState()

    LaunchedEffect(Unit) {
        graph.deviceBar.pairOverWifiRequests.collect {
            selectedTab = 0
            open = true
            graph.remote.pairing.handle(QrPairingIntent.StartQr)
        }
    }

    if (!open) return

    val close: () -> Unit = {
        pairing.handle(QrPairingIntent.StopDiscovery)
        if (step !is WifiPairStep.Done) {
            pairing.handle(QrPairingIntent.Cancel)
        }
        open = false
    }

    WifiPairingDialogContent(
        selectedTab = selectedTab,
        onSelectTab = { tab ->
            if (selectedTab != tab) {
                selectedTab = tab
                // StartDiscovery cancels a running QR scan; StartQr stops the separate discovery poller.
                pairing.handle(if (tab == 0) QrPairingIntent.StartQr else QrPairingIntent.StartDiscovery)
            }
        },
        step = step,
        discovery = discovery,
        onStartQr = { pairing.handle(QrPairingIntent.StartQr) },
        onConnectDiscovered = { pairing.handle(QrPairingIntent.ConnectDiscovered(it)) },
        onConnectManual = { endpointOrPort, fallbackHost ->
            pairing.handle(QrPairingIntent.ConnectManual(endpointOrPort, fallbackHost))
        },
        onPair = { pairingEndpoint, code, connectEndpoint ->
            pairing.handle(
                QrPairingIntent.PairWithCode(
                    pairingEndpoint = pairingEndpoint,
                    code = code,
                    connectEndpoint = connectEndpoint,
                ),
            )
        },
        onClose = close,
    )
}

/** Stateless Wi-Fi pairing dialog body for QR and manual pairing-code flows. */
@Composable
fun WifiPairingDialogContent(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    step: WifiPairStep,
    discovery: MdnsDiscoveryState,
    onStartQr: () -> Unit,
    onConnectDiscovered: (WifiEndpoint) -> Unit,
    onConnectManual: (endpointOrPort: String, fallbackHost: String) -> Unit = { _, _ -> },
    onPair: (pairingEndpoint: String, code: String, connectEndpoint: String) -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Pair device over Wi-Fi") },
        confirmButton = {
            TextButton(onClick = onClose) {
                Text("Close")
            }
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .width(420.dp)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { onSelectTab(0) },
                        text = { Text("QR code") },
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { onSelectTab(1) },
                        text = { Text("Pairing code") },
                    )
                }

                if (selectedTab == 0) {
                    QrTabContent(step = step, discovery = discovery, onStartQr = onStartQr, onConnectManual = onConnectManual)
                } else {
                    PairingCodeTabContent(step = step, discovery = discovery, onPair = onPair, onConnectManual = onConnectManual)
                }

                NearbyPairedDevices(
                    services = discovery.connectServices,
                    enabled = step !is WifiPairStep.Pairing && step !is WifiPairStep.Connecting,
                    onConnect = onConnectDiscovered,
                )
            }
        },
    )
}

private fun previewService(name: String, type: String, endpoint: String) =
    MdnsService(name, type, (WifiEndpoint.parse(endpoint) as WifiEndpointResult.Valid).endpoint)

private val previewDiscovery = MdnsDiscoveryState(
    mdnsAvailable = true,
    pairingServices = listOf(previewService("adb-RZCY209TK4L-aB3xYz", "_adb-tls-pairing._tcp", "192.168.1.20:41235")),
    connectServices = listOf(previewService("adb-RZCY209TK4L", "_adb-tls-connect._tcp", "192.168.1.37:39905")),
    isScanning = true,
)

@Preview(name = "WifiPairing QR Light", widthDp = 640, heightDp = 760)
@Composable
private fun WifiPairingQrLightPreview() {
    PreviewSurface(dark = false) {
        WifiPairingDialogContent(
            selectedTab = 0,
            onSelectTab = {},
            step = WifiPairStep.WaitingForScan(
                qrPayload = "WIFI:T:ADB;S:studio-demo-1234;P:987654;;",
                serviceName = "studio-demo-1234",
                polls = 3,
            ),
            discovery = MdnsDiscoveryState(mdnsAvailable = true, connectServices = previewDiscovery.connectServices),
            onStartQr = {},
            onConnectDiscovered = {},
            onPair = { _, _, _ -> },
            onClose = {},
        )
    }
}

@Preview(name = "WifiPairing Code Dark (scanning)", widthDp = 640, heightDp = 560)
@Composable
private fun WifiPairingCodeScanningDarkPreview() {
    PreviewSurface(dark = true) {
        WifiPairingDialogContent(
            selectedTab = 1,
            onSelectTab = {},
            step = WifiPairStep.Idle,
            discovery = MdnsDiscoveryState(mdnsAvailable = true, isScanning = true),
            onStartQr = {},
            onConnectDiscovered = {},
            onPair = { _, _, _ -> },
            onClose = {},
        )
    }
}

@Preview(name = "WifiPairing Code Dark (devices found)", widthDp = 640, heightDp = 760)
@Composable
private fun WifiPairingCodeFoundDarkPreview() {
    PreviewSurface(dark = true) {
        WifiPairingDialogContent(
            selectedTab = 1,
            onSelectTab = {},
            step = WifiPairStep.Idle,
            discovery = previewDiscovery,
            onStartQr = {},
            onConnectDiscovered = {},
            onPair = { _, _, _ -> },
            onClose = {},
        )
    }
}
