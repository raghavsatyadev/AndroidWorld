package io.github.raghavsatyadev.androidworld.desktop.ui.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsIntent
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsRow
import io.github.raghavsatyadev.androidworld.core.application.apps.AppsViewState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.AppIconImage
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.sharedContainer
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.FourPointSparkIcon
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.filamentPill

/** Searchable installed-app list with the app's signature four-colour search pill. */
@Composable
fun AppListPane(
  state: AppsViewState,
  onIntent: (AppsIntent) -> Unit,
  modifier: Modifier = Modifier,
  installingApk: Boolean = false,
  onInstallApk: () -> Unit = {},
) {
  Column(modifier) {
    Box(
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp)
        .filamentPill(continuous = state.query.isNotEmpty())
    ) {
      EnergyTextField(
        value = state.query,
        onValueChange = { onIntent(AppsIntent.SetQuery(it)) },
        modifier = Modifier.fillMaxWidth(),
        placeholder = "Search apps",
        leadingIcon = { FourPointSparkIcon(size = 18.dp) },
        trailingIcon = {
          if (state.query.isNotEmpty()) {
            IconTooltip("Clear search") {
              EnergyIconButton(onClick = { onIntent(AppsIntent.ClearFilter) }, hue = EnergyHue.Cobalt) {
                Icon(Icons.Filled.Close, "Clear search")
              }
            }
          }
        },
        singleLine = true,
        hue = EnergyHue.Cobalt,
        shape = CircleShape,
        bordered = false,
      )
    }
    Row(
      Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      EnergyChip(
        selected = state.showSystemPackages,
        onClick = { onIntent(AppsIntent.ToggleSystemPackages) },
        hue = EnergyHue.Cobalt,
        label = { Text("System apps", maxLines = 1) },
      )
      EnergySecondaryButton(
        onClick = onInstallApk,
        enabled = state.hasDevice && !installingApk,
        hue = EnergyHue.Cobalt,
      ) {
        Icon(Icons.Filled.Upload, null, Modifier.size(16.dp))
        Text(
          if (installingApk) "Installing…" else "Install APK…",
          maxLines = 1,
          modifier = Modifier.padding(start = 6.dp),
        )
      }
      Spacer(Modifier.weight(1f))
      Hint("Refresh") {
        EnergyIconButton(onClick = { onIntent(AppsIntent.Refresh) }, hue = EnergyHue.Cobalt) {
          Icon(Icons.Filled.Refresh, "Refresh")
        }
      }
    }
    if (state.hasDevice && !state.isLoading && state.errorMessage == null && state.rows.isNotEmpty()) {
      Text(
        "${state.rows.size} ${if (state.rows.size == 1) "app" else "apps"} · Drop an APK to install",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 20.dp, end = 16.dp, bottom = 6.dp),
      )
    }
    when {
      !state.hasDevice -> EmptyState("Connect a device to see its apps", Icons.Outlined.Apps)
      state.errorMessage != null && state.rows.isEmpty() ->
        EmptyState(state.errorMessage!!, Icons.Outlined.Apps)
      state.isLoading && state.rows.isEmpty() -> EmptyState("Reading packages…", loading = true)
      state.isFilteredEmpty -> EmptyState("No app matches “${state.query}”", Icons.Filled.Search)
      state.isGenuinelyEmpty ->
        Column(
          Modifier.fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          EmptyState(
            "No apps installed. Install an APK and it appears here.",
            Icons.Outlined.Apps,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          )
          EnergySecondaryButton(
            onClick = onInstallApk,
            enabled = !installingApk,
            hue = EnergyHue.Cobalt,
            modifier = Modifier.padding(top = 12.dp),
          ) {
            Icon(Icons.Filled.Upload, null, Modifier.size(16.dp))
            Text(
              if (installingApk) "Installing…" else "Install APK…",
              modifier = Modifier.padding(start = 6.dp),
            )
          }
        }
      else -> {
        val listState = rememberLazyListState()
        ScrollbarBox(listState, Modifier.fillMaxSize()) { contentModifier ->
          LazyColumn(
            state = listState,
            modifier = contentModifier,
            contentPadding = PaddingValues(start = 12.dp, end = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(state.rows, key = { it.packageName }) { row ->
              Column(Modifier.animateItem()) {
                row.sectionHeader?.let {
                  Box(Modifier.padding(start = 8.dp, top = 12.dp, bottom = 6.dp)) {
                    EnergySectionHeader(title = it, hue = EnergyHue.Cobalt)
                  }
                }
                AppRow(row, onIntent)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AppRow(row: AppsRow, onIntent: (AppsIntent) -> Unit) {
  GlassPanel(
    shape = MaterialTheme.shapes.large,
    hue = if (row.isSelected) EnergyHue.Cobalt else null,
    glow = { if (row.isSelected) 0.45f else 0f },
    modifier =
      Modifier.sharedContainer(appContainerKey(row.packageName))
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.large)
        .desktopHover(MaterialTheme.shapes.large)
        .selectable(selected = row.isSelected, role = Role.Tab) {
          onIntent(AppsIntent.SelectPackage(row.packageName))
        },
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      AppIconImage(row.icon, size = 40.dp)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          row.label,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = if (row.isSelected) FontWeight.SemiBold else FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          row.packageName,
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (row.isDebuggable == true) {
          Hint("Debuggable") {
            Icon(
              Icons.Outlined.BugReport,
              "Debuggable",
              tint = LocalSemanticColors.current.emerald.accent,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        val pinLabel = if (row.isPinned) "Unpin" else "Pin"
        IconTooltip(pinLabel) {
          EnergyIconButton(
            onClick = { onIntent(AppsIntent.TogglePin(row.packageName)) },
            hue = if (row.isPinned) EnergyHue.Gold else EnergyHue.Cobalt,
          ) {
            Icon(
              if (row.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
              pinLabel,
              tint =
                if (row.isPinned) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

/** A plain tooltip, the desktop replacement for a long-press label. */
@Composable
fun Hint(text: String, content: @Composable () -> Unit) = IconTooltip(text, content = content)

/** The container of [packageName]: its row in the list and its details in the narrow layout. */
internal fun appContainerKey(packageName: String): String = "app-$packageName"
