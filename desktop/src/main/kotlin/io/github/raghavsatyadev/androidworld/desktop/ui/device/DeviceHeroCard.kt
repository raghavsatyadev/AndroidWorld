package io.github.raghavsatyadev.androidworld.desktop.ui.device

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarPresentation
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsIntent
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsViewState
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactId
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactState
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactValue
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactsSnapshot
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.text.countLabel
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.HowToInstallLink
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.AuroraShape
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.aurora

/** Active device Borealis hero card with aurora, inline spec chips, and primary actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActiveDeviceHeroCard(
  facts: DeviceFactsViewState,
  deviceBar: DeviceBarViewState,
  mcpStatus: McpStatus,
  missingAdb: Boolean,
  onFactsIntent: (DeviceFactsIntent) -> Unit,
  onRefreshDevices: () -> Unit,
  onPairWifi: () -> Unit,
  onOpenMirror: () -> Unit,
  onScreenshot: () -> Unit,
  onMcpAction: () -> Unit,
  onReplayOnboarding: () -> Unit,
  onCommandCopied: () -> Unit,
) {
  val scheme = MaterialTheme.colorScheme
  val emerald = LocalSemanticColors.current.emerald
  val onlineDevice = (deviceBar.bar as? DeviceBarPresentation.Online)?.device
  val activeDevice = onlineDevice?.takeIf { facts !is DeviceFactsViewState.NoDevice }
  val snapshot =
    when (facts) {
      is DeviceFactsViewState.Connected -> facts.snapshot
      is DeviceFactsViewState.Partial -> facts.snapshot
      else -> null
    }
  val isOnline = activeDevice != null
  val heroHue =
    when {
      isOnline -> EnergyHue.Emerald
      missingAdb -> EnergyHue.Coral
      else -> EnergyHue.Cobalt
    }
  val auroraTime = remember { mutableFloatStateOf(0f) }

  GlassPanel(
    shape = MaterialTheme.shapes.extraLarge,
    hue = heroHue,
    glow = { if (isOnline) 0.55f else 0.30f },
    modifier = Modifier.fillMaxWidth(),
  ) {
    Box(
      Modifier.fillMaxWidth()
        .aurora(
          hue = { heroHue },
          shape = AuroraShape.HORIZON,
          time = auroraTime,
          gain = { if (isOnline) 0.45f else 0.25f },
        )
    ) {
      Column(
        modifier = Modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          EnergyBadge(hue = heroHue) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = if (isOnline) Icons.Outlined.PhoneAndroid else Icons.Outlined.Wifi,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text =
                  when {
                    isOnline -> "Connected"
                    missingAdb -> "ADB missing"
                    deviceBar.picker.items.isNotEmpty() -> "Select a device"
                    else -> "No device connected"
                  },
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
          Spacer(Modifier.weight(1f))
          if (snapshot != null) {
            IconTooltip("Copy device report") {
              EnergyIconButton(
                onClick = { onFactsIntent(DeviceFactsIntent.CopyReport) },
                hue = EnergyHue.Cobalt,
              ) {
                Icon(Icons.Outlined.ContentCopy, "Copy report")
              }
            }
          }
          IconTooltip("Refresh") {
            EnergyIconButton(
              onClick = {
                onRefreshDevices()
                if (snapshot != null) onFactsIntent(DeviceFactsIntent.Refresh)
              },
              hue = EnergyHue.Cobalt,
            ) {
              Icon(Icons.Outlined.Refresh, "Refresh")
            }
          }
        }

        if (activeDevice != null) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = activeDevice.displayName,
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = activeDevice.serial.value,
              style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AppMonoFontFamily),
              color = scheme.onSurfaceVariant,
            )
          }

          if (snapshot != null) {
            InlineDeviceSpecs(snapshot)
          } else if (facts is DeviceFactsViewState.Loading) {
            EnergyOpenRing(hue = heroHue, size = 32.dp)
          }
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text =
                if (missingAdb) "ADB was not found on this machine"
                else "Connect an Android device to begin",
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text =
                if (missingAdb) {
                  "Install Android Platform Tools or configure the adb path in Settings."
                } else {
                  "Plug in a phone with USB debugging enabled, pair over Wi-Fi, or launch an emulator."
                },
              style = MaterialTheme.typography.bodyMedium,
              color = scheme.onSurfaceVariant,
            )
            if (missingAdb) {
              HowToInstallLink(tool = ToolId.Adb, onCommandCopied = onCommandCopied)
            }
          }
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          itemVerticalAlignment = Alignment.CenterVertically,
        ) {
          if (isOnline) {
            EnergyButton(onClick = onOpenMirror, hue = EnergyHue.Aqua) {
              Icon(Icons.Outlined.ScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Launch Live Mirror")
            }
            EnergySecondaryButton(onClick = onScreenshot, hue = EnergyHue.Cobalt) {
              Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Quick Screenshot")
            }
          } else {
            EnergyButton(onClick = onRefreshDevices, hue = EnergyHue.Cobalt) {
              Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Refresh devices")
            }
            EnergySecondaryButton(onClick = onPairWifi, hue = EnergyHue.Aqua) {
              Icon(Icons.Outlined.Wifi, null, Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Pair over Wi-Fi")
            }
            EnergyGhostButton(onClick = onReplayOnboarding) { Text("Setup guide") }
          }
          EnergySecondaryButton(onClick = onMcpAction, hue = EnergyHue.Emerald) {
            Icon(
              if (mcpStatus.running) Icons.Outlined.ContentCopy else Icons.Outlined.Hub,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(if (mcpStatus.running) "Copy MCP JSON" else "Enable MCP Server")
          }
        }

        if (mcpStatus.running) {
          Text(
            text =
              "MCP active at ${mcpStatus.url} · ${countLabel(mcpStatus.toolCount, "tool")} · ${mcpStatus.sessions.size} connected",
            style =
              MaterialTheme.typography.bodySmall.copy(
                fontFamily = AppMonoFontFamily,
                fontFeatureSettings = "tnum",
              ),
            color = emerald.accent,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineDeviceSpecs(snapshot: DeviceFactsSnapshot) {
  val androidVal =
    (snapshot.facts[DeviceFactId.AndroidVersion] as? DeviceFactState.Available)?.value
      as? DeviceFactValue.AndroidVersion
  val batteryVal =
    (snapshot.facts[DeviceFactId.Battery] as? DeviceFactState.Available)?.value
      as? DeviceFactValue.Battery
  val resVal =
    (snapshot.facts[DeviceFactId.Resolution] as? DeviceFactState.Available)?.value
      as? DeviceFactValue.Resolution

  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    androidVal?.let { SpecChip(Icons.Outlined.Android, "Android ${it.release} (API ${it.sdk})") }
    resVal?.let { SpecChip(Icons.Outlined.AspectRatio, "${it.widthPx} × ${it.heightPx}") }
    batteryVal?.let {
      SpecChip(
        if (it.charging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
        "${it.levelPercent}%" + if (it.charging) " charging" else "",
      )
    }
  }
}

@Composable
private fun SpecChip(icon: ImageVector, label: String) {
  GlassPanel(shape = CircleShape) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        icon,
        contentDescription = null,
        modifier = Modifier.size(15.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
