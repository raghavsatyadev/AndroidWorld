package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.settings.SettingsState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsSettingsSection
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeSwitchRow

@Composable
internal fun ToolsCardContent(
  state: ToolsSettingsUiState,
  onAdbChange: (String) -> Unit,
  onScrcpyChange: (String) -> Unit,
  onCaptureDirChange: (String) -> Unit,
  onBufferKbChange: (String) -> Unit,
  onHelpTool: (ToolId) -> Unit,
  onSave: () -> Unit,
) {
  SectionCard(title = "Tools and capture") {
    Text(
      "Leave a path empty to find it from ANDROID_HOME, the default SDK folder or PATH.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    ToolPathFieldContent(
      ToolId.Adb,
      "adb path",
      state.adbPath,
      onAdbChange,
      state.adbOutcome,
      validationError = state.adbError,
    ) {
      onHelpTool(ToolId.Adb)
    }
    ToolPathFieldContent(
      ToolId.Scrcpy,
      "scrcpy path",
      state.scrcpyPath,
      onScrcpyChange,
      state.scrcpyOutcome,
      validationError = state.scrcpyError,
    ) {
      onHelpTool(ToolId.Scrcpy)
    }
    OutlinedTextField(
      state.captureDir,
      onCaptureDirChange,
      label = { Text("Screenshot folder") },
      isError = state.captureDirError != null,
      supportingText = state.captureDirError?.let { err -> { Text(err) } },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
      state.bufferKb,
      onBufferKbChange,
      label = { Text("Logcat buffer (KB)") },
      isError = state.bufferKbError != null,
      supportingText = {
        Text(
          state.bufferKbError
            ?: "Range: ${SettingsState.MIN_LOGCAT_BUFFER_SIZE_KB}–${SettingsState.MAX_LOGCAT_BUFFER_SIZE_KB} KB (in use: ${state.activeBufferKb} KB)",
        )
      },
      singleLine = true,
      modifier = Modifier.widthIn(max = 320.dp),
    )
    Button(onClick = onSave) { Text("Save") }
  }
}

@Composable
internal fun AppearanceCardContent(
  copyScreenshots: Boolean,
  themeMode: AppThemeMode,
  onCopyScreenshotsChange: (Boolean) -> Unit,
  onThemeMode: (AppThemeMode) -> Unit,
) {
  SectionCard(title = "Appearance") {
    ExpressiveThemeSwitchRow(mode = themeMode, onModeChange = onThemeMode)
    SwitchRow("Copy screenshots to the clipboard", copyScreenshots, onCopyScreenshotsChange)
  }
}

@Composable
internal fun SetupGuideCardContent(onReplayOnboarding: () -> Unit) {
  SectionCard(title = "Setup & onboarding") {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Check ADB and scrcpy again, pair a phone, or connect an AI agent.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
      )
      FilledTonalButton(onClick = onReplayOnboarding) {
        Text("Re-run setup guide")
      }
    }
  }
}

@Composable
internal fun SupportDiagnosticsCardContent() {
  SectionCard(title = "Support & diagnostics") {
    DiagnosticsSettingsSection()
  }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth()
      .clip(MaterialTheme.shapes.small)
      .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = null)
  }
}
