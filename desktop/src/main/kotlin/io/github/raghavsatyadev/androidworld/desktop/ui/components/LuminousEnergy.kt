package io.github.raghavsatyadev.androidworld.desktop.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.motion.LuminousStatusDot as AppKitStatusDot
import io.github.raghavsatyadev.appkit.motion.luminousEnergyBorder as appKitEnergyBorder

/**
 * AndroidWorld's luminous border: AppKit's `luminousEnergyBorder` on the emerald seed, with the
 * stroke strength picked from the current surface.
 */
fun Modifier.luminousEnergyBorder(
    active: Boolean,
    shape: Shape,
    strokeWidth: Dp = 1.5.dp,
): Modifier = composed {
    if (!active) return@composed this
    appKitEnergyBorder(
        active = true,
        shape = shape,
        seed = LocalSemanticColors.current.emerald.accent,
        darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
        strokeWidth = strokeWidth,
    )
}

/** Active/idle status dot on the emerald seed (AppKit `LuminousStatusDot`). */
@Composable
fun LuminousStatusDot(active: Boolean, modifier: Modifier = Modifier) {
    AppKitStatusDot(
        active = active,
        activeColor = LocalSemanticColors.current.emerald.accent,
        idleColor = MaterialTheme.colorScheme.outline,
        modifier = modifier,
    )
}

@Preview
@Composable
private fun LuminousEnergyDarkPreview() {
    PreviewSurface(dark = true) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(200.dp, 80.dp).luminousEnergyBorder(true, MaterialTheme.shapes.large)) {
                Text("Live", Modifier.padding(16.dp))
            }
            LuminousStatusDot(active = true)
            LuminousStatusDot(active = false)
        }
    }
}

@Preview
@Composable
private fun LuminousEnergyLightPreview() {
    PreviewSurface(dark = false) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(200.dp, 80.dp).luminousEnergyBorder(true, MaterialTheme.shapes.large)) {
                Text("Live", Modifier.padding(16.dp))
            }
            LuminousStatusDot(active = true)
        }
    }
}
