package io.github.raghavsatyadev.androidworld.desktop.ui.pairing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.wifi.MdnsDiscoveryState
import io.github.raghavsatyadev.androidworld.core.application.wifi.WifiPairStep
import io.github.raghavsatyadev.androidworld.core.domain.wifi.MdnsService
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiEndpoint
import io.github.raghavsatyadev.androidworld.core.domain.wifi.displayLabel
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel

private val WifiPairStep.isBusy: Boolean
  get() = this is WifiPairStep.Pairing || this is WifiPairStep.Connecting

@Composable
internal fun BusyRow(text: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    EnergyOpenRing(hue = EnergyHue.Aqua, size = 16.dp)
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
    is WifiPairStep.Done ->
      Text(step.message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
    is WifiPairStep.Failed ->
      Text(step.reason, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    else -> Unit
  }
}

@Composable
private fun PairedNeedsConnectSection(
  step: WifiPairStep.PairedNeedsConnect,
  onConnectManual: (endpointOrPort: String, fallbackHost: String) -> Unit,
) {
  var portOrEndpoint by remember(step.host) { mutableStateOf("") }
  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(step.message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
    BusyRow("Still watching Wi-Fi for connect port…")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      EnergyTextField(
        value = portOrEndpoint,
        onValueChange = { portOrEndpoint = it },
        placeholder = "Connect port (39905 or ${step.host}:39905)",
        singleLine = true,
        hue = EnergyHue.Aqua,
        modifier = Modifier.fillMaxWidth(),
      )
      Text(
        "Shown under IP address & Port on the Wireless debugging screen",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    EnergyButton(
      onClick = { onConnectManual(portOrEndpoint.trim(), step.host) },
      enabled = portOrEndpoint.isNotBlank(),
      hue = EnergyHue.Aqua,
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
        // Always a white quiet zone: phone cameras cannot read a QR on a dark background.
        Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White)) {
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
            text =
              "Wi-Fi discovery (mDNS) isn't responding. Check that adb is running, the firewall allows mDNS (UDP 5353), and the phone is on the same network.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
        EnergySecondaryButton(onClick = onStartQr, hue = EnergyHue.Aqua) { Text("New QR code") }
      }
      is WifiPairStep.Failed -> {
        PairStatus(step)
        EnergyButton(onClick = onStartQr, hue = EnergyHue.Aqua) { Text("Try again") }
      }
      WifiPairStep.Idle ->
        EnergyButton(onClick = onStartQr, hue = EnergyHue.Aqua) { Text("Show QR code") }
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

  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

    EnergyTextField(
      value = code,
      onValueChange = { code = it.filter(Char::isDigit).take(6) },
      placeholder = "Wi-Fi pairing code (6 digits)",
      singleLine = true,
      hue = EnergyHue.Aqua,
      modifier = Modifier.fillMaxWidth(),
    )

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      EnergyTextField(
        value = pairingEndpoint,
        onValueChange = { pairingEndpoint = it },
        placeholder = "IP address & port (e.g. 192.168.1.20:41235)",
        singleLine = true,
        hue = EnergyHue.Aqua,
        modifier = Modifier.fillMaxWidth(),
      )
      val auto = autoFilled.takeIf { it.isNotEmpty() && it == pairingEndpoint }
      Text(
        if (auto != null) "Auto-detected: $auto"
        else "Auto-filled when found on Wi-Fi, or enter port / IP:port",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    if (showConnectField) {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EnergyTextField(
          value = connectEndpoint,
          onValueChange = { connectEndpoint = it },
          placeholder = "Connect address (optional)",
          singleLine = true,
          hue = EnergyHue.Aqua,
          modifier = Modifier.fillMaxWidth(),
        )
        Text(
          "Shown on the Wireless debugging screen",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      EnergyGhostButton(
        onClick = {
          showConnectField = !showConnectField
          if (!showConnectField) connectEndpoint = ""
        },
      ) {
        Text(if (showConnectField) "Auto-detect connect address" else "Set connect address manually")
      }
      EnergyButton(onClick = { submit() }, enabled = canPair, hue = EnergyHue.Aqua) { Text("Pair") }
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
    found.isNotEmpty() ->
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Phones in pairing mode", style = MaterialTheme.typography.labelLarge)
        found.forEach { service ->
          DeviceRow(
            service = service,
            selected = selectedEndpoint == service.endpoint.render(),
            onClick = { onSelect(service) },
          )
        }
      }
    discovery.mdnsAvailable == false ->
      Text(
        text = "Wi-Fi discovery (mDNS) isn't available, so enter the phone's IP:port manually.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    discovery.isScanning ->
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        EnergyOpenRing(hue = EnergyHue.Aqua, size = 16.dp)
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
  GlassPanel(
    shape = MaterialTheme.shapes.medium,
    hue = if (selected) EnergyHue.Aqua else null,
    glow = { if (selected) 0.45f else 0f },
    modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick),
  ) {
    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
      Text(
        service.endpoint.render(),
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AppMonoFontFamily),
      )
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
        EnergySecondaryButton(
          onClick = { onConnect(service.endpoint) },
          enabled = enabled,
          hue = EnergyHue.Aqua,
        ) {
          Text("Connect")
        }
      }
    }
  }
}
