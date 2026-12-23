package io.github.raghavsatyadev.androidworld.desktop.ui.onboarding

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Wifi
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarPresentation
import io.github.raghavsatyadev.androidworld.core.application.devicebar.DeviceBarViewState
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpClient
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryOutcome
import io.github.raghavsatyadev.androidworld.core.domain.text.countLabel
import io.github.raghavsatyadev.androidworld.desktop.mirror.findScrcpyServer
import io.github.raghavsatyadev.appkit.onboarding.OnboardingFeature
import io.github.raghavsatyadev.appkit.onboarding.OnboardingMedia
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupItem
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSetupStatus
import io.github.raghavsatyadev.appkit.onboarding.OnboardingStep
import io.github.raghavsatyadev.appkit.onboarding.OnboardingSummaryHighlight

private val OnboardingEnvironmentState.adbFound
  get() = adbOutcome as? DiscoveryOutcome.Found

private val OnboardingEnvironmentState.scrcpyFound
  get() = scrcpyOutcome as? DiscoveryOutcome.Found

private val OnboardingEnvironmentState.onlineDevice
  get() = (deviceBar.bar as? DeviceBarPresentation.Online)?.device

/** The setup guide: what is included, then one optional step per tool, the same for everyone. */
internal fun buildAndroidWorldOnboardingSteps(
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
): List<OnboardingStep> =
  listOf(
    featuresStep(),
    deviceStep(env, onVerifyAdb, onRescanDevices, onSelectDevice, onPairWifi),
    agentStep(env, onEnableMcp, onCopyMcpSnippet, onConnectMcpClient),
    mirrorStep(env, onVerifyScrcpy, onTestCapture),
    readyStep(env),
  )

private fun featuresStep() =
  OnboardingStep.WalkthroughStep(
    id = "features",
    eyebrow = "Welcome",
    title = "Your Android devices, from your desk",
    subtitle = "All of this is included. The next pages set up what it needs.",
    features =
      listOf(
        OnboardingFeature(
          "Mirror and capture",
          "See the screen live, take screenshots and inspect the layout tree.",
          Icons.Outlined.ScreenShare,
        ),
        OnboardingFeature(
          "Logs and app controls",
          "Filter logcat by app, restart or stop apps, and open deep links.",
          Icons.AutoMirrored.Outlined.Notes,
        ),
        OnboardingFeature(
          "Coding agents",
          "Claude Code, Codex, Antigravity or Cursor can read the screen and use the device.",
          Icons.Outlined.Hub,
        ),
        OnboardingFeature(
          "Shell, databases and preferences",
          "Run commands and look inside debug builds without leaving the window.",
          Icons.Outlined.Terminal,
        ),
      ),
  )

private fun deviceStep(
  env: OnboardingEnvironmentState,
  onVerifyAdb: () -> Unit,
  onRescanDevices: () -> Unit,
  onSelectDevice: (DeviceSerial) -> Unit,
  onPairWifi: () -> Unit,
): OnboardingStep.SetupStep {
  val adb = env.adbFound
  return OnboardingStep.SetupStep(
    id = "adb_device_setup",
    eyebrow = "Device",
    title = "Connect a device",
    subtitle =
      "On the phone, turn on USB debugging in Developer options and connect the cable. A running " +
        "emulator works too.",
    items =
      listOf(
        OnboardingSetupItem(
          id = "adb_binary",
          title = "Android platform tools (adb)",
          subtitle =
            adb?.let { "Version ${it.tool.version}, ${it.tool.path.value}" }
              ?: "AndroidWorld uses adb to talk to the device.",
          actionLabel = "Check again",
          status =
            when {
              env.adbScanning -> OnboardingSetupStatus.InProgress
              adb != null -> OnboardingSetupStatus.Completed
              else ->
                OnboardingSetupStatus.NeedsAttention(
                  "adb was not found. Install Android platform tools, then check again."
                )
            },
          helperHint = if (adb == null) "You can also set the path in Settings." else null,
          icon = Icons.Outlined.Terminal,
          onAction = onVerifyAdb,
        ),
        OnboardingSetupItem(
          id = "android_device",
          title = "Device",
          subtitle = deviceSubtitle(env.deviceBar),
          actionLabel = "Look again",
          status = deviceSetupStatus(env.deviceBar),
          icon = Icons.Outlined.PhoneAndroid,
          onAction = onRescanDevices,
        ),
        OnboardingSetupItem(
          id = "wifi_pair",
          title = "No cable? Pair over Wi-Fi",
          subtitle =
            "Android 11 and newer, with Wireless debugging on. Use the QR or pairing code.",
          actionLabel = "Pair over Wi-Fi",
          status = OnboardingSetupStatus.Pending,
          icon = Icons.Outlined.Wifi,
          onAction = onPairWifi,
        ),
      ),
    // With several devices connected, the side panel is where the user picks one.
    media =
      if (env.deviceBar.picker.items.size > 1) {
        OnboardingMedia.Interactive { mod ->
          OnboardingDeviceSelectorStage(
            deviceBar = env.deviceBar,
            onSelectDevice = onSelectDevice,
            modifier = mod,
          )
        }
      } else {
        null
      },
  )
}

private fun agentStep(
  env: OnboardingEnvironmentState,
  onEnableMcp: () -> Unit,
  onCopyMcpSnippet: () -> Unit,
  onConnectMcpClient: (McpClient) -> Unit,
): OnboardingStep.SetupStep {
  val mcp = env.mcpStatus
  return OnboardingStep.SetupStep(
    id = "mcp_setup",
    eyebrow = "Coding agents",
    title = "Let a coding agent use the device",
    subtitle =
      "Skip this if you don't use one. The MCP server runs only on this computer and needs a token.",
    items =
      listOfNotNull(
        OnboardingSetupItem(
          id = "mcp_server",
          title = "MCP server",
          subtitle =
            if (mcp.running) {
              "Running at ${mcp.url} with ${countLabel(mcp.toolCount, "tool")}."
            } else {
              "Gives agents full control of the device. You can limit it to read-only or turn it off later."
            },
          actionLabel = "Turn on",
          status =
            when {
              mcp.error != null -> OnboardingSetupStatus.NeedsAttention(mcp.error)
              mcp.running -> OnboardingSetupStatus.Completed
              else -> OnboardingSetupStatus.Pending
            },
          icon = Icons.Outlined.Hub,
          onAction = onEnableMcp,
        ),
        // Nothing to connect to until the server runs.
        OnboardingSetupItem(
            id = "mcp_snippet",
            title = "Your agent",
            subtitle =
              when {
                env.mcpConnectedClient != null ->
                  "${env.mcpConnectedClient.displayName} is connected as \"androidworld\"."
                else -> "Choose your agent in the panel, or copy the settings for another one."
              },
            actionLabel = if (env.mcpSnippetCopied) "Copied" else "Copy settings",
            status =
              if (env.mcpConnectedClient != null) {
                OnboardingSetupStatus.Completed
              } else {
                OnboardingSetupStatus.Pending
              },
            icon = Icons.Outlined.ContentCopy,
            onAction = onCopyMcpSnippet,
          )
          .takeIf { mcp.running },
      ),
    media =
      if (mcp.running) {
        OnboardingMedia.Interactive { mod ->
          McpOnboardingInteractiveStage(
            mcpStatus = mcp,
            snippet = env.mcpSnippet,
            connectingClient = env.mcpConnectingClient,
            onConnectClient = onConnectMcpClient,
            modifier = mod,
          )
        }
      } else {
        null
      },
  )
}

private fun mirrorStep(
  env: OnboardingEnvironmentState,
  onVerifyScrcpy: () -> Unit,
  onTestCapture: () -> Unit,
): OnboardingStep.SetupStep {
  val scrcpy = env.scrcpyFound
  val scrcpyServerFound = scrcpy?.let { findScrcpyServer(it.tool.path.value) != null } == true
  val device = env.onlineDevice
  return OnboardingStep.SetupStep(
    id = "mirror_setup",
    eyebrow = "Screen",
    title = "Check the screen tools",
    subtitle = "Live mirroring needs scrcpy. Screenshots and the layout tree work without it.",
    items =
      listOfNotNull(
        OnboardingSetupItem(
          id = "scrcpy_binary",
          title = "scrcpy",
          subtitle =
            when {
              scrcpy != null && scrcpyServerFound ->
                "Version ${scrcpy.tool.version}, ${scrcpy.tool.path.value}"
              scrcpy != null ->
                "Found ${scrcpy.tool.path.value}, but scrcpy-server is missing. Set SCRCPY_SERVER_PATH or reinstall scrcpy 3+."
              else -> "Not found. Install it to mirror the screen, then check again."
            },
          actionLabel = "Check again",
          status =
            when {
              env.scrcpyScanning -> OnboardingSetupStatus.InProgress
              scrcpy != null && scrcpyServerFound -> OnboardingSetupStatus.Completed
              scrcpy != null -> OnboardingSetupStatus.NeedsAttention("scrcpy-server missing")
              else -> OnboardingSetupStatus.Pending
            },
          icon = Icons.Outlined.ScreenShare,
          onAction = onVerifyScrcpy,
        ),
        OnboardingSetupItem(
            id = "capture_check",
            title = "Screenshot",
            subtitle =
              when {
                env.captureVerified -> "It works. The screenshot is in Capture."
                else -> "Take one from ${device?.displayName} to see that it works."
              },
            actionLabel = "Take a screenshot",
            status =
              if (env.captureVerified) {
                OnboardingSetupStatus.Completed
              } else {
                OnboardingSetupStatus.Pending
              },
            icon = Icons.Outlined.PhotoCamera,
            onAction = onTestCapture,
          )
          .takeIf { env.captureVerified || device != null },
      ),
  )
}

private fun readyStep(env: OnboardingEnvironmentState): OnboardingStep.ReadyStep {
  val device = env.onlineDevice
  val notChosen = env.deviceBar.bar is DeviceBarPresentation.SelectDevice
  return OnboardingStep.ReadyStep(
    id = "ready",
    eyebrow = "Summary",
    title =
      when {
        device != null -> "AndroidWorld is ready"
        notChosen -> "Choose a device when you need it"
        else -> "Connect a device when you need it"
      },
    subtitle = "You can run this guide again from Settings.",
    summaryItems =
      listOf(
        OnboardingSummaryHighlight(
          label = "adb",
          value = env.adbFound?.let { "Version ${it.tool.version}" } ?: "Not found",
          icon = Icons.Outlined.Terminal,
        ),
        OnboardingSummaryHighlight(
          label = "Device",
          value = device?.displayName ?: if (notChosen) "None chosen" else "Not connected",
          icon = Icons.Outlined.PhoneAndroid,
        ),
        OnboardingSummaryHighlight(
          label = "MCP server",
          value = if (env.mcpStatus.running) "On, ${countLabel(env.mcpStatus.toolCount, "tool")}" else "Off",
          icon = Icons.Outlined.Hub,
        ),
        OnboardingSummaryHighlight(
          label = "scrcpy",
          value = env.scrcpyFound?.let { "Version ${it.tool.version}" } ?: "Not found",
          icon = Icons.Outlined.ScreenShare,
        ),
      ),
    primaryActionLabel = "Open AndroidWorld",
  )
}

private fun deviceSubtitle(bar: DeviceBarViewState): String =
  when (val p = bar.bar) {
    DeviceBarPresentation.Loading -> "Looking for USB, Wi-Fi and emulator devices."
    DeviceBarPresentation.NoDevice -> "Nothing connected yet."
    is DeviceBarPresentation.SelectDevice ->
      "${countLabel(p.deviceCount, "device")} found. Choose one in the panel."
    is DeviceBarPresentation.Online -> "${p.device.displayName} (${p.device.serial.value})"
    is DeviceBarPresentation.Unauthorized -> p.device.displayName
    is DeviceBarPresentation.Offline -> p.device.displayName
    is DeviceBarPresentation.Error -> "adb reported a problem."
  }

private fun deviceSetupStatus(bar: DeviceBarViewState): OnboardingSetupStatus =
  when (val p = bar.bar) {
    DeviceBarPresentation.Loading -> OnboardingSetupStatus.InProgress
    is DeviceBarPresentation.Online -> OnboardingSetupStatus.Completed
    DeviceBarPresentation.NoDevice -> OnboardingSetupStatus.Pending
    is DeviceBarPresentation.SelectDevice -> OnboardingSetupStatus.Pending
    is DeviceBarPresentation.Unauthorized ->
      OnboardingSetupStatus.NeedsAttention(
        "Unlock the phone and tap Allow on the debugging prompt."
      )
    is DeviceBarPresentation.Offline ->
      OnboardingSetupStatus.NeedsAttention("The device is offline. Reconnect it.")
    is DeviceBarPresentation.Error -> OnboardingSetupStatus.NeedsAttention(p.message)
  }
