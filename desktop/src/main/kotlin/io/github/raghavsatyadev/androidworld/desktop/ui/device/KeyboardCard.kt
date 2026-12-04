package io.github.raghavsatyadev.androidworld.desktop.ui.device

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.automirrored.rounded.KeyboardTab
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.remote.RemoteControlIntent
import io.github.raghavsatyadev.androidworld.core.application.remote.RemoteControlViewState
import io.github.raghavsatyadev.androidworld.core.domain.input.SystemKey
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.components.StableBusySlot

@Composable
fun KeyboardCard(graph: AppGraph) {
    val vm = graph.remote.remote
    val state by vm.state.collectAsState()
    KeyboardCardContent(state = state, onIntent = vm::handle)
}

/** Stateless device keyboard card with dominant Send CTA and stepped-down tonal key pills. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun KeyboardCardContent(state: RemoteControlViewState, onIntent: (RemoteControlIntent) -> Unit) {
    var text by remember { mutableStateOf("") }

    fun sendText() {
        if (state.enabled && text.isNotEmpty() && !state.busy) {
            onIntent(RemoteControlIntent.Type(text))
            text = ""
        }
    }

    SectionCard(title = "Keyboard") {
        Text(
            text = "Types into the focused field on the device (Ctrl+Enter to send).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            minLines = 2,
            maxLines = 4,
            shape = MaterialTheme.shapes.medium,
            label = { Text("Text to send") },
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent { e ->
                    if (e.type == KeyEventType.KeyDown && e.isCtrlPressed && (e.key == Key.Enter || e.key == Key.NumPadEnter)) {
                        sendText()
                        true
                    } else {
                        false
                    }
                },
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = ::sendText,
                enabled = state.enabled && text.isNotEmpty() && !state.busy,
                shapes = ButtonDefaults.shapes(),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Send")
            }

            QuickKeyPill("Enter", Icons.AutoMirrored.Rounded.KeyboardReturn, state.enabled && !state.busy) {
                onIntent(RemoteControlIntent.Press(SystemKey.Enter))
            }
            QuickKeyPill("Backspace", Icons.AutoMirrored.Rounded.Backspace, state.enabled && !state.busy) {
                onIntent(RemoteControlIntent.Press(SystemKey.Delete))
            }
            QuickKeyPill("Tab", Icons.AutoMirrored.Rounded.KeyboardTab, state.enabled && !state.busy) {
                onIntent(RemoteControlIntent.Press(SystemKey.Tab))
            }
            QuickKeyPill("Space", Icons.Rounded.SpaceBar, state.enabled && !state.busy) {
                onIntent(RemoteControlIntent.Press(SystemKey.Space))
            }

            StableBusySlot(busy = state.busy, size = 36.dp, indicatorSize = 28.dp) {}
        }

        state.error?.let { errorText ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = errorText,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onIntent(RemoteControlIntent.DismissError) }) {
                    Text("Dismiss", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuickKeyPill(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}
