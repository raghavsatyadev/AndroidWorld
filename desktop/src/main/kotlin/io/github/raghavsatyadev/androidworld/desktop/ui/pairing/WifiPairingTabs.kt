package io.github.raghavsatyadev.androidworld.desktop.ui.pairing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.wifi.MdnsDiscoveryState
import io.github.raghavsatyadev.androidworld.core.application.wifi.WifiPairStep
import io.github.raghavsatyadev.androidworld.core.domain.wifi.MdnsService
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiEndpoint
import io.github.raghavsatyadev.androidworld.core.domain.wifi.displayLabel
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily

private val WifiPairStep.isBusy: Boolean
    get() = this is WifiPairStep.Pairing || this is WifiPairStep.Connecting

@Composable
internal fun BusyRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LoadingIndicator(modifier = Modifier.size(16.dp))
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Pairing / connecting progress and the terminal result line shared by both tabs. */
@Composable
internal fun PairStatus(
    step: WifiPairStep,
    onConnectManual: (endpointOrPort: String, fallbackHost: String) -> Unit = { _, _ -> },
) {
    when (step) {
        is WifiPairStep.Pairing -> BusyRow("Pairing with ${step.endpoint}…")
        WifiPairStep.Connecting -> BusyRow("Connecting…")
        is WifiPairStep.PairedNeedsConnect -> PairedNeedsConnectSection(step, onConnectManual)
        is WifiPairStep.Done -> Text(step.message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        is WifiPairStep.Failed -> Text(step.reason, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        else -> Unit
    }
}

@Composable
private fun PairedNeedsConnectSection(
    step: WifiPairStep.PairedNeedsConnect,
    onConnectManual: (endpointOrPort: String, fallbackHost: String) -> Unit,
) {
    var portOrEndpoint by remember(step.host) { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(step.message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        BusyRow("Still watching Wi-Fi for connect port…")
        OutlinedTextField(
            value = portOrEndpoint,
            onValueChange = { portOrEndpoint = it },
            label = { Text("Connect port (or IP:port)") },
            placeholder = { Text("39905 or ${step.host}:39905") },
            supportingText = { Text("Shown under IP address & Port on the Wireless debugging screen") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onConnectManual(portOrEndpoint.trim(), step.host) },
            enabled = portOrEndpoint.isNotBlank(),
            modifier = Modifier.align(Alignment.End),
        ) {
            Text("Connect")
        }
    }
}

@Composable
internal fun QrTabContent(
    step: WifiPairStep,
    discovery: MdnsDiscoveryState,
    onStartQr: () -> Unit,
    onConnectManual: (endpointOrPort: String, fallbackHost: String) -> Unit = { _, _ -> },
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (step) {
            is WifiPairStep.WaitingForScan -> {
                // Always a white card with a quiet zone: phone cameras can't read a QR on a dark background.
                Surface(color = Color.White, shape = RoundedCornerShape(20.dp), shadowElevation = 1.dp) {
                    QrCode(text = step.qrPayload, modifier = Modifier.padding(16.dp).size(224.dp))
                }
                Text(
                    text =
                        "On the phone: Developer options > Wireless debugging > Pair device with QR code, " +
                            "then scan this code. The phone and this computer must be on the same Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BusyRow("Waiting for the phone to scan… (${step.polls} checks)")
                if (discovery.mdnsAvailable == false) {
                    Text(
                        text = "Wi-Fi discovery (mDNS) isn't responding. Check that adb is running, the firewall allows mDNS (UDP 5353), and the phone is on the same network.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedButton(onClick = onStartQr) { Text("New QR code") }
            }
            is WifiPairStep.Failed -> {
                PairStatus(step)
                Button(onClick = onStartQr) { Text("Try again") }
            }
            WifiPairStep.Idle -> Button(onClick = onStartQr) { Text("Show QR code") }
            else -> PairStatus(step, onConnectManual)
        }
    }
}

@Composable
internal fun PairingCodeTabContent(
    step: WifiPairStep,
    discovery: MdnsDiscoveryState,
    onPair: (pairingEndpoint: String, code: String, connectEndpoint: String) -> Unit,
    onConnectManual: (endpointOrPort: String, fallbackHost: String) -> Unit = { _, _ -> },
) {
    var pairingEndpoint by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var connectEndpoint by remember { mutableStateOf("") }
    var showConnectField by remember { mutableStateOf(false) }
    var autoFilled by remember { mutableStateOf("") }

    // Fill the address for the user when exactly one phone is in pairing mode and they haven't typed their own.
    val found = discovery.pairingServices
    LaunchedEffect(found) {
        val only = found.singleOrNull()?.endpoint?.render() ?: return@LaunchedEffect
        if (pairingEndpoint.isBlank() || pairingEndpoint == autoFilled) {
            pairingEndpoint = only
            autoFilled = only
        }
    }

    val busy = step.isBusy
    val hasTarget = pairingEndpoint.isNotBlank() || found.size == 1
    val canPair = code.trim().length == 6 && hasTarget && !busy
    val submit = {
        onPair(pairingEndpoint.trim(), code.trim(), if (showConnectField) connectEndpoint.trim() else "")
        code = ""
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "On the phone: Developer options > Wireless debugging > Pair device with pairing code.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PairingDevicesSection(
            discovery = discovery,
            selectedEndpoint = pairingEndpoint.trim(),
            onSelect = {
                pairingEndpoint = it.endpoint.render()
                autoFilled = ""
            },
        )

        OutlinedTextField(
            value = code,
            onValueChange = { code = it.filter(Char::isDigit).take(6) },
            label = { Text("Wi-Fi pairing code") },
            placeholder = { Text("6 digits") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = pairingEndpoint,
            onValueChange = { pairingEndpoint = it },
            label = { Text("IP address & port (or port only)") },
            placeholder = { Text("192.168.1.20:41235") },
            supportingText = {
                val auto = autoFilled.takeIf { it.isNotEmpty() && it == pairingEndpoint }
                Text(if (auto != null) "Auto-detected: $auto" else "Auto-filled when found on Wi-Fi, or enter port / IP:port")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (showConnectField) {
            OutlinedTextField(
                value = connectEndpoint,
                onValueChange = { connectEndpoint = it },
                label = { Text("Connect address (optional)") },
                placeholder = { Text("Auto-detect after pairing") },
                supportingText = { Text("Shown on the Wireless debugging screen") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = {
                showConnectField = !showConnectField
                if (!showConnectField) connectEndpoint = ""
            }) {
                Text(if (showConnectField) "Auto-detect connect address" else "Set connect address manually")
            }
            Button(onClick = { submit() }, enabled = canPair) { Text("Pair") }
        }

        PairStatus(step, onConnectManual)
    }
}

@Composable
private fun PairingDevicesSection(
    discovery: MdnsDiscoveryState,
    selectedEndpoint: String,
    onSelect: (MdnsService) -> Unit,
) {
    val found = discovery.pairingServices
    when {
        found.isNotEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Phones in pairing mode", style = MaterialTheme.typography.labelLarge)
            found.forEach { service ->
                DeviceRow(
                    service = service,
                    selected = selectedEndpoint == service.endpoint.render(),
                    onClick = { onSelect(service) },
                )
            }
        }
        discovery.mdnsAvailable == false -> Text(
            text = "Wi-Fi discovery (mDNS) isn't available, so enter the phone's IP:port manually.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        discovery.isScanning -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LoadingIndicator(modifier = Modifier.size(16.dp))
            Text(
                text = "Scanning Wi-Fi for phones in pairing mode…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DeviceRow(service: MdnsService, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(service.endpoint.render(), style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AppMonoFontFamily))
            Text(
                service.displayLabel(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Already-paired phones advertising `_adb-tls-connect._tcp`: one click runs `adb connect`. */
@Composable
internal fun NearbyPairedDevices(
    services: List<MdnsService>,
    enabled: Boolean,
    onConnect: (WifiEndpoint) -> Unit,
) {
    if (services.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Nearby paired devices", style = MaterialTheme.typography.labelLarge)
        services.forEach { service ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(service.displayLabel(), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    Text(
                        service.endpoint.render(),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(onClick = { onConnect(service.endpoint) }, enabled = enabled) { Text("Connect") }
            }
        }
    }
}
