package io.github.raghavsatyadev.androidworld.core.domain.layout

import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial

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

    /** Injects arbitrary UTF-8 [text] (including Unicode, spaces, and newlines) into the focused field. */
    suspend fun typeText(serial: DeviceSerial, text: String): Boolean

    /** Releases any warm on-device `UiAutomation` connection (e.g. before running Espresso tests). */
    suspend fun release(serial: DeviceSerial) = Unit
}
