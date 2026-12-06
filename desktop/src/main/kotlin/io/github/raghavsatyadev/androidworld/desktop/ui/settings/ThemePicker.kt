package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.rememberThemeRevealTrigger

/** One theme choice. [dark] is the saved value: null follows the system. */
private enum class ThemeChoice(val label: String, val dark: Boolean?) {
    System("Follow system", null),
    Light("Light", false),
    Dark("Dark", true),
}

/**
 * Light, dark or follow the system, one row each. A pick that changes the colours uncovers them
 * with a circle that grows from the picked row.
 */
@Composable
internal fun ThemePicker(darkTheme: Boolean?, onDarkTheme: (Boolean?) -> Unit, modifier: Modifier = Modifier) {
    val systemDark = isSystemInDarkTheme()
    Column(modifier) {
        Text("Theme", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Column(Modifier.selectableGroup()) {
            ThemeChoice.entries.forEach { choice ->
                val reveal = rememberThemeRevealTrigger()
                val selected = choice.dark == darkTheme
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .then(reveal.modifier)
                        .selectable(selected = selected, role = Role.RadioButton) {
                            if (!selected) reveal.run(choice.dark ?: systemDark) { onDarkTheme(choice.dark) }
                        }
                        .padding(vertical = 4.dp),
                ) {
                    RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 12.dp))
                    Text(choice.label)
                }
            }
        }
    }
}

@Preview(name = "ThemePicker Light")
@Composable
private fun ThemePickerLightPreview() {
    PreviewSurface(dark = false) {
        var dark by remember { mutableStateOf<Boolean?>(null) }
        ThemePicker(dark, { dark = it }, Modifier.padding(16.dp))
    }
}

@Preview(name = "ThemePicker Dark")
@Composable
private fun ThemePickerDarkPreview() {
    PreviewSurface(dark = true) {
        var dark by remember { mutableStateOf<Boolean?>(true) }
        ThemePicker(dark, { dark = it }, Modifier.padding(16.dp))
    }
}
