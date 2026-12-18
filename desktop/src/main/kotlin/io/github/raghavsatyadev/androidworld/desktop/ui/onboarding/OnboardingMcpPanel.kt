package io.github.raghavsatyadev.androidworld.desktop.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClient
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors

/** Side panel of the agents step: one button per known agent, and the settings to copy. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun McpOnboardingInteractiveStage(
  mcpStatus: McpStatus,
  snippet: String?,
  connectingClient: McpClient?,
  onConnectClient: (McpClient) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scheme = MaterialTheme.colorScheme
  val emerald = LocalSemanticColors.current.emerald
  Column(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier.size(32.dp)
            .clip(CircleShape)
            .background(if (mcpStatus.running) emerald.container else scheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (mcpStatus.running) Icons.Outlined.CheckCircle else Icons.Outlined.Hub,
          contentDescription = null,
          tint = if (mcpStatus.running) emerald.accent else scheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
      Column(Modifier.weight(1f)) {
        Text(
          text = "Choose your agent",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = mcpStatus.url ?: "The server is off.",
          style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
          color = scheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }

    Surface(
      shape = RoundedCornerShape(16.dp),
      color = scheme.surface.copy(alpha = 0.9f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text =
          snippet
            ?: "{\n  \"mcpServers\": {\n    \"androidworld\": {\n      \"url\": \"http://127.0.0.1:<port>/mcp\"\n    }\n  }\n}",
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
        color = scheme.onSurface,
        modifier = Modifier.padding(12.dp),
        maxLines = 7,
        overflow = TextOverflow.Ellipsis,
      )
    }

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      listOf(McpClient.ClaudeCode, McpClient.Antigravity, McpClient.Codex, McpClient.Cursor)
        .forEach { client ->
          FilledTonalButton(
            onClick = { onConnectClient(client) },
            enabled = mcpStatus.running && connectingClient == null,
            shapes = ButtonDefaults.shapes(),
          ) {
            Text(client.displayName, maxLines = 1)
          }
        }
      if (connectingClient != null) {
        LoadingIndicator(Modifier.size(28.dp))
      }
    }
  }
}

@Preview(name = "MCP Interactive Stage Light", widthDp = 460, heightDp = 320)
@Composable
private fun McpInteractiveStageLightPreview() {
  PreviewSurface(dark = false) {
    McpOnboardingInteractiveStage(
      mcpStatus = PreviewFixtures.sampleMcpStatus,
      snippet = "{\n  \"androidworld\": {\n    \"url\": \"http://127.0.0.1:49152/mcp\"\n  }\n}",
      connectingClient = null,
      onConnectClient = {},
      modifier = Modifier.padding(16.dp),
    )
  }
}
