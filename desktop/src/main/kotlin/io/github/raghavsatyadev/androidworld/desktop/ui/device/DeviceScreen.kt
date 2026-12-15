package io.github.raghavsatyadev.androidworld.desktop.ui.device

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.capture.CaptureIntent
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppAction
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppDisplay
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppSnapshot
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppViewState
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarIntent
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsIntent
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsViewState
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactId
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactState
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactValue
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactsSnapshot
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.feedback.FeedbackSeverity
import io.github.raghavsatyadev.androidworld.core.domain.foreground.ForegroundState
import io.github.raghavsatyadev.androidworld.core.domain.foreground.PackageDetails
import io.github.raghavsatyadev.androidworld.core.domain.foreground.ProcessInfo
import io.github.raghavsatyadev.androidworld.core.domain.packages.AppInfo
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.AppIconImage
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Area
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Section
import io.github.raghavsatyadev.androidworld.desktop.ui.onboarding.AndroidWorldWorkflow
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.rememberMissingTool
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.AppMonoFontFamily
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import kotlin.time.Duration.Companion.minutes

@Composable
fun DeviceScreen(
    graph: AppGraph,
    primaryWorkflow: AndroidWorldWorkflow,
    onReplayOnboarding: () -> Unit,
) {
    val facts by graph.deviceFacts.state.collectAsState()
    val bar by graph.deviceBar.state.collectAsState()
    val mcpStatus by graph.mcp.status.collectAsState()
    val currentAppVm = graph.currentApp
    val currentApp by currentAppVm.state.collectAsState()
    val missingAdb = if (facts is DeviceFactsViewState.NoDevice) rememberMissingTool(graph, ToolId.Adb) else null

    DisposableEffect(currentAppVm, facts !is DeviceFactsViewState.NoDevice) {
        if (facts !is DeviceFactsViewState.NoDevice) {
            currentAppVm.setVisible(true)
            currentAppVm.setWindowFocused(true)
        }
        onDispose { currentAppVm.setVisible(false) }
    }

    DeviceScreenContent(
        workflow = primaryWorkflow,
        facts = facts,
        deviceBar = bar,
        mcpStatus = mcpStatus,
        missingAdb = missingAdb != null,
        currentApp = currentApp,
        onFactsIntent = graph.deviceFacts::handle,
        onRefreshDevices = { graph.deviceBar.handle(DeviceBarIntent.Refresh) },
        onPairWifi = { graph.deviceBar.handle(DeviceBarIntent.RequestPairOverWifi) },
        onPrimaryAction = {
            when (primaryWorkflow) {
                AndroidWorldWorkflow.AiAgentMcp -> {
                    if (!mcpStatus.running) {
                        graph.mcp.setAccess(McpAccess.FullControl)
                        graph.toast("MCP server enabled", FeedbackSeverity.Success)
                    } else {
                        val snippet = graph.mcp.configSnippet()
                        if (snippet != null) {
                            Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(snippet), null)
                            graph.toast("MCP JSON snippet copied", FeedbackSeverity.Success)
                        }
                    }
                }
                AndroidWorldWorkflow.ScreenMirrorInspect -> graph.navigator.open(Area.Screen, Section.Share)
                AndroidWorldWorkflow.QuickDebugLogcat -> graph.navigator.open(Area.Logcat, Section.Logcat)
            }
        },
        onSecondaryAction = {
            when (primaryWorkflow) {
                AndroidWorldWorkflow.AiAgentMcp -> graph.navigator.open(Area.Settings, Section.General)
                AndroidWorldWorkflow.ScreenMirrorInspect -> graph.navigator.open(Area.Screen, Section.Inspector)
                AndroidWorldWorkflow.QuickDebugLogcat -> graph.capture.handle(CaptureIntent.CaptureScreenshot)
            }
        },
        onOpenAreaSection = { area, section -> graph.navigator.open(area, section) },
        onCurrentAppAction = currentAppVm::perform,
        onReplayOnboarding = onReplayOnboarding,
        onCommandCopied = { graph.toast("Command copied") },
    )
}

/**
 * De-convoluted Hero Home Screen: focuses squarely on the active connected device and the
 * 1-click primary action for the user's chosen workflow, keeping power tools in secondary tabs.
 */
@Composable
fun DeviceScreenContent(
    workflow: AndroidWorldWorkflow,
    facts: DeviceFactsViewState,
    deviceBar: DeviceBarViewState,
    mcpStatus: McpStatus,
    missingAdb: Boolean,
    currentApp: CurrentAppViewState,
    onFactsIntent: (DeviceFactsIntent) -> Unit,
    onRefreshDevices: () -> Unit,
    onPairWifi: () -> Unit,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: () -> Unit,
    onOpenAreaSection: (Area, Section) -> Unit,
    onCurrentAppAction: (CurrentAppAction, String) -> Unit,
    onReplayOnboarding: () -> Unit,
    onCommandCopied: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 920.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            ActiveDeviceHeroCard(
                workflow = workflow,
                facts = facts,
                deviceBar = deviceBar,
                mcpStatus = mcpStatus,
                missingAdb = missingAdb,
                onFactsIntent = onFactsIntent,
                onRefreshDevices = onRefreshDevices,
                onPairWifi = onPairWifi,
                onPrimaryAction = onPrimaryAction,
                onSecondaryAction = onSecondaryAction,
                onReplayOnboarding = onReplayOnboarding,
                onCommandCopied = onCommandCopied,
            )

            if (facts !is DeviceFactsViewState.NoDevice) {
                QuietForegroundStrip(
                    currentApp = currentApp,
                    onAction = onCurrentAppAction,
                    onOpenRemote = { onOpenAreaSection(Area.Device, Section.Remote) },
                )
            }

            QuickLaunchStrip(
                workflow = workflow,
                onOpenAreaSection = onOpenAreaSection,
                onReplayOnboarding = onReplayOnboarding,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuietForegroundStrip(
    currentApp: CurrentAppViewState,
    onAction: (CurrentAppAction, String) -> Unit,
    onOpenRemote: () -> Unit,
) {
    val display = currentApp.display
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (display) {
                is CurrentAppDisplay.App -> {
                    AppIconImage(display.snapshot.info?.icon)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = display.snapshot.info?.label ?: display.app.packageName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = display.app.packageName,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = AppMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            val act = if (display.killed) CurrentAppAction.Launch else CurrentAppAction.Restart
                            onAction(act, display.app.packageName)
                        },
                        enabled = currentApp.busy == null,
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Icon(
                            if (display.killed) Icons.Rounded.PlayArrow else Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (display.killed) "Launch" else "Restart")
                    }
                }
                else -> {
                    Column(Modifier.weight(1f)) {
                        Text("Foreground app", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = when (display) {
                                CurrentAppDisplay.Locked -> "Device screen is locked"
                                is CurrentAppDisplay.Home -> "Launcher home"
                                CurrentAppDisplay.Reading -> "Reading active app…"
                                is CurrentAppDisplay.Error -> display.reason
                                is CurrentAppDisplay.App -> ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            TextButton(onClick = onOpenRemote, shapes = ButtonDefaults.shapes()) {
                Text("Remote & Controls")
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuickLaunchStrip(
    workflow: AndroidWorldWorkflow,
    onOpenAreaSection: (Area, Section) -> Unit,
    onReplayOnboarding: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Quick workspace jumps",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onReplayOnboarding, shapes = ButtonDefaults.shapes()) {
                Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Workflow: ${workflow.shortTitle}")
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            QuickJumpPill("Screen Mirror", Icons.Outlined.ScreenShare) {
                onOpenAreaSection(Area.Screen, Section.Share)
            }
            QuickJumpPill("Live Logcat", Icons.AutoMirrored.Outlined.Notes) {
                onOpenAreaSection(Area.Logcat, Section.Logcat)
            }
            QuickJumpPill("Installed Apps", Icons.Outlined.Apps) {
                onOpenAreaSection(Area.Apps, Section.Installed)
            }
            QuickJumpPill("Remote & Controls", Icons.Outlined.Tune) {
                onOpenAreaSection(Area.Device, Section.Remote)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuickJumpPill(label: String, icon: ImageVector, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Preview(name = "Hero Home Light", widthDp = 1120, heightDp = 760)
@Composable
private fun DeviceScreenLightPreview() {
    DeviceScreenPreview(dark = false)
}

@Preview(name = "Hero Home Dark", widthDp = 1120, heightDp = 760)
@Composable
private fun DeviceScreenDarkPreview() {
    DeviceScreenPreview(dark = true)
}

@Composable
private fun DeviceScreenPreview(dark: Boolean) {
    val fg = ForegroundState.App(packageName = "com.example.shop.debug", activity = ".checkout.CheckoutActivity")
    PreviewSurface(dark = dark) {
        DeviceScreenContent(
            workflow = AndroidWorldWorkflow.AiAgentMcp,
            facts = DeviceFactsViewState.Connected(
                DeviceFactsSnapshot(
                    serial = PreviewFixtures.pixelSerial,
                    facts = mapOf(
                        DeviceFactId.AndroidVersion to DeviceFactState.Available(DeviceFactValue.AndroidVersion("15", 35)),
                        DeviceFactId.Resolution to DeviceFactState.Available(DeviceFactValue.Resolution(1344, 2992)),
                        DeviceFactId.Battery to DeviceFactState.Available(DeviceFactValue.Battery(88, charging = true)),
                    ),
                ),
            ),
            deviceBar = PreviewFixtures.sampleDeviceBar,
            mcpStatus = PreviewFixtures.sampleMcpStatus,
            missingAdb = false,
            currentApp = CurrentAppViewState(
                display = CurrentAppDisplay.App(
                    snapshot = CurrentAppSnapshot(
                        foreground = fg,
                        details = PackageDetails("2.4.0-debug", 20400L, 26, 35, debuggable = true, system = false, emptyList()),
                        process = ProcessInfo(pid = 14820, runningFor = 18.minutes),
                        info = AppInfo("com.example.shop.debug", "Sample Shop", isDebuggable = true, icon = null),
                    ),
                    app = fg,
                    killed = false,
                ),
                deviceOnline = true,
            ),
            onFactsIntent = {},
            onRefreshDevices = {},
            onPairWifi = {},
            onPrimaryAction = {},
            onSecondaryAction = {},
            onOpenAreaSection = { _, _ -> },
            onCurrentAppAction = { _, _ -> },
            onReplayOnboarding = {},
        )
    }
}
