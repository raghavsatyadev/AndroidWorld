package io.github.raghavsatyadev.androidworld.desktop.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.capture.CaptureIntent
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarIntent
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarPresentation
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpAccess
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClient
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClientConnection
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveredTool
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryOutcome
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolExecutablePath
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolSource
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolVersion
import io.github.raghavsatyadev.androidworld.core.domain.feedback.FeedbackSeverity
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.platform.copyTextSafely
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowLabels
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowScaffold
import io.github.raghavsatyadev.appkit.onboarding.rememberOnboardingFlowState
import io.github.raghavsatyadev.appkit.energy.EnergyThemeToggleButton
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Snapshot of live environment checks used inside the adaptive onboarding flow. */
data class OnboardingEnvironmentState(
  val adbOutcome: DiscoveryOutcome? = null,
  val adbScanning: Boolean = false,
  val scrcpyOutcome: DiscoveryOutcome? = null,
  val scrcpyScanning: Boolean = false,
  val deviceBar: DeviceBarViewState = DeviceBarViewState(),
  val mcpStatus: McpStatus = McpStatus(),
  val mcpSnippet: String? = null,
  val mcpSnippetCopied: Boolean = false,
  val mcpConnectedClient: McpClient? = null,
  val mcpConnectingClient: McpClient? = null,
  val captureVerified: Boolean = false,
)

@Composable
fun AndroidWorldOnboarding(
  graph: AppGraph,
  themeMode: AppThemeMode,
  onThemeMode: (AppThemeMode) -> Unit,
  onComplete: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val deviceBar by graph.deviceBar.state.collectAsState()
  val mcpStatus by graph.mcp.status.collectAsState()
  val captureState by graph.capture.state.collectAsState()

  var adbOutcome by remember { mutableStateOf<DiscoveryOutcome?>(null) }
  var adbScanning by remember { mutableStateOf(true) }
  var scrcpyOutcome by remember { mutableStateOf<DiscoveryOutcome?>(null) }
  var scrcpyScanning by remember { mutableStateOf(true) }
  var mcpSnippetCopied by remember { mutableStateOf(false) }
  var mcpConnectedClient by remember { mutableStateOf<McpClient?>(null) }
  var mcpConnectingClient by remember { mutableStateOf<McpClient?>(null) }
  var captureVerified by remember { mutableStateOf(false) }

  fun scanAdb(force: Boolean) {
    adbScanning = true
    scope.launch {
      adbOutcome =
        withContext(Dispatchers.IO) {
          runCatching { graph.toolLocator.locate(ToolId.Adb, forceRefresh = force) }.getOrNull()
        }
      adbScanning = false
    }
  }

  fun scanScrcpy(force: Boolean) {
    scrcpyScanning = true
    scope.launch {
      scrcpyOutcome =
        withContext(Dispatchers.IO) {
          runCatching { graph.toolLocator.locate(ToolId.Scrcpy, forceRefresh = force) }.getOrNull()
        }
      scrcpyScanning = false
    }
  }

  LaunchedEffect(Unit) {
    scanAdb(force = false)
    scanScrcpy(force = false)
    graph.deviceBar.handle(DeviceBarIntent.Refresh)
  }

  LaunchedEffect(captureState.lastCapture) {
    if (captureState.lastCapture != null) captureVerified = true
  }

  val env =
    OnboardingEnvironmentState(
      adbOutcome = adbOutcome,
      adbScanning = adbScanning,
      scrcpyOutcome = scrcpyOutcome,
      scrcpyScanning = scrcpyScanning,
      deviceBar = deviceBar,
      mcpStatus = mcpStatus,
      mcpSnippet = graph.mcp.configSnippet(),
      mcpSnippetCopied = mcpSnippetCopied,
      mcpConnectedClient = mcpConnectedClient,
      mcpConnectingClient = mcpConnectingClient,
      captureVerified = captureVerified,
    )

  AndroidWorldOnboardingContent(
    env = env,
    themeMode = themeMode,
    onThemeMode = onThemeMode,
    onVerifyAdb = { scanAdb(force = true) },
    onRescanDevices = { graph.deviceBar.handle(DeviceBarIntent.Refresh) },
    onSelectDevice = { serial -> graph.deviceBar.handle(DeviceBarIntent.SelectDevice(serial)) },
    onPairWifi = { graph.deviceBar.handle(DeviceBarIntent.RequestPairOverWifi) },
    onEnableMcp = {
      if (!mcpStatus.running) {
        graph.mcp.setAccess(McpAccess.FullControl)
        if (graph.mcp.status.value.running) {
          graph.toast("MCP server is on", FeedbackSeverity.Success)
        } else {
          graph.toast("Could not start MCP server (check port availability)", FeedbackSeverity.Error)
        }
      }
    },
    onCopyMcpSnippet = {
      val snippet = graph.mcp.configSnippet()
      if (snippet != null) {
        if (copyTextSafely(snippet) { graph.toast(it, FeedbackSeverity.Error) }) {
          mcpSnippetCopied = true
          graph.toast("MCP settings copied", FeedbackSeverity.Success)
        }
      } else {
        graph.toast("Turn on the MCP server first", FeedbackSeverity.Warning)
      }
    },
    onConnectMcpClient = { client ->
      mcpConnectingClient = client
      scope.launch {
        val result = withContext(Dispatchers.IO) { graph.mcp.connect(client) }
        mcpConnectingClient = null
        when (result) {
          is McpClientConnection.Connected -> {
            mcpConnectedClient = client
            graph.toast(
              "Connected ${client.displayName} as \"androidworld\"",
              FeedbackSeverity.Success,
            )
          }
          is McpClientConnection.NotFound -> graph.toast(result.hint, FeedbackSeverity.Warning)
          is McpClientConnection.Failed ->
            graph.toast("${client.displayName}: ${result.reason}", FeedbackSeverity.Error)
        }
      }
    },
    onVerifyScrcpy = { scanScrcpy(force = true) },
    onTestCapture = {
      if (deviceBar.bar is DeviceBarPresentation.Online) {
        graph.capture.handle(CaptureIntent.CaptureScreenshot)
      } else {
        graph.toast("Connect a device first", FeedbackSeverity.Warning)
      }
    },
    onComplete = onComplete,
  )
}

/** Stateless setup guide powered by AppKit [OnboardingFlowScaffold]. */
@Composable
fun AndroidWorldOnboardingContent(
  env: OnboardingEnvironmentState,
  themeMode: AppThemeMode,
  onThemeMode: (AppThemeMode) -> Unit,
  onVerifyAdb: () -> Unit,
  onRescanDevices: () -> Unit,
  onSelectDevice: (DeviceSerial) -> Unit,
  onPairWifi: () -> Unit,
  onEnableMcp: () -> Unit,
  onCopyMcpSnippet: () -> Unit,
  onConnectMcpClient: (McpClient) -> Unit,
  onVerifyScrcpy: () -> Unit,
  onTestCapture: () -> Unit,
  onComplete: () -> Unit,
) {
  val flowState =
    rememberOnboardingFlowState(onComplete = { onComplete() }) { _ ->
      buildAndroidWorldOnboardingSteps(
        env = env,
        onVerifyAdb = onVerifyAdb,
        onRescanDevices = onRescanDevices,
        onSelectDevice = onSelectDevice,
        onPairWifi = onPairWifi,
        onEnableMcp = onEnableMcp,
        onCopyMcpSnippet = onCopyMcpSnippet,
        onConnectMcpClient = onConnectMcpClient,
        onVerifyScrcpy = onVerifyScrcpy,
        onTestCapture = onTestCapture,
      )
    }

  OnboardingFlowScaffold(
    state = flowState,
    labels =
      OnboardingFlowLabels(
        back = "Back",
        next = "Continue",
        skip = "Skip",
        done = "Open AndroidWorld",
      ),
    onSkip = onComplete,
    topBarTrailing = {
      EnergyThemeToggleButton(
        mode = themeMode,
        onModeChange = onThemeMode,
        toLightLabel = "Switch to light theme",
        toDarkLabel = "Switch to dark theme",
      )
    },
  )
}

@Preview(name = "Onboarding Light", widthDp = 1200, heightDp = 800)
@Composable
private fun AndroidWorldOnboardingLightPreview() {
  AndroidWorldOnboardingPreview(dark = false)
}

@Preview(name = "Onboarding Dark", widthDp = 1200, heightDp = 800)
@Composable
private fun AndroidWorldOnboardingDarkPreview() {
  AndroidWorldOnboardingPreview(dark = true)
}

@Composable
private fun AndroidWorldOnboardingPreview(dark: Boolean) {
  PreviewSurface(dark = dark) {
    AndroidWorldOnboardingContent(
      env =
        OnboardingEnvironmentState(
          adbOutcome =
            DiscoveryOutcome.Found(
              DiscoveredTool(
                id = ToolId.Adb,
                source = ToolSource.AndroidSdk,
                path = ToolExecutablePath.of("C:\\Android\\Sdk\\platform-tools\\adb.exe"),
                version = ToolVersion.of("35.0.2"),
              )
            ),
          deviceBar = PreviewFixtures.sampleDeviceBar,
          mcpStatus = PreviewFixtures.sampleMcpStatus,
          mcpSnippet =
            "{\n  \"androidworld\": {\n    \"url\": \"http://127.0.0.1:49152/mcp\"\n  }\n}",
        ),
      themeMode = AppThemeMode.of(dark),
      onThemeMode = {},
      onVerifyAdb = {},
      onRescanDevices = {},
      onSelectDevice = {},
      onPairWifi = {},
      onEnableMcp = {},
      onCopyMcpSnippet = {},
      onConnectMcpClient = {},
      onVerifyScrcpy = {},
      onTestCapture = {},
      onComplete = {},
    )
  }
}
