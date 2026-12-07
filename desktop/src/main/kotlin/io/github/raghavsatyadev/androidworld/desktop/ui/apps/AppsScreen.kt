package io.github.raghavsatyadev.androidworld.desktop.ui.apps

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.di.AppsModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.ContainerSwitch
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsIntent
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsState
import io.github.raghavsatyadev.androidworld.core.application.appdetails.FileAccessState
import io.github.raghavsatyadev.androidworld.core.application.apps.AppLifecycleIntent
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsIntent
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsRow
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsViewState
import io.github.raghavsatyadev.androidworld.core.application.apps.ClearDataIntent
import io.github.raghavsatyadev.androidworld.core.application.apps.UninstallIntent
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDetails
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppPermission
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionFlag
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionKind
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionState
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.sharedContainer

private val TWO_PANE_MIN = 840.dp
private val LIST_PANE_WIDTH = 380.dp

/**
 * List–detail for installed apps. From [TWO_PANE_MIN] up both panes show, and switching apps fades
 * through the detail pane; narrower, the detail replaces the list along the shared X axis.
 */
@Composable
fun AppsScreen(apps: AppsModule) {
    val list by apps.list.state.collectAsState()
    val details by apps.details.state.collectAsState()
    val lifecycle by apps.lifecycle.state.collectAsState()
    val clear by apps.clearData.state.collectAsState()
    val uninstall by apps.uninstall.state.collectAsState()
    val actions = remember(lifecycle.actionsEnabled, clear.actionEnabled, uninstall.actionEnabled) {
        AppActions(
            enabled = lifecycle.actionsEnabled,
            clearEnabled = clear.actionEnabled,
            uninstallEnabled = uninstall.actionEnabled,
            launch = { apps.lifecycle.handle(AppLifecycleIntent.Launch) },
            restart = { apps.lifecycle.handle(AppLifecycleIntent.Restart) },
            forceStop = { apps.lifecycle.handle(AppLifecycleIntent.ForceStop) },
            clearData = { apps.clearData.handle(ClearDataIntent.ClearData) },
            uninstall = { apps.uninstall.handle(UninstallIntent.Uninstall) },
        )
    }
    AppsScreenContent(
        list = list,
        details = details,
        actions = actions,
        onListIntent = apps.list::handle,
        onDetailsIntent = apps.details::handle,
    )
}

/** Stateless installed-apps list-detail workspace. */
@Composable
fun AppsScreenContent(
    list: AppsViewState,
    details: AppDetailsState,
    actions: AppActions,
    onListIntent: (AppsIntent) -> Unit,
    onDetailsIntent: (AppDetailsIntent) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= TWO_PANE_MIN) {
            Row(Modifier.fillMaxSize()) {
                AppListPane(list, onListIntent, Modifier.width(LIST_PANE_WIDTH).fillMaxHeight().padding(top = 8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 16.dp, bottom = 16.dp),
                ) {
                    AnimatedContent(details, transitionSpec = fadeThrough(), contentKey = { it.packageName }) { shown ->
                        AppDetailsPane(shown, actions, onDetailsIntent, onBack = null)
                    }
                }
            }
        } else {
            // Narrow: the tapped app's row grows into its details and shrinks back.
            ContainerSwitch(details, contentKey = { it.isOpen }) { shown ->
                if (shown.isOpen) {
                    Box(Modifier.sharedContainer(appContainerKey(shown.packageName.orEmpty())).fillMaxSize()) {
                        AppDetailsPane(shown, actions, onDetailsIntent, onBack = { onListIntent(AppsIntent.SelectPackage(null)) })
                    }
                } else {
                    AppListPane(list, onListIntent, Modifier.fillMaxSize().padding(top = 8.dp))
                }
            }
        }
    }
}

@Preview(name = "Apps Light", widthDp = 1200, heightDp = 780)
@Composable
private fun AppsScreenLightPreview() {
    PreviewSurface(dark = false) {
        AppsScreenContent(
            list = sampleListState(),
            details = sampleDetailsState(),
            actions = sampleAppActions(),
            onListIntent = {},
            onDetailsIntent = {},
        )
    }
}

@Preview(name = "Apps Dark", widthDp = 1200, heightDp = 780)
@Composable
private fun AppsScreenDarkPreview() {
    PreviewSurface(dark = true) {
        AppsScreenContent(
            list = sampleListState(),
            details = sampleDetailsState(),
            actions = sampleAppActions(),
            onListIntent = {},
            onDetailsIntent = {},
        )
    }
}

private fun sampleListState() = AppsViewState(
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

private fun sampleDetailsState() = AppDetailsState(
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

private fun sampleAppActions() = AppActions(
    enabled = true,
    clearEnabled = true,
    uninstallEnabled = true,
    launch = {},
    restart = {},
    forceStop = {},
    clearData = {},
    uninstall = {},
)
