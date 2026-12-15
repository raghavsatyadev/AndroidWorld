package io.github.raghavsatyadev.androidworld.desktop.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarPresentation
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionKind
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionState
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors

/**
 * Interactive inline ADB device selector rendered in Step 2 of onboarding whenever multiple
 * devices are detected, allowing the user to pick the exact target device by serial.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingDeviceSelectorStage(
    deviceBar: DeviceBarViewState,
    onSelectDevice: (DeviceSerial) -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val emerald = LocalSemanticColors.current.emerald
    val items = deviceBar.picker.items
    val selected = items.firstOrNull { it.isSelected }
    val modelCounts = items.groupingBy { it.model?.replace('_', ' ') }.eachCount()

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (selected != null) emerald.container else scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = selected?.let { connectionIcon(it.connectionKind) } ?: Icons.Outlined.PhoneAndroid,
                    contentDescription = null,
                    tint = if (selected != null) emerald.accent else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Choose target device",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${items.size} ADB devices detected · Select one to target",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items.forEach { item ->
                val baseName = item.model?.replace('_', ' ')
                val duplicateModel = baseName != null && (modelCounts[baseName] ?: 0) > 1
                val chipLabel = when {
                    baseName == null -> item.serial.value
                    duplicateModel -> "$baseName (${item.serial.value})"
                    else -> baseName
                }
                FilterChip(
                    selected = item.isSelected,
                    onClick = { onSelectDevice(item.serial) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (item.isSelected) Icons.Filled.Check else connectionIcon(item.connectionKind),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = chipLabel,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = scheme.surface.copy(alpha = 0.9f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (selected != null) {
                        Text(
                            text = selected.model?.replace('_', ' ') ?: selected.serial.value,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${selected.serial.value} · ${connectionLabel(selected.connectionKind)} · ${stateLabel(selected.connectionState)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = "No target selected yet",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Pick any device chip above to attach AndroidWorld.",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                if (deviceBar.isRefreshing) {
                    LoadingIndicator(Modifier.size(28.dp))
                } else {
                    OutlinedButton(onClick = onRescan, shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.Filled.Refresh, null, Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Rescan")
                    }
                }
            }
        }
    }
}

private fun connectionIcon(kind: DeviceConnectionKind): ImageVector = when (kind) {
    DeviceConnectionKind.Usb -> Icons.Outlined.Usb
    DeviceConnectionKind.Wifi -> Icons.Outlined.Wifi
    DeviceConnectionKind.Emulator -> Icons.Outlined.Computer
}

private fun connectionLabel(kind: DeviceConnectionKind): String = when (kind) {
    DeviceConnectionKind.Usb -> "USB"
    DeviceConnectionKind.Wifi -> "Wi-Fi"
    DeviceConnectionKind.Emulator -> "Emulator"
}

private fun stateLabel(state: DeviceConnectionState): String = when (state) {
    DeviceConnectionState.Online -> "online"
    DeviceConnectionState.Offline -> "offline"
    else -> state.toString().substringBefore('(').lowercase()
}

@Preview(name = "Device Selector Light", widthDp = 460, heightDp = 300)
@Composable
private fun OnboardingDeviceSelectorLightPreview() {
    OnboardingDeviceSelectorPreview(dark = false)
}

@Preview(name = "Device Selector Dark", widthDp = 460, heightDp = 300)
@Composable
private fun OnboardingDeviceSelectorDarkPreview() {
    OnboardingDeviceSelectorPreview(dark = true)
}

@Composable
private fun OnboardingDeviceSelectorPreview(dark: Boolean) {
    PreviewSurface(dark = dark) {
        OnboardingDeviceSelectorStage(
            deviceBar = PreviewFixtures.sampleDeviceBar.copy(
                bar = DeviceBarPresentation.SelectDevice(deviceCount = 2),
            ),
            onSelectDevice = {},
            onRescan = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
