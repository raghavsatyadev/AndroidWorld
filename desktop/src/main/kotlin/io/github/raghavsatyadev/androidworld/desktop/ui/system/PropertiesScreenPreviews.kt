package io.github.raghavsatyadev.androidworld.desktop.ui.system

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.sysconfig.PropertiesState
import io.github.raghavsatyadev.androidworld.core.domain.sysconfig.SystemProperty
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val samplePropertiesState = PropertiesState(
    serial = "emulator-5554",
    root = true,
    properties = listOf(
        SystemProperty("debug.hwui.overdraw", "false"),
        SystemProperty("persist.sys.locale", "en-US"),
        SystemProperty("ro.build.version.release", "15"),
        SystemProperty("ro.build.version.sdk", "35"),
        SystemProperty("ro.product.model", "Pixel 9 Pro"),
        SystemProperty("sys.boot_completed", "1"),
    ),
)

@Preview(name = "Properties Light", widthDp = 1040, heightDp = 760)
@Composable
fun PropertiesScreenLightPreview() {
    PreviewSurface(dark = false) {
        PropertiesScreenContent(state = samplePropertiesState, onIntent = {})
    }
}

@Preview(name = "Properties Dark", widthDp = 1040, heightDp = 760)
@Composable
fun PropertiesScreenDarkPreview() {
    PreviewSurface(dark = true) {
        PropertiesScreenContent(state = samplePropertiesState, onIntent = {})
    }
}
