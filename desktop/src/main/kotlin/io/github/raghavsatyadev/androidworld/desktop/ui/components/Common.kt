package io.github.raghavsatyadev.androidworld.desktop.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.SemanticTone
import io.github.raghavsatyadev.appkit.energy.EnergyBar
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySectionHeader
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import io.github.raghavsatyadev.appkit.energy.LocalAppEnergyHue

/**
 * Subtle desktop pointer hover tint animated with [MaterialTheme.motionScheme.fastEffectsSpec].
 * Changes colour only — never shifts layout or scale.
 */
fun Modifier.desktopHover(
  shape: Shape,
  baseColor: Color = Color.Transparent,
  hoverColor: Color? = null,
): Modifier = composed {
  val interactionSource = remember { MutableInteractionSource() }
  val hovered by interactionSource.collectIsHoveredAsState()
  val resolvedHover = hoverColor ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
  val fill by
    animateColorAsState(
      targetValue = if (hovered) resolvedHover else baseColor,
      animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
      label = "desktopHover",
    )
  this.clip(shape).background(fill, shape).hoverable(interactionSource)
}

/** Fixed-size slot swapping an action button with an [EnergyOpenRing] without layout jumps. */
@Composable
fun StableBusySlot(
  busy: Boolean,
  size: Dp = 48.dp,
  indicatorSize: Dp = 28.dp,
  modifier: Modifier = Modifier,
  idle: @Composable () -> Unit,
) {
  Box(modifier.size(size), contentAlignment = Alignment.Center) {
    if (busy) EnergyOpenRing(hue = LocalAppEnergyHue.current, size = indicatorSize) else idle()
  }
}

/** Wraps vertically scrollable content with a docked desktop [VerticalScrollbar]. */
@Composable
fun ScrollbarBox(
  scrollState: ScrollState,
  modifier: Modifier = Modifier,
  scrollbarEndPadding: Dp = 14.dp,
  content: @Composable BoxScope.(Modifier) -> Unit,
) {
  Box(modifier) {
    content(Modifier.fillMaxSize().padding(end = scrollbarEndPadding))
    VerticalScrollbar(
      adapter = rememberScrollbarAdapter(scrollState),
      modifier =
        Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 4.dp, bottom = 4.dp),
    )
  }
}

/** Wraps a [androidx.compose.foundation.lazy.LazyColumn] with a docked desktop [VerticalScrollbar]. */
@Composable
fun ScrollbarBox(
  listState: LazyListState,
  modifier: Modifier = Modifier,
  scrollbarEndPadding: Dp = 14.dp,
  content: @Composable BoxScope.(Modifier) -> Unit,
) {
  Box(modifier) {
    content(Modifier.fillMaxSize().padding(end = scrollbarEndPadding))
    VerticalScrollbar(
      adapter = rememberScrollbarAdapter(listState),
      modifier =
        Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 4.dp, bottom = 4.dp),
    )
  }
}

/** Titled smoked/frost [GlassPanel] section container with luminous [EnergySectionHeader]. */
@Composable
fun SectionCard(
  title: String,
  modifier: Modifier = Modifier,
  hue: EnergyHue? = null,
  glow: Float = 0f,
  containerColor: Color = Color.Unspecified,
  trailing: @Composable () -> Unit = {},
  content: @Composable ColumnScope.() -> Unit,
) {
  @Suppress("UNUSED_VARIABLE") val ignored = containerColor
  GlassPanel(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.extraLarge,
    hue = hue,
    glow = { glow },
  ) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(Modifier.weight(1f)) {
          EnergySectionHeader(title = title, hue = hue ?: LocalAppEnergyHue.current)
        }
        trailing()
      }
      content()
    }
  }
}

/** Centered empty / waiting state with a glass icon badge or [EnergyOpenRing]. */
@Composable
fun EmptyState(
  text: String,
  icon: ImageVector? = null,
  loading: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val hue = LocalAppEnergyHue.current
  Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      when {
        loading -> EnergyOpenRing(hue = hue, size = 56.dp)
        icon != null -> {
          GlassPanel(
            shape = CircleShape,
            hue = hue,
            glow = { 0.45f },
            modifier = Modifier.size(72.dp),
          ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              Icon(icon, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
      Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 48.dp).widthIn(max = 560.dp),
      )
    }
  }
}

/** A quiet glass label/value tile used inside detail views. */
@Composable
fun FactTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  monoValue: Boolean = false,
) {
  GlassPanel(modifier = modifier, shape = MaterialTheme.shapes.large) {
    Column(
      Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        value,
        style =
          if (monoValue) {
            MaterialTheme.typography.titleMedium.copy(fontFamily = AppMonoFontFamily)
          } else {
            MaterialTheme.typography.titleMedium
          },
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

/** Multi-hue Borealis glass KPI tile with optional [EnergyBar] gauge. */
@Composable
fun SemanticStatTile(
  label: String,
  value: String,
  tone: SemanticTone,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  icon: ImageVector? = null,
  progress: Float? = null,
  monoValue: Boolean = false,
) {
  GlassPanel(
    modifier = modifier,
    shape = MaterialTheme.shapes.large,
    hue = tone.hue,
    glow = { 0.36f },
  ) {
    Column(
      Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (icon != null) {
          Icon(icon, null, Modifier.size(18.dp), tint = tone.accent)
        }
        Text(
          label,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        value,
        style =
          if (monoValue) {
            MaterialTheme.typography.headlineSmall.copy(
              fontFamily = AppMonoFontFamily,
              fontFeatureSettings = "tnum",
            )
          } else {
            MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum")
          },
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (progress != null) {
        EnergyBar(
          progress = { progress.coerceIn(0f, 1f) },
          hue = tone.hue,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      if (!subtitle.isNullOrBlank()) {
        Text(
          subtitle,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
