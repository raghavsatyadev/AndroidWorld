package io.github.raghavsatyadev.androidworld.desktop.ui.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import io.github.raghavsatyadev.appkit.motion.animationsEnabled

/**
 * Custom animated Canvas visual illustrating the Desktop <-> ADB <-> Android Device pipeline,
 * adapting its highlight color and telemetry label to the active [workflow].
 */
@Composable
fun DesktopAdbFlowGraphic(
    workflow: AndroidWorldWorkflow,
    adbReady: Boolean,
    deviceConnected: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val semantics = LocalSemanticColors.current
    val accent = when (workflow) {
        AndroidWorldWorkflow.AiAgentMcp -> semantics.emerald.accent
        AndroidWorldWorkflow.ScreenMirrorInspect -> semantics.oceanSlate.accent
        AndroidWorldWorkflow.QuickDebugLogcat -> semantics.amber.accent
    }
    val pulse = if (animationsEnabled()) {
        val transition = rememberInfiniteTransition(label = "adbFlow")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "adbPacket",
        )
        value
    } else {
        0.5f
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(176.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val midY = size.height * 0.5f
                val leftX = size.width * 0.18f
                val centerX = size.width * 0.50f
                val rightX = size.width * 0.82f
                val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), phase = -pulse * 40f)

                // Desktop -> ADB link
                drawLine(
                    color = if (adbReady) accent.copy(alpha = 0.7f) else scheme.outlineVariant,
                    start = Offset(leftX + 34.dp.toPx(), midY),
                    end = Offset(centerX - 30.dp.toPx(), midY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = dash,
                )
                // ADB -> Android Device link
                drawLine(
                    color = if (deviceConnected) accent.copy(alpha = 0.7f) else scheme.outlineVariant,
                    start = Offset(centerX + 30.dp.toPx(), midY),
                    end = Offset(rightX - 34.dp.toPx(), midY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect = dash,
                )

                // Travelling data packets
                val p1 = Offset(
                    x = (leftX + 36.dp.toPx()) + ((centerX - 32.dp.toPx()) - (leftX + 36.dp.toPx())) * pulse,
                    y = midY,
                )
                val p2 = Offset(
                    x = (centerX + 32.dp.toPx()) + ((rightX - 36.dp.toPx()) - (centerX + 32.dp.toPx())) * ((pulse + 0.5f) % 1f),
                    y = midY,
                )
                drawCircle(color = accent, radius = 5.5.dp.toPx(), center = p1)
                drawCircle(color = accent.copy(alpha = 0.3f), radius = 11.dp.toPx(), center = p1)
                drawCircle(color = scheme.primary, radius = 5.5.dp.toPx(), center = p2)
                drawCircle(color = scheme.primary.copy(alpha = 0.28f), radius = 11.dp.toPx(), center = p2)

                // Node frames
                val boxW = 60.dp.toPx()
                val boxH = 60.dp.toPx()
                val radius = CornerRadius(18.dp.toPx(), 18.dp.toPx())

                // Left: Desktop host
                drawRoundRect(
                    color = scheme.surfaceContainerHigh,
                    topLeft = Offset(leftX - boxW / 2, midY - boxH / 2),
                    size = Size(boxW, boxH),
                    cornerRadius = radius,
                )
                drawRoundRect(
                    color = accent.copy(alpha = 0.55f),
                    topLeft = Offset(leftX - boxW / 2, midY - boxH / 2),
                    size = Size(boxW, boxH),
                    cornerRadius = radius,
                    style = Stroke(width = 2.dp.toPx()),
                )

                // Center: ADB / MCP bridge
                drawCircle(
                    color = if (adbReady) accent.copy(alpha = 0.16f) else scheme.surfaceContainerHighest,
                    radius = 28.dp.toPx(),
                    center = Offset(centerX, midY),
                )
                drawCircle(
                    color = if (adbReady) accent else scheme.outline,
                    radius = 28.dp.toPx(),
                    center = Offset(centerX, midY),
                    style = Stroke(width = 2.dp.toPx()),
                )

                // Right: Android device
                val phoneW = 46.dp.toPx()
                val phoneH = 74.dp.toPx()
                drawRoundRect(
                    color = scheme.surfaceContainerHigh,
                    topLeft = Offset(rightX - phoneW / 2, midY - phoneH / 2),
                    size = Size(phoneW, phoneH),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                )
                drawRoundRect(
                    color = if (deviceConnected) accent else scheme.outline,
                    topLeft = Offset(rightX - phoneW / 2, midY - phoneH / 2),
                    size = Size(phoneW, phoneH),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }

            // Crisp vector icons centered over the 3 nodes
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NodeIconBadge(
                    icon = Icons.Outlined.Computer,
                    label = "Desktop",
                    tint = accent,
                    modifier = Modifier.weight(1f),
                )
                NodeIconBadge(
                    icon = if (workflow == AndroidWorldWorkflow.AiAgentMcp) Icons.Outlined.Hub else Icons.Outlined.Usb,
                    label = if (workflow == AndroidWorldWorkflow.AiAgentMcp) "ADB + MCP" else "ADB Bridge",
                    tint = if (adbReady) accent else scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                NodeIconBadge(
                    icon = Icons.Outlined.PhoneAndroid,
                    label = if (deviceConnected) "Connected" else "Android",
                    tint = if (deviceConnected) accent else scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Surface(
            shape = CircleShape,
            color = scheme.surface.copy(alpha = 0.84f),
        ) {
            Text(
                text = when (workflow) {
                    AndroidWorldWorkflow.AiAgentMcp -> "UI tree ~20 ms · Tap, swipe & audit over loopback MCP"
                    AndroidWorldWorkflow.ScreenMirrorInspect -> "scrcpy 60 fps stream · Instant layout & screenshot capture"
                    AndroidWorldWorkflow.QuickDebugLogcat -> "Live filtered logcat · Foreground app & shell controls"
                },
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NodeIconBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        Spacer(Modifier.height(22.dp))
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Interactive MCP live snippet & 1-click agent connector rendered in the left media stage
 * when the user chooses the AI Agent MCP Control onboarding path.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun McpOnboardingInteractiveStage(
    mcpStatus: McpStatus,
    snippet: String?,
    connectingClient: McpClient?,
    onConnectClient: (McpClient) -> Unit,
    onCopySnippet: () -> Unit,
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
                modifier = Modifier.size(32.dp).clip(CircleShape).background(
                    if (mcpStatus.running) emerald.container else scheme.surfaceContainerHigh,
                ),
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
                    text = if (mcpStatus.running) "Loopback MCP active" else "Loopback MCP server",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = mcpStatus.url ?: "Enable the server on the right to generate your local endpoint.",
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
                text = snippet ?: "{\n  \"mcpServers\": {\n    \"androidworld\": {\n      \"url\": \"http://127.0.0.1:<port>/mcp\"\n    }\n  }\n}",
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
            listOf(McpClient.ClaudeCode, McpClient.Antigravity, McpClient.Codex, McpClient.Cursor).forEach { client ->
                FilledTonalButton(
                    onClick = { onConnectClient(client) },
                    enabled = mcpStatus.running && connectingClient == null,
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(client.displayName, maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = onCopySnippet,
                enabled = mcpStatus.running && snippet != null,
                shapes = ButtonDefaults.shapes(),
            ) {
                Icon(Icons.Outlined.ContentCopy, null, Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy JSON")
            }
            if (connectingClient != null) {
                LoadingIndicator(Modifier.size(28.dp))
            }
        }
    }
}

@Preview(name = "Desktop ADB Flow Dark", widthDp = 460, heightDp = 280)
@Composable
private fun DesktopAdbFlowDarkPreview() {
    PreviewSurface(dark = true) {
        DesktopAdbFlowGraphic(
            workflow = AndroidWorldWorkflow.AiAgentMcp,
            adbReady = true,
            deviceConnected = true,
            modifier = Modifier.padding(16.dp),
        )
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
            onCopySnippet = {},
            modifier = Modifier.padding(16.dp),
        )
    }
}
