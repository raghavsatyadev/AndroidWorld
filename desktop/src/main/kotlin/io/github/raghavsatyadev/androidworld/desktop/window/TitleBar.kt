package io.github.raghavsatyadev.androidworld.desktop.window

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import kotlinx.coroutines.delay

internal val TitleBarHeight = 40.dp
internal val CaptionButtonWidth = 46.dp
internal const val CAPTION_BUTTON_COUNT = 3

/** Windows 11's colour for a hovered close button. */
private val CloseRed = Color(0xFFC42B1C)

/**
 * The app's own title bar: logo and [title] at the left, minimise, maximise or restore, and close at
 * the right, in the app's Material colours. Empty space drags the window (the Windows hook reports it
 * as the caption). The maximise button's hover and press come from the hook through [maxHovered] and
 * [maxPressed], because Windows owns that button's mouse events for its snap layouts flyout; pass
 * `null` to let Compose track them.
 */
@Composable
fun TitleBar(
    title: String,
    icon: Painter,
    maximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    maxHovered: Boolean? = null,
    maxPressed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier) {
        Row(Modifier.fillMaxWidth().height(TitleBarHeight), verticalAlignment = Alignment.CenterVertically) {
            Image(icon, contentDescription = null, modifier = Modifier.padding(start = 14.dp).size(20.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp).weight(1f),
            )
            CaptionButton("Minimize", onClick = onMinimize) { color ->
                val y = size.height / 2
                drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            CaptionButton(
                label = if (maximized) "Restore down" else "Maximize",
                onClick = onToggleMaximize,
                externalHover = maxHovered,
                externalPressed = maxPressed,
            ) { color -> if (maximized) restoreGlyph(color) else drawRect(color, style = Stroke(1.dp.toPx())) }
            CaptionButton(
                label = "Close",
                onClick = onClose,
                hoverColor = CloseRed,
                hoverContent = Color.White,
            ) { color ->
                val width = 1.dp.toPx()
                drawLine(color, Offset.Zero, Offset(size.width, size.height), width)
                drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), width)
            }
        }
    }
}

/** Two overlapping squares, like the system's restore glyph. */
private fun DrawScope.restoreGlyph(color: Color) {
    val stroke = 1.dp.toPx()
    val offset = size.width * 0.2f
    val box = Size(size.width - offset, size.height - offset)
    drawRect(color, Offset(0f, offset), box, style = Stroke(stroke))
    drawLine(color, Offset(offset, offset), Offset(offset, 0f), stroke)
    drawLine(color, Offset(offset, 0f), Offset(size.width, 0f), stroke)
    drawLine(color, Offset(size.width, 0f), Offset(size.width, box.height), stroke)
    drawLine(color, Offset(size.width, box.height), Offset(box.width, box.height), stroke)
}

/**
 * One window button: full title-bar height, so the top screen edge is on it when maximised, with a
 * tonal hover (or [hoverColor]), a tooltip and a content description. [externalHover] replaces
 * Compose's own hover tracking when Windows owns the button's mouse events.
 */
@Composable
private fun CaptionButton(
    label: String,
    onClick: () -> Unit,
    hoverColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
    hoverContent: Color = MaterialTheme.colorScheme.onSurface,
    externalHover: Boolean? = null,
    externalPressed: Boolean = false,
    glyph: DrawScope.(Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val composeHovered by interaction.collectIsHoveredAsState()
    val composePressed by interaction.collectIsPressedAsState()
    val hovered = externalHover ?: composeHovered
    val pressed = if (externalHover != null) externalPressed else composePressed
    val background by animateColorAsState(
        when {
            pressed -> hoverColor.copy(alpha = (hoverColor.alpha * 0.8f).coerceAtLeast(0.12f))
            hovered -> hoverColor
            else -> hoverColor.copy(alpha = 0f)
        },
        label = "captionBackground",
    )
    val tint = if (hovered || pressed) hoverContent else MaterialTheme.colorScheme.onSurfaceVariant
    val tooltip = rememberTooltipState(isPersistent = externalHover != null)
    if (externalHover != null) {
        // Compose never sees this button's hover, so the tooltip follows the hook's hover instead.
        LaunchedEffect(hovered) {
            if (hovered) {
                delay(600)
                tooltip.show()
            } else {
                tooltip.dismiss()
            }
        }
    }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(label) } },
        state = tooltip,
        enableUserInput = externalHover == null,
    ) {
        Box(
            Modifier.width(CaptionButtonWidth)
                .fillMaxHeight()
                .background(background)
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClickLabel = label,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(10.dp)) { glyph(tint) }
        }
    }
}

@Suppress("DEPRECATION") // classpath painterResource, as for the window icon
@Composable
private fun TitleBarPreviewContent(dark: Boolean, maximized: Boolean) {
    PreviewSurface(dark) {
        TitleBar(
            title = "AndroidWorld",
            icon = painterResource("androidworld-logo.svg"),
            maximized = maximized,
            onMinimize = {},
            onToggleMaximize = {},
            onClose = {},
        )
    }
}

@Preview
@Composable
private fun TitleBarLightPreview() = TitleBarPreviewContent(dark = false, maximized = false)

@Preview
@Composable
private fun TitleBarDarkPreview() = TitleBarPreviewContent(dark = true, maximized = true)
