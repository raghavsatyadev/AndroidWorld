package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.settings.SettingsState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.files.LocalFiles
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsSettingsSection
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.EnergyThemeSwitchRow
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import kotlinx.coroutines.launch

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
  val scope = rememberCoroutineScope()
  SectionCard(title = "Tools and capture", hue = EnergyHue.Violet) {
    Text(
      "Leave a path empty to find it from ANDROID_HOME, the default SDK folder or PATH.",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    ToolPathFieldContent(
      tool = ToolId.Adb,
      label = "adb path",
      value = state.adbPath,
      onValueChange = onAdbChange,
      outcome = state.adbOutcome,
      validationError = state.adbError,
      onBrowse = {
        scope.launch {
          LocalFiles.chooseSingleFile("Select adb executable", state.adbPath)?.let(onAdbChange)
        }
      },
    ) {
      onHelpTool(ToolId.Adb)
    }
    ToolPathFieldContent(
      tool = ToolId.Scrcpy,
      label = "scrcpy path",
      value = state.scrcpyPath,
      onValueChange = onScrcpyChange,
      outcome = state.scrcpyOutcome,
      validationError = state.scrcpyError,
      onBrowse = {
        scope.launch {
          LocalFiles.chooseSingleFile("Select scrcpy executable", state.scrcpyPath)?.let(onScrcpyChange)
        }
      },
    ) {
      onHelpTool(ToolId.Scrcpy)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        "Screenshot folder",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        EnergyTextField(
          value = state.captureDir,
          onValueChange = onCaptureDirChange,
          placeholder = "Screenshot folder",
          singleLine = true,
          hue = if (state.captureDirError != null) EnergyHue.Coral else EnergyHue.Violet,
          modifier = Modifier.weight(1f),
        )
        EnergySecondaryButton(
          onClick = {
            scope.launch {
              LocalFiles.chooseFolder("Select screenshot folder", state.captureDir)?.let(onCaptureDirChange)
            }
          },
          hue = EnergyHue.Violet,
        ) {
          Text("Browse…")
        }
      }
      state.captureDirError?.let {
        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
      }
    }
    Column(Modifier.widthIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        "Logcat buffer (KB)",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      EnergyTextField(
        value = state.bufferKb,
        onValueChange = onBufferKbChange,
        placeholder = "1024",
        singleLine = true,
        hue = if (state.bufferKbError != null) EnergyHue.Coral else EnergyHue.Violet,
        modifier = Modifier.fillMaxWidth(),
      )
      Text(
        state.bufferKbError
          ?: "Range: ${SettingsState.MIN_LOGCAT_BUFFER_SIZE_KB}–${SettingsState.MAX_LOGCAT_BUFFER_SIZE_KB} KB (in use: ${state.activeBufferKb} KB)",
        style = MaterialTheme.typography.labelSmall,
        color =
          if (state.bufferKbError != null) MaterialTheme.colorScheme.error
          else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    EnergyButton(onClick = onSave, hue = EnergyHue.Cobalt) { Text("Save") }
  }
}

@Composable
internal fun AppearanceCardContent(
  copyScreenshots: Boolean,
  themeMode: AppThemeMode,
  onCopyScreenshotsChange: (Boolean) -> Unit,
  onThemeMode: (AppThemeMode) -> Unit,
) {
  SectionCard(title = "Appearance", hue = EnergyHue.Violet) {
    EnergyThemeSwitchRow(
      title = "Theme",
      mode = themeMode,
      onModeChange = onThemeMode,
      lightLabel = "Light",
      darkLabel = "Dark",
    )
    SwitchRow("Copy screenshots to the clipboard", copyScreenshots, onCopyScreenshotsChange)
  }
}

@Composable
internal fun SetupGuideCardContent(onReplayOnboarding: () -> Unit) {
  SectionCard(title = "Setup & onboarding", hue = EnergyHue.Violet) {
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
      EnergySecondaryButton(onClick = onReplayOnboarding, hue = EnergyHue.Violet) {
        Text("Re-run setup guide")
      }
    }
  }
}

@Composable
internal fun SupportDiagnosticsCardContent() {
  DiagnosticsSettingsSection()
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.small)
        .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
        .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, Modifier.weight(1f))
    EnergySwitch(checked = checked, onCheckedChange = null, hue = EnergyHue.Violet)
  }
}
