package io.github.raghavsatyadev.androidworld.desktop.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarPresentation
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClient
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryOutcome
import io.github.raghavsatyadev.appkit.onboarding.ChecklistSparkGraphic
import io.github.raghavsatyadev.appkit.onboarding.DeviceLinkGraphic
import io.github.raghavsatyadev.appkit.onboarding.OnboardingAnswers
import io.github.raghavsatyadev.appkit.onboarding.OnboardingMedia
import io.github.raghavsatyadev.appkit.onboarding.OnboardingOption
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupItem
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupStatus
import io.github.raghavsatyadev.appkit.onboarding.OnboardingStep
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSummaryHighlight
import io.github.raghavsatyadev.appkit.onboarding.OnboardingVideoSource

/** Pure step-graph resolver for AndroidWorld's adaptive branching onboarding journey. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal fun buildAndroidWorldOnboardingSteps(
    answers: OnboardingAnswers,
    env: OnboardingEnvironmentState,
    onVerifyAdb: () -> Unit,
    onRescanDevices: () -> Unit,
    onSelectDevice: (DeviceSerial) -> Unit,
    onPairWifi: () -> Unit,
    onEnableMcp: () -> Unit,
    onCopyMcpSnippet: () -> Unit,
    onConnectMcpClient: (McpClient) -> Unit,
    onVerifyScrcpy: () -> Unit,
    onTestCapture: () -> Unit,
): List<OnboardingStep> {
    val chosen = AndroidWorldWorkflow.fromStorage(answers.selectedOption(AndroidWorldWorkflow.WORKFLOW_STEP_ID))
    val adbFound = env.adbOutcome as? DiscoveryOutcome.Found
    val scrcpyFound = env.scrcpyOutcome as? DiscoveryOutcome.Found
    val onlineDevice = (env.deviceBar.bar as? DeviceBarPresentation.Online)?.device

    return buildList {
        // Step 1: Primary workflow choice
        add(
            OnboardingStep.ChoiceStep(
                id = AndroidWorldWorkflow.WORKFLOW_STEP_ID,
                eyebrow = "Welcome to AndroidWorld",
                title = "Choose your primary workflow",
                subtitle = "We'll set up your tools in this guide and focus your Home screen on what you use first.",
                options = AndroidWorldWorkflow.entries.map { wf ->
                    OnboardingOption(
                        id = wf.storageKey,
                        title = wf.title,
                        subtitle = wf.subtitle,
                        icon = wf.icon,
                        badge = wf.badge,
                    )
                },
                media = OnboardingMedia.Graphic { mod ->
                    DesktopAdbFlowGraphic(
                        workflow = chosen,
                        adbReady = adbFound != null,
                        deviceConnected = onlineDevice != null,
                        modifier = mod,
                    )
                },
                primaryActionLabel = "Set up ${chosen.shortTitle}",
            ),
        )

        // Step 2: Live ADB & device setup
        add(
            OnboardingStep.SetupStep(
                id = "adb_device_setup",
                eyebrow = "Core prerequisites",
                title = "Verify ADB & connect a device",
                subtitle = "AndroidWorld talks to phones and emulators over ADB. Let's check your environment right now.",
                items = listOf(
                    OnboardingSetupItem(
                        id = "adb_binary",
                        title = "ADB platform-tools",
                        subtitle = adbFound?.let { "Found ADB ${it.tool.version} (${it.tool.path.value})" }
                            ?: "Required to discover devices, inspect UI trees, and stream logs.",
                        actionLabel = if (adbFound != null) "Rescan" else "Verify ADB",
                        status = when {
                            env.adbScanning -> OnboardingSetupStatus.InProgress
                            adbFound != null -> OnboardingSetupStatus.Completed
                            else -> OnboardingSetupStatus.NeedsAttention("adb not found on PATH or Android SDK")
                        },
                        required = false,
                        helperHint = if (adbFound == null) "Install Android Platform Tools or set a custom path later in Settings." else null,
                        icon = Icons.Outlined.Terminal,
                        onAction = onVerifyAdb,
                    ),
                    OnboardingSetupItem(
                        id = "android_device",
                        title = "Connected Android device",
                        subtitle = deviceSubtitle(env.deviceBar),
                        actionLabel = "Rescan",
                        status = deviceSetupStatus(env.deviceBar),
                        required = false,
                        helperHint = when {
                            env.deviceBar.bar is DeviceBarPresentation.SelectDevice ->
                                "Pick any detected USB, Wi-Fi, or emulator device from the inline selector."
                            onlineDevice == null ->
                                "Enable USB debugging on your phone or start an emulator."
                            env.deviceBar.picker.items.size > 1 ->
                                "You can switch target devices anytime using the inline selector."
                            else -> null
                        },
                        icon = Icons.Outlined.PhoneAndroid,
                        onAction = onRescanDevices,
                    ),
                    OnboardingSetupItem(
                        id = "wifi_pair",
                        title = "Wireless debugging (optional)",
                        subtitle = "Pair an Android 11+ phone over LAN using QR code or pairing code.",
                        actionLabel = "Pair Wi-Fi",
                        status = if (onlineDevice != null) OnboardingSetupStatus.Skipped else OnboardingSetupStatus.Pending,
                        required = false,
                        icon = Icons.Outlined.Wifi,
                        onAction = onPairWifi,
                    ),
                ),
                media = if (env.deviceBar.picker.items.size > 1) {
                    OnboardingMedia.Interactive { mod ->
                        OnboardingDeviceSelectorStage(
                            deviceBar = env.deviceBar,
                            onSelectDevice = onSelectDevice,
                            onRescan = onRescanDevices,
                            modifier = mod,
                        )
                    }
                } else {
                    OnboardingMedia.Graphic { mod -> DeviceLinkGraphic(mod) }
                },
                primaryActionLabel = "Continue",
            ),
        )

        // Step 3: Branched setup based on Step 1 workflow
        when (chosen) {
            AndroidWorldWorkflow.AiAgentMcp -> add(
                OnboardingStep.SetupStep(
                    id = "mcp_setup",
                    eyebrow = "AI Agent MCP Control",
                    title = "Start & connect the MCP server",
                    subtitle = "Expose live UI trees (~20 ms), tap/swipe controls, and crash diagnostics to coding agents over loopback HTTP.",
                    items = listOf(
                        OnboardingSetupItem(
                            id = "mcp_server",
                            title = "Local MCP server",
                            subtitle = if (env.mcpStatus.running) {
                                "${env.mcpStatus.url} · ${env.mcpStatus.toolCount} tools active"
                            } else {
                                "Start the token-protected server on 127.0.0.1."
                            },
                            actionLabel = if (env.mcpStatus.running) "Running" else "Enable",
                            status = when {
                                env.mcpStatus.error != null -> OnboardingSetupStatus.NeedsAttention(env.mcpStatus.error)
                                env.mcpStatus.running -> OnboardingSetupStatus.Completed
                                else -> OnboardingSetupStatus.Pending
                            },
                            required = false,
                            icon = Icons.Outlined.Hub,
                            onAction = onEnableMcp,
                        ),
                        OnboardingSetupItem(
                            id = "mcp_snippet",
                            title = "Wire your AI agent",
                            subtitle = env.mcpConnectedClient?.let { "Connected ${it.displayName} as \"androidworld\"." }
                                ?: "Use the 1-click buttons on the left or copy the JSON config snippet.",
                            actionLabel = if (env.mcpSnippetCopied) "Copied" else "Copy JSON",
                            status = when {
                                env.mcpConnectedClient != null || env.mcpSnippetCopied -> OnboardingSetupStatus.Completed
                                env.mcpStatus.running -> OnboardingSetupStatus.Pending
                                else -> OnboardingSetupStatus.NeedsAttention("Enable MCP server first")
                            },
                            required = false,
                            icon = Icons.Outlined.ContentCopy,
                            onAction = onCopyMcpSnippet,
                        ),
                    ),
                    media = OnboardingMedia.Interactive { mod ->
                        McpOnboardingInteractiveStage(
                            mcpStatus = env.mcpStatus,
                            snippet = env.mcpSnippet,
                            connectingClient = env.mcpConnectingClient,
                            onConnectClient = onConnectMcpClient,
                            onCopySnippet = onCopyMcpSnippet,
                            modifier = mod,
                        )
                    },
                    primaryActionLabel = "Review setup",
                ),
            )

            AndroidWorldWorkflow.ScreenMirrorInspect -> add(
                OnboardingStep.SetupStep(
                    id = "mirror_setup",
                    eyebrow = "Live Screen Mirror & Inspect",
                    title = "Verify scrcpy & capture tools",
                    subtitle = "Check low-latency mirroring and instant screenshot / UI hierarchy readiness.",
                    items = listOf(
                        OnboardingSetupItem(
                            id = "scrcpy_binary",
                            title = "scrcpy screen mirror",
                            subtitle = scrcpyFound?.let { "Found scrcpy ${it.tool.version} (${it.tool.path.value})" }
                                ?: "Optional for live 60 fps mirroring; screenshots and layout trees work with ADB alone.",
                            actionLabel = if (scrcpyFound != null) "Rescan" else "Verify",
                            status = when {
                                env.scrcpyScanning -> OnboardingSetupStatus.InProgress
                                scrcpyFound != null -> OnboardingSetupStatus.Completed
                                else -> OnboardingSetupStatus.Pending
                            },
                            required = false,
                            icon = Icons.Outlined.ScreenShare,
                            onAction = onVerifyScrcpy,
                        ),
                        OnboardingSetupItem(
                            id = "capture_check",
                            title = "Screenshot & layout capture",
                            subtitle = if (onlineDevice != null) {
                                "Ready on ${onlineDevice.displayName}. Run a quick test capture now."
                            } else {
                                "Connect a device to run a live screenshot capture test."
                            },
                            actionLabel = if (env.captureVerified) "Captured" else "Test capture",
                            status = when {
                                env.captureVerified -> OnboardingSetupStatus.Completed
                                onlineDevice != null -> OnboardingSetupStatus.Pending
                                else -> OnboardingSetupStatus.NeedsAttention("No online device")
                            },
                            required = false,
                            icon = Icons.Outlined.PhotoCamera,
                            onAction = onTestCapture,
                        ),
                    ),
                    media = OnboardingMedia.Video(
                        source = OnboardingVideoSource(
                            uri = "",
                            title = "Live Mirror & Layout Inspector",
                            subtitle = "Stream 60 fps device frames and inspect clickable view bounds",
                            durationLabel = "0:12",
                        ),
                        fallbackGraphic = { mod ->
                            DesktopAdbFlowGraphic(
                                workflow = AndroidWorldWorkflow.ScreenMirrorInspect,
                                adbReady = adbFound != null,
                                deviceConnected = onlineDevice != null,
                                modifier = mod,
                            )
                        },
                    ),
                    primaryActionLabel = "Review setup",
                ),
            )

            AndroidWorldWorkflow.QuickDebugLogcat -> add(
                OnboardingStep.WalkthroughStep(
                    id = "debug_walkthrough",
                    eyebrow = "Quick Device Debugging",
                    title = "Debug apps & logs without clutter",
                    subtitle = "Your Home screen puts live device status and 1-click Logcat front and center.",
                    highlights = listOf(
                        "Filter live logcat by active foreground app or severity level (${env.logcatBufferKb} KB ring buffer).",
                        "Restart, force-stop, or capture screenshots of the active app right from Home.",
                        "Power tools (dumpsys, shell, databases, preferences, deep links) stay neatly tucked in the rail.",
                    ),
                    interactiveDemo = { mod ->
                        Row(
                            modifier = mod.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = if (onlineDevice != null) Icons.Outlined.CheckCircle else Icons.Outlined.Usb,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = onlineDevice?.displayName ?: "Waiting for a target device",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = onlineDevice?.let { "Serial ${it.serial.value} · Ready for logcat & app controls" }
                                        ?: "Plug in a phone or launch an emulator anytime.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(onClick = onRescanDevices, shapes = ButtonDefaults.shapes()) {
                                Text("Rescan")
                            }
                        }
                    },
                    media = OnboardingMedia.Video(
                        source = OnboardingVideoSource(
                            uri = "",
                            title = "Logcat & App Lifecycle Flow",
                            subtitle = "Real-time ADB log stream paired with foreground app inspection",
                            durationLabel = "0:10",
                        ),
                        fallbackGraphic = { mod ->
                            DesktopAdbFlowGraphic(
                                workflow = AndroidWorldWorkflow.QuickDebugLogcat,
                                adbReady = adbFound != null,
                                deviceConnected = onlineDevice != null,
                                modifier = mod,
                            )
                        },
                    ),
                    primaryActionLabel = "Review setup",
                ),
            )
        }

        // Step 4: Personalized ready summary
        add(
            OnboardingStep.ReadyStep(
                id = "ready",
                eyebrow = "All set",
                title = "Your workspace is tailored",
                subtitle = "Jump straight into your focused Home screen. You can replay this guide anytime from Settings.",
                summaryItems = listOf(
                    OnboardingSummaryHighlight("Primary workflow", chosen.title, chosen.icon),
                    OnboardingSummaryHighlight(
                        label = "ADB & Device",
                        value = buildString {
                            append(adbFound?.let { "ADB ${it.tool.version}" } ?: "ADB not detected yet")
                            append(" · ")
                            append(onlineDevice?.displayName ?: "No device connected")
                        },
                        icon = Icons.Outlined.PhoneAndroid,
                    ),
                    when (chosen) {
                        AndroidWorldWorkflow.AiAgentMcp -> OnboardingSummaryHighlight(
                            label = "MCP server",
                            value = if (env.mcpStatus.running) "Running (${env.mcpStatus.toolCount} tools)" else "Off (enable with 1 click on Home)",
                            icon = Icons.Outlined.Hub,
                        )
                        AndroidWorldWorkflow.ScreenMirrorInspect -> OnboardingSummaryHighlight(
                            label = "Mirror & capture",
                            value = scrcpyFound?.let { "scrcpy ${it.tool.version} ready" } ?: "ADB capture ready",
                            icon = Icons.Outlined.ScreenShare,
                        )
                        AndroidWorldWorkflow.QuickDebugLogcat -> OnboardingSummaryHighlight(
                            label = "Logcat buffer",
                            value = "${env.logcatBufferKb} KB ring buffer ready",
                            icon = Icons.AutoMirrored.Outlined.Notes,
                        )
                    },
                ),
                media = OnboardingMedia.Graphic { mod -> ChecklistSparkGraphic(mod) },
                primaryActionLabel = "Open workspace",
            ),
        )
    }
}

private fun deviceSubtitle(bar: DeviceBarViewState): String = when (val p = bar.bar) {
    DeviceBarPresentation.Loading -> "Scanning connected USB, Wi-Fi, and emulator devices…"
    DeviceBarPresentation.NoDevice -> "No device detected yet. Connect a phone or start an emulator."
    is DeviceBarPresentation.SelectDevice -> "${p.deviceCount} devices detected — pick a target device in the inline selector."
    is DeviceBarPresentation.Online -> "Connected to ${p.device.displayName} (${p.device.serial.value})"
    is DeviceBarPresentation.Unauthorized -> "${p.device.displayName} needs USB debugging authorization on screen."
    is DeviceBarPresentation.Offline -> "${p.device.displayName} is offline — reconnect USB or restart ADB."
    is DeviceBarPresentation.Error -> "ADB error: ${p.message}"
}

private fun deviceSetupStatus(bar: DeviceBarViewState): OnboardingSetupStatus = when (val p = bar.bar) {
    DeviceBarPresentation.Loading -> OnboardingSetupStatus.InProgress
    is DeviceBarPresentation.Online -> OnboardingSetupStatus.Completed
    DeviceBarPresentation.NoDevice -> OnboardingSetupStatus.Pending
    is DeviceBarPresentation.SelectDevice -> OnboardingSetupStatus.NeedsAttention("${p.deviceCount} devices waiting")
    is DeviceBarPresentation.Unauthorized -> OnboardingSetupStatus.NeedsAttention("Allow USB debugging on phone")
    is DeviceBarPresentation.Offline -> OnboardingSetupStatus.NeedsAttention("Device offline")
    is DeviceBarPresentation.Error -> OnboardingSetupStatus.NeedsAttention(p.message)
}
