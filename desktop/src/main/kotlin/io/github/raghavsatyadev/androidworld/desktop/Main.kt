package io.github.raghavsatyadev.androidworld.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.persistence.AppStore
import io.github.raghavsatyadev.androidworld.desktop.ui.AndroidWorldTrayHost
import io.github.raghavsatyadev.androidworld.desktop.ui.AppShell
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.SOURCE_CODE_URL
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AndroidWorldTheme
import io.github.raghavsatyadev.appkit.desktop.window.AppWindowFrame
import io.github.raghavsatyadev.appkit.desktop.window.SingleInstance
import io.github.raghavsatyadev.appkit.desktop.window.coverFractionalEdge
import io.github.raghavsatyadev.appkit.diagnostics.DesktopDiagnosticsPlatform
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsConfig
import io.github.raghavsatyadev.appkit.diagnostics.DiagnosticsManager
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsHost
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ThemeRevealHost
import java.io.File
import java.awt.SystemTray
import java.lang.management.ManagementFactory
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.flow.MutableSharedFlow

/** One running copy per user; the lock and port files stay in `~/.androidworld` as before. */
private val singleInstance = SingleInstance(File(System.getProperty("user.home"), ".androidworld"))

/** Reads the saved theme, migrating the old `darkTheme` flag; anything unknown falls back to dark. */
private fun AppStore.savedThemeMode(): AppThemeMode =
    AppThemeMode.fromStorage(state.themeMode ?: state.darkTheme?.let { if (it) "DARK" else "LIGHT" })

@Suppress("DEPRECATION") // classpath painterResource is the simplest way to load the window icon SVG
fun main(args: Array<String>) {
    val headlessMcp = args.any { it == "--mcp" || it == "--headless-mcp" || it.startsWith("--mcp=") }
    if (headlessMcp) {
        runHeadlessMcp(args)
        return
    }

    // A second launch brings the open (or tray-hidden) window forward instead of starting another copy.
    val showRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    if (!singleInstance.acquire(headless = false, onShow = { _ -> showRequests.tryEmit(Unit) })) return

    // Opt-in only: nothing is captured or written until the user agrees.
    DiagnosticsManager.initialize(
        DiagnosticsConfig(
            appName = "AndroidWorld",
            appVersion = System.getProperty("jpackage.app-version") ?: "development build",
            githubRepo = SOURCE_CODE_URL,
        ),
        DesktopDiagnosticsPlatform("androidworld"),
    )

    application {
        val graph = remember { AppGraph() }
        val mcpStatus by graph.mcp.status.collectAsState()
        val traySupported = remember { runCatching { SystemTray.isSupported() }.getOrDefault(false) }
        val appIcon = painterResource("app_icon.png")
        var themeMode by remember { mutableStateOf(graph.store.savedThemeMode()) }
        var windowVisible by remember { mutableStateOf(true) }

        fun quitApp() {
            graph.dispose()
            singleInstance.release()
            exitApplication()
        }

        fun showWindow() {
            windowVisible = true
            showRequests.tryEmit(Unit)
        }

        AndroidWorldTrayHost(
            mcpStatus = mcpStatus,
            darkTheme = themeMode.isDark,
            onShowWindow = ::showWindow,
            onQuit = ::quitApp,
        )

        Window(
            onCloseRequest = {
                if (traySupported) {
                    windowVisible = false
                } else {
                    quitApp()
                }
            },
            visible = windowVisible,
            title = "AndroidWorld",
            icon = appIcon,
            state = rememberWindowState(size = DpSize(1280.dp, 840.dp)),
        ) {
            LaunchedEffect(Unit) { window.coverFractionalEdge() }
            LaunchedEffect(Unit) {
                // First frame with the real content composed, measured from JVM start (once per launch).
                withFrameNanos { }
                graph.logStartup(System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean().startTime)
            }
            LaunchedEffect(windowVisible) {
                if (windowVisible) {
                    window.isMinimized = false
                    // No always-on-top toggle here: at startup it leaves every text field unable to take typing.
                    window.toFront()
                    window.requestFocus()
                }
            }
            LaunchedEffect(Unit) {
                showRequests.collect {
                    windowVisible = true
                    window.isVisible = true
                    window.isMinimized = false
                    // Windows won't let a background app take focus; a brief always-on-top raises it.
                    window.isAlwaysOnTop = true
                    window.toFront()
                    window.isAlwaysOnTop = false
                    window.requestFocus()
                }
            }
            ThemeRevealHost(themeKey = themeMode) {
                AndroidWorldTheme(dark = themeMode.isDark) {
                    AppWindowFrame(title = "AndroidWorld", icon = appIcon, dark = themeMode.isDark) {
                        AppShell(graph, themeMode) { mode ->
                            themeMode = mode
                            graph.store.update { it.copy(themeMode = mode.toStorage()) }
                        }
                    }
                    DiagnosticsHost()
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
    if (!singleInstance.acquire(headless = true, onHandoff = { stopLatch.countDown() })) {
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
            singleInstance.release()
        },
    )

    val status = graph.mcp.status.value
    if (status.running) {
        println("ANDROIDWORLD-MCP listening on ${status.url} (${status.access}, ${status.toolCount} tools)")
    } else {
        System.err.println("ANDROIDWORLD-MCP failed to start: ${status.error ?: "unknown error"}")
        graph.dispose()
        singleInstance.release()
        return
    }

    try {
        stopLatch.await()
    } catch (_: InterruptedException) {
        // Shutdown requested.
    } finally {
        graph.dispose()
        singleInstance.release()
    }
}
