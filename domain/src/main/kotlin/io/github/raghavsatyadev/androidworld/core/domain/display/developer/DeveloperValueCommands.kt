package io.github.raghavsatyadev.androidworld.core.domain.display.developer

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.display.DisplaySettingRead

/** A Developer-options value (not a switch) driven by plain shell commands: one read, and the writes that set it. */
interface ShellValueCommand<T> {
    fun readRequest(serial: DeviceSerial): AdbDeviceRequest

    fun writeRequests(serial: DeviceSerial, value: T): List<AdbDeviceRequest>

    fun parseRead(result: AdbTextResult): DisplaySettingRead<T>
}

/** Animation scale presets; one value drives the window, transition and animator duration scales together. */
object AnimationScalePresets {
    val PRESETS: List<Float> = listOf(0f, 0.5f, 1f, 1.5f, 2f, 5f, 10f)

    fun label(scale: Float): String = when (scale) {
        0f -> "Off"
        else -> "${format(scale)}x"
    }

    /** The value as `settings put` takes it: `1`, `0.5`, `10`. */
    fun format(scale: Float): String = if (scale == scale.toInt().toFloat()) scale.toInt().toString() else scale.toString()
}

/** Reads `animator_duration_scale` (an unset value is Android's default of 1) and writes all three animation scales. */
object AnimationScaleCommand : ShellValueCommand<Float> {
    private val KEYS = listOf("window_animation_scale", "transition_animation_scale", "animator_duration_scale")

    override fun readRequest(serial: DeviceSerial) = shell(serial, "settings", "get", "global", "animator_duration_scale")

    override fun writeRequests(serial: DeviceSerial, value: Float) =
        KEYS.map { shell(serial, "settings", "put", "global", it, AnimationScalePresets.format(value)) }

    override fun parseRead(result: AdbTextResult): DisplaySettingRead<Float> = parseSettingsOutput(result) { value ->
        if (value == "null") 1f else value.toFloatOrNull()
    }
}

/** Screen timeout presets in milliseconds. */
object ScreenTimeoutPresets {
    val PRESETS: List<Int> = listOf(30_000, 60_000, 300_000, 1_800_000)

    fun label(ms: Int): String = when {
        ms == 30_000 -> "30s"
        ms == 60_000 -> "1m"
        ms == 300_000 -> "5m"
        ms == 1_800_000 -> "30m"
        ms >= 60_000 && ms % 60_000 == 0 -> "${ms / 60_000}m"
        else -> "${ms / 1000}s"
    }
}

/** `screen_off_timeout` in milliseconds. */
object ScreenTimeoutCommand : ShellValueCommand<Int> {
    override fun readRequest(serial: DeviceSerial) = shell(serial, "settings", "get", "system", "screen_off_timeout")

    override fun writeRequests(serial: DeviceSerial, value: Int) =
        listOf(shell(serial, "settings", "put", "system", "screen_off_timeout", value.toString()))

    override fun parseRead(result: AdbTextResult): DisplaySettingRead<Int> = parseSettingsOutput(result) { it.toIntOrNull() }
}
