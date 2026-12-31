package io.github.raghavsatyadev.androidworld.desktop.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.confirm.ConfirmationQueue
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyDialog
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue

/** Shows the head of the [ConfirmationQueue]. Placed once, at the root of the window. */
@Composable
fun ConfirmDialogHost(queue: ConfirmationQueue) {
  val request by queue.current.collectAsState()
  val r = request ?: return
  val hue = if (r.destructive) EnergyHue.Coral else EnergyHue.Cobalt
  EnergyDialog(
    onDismissRequest = { queue.answer(r, false) },
    hue = hue,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (r.destructive) {
          Icon(Icons.Outlined.WarningAmber, null, tint = MaterialTheme.colorScheme.error)
        }
        Text(r.title)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(r.message)
        r.note?.let {
          Text(
            it,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
    confirmButton = {
      EnergyButton(onClick = { queue.answer(r, true) }, hue = hue) { Text(r.confirmLabel) }
    },
    dismissButton = {
      EnergyGhostButton(onClick = { queue.answer(r, false) }) { Text("Cancel") }
    },
  )
}
