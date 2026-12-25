package io.github.raghavsatyadev.androidworld.desktop.ui

import io.github.raghavsatyadev.appkit.components.IconTooltip

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarIntent
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarPresentation
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewModel
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionKind
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.StableBusySlot
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AndroidWorldTheme
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily

private fun kindIcon(kind: DeviceConnectionKind): ImageVector = when (kind) {
    DeviceConnectionKind.Usb -> Icons.Filled.Usb
    DeviceConnectionKind.Wifi -> Icons.Filled.Wifi
    DeviceConnectionKind.Emulator -> Icons.Filled.Computer
}

/** The selected device as a tonal pill; opens the device picker as a dropdown. */
@Composable
fun DeviceBar(viewModel: DeviceBarViewModel) {
    val state by viewModel.state.collectAsState()
    DeviceBarContent(state = state, onIntent = viewModel::handle)
}

/** Stateless device selector pill, dropdown picker, and refresh indicator. */
@Composable
fun DeviceBarContent(state: DeviceBarViewState, onIntent: (DeviceBarIntent) -> Unit) {
    val (label, icon) = when (val bar = state.bar) {
        DeviceBarPresentation.Loading -> "Looking for devices…" to Icons.Filled.PhoneAndroid
        DeviceBarPresentation.NoDevice -> "No device connected" to Icons.Filled.PhoneAndroid
        is DeviceBarPresentation.SelectDevice -> "Select a device (${bar.deviceCount})" to Icons.Filled.PhoneAndroid
        is DeviceBarPresentation.Online -> bar.device.displayName to kindIcon(bar.device.connectionKind)
        is DeviceBarPresentation.Unauthorized -> "${bar.device.displayName} · allow USB debugging" to kindIcon(bar.device.connectionKind)
        is DeviceBarPresentation.Offline -> "${bar.device.displayName} · offline" to kindIcon(bar.device.connectionKind)
        is DeviceBarPresentation.Error -> errorLabel(bar.message) to Icons.Filled.PhoneAndroid
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
            FilledTonalButton(onClick = { onIntent(DeviceBarIntent.OpenPicker) }) {
                Icon(icon, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 260.dp),
                )
                Icon(Icons.Filled.ArrowDropDown, null)
            }
            DropdownMenu(
                expanded = state.picker.isOpen,
                onDismissRequest = { onIntent(DeviceBarIntent.ClosePicker) },
                shape = MaterialTheme.shapes.large,
            ) {
                if (state.picker.items.isEmpty()) {
                    DropdownMenuItem(text = { Text("No devices. Connect one with USB debugging on.") }, onClick = {}, enabled = false)
                }
                state.picker.items.forEach { item ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(kindIcon(item.connectionKind), null) },
                        trailingIcon = { if (item.isSelected) Icon(Icons.Filled.Check, null) },
                        text = {
                            Column {
                                Text(item.model?.replace('_', ' ') ?: item.serial.value)
                                Text(
                                    "${item.serial.value} · ${stateLabel(item.connectionState)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = { onIntent(DeviceBarIntent.SelectDevice(item.serial)) },
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Filled.Wifi, null) },
                    text = { Text("Pair device over Wi-Fi…") },
                    onClick = {
                        onIntent(DeviceBarIntent.ClosePicker)
                        onIntent(DeviceBarIntent.RequestPairOverWifi)
                    },
                )
            }
        }
        IconTooltip("Pair device over Wi-Fi") {
            IconButton(
                onClick = { onIntent(DeviceBarIntent.RequestPairOverWifi) },
                modifier = Modifier.desktopHover(CircleShape),
            ) { Icon(Icons.Filled.Wifi, "Pair device over Wi-Fi") }
        }
        StableBusySlot(busy = state.isRefreshing) {
            IconTooltip("Refresh devices") {
                IconButton(
                    onClick = { onIntent(DeviceBarIntent.Refresh) },
                    modifier = Modifier.desktopHover(CircleShape),
                ) { Icon(Icons.Filled.Refresh, "Refresh devices") }
            }
        }
    }
}

@Preview(name = "DeviceBar Light", widthDp = 420, heightDp = 80)
@Composable
private fun DeviceBarLightPreview() {
    AndroidWorldTheme(dark = false) {
        Surface {
            DeviceBarContent(state = PreviewFixtures.sampleDeviceBar, onIntent = {})
        }
    }
}

@Preview(name = "DeviceBar Dark", widthDp = 420, heightDp = 80)
@Composable
private fun DeviceBarDarkPreview() {
    AndroidWorldTheme(dark = true) {
        Surface {
            DeviceBarContent(state = PreviewFixtures.sampleDeviceBar, onIntent = {})
        }
    }
}

/** A missing or unsupported device is not an adb failure, so only adb's own messages get the "adb:" prefix. */
private fun errorLabel(message: String): String =
    if (message.startsWith("Device ") || message.startsWith("adb")) message else "adb: $message"

private fun stateLabel(state: DeviceConnectionState): String = when (state) {
    DeviceConnectionState.Online -> "online"
    DeviceConnectionState.Offline -> "offline"
    else -> state.toString().substringBefore('(').lowercase()
}
