package io.github.raghavsatyadev.androidworld.desktop.ui.theme

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.defaultScrollbarStyle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AndroidWorldTheme(dark: Boolean, content: @Composable () -> Unit) {
    val isDark = dark
    val semantics = if (isDark) DarkSemanticColors else LightSemanticColors
    val colorScheme = if (isDark) BrandDarkScheme else BrandLightScheme
    val scrollbarStyle = defaultScrollbarStyle().copy(
        unhoverColor = colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
        hoverColor = colorScheme.onSurfaceVariant.copy(alpha = 0.56f),
    )
    CompositionLocalProvider(
        LocalSemanticColors provides semantics,
        LocalScrollbarStyle provides scrollbarStyle,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = appTypography(isDark),
            shapes = AppShapes,
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
    }
}
