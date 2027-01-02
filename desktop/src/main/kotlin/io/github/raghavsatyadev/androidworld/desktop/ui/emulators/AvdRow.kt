package io.github.raghavsatyadev.androidworld.desktop.ui.emulators

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tablet
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.emulator.AvdBusy
import io.github.raghavsatyadev.androidworld.core.application.emulator.EmulatorsIntent
import io.github.raghavsatyadev.androidworld.core.domain.emulator.Avd
import io.github.raghavsatyadev.androidworld.core.domain.emulator.FormFactor
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.Caption
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.GlassPanel

/** What a row's action area shows; animated between as the AVD changes state. */
private sealed interface RowActions {
  data class Busy(val busy: AvdBusy) : RowActions

  data class Running(val inUse: Boolean) : RowActions

  data object Stopped : RowActions
}

/** One AVD: its shape, name and details, and the actions that fit its current state. */
@Composable
internal fun AvdRow(
  avd: Avd,
  busy: AvdBusy?,
  inUse: Boolean,
  onIntent: (EmulatorsIntent) -> Unit,
  onUse: () -> Unit,
) {
  val rowHue =
    when {
      avd.running -> EnergyHue.Emerald
      busy != null -> EnergyHue.Gold
      else -> null
    }
  GlassPanel(
    shape = MaterialTheme.shapes.large,
    hue = rowHue,
    glow = { if (rowHue != null) 0.45f else 0f },
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      Modifier.padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      GlassPanel(
        shape = CircleShape,
        hue = if (avd.running) EnergyHue.Emerald else null,
        glow = { if (avd.running) 0.50f else 0f },
        modifier = Modifier.size(48.dp),
      ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Icon(
            formFactorIcon(avd.formFactor),
            avd.formFactor?.label,
            tint =
              if (avd.running) LocalSemanticColors.current.emerald.accent
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Column(Modifier.weight(1f)) {
        Text(
          avd.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Medium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Caption(details(avd, inUse))
      }
      val actions =
        when {
          busy != null -> RowActions.Busy(busy)
          avd.running -> RowActions.Running(inUse)
          else -> RowActions.Stopped
        }
      AnimatedContent(
        actions,
        transitionSpec = fadeThrough(),
        contentAlignment = Alignment.CenterEnd,
      ) { shown ->
        Row(
          Modifier.heightIn(min = 40.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          when (shown) {
            is RowActions.Busy -> {
              EnergyOpenRing(hue = EnergyHue.Gold, size = 26.dp)
              Text(shown.busy.label, style = MaterialTheme.typography.labelLarge)
              if (shown.busy == AvdBusy.Starting) {
                EnergySecondaryButton(
                  onClick = { onIntent(EmulatorsIntent.CancelAvd(avd.id)) },
                  hue = EnergyHue.Coral,
                ) {
                  Text("Cancel")
                }
              }
            }
            is RowActions.Running -> {
              if (!shown.inUse) {
                EnergySecondaryButton(onClick = onUse, hue = EnergyHue.Emerald) { Text("Use") }
              }
              EnergySecondaryButton(
                onClick = { onIntent(EmulatorsIntent.Stop(avd)) },
                hue = EnergyHue.Coral,
              ) {
                Icon(Icons.Filled.Stop, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Stop")
              }
            }
            RowActions.Stopped ->
              EnergyButton(
                onClick = { onIntent(EmulatorsIntent.Start(avd)) },
                hue = EnergyHue.Emerald,
              ) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Start")
              }
          }
        }
      }
      MoreMenu(avd, enabled = busy == null, onIntent)
    }
  }
}

@Composable
private fun MoreMenu(avd: Avd, enabled: Boolean, onIntent: (EmulatorsIntent) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Box {
    IconTooltip("More actions") {
      EnergyIconButton(onClick = { open = true }, enabled = enabled, hue = EnergyHue.Emerald) {
        Icon(Icons.Filled.MoreVert, "More for ${avd.name}")
      }
    }
    DropdownMenu(open, onDismissRequest = { open = false }) {
      DropdownMenuItem(
        text = { Text("Cold boot") },
        leadingIcon = { Icon(Icons.Filled.AcUnit, null) },
        enabled = !avd.running,
        onClick = {
          open = false
          onIntent(EmulatorsIntent.Start(avd, cold = true))
        },
      )
      DropdownMenuItem(
        text = { Text("Delete") },
        leadingIcon = { Icon(Icons.Filled.Delete, null) },
        enabled = !avd.running,
        onClick = {
          open = false
          onIntent(EmulatorsIntent.Remove(avd))
        },
      )
    }
  }
}

private fun details(avd: Avd, inUse: Boolean): String =
  buildList {
      avd.apiLevel.takeIf { it.isNotBlank() }?.let { add(it.replace("android-", "API ")) }
      avd.device?.let { add(it.replace('_', ' ')) }
      avd.serial?.let { add(if (inUse) "$it · in use" else it) }
    }
    .joinToString(" · ")

internal fun formFactorIcon(formFactor: FormFactor?): ImageVector =
  when (formFactor) {
    FormFactor.Tablet -> Icons.Filled.Tablet
    FormFactor.Tv -> Icons.Filled.Tv
    FormFactor.Wear -> Icons.Filled.Watch
    FormFactor.Automotive -> Icons.Filled.DirectionsCar
    FormFactor.Desktop -> Icons.Filled.DesktopWindows
    FormFactor.Phone,
    null -> Icons.Filled.PhoneAndroid
  }
