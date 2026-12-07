package io.github.raghavsatyadev.androidworld.desktop.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.rememberThemeRevealTrigger

/**
 * A sun (while dark) or moon (while light) button for the top bar that flips between light and dark.
 * The new colours are uncovered by a circle that grows from this button. [onToggle] receives the
 * dark value to switch to; Settings keeps the "follow the system" option.
 */
@Composable
fun ThemeToggleButton(dark: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val reveal = rememberThemeRevealTrigger()
    // The label says what a tap does: "Light" while dark, "Dark" while light.
    val label = if (dark) "Light theme" else "Dark theme"
    IconTooltip(label, modifier = modifier) {
        IconButton(
            onClick = { reveal.run(!dark) { onToggle(!dark) } },
            shapes = IconButtonDefaults.shapes(),
            modifier = reveal.modifier,
        ) {
            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            AnimatedContent(
                targetState = dark,
                transitionSpec = { (fadeIn(effects) + scaleIn(effects, 0.6f)) togetherWith fadeOut(effects) },
                label = "theme icon",
            ) { shownDark ->
                Icon(if (shownDark) Icons.Filled.LightMode else Icons.Filled.DarkMode, contentDescription = label)
            }
        }
    }
}

@Preview(name = "ThemeToggleButton Light")
@Composable
private fun ThemeToggleButtonLightPreview() {
    PreviewSurface(dark = false) {
        var dark by remember { mutableStateOf(false) }
        ThemeToggleButton(dark, { dark = it })
    }
}

@Preview(name = "ThemeToggleButton Dark")
@Composable
private fun ThemeToggleButtonDarkPreview() {
    PreviewSurface(dark = true) {
        var dark by remember { mutableStateOf(true) }
        ThemeToggleButton(dark, { dark = it })
    }
}
