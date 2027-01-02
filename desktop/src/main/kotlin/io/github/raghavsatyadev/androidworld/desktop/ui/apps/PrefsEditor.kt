package io.github.raghavsatyadev.androidworld.desktop.ui.apps

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsIntent
import io.github.raghavsatyadev.androidworld.core.application.appdetails.PrefsEditorState
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PrefEntry
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PrefType
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel

/** The draft an edit dialog works on; `originalKey == null` means a new entry. */
private data class PrefDraft(
  val originalKey: String?,
  val key: String,
  val type: PrefType,
  val value: String,
)

/** One SharedPreferences file: entries edited locally, written back on Save. */
@Composable
fun PrefsEditor(
  prefs: PrefsEditorState,
  deviceDisconnected: Boolean = false,
  onIntent: (AppDetailsIntent) -> Unit,
) {
  var draft by remember(prefs.fileName) { mutableStateOf<PrefDraft?>(null) }
  Column(Modifier.fillMaxSize()) {
    EditorBar(
      title = prefs.fileName,
      dirty = prefs.dirty,
      saving = prefs.saving,
      canSave = !prefs.readFailed && !deviceDisconnected,
      subtitleOverride = if (deviceDisconnected) "Device disconnected — reconnect to save" else null,
      onSave = { onIntent(AppDetailsIntent.SavePrefs) },
      onRevert = { onIntent(AppDetailsIntent.RevertPrefs) },
      extra = {
        Hint("Add entry") {
          EnergyIconButton(
            onClick = { draft = PrefDraft(null, "", PrefType.Text, "") },
            enabled = !prefs.loading && !prefs.readFailed,
            hue = EnergyHue.Cobalt,
          ) {
            Icon(Icons.Filled.Add, "Add entry")
          }
        }
      },
    )
    AnimatedVisibility(prefs.error != null && !prefs.readFailed, enter = reveal(), exit = conceal()) {
      Text(
        prefs.error.orEmpty(),
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 16.dp),
      )
    }
    when {
      prefs.loading -> EmptyState("Reading ${prefs.fileName}…", loading = true)
      prefs.readFailed ->
        Column(
          Modifier.fillMaxSize().padding(24.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(prefs.error ?: "Could not read ${prefs.fileName}", color = MaterialTheme.colorScheme.error)
          EnergyGhostButton(onClick = { onIntent(AppDetailsIntent.OpenPrefs(prefs.fileName)) }) {
            Text("Retry")
          }
        }
      prefs.entries.isEmpty() -> EmptyState("This file has no entries")
      else -> {
        val listState = rememberLazyListState()
        ScrollbarBox(listState, Modifier.fillMaxSize()) { contentModifier ->
          LazyColumn(
            state = listState,
            modifier = contentModifier,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(prefs.entries, key = { it.key }) { entry ->
              PrefRow(
                entry,
                Modifier.animateItem(),
                onEdit = {
                  draft =
                    PrefDraft(
                      entry.key,
                      entry.key,
                      entry.value.type ?: PrefType.Text,
                      entry.value.display,
                    )
                },
                onRemove = { onIntent(AppDetailsIntent.RemovePref(entry.key)) },
              )
            }
          }
        }
      }
    }
  }
  draft?.let { current ->
    PrefDialog(current, onDismiss = { draft = null }) { done ->
      onIntent(AppDetailsIntent.PutPref(done.originalKey, done.key.trim(), done.type, done.value))
      draft = null
    }
  }
}

@Composable
private fun PrefRow(entry: PrefEntry, modifier: Modifier, onEdit: () -> Unit, onRemove: () -> Unit) {
  GlassPanel(shape = MaterialTheme.shapes.medium, modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EnergyBadge(hue = EnergyHue.Cobalt) { Text(entry.value.type?.label ?: "Unknown") }
        Text(
          entry.key,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          entry.value.display,
          fontFamily = FontFamily.Monospace,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (entry.value.type != null) {
          IconTooltip("Edit") {
            EnergyIconButton(onClick = onEdit, hue = EnergyHue.Cobalt) {
              Icon(Icons.Outlined.Edit, "Edit ${entry.key}")
            }
          }
        }
        IconTooltip("Remove") {
          EnergyIconButton(onClick = onRemove, hue = EnergyHue.Coral) {
            Icon(Icons.Outlined.Delete, "Remove ${entry.key}", tint = MaterialTheme.colorScheme.error)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrefDialog(initial: PrefDraft, onDismiss: () -> Unit, onDone: (PrefDraft) -> Unit) {
  var draft by remember(initial) { mutableStateOf(initial) }
  EnergyDialog(
    onDismissRequest = onDismiss,
    hue = EnergyHue.Cobalt,
    title = { Text(if (initial.originalKey == null) "Add entry" else "Edit entry") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EnergyTextField(
          value = draft.key,
          onValueChange = { draft = draft.copy(key = it) },
          placeholder = "Key",
          singleLine = true,
          hue = EnergyHue.Cobalt,
          modifier = Modifier.fillMaxWidth(),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PrefType.entries.forEach { type ->
            EnergyChip(
              selected = draft.type == type,
              onClick = { draft = draft.copy(type = type) },
              hue = EnergyHue.Cobalt,
              label = { Text(type.label) },
            )
          }
        }
        EnergyTextField(
          value = draft.value,
          onValueChange = { draft = draft.copy(value = it) },
          placeholder = if (draft.type == PrefType.StringSet) "Values, one per line" else "Value",
          singleLine = draft.type != PrefType.StringSet && draft.type != PrefType.Text,
          minLines =
            when (draft.type) {
              PrefType.StringSet -> 3
              PrefType.Text -> 2
              else -> 1
            },
          maxLines = if (draft.type == PrefType.StringSet) 5 else 3,
          hue = EnergyHue.Cobalt,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      EnergyButton(
        onClick = { onDone(draft) },
        enabled = draft.key.isNotBlank(),
        hue = EnergyHue.Cobalt,
      ) {
        Text("Apply")
      }
    },
    dismissButton = { EnergyGhostButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
