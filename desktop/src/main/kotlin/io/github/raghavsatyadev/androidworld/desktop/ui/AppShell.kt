package io.github.raghavsatyadev.androidworld.desktop.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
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
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Area
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Location
import io.github.raghavsatyadev.androidworld.desktop.ui.nav.Section
import io.github.raghavsatyadev.androidworld.desktop.ui.onboarding.AndroidWorldOnboarding
import io.github.raghavsatyadev.androidworld.desktop.ui.pairing.WifiPairingDialogHost
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyCometPill
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyScaffold
import io.github.raghavsatyadev.appkit.energy.EnergySnackbarHost
import io.github.raghavsatyadev.appkit.energy.EnergyThemeToggleButton
import io.github.raghavsatyadev.appkit.energy.StageLight
import io.github.raghavsatyadev.appkit.theme.AppThemeMode

private fun areaHue(area: Area): EnergyHue =
  when (area) {
    Area.Screen,
    Area.Files,
    Area.PersonalData -> EnergyHue.Aqua
    Area.Emulators -> EnergyHue.Emerald
    Area.Logcat -> EnergyHue.Gold
    Area.Settings -> EnergyHue.Violet
    else -> EnergyHue.Cobalt
  }

@Composable
fun AppShell(graph: AppGraph, themeMode: AppThemeMode, onThemeMode: (AppThemeMode) -> Unit) {
  val location by graph.navigator.location.collectAsState()
  val mcpStatus by graph.mcp.status.collectAsState()
  val deviceBarState by graph.deviceBar.state.collectAsState()
  val snackbar = remember { SnackbarHostState() }
  var showOnboarding by remember { mutableStateOf(!graph.store.state.onboardingCompleted) }
  LaunchedEffect(location.area) {
    if (location.area == Area.Logcat) {
      graph.logcatSession.setScreenVisible(true)
    } else if (graph.isLogcatInitialized) {
      graph.logcatSession.setScreenVisible(false)
    }
  }
  Toasts(graph, snackbar)

  if (showOnboarding) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
      AndroidWorldOnboarding(
        graph = graph,
        themeMode = themeMode,
        onThemeMode = onThemeMode,
        onComplete = {
          graph.store.update { it.copy(onboardingCompleted = true) }
          graph.navigator.open(Area.Device, Section.Overview)
          showOnboarding = false
        },
      )
      EnergySnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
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
      AnimatedContent(location, transitionSpec = fadeThrough(), contentKey = { it.encode() }) { at
        ->
        Destinations(
          graph = graph,
          location = at,
          themeMode = themeMode,
          onThemeMode = onThemeMode,
          onReplayOnboarding = { showOnboarding = true },
        )
      }
    }
  }
  ConfirmDialogHost(graph.confirmations)
  WifiPairingDialogHost(graph)
}

/**
 * Stateless Borealis shell chrome: smoked-glass rail, StageLight backdrop, top bar with MCP status
 * & device picker, section chips, and content area.
 */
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
  val stageHue = areaHue(location.area)
  Row(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    AppRail(location = location, mcpRunning = mcpStatus.running, onOpenArea = onOpenArea)
    EnergyScaffold(
      modifier = Modifier.weight(1f).fillMaxSize(),
      snackbarHost = { EnergySnackbarHost(snackbar) },
      topBar = {
        Column {
          Row(
            Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            AnimatedContent(
              location.area,
              transitionSpec = fadeThrough(),
              modifier = Modifier.weight(1f),
            ) { area ->
              Text(
                area.label,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
              )
            }
            if (mcpStatus.running) {
              val mcpLabel =
                "MCP · ${mcpStatus.sessions.size} agent" +
                  if (mcpStatus.sessions.size == 1) "" else "s"
              if (mcpStatus.sessions.isNotEmpty()) {
                EnergyCometPill(
                  text = mcpLabel,
                  hue = EnergyHue.Emerald,
                  active = true,
                  modifier = Modifier.padding(end = 4.dp),
                )
              } else {
                EnergyBadge(hue = EnergyHue.Emerald, modifier = Modifier.padding(end = 4.dp)) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Icon(Icons.Outlined.Hub, "MCP on", modifier = Modifier.size(14.dp))
                    Text(mcpLabel)
                  }
                }
              }
            }
            DeviceBarContent(deviceBarState, onDeviceBarIntent)
            EnergyThemeToggleButton(
              mode = themeMode,
              onModeChange = onThemeMode,
              toLightLabel = "Switch to light theme",
              toDarkLabel = "Switch to dark theme",
            )
          }
          AnimatedVisibility(
            location.area.sections.size > 1,
            enter = reveal(),
            exit = conceal(),
          ) {
            SectionTabs(location, stageHue, onSelectSection)
          }
        }
      },
    ) { padding ->
      Box(Modifier.fillMaxSize()) {
        StageLight(hue = { stageHue }, gain = { 0.28f })
        Box(Modifier.padding(padding).fillMaxSize()) { content() }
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
          val facts =
            DeviceFactsViewState.Connected(
              DeviceFactsSnapshot(
                serial = PreviewFixtures.pixelSerial,
                facts =
                  mapOf(
                    DeviceFactId.AndroidVersion to
                      DeviceFactState.Available(DeviceFactValue.AndroidVersion("15", 35)),
                    DeviceFactId.Resolution to
                      DeviceFactState.Available(DeviceFactValue.Resolution(1344, 2992)),
                  ),
              )
            )
          Text(
            "Connected to ${PreviewFixtures.sampleEmulatorDevice.displayName} (${facts.snapshot.serial.value})"
          )
        }
      }
    }
  }
}

/** Borealis glass chips for an area's sections. */
@Composable
private fun SectionTabs(location: Location, hue: EnergyHue, onSelect: (Section) -> Unit) {
  val sections = location.area.sections
  Row(
    Modifier.horizontalScroll(rememberScrollState())
      .padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    sections.forEach { section ->
      EnergyChip(
        selected = section == location.section,
        onClick = { onSelect(section) },
        hue = hue,
        label = { Text(section.label) },
        modifier = Modifier.semantics { role = Role.Tab },
      )
    }
  }
}

@Composable
private fun Toasts(graph: AppGraph, snackbar: SnackbarHostState) {
  val feedback by graph.feedback.state.collectAsState()
  val head = feedback.toasts.firstOrNull()
  LaunchedEffect(head?.id) {
    head ?: return@LaunchedEffect
    val result =
      snackbar.showSnackbar(
        message = head.text,
        actionLabel = head.action?.label,
        withDismissAction = true,
      )
    if (result == SnackbarResult.ActionPerformed)
      graph.feedback.handle(FeedbackIntent.InvokeAction(head.id))
    graph.feedback.handle(FeedbackIntent.Dismiss(head.id))
  }
}
