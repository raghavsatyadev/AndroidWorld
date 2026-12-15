package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClient
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClientConnection
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveredTool
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryOutcome
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolExecutablePath
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolSource
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolVersion
import io.github.raghavsatyadev.androidworld.core.domain.feedback.FeedbackSeverity
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.onboarding.AndroidWorldWorkflow
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsSettingsSection
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeSwitchRow

/** UI snapshot for the MCP card inside [SettingsScreenContent]. */
data class McpSettingsUiState(
    val status: McpStatus = McpStatus(),
    val token: String = "",
    val showToken: Boolean = false,
    val connectingClient: McpClient? = null,
)

/** UI snapshot for the Tools & capture card inside [SettingsScreenContent]. */
data class ToolsSettingsUiState(
    val adbPath: String = "",
    val scrcpyPath: String = "",
    val captureDir: String = "",
    val bufferKb: String = "",
    val adbOutcome: DiscoveryOutcome? = null,
    val scrcpyOutcome: DiscoveryOutcome? = null,
)

@Composable
fun SettingsScreen(
    graph: AppGraph,
    themeMode: AppThemeMode,
    onThemeMode: (AppThemeMode) -> Unit,
    primaryWorkflow: AndroidWorldWorkflow = AndroidWorldWorkflow.AiAgentMcp,
    onReplayOnboarding: () -> Unit = {},
) {
    val mcp = graph.mcp
    val mcpStatus by mcp.status.collectAsState()
    val scope = rememberCoroutineScope()
    var mcpConnectingClient by remember { mutableStateOf<McpClient?>(null) }
    var mcpToken by remember { mutableStateOf(mcp.token()) }
    var showMcpToken by remember { mutableStateOf(false) }
    // Ticks so "12s ago" and active/idle stay current between tool calls.
    val nowMillis by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(2_000)
            value = System.currentTimeMillis()
        }
    }

    val initial = remember { graph.adapters.readSettingsNow() }
    var adb by remember { mutableStateOf(initial.adbPathOverride.orEmpty()) }
    var scrcpy by remember { mutableStateOf(initial.scrcpyPathOverride.orEmpty()) }
    var captureDir by remember { mutableStateOf(initial.captureDirectory.orEmpty()) }
    var bufferKb by remember { mutableStateOf(initial.logcatBufferSizeKb.toString()) }
    var refresh by remember { mutableStateOf(0) }
    var adbOutcome by remember { mutableStateOf<DiscoveryOutcome?>(null) }
    var scrcpyOutcome by remember { mutableStateOf<DiscoveryOutcome?>(null) }
    LaunchedEffect(refresh) {
        withContext(Dispatchers.IO) {
            adbOutcome = runCatching { graph.toolLocator.locate(ToolId.Adb, forceRefresh = refresh > 0) }.getOrNull()
            scrcpyOutcome = runCatching { graph.toolLocator.locate(ToolId.Scrcpy, forceRefresh = refresh > 0) }.getOrNull()
        }
    }

    var copyScreenshots by remember { mutableStateOf(graph.store.state.copyScreenshotsToClipboard) }
    val guide = rememberInstallGuideState()
    InstallGuideHost(graph, guide)

    SettingsScreenContent(
        mcpState = McpSettingsUiState(mcpStatus, mcpToken, showMcpToken, mcpConnectingClient),
        toolsState = ToolsSettingsUiState(adb, scrcpy, captureDir, bufferKb, adbOutcome, scrcpyOutcome),
        copyScreenshots = copyScreenshots,
        themeMode = themeMode,
        onMcpAccessChange = mcp::setAccess,
        onToggleShowMcpToken = { showMcpToken = !showMcpToken },
        onCopyMcpUrl = {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(mcpStatus.url.orEmpty()), null)
            graph.toast("URL copied")
        },
        onCopyMcpToken = {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(mcpToken), null)
            graph.toast("Token copied")
        },
        onRegenerateMcpToken = {
            mcpToken = mcp.regenerateToken()
            graph.toast("New token; connected agents must reconnect")
        },
        onConnectMcpClient = { client ->
            mcpConnectingClient = client
            scope.launch {
                val result = withContext(Dispatchers.IO) { mcp.connect(client) }
                mcpConnectingClient = null
                when (result) {
                    is McpClientConnection.Connected ->
                        graph.toast("Connected ${result.client.displayName} as \"androidworld\"", FeedbackSeverity.Success)
                    is McpClientConnection.NotFound ->
                        graph.toast(result.hint, FeedbackSeverity.Warning)
                    is McpClientConnection.Failed ->
                        graph.toast("${result.client.displayName}: ${result.reason}", FeedbackSeverity.Error)
                }
            }
        },
        onCopyMcpJson = {
            val snippet = mcp.configSnippet()
            if (snippet != null) {
                Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(snippet), null)
                graph.toast("MCP JSON snippet copied")
            }
        },
        nowMillis = maxOf(nowMillis, mcpStatus.sessions.maxOfOrNull { it.lastActiveMillis } ?: 0),
        onDisconnectMcpSession = { id ->
            mcp.disconnect(id)
            graph.toast("Agent disconnected; it starts a new session on its next call")
        },
        onAdbChange = { adb = it },
        onScrcpyChange = { scrcpy = it },
        onCaptureDirChange = { captureDir = it },
        onBufferKbChange = { bufferKb = it.filter(Char::isDigit) },
        onHelpTool = { guide.open = it },
        onSaveTools = {
            val saving = graph.saveSettings {
                it.copy(
                    adbPathOverride = adb.trim().ifEmpty { null },
                    scrcpyPathOverride = scrcpy.trim().ifEmpty { null },
                    captureDirectory = captureDir.trim().ifEmpty { null },
                    logcatBufferSizeKb = (bufferKb.toIntOrNull() ?: it.logcatBufferSizeKb).coerceIn(64, 64 * 1024),
                )
            }
            graph.toast("Settings saved")
            scope.launch { saving?.join(); refresh++ }
        },
        onCopyScreenshotsChange = { value ->
            copyScreenshots = value
            graph.store.update { it.copy(copyScreenshotsToClipboard = value) }
        },
        onThemeMode = onThemeMode,
        primaryWorkflow = primaryWorkflow,
        onReplayOnboarding = onReplayOnboarding,
    )
}

/** Stateless Settings screen showing MCP server, tool paths, appearance, and about cards. */
@Composable
fun SettingsScreenContent(
    mcpState: McpSettingsUiState,
    toolsState: ToolsSettingsUiState,
    copyScreenshots: Boolean,
    themeMode: AppThemeMode,
    onMcpAccessChange: (McpAccess) -> Unit,
    onToggleShowMcpToken: () -> Unit,
    onCopyMcpUrl: () -> Unit,
    onCopyMcpToken: () -> Unit,
    onRegenerateMcpToken: () -> Unit,
    onConnectMcpClient: (McpClient) -> Unit,
    onCopyMcpJson: () -> Unit,
    onAdbChange: (String) -> Unit,
    onScrcpyChange: (String) -> Unit,
    onCaptureDirChange: (String) -> Unit,
    onBufferKbChange: (String) -> Unit,
    onHelpTool: (ToolId) -> Unit,
    onSaveTools: () -> Unit,
    onCopyScreenshotsChange: (Boolean) -> Unit,
    onThemeMode: (AppThemeMode) -> Unit,
    primaryWorkflow: AndroidWorldWorkflow = AndroidWorldWorkflow.AiAgentMcp,
    onReplayOnboarding: () -> Unit = {},
    nowMillis: Long = System.currentTimeMillis(),
    onDisconnectMcpSession: (String) -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).widthIn(max = 900.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        McpSettingsCardContent(
            status = mcpState.status,
            token = mcpState.token,
            showToken = mcpState.showToken,
            connectingClient = mcpState.connectingClient,
            onAccessChange = onMcpAccessChange,
            onToggleShowToken = onToggleShowMcpToken,
            onCopyUrl = onCopyMcpUrl,
            onCopyToken = onCopyMcpToken,
            onRegenerateToken = onRegenerateMcpToken,
            onConnectClient = onConnectMcpClient,
            onCopyJson = onCopyMcpJson,
            nowMillis = nowMillis,
            onDisconnect = onDisconnectMcpSession,
        )
        ToolsCardContent(
            state = toolsState,
            onAdbChange = onAdbChange,
            onScrcpyChange = onScrcpyChange,
            onCaptureDirChange = onCaptureDirChange,
            onBufferKbChange = onBufferKbChange,
            onHelpTool = onHelpTool,
            onSave = onSaveTools,
        )
        AppearanceCardContent(
            copyScreenshots = copyScreenshots,
            themeMode = themeMode,
            onCopyScreenshotsChange = onCopyScreenshotsChange,
            onThemeMode = onThemeMode,
        )
        SetupGuideCardContent(
            primaryWorkflow = primaryWorkflow,
            onReplayOnboarding = onReplayOnboarding,
        )
        SupportDiagnosticsCardContent()
        AboutCard()
    }
}

@Preview(name = "Settings Light", widthDp = 1040, heightDp = 1120)
@Composable
private fun SettingsScreenLightPreview() {
    SettingsScreenPreview(dark = false)
}

@Preview(name = "Settings Dark", widthDp = 1040, heightDp = 1120)
@Composable
private fun SettingsScreenDarkPreview() {
    SettingsScreenPreview(dark = true)
}

@Composable
private fun SettingsScreenPreview(dark: Boolean) {
    PreviewSurface(dark = dark) {
        SettingsScreenContent(
            mcpState = McpSettingsUiState(
                status = PreviewFixtures.sampleMcpStatus,
                token = "preview-placeholder-token",
                showToken = false,
                connectingClient = null,
            ),
            toolsState = ToolsSettingsUiState(
                adbPath = "",
                scrcpyPath = "",
                captureDir = "C:\\Users\\dev\\Pictures\\AndroidWorld",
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
            ),
            copyScreenshots = true,
            themeMode = AppThemeMode.of(dark),
            onMcpAccessChange = {},
            onToggleShowMcpToken = {},
            onCopyMcpUrl = {},
            onCopyMcpToken = {},
            onRegenerateMcpToken = {},
            onConnectMcpClient = {},
            onCopyMcpJson = {},
            onAdbChange = {},
            onScrcpyChange = {},
            onCaptureDirChange = {},
            onBufferKbChange = {},
            onHelpTool = {},
            onSaveTools = {},
            onCopyScreenshotsChange = {},
            onThemeMode = {},
        )
    }
}

@Composable
private fun ToolsCardContent(
    state: ToolsSettingsUiState,
    onAdbChange: (String) -> Unit,
    onScrcpyChange: (String) -> Unit,
    onCaptureDirChange: (String) -> Unit,
    onBufferKbChange: (String) -> Unit,
    onHelpTool: (ToolId) -> Unit,
    onSave: () -> Unit,
) {
    SectionCard(title = "Tools and capture") {
        Text(
            "Leave a path empty to find it from ANDROID_HOME, the default SDK folder or PATH.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ToolPathFieldContent(ToolId.Adb, "adb path", state.adbPath, onAdbChange, state.adbOutcome) { onHelpTool(ToolId.Adb) }
        ToolPathFieldContent(ToolId.Scrcpy, "scrcpy path", state.scrcpyPath, onScrcpyChange, state.scrcpyOutcome) { onHelpTool(ToolId.Scrcpy) }
        OutlinedTextField(state.captureDir, onCaptureDirChange, label = { Text("Screenshot folder") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            state.bufferKb, onBufferKbChange, label = { Text("Logcat buffer (KB)") }, singleLine = true,
            modifier = Modifier.widthIn(max = 240.dp),
        )
        Button(onClick = onSave) { Text("Save") }
    }
}

@Composable
private fun AppearanceCardContent(
    copyScreenshots: Boolean,
    themeMode: AppThemeMode,
    onCopyScreenshotsChange: (Boolean) -> Unit,
    onThemeMode: (AppThemeMode) -> Unit,
) {
    SectionCard(title = "Appearance") {
        ExpressiveThemeSwitchRow(mode = themeMode, onModeChange = onThemeMode)
        SwitchRow("Copy screenshots to the clipboard", copyScreenshots, onCopyScreenshotsChange)
    }
}

@Composable
private fun SetupGuideCardContent(
    primaryWorkflow: AndroidWorldWorkflow,
    onReplayOnboarding: () -> Unit,
) {
    SectionCard(title = "Setup & Onboarding") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Primary workflow: ${primaryWorkflow.title}",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "Re-run the guided setup to switch your Home screen focus, re-verify ADB/scrcpy, or connect an AI agent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = onReplayOnboarding) {
                Text("Re-run Setup Guide")
            }
        }
    }
}

@Composable
private fun SupportDiagnosticsCardContent() {
    SectionCard(title = "Support & Diagnostics") {
        Text(
            text = "Diagnostics & Logs",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DiagnosticsSettingsSection()
    }
}

@Composable
internal fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
