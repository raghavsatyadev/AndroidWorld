package io.github.raghavsatyadev.androidworld.core.domain.layout

import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial

/**
 * Thrown when a non-idempotent UI action (tap, swipe, type, key) was sent to the on-device helper
 * but no reply arrived (e.g. socket read timeout). Callers must NOT retry or fall back to adb input.
 */
class UiAgentOutcomeUnknownException(message: String) : Exception(message)

/**
 * Fast on-device UI automation port backed by the pushed `app_process` helper (`UiAgentMain`).
 *
 * Returning `null` from [readTree] or `false` from [typeText] means the helper was unavailable or
 * could not complete the request, so callers should fall back to `android layout` / `uiautomator`
 * or `adb shell input text`.
 */
interface DeviceUiAgent {
    /** Reads the current accessibility hierarchy directly via a warm `UiAutomation` connection. */
    suspend fun readTree(serial: DeviceSerial): UiNode?

    /** Captures a PNG screenshot directly via the warm `UiAutomation` connection, or `null` on fallback. */
    suspend fun screenshot(serial: DeviceSerial): ByteArray? = null

    /** Injects arbitrary UTF-8 [text] (including Unicode, spaces, and newlines) into the focused field. */
    suspend fun typeText(serial: DeviceSerial, text: String): Boolean

    /** Injects a fast touch tap at pixel coordinates ([x], [y]) via the warm `UiAutomation` daemon. */
    suspend fun tap(serial: DeviceSerial, x: Int, y: Int): Boolean = false

    /** Injects a touch long-press at pixel coordinates ([x], [y]) for [durationMs] ms. */
    suspend fun longPress(serial: DeviceSerial, x: Int, y: Int, durationMs: Int = 800): Boolean = false

    /** Injects a touch swipe from ([x1], [y1]) to ([x2], [y2]) over [durationMs] ms. */
    suspend fun swipe(serial: DeviceSerial, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int): Boolean = false

    /** Injects a hardware/system key press for Android [keyCode] via the warm `UiAutomation` daemon. */
    suspend fun pressKey(serial: DeviceSerial, keyCode: Int): Boolean = false

    /** Releases any warm on-device `UiAutomation` connection (e.g. before running Espresso tests). */
    suspend fun release(serial: DeviceSerial) = Unit
}
