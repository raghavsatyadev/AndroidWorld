package io.github.raghavsatyadev.androidworld.desktop.ui.mirror

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Tune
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
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.mirror.ShareOptions
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton

/** Second share toolbar row: screenshot, rotate, and stream settings (resolution, fps, bitrate). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareControls(
  running: Boolean,
  canSnapshot: Boolean,
  options: ShareOptions,
  auto: Boolean,
  onAuto: (Boolean) -> Unit,
  onOptions: (ShareOptions) -> Unit,
  onSnapshot: () -> Unit,
  onRotate: () -> Unit,
) {
  FlowRow(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
  ) {
    EnergySecondaryButton(onClick = onSnapshot, enabled = running && canSnapshot, hue = EnergyHue.Aqua) {
      Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text("Screenshot")
    }
    EnergySecondaryButton(onClick = onRotate, enabled = running, hue = EnergyHue.Aqua) {
      Icon(Icons.Outlined.ScreenRotation, null, Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text("Rotate")
    }
    Text(
      "Stream",
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    EnergyChip(
      selected = auto,
      onClick = { onAuto(!auto) },
      hue = EnergyHue.Aqua,
      label = { Text("Auto") },
      leadingIcon = { Icon(Icons.Outlined.Tune, null, Modifier.size(16.dp)) },
    )
    OptionPicker("Resolution", options.maxSize, ShareOptions.MAX_SIZES, ShareOptions::sizeLabel) {
      onOptions(options.copy(maxSize = it))
    }
    OptionPicker("Frame rate", options.maxFps, ShareOptions.FPS, ShareOptions::fpsLabel) {
      onOptions(options.copy(maxFps = it))
    }
    OptionPicker("Bitrate", options.bitRate, ShareOptions.BIT_RATES, ShareOptions::bitRateLabel) {
      onOptions(options.copy(bitRate = it))
    }
  }
}

@Composable
private fun OptionPicker(
  name: String,
  value: Int,
  values: List<Int>,
  label: (Int) -> String,
  onPick: (Int) -> Unit,
) {
  var open by remember { mutableStateOf(false) }
  Box {
    EnergySecondaryButton(onClick = { open = true }, hue = EnergyHue.Aqua) {
      Text("$name: ${label(value)}")
      Icon(Icons.Filled.ArrowDropDown, "Choose $name")
    }
    DropdownMenu(open, onDismissRequest = { open = false }) {
      values.forEach { option ->
        DropdownMenuItem(
          text = { Text(label(option)) },
          onClick = {
            open = false
            if (option != value) onPick(option)
          },
        )
      }
    }
  }
}
