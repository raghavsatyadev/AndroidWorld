package io.github.raghavsatyadev.androidworld.desktop.ui.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.androidworld.desktop.ui.components.StableBusySlot
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.androidworld.core.application.display.QuickToggleFieldState
import io.github.raghavsatyadev.androidworld.core.application.display.valueOrNull

/** A scrolling column of cards, capped to a readable width. */
@Composable
internal fun ControlsPage(content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    ScrollbarBox(scroll, Modifier.fillMaxSize()) { contentModifier ->
        Box(
            contentModifier
                .verticalScroll(scroll)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Column(
                Modifier.widthIn(max = 960.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) { content() }
        }
    }
}

/** Shown in place of a page's controls when no device can take commands. */
@Composable
internal fun NoDevice(text: String = "Pick a connected device to change its settings.") {
    EmptyState(text, loading = false, modifier = Modifier.padding(top = 96.dp))
}

/**
 * A labelled switch bound to a device readback. The switch shows the best known value, is disabled
 * while loading or applying (with a small loading indicator), and an error appears under the label.
 */
@Composable
internal fun FieldSwitch(
    label: String,
    field: QuickToggleFieldState<Boolean>,
    onChange: (Boolean) -> Unit,
    description: String? = null,
    enabled: Boolean = true,
) {
    val busy = field is QuickToggleFieldState.Loading || field is QuickToggleFieldState.Applying
    val checked = field.valueOrNull() == true
    val interactive = enabled && !busy
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .toggleable(
                value = checked,
                enabled = interactive,
                role = Role.Switch,
                onValueChange = onChange,
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            FieldError(field)
        }
        StableBusySlot(busy = busy, size = 32.dp, indicatorSize = 22.dp) {}
        EnergySwitch(checked = checked, onCheckedChange = onChange, enabled = interactive, hue = EnergyHue.Cobalt)
    }
}

/** The error under a field, revealed when it appears. */
@Composable
internal fun FieldError(field: QuickToggleFieldState<*>) {
    ErrorText((field as? QuickToggleFieldState.Error)?.message)
}

@Composable
internal fun ErrorText(message: String?) {
    AnimatedVisibility(message != null, enter = reveal(), exit = conceal()) {
        Text(message.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
internal fun Caption(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * An M3E connected button group: one choice of [options], [selected] highlighted (none when the
 * device reports something that isn't an option). Wraps when the row is too narrow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChoiceGroup(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            EnergyChip(
                selected = option == selected,
                onClick = { if (option != selected) onSelect(option) },
                enabled = enabled,
                hue = EnergyHue.Cobalt,
                label = { Text(label(option)) },
            )
        }
    }
}
