package io.github.raghavsatyadev.androidworld.desktop.ui.mirror

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingIntent
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingPresentationState
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingViewModel
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingViewState
import io.github.raghavsatyadev.androidworld.core.domain.devicecontext.ControlPolicy
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyCometPill
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton

/** Record / Stop & save toggle, elapsed time and a Reveal button for the last saved recording. */
@Composable
fun RecordingControls(recording: RecordingViewModel) {
  val state by recording.state.collectAsState()
  RecordingControlsContent(state = state, onIntent = recording::handle)
}

/** Stateless screen-recording controls strip. */
@Composable
fun RecordingControlsContent(state: RecordingViewState, onIntent: (RecordingIntent) -> Unit) {
  val enabled = state.controlPolicy is ControlPolicy.Enabled
  when (val presentation = state.presentationState) {
    RecordingPresentationState.Recording -> {
      EnergyButton(onClick = { onIntent(RecordingIntent.Toggle) }, hue = EnergyHue.Coral) {
        Icon(Icons.Filled.Stop, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Stop & save")
      }
      EnergyCometPill(
        text = "Recording · ${state.elapsedLabel ?: "00:00"}",
        hue = EnergyHue.Coral,
        active = true,
      )
    }
    RecordingPresentationState.Starting,
    RecordingPresentationState.Stopping,
    RecordingPresentationState.Pulling -> {
      EnergyOpenRing(hue = EnergyHue.Coral, size = 26.dp)
      Text(
        when (presentation) {
          RecordingPresentationState.Starting -> "Starting recording…"
          RecordingPresentationState.Pulling -> "Copying the recording…"
          else -> "Saving…"
        },
      )
    }
    else -> {
      EnergySecondaryButton(
        onClick = { onIntent(RecordingIntent.Toggle) },
        enabled = enabled,
        hue = EnergyHue.Coral,
      ) {
        Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(8.dp))
        Text("Record")
      }
      if (state.lastRecording != null) {
        EnergyGhostButton(onClick = { onIntent(RecordingIntent.RevealLastRecording) }) {
          Icon(Icons.Filled.FolderOpen, null, Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("Show recording")
        }
      }
      if (presentation is RecordingPresentationState.Error) {
        Text(
          presentation.message,
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }
  }
}
