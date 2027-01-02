package io.github.raghavsatyadev.androidworld.desktop.ui.system

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.sysconfig.WriteResult
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel

@Composable
internal fun SysSearchField(
  value: String,
  placeholder: String,
  modifier: Modifier,
  onValue: (String) -> Unit,
) {
  EnergyTextField(
    value = value,
    onValueChange = onValue,
    modifier = modifier,
    placeholder = placeholder,
    leadingIcon = { Icon(Icons.Filled.Search, null) },
    trailingIcon = {
      if (value.isNotEmpty()) {
        IconTooltip("Clear") {
          EnergyIconButton(onClick = { onValue("") }, hue = EnergyHue.Cobalt) {
            Icon(Icons.Filled.Close, "Clear")
          }
        }
      }
    },
    singleLine = true,
    hue = EnergyHue.Cobalt,
  )
}

/** The outcome of the last write, Emerald when applied and Coral when failed. */
@Composable
internal fun WriteBanner(result: WriteResult?, onDismiss: () -> Unit) {
  AnimatedVisibility(result != null, enter = reveal(), exit = conceal()) {
    val applied = result is WriteResult.Applied
    val hue = if (applied) EnergyHue.Emerald else EnergyHue.Coral
    GlassPanel(
      shape = MaterialTheme.shapes.large,
      hue = hue,
      glow = { 0.45f },
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          result?.message.orEmpty(),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.weight(1f),
        )
        IconTooltip("Dismiss") {
          EnergyIconButton(onClick = onDismiss, hue = hue) { Icon(Icons.Filled.Close, "Dismiss") }
        }
      }
    }
  }
}

/** One key/value row, monospace, clickable to edit; [locked] shows a lock icon. */
@Composable
internal fun KeyValueRow(
  key: String,
  value: String,
  locked: String?,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  GlassPanel(
    shape = MaterialTheme.shapes.large,
    hue = if (selected) EnergyHue.Cobalt else null,
    glow = { if (selected) 0.40f else 0f },
    modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
  ) {
    Row(
      Modifier.clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        key,
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(360.dp),
      )
      Text(
        value.ifEmpty { "(empty)" },
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodyMedium,
        color =
          if (value.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
          else MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      if (locked != null) {
        Icon(Icons.Filled.Lock, locked, tint = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

/** Edits one value. [initialKey] null means a new entry; [lockReason] makes it read-only. */
@Composable
internal fun ValueEditDialog(
  title: String,
  initialKey: String?,
  initialValue: String,
  note: String?,
  lockReason: String?,
  onDismiss: () -> Unit,
  onSave: (key: String, value: String) -> Unit,
  onDelete: (() -> Unit)? = null,
) {
  var key by remember { mutableStateOf(initialKey.orEmpty()) }
  var value by remember { mutableStateOf(initialValue) }
  EnergyDialog(
    onDismissRequest = onDismiss,
    hue = EnergyHue.Cobalt,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EnergyTextField(
          value = key,
          onValueChange = { if (initialKey == null) key = it },
          placeholder = "Key",
          singleLine = true,
          enabled = initialKey == null,
          textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
          hue = EnergyHue.Cobalt,
          modifier = Modifier.fillMaxWidth(),
        )
        EnergyTextField(
          value = value,
          onValueChange = { if (lockReason == null) value = it },
          placeholder = "Value",
          singleLine = false,
          minLines = 3,
          maxLines = 6,
          enabled = lockReason == null,
          textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
          hue = EnergyHue.Cobalt,
          modifier = Modifier.fillMaxWidth(),
        )
        (lockReason ?: note)?.let {
          Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    confirmButton = {
      EnergyButton(
        onClick = { onSave(key, value) },
        enabled = lockReason == null && key.isNotBlank(),
        hue = EnergyHue.Cobalt,
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (onDelete != null) {
          EnergyGhostButton(onClick = onDelete, enabled = lockReason == null, hue = EnergyHue.Coral) {
            Text("Delete", color = MaterialTheme.colorScheme.error)
          }
        }
        EnergyGhostButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}
