package io.github.raghavsatyadev.androidworld.core.application.mcp.tools

import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutCapture
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpArgumentException
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpContent
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpTool
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpToolResult
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalDouble
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalString
import io.github.raghavsatyadev.androidworld.core.application.mcp.requireString
import io.github.raghavsatyadev.androidworld.core.application.wifi.WifiPairingOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbShellCommand
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.adb.ShellToken
import io.github.raghavsatyadev.androidworld.core.domain.capture.PngSize
import io.github.raghavsatyadev.androidworld.core.domain.display.toggles.ScreenRotationCommand
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.FoldPosture
import io.github.raghavsatyadev.androidworld.core.domain.input.InputCommands
import io.github.raghavsatyadev.androidworld.core.domain.input.SystemKey
import io.github.raghavsatyadev.androidworld.core.domain.mirroring.MirroringSessionState
import io.github.raghavsatyadev.androidworld.core.domain.mirroring.MirroringStartOutcome
import io.github.raghavsatyadev.androidworld.core.domain.network.NetworkThrottle
import io.github.raghavsatyadev.androidworld.core.domain.network.NetworkThrottleCommand
import io.github.raghavsatyadev.androidworld.core.domain.network.NetworkThrottleRead
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyCommands
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyEndpoint
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyHost
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyHostResult
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyPort
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyPortResult
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyReadState
import io.github.raghavsatyadev.androidworld.core.domain.network.parseProxyReadback
import io.github.raghavsatyadev.androidworld.core.domain.recording.RecordingSessionError
import io.github.raghavsatyadev.androidworld.core.domain.recording.RecordingSessionState
import io.github.raghavsatyadev.androidworld.core.domain.recording.RecordingStartOutcome
import io.github.raghavsatyadev.androidworld.core.domain.wifi.PairingCode
import io.github.raghavsatyadev.androidworld.core.domain.wifi.PairingCodeResult
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiEndpoint
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiEndpointResult
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiPairingCommands
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiPairingStageResult
import io.github.raghavsatyadev.androidworld.core.domain.wifi.parseConnectStageResult
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import io.github.raghavsatyadev.androidworld.core.domain.display.toggles.ScreenRotation as SettingRotation
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.ScreenRotation as EmulatorRotation

private val REMOTE_KEYS: List<SystemKey> = listOf(
    SystemKey.Up, SystemKey.Down, SystemKey.Left, SystemKey.Right, SystemKey.DpadCenter, SystemKey.Back, SystemKey.Home,
    SystemKey.Menu, SystemKey.Settings, SystemKey.PlayPause, SystemKey.MediaStop, SystemKey.MediaNext, SystemKey.MediaPrevious,
    SystemKey.Rewind, SystemKey.FastForward, SystemKey.VolumeUp, SystemKey.VolumeDown, SystemKey.Mute, SystemKey.Power,
)

private fun shell(serial: DeviceSerial, command: AdbShellCommand) = AdbDeviceRequest(serial, AdbOperation.Shell(command), 15.seconds)

private suspend fun McpToolEnvironment.networkStatus(serial: DeviceSerial): String {
    val raw = requireShell(shell(serial, ProxyCommands.read()), "read proxy").stdout
    val proxy = when (val state = parseProxyReadback(raw)) {
        ProxyReadState.Disabled -> "off"
        is ProxyReadState.Active -> state.endpoint.render()
        is ProxyReadState.Unrecognized -> "unrecognized: ${state.raw.trim()}"
    }
    val throttle = if (!NetworkThrottleCommand.isSupported(serial)) {
        "emulators only"
    } else {
        val result = transport.executeText(NetworkThrottleCommand.statusRequest(serial).copy(timeout = 15.seconds))
        when (val read = NetworkThrottleCommand.parseStatus(result)) {
            is NetworkThrottleRead.Known -> read.throttle.name.lowercase()
            is NetworkThrottleRead.Custom -> "custom: ${read.downloadBitsPerSecond / 1000} kbit/s, max ${read.maxLatencyMs} ms"
            is NetworkThrottleRead.Unreadable -> "unreadable: ${read.reason}"
        }
    }
    return "proxy: $proxy\nthrottle: $throttle"
}

/** Sets a foldable emulator's posture over its gRPC service; answers what was done. */
private suspend fun McpToolEnvironment.setPosture(serial: DeviceSerial, name: String): String {
    val posture = FoldPosture.entries.first { it.name.equals(name, ignoreCase = true) }
    val locator = features.emulatorEndpoints.orUnavailable("Fold posture")
    val connector = features.emulatorConnector.orUnavailable("Fold posture")
    val endpoint = locator.find(serial.toString())
        ?: throw McpToolFailure("$serial has no emulator gRPC endpoint; fold posture works on foldable emulators only.")
    return connector.connect(endpoint).use { connection ->
        val postures = connection.hardware().postures
        if (posture !in postures) {
            throw McpToolFailure("$serial supports: ${postures.joinToString { it.name }.ifEmpty { "no fold postures" }}")
        }
        connection.setPosture(posture)
        // Book-style foldables boot with a landscape physical rotation; a folded outer display reads upright.
        if (posture == FoldPosture.Closed) connection.rotate(EmulatorRotation.Portrait)
        "Posture: ${posture.label}."
    }
}

private fun endpoint(text: String): WifiEndpoint = when (val result = WifiEndpoint.parse(text)) {
    is WifiEndpointResult.Valid -> result.endpoint
    is WifiEndpointResult.Invalid -> throw McpArgumentException(result.reason)
}

private fun RecordingSessionState.describe(): McpToolResult = when (this) {
    is RecordingSessionState.Idle -> McpToolResult.text("Not recording.")
    is RecordingSessionState.Starting -> McpToolResult.text("Recording is starting.")
    is RecordingSessionState.Recording -> McpToolResult.text("Recording.")
    is RecordingSessionState.Stopping, is RecordingSessionState.Pulling -> McpToolResult.text("Saving the recording…")
    is RecordingSessionState.Saved -> McpToolResult.text("Last recording saved to ${location.displayPath}")
    is RecordingSessionState.Error -> McpToolResult.error(
        when (val failure = error) {
            is RecordingSessionError.StartFailure -> failure.reason
            is RecordingSessionError.PullFailure -> failure.reason
        },
    )
}

/** Network, posture, TV remote, Wi-Fi adb and screen recording. */
fun deviceControlsTools(env: McpToolEnvironment): List<McpTool> = listOf(
    SimpleTool(
        "network_controls",
        "Read or change the global HTTP proxy, and throttle an emulator's network. Returns the state read back.",
        readOnly = false,
        inputSchema = schema(
            SERIAL,
            str("action", "What to do.", required = true, oneOf = listOf("status", "set_proxy", "clear_proxy", "set_throttle")),
            str("host", "set_proxy: proxy host or IP (10.0.2.2 is this computer from an emulator)."),
            int("port", "set_proxy: proxy port."),
            str("throttle", "set_throttle: preset.", oneOf = NetworkThrottle.entries.map { it.name.lowercase() }),
        ),
    ) { args, _ ->
        val serial = env.device(args)
        when (args.requireString("action")) {
            "status" -> Unit
            "set_proxy" -> {
                val host = when (val r = ProxyHost.parse(args.requireString("host"))) {
                    is ProxyHostResult.Valid -> r.host
                    is ProxyHostResult.Invalid -> throw McpArgumentException(r.reason)
                }
                val number = args.optionalDouble("port")?.toInt() ?: throw McpArgumentException("port is required")
                val port = when (val r = ProxyPort.parse(number)) {
                    is ProxyPortResult.Valid -> r.port
                    is ProxyPortResult.Invalid -> throw McpArgumentException(r.reason)
                }
                env.requireShell(shell(serial, ProxyCommands.enable(ProxyEndpoint(host, port))), "set proxy")
            }
            "clear_proxy" -> env.requireShell(shell(serial, ProxyCommands.reset()), "clear proxy")
            "set_throttle" -> {
                if (!NetworkThrottleCommand.isSupported(serial)) throw McpToolFailure("Network throttling works on emulators only.")
                val name = args.requireString("throttle")
                val preset = NetworkThrottle.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    ?: throw McpArgumentException("unknown throttle $name")
                for (request in NetworkThrottleCommand.applyRequests(serial, preset)) {
                    val result = env.transport.executeText(request.copy(timeout = 15.seconds))
                    if (!NetworkThrottleCommand.isAccepted(result)) {
                        throw McpToolFailure("Emulator refused the throttle: ${result.stdout.trim().ifEmpty { result.outcome.toString() }}")
                    }
                }
            }
            else -> throw McpArgumentException("action must be status, set_proxy, clear_proxy or set_throttle")
        }
        McpToolResult.text(env.networkStatus(serial))
    },
    SimpleTool(
        "device_posture",
        "Rotate the screen, or fold/unfold a foldable emulator. Pass rotation, posture or both.",
        readOnly = false,
        inputSchema = schema(
            SERIAL,
            str("rotation", "Screen rotation; auto turns auto-rotate on.", oneOf = SettingRotation.entries.map { it.name.lowercase() }),
            str("posture", "Foldable emulators only.", oneOf = FoldPosture.entries.map { it.name }),
        ),
    ) { args, _ ->
        val serial = env.device(args)
        val rotation = args.optionalString("rotation")?.let { name ->
            SettingRotation.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: throw McpArgumentException("unknown rotation $name")
        }
        val posture = args.optionalString("posture")
        if (posture != null && FoldPosture.entries.none { it.name.equals(posture, ignoreCase = true) }) {
            throw McpArgumentException("unknown posture $posture")
        }
        if (rotation == null && posture == null) throw McpArgumentException("Give rotation or posture.")
        val done = mutableListOf<String>()
        if (posture != null) done += env.setPosture(serial, posture)
        if (rotation != null) {
            ScreenRotationCommand.writeRequests(serial, rotation).forEach { env.requireShell(it, "rotation") }
            done += "Rotation: ${rotation.name.lowercase()}."
        }
        McpToolResult.text(done.joinToString(" "))
    },
    SimpleTool(
        "tv_remote",
        "Press a remote key on a TV (or any device): D-pad, back, home, media, volume, power.",
        readOnly = false,
        inputSchema = schema(
            SERIAL,
            str("key", "Remote key.", required = true, oneOf = REMOTE_KEYS.map { it.id }),
            int("times", "Repeat count, 1–50. Default 1."),
        ),
    ) { args, _ ->
        val serial = env.device(args)
        val id = args.requireString("key")
        val key = REMOTE_KEYS.firstOrNull { it.id == id } ?: throw McpArgumentException("unknown key $id")
        val times = (args.optionalDouble("times") ?: 1.0).toInt().coerceIn(1, 50)
        repeat(times) { env.requireShell(InputCommands.key(serial, key), "tv_remote") }
        McpToolResult.text("Pressed ${key.id}${if (times > 1) " $times times" else ""}.")
    },
    SimpleTool(
        "wifi_pair",
        "Connect a phone over Wi-Fi adb (Wireless debugging). With code and pairing_address it pairs first. " +
            "Addresses are the ip:port values shown on the phone.",
        readOnly = false,
        inputSchema = schema(
            str("connect_address", "ip:port from the Wireless debugging screen.", required = true),
            str("pairing_address", "ip:port from \"Pair device with pairing code\"."),
            str("code", "6-digit pairing code."),
        ),
    ) { args, _ ->
        val connect = endpoint(args.requireString("connect_address"))
        val pairing = args.optionalString("pairing_address")
        val code = args.optionalString("code")
        if ((pairing == null) != (code == null)) throw McpArgumentException("Pairing needs both pairing_address and code.")
        if (pairing != null && code != null) {
            val parsed = when (val r = PairingCode.parse(code)) {
                is PairingCodeResult.Valid -> r.code
                is PairingCodeResult.Invalid -> throw McpArgumentException(r.reason)
            }
            val useCase = env.features.wifiPairing.orUnavailable("Wi-Fi pairing")
            when (val outcome = useCase.pairAndConnect(endpoint(pairing), parsed, connect)) {
                WifiPairingOutcome.Success -> McpToolResult.text("Paired and connected to ${connect.render()}.")
                is WifiPairingOutcome.PairFailed -> McpToolResult.error("Pairing failed: ${outcome.reason}")
                is WifiPairingOutcome.ConnectFailed -> McpToolResult.error("Paired, but connecting failed: ${outcome.reason}")
                WifiPairingOutcome.TimedOut -> McpToolResult.error("Pairing timed out.")
                WifiPairingOutcome.Cancelled -> McpToolResult.error("Pairing was cancelled.")
            }
        } else {
            val result = env.transport.executeText(WifiPairingCommands.connect(connect, 15.seconds))
            when (val stage = parseConnectStageResult(result)) {
                WifiPairingStageResult.Success -> {
                    env.features.deviceRefresher?.refresh()
                    McpToolResult.text("Connected to ${connect.render()}.")
                }
                is WifiPairingStageResult.Failure -> McpToolResult.error("Connecting failed: ${stage.reason}")
                WifiPairingStageResult.TimedOut -> McpToolResult.error("Connecting timed out.")
                WifiPairingStageResult.Cancelled -> McpToolResult.error("Connecting was cancelled.")
            }
        }
    },
    SimpleTool(
        "recording_control",
        "Start, stop or check a screen recording; stop saves the MP4 to AndroidWorld's capture folder and returns its path. " +
            "Without scrcpy on this computer a recording ends by itself after 180 s.",
        readOnly = false,
        inputSchema = schema(SERIAL, str("action", "What to do.", required = true, oneOf = listOf("start", "stop", "status"))),
    ) { args, _ ->
        val serial = env.device(args)
        val recorder = env.features.recording.orUnavailable("Screen recording")
        val state = recorder.stateFor(serial)
        when (args.requireString("action")) {
            "status" -> state.value.describe()
            "start" -> if (recorder.start(serial) == RecordingStartOutcome.Rejected) {
                McpToolResult.error("A recording is already running or saving on $serial.")
            } else {
                // Locating scrcpy happens first; wait for it so a failed start is reported here.
                val started = withTimeoutOrNull(10.seconds) { state.first { it !is RecordingSessionState.Starting } }
                (started ?: state.value).describe()
            }
            "stop" -> {
                when (state.value) {
                    is RecordingSessionState.Idle, is RecordingSessionState.Error -> throw McpToolFailure("Nothing is recording on $serial.")
                    else -> recorder.stop(serial)
                }
                val finished = withTimeoutOrNull(45.seconds) {
                    state.first { it is RecordingSessionState.Saved || it is RecordingSessionState.Error || it is RecordingSessionState.Idle }
                }
                finished?.describe() ?: McpToolResult.text("Still saving; check recording_control action=status.")
            }
            else -> throw McpArgumentException("action must be start, stop or status")
        }
    },
    SimpleTool(
        "mirror_device",
        "Start, stop or check a scrcpy live screen-mirroring window for the device.",
        readOnly = false,
        inputSchema = schema(SERIAL, str("action", "What to do.", required = true, oneOf = listOf("start", "stop", "status"))),
    ) { args, _ ->
        val serial = env.device(args)
        val mirror = env.features.mirroring.orUnavailable("Live screen mirroring")
        val state = mirror.stateFor(serial)
        when (args.requireString("action")) {
            "status" -> state.value.describe()
            "start" -> if (mirror.start(serial) == MirroringStartOutcome.Rejected) {
                McpToolResult.error("Mirroring is already running on $serial.")
            } else {
                val started = withTimeoutOrNull(10.seconds) { state.first { it !is MirroringSessionState.Starting } }
                (started ?: state.value).describe()
            }
            "stop" -> when (state.value) {
                is MirroringSessionState.Idle, is MirroringSessionState.Exited, is MirroringSessionState.Error ->
                    throw McpToolFailure("Mirroring is not running on $serial.")
                else -> {
                    mirror.stop(serial)
                    val stopped = withTimeoutOrNull(10.seconds) {
                        state.first { it is MirroringSessionState.Idle || it is MirroringSessionState.Exited || it is MirroringSessionState.Error }
                    }
                    (stopped ?: state.value).describe()
                }
            }
            else -> throw McpArgumentException("action must be start, stop or status")
        }
    },
    SimpleTool(
        "full_page_screenshot",
        "Capture a scrollable screen by taking screenshots and scrolling down up to max_pages (default 4, max 8) until the screen stops changing.",
        readOnly = false,
        inputSchema = schema(SERIAL, int("max_pages", "Maximum scroll pages to capture, 1–8. Default 4.")),
    ) { args, _ ->
        val serial = env.device(args)
        val maxPages = (args.optionalDouble("max_pages") ?: 4.0).toInt().coerceIn(1, 8)
        captureFullPage(env, serial, maxPages)
    },
)

private fun MirroringSessionState.describe(): McpToolResult = when (this) {
    is MirroringSessionState.Idle -> McpToolResult.text("Not mirroring.")
    is MirroringSessionState.Starting -> McpToolResult.text("Starting scrcpy mirroring…")
    is MirroringSessionState.Running -> McpToolResult.text("Mirroring live (scrcpy ${scrcpyVersion.raw}).")
    is MirroringSessionState.Stopping -> McpToolResult.text("Stopping mirroring…")
    is MirroringSessionState.Exited -> McpToolResult.text("Mirroring ended ($reason).")
    is MirroringSessionState.Error -> McpToolResult.error("Mirroring failed: $error")
}

@OptIn(ExperimentalEncodingApi::class)
private suspend fun captureFullPage(env: McpToolEnvironment, serial: DeviceSerial, maxPages: Int): McpToolResult {
    val pages = mutableListOf<ByteArray>()
    var screenW = 0
    var screenH = 0
    var densityDpi = 160
    for (page in 0 until maxPages) {
        val raw = when (val shot = env.layout.screen(serial)) {
            is LayoutCapture.Captured -> shot.value.png
            is LayoutCapture.Failed -> if (pages.isEmpty()) return McpToolResult.error(shot.reason) else break
        }
        if (pages.isNotEmpty() && raw.contentEquals(pages.last())) break
        if (screenW == 0) {
            val size = PngSize.of(raw)
            if (size != null) {
                screenW = size.first
                screenH = size.second
            }
            densityDpi = readDensityDpi(env, serial)
        }
        pages += raw
        if (page + 1 < maxPages && screenW > 0 && screenH > 0) {
            val x = screenW / 2
            val fromY = (screenH * 0.78).roundToInt()
            val toY = (screenH * 0.22).roundToInt()
            env.requireShell(InputCommands.swipe(serial, x, fromY, x, toY, 350), "full_page_screenshot swipe")
            delay(450.milliseconds)
        }
    }
    val scale = densityDpi / 160.0
    val targetW = if (screenW > 0) (screenW / scale).roundToInt().coerceAtLeast(1) else 0
    val targetH = if (screenH > 0) (screenH / scale).roundToInt().coerceAtLeast(1) else 0
    val content = buildList<McpContent> {
        add(McpContent.Text("Captured ${pages.size} scroll page(s) (${targetW}x${targetH} dp each)."))
        pages.forEach { png ->
            val scaled = if (targetW > 0 && targetH > 0) env.imageScaler.scale(png, targetW, targetH) ?: png else png
            add(McpContent.Image(Base64.encode(scaled), "image/png"))
        }
    }
    return McpToolResult(content)
}

private suspend fun readDensityDpi(env: McpToolEnvironment, serial: DeviceSerial): Int {
    val out = env.transport.executeText(
        AdbDeviceRequest(serial, AdbOperation.Shell(AdbShellCommand.of(ShellToken.Literal("wm"), ShellToken.Literal("density"))), 5.seconds),
    ).stdout
    val match = Regex("""(?:Override|Physical) density:\s*(\d+)""").findAll(out).lastOrNull()
    return match?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(120, 960) ?: 160
}
