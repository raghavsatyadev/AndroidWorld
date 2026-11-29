package io.github.raghavsatyadev.androidworld.desktop.ui.system

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.sysconfig.DeviceSettingsState
import io.github.raghavsatyadev.androidworld.core.application.sysconfig.WriteResult
import io.github.raghavsatyadev.androidworld.core.domain.sysconfig.DeviceSetting
import io.github.raghavsatyadev.androidworld.core.domain.sysconfig.SettingsNamespace
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleDeviceSettingsState = DeviceSettingsState(
    serial = "emulator-5554",
    namespace = SettingsNamespace.Global,
    entries = listOf(
        DeviceSetting("adb_enabled", "1"),
        DeviceSetting("animator_duration_scale", "0.0"),
        DeviceSetting("stay_on_while_plugged_in", "7"),
        DeviceSetting("transition_animation_scale", "0.0"),
        DeviceSetting("window_animation_scale", "0.0"),
    ),
    result = WriteResult.Applied("Set animator_duration_scale to 0.0"),
)

@Preview(name = "DeviceSettings Light", widthDp = 1040, heightDp = 760)
@Composable
fun DeviceSettingsScreenLightPreview() {
    PreviewSurface(dark = false) {
        DeviceSettingsScreenContent(state = sampleDeviceSettingsState, onIntent = {})
    }
}

@Preview(name = "DeviceSettings Dark", widthDp = 1040, heightDp = 760)
@Composable
fun DeviceSettingsScreenDarkPreview() {
    PreviewSurface(dark = true) {
        DeviceSettingsScreenContent(state = sampleDeviceSettingsState, onIntent = {})
    }
}
