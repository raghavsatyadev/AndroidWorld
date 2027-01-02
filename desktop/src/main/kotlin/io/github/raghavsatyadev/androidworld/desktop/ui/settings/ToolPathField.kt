package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryError
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryOutcome
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolSource
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun ToolSource.label() =
  when (this) {
    ToolSource.ConfiguredPath -> "path set here"
    ToolSource.AndroidSdk -> "Android SDK"
    ToolSource.PathFallback -> "PATH"
  }

/** Text under the field: the path the app actually uses, or why it has none. */
private fun DiscoveryOutcome.describe(): Pair<String, Boolean> =
  when (this) {
    is DiscoveryOutcome.Found ->
      "Using ${java.io.File(tool.path.value).path} (${tool.source.label()}, ${tool.version})" to
        false
    is DiscoveryOutcome.Failed ->
      when (val e = error) {
        is DiscoveryError.ToolNotFound ->
          "Not found in ANDROID_HOME, the default SDK folder or PATH" to true
        is DiscoveryError.ExecutableInvalid -> "Not usable: ${e.path} (${e.reason})" to true
        is DiscoveryError.VersionQueryFailed ->
          "Found ${e.path}, but it did not report a version (${e.reason})" to true
      }
  }

@Composable
internal fun ToolPathField(
  graph: AppGraph,
  tool: ToolId,
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  refreshKey: Int,
  onHelp: () -> Unit,
) {
  var outcome by remember { mutableStateOf<DiscoveryOutcome?>(null) }
  LaunchedEffect(refreshKey) {
    outcome =
      withContext(Dispatchers.IO) {
        runCatching { graph.toolLocator.locate(tool, forceRefresh = refreshKey > 0) }.getOrNull()
      }
  }
  ToolPathFieldContent(
    tool = tool,
    label = label,
    value = value,
    onValueChange = onValueChange,
    outcome = outcome,
    onHelp = onHelp,
  )
}

/** Stateless tool path field showing detected path placeholder and discovery status. */
@Composable
internal fun ToolPathFieldContent(
  tool: ToolId,
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  outcome: DiscoveryOutcome?,
  validationError: String? = null,
  onBrowse: (() -> Unit)? = null,
  onHelp: () -> Unit,
) {
  val found = (outcome as? DiscoveryOutcome.Found)?.tool
  val (detectedStatus, detectedError) = outcome?.describe() ?: ("Detecting…" to false)
  val status = validationError ?: detectedStatus
  val isError = validationError != null || detectedError
  val placeholder =
    found?.takeIf { it.source != ToolSource.ConfiguredPath }?.let { java.io.File(it.path.value).path }
      ?: label
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(
      Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      EnergyTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        singleLine = true,
        hue = if (validationError != null) EnergyHue.Coral else EnergyHue.Violet,
        trailingIcon = {
          val helpLabel = "How to install ${tool.name.lowercase()}"
          IconTooltip(helpLabel) {
            EnergyIconButton(onClick = onHelp, hue = EnergyHue.Violet) {
              Icon(Icons.AutoMirrored.Outlined.HelpOutline, helpLabel)
            }
          }
        },
        modifier = Modifier.weight(1f),
      )
      if (onBrowse != null) {
        EnergySecondaryButton(onClick = onBrowse, hue = EnergyHue.Violet) {
          Text("Browse…")
        }
      }
    }
    Text(
      status,
      style = MaterialTheme.typography.labelSmall,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      color =
        if (isError) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
