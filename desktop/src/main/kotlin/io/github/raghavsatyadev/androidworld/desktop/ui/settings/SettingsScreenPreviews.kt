package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpSession
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveredTool
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryOutcome
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolExecutablePath
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolSource
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolVersion
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleMcpUiState = McpSettingsUiState(
    status = McpStatus(
        access = McpAccess.FullControl,
        port = 49152,
        sessions = listOf(McpSession(id = "s1", clientName = "Claude Code", lastCall = "ui_tree")),
        toolCount = 24,
    ),
    token = "aw_live_9e7c3f01b4a82d12",
    showToken = false,
    connecting = false,
)

private val sampleToolsUiState = ToolsSettingsUiState(
    adbPath = "",
    scrcpyPath = "",
    captureDir = "C:\\Users\\Raghav\\Pictures\\AndroidWorld",
    bufferKb = "1024",
    adbOutcome = DiscoveryOutcome.Found(
        DiscoveredTool(
            id = ToolId.Adb,
            source = ToolSource.AndroidSdk,
            path = ToolExecutablePath.of("C:\\Android\\Sdk\\platform-tools\\adb.exe"),
            version = ToolVersion.of("35.0.2"),
        ),
    ),
    scrcpyOutcome = DiscoveryOutcome.Found(
        DiscoveredTool(
            id = ToolId.Scrcpy,
            source = ToolSource.PathFallback,
            path = ToolExecutablePath.of("C:\\Tools\\scrcpy\\scrcpy.exe"),
            version = ToolVersion.of("3.1"),
        ),
    ),
)

@Composable
private fun SettingsPreview(dark: Boolean) {
    PreviewSurface(dark = dark) {
        SettingsScreenContent(
            mcpState = sampleMcpUiState,
            toolsState = sampleToolsUiState,
            copyScreenshots = true,
            darkTheme = dark,
            onMcpAccessChange = {},
            onToggleShowMcpToken = {},
            onCopyMcpUrl = {},
            onCopyMcpToken = {},
            onRegenerateMcpToken = {},
            onConnectClaudeCode = {},
            onAdbChange = {},
            onScrcpyChange = {},
            onCaptureDirChange = {},
            onBufferKbChange = {},
            onHelpTool = {},
            onSaveTools = {},
            onCopyScreenshotsChange = {},
            onDarkTheme = {},
        )
    }
}

@Preview(name = "Settings Light", widthDp = 1040, heightDp = 1120)
@Composable
fun SettingsScreenLightPreview() {
    SettingsPreview(dark = false)
}

@Preview(name = "Settings Dark", widthDp = 1040, heightDp = 1120)
@Composable
fun SettingsScreenDarkPreview() {
    SettingsPreview(dark = true)
}
