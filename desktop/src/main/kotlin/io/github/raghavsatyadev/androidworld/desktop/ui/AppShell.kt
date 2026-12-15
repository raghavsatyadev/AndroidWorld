package io.github.raghavsatyadev.androidworld.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarIntent
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.application.devicefacts.DeviceFactsViewState
import io.github.raghavsatyadev.androidworld.core.application.feedback.FeedbackIntent
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactId
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactState
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactValue
import io.github.raghavsatyadev.androidworld.core.domain.devicefacts.DeviceFactsSnapshot
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ConfirmDialogHost
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.components.luminousEnergyBorder
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Area
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Location
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Section
import io.github.raghavsatyadev.androidworld.desktop.ui.onboarding.AndroidWorldOnboarding
import io.github.raghavsatyadev.androidworld.desktop.ui.onboarding.AndroidWorldWorkflow
import io.github.raghavsatyadev.androidworld.desktop.ui.pairing.WifiPairingDialogHost
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppShell(graph: AppGraph, themeMode: AppThemeMode, onThemeMode: (AppThemeMode) -> Unit) {
    val location by graph.navigator.location.collectAsState()
    val mcpStatus by graph.mcp.status.collectAsState()
    val deviceBarState by graph.deviceBar.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var showOnboarding by remember { mutableStateOf(!graph.store.state.onboardingCompleted) }
    var primaryWorkflow by remember { mutableStateOf(AndroidWorldWorkflow.fromStorage(graph.store.state.primaryWorkflow)) }
    Toasts(graph, snackbar)

    if (showOnboarding) {
        AndroidWorldOnboarding(
            graph = graph,
            themeMode = themeMode,
            onThemeMode = onThemeMode,
            initialWorkflow = primaryWorkflow,
            onComplete = { chosen ->
                primaryWorkflow = chosen
                graph.store.update { it.copy(onboardingCompleted = true, primaryWorkflow = chosen.storageKey) }
                graph.navigator.open(Area.Device, Section.Overview)
                showOnboarding = false
            },
        )
    } else {
        AppShellContent(
            location = location,
            mcpStatus = mcpStatus,
            deviceBarState = deviceBarState,
            onOpenArea = graph.navigator::open,
            onSelectSection = graph.navigator::select,
            onDeviceBarIntent = graph.deviceBar::handle,
            themeMode = themeMode,
            onThemeMode = onThemeMode,
            snackbar = snackbar,
        ) {
            AnimatedContent(location, transitionSpec = fadeThrough(), contentKey = { it.encode() }) { at ->
                Destinations(
                    graph = graph,
                    location = at,
                    themeMode = themeMode,
                    onThemeMode = onThemeMode,
                    primaryWorkflow = primaryWorkflow,
                    onReplayOnboarding = { showOnboarding = true },
                )
            }
        }
    }
    ConfirmDialogHost(graph.confirmations)
    WifiPairingDialogHost(graph)
}

/** Stateless shell chrome: compact rail, top header with MCP status & device bar, section tabs, and content area. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppShellContent(
    location: Location,
    mcpStatus: McpStatus,
    deviceBarState: DeviceBarViewState,
    onOpenArea: (Area) -> Unit,
    onSelectSection: (Section) -> Unit,
    onDeviceBarIntent: (DeviceBarIntent) -> Unit,
    themeMode: AppThemeMode,
    onThemeMode: (AppThemeMode) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AppRail(location = location, mcpRunning = mcpStatus.running, onOpenArea = onOpenArea)
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Column {
                        Row(
                            Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AnimatedContent(location.area, transitionSpec = fadeThrough(), modifier = Modifier.weight(1f)) { area ->
                                Text(area.label, style = MaterialTheme.typography.headlineSmall)
                            }
                            if (mcpStatus.running) {
                                val emerald = LocalSemanticColors.current.emerald
                                Surface(
                                    shape = CircleShape,
                                    color = emerald.container,
                                    contentColor = emerald.onContainer,
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .luminousEnergyBorder(
                                            active = mcpStatus.sessions.isNotEmpty(),
                                            shape = CircleShape,
                                            strokeWidth = 1.25.dp,
                                        ),
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.Outlined.Hub, "MCP on", tint = emerald.accent, modifier = Modifier.size(16.dp))
                                        Text(
                                            "MCP · ${mcpStatus.sessions.size} agent" + if (mcpStatus.sessions.size == 1) "" else "s",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = emerald.onContainer,
                                        )
                                    }
                                }
                            }
                            DeviceBarContent(deviceBarState, onDeviceBarIntent)
                            ExpressiveThemeToggleButton(
                                mode = themeMode,
                                onModeChange = onThemeMode,
                                modifier = Modifier.padding(start = 8.dp),
                            )
                            val onSettings = location.area == Area.Settings
                            IconTooltip("Settings") {
                                IconButton(
                                    onClick = { onOpenArea(Area.Settings) },
                                    modifier = Modifier.padding(start = 4.dp),
                                ) {
                                    Icon(
                                        imageVector = if (onSettings) Icons.Filled.Settings else Icons.Outlined.Settings,
                                        contentDescription = "Settings",
                                        tint = if (onSettings) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        AnimatedVisibility(location.area.sections.size > 1, enter = reveal(), exit = conceal()) {
                            SectionTabs(location, onSelectSection)
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) {
                content()
            }
        }
    }
}

@Preview(name = "AppShell Light", widthDp = 1280, heightDp = 840)
@Composable
private fun AppShellLightPreview() {
    AppShellPreview(dark = false, location = Location(Area.Controls, Section.Display))
}

@Preview(name = "AppShell Dark", widthDp = 1280, heightDp = 840)
@Composable
private fun AppShellDarkPreview() {
    AppShellPreview(dark = true, location = Location(Area.Device, Section.Overview))
}

@Composable
private fun AppShellPreview(dark: Boolean, location: Location) {
    PreviewSurface(dark) {
        AppShellContent(
            location = location,
            mcpStatus = PreviewFixtures.sampleMcpStatus,
            deviceBarState = PreviewFixtures.sampleDeviceBar,
            onOpenArea = {},
            onSelectSection = {},
            onDeviceBarIntent = {},
            themeMode = AppThemeMode.of(dark),
            onThemeMode = {},
        ) {
            Box(Modifier.padding(24.dp)) {
                SectionCard(title = "${location.area.label} · ${location.section.label}") {
                    val facts = DeviceFactsViewState.Connected(
                        DeviceFactsSnapshot(
                            serial = PreviewFixtures.pixelSerial,
                            facts = mapOf(
                                DeviceFactId.AndroidVersion to DeviceFactState.Available(DeviceFactValue.AndroidVersion("15", 35)),
                                DeviceFactId.Resolution to DeviceFactState.Available(DeviceFactValue.Resolution(1344, 2992)),
                            ),
                        ),
                    )
                    Text("Connected to ${PreviewFixtures.sampleEmulatorDevice.displayName} (${facts.snapshot.serial.value})")
                }
            }
        }
    }
}

/** Connected toggle buttons for an area's sections (M3E button group). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionTabs(location: Location, onSelect: (Section) -> Unit) {
    val sections = location.area.sections
    Row(
        Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        sections.forEachIndexed { index, section ->
            ToggleButton(
                checked = section == location.section,
                onCheckedChange = { onSelect(section) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    sections.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                modifier = Modifier.semantics { role = Role.Tab },
            ) { Text(section.label) }
        }
    }
}

@Composable
private fun Toasts(graph: AppGraph, snackbar: SnackbarHostState) {
    val feedback by graph.feedback.state.collectAsState()
    val head = feedback.toasts.firstOrNull()
    LaunchedEffect(head?.id) {
        head ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(message = head.text, actionLabel = head.action?.label, withDismissAction = true)
        if (result == SnackbarResult.ActionPerformed) graph.feedback.handle(FeedbackIntent.InvokeAction(head.id))
        graph.feedback.handle(FeedbackIntent.Dismiss(head.id))
    }
}
