package io.github.raghavsatyadev.androidworld.desktop.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// OKLCH-tuned sage-ivory light & forest-dusk dark schemes (Greenwave / Heliotrope M3E profile).
private val primaryLight = Color(0xFF146B3F)
private val onPrimaryLight = Color(0xFFFFFFFF)
private val primaryContainerLight = Color(0xFFC6F2D4)
private val onPrimaryContainerLight = Color(0xFF07391E)
private val inversePrimaryLight = Color(0xFF81DFA2)
private val secondaryLight = Color(0xFF3E6350)
private val onSecondaryLight = Color(0xFFFFFFFF)
private val secondaryContainerLight = Color(0xFFD5E9DD)
private val onSecondaryContainerLight = Color(0xFF133525)
private val tertiaryLight = Color(0xFF8A580C)
private val onTertiaryLight = Color(0xFFFFFFFF)
private val tertiaryContainerLight = Color(0xFFFCE2B8)
private val onTertiaryContainerLight = Color(0xFF422700)
private val backgroundLight = Color(0xFFF7F9F6)
private val onBackgroundLight = Color(0xFF151D18)
private val surfaceLight = Color(0xFFF7F9F6)
private val onSurfaceLight = Color(0xFF151D18)
private val surfaceVariantLight = Color(0xFFDCE5DD)
private val onSurfaceVariantLight = Color(0xFF414F46)
private val surfaceTintLight = Color(0xFF146B3F)
private val inverseSurfaceLight = Color(0xFF28332C)
private val inverseOnSurfaceLight = Color(0xFFEEF5EF)
private val errorLight = Color(0xFFB3261E)
private val onErrorLight = Color(0xFFFFFFFF)
private val errorContainerLight = Color(0xFFF9DEDC)
private val onErrorContainerLight = Color(0xFF410E0B)
private val outlineLight = Color(0xFF6F7E74)
private val outlineVariantLight = Color(0xFFC0CCC3)
private val scrimLight = Color(0xFF000000)
private val surfaceBrightLight = Color(0xFFFCFDFB)
private val surfaceContainerLowestLight = Color(0xFFFFFFFF)
private val surfaceContainerLowLight = Color(0xFFF0F4EE)
private val surfaceContainerLight = Color(0xFFEAEFE7)
private val surfaceContainerHighLight = Color(0xFFE3E9DF)
private val surfaceContainerHighestLight = Color(0xFFDCE3D8)
private val surfaceDimLight = Color(0xFFD5DDD1)
private val primaryFixedLight = Color(0xFFC6F2D4)
private val primaryFixedDimLight = Color(0xFF81DFA2)
private val onPrimaryFixedLight = Color(0xFF052E17)
private val onPrimaryFixedVariantLight = Color(0xFF0F5531)
private val secondaryFixedLight = Color(0xFFD5E9DD)
private val secondaryFixedDimLight = Color(0xFFB8D4C4)
private val onSecondaryFixedLight = Color(0xFF0E291C)
private val onSecondaryFixedVariantLight = Color(0xFF2B4D3C)
private val tertiaryFixedLight = Color(0xFFFCE2B8)
private val tertiaryFixedDimLight = Color(0xFFE09F3E)
private val onTertiaryFixedLight = Color(0xFF331D00)
private val onTertiaryFixedVariantLight = Color(0xFF6A4204)

private val primaryDark = Color(0xFF81DFA2)
private val onPrimaryDark = Color(0xFF06391F)
private val primaryContainerDark = Color(0xFF154E2F)
private val onPrimaryContainerDark = Color(0xFFBDF5CE)
private val inversePrimaryDark = Color(0xFF146B3F)
private val secondaryDark = Color(0xFFA7CBB8)
private val onSecondaryDark = Color(0xFF143526)
private val secondaryContainerDark = Color(0xFF294B3B)
private val onSecondaryContainerDark = Color(0xFFC3E8D4)
private val tertiaryDark = Color(0xFFE09F3E)
private val onTertiaryDark = Color(0xFF3E2400)
private val tertiaryContainerDark = Color(0xFF4F350B)
private val onTertiaryContainerDark = Color(0xFFFFDEA8)
private val backgroundDark = Color(0xFF111714)
private val onBackgroundDark = Color(0xFFE1EAE3)
private val surfaceDark = Color(0xFF111714)
private val onSurfaceDark = Color(0xFFE1EAE3)
private val surfaceVariantDark = Color(0xFF26332C)
private val onSurfaceVariantDark = Color(0xFFB5C4BA)
private val surfaceTintDark = Color(0xFF81DFA2)
private val inverseSurfaceDark = Color(0xFFE1EAE3)
private val inverseOnSurfaceDark = Color(0xFF26312A)
private val errorDark = Color(0xFFFFB4AB)
private val onErrorDark = Color(0xFF690005)
private val errorContainerDark = Color(0xFF8C1D18)
private val onErrorContainerDark = Color(0xFFFFDAD6)
private val outlineDark = Color(0xFF7F9086)
private val outlineVariantDark = Color(0xFF3A4940)
private val scrimDark = Color(0xFF000000)
private val surfaceBrightDark = Color(0xFF324039)
private val surfaceContainerLowestDark = Color(0xFF0C110E)
private val surfaceContainerLowDark = Color(0xFF161E1A)
private val surfaceContainerDark = Color(0xFF1B2420)
private val surfaceContainerHighDark = Color(0xFF212C27)
private val surfaceContainerHighestDark = Color(0xFF29352F)
private val surfaceDimDark = Color(0xFF0E1411)
private val primaryFixedDark = Color(0xFFC6F2D4)
private val primaryFixedDimDark = Color(0xFF81DFA2)
private val onPrimaryFixedDark = Color(0xFF052E17)
private val onPrimaryFixedVariantDark = Color(0xFF0F5531)
private val secondaryFixedDark = Color(0xFFD5E9DD)
private val secondaryFixedDimDark = Color(0xFFB8D4C4)
private val onSecondaryFixedDark = Color(0xFF0E291C)
private val onSecondaryFixedVariantDark = Color(0xFF2B4D3C)
private val tertiaryFixedDark = Color(0xFFFCE2B8)
private val tertiaryFixedDimDark = Color(0xFFE09F3E)
private val onTertiaryFixedDark = Color(0xFF331D00)
private val onTertiaryFixedVariantDark = Color(0xFF6A4204)

/** Harmonized container/ink/accent triple for multi-hue Bento KPI tiles. */
@Immutable
data class SemanticTone(
    val container: Color,
    val onContainer: Color,
    val accent: Color,
) {
    val secondaryInk: Color get() = onContainer.copy(alpha = 0.76f)
}

@Immutable
data class SemanticColors(
    val emerald: SemanticTone,
    val amber: SemanticTone,
    val oceanSlate: SemanticTone,
    val heliotrope: SemanticTone,
)

internal val LightSemanticColors = SemanticColors(
    emerald = SemanticTone(
        container = Color(0xFFDDF3E4),
        onContainer = Color(0xFF0D3B23),
        accent = Color(0xFF146B3F),
    ),
    amber = SemanticTone(
        container = Color(0xFFFAE8C8),
        onContainer = Color(0xFF4A2D00),
        accent = Color(0xFFB56E0E),
    ),
    oceanSlate = SemanticTone(
        container = Color(0xFFDCEBF7),
        onContainer = Color(0xFF0F3148),
        accent = Color(0xFF1E6091),
    ),
    heliotrope = SemanticTone(
        container = Color(0xFFE8E2F8),
        onContainer = Color(0xFF2A1C52),
        accent = Color(0xFF5E43A3),
    ),
)

internal val DarkSemanticColors = SemanticColors(
    emerald = SemanticTone(
        container = Color(0xFF163828),
        onContainer = Color(0xFFD2F7E0),
        accent = Color(0xFF81DFA2),
    ),
    amber = SemanticTone(
        container = Color(0xFF3B2B13),
        onContainer = Color(0xFFFFE5BE),
        accent = Color(0xFFE09F3E),
    ),
    oceanSlate = SemanticTone(
        container = Color(0xFF182E3F),
        onContainer = Color(0xFFD3EAFF),
        accent = Color(0xFF7CC4F8),
    ),
    heliotrope = SemanticTone(
        container = Color(0xFF2B2342),
        onContainer = Color(0xFFE8DDFF),
        accent = Color(0xFFB69DF8),
    ),
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

internal val BrandLightScheme = lightColorScheme(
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

internal val BrandDarkScheme = darkColorScheme(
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
