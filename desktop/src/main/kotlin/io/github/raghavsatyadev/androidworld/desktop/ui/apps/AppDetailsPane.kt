package io.github.raghavsatyadev.androidworld.desktop.ui.apps

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsIntent
import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDetailsState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.AppIconImage
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel

/** The tabs of the details page; kept in the UI because they are pure presentation. */
enum class DetailTab(val label: String) {
  Info("Info"),
  Permissions("Permissions"),
  DeepLinks("Deep links"),
  Storage("Storage"),
}

/** What the details header's buttons do, already bound to the view models by the caller. */
data class AppActions(
  val enabled: Boolean,
  val clearEnabled: Boolean,
  val uninstallEnabled: Boolean,
  val launch: () -> Unit,
  val restart: () -> Unit,
  val forceStop: () -> Unit,
  val clearData: () -> Unit,
  val uninstall: () -> Unit,
)

@Composable
fun AppDetailsPane(
  state: AppDetailsState,
  actions: AppActions,
  onIntent: (AppDetailsIntent) -> Unit,
  onBack: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  if (!state.isOpen) {
    EmptyState("Select an app to see its details", Icons.Outlined.TouchApp, modifier = modifier)
    return
  }
  var tab by rememberSaveable(state.packageName) { mutableStateOf(DetailTab.Info) }
  Column(modifier.fillMaxSize()) {
    Header(state, actions, onIntent, onBack)
    AnimatedVisibility(state.notice != null, enter = reveal(), exit = conceal()) {
      GlassPanel(
        hue = EnergyHue.Cobalt,
        glow = { 0.30f },
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp),
      ) {
        Text(state.notice.orEmpty(), Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
      }
    }
    Tabs(tab) { tab = it }
    Box(Modifier.weight(1f).fillMaxWidth()) {
      AnimatedContent(tab, transitionSpec = fadeThrough()) { current ->
        when (current) {
          DetailTab.Info -> InfoTab(state)
          DetailTab.Permissions -> PermissionsTab(state, onIntent)
          DetailTab.DeepLinks -> DeepLinksTab(state, onIntent)
          DetailTab.Storage -> StorageTab(state, onIntent)
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Header(
  state: AppDetailsState,
  actions: AppActions,
  onIntent: (AppDetailsIntent) -> Unit,
  onBack: (() -> Unit)?,
) {
  Column(
    Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (onBack != null) {
        IconTooltip("Back to apps") {
          EnergyIconButton(onClick = onBack, hue = EnergyHue.Cobalt) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to apps")
          }
        }
        Spacer(Modifier.width(8.dp))
      }
      AppIconImage(state.icon, size = 64.dp)
      Column(Modifier.weight(1f).padding(start = 16.dp)) {
        Text(
          state.label ?: state.packageName.orEmpty(),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          state.packageName.orEmpty(),
          style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AppMonoFontFamily),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val version = state.details?.versionName?.let { "Version $it" }
        val running = state.runningPid?.let { "Running · pid $it" } ?: "Not running"
        Text(
          listOfNotNull(version, running).joinToString("  ·  "),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      Hint("Reload details") {
        EnergyIconButton(onClick = { onIntent(AppDetailsIntent.Refresh) }, hue = EnergyHue.Cobalt) {
          Icon(Icons.Filled.Refresh, "Reload details")
        }
      }
    }
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      EnergyButton(onClick = actions.launch, enabled = actions.enabled, hue = EnergyHue.Cobalt) {
        Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Launch")
      }
      Action("Restart", Icons.Filled.RestartAlt, actions.enabled, actions.restart)
      Action("Force stop", Icons.Filled.Stop, actions.enabled, actions.forceStop)
      Danger("Clear data", Icons.Outlined.CleaningServices, actions.clearEnabled, actions.clearData)
      Danger("Uninstall", Icons.Filled.DeleteForever, actions.uninstallEnabled, actions.uninstall)
    }
  }
}

@Composable
private fun Action(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
  EnergySecondaryButton(onClick = onClick, enabled = enabled, hue = EnergyHue.Cobalt) {
    Icon(icon, null, Modifier.size(16.dp))
    Spacer(Modifier.width(6.dp))
    Text(label)
  }
}

@Composable
private fun Danger(label: String, icon: ImageVector, enabled: Boolean, onClick: () -> Unit) {
  EnergyGhostButton(onClick = onClick, enabled = enabled, hue = EnergyHue.Coral) {
    Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
    Spacer(Modifier.width(6.dp))
    Text(label, color = MaterialTheme.colorScheme.error)
  }
}

@Composable
private fun Tabs(selected: DetailTab, onSelect: (DetailTab) -> Unit) {
  Row(
    Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    DetailTab.entries.forEach { tab ->
      EnergyChip(
        selected = tab == selected,
        onClick = { onSelect(tab) },
        hue = EnergyHue.Cobalt,
        label = { Text(tab.label) },
        modifier = Modifier.semantics { role = Role.Tab },
      )
    }
  }
}
