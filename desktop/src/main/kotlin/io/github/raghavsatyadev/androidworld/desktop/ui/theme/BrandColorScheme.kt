package io.github.raghavsatyadev.androidworld.desktop.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Robot-lime on deep forest, taken from the AndroidWorld logo.
private val primaryLight = Color(0xFF396500)
private val onPrimaryLight = Color(0xFFFFFFFF)
private val primaryContainerLight = Color(0xFFCBEDA5)
private val onPrimaryContainerLight = Color(0xFF142900)
private val inversePrimaryLight = Color(0xFF9AE647)
private val secondaryLight = Color(0xFF42664B)
private val onSecondaryLight = Color(0xFFFFFFFF)
private val secondaryContainerLight = Color(0xFFC3EDCA)
private val onSecondaryContainerLight = Color(0xFF042A14)
private val tertiaryLight = Color(0xFF006B5D)
private val onTertiaryLight = Color(0xFFFFFFFF)
private val tertiaryContainerLight = Color(0xFF9FF2E0)
private val onTertiaryContainerLight = Color(0xFF002923)
private val backgroundLight = Color(0xFFF9FAF5)
private val onBackgroundLight = Color(0xFF1A1F1A)
private val surfaceLight = Color(0xFFF9FAF5)
private val onSurfaceLight = Color(0xFF1A1F1A)
private val surfaceVariantLight = Color(0xFFE0E8DD)
private val onSurfaceVariantLight = Color(0xFF414941)
private val surfaceTintLight = Color(0xFF396500)
private val inverseSurfaceLight = Color(0xFF2D322D)
private val inverseOnSurfaceLight = Color(0xFFF0F1EC)
private val errorLight = Color(0xFFBA1A1A)
private val onErrorLight = Color(0xFFFFFFFF)
private val errorContainerLight = Color(0xFFFFDAD6)
private val onErrorContainerLight = Color(0xFF500003)
private val outlineLight = Color(0xFF717971)
private val outlineVariantLight = Color(0xFFC1C9BF)
private val scrimLight = Color(0xFF000000)
private val surfaceBrightLight = Color(0xFFF9FAF5)
private val surfaceContainerLowestLight = Color(0xFFFFFFFF)
private val surfaceContainerLowLight = Color(0xFFF3F4EF)
private val surfaceContainerLight = Color(0xFFECEFE8)
private val surfaceContainerHighLight = Color(0xFFE6E9E3)
private val surfaceContainerHighestLight = Color(0xFFE0E4DD)
private val surfaceDimLight = Color(0xFFD7DBD4)
private val primaryFixedLight = Color(0xFFCBEDA5)
private val primaryFixedDimLight = Color(0xFF8FDB3C)
private val onPrimaryFixedLight = Color(0xFF0F2000)
private val onPrimaryFixedVariantLight = Color(0xFF2C5000)
private val secondaryFixedLight = Color(0xFFC3EDCA)
private val secondaryFixedDimLight = Color(0xFFA8D0AF)
private val onSecondaryFixedLight = Color(0xFF00210D)
private val onSecondaryFixedVariantLight = Color(0xFF2A4E34)
private val tertiaryFixedLight = Color(0xFF9FF2E0)
private val tertiaryFixedDimLight = Color(0xFF7DD6C4)
private val onTertiaryFixedLight = Color(0xFF00201B)
private val onTertiaryFixedVariantLight = Color(0xFF005046)

private val primaryDark = Color(0xFF9AE647)
private val onPrimaryDark = Color(0xFF172E00)
private val primaryContainerDark = Color(0xFF294B00)
private val onPrimaryContainerDark = Color(0xFFCEF0A7)
private val inversePrimaryDark = Color(0xFF396500)
private val secondaryDark = Color(0xFFA8D0AF)
private val onSecondaryDark = Color(0xFF092E17)
private val secondaryContainerDark = Color(0xFF264A30)
private val onSecondaryContainerDark = Color(0xFFC6F0CC)
private val tertiaryDark = Color(0xFF7DD6C4)
private val onTertiaryDark = Color(0xFF002E27)
private val tertiaryContainerDark = Color(0xFF004B41)
private val onTertiaryContainerDark = Color(0xFFA2F5E3)
private val backgroundDark = Color(0xFF0F1610)
private val onBackgroundDark = Color(0xFFE3E6E0)
private val surfaceDark = Color(0xFF0F1610)
private val onSurfaceDark = Color(0xFFE3E6E0)
private val surfaceVariantDark = Color(0xFF313C32)
private val onSurfaceVariantDark = Color(0xFFBBC3B9)
private val surfaceTintDark = Color(0xFF9AE647)
private val inverseSurfaceDark = Color(0xFFE3E6E0)
private val inverseOnSurfaceDark = Color(0xFF293029)
private val errorDark = Color(0xFFFFB4AB)
private val onErrorDark = Color(0xFF580003)
private val errorContainerDark = Color(0xFF801B17)
private val onErrorContainerDark = Color(0xFFFFDEDA)
private val outlineDark = Color(0xFF868E85)
private val outlineVariantDark = Color(0xFF3C473D)
private val scrimDark = Color(0xFF000000)
private val surfaceBrightDark = Color(0xFF323C33)
private val surfaceContainerLowestDark = Color(0xFF0A0F0B)
private val surfaceContainerLowDark = Color(0xFF151C16)
private val surfaceContainerDark = Color(0xFF19221B)
private val surfaceContainerHighDark = Color(0xFF212A22)
private val surfaceContainerHighestDark = Color(0xFF29332A)
private val surfaceDimDark = Color(0xFF0D140E)
private val primaryFixedDark = Color(0xFFCBEDA5)
private val primaryFixedDimDark = Color(0xFF8FDB3C)
private val onPrimaryFixedDark = Color(0xFF0F2000)
private val onPrimaryFixedVariantDark = Color(0xFF2C5000)
private val secondaryFixedDark = Color(0xFFC3EDCA)
private val secondaryFixedDimDark = Color(0xFFA8D0AF)
private val onSecondaryFixedDark = Color(0xFF00210D)
private val onSecondaryFixedVariantDark = Color(0xFF2A4E34)
private val tertiaryFixedDark = Color(0xFF9FF2E0)
private val tertiaryFixedDimDark = Color(0xFF7DD6C4)
private val onTertiaryFixedDark = Color(0xFF00201B)
private val onTertiaryFixedVariantDark = Color(0xFF005046)

/** Harmonized container/ink/accent triple for multi-hue Bento KPI tiles. */
@Immutable
data class SemanticTone(
  val container: Color,
  val onContainer: Color,
  val accent: Color,
) {
  val secondaryInk: Color
    get() = onContainer.copy(alpha = 0.76f)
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
        container = Color(0xFFDDF3E4),
        onContainer = Color(0xFF0D3B23),
        accent = Color(0xFF146B3F),
      ),
    amber =
      SemanticTone(
        container = Color(0xFFFAE8C8),
        onContainer = Color(0xFF4A2D00),
        accent = Color(0xFFB56E0E),
      ),
    oceanSlate =
      SemanticTone(
        container = Color(0xFFDCEBF7),
        onContainer = Color(0xFF0F3148),
        accent = Color(0xFF1E6091),
      ),
    heliotrope =
      SemanticTone(
        container = Color(0xFFE8E2F8),
        onContainer = Color(0xFF2A1C52),
        accent = Color(0xFF5E43A3),
      ),
  )

internal val DarkSemanticColors =
  SemanticColors(
    emerald =
      SemanticTone(
        container = Color(0xFF163828),
        onContainer = Color(0xFFD2F7E0),
        accent = Color(0xFF81DFA2),
      ),
    amber =
      SemanticTone(
        container = Color(0xFF3B2B13),
        onContainer = Color(0xFFFFE5BE),
        accent = Color(0xFFE09F3E),
      ),
    oceanSlate =
      SemanticTone(
        container = Color(0xFF182E3F),
        onContainer = Color(0xFFD3EAFF),
        accent = Color(0xFF7CC4F8),
      ),
    heliotrope =
      SemanticTone(
        container = Color(0xFF2B2342),
        onContainer = Color(0xFFE8DDFF),
        accent = Color(0xFFB69DF8),
      ),
  )

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

internal val BrandLightScheme =
  lightColorScheme(
    primary = primaryLight,
    onPrimary = onPrimaryLight,
    primaryContainer = primaryContainerLight,
    onPrimaryContainer = onPrimaryContainerLight,
    inversePrimary = inversePrimaryLight,
    secondary = secondaryLight,
    onSecondary = onSecondaryLight,
    secondaryContainer = secondaryContainerLight,
    onSecondaryContainer = onSecondaryContainerLight,
    tertiary = tertiaryLight,
    onTertiary = onTertiaryLight,
    tertiaryContainer = tertiaryContainerLight,
    onTertiaryContainer = onTertiaryContainerLight,
    background = backgroundLight,
    onBackground = onBackgroundLight,
    surface = surfaceLight,
    onSurface = onSurfaceLight,
    surfaceVariant = surfaceVariantLight,
    onSurfaceVariant = onSurfaceVariantLight,
    surfaceTint = surfaceTintLight,
    inverseSurface = inverseSurfaceLight,
    inverseOnSurface = inverseOnSurfaceLight,
    error = errorLight,
    onError = onErrorLight,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    outline = outlineLight,
    outlineVariant = outlineVariantLight,
    scrim = scrimLight,
    surfaceBright = surfaceBrightLight,
    surfaceContainer = surfaceContainerLight,
    surfaceContainerHigh = surfaceContainerHighLight,
    surfaceContainerHighest = surfaceContainerHighestLight,
    surfaceContainerLow = surfaceContainerLowLight,
    surfaceContainerLowest = surfaceContainerLowestLight,
    surfaceDim = surfaceDimLight,
    primaryFixed = primaryFixedLight,
    primaryFixedDim = primaryFixedDimLight,
    onPrimaryFixed = onPrimaryFixedLight,
    onPrimaryFixedVariant = onPrimaryFixedVariantLight,
    secondaryFixed = secondaryFixedLight,
    secondaryFixedDim = secondaryFixedDimLight,
    onSecondaryFixed = onSecondaryFixedLight,
    onSecondaryFixedVariant = onSecondaryFixedVariantLight,
    tertiaryFixed = tertiaryFixedLight,
    tertiaryFixedDim = tertiaryFixedDimLight,
    onTertiaryFixed = onTertiaryFixedLight,
    onTertiaryFixedVariant = onTertiaryFixedVariantLight,
  )

internal val BrandDarkScheme =
  darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = primaryContainerDark,
    onPrimaryContainer = onPrimaryContainerDark,
    inversePrimary = inversePrimaryDark,
    secondary = secondaryDark,
    onSecondary = onSecondaryDark,
    secondaryContainer = secondaryContainerDark,
    onSecondaryContainer = onSecondaryContainerDark,
    tertiary = tertiaryDark,
    onTertiary = onTertiaryDark,
    tertiaryContainer = tertiaryContainerDark,
    onTertiaryContainer = onTertiaryContainerDark,
    background = backgroundDark,
    onBackground = onBackgroundDark,
    surface = surfaceDark,
    onSurface = onSurfaceDark,
    surfaceVariant = surfaceVariantDark,
    onSurfaceVariant = onSurfaceVariantDark,
    surfaceTint = surfaceTintDark,
    inverseSurface = inverseSurfaceDark,
    inverseOnSurface = inverseOnSurfaceDark,
    error = errorDark,
    onError = onErrorDark,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    outline = outlineDark,
    outlineVariant = outlineVariantDark,
    scrim = scrimDark,
    surfaceBright = surfaceBrightDark,
    surfaceContainer = surfaceContainerDark,
    surfaceContainerHigh = surfaceContainerHighDark,
    surfaceContainerHighest = surfaceContainerHighestDark,
    surfaceContainerLow = surfaceContainerLowDark,
    surfaceContainerLowest = surfaceContainerLowestDark,
    surfaceDim = surfaceDimDark,
    primaryFixed = primaryFixedDark,
    primaryFixedDim = primaryFixedDimDark,
    onPrimaryFixed = onPrimaryFixedDark,
    onPrimaryFixedVariant = onPrimaryFixedVariantDark,
    secondaryFixed = secondaryFixedDark,
    secondaryFixedDim = secondaryFixedDimDark,
    onSecondaryFixed = onSecondaryFixedDark,
    onSecondaryFixedVariant = onSecondaryFixedVariantDark,
    tertiaryFixed = tertiaryFixedDark,
    tertiaryFixedDim = tertiaryFixedDimDark,
    onTertiaryFixed = onTertiaryFixedDark,
    onTertiaryFixedVariant = onTertiaryFixedVariantDark,
  )
