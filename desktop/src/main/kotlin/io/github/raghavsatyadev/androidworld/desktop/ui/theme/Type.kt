package io.github.raghavsatyadev.androidworld.desktop.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as PlatformFont
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

private const val GFLEX_RESOURCE = "font/gflex_variable.ttf"
private const val TABULAR_FIGURES = "tnum"

private val gflexBytes: ByteArray by lazy {
    (Thread.currentThread().contextClassLoader?.getResourceAsStream(GFLEX_RESOURCE)
        ?: GflexFontAnchor::class.java.classLoader?.getResourceAsStream(GFLEX_RESOURCE)
        ?: error("Missing bundled font resource: $GFLEX_RESOURCE"))
        .use { it.readAllBytes() }
}

private object GflexFontAnchor

private fun gflexFont(
    weight: FontWeight,
    opsz: Float,
    rond: Float,
    wdth: Float = 100f,
    grad: Float = 0f,
): Font {
    val identity = "gflex:w=${weight.weight}:opsz=$opsz:rond=$rond:wdth=$wdth:grad=$grad"
    return PlatformFont(
        identity = identity,
        getData = { gflexBytes },
        weight = weight,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(weight.weight),
            FontVariation.width(wdth),
            FontVariation.Setting("opsz", opsz),
            FontVariation.Setting("ROND", rond),
            FontVariation.Setting("GRAD", grad),
        ),
    )
}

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

@Composable
fun appTypography(darkTheme: Boolean): Typography = remember(darkTheme) {
    buildAppTypography(darkTheme)
}

internal fun buildAppTypography(darkTheme: Boolean): Typography {
    val bodyGrade = if (darkTheme) -25f else 0f
    val displayGrade = if (darkTheme) -12f else 0f

    val displayHeroFamily = FontFamily(
        gflexFont(FontWeight.SemiBold, opsz = 96f, rond = 55f, wdth = 104f, grad = displayGrade),
        gflexFont(FontWeight.Bold, opsz = 96f, rond = 55f, wdth = 104f, grad = displayGrade),
    )
    val displayMidFamily = FontFamily(
        gflexFont(FontWeight.SemiBold, opsz = 72f, rond = 55f, wdth = 104f, grad = displayGrade),
        gflexFont(FontWeight.Bold, opsz = 72f, rond = 55f, wdth = 104f, grad = displayGrade),
    )
    val headlineFamily = FontFamily(
        gflexFont(FontWeight.Medium, opsz = 48f, rond = 55f, wdth = 104f, grad = displayGrade),
        gflexFont(FontWeight.SemiBold, opsz = 48f, rond = 55f, wdth = 104f, grad = displayGrade),
        gflexFont(FontWeight.Bold, opsz = 48f, rond = 55f, wdth = 104f, grad = displayGrade),
    )
    val titleBodyFamily = FontFamily(
        gflexFont(FontWeight.Normal, opsz = 18f, rond = 15f, wdth = 100f, grad = bodyGrade),
        gflexFont(FontWeight.Medium, opsz = 18f, rond = 15f, wdth = 100f, grad = bodyGrade),
        gflexFont(FontWeight.SemiBold, opsz = 18f, rond = 15f, wdth = 100f, grad = bodyGrade),
        gflexFont(FontWeight.Bold, opsz = 18f, rond = 15f, wdth = 100f, grad = bodyGrade),
    )
    val compactBodyFamily = FontFamily(
        gflexFont(FontWeight.Normal, opsz = 14f, rond = 15f, wdth = 100f, grad = bodyGrade),
        gflexFont(FontWeight.Medium, opsz = 14f, rond = 15f, wdth = 100f, grad = bodyGrade),
        gflexFont(FontWeight.SemiBold, opsz = 14f, rond = 15f, wdth = 100f, grad = bodyGrade),
    )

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
