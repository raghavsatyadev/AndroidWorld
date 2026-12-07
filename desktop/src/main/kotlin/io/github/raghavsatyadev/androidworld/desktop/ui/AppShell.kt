package io.github.raghavsatyadev.androidworld.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import io.github.raghavsatyadev.androidworld.desktop.ui.components.IconTooltip
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ThemeToggleButton
import io.github.raghavsatyadev.androidworld.desktop.ui.components.luminousEnergyBorder
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Area
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Location
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.RailGroup
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Section
import io.github.raghavsatyadev.androidworld.desktop.ui.pairing.WifiPairingDialogHost
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppShell(graph: AppGraph, darkTheme: Boolean?, onDarkTheme: (Boolean?) -> Unit) {
    val location by graph.navigator.location.collectAsState()
    val mcpStatus by graph.mcp.status.collectAsState()
    val deviceBarState by graph.deviceBar.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    Toasts(graph, snackbar)

    AppShellContent(
        location = location,
        mcpStatus = mcpStatus,
        deviceBarState = deviceBarState,
        onOpenArea = graph.navigator::open,
        onSelectSection = graph.navigator::select,
        onDeviceBarIntent = graph.deviceBar::handle,
        dark = darkTheme ?: isSystemInDarkTheme(),
        onToggleDark = { dark -> onDarkTheme(dark) },
        snackbar = snackbar,
    ) {
        AnimatedContent(location, transitionSpec = fadeThrough(), contentKey = { it.encode() }) { at ->
            Destinations(graph, at, darkTheme, onDarkTheme)
        }
    }
    ConfirmDialogHost(graph.confirmations)
    WifiPairingDialogHost(graph)
}

/** Stateless shell chrome: compact grouped rail, top header with MCP status & device bar, section tabs, and content area. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppShellContent(
    location: Location,
    mcpStatus: McpStatus,
    deviceBarState: DeviceBarViewState,
    onOpenArea: (Area) -> Unit,
    onSelectSection: (Section) -> Unit,
    onDeviceBarIntent: (DeviceBarIntent) -> Unit,
    dark: Boolean,
    onToggleDark: (Boolean) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable () -> Unit,
) {
    Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Rail(location = location, mcpRunning = mcpStatus.running, onOpenArea = onOpenArea)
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
                            ThemeToggleButton(dark, onToggleDark, Modifier.padding(start = 8.dp))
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
            dark = dark,
            onToggleDark = {},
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

private val CollapsedRailWidth = 78.dp
private val ExpandedRailWidth = 204.dp

/**
 * Grouped desktop rail tuned for `840.dp` windows (~620.dp total height for all 11 destinations,
 * zero vertical scroll at default window size, with fallback scroll only on tiny shrunk windows).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Rail(location: Location, mcpRunning: Boolean, onOpenArea: (Area) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val railWidth by animateDpAsState(
        targetValue = if (expanded) ExpandedRailWidth else CollapsedRailWidth,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "railWidth",
    )

    val mainGroups = remember {
        listOf(RailGroup.LiveDevice, RailGroup.Workspace, RailGroup.Engineering)
            .map { group -> Area.entries.filter { it.group == group } }
    }

    Surface(
        modifier = Modifier.fillMaxHeight().width(railWidth),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val needsCompactScroll = maxHeight < 660.dp
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .let { if (needsCompactScroll) it.verticalScroll(rememberScrollState()) else it }
                    .padding(horizontal = if (expanded) 8.dp else 4.dp, vertical = 10.dp),
                horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                val toggleLabel = if (expanded) "Collapse menu" else "Expand menu"
                IconTooltip(toggleLabel) {
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier
                            .padding(start = if (expanded) 6.dp else 0.dp, bottom = 6.dp)
                            .size(40.dp),
                    ) {
                        Icon(
                            if (expanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                            contentDescription = toggleLabel,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                mainGroups.forEachIndexed { groupIndex, items ->
                    if (groupIndex > 0) Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        items.forEach { area ->
                            RailDestinationItem(
                                area = area,
                                selected = location.area == area,
                                expanded = expanded,
                                showBadge = false,
                                onClick = { onOpenArea(area) },
                            )
                        }
                    }
                }

                if (!needsCompactScroll) {
                    Spacer(Modifier.weight(1f))
                } else {
                    Spacer(Modifier.height(12.dp))
                }

                RailDestinationItem(
                    area = Area.Settings,
                    selected = location.area == Area.Settings,
                    expanded = expanded,
                    showBadge = mcpRunning,
                    onClick = { onOpenArea(Area.Settings) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RailDestinationItem(
    area: Area,
    selected: Boolean,
    expanded: Boolean,
    showBadge: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val scheme = MaterialTheme.colorScheme
    val pillColor by animateColorAsState(
        targetValue = when {
            selected -> scheme.secondaryContainer
            hovered -> scheme.onSurface.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "railItemBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "railItemFg",
    )
    val icon = if (selected) area.selectedIcon else area.icon
    val iconSlot: @Composable () -> Unit = {
        if (showBadge) {
            BadgedBox(badge = { Badge(containerColor = scheme.primary) }) {
                Icon(icon, null, Modifier.size(20.dp), tint = contentColor)
            }
        } else {
            Icon(icon, null, Modifier.size(20.dp), tint = contentColor)
        }
    }

    if (expanded) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(CircleShape)
                .background(pillColor, CircleShape)
                .hoverable(interactionSource)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                .semantics {
                    role = Role.Tab
                    this.selected = selected
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            iconSlot()
            Text(
                area.label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .hoverable(interactionSource)
                .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
                .semantics {
                    role = Role.Tab
                    this.selected = selected
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(pillColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                iconSlot()
            }
            Spacer(Modifier.height(2.dp))
            Text(
                area.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 12.sp),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
