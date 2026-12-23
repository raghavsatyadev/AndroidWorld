package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import io.github.raghavsatyadev.appkit.components.IconTooltip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClient
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClientConnection
import io.github.raghavsatyadev.androidworld.core.domain.feedback.FeedbackSeverity
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.core.domain.text.countLabel
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.platform.copyTextSafely
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun copyText(text: String) = copyTextSafely(text)

@Composable
fun McpSettingsCard(graph: AppGraph) {
    val mcp = graph.mcp
    val status by mcp.status.collectAsState()
    val scope = rememberCoroutineScope()
    var connectingClient by remember { mutableStateOf<McpClient?>(null) }
    var token by remember { mutableStateOf(mcp.token()) }
    var showToken by remember { mutableStateOf(false) }
    // Ticks so "12s ago" and active/idle stay current between tool calls.
    val nowMillis by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(2_000)
            value = System.currentTimeMillis()
        }
    }

    McpSettingsCardContent(
        status = status,
        nowMillis = maxOf(nowMillis, status.sessions.maxOfOrNull { it.lastActiveMillis } ?: 0),
        onDisconnect = { id ->
            mcp.disconnect(id)
            graph.toast("Agent disconnected; it starts a new session on its next call")
        },
        token = token,
        showToken = showToken,
        connectingClient = connectingClient,
        onAccessChange = mcp::setAccess,
        onToggleShowToken = { showToken = !showToken },
        onCopyUrl = {
            copyText(status.url.orEmpty())
            graph.toast("URL copied")
        },
        onCopyToken = {
            copyText(token)
            graph.toast("Token copied")
        },
        onRegenerateToken = {
            token = mcp.regenerateToken()
            graph.toast("New token; connected agents must reconnect")
        },
        onConnectClient = { client ->
            connectingClient = client
            scope.launch {
                val result = withContext(Dispatchers.IO) { mcp.connect(client) }
                connectingClient = null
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
        onCopyJson = {
            val snippet = mcp.configSnippet()
            if (snippet != null) {
                copyText(snippet)
                graph.toast("MCP JSON snippet copied")
            }
        },
    )
}

/** Stateless MCP server configuration and status card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun McpSettingsCardContent(
    status: McpStatus,
    token: String,
    showToken: Boolean,
    connectingClient: McpClient?,
    onAccessChange: (McpAccess) -> Unit,
    onToggleShowToken: () -> Unit,
    onCopyUrl: () -> Unit,
    onCopyToken: () -> Unit,
    onRegenerateToken: () -> Unit,
    onConnectClient: (McpClient) -> Unit,
    onCopyJson: () -> Unit,
    nowMillis: Long = System.currentTimeMillis(),
    onDisconnect: (String) -> Unit = {},
) {
    SectionCard(title = "MCP server") {
        Text(
            "Lets AI agents (Antigravity, Claude Code, Cursor, VS Code, Gemini CLI, Codex, Windsurf, …) see and drive the selected device over a local, token-protected server.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val options = listOf(McpAccess.Off to "Off", McpAccess.ReadOnly to "Read only", McpAccess.FullControl to "Full control")
        SingleChoiceSegmentedButtonRow(Modifier.width(480.dp)) {
            options.forEachIndexed { i, (access, label) ->
                SegmentedButton(
                    selected = status.access == access,
                    onClick = { onAccessChange(access) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(label, maxLines = 1, softWrap = false) }
            }
        }
        when {
            status.error != null -> Text("Could not start: ${status.error}", color = MaterialTheme.colorScheme.error)
            status.running -> Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Link, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(status.url.orEmpty(), fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                IconTooltip("Copy URL") {
                    IconButton(onClick = onCopyUrl) { Icon(Icons.Filled.ContentCopy, "Copy URL") }
                }
            }
            else -> Text("Server is off.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Key, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (showToken) token else "•".repeat(24),
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onToggleShowToken) { Text(if (showToken) "Hide" else "Show") }
            IconTooltip("Copy token") {
                IconButton(onClick = onCopyToken) { Icon(Icons.Filled.ContentCopy, "Copy token") }
            }
            OutlinedButton(onClick = onRegenerateToken) { Text("Regenerate") }
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Connect an AI agent", style = MaterialTheme.typography.titleSmall)
                if (connectingClient != null) LoadingIndicator(Modifier.size(24.dp))
            }
            Text(countLabel(status.toolCount, "tool"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            McpClient.entries.forEach { client ->
                FilledTonalButton(
                    enabled = status.running && connectingClient == null,
                    onClick = { onConnectClient(client) },
                ) {
                    Text(client.displayName, maxLines = 1, softWrap = false)
                }
            }
            OutlinedButton(
                enabled = status.running,
                onClick = onCopyJson,
            ) {
                Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy JSON", maxLines = 1, softWrap = false)
            }
        }
        if (status.sessions.isNotEmpty()) {
            McpAgentsList(status.sessions, nowMillis, onDisconnect)
        }
    }
}

@Preview(name = "MCP Settings Card Light", widthDp = 820, heightDp = 420)
@Composable
private fun McpSettingsCardLightPreview() {
    PreviewSurface(dark = false) {
        McpSettingsCardContent(
            status = PreviewFixtures.sampleMcpStatus,
            token = "preview-placeholder-token",
            showToken = false,
            connectingClient = null,
            onAccessChange = {},
            onToggleShowToken = {},
            onCopyUrl = {},
            onCopyToken = {},
            onRegenerateToken = {},
            onConnectClient = {},
            onCopyJson = {},
        )
    }
}

@Preview(name = "MCP Settings Card Dark", widthDp = 820, heightDp = 560)
@Composable
private fun McpSettingsCardDarkPreview() {
    PreviewSurface(dark = true) {
        McpSettingsCardContent(
            status = PreviewFixtures.sampleMcpStatus.copy(sessions = previewAgentSessions),
            nowMillis = 1_800_000_000_000L,
            token = "preview-placeholder-token",
            showToken = true,
            connectingClient = McpClient.Antigravity,
            onAccessChange = {},
            onToggleShowToken = {},
            onCopyUrl = {},
            onCopyToken = {},
            onRegenerateToken = {},
            onConnectClient = {},
            onCopyJson = {},
        )
    }
}
