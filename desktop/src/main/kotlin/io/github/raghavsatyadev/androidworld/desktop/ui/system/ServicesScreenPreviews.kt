package io.github.raghavsatyadev.androidworld.desktop.ui.system

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.sysconfig.ServiceRow
import io.github.raghavsatyadev.androidworld.core.application.sysconfig.ServicesState
import io.github.raghavsatyadev.androidworld.core.domain.sysconfig.SystemService
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleServiceLines = listOf(
    "WINDOW MANAGER DISPLAY CONTENTS (dumpsys window displays)",
    "  Display: mDisplayId=0 (organized)",
    "    init=1344x2992 480dpi cur=1344x2992 app=1344x2992",
    "    mCurrentFocus=Window{4a8f10d u0 com.example.shop.debug/.MainActivity}",
    "    mFocusedApp=ActivityRecord{77c210 u0 com.example.shop.debug/.MainActivity t42}",
)

private val sampleServicesState = ServicesState(
    serial = "emulator-5554",
    rows = listOf(
        ServiceRow(SystemService("activity", "android.app.IActivityManager"), dumpable = true),
        ServiceRow(SystemService("display", "android.hardware.display.IDisplayManager"), dumpable = true),
        ServiceRow(SystemService("package", "android.content.pm.IPackageManager"), dumpable = true),
        ServiceRow(SystemService("window", "android.view.IWindowManager"), dumpable = true),
        ServiceRow(SystemService("keystore2", "android.system.keystore2.IKeystoreService"), dumpable = false),
    ),
    selected = "window",
    lines = sampleServiceLines,
    visible = sampleServiceLines.indices.toList(),
)

@Preview(name = "Services Light", widthDp = 1120, heightDp = 760)
@Composable
fun ServicesScreenLightPreview() {
    PreviewSurface(dark = false) {
        ServicesScreenContent(state = sampleServicesState, onIntent = {})
    }
}

@Preview(name = "Services Dark", widthDp = 1120, heightDp = 760)
@Composable
fun ServicesScreenDarkPreview() {
    PreviewSurface(dark = true) {
        ServicesScreenContent(state = sampleServicesState, onIntent = {})
    }
}
