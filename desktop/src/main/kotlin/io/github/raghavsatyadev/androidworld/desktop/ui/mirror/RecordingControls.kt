package io.github.raghavsatyadev.androidworld.desktop.ui.mirror

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.MonoCodeStyle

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
            OutlinedButton(onClick = { onIntent(RecordingIntent.Toggle) }) {
                Icon(Icons.Filled.Stop, null, Modifier.size(ButtonDefaults.IconSize), tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("Stop & save")
            }
            Text(
                "Recording · ${state.elapsedLabel ?: "00:00"}",
                color = MaterialTheme.colorScheme.error,
                style = MonoCodeStyle,
            )
        }
        RecordingPresentationState.Starting,
        RecordingPresentationState.Stopping,
        RecordingPresentationState.Pulling -> {
            LoadingIndicator(Modifier.size(32.dp))
            Text(
                when (presentation) {
                    RecordingPresentationState.Starting -> "Starting recording…"
                    RecordingPresentationState.Pulling -> "Copying the recording…"
                    else -> "Saving…"
                },
            )
        }
        else -> {
            FilledTonalButton(onClick = { onIntent(RecordingIntent.Toggle) }, enabled = enabled) {
                Icon(Icons.Filled.FiberManualRecord, null, Modifier.size(ButtonDefaults.IconSize), tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text("Record")
            }
            if (state.lastRecording != null) {
                TextButton(onClick = { onIntent(RecordingIntent.RevealLastRecording) }) {
                    Icon(Icons.Filled.FolderOpen, null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Show recording")
                }
            }
            if (presentation is RecordingPresentationState.Error) {
                Text(presentation.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
