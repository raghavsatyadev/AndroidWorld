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
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveredTool
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryOutcome
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolExecutablePath
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolSource
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolVersion
import io.github.raghavsatyadev.androidworld.core.domain.feedback.FeedbackSeverity
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.appkit.onboarding.OnboardingAnswers
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowLabels
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFlowScaffold
import io.github.raghavsatyadev.appkit.onboarding.rememberOnboardingFlowState
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeToggleButton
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
    val logcatBufferKb: Int = 1024,
)

@Composable
fun AndroidWorldOnboarding(
    graph: AppGraph,
    themeMode: AppThemeMode,
    onThemeMode: (AppThemeMode) -> Unit,
    initialWorkflow: AndroidWorldWorkflow,
    onComplete: (AndroidWorldWorkflow) -> Unit,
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
            adbOutcome = withContext(Dispatchers.IO) {
                runCatching { graph.toolLocator.locate(ToolId.Adb, forceRefresh = force) }.getOrNull()
            }
            adbScanning = false
        }
    }

    fun scanScrcpy(force: Boolean) {
        scrcpyScanning = true
        scope.launch {
            scrcpyOutcome = withContext(Dispatchers.IO) {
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

    val env = OnboardingEnvironmentState(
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
        logcatBufferKb = graph.store.state.logcatBufferSizeKb,
    )

    AndroidWorldOnboardingContent(
        env = env,
        initialWorkflow = initialWorkflow,
        themeMode = themeMode,
        onThemeMode = onThemeMode,
        onVerifyAdb = { scanAdb(force = true) },
        onRescanDevices = {
            val firstOnline = deviceBar.picker.items.firstOrNull()
            if (deviceBar.bar is DeviceBarPresentation.SelectDevice && firstOnline != null) {
                graph.deviceBar.handle(DeviceBarIntent.SelectDevice(firstOnline.serial))
            } else {
                graph.deviceBar.handle(DeviceBarIntent.Refresh)
            }
        },
        onPairWifi = { graph.deviceBar.handle(DeviceBarIntent.RequestPairOverWifi) },
        onEnableMcp = {
            val next = if (mcpStatus.running) McpAccess.Off else McpAccess.FullControl
            graph.mcp.setAccess(next)
            if (next != McpAccess.Off) graph.toast("MCP server enabled", FeedbackSeverity.Success)
        },
        onCopyMcpSnippet = {
            val snippet = graph.mcp.configSnippet()
            if (snippet != null) {
                Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(snippet), null)
                mcpSnippetCopied = true
                graph.toast("MCP JSON snippet copied", FeedbackSeverity.Success)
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
                        graph.toast("Connected ${client.displayName} as \"androidworld\"", FeedbackSeverity.Success)
                    }
                    is McpClientConnection.NotFound -> graph.toast(result.hint, FeedbackSeverity.Warning)
                    is McpClientConnection.Failed -> graph.toast("${client.displayName}: ${result.reason}", FeedbackSeverity.Error)
                }
            }
        },
        onVerifyScrcpy = { scanScrcpy(force = true) },
        onTestCapture = {
            if (deviceBar.bar is DeviceBarPresentation.Online) {
                graph.capture.handle(CaptureIntent.CaptureScreenshot)
                captureVerified = true
            } else {
                graph.toast("Connect an online device to test capture", FeedbackSeverity.Warning)
            }
        },
        onComplete = onComplete,
    )
}

/** Stateless adaptive branching onboarding flow powered by AppKit [OnboardingFlowScaffold]. */
@Composable
fun AndroidWorldOnboardingContent(
    env: OnboardingEnvironmentState,
    initialWorkflow: AndroidWorldWorkflow,
    themeMode: AppThemeMode,
    onThemeMode: (AppThemeMode) -> Unit,
    onVerifyAdb: () -> Unit,
    onRescanDevices: () -> Unit,
    onPairWifi: () -> Unit,
    onEnableMcp: () -> Unit,
    onCopyMcpSnippet: () -> Unit,
    onConnectMcpClient: (McpClient) -> Unit,
    onVerifyScrcpy: () -> Unit,
    onTestCapture: () -> Unit,
    onComplete: (AndroidWorldWorkflow) -> Unit,
) {
    val initialAnswers = remember(initialWorkflow) {
        OnboardingAnswers().withOption(AndroidWorldWorkflow.WORKFLOW_STEP_ID, initialWorkflow.storageKey)
    }

    val flowState = rememberOnboardingFlowState(
        initialAnswers = initialAnswers,
        onComplete = { answers ->
            onComplete(AndroidWorldWorkflow.fromStorage(answers.selectedOption(AndroidWorldWorkflow.WORKFLOW_STEP_ID)))
        },
    ) { answers ->
        buildAndroidWorldOnboardingSteps(
            answers = answers,
            env = env,
            onVerifyAdb = onVerifyAdb,
            onRescanDevices = onRescanDevices,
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
        labels = OnboardingFlowLabels(
            back = "Back",
            next = "Continue",
            skip = "Skip",
            done = "Open workspace",
        ),
        onSkip = {
            val chosen = AndroidWorldWorkflow.fromStorage(
                flowState.answers.selectedOption(AndroidWorldWorkflow.WORKFLOW_STEP_ID),
            )
            onComplete(chosen)
        },
        topBarTrailing = {
            ExpressiveThemeToggleButton(themeMode = themeMode, onThemeMode = onThemeMode)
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
            env = OnboardingEnvironmentState(
                adbOutcome = DiscoveryOutcome.Found(
                    DiscoveredTool(
                        id = ToolId.Adb,
                        source = ToolSource.AndroidSdk,
                        path = ToolExecutablePath.of("C:\\Android\\Sdk\\platform-tools\\adb.exe"),
                        version = ToolVersion.of("35.0.2"),
                    ),
                ),
                deviceBar = PreviewFixtures.sampleDeviceBar,
                mcpStatus = PreviewFixtures.sampleMcpStatus,
                mcpSnippet = "{\n  \"androidworld\": {\n    \"url\": \"http://127.0.0.1:49152/mcp\"\n  }\n}",
            ),
            initialWorkflow = AndroidWorldWorkflow.AiAgentMcp,
            themeMode = AppThemeMode.of(dark),
            onThemeMode = {},
            onVerifyAdb = {},
            onRescanDevices = {},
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
