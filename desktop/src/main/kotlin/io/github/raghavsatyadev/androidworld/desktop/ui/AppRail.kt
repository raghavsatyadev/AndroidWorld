package io.github.raghavsatyadev.androidworld.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Area
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Location
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.appkit.motion.animationsEnabled

private val CollapsedRailWidth = 84.dp
private val ExpandedRailWidth = 204.dp

/**
 * Focused desktop rail: shows the 4 primary workflow areas (`Home`, `Screen`, `Apps`, `Logcat`)
 * up front and tucks secondary power tools under a collapsible "More tools" toggle (which
 * auto-expands whenever a secondary area is active).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AppRail(location: Location, mcpRunning: Boolean, onOpenArea: (Area) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val railWidth by animateDpAsState(
        targetValue = if (expanded) ExpandedRailWidth else CollapsedRailWidth,
        animationSpec = if (animationsEnabled()) MaterialTheme.motionScheme.defaultSpatialSpec() else snap(),
        label = "railWidth",
    )

    val primaryAreas = remember { listOf(Area.Device, Area.Screen, Area.Apps, Area.Logcat) }
    val secondaryAreas = remember {
        listOf(Area.Files, Area.PersonalData, Area.Controls, Area.System, Area.Commands, Area.Emulators)
    }
    var showMoreTools by rememberSaveable { mutableStateOf(location.area in secondaryAreas) }
    LaunchedEffect(location.area) {
        if (location.area in secondaryAreas) showMoreTools = true
    }

    Surface(
        modifier = Modifier.fillMaxHeight().width(railWidth),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val needsCompactScroll = showMoreTools && maxHeight < 680.dp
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

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    primaryAreas.forEach { area ->
                        RailDestinationItem(
                            area = area,
                            selected = location.area == area,
                            expanded = expanded,
                            showBadge = false,
                            onClick = { onOpenArea(area) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                RailMoreToolsToggle(
                    expandedRail = expanded,
                    showMoreTools = showMoreTools,
                    onToggle = { showMoreTools = !showMoreTools },
                )

                AnimatedVisibility(showMoreTools, enter = reveal(), exit = conceal()) {
                    Column(
                        modifier = Modifier.padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        secondaryAreas.forEach { area ->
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
    val focused by interactionSource.collectIsFocusedAsState()
    val scheme = MaterialTheme.colorScheme
    val pillColor by animateColorAsState(
        targetValue = when {
            selected -> scheme.secondaryContainer
            focused -> scheme.onSurface.copy(alpha = 0.12f)
            hovered -> scheme.onSurface.copy(alpha = 0.08f)
            else -> Color.Transparent
        },
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "railItemBg",
    )
    val focusBorder = if (focused) Modifier.border(2.dp, scheme.primary, CircleShape) else Modifier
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
                .then(focusBorder)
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
                    .background(pillColor, CircleShape)
                    .then(focusBorder),
                contentAlignment = Alignment.Center,
            ) {
                iconSlot()
            }
            Spacer(Modifier.height(2.dp))
            Text(
                area.label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun RailMoreToolsToggle(expandedRail: Boolean, showMoreTools: Boolean, onToggle: () -> Unit) {
    val icon = if (showMoreTools) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore
    val label = if (showMoreTools) "Fewer tools" else "More tools"
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    if (expandedRail) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .desktopHover(CircleShape)
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp), tint = tint)
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .desktopHover(CircleShape)
                .clickable(onClick = onToggle),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp), tint = tint)
            Text(
                if (showMoreTools) "Less" else "More",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                color = tint,
                maxLines = 1,
            )
        }
    }
}
