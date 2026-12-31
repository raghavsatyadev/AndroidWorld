package io.github.raghavsatyadev.androidworld.desktop.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.energyDarkColorScheme
import io.github.raghavsatyadev.appkit.energy.energyLightColorScheme

/** Harmonized container/ink/accent triple + Borealis [hue] for multi-hue Bento KPI tiles. */
@Immutable
data class SemanticTone(
  val container: Color,
  val onContainer: Color,
  val accent: Color,
  val hue: EnergyHue = EnergyHue.Cobalt,
) {
  val secondaryInk: Color
    get() = onContainer.copy(alpha = 0.72f)
}

@Immutable
data class SemanticColors(
  val emerald: SemanticTone,
  val amber: SemanticTone,
  val oceanSlate: SemanticTone,
  val heliotrope: SemanticTone,
)

internal val LightSemanticColors =
  SemanticColors(
    emerald =
      SemanticTone(
        container = EnergyHue.Emerald.core.copy(alpha = 0.14f),
        onContainer = Color(0xFF07130D),
        accent = EnergyHue.Emerald.ink,
        hue = EnergyHue.Emerald,
      ),
    amber =
      SemanticTone(
        container = EnergyHue.Gold.core.copy(alpha = 0.16f),
        onContainer = Color(0xFF1F1400),
        accent = EnergyHue.Gold.ink,
        hue = EnergyHue.Gold,
      ),
    oceanSlate =
      SemanticTone(
        container = EnergyHue.Aqua.core.copy(alpha = 0.14f),
        onContainer = Color(0xFF061621),
        accent = EnergyHue.Aqua.ink,
        hue = EnergyHue.Aqua,
      ),
    heliotrope =
      SemanticTone(
        container = EnergyHue.Violet.core.copy(alpha = 0.14f),
        onContainer = Color(0xFF190E33),
        accent = EnergyHue.Violet.ink,
        hue = EnergyHue.Violet,
      ),
  )

internal val DarkSemanticColors =
  SemanticColors(
    emerald =
      SemanticTone(
        container = EnergyHue.Emerald.core.copy(alpha = 0.18f),
        onContainer = Color(0xFFE7FFF2),
        accent = EnergyHue.Emerald.darkInk,
        hue = EnergyHue.Emerald,
      ),
    amber =
      SemanticTone(
        container = EnergyHue.Gold.core.copy(alpha = 0.18f),
        onContainer = Color(0xFFFFF2D8),
        accent = EnergyHue.Gold.darkInk,
        hue = EnergyHue.Gold,
      ),
    oceanSlate =
      SemanticTone(
        container = EnergyHue.Aqua.core.copy(alpha = 0.18f),
        onContainer = Color(0xFFE1F6FF),
        accent = EnergyHue.Aqua.darkInk,
        hue = EnergyHue.Aqua,
      ),
    heliotrope =
      SemanticTone(
        container = EnergyHue.Violet.core.copy(alpha = 0.18f),
        onContainer = Color(0xFFF0E8FF),
        accent = EnergyHue.Violet.darkInk,
        hue = EnergyHue.Violet,
      ),
  )

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

internal val BrandLightScheme = energyLightColorScheme(EnergyHue.Cobalt)

internal val BrandDarkScheme = energyDarkColorScheme(EnergyHue.Cobalt)
