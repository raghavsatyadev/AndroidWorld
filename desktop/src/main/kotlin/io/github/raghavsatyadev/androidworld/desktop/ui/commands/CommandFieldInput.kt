package io.github.raghavsatyadev.androidworld.desktop.ui.commands

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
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
import io.github.raghavsatyadev.androidworld.core.domain.commands.Choice
import io.github.raghavsatyadev.androidworld.core.domain.commands.CommandField
import io.github.raghavsatyadev.androidworld.core.domain.commands.FieldKind
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.ChoiceGroup
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField

/** Few choices show as a Borealis chip row; more (or an optional one) as a dropdown. */
private const val MAX_BUTTON_CHOICES = 4

/** One typed field of a command: choices, or a glass text field with supporting hint/error. */
@Composable
internal fun CommandFieldInput(
  field: CommandField,
  value: String,
  problem: String?,
  onValue: (String) -> Unit,
) {
  when (val kind = field.kind) {
    is FieldKind.Choices ->
      if (kind.options.size <= MAX_BUTTON_CHOICES && !field.optional) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(field.label, style = MaterialTheme.typography.labelLarge)
          ChoiceGroup(
            kind.options,
            kind.options.firstOrNull { it.value == value },
            Choice::label,
            { onValue(it.value) },
          )
        }
      } else {
        ChoiceDropdown(field, kind.options, value, onValue)
      }
    else -> {
      val hasError = problem != null && value.isNotEmpty()
      val helper = problem ?: field.hint.ifEmpty { null }
      Column(
        Modifier.widthIn(min = 280.dp, max = 560.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          if (field.optional) "${field.label} (optional)" else field.label,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        EnergyTextField(
          value = value,
          onValueChange = onValue,
          placeholder = field.hint.ifEmpty { field.label },
          singleLine = true,
          hue = if (hasError) EnergyHue.Coral else EnergyHue.Cobalt,
          modifier = Modifier.fillMaxWidth(),
        )
        if (helper != null) {
          Text(
            helper,
            style = MaterialTheme.typography.labelSmall,
            color = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

/** A glass selector button that opens a dropdown menu of [options]. */
@Composable
private fun ChoiceDropdown(
  field: CommandField,
  options: List<Choice>,
  value: String,
  onValue: (String) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val all = if (field.optional) listOf(Choice("", "Any")) + options else options
  val selectedLabel = all.firstOrNull { it.value == value }?.label ?: value.ifEmpty { "Select" }
  Column(
    Modifier.widthIn(min = 280.dp, max = 560.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(
      field.label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Box {
      EnergySecondaryButton(onClick = { expanded = true }, hue = EnergyHue.Cobalt) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(selectedLabel)
          Icon(Icons.Filled.ArrowDropDown, null)
        }
      }
      DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
        all.forEach { choice ->
          DropdownMenuItem(
            text = { Text(choice.label) },
            onClick = {
              onValue(choice.value)
              expanded = false
            },
          )
        }
      }
    }
    if (field.hint.isNotEmpty()) {
      Text(
        field.hint,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
