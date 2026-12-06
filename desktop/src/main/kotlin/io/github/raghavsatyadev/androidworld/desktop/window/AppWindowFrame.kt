package io.github.raghavsatyadev.androidworld.desktop.window

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import com.sun.jna.Platform
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent

/** The macOS title bar's height: the system buttons sit centred in it. */
private val MacTitleBarHeight = 28.dp

/** Room the system's close, minimise and zoom buttons take at the left. */
private val MacButtonsWidth = 78.dp

/**
 * The window's chrome around [content]: on Windows, the app's own themed [TitleBar] with dragging,
 * snapping, Windows 11 snap layouts and resizing left to Windows via [WindowsCaption]; on macOS,
 * the themed bar behind the system's close, minimise and zoom buttons; elsewhere, the system bar.
 * Place inside the app's Material theme and `ThemeRevealHost` so the title bar shares theme colours
 * and reveals smoothly with the rest of the window.
 */
@Composable
fun FrameWindowScope.AppWindowFrame(
    title: String,
    icon: Painter,
    content: @Composable () -> Unit,
) {
    var caption by remember(window) { mutableStateOf<WindowsCaption?>(null) }
    DisposableEffect(window) {
        caption = WindowsCaption.install(window)
        // A window that starts hidden gets its native handle only when first shown.
        val listener = object : WindowAdapter() {
            override fun windowOpened(e: WindowEvent) {
                if (caption == null) caption = WindowsCaption.install(window)
            }
        }
        window.addWindowListener(listener)
        onDispose { window.removeWindowListener(listener) }
    }
    if (Platform.isMac()) {
        MacFrame(title, icon, content)
        return
    }
    val hook = caption
    if (hook == null) {
        content()
        return
    }
    val density = LocalDensity.current
    SideEffect {
        with(density) {
            val buttonW = CaptionButtonWidth.roundToPx()
            hook.captionHeightPx = TitleBarHeight.roundToPx()
            hook.buttonsWidthPx = buttonW * CAPTION_BUTTON_COUNT
            hook.maxButtonFromRightPx = buttonW until (buttonW * 2)
        }
        hook.onToggleMaximize = hook::toggleMaximize
    }
    var maximized by remember(window) { mutableStateOf(window.placement == WindowPlacement.Maximized) }
    DisposableEffect(window) {
        val listener = object : WindowAdapter() {
            override fun windowStateChanged(e: WindowEvent) {
                maximized = window.placement == WindowPlacement.Maximized
            }
        }
        window.addWindowStateListener(listener)
        onDispose { window.removeWindowStateListener(listener) }
    }
    val maxButton by hook.maxButton.collectAsState()
    Column(Modifier.fillMaxSize()) {
        TitleBar(
            title = title,
            icon = icon,
            maximized = maximized,
            onMinimize = hook::minimize,
            onToggleMaximize = hook::toggleMaximize,
            // The same event the system close button sends, so `onCloseRequest` decides what happens.
            onClose = { window.dispatchEvent(WindowEvent(window, WindowEvent.WINDOW_CLOSING)) },
            maxHovered = maxButton.hovered,
            maxPressed = maxButton.pressed,
        )
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}

/**
 * The content fills the whole window and the system title bar turns transparent, so the app's own
 * bar shows behind the system buttons. The bar drags the window.
 */
@Composable
private fun FrameWindowScope.MacFrame(
    title: String,
    icon: Painter,
    content: @Composable () -> Unit,
) {
    DisposableEffect(window) {
        window.rootPane.apply {
            putClientProperty("apple.awt.fullWindowContent", true)
            putClientProperty("apple.awt.transparentTitleBar", true)
            putClientProperty("apple.awt.windowTitleVisible", false)
        }
        onDispose {}
    }
    Column(Modifier.fillMaxSize()) {
        WindowDraggableArea {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    Modifier.fillMaxWidth()
                        .height(MacTitleBarHeight)
                        .padding(start = MacButtonsWidth, end = MacButtonsWidth),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) { content() }
    }
}
