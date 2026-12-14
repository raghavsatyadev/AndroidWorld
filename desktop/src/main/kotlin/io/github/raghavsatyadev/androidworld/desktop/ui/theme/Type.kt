package io.github.raghavsatyadev.androidworld.desktop.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.appkit.theme.ui.flexFontFamily

private const val TABULAR_FIGURES = "tnum"

/** Monospace family reserved strictly for logcat, shell commands, package names, and device serials/ABIs. */
val AppMonoFontFamily: FontFamily = FontFamily.Monospace

/** Crisp tabular monospace style for terminal lines, logcat, package IDs, and device serials. */
val MonoCodeStyle: TextStyle = TextStyle(
    fontFamily = AppMonoFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    fontFeatureSettings = TABULAR_FIGURES,
)

/** Google Sans Flex (AppKit `:theme-ui`) at per-role optical sizes; grade drops a little in dark. */
@Composable
fun appTypography(darkTheme: Boolean): Typography {
    val bodyGrade = if (darkTheme) -25f else 0f
    val displayGrade = if (darkTheme) -12f else 0f
    val displayHeroFamily = flexFontFamily(opsz = 96f, wdth = 104f, rond = 55f, grad = displayGrade)
    val displayMidFamily = flexFontFamily(opsz = 72f, wdth = 104f, rond = 55f, grad = displayGrade)
    val headlineFamily = flexFontFamily(opsz = 48f, wdth = 104f, rond = 55f, grad = displayGrade)
    val titleBodyFamily = flexFontFamily(opsz = 18f, wdth = 100f, rond = 15f, grad = bodyGrade)
    val compactBodyFamily = flexFontFamily(opsz = 14f, wdth = 100f, rond = 15f, grad = bodyGrade)
    return remember(displayHeroFamily, displayMidFamily, headlineFamily, titleBodyFamily, compactBodyFamily) {
        buildAppTypography(displayHeroFamily, displayMidFamily, headlineFamily, titleBodyFamily, compactBodyFamily)
    }
}

private fun buildAppTypography(
    displayHeroFamily: FontFamily,
    displayMidFamily: FontFamily,
    headlineFamily: FontFamily,
    titleBodyFamily: FontFamily,
    compactBodyFamily: FontFamily,
): Typography {
    val baseline = Typography()
    return Typography(
        displayLarge = baseline.displayLarge.copy(
            fontFamily = displayHeroFamily,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.025).em,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        displayMedium = baseline.displayMedium.copy(
            fontFamily = displayMidFamily,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.022).em,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        displaySmall = baseline.displaySmall.copy(
            fontFamily = displayMidFamily,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.02).em,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        headlineLarge = baseline.headlineLarge.copy(
            fontFamily = headlineFamily,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.02).em,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        headlineMedium = baseline.headlineMedium.copy(
            fontFamily = headlineFamily,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.018).em,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        headlineSmall = baseline.headlineSmall.copy(
            fontFamily = headlineFamily,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.015).em,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        titleLarge = baseline.titleLarge.copy(
            fontFamily = titleBodyFamily,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.01).em,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        titleMedium = baseline.titleMedium.copy(
            fontFamily = titleBodyFamily,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        titleSmall = baseline.titleSmall.copy(
            fontFamily = compactBodyFamily,
            fontWeight = FontWeight.Medium,
        ),
        bodyLarge = baseline.bodyLarge.copy(
            fontFamily = titleBodyFamily,
            fontWeight = FontWeight.Normal,
        ),
        bodyMedium = baseline.bodyMedium.copy(
            fontFamily = compactBodyFamily,
            fontWeight = FontWeight.Normal,
        ),
        bodySmall = baseline.bodySmall.copy(
            fontFamily = compactBodyFamily,
            fontWeight = FontWeight.Normal,
        ),
        labelLarge = baseline.labelLarge.copy(
            fontFamily = compactBodyFamily,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        labelMedium = baseline.labelMedium.copy(
            fontFamily = compactBodyFamily,
            fontWeight = FontWeight.Medium,
            fontFeatureSettings = TABULAR_FIGURES,
        ),
        labelSmall = baseline.labelSmall.copy(
            fontFamily = compactBodyFamily,
            fontWeight = FontWeight.Medium,
        ),
    )
}
