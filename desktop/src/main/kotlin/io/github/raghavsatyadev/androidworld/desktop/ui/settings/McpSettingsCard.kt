package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClient
import io.github.raghavsatyadev.androidworld.core.domain.text.countLabel
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySegmentedRow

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
  SectionCard(
    title = "MCP server",
    hue = if (status.running) EnergyHue.Emerald else EnergyHue.Violet,
    glow = if (status.running) 0.35f else 0f,
  ) {
    Text(
      "Lets AI agents (Antigravity, Claude Code, Cursor, VS Code, Gemini CLI, Codex, Windsurf, …) see and drive the selected device over a local, token-protected server.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val options =
      listOf(
        McpAccess.Off to "Off",
        McpAccess.ReadOnly to "Read only",
        McpAccess.FullControl to "Full control",
      )
    EnergySegmentedRow(
      options = options.map { it.second },
      selectedIndex = options.indexOfFirst { it.first == status.access }.coerceAtLeast(0),
      onSelect = { onAccessChange(options[it].first) },
      hue = EnergyHue.Emerald,
      modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
    )
    when {
      status.error != null ->
        Text("Could not start: ${status.error}", color = MaterialTheme.colorScheme.error)
      status.running ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.Link, null, Modifier.size(18.dp), tint = LocalSemanticColors.current.emerald.accent)
          Text(
            status.url.orEmpty(),
            style =
              MaterialTheme.typography.bodyMedium.copy(
                fontFamily = AppMonoFontFamily,
                fontFeatureSettings = "tnum",
              ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconTooltip("Copy URL") {
            EnergyIconButton(onClick = onCopyUrl, hue = EnergyHue.Emerald) {
              Icon(Icons.Filled.ContentCopy, "Copy URL")
            }
          }
        }
      else -> Text("Server is off.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        Icons.Filled.Key,
        null,
        Modifier.size(18.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        if (showToken) token else "•".repeat(24),
        style =
          MaterialTheme.typography.bodyMedium.copy(
            fontFamily = AppMonoFontFamily,
            fontFeatureSettings = "tnum",
          ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      EnergySecondaryButton(onClick = onToggleShowToken, hue = EnergyHue.Violet) {
        Text(if (showToken) "Hide" else "Show")
      }
      IconTooltip("Copy token") {
        EnergyIconButton(onClick = onCopyToken, hue = EnergyHue.Violet) {
          Icon(Icons.Filled.ContentCopy, "Copy token")
        }
      }
      EnergySecondaryButton(onClick = onRegenerateToken, hue = EnergyHue.Gold) {
        Text("Regenerate")
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("Connect an AI agent", style = MaterialTheme.typography.titleSmall)
        if (connectingClient != null) EnergyOpenRing(hue = EnergyHue.Emerald, size = 20.dp)
      }
      Text(
        countLabel(status.toolCount, "tool"),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      McpClient.entries.forEach { client ->
        EnergySecondaryButton(
          enabled = status.running && connectingClient == null,
          onClick = { onConnectClient(client) },
          hue = EnergyHue.Emerald,
        ) {
          Text(client.displayName, maxLines = 1, softWrap = false)
        }
      }
      EnergySecondaryButton(
        enabled = status.running,
        onClick = onCopyJson,
        hue = EnergyHue.Violet,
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
