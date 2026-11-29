package io.github.raghavsatyadev.androidworld.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.persistence.AppStore
import io.github.raghavsatyadev.androidworld.desktop.ui.AppShell
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AndroidWorldTheme
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.flow.MutableSharedFlow

@Suppress("DEPRECATION") // classpath painterResource is the simplest way to load the window icon SVG
fun main(args: Array<String>) {
    val headlessMcp = args.any { it == "--mcp" || it == "--headless-mcp" || it.startsWith("--mcp=") }
    if (headlessMcp) {
        runHeadlessMcp(args)
        return
    }

    // A second launch brings the open window forward instead of starting another copy.
    val showRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    if (!SingleInstance.acquire(headless = false, onShow = { showRequests.tryEmit(Unit) })) return

    application {
        val graph = remember { AppGraph() }
        var dark by remember { mutableStateOf(graph.store.state.darkTheme) }
        Window(
            onCloseRequest = { graph.dispose(); SingleInstance.release(); exitApplication() },
            title = "AndroidWorld",
            icon = painterResource("androidworld-logo.svg"),
            state = rememberWindowState(size = DpSize(1280.dp, 840.dp)),
        ) {
            LaunchedEffect(Unit) { window.coverFractionalEdge() }
            LaunchedEffect(Unit) {
                showRequests.collect {
                    window.isMinimized = false
                    // Windows won't let a background app take focus; a brief always-on-top raises it.
                    window.isAlwaysOnTop = true
                    window.toFront()
                    window.isAlwaysOnTop = false
                    window.requestFocus()
                }
            }
            AndroidWorldTheme(dark = dark) {
                AppShell(graph, dark) { value ->
                    dark = value
                    graph.store.update { it.copy(darkTheme = value) }
                }
            }
        }
    }
}

/**
 * Runs only the loopback MCP server + device discovery headlessly (no desktop window) so coding
 * agents can auto-start and use AndroidWorld MCP silently. Hands off cleanly if the user later
 * launches the desktop window.
 */
private fun runHeadlessMcp(args: Array<String>) {
    val stopLatch = CountDownLatch(1)
    if (!SingleInstance.acquire(headless = true, onHandoff = { stopLatch.countDown() })) {
        val port = AppStore().state.mcpPort
        println("ANDROIDWORLD-MCP already running${if (port > 0) " on http://127.0.0.1:$port/mcp" else ""}")
        return
    }

    val requestedAccess = when {
        args.any { it.equals("--mcp=read-only", ignoreCase = true) || it.equals("--mcp=readonly", ignoreCase = true) } ->
            McpAccess.ReadOnly
        else -> McpAccess.FullControl
    }

    val graph = AppGraph()
    if (graph.mcp.access() == McpAccess.Off) {
        graph.mcp.setAccess(requestedAccess)
    } else {
        graph.mcp.apply()
    }

    Runtime.getRuntime().addShutdownHook(
        Thread {
            graph.dispose()
            SingleInstance.release()
        },
    )

    val status = graph.mcp.status.value
    if (status.running) {
        println("ANDROIDWORLD-MCP listening on ${status.url} (${status.access}, ${status.toolCount} tools)")
    } else {
        System.err.println("ANDROIDWORLD-MCP failed to start: ${status.error ?: "unknown error"}")
        graph.dispose()
        SingleInstance.release()
        return
    }

    try {
        stopLatch.await()
    } catch (_: InterruptedException) {
        // Shutdown requested.
    } finally {
        graph.dispose()
        SingleInstance.release()
    }
}
