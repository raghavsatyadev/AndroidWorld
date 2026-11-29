package io.github.raghavsatyadev.androidworld.desktop.ui.apps

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsState
import io.github.raghavsatyadev.androidworld.core.application.appdetails.FileAccessState
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsRow
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsViewState
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDetails
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppPermission
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionFlag
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionKind
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionState
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleListState = AppsViewState(
    query = "",
    showSystemPackages = false,
    hasDevice = true,
    isLoading = false,
    selectedPackageName = "com.example.shop.debug",
    rows = listOf(
        AppsRow(
            packageName = "com.example.shop.debug",
            label = "Sample Shop",
            labelResolved = true,
            isDebuggable = true,
            isSelected = true,
            isPinned = true,
            sectionHeader = "Pinned",
        ),
        AppsRow(
            packageName = "com.example.notes",
            label = "Field Notes",
            labelResolved = true,
            isDebuggable = false,
            isSelected = false,
            isPinned = false,
            sectionHeader = "All apps",
        ),
        AppsRow(
            packageName = "com.android.chrome",
            label = "Chrome",
            labelResolved = true,
            isDebuggable = false,
            isSelected = false,
            isPinned = false,
        ),
    ),
)

private val sampleDetailsState = AppDetailsState(
    serial = PreviewFixtures.pixelSerial,
    packageName = "com.example.shop.debug",
    label = "Sample Shop",
    runningPid = "14820",
    details = AppDetails(
        packageName = "com.example.shop.debug",
        versionName = "2.4.0-debug",
        versionCode = "20400",
        minSdk = "26",
        targetSdk = "35",
        uid = "10214",
        codePath = "/data/app/~~abc/com.example.shop.debug-xyz/base.apk",
        dataDir = "/data/user/0/com.example.shop.debug",
        primaryAbi = "arm64-v8a",
        firstInstallTime = "2026-10-12 09:15:20",
        lastUpdateTime = "2026-11-29 14:40:02",
        installer = "com.android.shell",
        flags = listOf("DEBUGGABLE", "ALLOW_BACKUP"),
        isStopped = false,
        permissions = listOf(
            AppPermission(
                name = "android.permission.CAMERA",
                kind = PermissionKind.RUNTIME,
                state = PermissionState.GRANTED,
                flags = setOf(PermissionFlag.USER_SET),
            ),
            AppPermission(
                name = "android.permission.POST_NOTIFICATIONS",
                kind = PermissionKind.RUNTIME,
                state = PermissionState.DENIED,
            ),
        ),
    ),
    access = FileAccessState.Unavailable("Open Storage tab to inspect preferences and databases."),
)

private val sampleAppActions = AppActions(
    enabled = true,
    clearEnabled = true,
    uninstallEnabled = true,
    launch = {},
    restart = {},
    forceStop = {},
    clearData = {},
    uninstall = {},
)

@Preview(name = "Apps Light", widthDp = 1200, heightDp = 780)
@Composable
fun AppsScreenLightPreview() {
    PreviewSurface(dark = false) {
        AppsScreenContent(
            list = sampleListState,
            details = sampleDetailsState,
            actions = sampleAppActions,
            onListIntent = {},
            onDetailsIntent = {},
        )
    }
}

@Preview(name = "Apps Dark", widthDp = 1200, heightDp = 780)
@Composable
fun AppsScreenDarkPreview() {
    PreviewSurface(dark = true) {
        AppsScreenContent(
            list = sampleListState,
            details = sampleDetailsState,
            actions = sampleAppActions,
            onListIntent = {},
            onDetailsIntent = {},
        )
    }
}
