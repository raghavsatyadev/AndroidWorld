package io.github.raghavsatyadev.androidworld.desktop.ui.theme

import androidx.compose.foundation.LocalScrollbarStyle
import androidx.compose.foundation.defaultScrollbarStyle
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue
import io.github.raghavsatyadev.appkit.motion.LocalReduceMotion

private const val SPI_GETCLIENTAREAANIMATION = 0x1042

@Suppress("FunctionName")
private interface User32Motion : StdCallLibrary {
  fun SystemParametersInfo(action: Int, param: Int, value: IntByReference, flags: Int): Boolean

  companion object {
    val INSTANCE: User32Motion =
      Native.load("user32", User32Motion::class.java, W32APIOptions.DEFAULT_OPTIONS)
  }
}

private fun isSystemReduceMotionEnabled(): Boolean {
  if (!Platform.isWindows()) return false
  return runCatching {
      val enabled = IntByReference(1)
      User32Motion.INSTANCE.SystemParametersInfo(SPI_GETCLIENTAREAANIMATION, 0, enabled, 0) &&
        enabled.value == 0
    }
    .getOrDefault(false)
}

private val AppShapes =
  Shapes(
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
  val scrollbarStyle =
    defaultScrollbarStyle().copy(
      unhoverColor = colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
      hoverColor = colorScheme.onSurfaceVariant.copy(alpha = 0.56f),
    )
  val inPreview = LocalInspectionMode.current
  val reduceMotion =
    remember(inPreview) { if (inPreview) false else isSystemReduceMotionEnabled() }
  CompositionLocalProvider(
    LocalAppEnergyHue provides EnergyHue.Cobalt,
    LocalSemanticColors provides semantics,
    LocalScrollbarStyle provides scrollbarStyle,
    LocalReduceMotion provides reduceMotion,
  ) {
    MaterialExpressiveTheme(
      colorScheme = colorScheme,
      typography = appTypography(isDark),
      shapes = AppShapes,
      motionScheme = MotionScheme.expressive(),
    ) {
      CompositionLocalProvider(
        LocalContentColor provides colorScheme.onBackground,
        content = content,
      )
    }
  }
}
