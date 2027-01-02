package io.github.raghavsatyadev.androidworld.desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AndroidWorldTheme
import io.github.raghavsatyadev.appkit.desktop.tray.TrayFlyoutContent
import io.github.raghavsatyadev.appkit.desktop.tray.TrayFlyoutIcons
import io.github.raghavsatyadev.appkit.desktop.tray.TrayFlyoutWindow
import io.github.raghavsatyadev.appkit.desktop.tray.TrayIcon
import io.github.raghavsatyadev.appkit.desktop.tray.TrayMenuItem

/**
 * Delegates notification-area icon registration and right-click flyout window hosting to shared
 * `AppKit` `:desktop-tray`.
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
    val showLatest by rememberUpdatedState(onShowWindow)
    val quitLatest by rememberUpdatedState(onQuit)
    val items = remember(mcpStatus.running, mcpStatus.port, recordingActive) {
        buildAndroidWorldTrayItems(
            mcpStatus = mcpStatus,
            recordingActive = recordingActive,
            onShowWindow = { showLatest() },
            onQuit = { quitLatest() },
        )
    }
    val tray = remember {
        TrayIcon.create(
            tooltip = "AndroidWorld",
            menu = items,
            windowClass = "androidworld.tray",
            onOpen = { showLatest() },
        )
    }
    LaunchedEffect(tray.available) { onTrayAvailable(tray.available) }
    DisposableEffect(tray) { onDispose { tray.close() } }

    val menuRequest by tray.menuRequests.collectAsState()
    menuRequest?.let { request ->
        TrayFlyoutWindow(
            request = request,
            items = items,
            onDismiss = tray::dismissMenu,
            title = "AndroidWorld Menu",
            theme = { content -> AndroidWorldTheme(dark = darkTheme, content = content) },
        )
    }
}

internal fun buildAndroidWorldTrayItems(
    mcpStatus: McpStatus,
    recordingActive: Boolean,
    onShowWindow: () -> Unit,
    onQuit: () -> Unit,
): List<TrayMenuItem> = buildList {
    if (recordingActive) {
        add(TrayMenuItem("Recording in progress", Icons.Rounded.FiberManualRecord, action = onShowWindow))
    }
    if (mcpStatus.running) {
        add(
            TrayMenuItem(
                label = "MCP active · :${mcpStatus.port}",
                icon = Icons.Outlined.Hub,
                dividerBefore = isNotEmpty(),
                action = onShowWindow,
            )
        )
    }
    add(
        TrayMenuItem(
            label = "Show AndroidWorld",
            icon = TrayFlyoutIcons.OpenWindow,
            dividerBefore = isNotEmpty(),
            action = onShowWindow,
        )
    )
    add(
        TrayMenuItem(
            label = "Quit AndroidWorld",
            icon = TrayFlyoutIcons.Quit,
            dividerBefore = true,
            action = onQuit,
        )
    )
}

@Preview(name = "Tray Flyout Light", widthDp = 252, heightDp = 168)
@Composable
private fun TrayFlyoutLightPreview() {
    PreviewSurface(dark = false) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            TrayFlyoutContent(
                items = buildAndroidWorldTrayItems(PreviewFixtures.sampleMcpStatus, false, {}, {}),
                onItemClick = {},
            )
        }
    }
}

@Preview(name = "Tray Flyout Dark", widthDp = 252, heightDp = 168)
@Composable
private fun TrayFlyoutDarkPreview() {
    PreviewSurface(dark = true) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            TrayFlyoutContent(
                items = buildAndroidWorldTrayItems(PreviewFixtures.sampleMcpStatus, true, {}, {}),
                onItemClick = {},
            )
        }
    }
}
