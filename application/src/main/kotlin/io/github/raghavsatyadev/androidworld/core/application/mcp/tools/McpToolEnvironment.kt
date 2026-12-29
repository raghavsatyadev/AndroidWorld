package io.github.raghavsatyadev.androidworld.core.application.mcp.tools

import io.github.raghavsatyadev.androidworld.core.application.appdetails.AppDataReader
import io.github.raghavsatyadev.androidworld.core.application.apps.AppLifecycleUseCase
import io.github.raghavsatyadev.androidworld.core.application.apps.ClearDataUseCase
import io.github.raghavsatyadev.androidworld.core.application.apps.UninstallUseCase
import io.github.raghavsatyadev.androidworld.core.application.currentapp.CurrentAppUseCase
import io.github.raghavsatyadev.androidworld.core.application.layout.CaptureLayoutUseCase
import io.github.raghavsatyadev.androidworld.core.application.layout.LayoutCapture
import io.github.raghavsatyadev.androidworld.core.application.locale.DeviceLocaleUseCase
import io.github.raghavsatyadev.androidworld.core.application.locale.EmulatorLocationUseCase
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpArgumentException
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalString
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.capture.ImageScaler
import io.github.raghavsatyadev.androidworld.core.domain.capture.MarkBox
import io.github.raghavsatyadev.androidworld.core.domain.capture.ScreenMarker
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionState
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceRepository
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.device.selectedSerialOrNull
import io.github.raghavsatyadev.androidworld.core.domain.foreground.ForegroundState
import io.github.raghavsatyadev.androidworld.core.domain.layout.DeviceUiAgent
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiHierarchy
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.JsonObject

/** A destructive app action an agent asked for; the IDE confirms it (ADR 0015, design §11). */
enum class DestructiveAppAction { ClearData, Uninstall }

/** Shows the tool window's confirmation naming the agent; false on Cancel or after 60 s without an answer. */
fun interface McpConfirmation {
    suspend fun confirm(action: DestructiveAppAction, serial: DeviceSerial, packageName: String, agent: String): Boolean

    /** The same for actions that aren't about one app; [description] completes "agent wants to …". Refused by default. */
    suspend fun confirmAction(description: String, agent: String): Boolean = false
}

/** A failure the agent should read as the tool's answer (not a crash). */
class McpToolFailure(message: String) : Exception(message)

private data class SessionDeviceKey(val sessionId: String?, val serial: DeviceSerial)

/** Everything the MCP tools use — the same use cases as the tool window (ADR 0015). */
class McpToolEnvironment(
    val transport: AdbTransport,
    val devices: DeviceRepository,
    val selected: StateFlow<SelectedDeviceState>,
    val layout: CaptureLayoutUseCase,
    val imageScaler: ImageScaler,
    val marker: ScreenMarker,
    val lifecycle: AppLifecycleUseCase,
    val clearData: ClearDataUseCase,
    val uninstall: UninstallUseCase,
    val currentApp: CurrentAppUseCase,
    val locale: DeviceLocaleUseCase,
    val location: EmulatorLocationUseCase,
    val appData: AppDataReader,
    val confirmation: McpConfirmation,
    val uiAgent: DeviceUiAgent? = null,
    val deviceAutoSwitched: () -> Boolean = { false },
    val features: McpFeatures = McpFeatures(),
) {
    /** Latest hierarchy per (session, device) whose refs were returned to the caller. */
    private val lastHierarchy = ConcurrentHashMap<SessionDeviceKey, UiHierarchy>()

    /** The `serial` argument, else the device selected in the tool window; it must be online. */
    fun device(arguments: JsonObject): DeviceSerial {
        val requested = arguments.optionalString("serial")?.let(DeviceSerial::of)
        if (requested == null && deviceAutoSwitched()) {
            val current = selected.value.selectedSerialOrNull
            throw McpToolFailure(
                "The previously selected device disconnected and AndroidWorld auto-selected ${current ?: "another device"}. " +
                    "Call list_devices and pass serial explicitly.",
            )
        }
        val serial = requested ?: selected.value.selectedSerialOrNull
            ?: throw McpToolFailure("No device is selected in AndroidWorld. Call list_devices, then pass serial.")
        val device = devices.devices.value.firstOrNull { it.serial == serial }
            ?: throw McpToolFailure("Device $serial is not connected. Call list_devices.")
        if (device.state != DeviceConnectionState.Online) throw McpToolFailure("Device $serial is ${device.state.label()}, not online.")
        return serial
    }

    /** Executes [request] and throws [McpToolFailure] unless it completed with exit code 0 (or null). */
    suspend fun requireShell(request: AdbDeviceRequest, context: String): AdbTextResult {
        val result = transport.executeText(request)
        val outcome = result.outcome
        if (outcome !is AdbOutcome.Completed || (outcome.exitCode != null && outcome.exitCode != 0)) {
            val detail = (result.stderr.trim() + "\n" + result.stdout.trim()).trim().ifEmpty { outcome.toString() }
            throw McpToolFailure("$context failed: $detail")
        }
        return result
    }

    /** Executes [request] and throws [McpToolFailure] if adb failed to complete (non-zero exit allowed, e.g. pidof/grep). */
    suspend fun requireCompleted(request: AdbDeviceRequest, context: String): AdbTextResult {
        val result = transport.executeText(request)
        if (result.outcome !is AdbOutcome.Completed) {
            throw McpToolFailure("$context failed: ${result.outcome}")
        }
        return result
    }

    suspend fun hierarchy(serial: DeviceSerial, fresh: Boolean = true, sessionId: String? = null): UiHierarchy {
        if (!fresh) lastHierarchy[SessionDeviceKey(sessionId, serial)]?.let { return it }
        return freshHierarchy(serial, sessionId = sessionId, store = false).first
    }

    /** A new capture of the tree and the tool that read it ("android layout" or "uiautomator"). */
    suspend fun freshHierarchy(serial: DeviceSerial, sessionId: String? = null, store: Boolean = false): Pair<UiHierarchy, String?> =
        when (val capture = layout.hierarchy(serial)) {
            is LayoutCapture.Captured -> (capture.value to capture.source).also {
                if (store) lastHierarchy[SessionDeviceKey(sessionId, serial)] = it.first
            }
            is LayoutCapture.Failed -> throw McpToolFailure(capture.reason)
        }

    fun remember(serial: DeviceSerial, hierarchy: UiHierarchy, sessionId: String? = null) {
        lastHierarchy[SessionDeviceKey(sessionId, serial)] = hierarchy
    }

    fun lastHierarchy(serial: DeviceSerial, sessionId: String? = null): UiHierarchy? =
        lastHierarchy[SessionDeviceKey(sessionId, serial)]

    /** Pixel-found shapes of the last annotated screenshot per (session, device), by mark number (dp). */
    private val lastMarks = ConcurrentHashMap<SessionDeviceKey, Map<Int, MarkBox>>()

    fun rememberMarks(serial: DeviceSerial, marks: Map<Int, MarkBox>, sessionId: String? = null) {
        lastMarks[SessionDeviceKey(sessionId, serial)] = marks
    }

    fun mark(serial: DeviceSerial, number: Int, sessionId: String? = null): MarkBox? =
        lastMarks[SessionDeviceKey(sessionId, serial)]?.get(number)

    fun clearSession(sessionId: String) {
        lastHierarchy.keys.removeIf { it.sessionId == sessionId }
        lastMarks.keys.removeIf { it.sessionId == sessionId }
    }

    fun clearAllSessions() {
        lastHierarchy.clear()
        lastMarks.clear()
    }

    /** The `package` argument, else the app in front. */
    suspend fun packageOrForeground(serial: DeviceSerial, arguments: JsonObject): String =
        arguments.optionalString("package") ?: when (val front = currentApp.read(serial).foreground) {
            is ForegroundState.App -> front.packageName
            is ForegroundState.SystemUi -> front.behind?.packageName ?: throw McpToolFailure("System UI is in front; pass package.")
            else -> throw McpArgumentException("No app is in front; pass package.")
        }
}
