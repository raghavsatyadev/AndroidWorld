package io.github.raghavsatyadev.androidworld.core.application.layout

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.display.density.DensityCommands
import io.github.raghavsatyadev.androidworld.core.domain.display.density.DensityParseResult
import io.github.raghavsatyadev.androidworld.core.domain.display.density.parseDensityText
import io.github.raghavsatyadev.androidworld.core.domain.layout.DeviceUiAgent
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiAutomatorDumpCommand
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiDumpRead
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiHierarchy
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay

/** A screenshot and the hierarchy of the same screen (ADR 0014). */
class LayoutSnapshot(val png: ByteArray, val hierarchy: UiHierarchy)

/** A screenshot with the density to read it in dp — what is left when the UI tree cannot be read. */
class ScreenImage(val png: ByteArray, val densityDpi: Int)

/** Outcome of a layout capture. */
sealed interface LayoutCapture<out T> {
    /** [source] names the tool that served it, e.g. "uiautomator" or "tree: android layout, image: screencap". */
    data class Captured<T>(val value: T, val source: String? = null) : LayoutCapture<T>

    data class Failed(val reason: String) : LayoutCapture<Nothing>
}

/**
 * Captures the screen's UI hierarchy (`android layout`, else `uiautomator dump`) with the effective density, and optionally
 * a screenshot taken alongside, for the Layout Inspector, the accessibility audit and the MCP tools
 * (task 057). uiautomator refuses while the screen animates, so an empty dump is retried with backoff
 * (task 066).
 */
class CaptureLayoutUseCase(
    private val adbTransport: AdbTransport,
    /** Tried after [uiAgent] for the tree and first for the PNG; adb (uiautomator, screencap) is the fallback. */
    private val androidCli: AndroidCli? = null,
    /** Warm on-device `UiAutomation` helper tried first for fast hierarchy reads. */
    private val uiAgent: DeviceUiAgent? = null,
) {

    suspend fun hierarchy(serial: DeviceSerial): LayoutCapture<UiHierarchy> {
        val density = density(serial) ?: return LayoutCapture.Failed("Could not read the display density.")
        uiAgent?.readTree(serial)?.let { return LayoutCapture.Captured(UiHierarchy(it, density), SOURCE_DEVICE_HELPER) }
        androidCli?.layout(serial)?.let { return LayoutCapture.Captured(UiHierarchy(it, density), SOURCE_CLI_LAYOUT) }
        ATTEMPT_DELAYS.forEach { wait ->
            delay(wait)
            when (val read = UiAutomatorDumpCommand.parse(adbTransport.executeText(UiAutomatorDumpCommand.request(serial)))) {
                is UiDumpRead.Dumped -> return LayoutCapture.Captured(UiHierarchy(read.root, density), SOURCE_UIAUTOMATOR)
                is UiDumpRead.Malformed -> return LayoutCapture.Failed("Could not read the view hierarchy: ${read.reason}.")
                is UiDumpRead.TransportFailed -> return LayoutCapture.Failed("Could not reach the device.")
                UiDumpRead.Empty -> Unit
            }
        }
        return LayoutCapture.Failed(
            "uiautomator returned nothing: the screen kept animating. Wait and retry, or turn animations off " +
                "(MCP: set_device_settings animations=false).",
        )
    }

    /** The screenshot and density only, for when the UI tree cannot be read (task 066). */
    suspend fun screen(serial: DeviceSerial): LayoutCapture<ScreenImage> {
        val density = density(serial) ?: return LayoutCapture.Failed("Could not read the display density.")
        val (png, source) = screenshot(serial) ?: return LayoutCapture.Failed("Could not take the screenshot.")
        return LayoutCapture.Captured(ScreenImage(png, density), source)
    }

    suspend fun snapshot(serial: DeviceSerial): LayoutCapture<LayoutSnapshot> = coroutineScope {
        val screenshot = async { screenshot(serial) }
        when (val hierarchy = hierarchy(serial)) {
            is LayoutCapture.Failed -> hierarchy.also { screenshot.cancel() }
            is LayoutCapture.Captured -> screenshot.await()
                ?.let { (png, image) -> LayoutCapture.Captured(LayoutSnapshot(png, hierarchy.value), "tree: ${hierarchy.source}, image: $image") }
                ?: LayoutCapture.Failed("Could not take the screenshot.")
        }
    }

    /** The PNG and the tool that took it. */
    private suspend fun screenshot(serial: DeviceSerial): Pair<ByteArray, String>? {
        uiAgent?.screenshot(serial)?.let { return it to SOURCE_DEVICE_HELPER }
        androidCli?.screenshot(serial)?.let { return it to SOURCE_CLI_CAPTURE }
        val chunks = mutableListOf<ByteArray>()
        val request = AdbDeviceRequest(serial, AdbOperation.Exec(listOf("screencap", "-p")), timeout = 15.seconds)
        val outcome = adbTransport.executeBinary(request) { chunks += it }
        val bytes = chunks.fold(ByteArray(0)) { all, chunk -> all + chunk }
        val succeeded = outcome is AdbOutcome.Completed && (outcome.exitCode ?: 0) == 0
        return bytes.takeIf { succeeded && it.isNotEmpty() }?.let { it to SOURCE_SCREENCAP }
    }

    /** Clears the cached display density for [serial] (e.g. after `wm density` override/reset). */
    fun invalidateDensity(serial: DeviceSerial) {
        densityCache.remove(serial)
    }

    private suspend fun density(serial: DeviceSerial): Int? {
        val now = System.nanoTime()
        densityCache[serial]?.let { cached ->
            if (now - cached.capturedAtNanos < DENSITY_CACHE_TTL_NANOS) return cached.dpi
        }
        val dpi = when (val parsed = parseDensityText(adbTransport.executeText(AdbDeviceRequest(serial, DensityCommands.read())).stdout)) {
            is DensityParseResult.Parsed -> parsed.reading.overrideDpi ?: parsed.reading.physicalDpi
            else -> null
        } ?: return null
        densityCache[serial] = CachedDensity(dpi, now)
        return dpi
    }

    private val densityCache = ConcurrentHashMap<DeviceSerial, CachedDensity>()

    private data class CachedDensity(val dpi: Int, val capturedAtNanos: Long)

    companion object {
        const val SOURCE_DEVICE_HELPER = "device helper"
        const val SOURCE_CLI_LAYOUT = "android layout"
        const val SOURCE_UIAUTOMATOR = "uiautomator"
        const val SOURCE_CLI_CAPTURE = "android screen capture"
        const val SOURCE_SCREENCAP = "screencap"

        private const val DENSITY_CACHE_TTL_NANOS = 30_000_000_000L

        /** Wait before each attempt: none, then 500 ms, then 1 s. */
        private val ATTEMPT_DELAYS = listOf(0.milliseconds, 500.milliseconds, 1000.milliseconds)
    }
}
