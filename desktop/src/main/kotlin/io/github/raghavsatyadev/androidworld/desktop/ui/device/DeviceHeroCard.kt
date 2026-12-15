package io.github.raghavsatyadev.androidworld.desktop.ui.device

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.outlined.Notes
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.components.luminousEnergyBorder
import io.github.raghavsatyadev.androidworld.desktop.ui.onboarding.AndroidWorldWorkflow
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.HowToInstallLink
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.components.IconTooltip

/** Active device hero card with inline spec chips and 1-click primary CTA for [workflow]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun ActiveDeviceHeroCard(
    workflow: AndroidWorldWorkflow,
    facts: DeviceFactsViewState,
    deviceBar: DeviceBarViewState,
    mcpStatus: McpStatus,
    missingAdb: Boolean,
    onFactsIntent: (DeviceFactsIntent) -> Unit,
    onRefreshDevices: () -> Unit,
    onPairWifi: () -> Unit,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onCommandCopied: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val emerald = LocalSemanticColors.current.emerald
    val onlineDevice = (deviceBar.bar as? DeviceBarPresentation.Online)?.device
    val activeDevice = onlineDevice?.takeIf { facts !is DeviceFactsViewState.NoDevice }
    val snapshot = when (facts) {
        is DeviceFactsViewState.Connected -> facts.snapshot
        is DeviceFactsViewState.Partial -> facts.snapshot
        else -> null
    }
    val isOnline = activeDevice != null

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = scheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .luminousEnergyBorder(active = isOnline, shape = MaterialTheme.shapes.extraLarge),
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
                Surface(
                    shape = CircleShape,
                    color = if (isOnline) emerald.container else scheme.surfaceContainerHigh,
                    contentColor = if (isOnline) emerald.onContainer else scheme.onSurfaceVariant,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isOnline) Icons.Outlined.PhoneAndroid else Icons.Outlined.Wifi,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = if (isOnline) emerald.accent else scheme.onSurfaceVariant,
                        )
                        Text(
                            text = when {
                                isOnline -> "Connected"
                                missingAdb -> "ADB missing"
                                deviceBar.picker.items.isNotEmpty() -> "Select a device"
                                else -> "No device connected"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (snapshot != null) {
                    IconTooltip("Copy device report") {
                        IconButton(
                            onClick = { onFactsIntent(DeviceFactsIntent.CopyReport) },
                            modifier = Modifier.desktopHover(CircleShape),
                        ) {
                            Icon(Icons.Outlined.ContentCopy, "Copy report", tint = scheme.onSurfaceVariant)
                        }
                    }
                }
                IconTooltip("Refresh") {
                    IconButton(
                        onClick = {
                            onRefreshDevices()
                            if (snapshot != null) onFactsIntent(DeviceFactsIntent.Refresh)
                        },
                        modifier = Modifier.desktopHover(CircleShape),
                    ) {
                        Icon(Icons.Outlined.Refresh, "Refresh", tint = scheme.onSurfaceVariant)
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
                    LoadingIndicator(Modifier.size(32.dp))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (missingAdb) "ADB was not found on this machine" else "Connect an Android device to begin",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (missingAdb) {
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

            val (primaryLabel, primaryIcon, secondaryLabel) = when (workflow) {
                AndroidWorldWorkflow.AiAgentMcp -> Triple(
                    if (mcpStatus.running) "Copy MCP JSON" else "Enable MCP Server",
                    if (mcpStatus.running) Icons.Outlined.ContentCopy else Icons.Outlined.Hub,
                    "MCP Settings",
                )
                AndroidWorldWorkflow.ScreenMirrorInspect -> Triple(
                    "Launch Live Mirror",
                    Icons.Outlined.ScreenShare,
                    "Inspect Layout",
                )
                AndroidWorldWorkflow.QuickDebugLogcat -> Triple(
                    "Open Live Logcat",
                    Icons.AutoMirrored.Outlined.Notes,
                    "Quick Screenshot",
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (isOnline || workflow == AndroidWorldWorkflow.AiAgentMcp) {
                    Button(onClick = onPrimaryAction, shapes = ButtonDefaults.shapes()) {
                        Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(primaryLabel)
                    }
                    FilledTonalButton(
                        onClick = onSecondaryAction,
                        enabled = isOnline || workflow == AndroidWorldWorkflow.AiAgentMcp,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        if (workflow == AndroidWorldWorkflow.QuickDebugLogcat) {
                            Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(secondaryLabel)
                    }
                } else {
                    Button(onClick = onRefreshDevices, shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Refresh devices")
                    }
                    FilledTonalButton(onClick = onPairWifi, shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.Outlined.Wifi, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pair over Wi-Fi")
                    }
                    OutlinedButton(onClick = onReplayOnboarding, shapes = ButtonDefaults.shapes()) {
                        Text("Setup guide")
                    }
                }
            }

            if (workflow == AndroidWorldWorkflow.AiAgentMcp && mcpStatus.running) {
                Text(
                    text = "MCP active at ${mcpStatus.url} · ${mcpStatus.toolCount} tools · ${mcpStatus.sessions.size} connected",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
                    color = emerald.accent,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InlineDeviceSpecs(snapshot: DeviceFactsSnapshot) {
    val androidVal = (snapshot.facts[DeviceFactId.AndroidVersion] as? DeviceFactState.Available)?.value as? DeviceFactValue.AndroidVersion
    val batteryVal = (snapshot.facts[DeviceFactId.Battery] as? DeviceFactState.Available)?.value as? DeviceFactValue.Battery
    val resVal = (snapshot.facts[DeviceFactId.Resolution] as? DeviceFactState.Available)?.value as? DeviceFactValue.Resolution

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
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
