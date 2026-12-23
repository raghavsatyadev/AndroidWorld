package io.github.raghavsatyadev.androidworld.desktop.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.loadSvgPainter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberDialogState
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AndroidWorldTheme
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import java.awt.GraphicsEnvironment
import java.awt.Image
import java.awt.Point
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import java.awt.image.BufferedImage
import javax.imageio.ImageIO
import kotlin.math.roundToInt

/** Physical screen coordinates reported by AWT `TrayIcon` mouse events. */
data class TrayAnchor(val xPx: Int, val yPx: Int, val stamp: Long = System.nanoTime())

private val FlyoutMenuWidth = 220.dp
private val FlyoutShadowMargin = 8.dp
private val FlyoutOuterShape = RoundedCornerShape(8.dp)
private val FlyoutItemShape = RoundedCornerShape(4.dp)

/**
 * Registers the system notification-area icon (`java.awt.TrayIcon` with `popup = null`) and hosts
 * a Windows 11 Fluent-styled Compose [DialogWindow] flyout on right-click.
 */
@Composable
fun AndroidWorldTrayHost(
    mcpStatus: McpStatus,
    darkTheme: Boolean,
    recordingActive: Boolean = false,
    onTrayAvailable: (Boolean) -> Unit = {},
    onShowWindow: () -> Unit,
    onQuit: () -> Unit,
) {
    val supported = remember { runCatching { SystemTray.isSupported() }.getOrDefault(false) }
    if (!supported) {
        LaunchedEffect(Unit) { onTrayAvailable(false) }
        return
    }

    var anchor by remember { mutableStateOf<TrayAnchor?>(null) }
    val tooltip = remember(mcpStatus.running, mcpStatus.url, recordingActive) {
        buildList {
            add("AndroidWorld")
            if (recordingActive) add("Recording")
            if (mcpStatus.running && !mcpStatus.url.isNullOrBlank()) add("MCP on (${mcpStatus.url})")
        }.joinToString(" · ")
    }

    val trayIcon = remember {
        runCatching {
            val tray = SystemTray.getSystemTray()
            val iconSize = tray.trayIconSize
            val image = loadTrayAwtImage(iconSize.width, iconSize.height)
            TrayIcon(image, "AndroidWorld", null).apply {
                isImageAutoSize = true
                addMouseListener(object : MouseAdapter() {
                    override fun mouseReleased(e: MouseEvent) {
                        if (e.isPopupTrigger || e.button == MouseEvent.BUTTON3) {
                            anchor = TrayAnchor(e.xOnScreen, e.yOnScreen)
                        } else if (e.button == MouseEvent.BUTTON1) {
                            anchor = null
                            onShowWindow()
                        }
                    }
                })
            }
        }.getOrNull()
    }

    LaunchedEffect(trayIcon, tooltip) {
        trayIcon?.toolTip = tooltip
    }

    DisposableEffect(trayIcon) {
        val added = if (trayIcon != null) {
            runCatching { SystemTray.getSystemTray().add(trayIcon) }.isSuccess
        } else {
            false
        }
        onTrayAvailable(added)
        onDispose {
            if (added && trayIcon != null) {
                runCatching { SystemTray.getSystemTray().remove(trayIcon) }
            }
        }
    }

    val activeAnchor = anchor
    if (activeAnchor != null) {
        TrayFlyoutWindow(
            anchor = activeAnchor,
            mcpStatus = mcpStatus,
            recordingActive = recordingActive,
            darkTheme = darkTheme,
            onDismiss = { anchor = null },
            onShowWindow = {
                anchor = null
                onShowWindow()
            },
            onQuit = {
                anchor = null
                onQuit()
            },
        )
    }
}

@Composable
fun TrayFlyoutWindow(
    anchor: TrayAnchor,
    mcpStatus: McpStatus,
    recordingActive: Boolean = false,
    darkTheme: Boolean,
    onDismiss: () -> Unit,
    onShowWindow: () -> Unit,
    onQuit: () -> Unit,
) {
    val winWidthDp = 236 // 220dp menu + 8dp shadow margin * 2
    val extraRows = (if (mcpStatus.running) 1 else 0) + (if (recordingActive) 1 else 0)
    val winHeightDp = 102 + extraRows * 34
    val logicalPoint = remember(anchor, winHeightDp) {
        resolveFlyoutLogicalOrigin(anchor.xPx, anchor.yPx, winWidthDp, winHeightDp)
    }
    val dialogState = rememberDialogState(
        position = WindowPosition(logicalPoint.x.dp, logicalPoint.y.dp),
        size = DpSize(winWidthDp.dp, winHeightDp.dp),
    )

    DialogWindow(
        onCloseRequest = onDismiss,
        state = dialogState,
        visible = true,
        title = "AndroidWorld Menu",
        undecorated = true,
        transparent = true,
        resizable = false,
        focusable = true,
        alwaysOnTop = true,
        onPreviewKeyEvent = { event ->
            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                onDismiss()
                true
            } else {
                false
            }
        },
    ) {
        DisposableEffect(window) {
            val listener = object : WindowFocusListener {
                override fun windowGainedFocus(e: WindowEvent?) = Unit
                override fun windowLostFocus(e: WindowEvent?) = onDismiss()
            }
            window.addWindowFocusListener(listener)
            onDispose { window.removeWindowFocusListener(listener) }
        }
        LaunchedEffect(anchor) {
            window.setLocation(logicalPoint.x, logicalPoint.y)
            window.toFront()
            window.requestFocus()
        }

        AndroidWorldTheme(dark = darkTheme) {
            Box(Modifier.padding(FlyoutShadowMargin)) {
                TrayFlyoutContent(
                    mcpStatus = mcpStatus,
                    recordingActive = recordingActive,
                    onShowWindow = onShowWindow,
                    onQuit = onQuit,
                )
            }
        }
    }
}

/** Stateless Windows 11 Fluent-styled system tray context menu surface. */
@Composable
fun TrayFlyoutContent(
    mcpStatus: McpStatus,
    recordingActive: Boolean = false,
    onShowWindow: () -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.width(FlyoutMenuWidth),
        shape = FlyoutOuterShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        shadowElevation = 6.dp,
        tonalElevation = 0.dp,
    ) {
        Column(Modifier.padding(4.dp)) {
            if (recordingActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.FiberManualRecord, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                    Text(
                        text = "Recording in progress",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FlyoutInsetDivider()
            }
            if (mcpStatus.running) {
                val emerald = LocalSemanticColors.current.emerald
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Hub, null, Modifier.size(14.dp), tint = emerald.accent)
                    Text(
                        text = "MCP active · :${mcpStatus.port}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FlyoutInsetDivider()
            }

            FlyoutMenuItem(
                label = "Show AndroidWorld",
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                onClick = onShowWindow,
            )
            FlyoutInsetDivider()
            FlyoutMenuItem(
                label = "Quit AndroidWorld",
                icon = Icons.Rounded.PowerSettingsNew,
                onClick = onQuit,
            )
        }
    }
}

@Preview(name = "Tray Flyout Light", widthDp = 252, heightDp = 152)
@Composable
private fun TrayFlyoutLightPreview() {
    PreviewSurface(dark = false) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            TrayFlyoutContent(mcpStatus = PreviewFixtures.sampleMcpStatus, onShowWindow = {}, onQuit = {})
        }
    }
}

@Preview(name = "Tray Flyout Dark", widthDp = 252, heightDp = 152)
@Composable
private fun TrayFlyoutDarkPreview() {
    PreviewSurface(dark = true) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            TrayFlyoutContent(mcpStatus = PreviewFixtures.sampleMcpStatus, onShowWindow = {}, onQuit = {})
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FlyoutMenuItem(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val bg by animateColorAsState(
        targetValue = when {
            focused -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            hovered -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "flyoutHover",
    )
    val focusBorder = if (focused) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, FlyoutItemShape) else Modifier
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(FlyoutItemShape)
            .background(bg, FlyoutItemShape)
            .then(focusBorder)
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FlyoutInsetDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    )
}

/**
 * Converts physical tray cursor coordinates `(xPx, yPx)` using the target monitor's
 * `GraphicsConfiguration.defaultTransform` into Swing logical coords, anchored above the cursor
 * and clamped inside the screen's usable work bounds (`maximumWindowBounds`).
 */
internal fun resolveFlyoutLogicalOrigin(
    xPx: Int,
    yPx: Int,
    winWidthDp: Int,
    winHeightDp: Int,
): Point {
    val ge = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val gc = ge.screenDevices.map { it.defaultConfiguration }.firstOrNull { cfg ->
        val sx = cfg.defaultTransform.scaleX.takeIf { it > 0.0 } ?: 1.0
        val sy = cfg.defaultTransform.scaleY.takeIf { it > 0.0 } ?: 1.0
        val b = cfg.bounds
        xPx >= (b.x * sx).toInt() && xPx < ((b.x + b.width) * sx).toInt() &&
            yPx >= (b.y * sy).toInt() && yPx < ((b.y + b.height) * sy).toInt()
    } ?: ge.defaultScreenDevice.defaultConfiguration

    val scaleX = gc.defaultTransform.scaleX.takeIf { it > 0.0 } ?: 1.0
    val scaleY = gc.defaultTransform.scaleY.takeIf { it > 0.0 } ?: 1.0
    val logicalX = (xPx / scaleX).roundToInt()
    val logicalY = (yPx / scaleY).roundToInt()

    val maxBounds = if (gc == ge.defaultScreenDevice.defaultConfiguration) {
        ge.maximumWindowBounds
    } else {
        val insets = Toolkit.getDefaultToolkit().getScreenInsets(gc)
        val b = gc.bounds
        java.awt.Rectangle(
            b.x + insets.left,
            b.y + insets.top,
            b.width - insets.left - insets.right,
            b.height - insets.top - insets.bottom,
        )
    }

    val minX = maxBounds.x + 4
    val maxX = (maxBounds.x + maxBounds.width - winWidthDp - 4).coerceAtLeast(minX)
    val minY = maxBounds.y + 4
    val maxY = (maxBounds.y + maxBounds.height - winHeightDp - 4).coerceAtLeast(minY)

    val targetX = (logicalX - winWidthDp / 2).coerceIn(minX, maxX)
    val targetY = (logicalY - winHeightDp - 4).coerceIn(minY, maxY)
    return Point(targetX, targetY)
}

private fun loadTrayAwtImage(width: Int, height: Int): java.awt.Image {
    val img = Thread.currentThread().contextClassLoader
        ?.getResourceAsStream("tray_icon.png")
        ?.use { ImageIO.read(it) }
    if (img != null) {
        val w = width.coerceAtLeast(16)
        val h = height.coerceAtLeast(16)
        return if (img.width == w && img.height == h) img else img.getScaledInstance(w, h, Image.SCALE_SMOOTH)
    }
    return BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB)
}
