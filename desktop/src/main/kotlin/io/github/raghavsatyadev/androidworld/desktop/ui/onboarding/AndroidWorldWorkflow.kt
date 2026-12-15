package io.github.raghavsatyadev.androidworld.desktop.ui.onboarding

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Primary desktop workflow chosen during adaptive onboarding.
 * Drives both the branched setup steps and the hero primary action on the Home screen.
 */
enum class AndroidWorldWorkflow(
    val storageKey: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val heroActionLabel: String,
    val heroDescription: String,
    val icon: ImageVector,
    val badge: String? = null,
) {
    AiAgentMcp(
        storageKey = "mcp",
        title = "AI Agent MCP Control",
        shortTitle = "AI Agent MCP",
        subtitle = "Let Claude Code, Antigravity, Codex, or Cursor read live UI trees and drive devices.",
        heroActionLabel = "Manage MCP Server",
        heroDescription = "Local token-protected MCP server ready for coding agents.",
        icon = Icons.Outlined.Hub,
        badge = "Popular",
    ),
    ScreenMirrorInspect(
        storageKey = "mirror",
        title = "Live Screen Mirror & Inspect",
        shortTitle = "Mirror & Inspect",
        subtitle = "Stream 60 fps screens via scrcpy, capture screenshots, and inspect view hierarchies.",
        heroActionLabel = "Launch Live Mirror",
        heroDescription = "Low-latency screen stream and layout tree inspector.",
        icon = Icons.Outlined.ScreenShare,
    ),
    QuickDebugLogcat(
        storageKey = "debug",
        title = "Quick Device Debugging & Logcat",
        shortTitle = "Debug & Logcat",
        subtitle = "Stream filtered logcat, restart foreground apps, and launch deep links fast.",
        heroActionLabel = "Open Live Logcat",
        heroDescription = "Real-time logcat filtering, foreground app lifecycle, and quick captures.",
        icon = Icons.AutoMirrored.Outlined.Notes,
    );

    companion object {
        const val WORKFLOW_STEP_ID = "workflow"

        fun fromStorage(key: String?): AndroidWorldWorkflow =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: AiAgentMcp
    }
}
