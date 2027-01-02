package io.github.raghavsatyadev.androidworld.desktop.ui.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.files.FileBrowserIntent
import io.github.raghavsatyadev.androidworld.core.application.files.FileBrowserState
import io.github.raghavsatyadev.androidworld.core.application.files.LocalItem
import io.github.raghavsatyadev.androidworld.core.domain.files.FileScope
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.RefreshButton
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import kotlinx.coroutines.launch

private sealed interface NameDialog {
  data object NewFolder : NameDialog

  data class Rename(val from: String) : NameDialog

  data object AppPackage : NameDialog
}

/** Scope chips, then the actions on the open folder and the selection. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilesToolbar(state: FileBrowserState, onIntent: (FileBrowserIntent) -> Unit) {
  val scope = rememberCoroutineScope()
  var dialog by remember { mutableStateOf<NameDialog?>(null) }
  val idle = state.idle
  val selection = state.selectedEntries
  FlowRow(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
  ) {
    EnergyChip(
      selected = state.scope == FileScope.Device,
      onClick = { onIntent(FileBrowserIntent.SetScope(null)) },
      hue = EnergyHue.Aqua,
      label = { Text("Device") },
      enabled = idle,
    )
    val app = state.scope as? FileScope.App
    EnergyChip(
      selected = app != null,
      onClick = { dialog = NameDialog.AppPackage },
      hue = EnergyHue.Aqua,
      label = { Text(app?.let { "App data: ${it.packageName}" } ?: "App data (run-as)…") },
      enabled = idle,
    )
    RefreshButton { onIntent(FileBrowserIntent.Refresh) }
    Action("New folder", Icons.Filled.CreateNewFolder, idle) { dialog = NameDialog.NewFolder }
    Action("Push files…", Icons.Filled.Upload, idle) {
      scope.launch {
        LocalFiles.chooseFiles().takeIf { it.isNotEmpty() }?.let { onIntent(FileBrowserIntent.Push(it)) }
      }
    }
    if (state.scope == FileScope.Device) {
      Action("Push folder…", Icons.Filled.Upload, idle) {
        scope.launch {
          LocalFiles.chooseFolder("Push a folder to the device", null)?.let {
            onIntent(FileBrowserIntent.Push(listOf(LocalItem(it, isDirectory = true))))
          }
        }
      }
    }
    Action("Pull", Icons.Filled.Download, idle && selection.isNotEmpty(), primary = true) {
      onIntent(FileBrowserIntent.PullSelected)
    }
    Action("Rename", Icons.Filled.DriveFileRenameOutline, idle && selection.size == 1) {
      dialog = NameDialog.Rename(selection.single().name)
    }
    Action(
      "Delete",
      Icons.Filled.Delete,
      idle && selection.isNotEmpty(),
      hue = EnergyHue.Coral,
    ) {
      onIntent(FileBrowserIntent.DeleteSelected)
    }
    state.busy?.let {
      Text("$it…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
      EnergyGhostButton(onClick = { onIntent(FileBrowserIntent.CancelOperation) }) { Text("Cancel") }
    }
  }
  when (val open = dialog) {
    null -> Unit
    NameDialog.NewFolder ->
      NamePrompt("New folder in ${state.path}", "Folder name", "", "Create") {
        dialog = null
        it?.let { name -> onIntent(FileBrowserIntent.NewFolder(name)) }
      }
    is NameDialog.Rename ->
      NamePrompt("Rename ${open.from}", "New name", open.from, "Rename") {
        dialog = null
        it?.let { name -> onIntent(FileBrowserIntent.Rename(open.from, name)) }
      }
    NameDialog.AppPackage ->
      NamePrompt(
        "Browse an app's private data",
        "Package name (the app must be debuggable)",
        (state.scope as? FileScope.App)?.packageName.orEmpty(),
        "Open",
      ) {
        dialog = null
        it?.let { name -> onIntent(FileBrowserIntent.SetScope(name)) }
      }
  }
}

@Composable
private fun Action(
  label: String,
  icon: ImageVector,
  enabled: Boolean,
  primary: Boolean = false,
  hue: EnergyHue = EnergyHue.Aqua,
  onClick: () -> Unit,
) {
  val content: @Composable () -> Unit = {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Icon(icon, null, Modifier.size(16.dp))
      Text(label)
    }
  }
  if (primary) EnergyButton(onClick, enabled = enabled, hue = hue) { content() }
  else EnergySecondaryButton(onClick, enabled = enabled, hue = hue) { content() }
}

/** Where pulls go, with a picker and a shortcut to open it. */
@Composable
internal fun PullFolderRow(state: FileBrowserState, onIntent: (FileBrowserIntent) -> Unit) {
  val scope = rememberCoroutineScope()
  Row(
    Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text("Pull to:", style = MaterialTheme.typography.bodyMedium)
    Text(
      state.pullFolder.ifEmpty { "(none)" },
      modifier = Modifier.weight(1f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    EnergyGhostButton(
      onClick = {
        scope.launch {
          LocalFiles.chooseFolder("Pull files into", state.pullFolder)?.let {
            onIntent(FileBrowserIntent.SetPullFolder(it))
          }
        }
      },
    ) {
      Text("Change…")
    }
    if (state.pullFolder.isNotEmpty()) {
      EnergyGhostButton(onClick = { LocalFiles.open(state.pullFolder) }) { Text("Open") }
    }
  }
}

@Composable
internal fun MessageRow(state: FileBrowserState, onIntent: (FileBrowserIntent) -> Unit) {
  val message = state.message ?: return
  Row(
    Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(Modifier.weight(1f).heightIn(max = 120.dp).verticalScroll(rememberScrollState())) {
      Text(
        message.text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (message.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
      )
    }
    message.revealPath?.takeIf { !message.isError }?.let { folder ->
      EnergyGhostButton(onClick = { LocalFiles.open(folder) }) { Text("Open folder") }
    }
    IconTooltip("Dismiss") {
      EnergyIconButton(onClick = { onIntent(FileBrowserIntent.DismissMessage) }, hue = EnergyHue.Aqua) {
        Icon(Icons.Filled.Close, contentDescription = "Dismiss")
      }
    }
  }
}

/** A one-field dialog; Enter confirms. [onDone] gets the text, or null when cancelled. */
@Composable
private fun NamePrompt(
  title: String,
  label: String,
  initial: String,
  confirmLabel: String,
  onDone: (String?) -> Unit,
) {
  var text by remember { mutableStateOf(initial) }
  val focus = remember { FocusRequester() }
  LaunchedEffect(Unit) { focus.requestFocus() }
  val submit = { if (text.isNotBlank()) onDone(text) }
  EnergyDialog(
    onDismissRequest = { onDone(null) },
    hue = EnergyHue.Aqua,
    title = { Text(title) },
    text = {
      EnergyTextField(
        value = text,
        onValueChange = { text = it },
        placeholder = label,
        singleLine = true,
        hue = EnergyHue.Aqua,
        modifier =
          Modifier.width(420.dp).focusRequester(focus).onPreviewKeyEvent { e ->
            if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter)) {
              submit()
              true
            } else false
          },
      )
    },
    confirmButton = {
      EnergyButton(onClick = submit, enabled = text.isNotBlank(), hue = EnergyHue.Aqua) {
        Text(confirmLabel)
      }
    },
    dismissButton = { EnergyGhostButton(onClick = { onDone(null) }) { Text("Cancel") } },
  )
}
