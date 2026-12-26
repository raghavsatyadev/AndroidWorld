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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
    val resolvedHover = hoverColor ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    val fill by animateColorAsState(
        targetValue = if (hovered) resolvedHover else baseColor,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "desktopHover",
    )
    this.clip(shape).background(fill, shape).hoverable(interactionSource)
}

/**
 * Fixed-size slot for swapping an action button (e.g. a 48.dp [androidx.compose.material3.IconButton])
 * with a [LoadingIndicator] without causing vertical or horizontal layout jumps.
 */
@Composable
fun StableBusySlot(
    busy: Boolean,
    size: Dp = 48.dp,
    indicatorSize: Dp = 32.dp,
    modifier: Modifier = Modifier,
    idle: @Composable () -> Unit,
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (busy) LoadingIndicator(Modifier.size(indicatorSize)) else idle()
    }
}

/**
 * Wraps vertically scrollable content with a docked desktop [VerticalScrollbar] and reserves
 * trailing padding so the scrollbar never overlaps content or controls.
 */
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
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 4.dp, bottom = 4.dp),
        )
    }
}

/**
 * Wraps a [androidx.compose.foundation.lazy.LazyColumn] with a docked desktop [VerticalScrollbar]
 * and reserves trailing padding so the scrollbar never overlaps content or controls.
 */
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
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 2.dp, top = 4.dp, bottom = 4.dp),
        )
    }
}

/**
 * Titled M3E container on the calm `surfaceContainerLow` step with zero muddy elevation shadow.
 */
@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                trailing()
            }
            content()
        }
    }
}

/** Centered empty / waiting state with an icon or the expressive loading indicator. */
@Composable
fun EmptyState(text: String, icon: ImageVector? = null, loading: Boolean = false, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when {
                loading -> LoadingIndicator(Modifier.size(64.dp))
                icon != null -> {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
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

/** A flat tonal label/value tile used inside detail views (zero border, zero shadow). */
@Composable
fun FactTile(label: String, value: String, modifier: Modifier = Modifier, monoValue: Boolean = false) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = if (monoValue) {
                    MaterialTheme.typography.titleMedium.copy(fontFamily = AppMonoFontFamily)
                } else {
                    MaterialTheme.typography.titleMedium
                },
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Multi-hue semantic Bento KPI tile placed directly on the screen canvas (never nested inside a card).
 * Uses hue-tinted secondary ink (`tone.secondaryInk`) rather than neutral grey.
 */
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
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = tone.container,
        contentColor = tone.onContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (icon != null) {
                    Icon(icon, null, Modifier.size(18.dp), tint = tone.accent)
                }
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = tone.secondaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                value,
                style = if (monoValue) {
                    MaterialTheme.typography.headlineSmall.copy(fontFamily = AppMonoFontFamily)
                } else {
                    MaterialTheme.typography.headlineSmall
                },
                color = tone.onContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (progress != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(tone.onContainer.copy(alpha = 0.14f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(tone.accent),
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = tone.secondaryInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
