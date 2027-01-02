package io.github.raghavsatyadev.androidworld.desktop.ui.apps

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import io.github.raghavsatyadev.androidworld.desktop.di.AppsModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.files.LocalFiles
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.ContainerSwitch
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.sharedContainer
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import java.io.File
import kotlinx.coroutines.launch

private val TWO_PANE_MIN = 840.dp
private val LIST_PANE_WIDTH = 380.dp

/** List–detail for installed apps, with native APK picker and `.apk` drag-and-drop install. */
@Composable
fun AppsScreen(apps: AppsModule) {
  val list by apps.list.state.collectAsState()
  val details by apps.details.state.collectAsState()
  val lifecycle by apps.lifecycle.state.collectAsState()
  val clear by apps.clearData.state.collectAsState()
  val uninstall by apps.uninstall.state.collectAsState()
  val installingApk by apps.installingApk.collectAsState()
  val actions =
    remember(lifecycle.actionsEnabled, clear.actionEnabled, uninstall.actionEnabled) {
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
    installingApk = installingApk,
    onInstallApks = apps::installApks,
  )
}

/** Stateless installed-apps list-detail workspace. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun AppsScreenContent(
  list: AppsViewState,
  details: AppDetailsState,
  actions: AppActions,
  onListIntent: (AppsIntent) -> Unit,
  onDetailsIntent: (AppDetailsIntent) -> Unit,
  installingApk: Boolean = false,
  onInstallApks: (List<File>) -> Unit = {},
) {
  val scope = rememberCoroutineScope()
  var droppingApk by remember { mutableStateOf(false) }
  val pickAndInstall: () -> Unit = {
    scope.launch {
      val picked = LocalFiles.chooseApks()
      if (picked.isNotEmpty()) onInstallApks(picked)
    }
  }
  val dropTarget =
    remember(onInstallApks) {
      object : DragAndDropTarget {
        override fun onEntered(event: DragAndDropEvent) {
          droppingApk = true
        }

        override fun onExited(event: DragAndDropEvent) {
          droppingApk = false
        }

        override fun onEnded(event: DragAndDropEvent) {
          droppingApk = false
        }

        override fun onDrop(event: DragAndDropEvent): Boolean {
          droppingApk = false
          val apks = LocalFiles.droppedApks(event.awtTransferable)
          if (apks.isNotEmpty()) onInstallApks(apks)
          return apks.isNotEmpty()
        }
      }
    }
  BoxWithConstraints(
    Modifier.fillMaxSize()
      .dragAndDropTarget(
        shouldStartDragAndDrop = { list.hasDevice && !installingApk },
        target = dropTarget,
      )
      .then(if (droppingApk) Modifier.border(2.dp, MaterialTheme.colorScheme.primary) else Modifier)
  ) {
    val twoPane = maxWidth >= TWO_PANE_MIN
    if (twoPane) {
      Row(Modifier.fillMaxSize()) {
        AppListPane(
          state = list,
          onIntent = onListIntent,
          modifier = Modifier.width(LIST_PANE_WIDTH).fillMaxHeight().padding(top = 8.dp),
          installingApk = installingApk,
          onInstallApk = pickAndInstall,
        )
        GlassPanel(
          shape = MaterialTheme.shapes.extraLarge,
          modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 16.dp, bottom = 16.dp),
        ) {
          AnimatedContent(
            details,
            transitionSpec = fadeThrough(),
            contentKey = { it.packageName },
          ) { shown ->
            AppDetailsPane(shown, actions, onDetailsIntent, onBack = null)
          }
        }
      }
    } else {
      ContainerSwitch(details, contentKey = { it.isOpen }) { shown ->
        if (shown.isOpen) {
          Box(Modifier.sharedContainer(appContainerKey(shown.packageName.orEmpty())).fillMaxSize()) {
            AppDetailsPane(
              shown,
              actions,
              onDetailsIntent,
              onBack = { onListIntent(AppsIntent.SelectPackage(null)) },
            )
          }
        } else {
          AppListPane(
            state = list,
            onIntent = onListIntent,
            modifier = Modifier.fillMaxSize().padding(top = 8.dp),
            installingApk = installingApk,
            onInstallApk = pickAndInstall,
          )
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

private fun sampleListState() =
  AppsViewState(
    query = "",
    showSystemPackages = false,
    hasDevice = true,
    isLoading = false,
    selectedPackageName = "com.example.shop.debug",
    rows =
      listOf(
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

private fun sampleDetailsState() =
  AppDetailsState(
    serial = PreviewFixtures.pixelSerial,
    packageName = "com.example.shop.debug",
    label = "Sample Shop",
    runningPid = "14820",
    details =
      AppDetails(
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
        permissions =
          listOf(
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

private fun sampleAppActions() =
  AppActions(
    enabled = true,
    clearEnabled = true,
    uninstallEnabled = true,
    launch = {},
    restart = {},
    forceStop = {},
    clearData = {},
    uninstall = {},
  )
