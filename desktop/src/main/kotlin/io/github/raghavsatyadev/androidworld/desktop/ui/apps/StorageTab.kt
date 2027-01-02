package io.github.raghavsatyadev.androidworld.desktop.ui.apps

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsIntent
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsState
import io.github.raghavsatyadev.androidworld.core.application.appdetails.FileAccessState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.GlassPanel

/** Which editor the right side shows; derived from state so it follows whatever was opened last. */
private sealed interface OpenFile {
  data object None : OpenFile

  data class Prefs(val name: String) : OpenFile

  data class Database(val name: String) : OpenFile
}

/** The app's private SharedPreferences and databases, reachable only through `run-as` or root. */
@Composable
fun StorageTab(state: AppDetailsState, onIntent: (AppDetailsIntent) -> Unit) {
  when (val access = state.access) {
    FileAccessState.Checking -> EmptyState("Checking access to the app's files…", loading = true)
    is FileAccessState.Unavailable -> EmptyState(access.reason, Icons.Outlined.FolderOff)
    is FileAccessState.Error ->
      Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(access.reason, color = MaterialTheme.colorScheme.error)
        EnergyGhostButton(onClick = { onIntent(AppDetailsIntent.Refresh) }) { Text("Retry") }
      }
    is FileAccessState.Available ->
      Row(Modifier.fillMaxSize()) {
        FileList(state, access, onIntent, Modifier.width(260.dp).fillMaxHeight())
        Box(
          Modifier.fillMaxHeight()
            .width(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        )
        val open =
          when {
            state.database != null -> OpenFile.Database(state.database!!.fileName)
            state.prefs != null -> OpenFile.Prefs(state.prefs!!.fileName)
            else -> OpenFile.None
          }
        Box(Modifier.weight(1f).fillMaxHeight()) {
          AnimatedContent(open, transitionSpec = fadeThrough(), contentKey = { it }) { file ->
            when (file) {
              OpenFile.None ->
                EmptyState("Pick a preferences file or a database", Icons.Outlined.Description)
              is OpenFile.Prefs ->
                state.prefs?.let { PrefsEditor(it, state.deviceDisconnected, onIntent) }
              is OpenFile.Database ->
                state.database?.let { DatabaseEditor(it, state.deviceDisconnected, onIntent) }
            }
          }
        }
      }
  }
}

@Composable
private fun FileList(
  state: AppDetailsState,
  access: FileAccessState.Available,
  onIntent: (AppDetailsIntent) -> Unit,
  modifier: Modifier,
) {
  val listState = rememberLazyListState()
  ScrollbarBox(listState, modifier) { contentModifier ->
    LazyColumn(
      state = listState,
      modifier = contentModifier.padding(8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      item {
        Text(
          "Access via ${access.access.label}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(8.dp),
        )
      }
      group(
        "Shared preferences",
        state.sharedPrefsFiles,
        Icons.Outlined.Description,
        selected = state.prefs?.fileName.takeIf { state.database == null },
      ) {
        onIntent(AppDetailsIntent.OpenPrefs(it))
      }
      group(
        "Databases",
        state.databaseFiles,
        Icons.Outlined.Storage,
        selected = state.database?.fileName,
      ) {
        onIntent(AppDetailsIntent.OpenDatabase(it))
      }
    }
  }
}

private fun LazyListScope.group(
  title: String,
  files: List<String>,
  icon: ImageVector,
  selected: String?,
  onOpen: (String) -> Unit,
) {
  item(key = "h-$title") {
    Box(Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)) {
      EnergySectionHeader(title = title, hue = EnergyHue.Cobalt)
    }
  }
  if (files.isEmpty()) {
    item(key = "e-$title") {
      Text(
        "None",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp),
      )
    }
  }
  items(files, key = { "$title/$it" }) { name ->
    val isSelected = name == selected
    GlassPanel(
      shape = MaterialTheme.shapes.large,
      hue = if (isSelected) EnergyHue.Cobalt else null,
      glow = { if (isSelected) 0.40f else 0f },
      modifier =
        Modifier.animateItem()
          .fillMaxWidth()
          .clip(MaterialTheme.shapes.large)
          .desktopHover(MaterialTheme.shapes.large)
          .selectable(selected = isSelected, role = Role.Tab) { onOpen(name) },
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
          name,
          style = MaterialTheme.typography.bodyMedium,
          fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

/** Save / Revert for an editor that holds unsaved local edits. */
@Composable
internal fun EditorBar(
  title: String,
  dirty: Boolean,
  saving: Boolean,
  canSave: Boolean = true,
  subtitleOverride: String? = null,
  onSave: () -> Unit,
  onRevert: () -> Unit,
  extra: @Composable () -> Unit = {},
) {
  Row(
    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      Text(
        subtitleOverride
          ?: when {
            saving -> "Saving…"
            dirty -> "Unsaved changes"
            else -> "Saved"
          },
        style = MaterialTheme.typography.labelMedium,
        color =
          if (dirty) LocalSemanticColors.current.amber.accent
          else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    extra()
    EnergyGhostButton(onClick = onRevert, enabled = dirty && !saving) { Text("Revert") }
    EnergyButton(
      onClick = onSave,
      enabled = dirty && !saving && canSave,
      hue = EnergyHue.Emerald,
    ) {
      Text("Save to device")
    }
  }
}
