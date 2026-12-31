package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyDivider
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpCallRecord
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpSession
import io.github.raghavsatyadev.androidworld.desktop.ui.components.LuminousStatusDot
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** A session counts as active when it called a tool (or connected) within this window. */
private const val ACTIVE_MS = 60_000L
private val CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())

/**
 * Connected agents: one row per session (status dot, client and version, short session id, last
 * call, call count, connected time) with a Disconnect button and an expandable log of its last calls.
 * Idle sessions fold behind a "Show idle" toggle.
 */
@Composable
fun McpAgentsList(
    sessions: List<McpSession>,
    nowMillis: Long,
    onDisconnect: (String) -> Unit,
    modifier: Modifier = Modifier,
    initiallyExpanded: Set<String> = emptySet(),
    initiallyShowIdle: Boolean = false,
) {
    val (active, idle) = sessions.partition { nowMillis - it.lastActiveMillis < ACTIVE_MS }
    var showIdle by remember { mutableStateOf(initiallyShowIdle) }
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val toggle: (String) -> Unit = { id -> expanded = if (id in expanded) expanded - id else expanded + id }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Connected agents", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
                "${active.size} active · ${idle.size} idle",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (active.isEmpty()) {
            Text(
                "No agent has called a tool in the last minute.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        active.forEach { session ->
            AgentRow(session, nowMillis, active = true, expanded = session.id in expanded, onToggle = { toggle(session.id) }, onDisconnect = { onDisconnect(session.id) })
        }
        if (idle.isNotEmpty()) {
            val names = idle.groupBy { it.clientName }.entries.joinToString(", ") { (name, group) -> if (group.size > 1) "$name ×${group.size}" else name }
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(active = false)
                Text(
                    "Idle: $names",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                )
                EnergyGhostButton(onClick = { showIdle = !showIdle }) { Text(if (showIdle) "Hide idle" else "Show idle") }
            }
            AnimatedVisibility(showIdle) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    idle.forEach { session ->
                        AgentRow(session, nowMillis, active = false, expanded = session.id in expanded, onToggle = { toggle(session.id) }, onDisconnect = { onDisconnect(session.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentRow(
    session: McpSession,
    nowMillis: Long,
    active: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDisconnect: () -> Unit,
) {
    GlassPanel(
        shape = MaterialTheme.shapes.medium,
        hue = if (active) EnergyHue.Emerald else null,
        glow = { if (active) 0.30f else 0f },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth()
                    .desktopHover(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button, onClickLabel = if (expanded) "Hide call log" else "Show call log", onClick = onToggle)
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(active)
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(session.clientName, style = MaterialTheme.typography.bodyLarge)
                        session.clientVersion?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Text(
                            "#${session.id.take(4)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = AppMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val last = session.lastCall?.let { "$it · ${ago(nowMillis - (session.lastCallAtMillis ?: nowMillis))}" } ?: "No tool calls yet"
                    val calls = "${session.callCount} call${if (session.callCount == 1) "" else "s"}" + if (session.errorCount > 0) " (${session.errorCount} failed)" else ""
                    Text(
                        "$last  ·  $calls  ·  connected ${ago(nowMillis - session.connectedAtMillis)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                EnergyGhostButton(onClick = onDisconnect, hue = EnergyHue.Coral) { Text("Disconnect") }
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "Hide call log" else "Show call log",
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            AnimatedVisibility(expanded) { CallLog(session.recentCalls) }
        }
    }
}

@Composable
private fun CallLog(calls: List<McpCallRecord>) {
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
        EnergyDivider(Modifier.padding(bottom = 6.dp))
        if (calls.isEmpty()) {
            Text("No calls yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        calls.forEach { call ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                val tint = if (call.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                Text(
                    CLOCK.format(Instant.ofEpochMilli(call.atMillis)),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = AppMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) {
                    if (call.isError) Icon(Icons.Filled.Warning, "Failed", Modifier.size(14.dp), tint = tint)
                }
                Text(
                    call.summary,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily, fontFeatureSettings = "tnum"),
                    color = if (call.isError) tint else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${call.device ?: "selected device"} · ${call.durationMillis} ms",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun StatusDot(active: Boolean) {
    LuminousStatusDot(active = active)
}

private fun ago(ms: Long): String = when {
    ms < 5_000 -> "just now"
    ms < 60_000 -> "${ms / 1000}s ago"
    ms < 3_600_000 -> "${ms / 60_000}m ago"
    else -> "${ms / 3_600_000}h ago"
}

private const val PREVIEW_NOW = 1_800_000_000_000L

internal val previewAgentSessions = listOf(
    McpSession(
        id = "a1f3c9", clientName = "Claude Code", clientVersion = "2.4.1",
        lastCall = "tap(120, 640)", lastCallAtMillis = PREVIEW_NOW - 12_000, connectedAtMillis = PREVIEW_NOW - 1_500_000,
        callCount = 48, errorCount = 1,
        recentCalls = listOf(
            McpCallRecord("tap(120, 640)", PREVIEW_NOW - 12_000, 310, isError = false),
            McpCallRecord("get_ui(return_ui=true)", PREVIEW_NOW - 20_000, 880, isError = false),
            McpCallRecord("open_app(io.github.raghavsatyadev.scus)", PREVIEW_NOW - 31_000, 1_420, isError = true, device = "emulator-5554"),
        ),
    ),
    McpSession(
        id = "7be210", clientName = "Antigravity Client", clientVersion = "1.12",
        lastCall = "screenshot(annotate=true)", lastCallAtMillis = PREVIEW_NOW - 40_000, connectedAtMillis = PREVIEW_NOW - 300_000, callCount = 3,
    ),
    McpSession(id = "c04d77", clientName = "Claude Code", clientVersion = "2.4.1", lastCall = "logcat", lastCallAtMillis = PREVIEW_NOW - 180_000, connectedAtMillis = PREVIEW_NOW - 2_400_000, callCount = 9),
    McpSession(id = "e9a011", clientName = "Claude Code", clientVersion = "2.4.1", connectedAtMillis = PREVIEW_NOW - 240_000),
)

@Preview(name = "Agents list Light", widthDp = 820, heightDp = 420)
@Composable
private fun McpAgentsListLightPreview() {
    PreviewSurface(dark = false) {
        McpAgentsList(previewAgentSessions, PREVIEW_NOW, onDisconnect = {}, initiallyExpanded = setOf("a1f3c9"))
    }
}

@Preview(name = "Agents list Dark, idle shown", widthDp = 820, heightDp = 420)
@Composable
private fun McpAgentsListDarkPreview() {
    PreviewSurface(dark = true) {
        McpAgentsList(previewAgentSessions, PREVIEW_NOW, onDisconnect = {}, initiallyShowIdle = true)
    }
}

@Preview(name = "Agents list Dark, all idle", widthDp = 820, heightDp = 200)
@Composable
private fun McpAgentsListIdlePreview() {
    PreviewSurface(dark = true) {
        McpAgentsList(previewAgentSessions.drop(2), PREVIEW_NOW, onDisconnect = {})
    }
}
