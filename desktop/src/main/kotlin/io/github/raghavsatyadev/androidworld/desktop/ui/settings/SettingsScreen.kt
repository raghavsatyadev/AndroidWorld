package io.github.raghavsatyadev.androidworld.desktop.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.adapters.jvm.discovery.JvmExecutableFileProbe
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
import io.github.raghavsatyadev.androidworld.core.domain.settings.DirectoryProbe
import io.github.raghavsatyadev.androidworld.core.domain.settings.SettingsFieldError
import io.github.raghavsatyadev.androidworld.core.domain.settings.SettingsState
import io.github.raghavsatyadev.androidworld.core.domain.settings.SettingsValidationResult
import io.github.raghavsatyadev.androidworld.core.domain.settings.validateSettings
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.mcp.McpStatus
import io.github.raghavsatyadev.androidworld.desktop.platform.copyTextSafely
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.ScrollbarBox
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.appkit.components.EcosystemApps
import io.github.raghavsatyadev.appkit.components.RelatedAppsSection
import io.github.raghavsatyadev.appkit.diagnostics.ui.DiagnosticsSettingsSection
import io.github.raghavsatyadev.appkit.theme.AppThemeMode
import io.github.raghavsatyadev.appkit.theme.ui.ExpressiveThemeSwitchRow
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** UI snapshot for the MCP card inside [SettingsScreenContent]. */
data class McpSettingsUiState(
  val status: McpStatus = McpStatus(),
  val token: String = "",
  val showToken: Boolean = false,
  val connectingClient: McpClient? = null,
)

/** UI snapshot for the Tools & capture card inside [SettingsScreenContent]. */
data class ToolsSettingsUiState(
  val adbPath: String = "",
  val scrcpyPath: String = "",
  val captureDir: String = "",
  val bufferKb: String = "",
  val activeBufferKb: Int = 1024,
  val adbOutcome: DiscoveryOutcome? = null,
  val scrcpyOutcome: DiscoveryOutcome? = null,
  val adbError: String? = null,
  val scrcpyError: String? = null,
  val captureDirError: String? = null,
  val bufferKbError: String? = null,
)

@Composable
fun SettingsScreen(
  graph: AppGraph,
  themeMode: AppThemeMode,
  onThemeMode: (AppThemeMode) -> Unit,
  onReplayOnboarding: () -> Unit = {},
) {
  val mcp = graph.mcp
  val mcpStatus by mcp.status.collectAsState()
  val scope = rememberCoroutineScope()
  var mcpConnectingClient by remember { mutableStateOf<McpClient?>(null) }
  var mcpToken by remember { mutableStateOf(mcp.token()) }
  var showMcpToken by remember { mutableStateOf(false) }
  // Ticks so "12s ago" and active/idle stay current between tool calls.
  val nowMillis by
    produceState(System.currentTimeMillis()) {
      while (true) {
        delay(2_000)
        value = System.currentTimeMillis()
      }
    }

  val initial = remember { graph.adapters.readSettingsNow() }
  var adb by remember { mutableStateOf(initial.adbPathOverride.orEmpty()) }
  var scrcpy by remember { mutableStateOf(initial.scrcpyPathOverride.orEmpty()) }
  var captureDir by remember { mutableStateOf(initial.captureDirectory.orEmpty()) }
  var bufferKb by remember { mutableStateOf(initial.logcatBufferSizeKb.toString()) }
  var activeBufferKb by remember { mutableStateOf(initial.logcatBufferSizeKb) }
  var adbError by remember { mutableStateOf<String?>(null) }
  var scrcpyError by remember { mutableStateOf<String?>(null) }
  var captureDirError by remember { mutableStateOf<String?>(null) }
  var bufferKbError by remember { mutableStateOf<String?>(null) }
  var refresh by remember { mutableStateOf(0) }
  var adbOutcome by remember { mutableStateOf<DiscoveryOutcome?>(null) }
  var scrcpyOutcome by remember { mutableStateOf<DiscoveryOutcome?>(null) }
  LaunchedEffect(refresh) {
    withContext(Dispatchers.IO) {
      adbOutcome =
        runCatching { graph.toolLocator.locate(ToolId.Adb, forceRefresh = refresh > 0) }.getOrNull()
      scrcpyOutcome =
        runCatching { graph.toolLocator.locate(ToolId.Scrcpy, forceRefresh = refresh > 0) }
          .getOrNull()
    }
  }

  var copyScreenshots by remember { mutableStateOf(graph.store.state.copyScreenshotsToClipboard) }
  val guide = rememberInstallGuideState()
  InstallGuideHost(graph, guide)

  SettingsScreenContent(
    mcpState = McpSettingsUiState(mcpStatus, mcpToken, showMcpToken, mcpConnectingClient),
    toolsState =
      ToolsSettingsUiState(
        adbPath = adb,
        scrcpyPath = scrcpy,
        captureDir = captureDir,
        bufferKb = bufferKb,
        activeBufferKb = activeBufferKb,
        adbOutcome = adbOutcome,
        scrcpyOutcome = scrcpyOutcome,
        adbError = adbError,
        scrcpyError = scrcpyError,
        captureDirError = captureDirError,
        bufferKbError = bufferKbError,
      ),
    copyScreenshots = copyScreenshots,
    themeMode = themeMode,
    onMcpAccessChange = mcp::setAccess,
    onToggleShowMcpToken = { showMcpToken = !showMcpToken },
    onCopyMcpUrl = {
      if (copyTextSafely(mcpStatus.url.orEmpty()) { graph.toast(it, FeedbackSeverity.Error) }) {
        graph.toast("URL copied")
      }
    },
    onCopyMcpToken = {
      if (copyTextSafely(mcpToken) { graph.toast(it, FeedbackSeverity.Error) }) {
        graph.toast("Token copied")
      }
    },
    onRegenerateMcpToken = {
      mcpToken = mcp.regenerateToken()
      graph.toast("New token; connected agents must reconnect")
    },
    onConnectMcpClient = { client ->
      mcpConnectingClient = client
      scope.launch {
        val result = withContext(Dispatchers.IO) { mcp.connect(client) }
        mcpConnectingClient = null
        when (result) {
          is McpClientConnection.Connected ->
            graph.toast(
              "Connected ${result.client.displayName} as \"androidworld\"",
              FeedbackSeverity.Success,
            )
          is McpClientConnection.NotFound -> graph.toast(result.hint, FeedbackSeverity.Warning)
          is McpClientConnection.Failed ->
            graph.toast("${result.client.displayName}: ${result.reason}", FeedbackSeverity.Error)
        }
      }
    },
    onCopyMcpJson = {
      val snippet = mcp.configSnippet()
      if (snippet != null && copyTextSafely(snippet) { graph.toast(it, FeedbackSeverity.Error) }) {
        graph.toast("MCP JSON snippet copied")
      }
    },
    nowMillis = maxOf(nowMillis, mcpStatus.sessions.maxOfOrNull { it.lastActiveMillis } ?: 0),
    onDisconnectMcpSession = { id ->
      mcp.disconnect(id)
      graph.toast("Agent disconnected; it starts a new session on its next call")
    },
    onAdbChange = {
      adb = it
      adbError = null
    },
    onScrcpyChange = {
      scrcpy = it
      scrcpyError = null
    },
    onCaptureDirChange = {
      captureDir = it
      captureDirError = null
    },
    onBufferKbChange = {
      bufferKb = it.filter(Char::isDigit)
      bufferKbError = null
    },
    onHelpTool = { guide.open = it },
    onSaveTools = {
      scope.launch {
        val current = graph.adapters.readSettingsNow()
        val parsedKb = bufferKb.trim().toIntOrNull()
        val candidate =
          current.copy(
            adbPathOverride = adb.trim().ifEmpty { null },
            scrcpyPathOverride = scrcpy.trim().ifEmpty { null },
            captureDirectory = captureDir.trim().ifEmpty { null },
            logcatBufferSizeKb = parsedKb ?: -1,
          )
        val validation =
          withContext(Dispatchers.IO) {
            validateSettings(
              candidate = candidate,
              executableProbe = JvmExecutableFileProbe(),
              directoryProbe =
                object : DirectoryProbe {
                  override suspend fun isValidDirectory(path: String): Boolean = File(path).isDirectory
                },
            )
          }
        when (validation) {
          is SettingsValidationResult.Invalid -> {
            val errs = validation.errors
            adbError =
              if (SettingsFieldError.AdbPathNotExecutable in errs)
                "Not an existing executable file"
              else null
            scrcpyError =
              if (SettingsFieldError.ScrcpyPathNotExecutable in errs)
                "Not an existing executable file"
              else null
            captureDirError =
              if (SettingsFieldError.CaptureDirectoryInvalid in errs)
                "Folder does not exist"
              else null
            bufferKbError =
              if (SettingsFieldError.LogcatBufferSizeOutOfRange in errs)
                "Enter a value between ${SettingsState.MIN_LOGCAT_BUFFER_SIZE_KB} and ${SettingsState.MAX_LOGCAT_BUFFER_SIZE_KB} KB"
              else null
          }
          is SettingsValidationResult.Valid -> {
            adbError = null
            scrcpyError = null
            captureDirError = null
            bufferKbError = null
            val saveResult = withContext(Dispatchers.IO) { graph.saveSettings { validation.state } }
            saveResult.fold(
              onSuccess = {
                activeBufferKb = validation.state.logcatBufferSizeKb
                bufferKb = validation.state.logcatBufferSizeKb.toString()
                graph.toast("Settings saved")
                refresh++
              },
              onFailure = { failure ->
                graph.toast(
                  "Could not save settings: ${failure.message ?: "disk write failed"}",
                  FeedbackSeverity.Error,
                )
              },
            )
          }
        }
      }
    },
    onCopyScreenshotsChange = { value ->
      copyScreenshots = value
      graph.store.update { it.copy(copyScreenshotsToClipboard = value) }
    },
    onThemeMode = onThemeMode,
    onReplayOnboarding = onReplayOnboarding,
  )
}

/** Stateless Settings screen showing MCP server, tool paths, appearance, and about cards. */
@Composable
fun SettingsScreenContent(
  mcpState: McpSettingsUiState,
  toolsState: ToolsSettingsUiState,
  copyScreenshots: Boolean,
  themeMode: AppThemeMode,
  onMcpAccessChange: (McpAccess) -> Unit,
  onToggleShowMcpToken: () -> Unit,
  onCopyMcpUrl: () -> Unit,
  onCopyMcpToken: () -> Unit,
  onRegenerateMcpToken: () -> Unit,
  onConnectMcpClient: (McpClient) -> Unit,
  onCopyMcpJson: () -> Unit,
  onAdbChange: (String) -> Unit,
  onScrcpyChange: (String) -> Unit,
  onCaptureDirChange: (String) -> Unit,
  onBufferKbChange: (String) -> Unit,
  onHelpTool: (ToolId) -> Unit,
  onSaveTools: () -> Unit,
  onCopyScreenshotsChange: (Boolean) -> Unit,
  onThemeMode: (AppThemeMode) -> Unit,
  onReplayOnboarding: () -> Unit = {},
  nowMillis: Long = System.currentTimeMillis(),
  onDisconnectMcpSession: (String) -> Unit = {},
) {
  val scrollState = rememberScrollState()
  ScrollbarBox(scrollState, Modifier.fillMaxSize()) { contentModifier ->
    Box(
      contentModifier
        .verticalScroll(scrollState)
        .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
      Column(
        Modifier.widthIn(max = 960.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        McpSettingsCardContent(
          status = mcpState.status,
          token = mcpState.token,
          showToken = mcpState.showToken,
          connectingClient = mcpState.connectingClient,
          onAccessChange = onMcpAccessChange,
          onToggleShowToken = onToggleShowMcpToken,
          onCopyUrl = onCopyMcpUrl,
          onCopyToken = onCopyMcpToken,
          onRegenerateToken = onRegenerateMcpToken,
          onConnectClient = onConnectMcpClient,
          onCopyJson = onCopyMcpJson,
          nowMillis = nowMillis,
          onDisconnect = onDisconnectMcpSession,
        )
        ToolsCardContent(
          state = toolsState,
          onAdbChange = onAdbChange,
          onScrcpyChange = onScrcpyChange,
          onCaptureDirChange = onCaptureDirChange,
          onBufferKbChange = onBufferKbChange,
          onHelpTool = onHelpTool,
          onSave = onSaveTools,
        )
        AppearanceCardContent(
          copyScreenshots = copyScreenshots,
          themeMode = themeMode,
          onCopyScreenshotsChange = onCopyScreenshotsChange,
          onThemeMode = onThemeMode,
        )
        SetupGuideCardContent(onReplayOnboarding = onReplayOnboarding)
        SupportDiagnosticsCardContent()
        AboutCard()
        RelatedAppsSection(
          apps = listOf(EcosystemApps.WardenPlus, EcosystemApps.ReleaseDeck),
          onOpenApp = { openInBrowser(it.url) },
        )
      }
    }
  }
}

@Preview(name = "Settings Light", widthDp = 1040, heightDp = 1120)
@Composable
private fun SettingsScreenLightPreview() {
  SettingsScreenPreview(dark = false)
}

@Preview(name = "Settings Dark", widthDp = 1040, heightDp = 1120)
@Composable
private fun SettingsScreenDarkPreview() {
  SettingsScreenPreview(dark = true)
}

@Composable
private fun SettingsScreenPreview(dark: Boolean) {
  PreviewSurface(dark = dark) {
    SettingsScreenContent(
      mcpState =
        McpSettingsUiState(
          status = PreviewFixtures.sampleMcpStatus,
          token = "preview-placeholder-token",
          showToken = false,
          connectingClient = null,
        ),
      toolsState =
        ToolsSettingsUiState(
          adbPath = "",
          scrcpyPath = "",
          captureDir = "C:\\Users\\dev\\Pictures\\AndroidWorld",
          bufferKb = "1024",
          adbOutcome =
            DiscoveryOutcome.Found(
              DiscoveredTool(
                id = ToolId.Adb,
                source = ToolSource.AndroidSdk,
                path = ToolExecutablePath.of("C:\\Android\\Sdk\\platform-tools\\adb.exe"),
                version = ToolVersion.of("35.0.2"),
              )
            ),
          scrcpyOutcome =
            DiscoveryOutcome.Found(
              DiscoveredTool(
                id = ToolId.Scrcpy,
                source = ToolSource.PathFallback,
                path = ToolExecutablePath.of("C:\\Tools\\scrcpy\\scrcpy.exe"),
                version = ToolVersion.of("3.1"),
              )
            ),
        ),
      copyScreenshots = true,
      themeMode = AppThemeMode.of(dark),
      onMcpAccessChange = {},
      onToggleShowMcpToken = {},
      onCopyMcpUrl = {},
      onCopyMcpToken = {},
      onRegenerateMcpToken = {},
      onConnectMcpClient = {},
      onCopyMcpJson = {},
      onAdbChange = {},
      onScrcpyChange = {},
      onCaptureDirChange = {},
      onBufferKbChange = {},
      onHelpTool = {},
      onSaveTools = {},
      onCopyScreenshotsChange = {},
      onThemeMode = {},
    )
  }
}
