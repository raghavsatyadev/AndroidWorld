package io.github.raghavsatyadev.androidworld.desktop.platform

import java.awt.Toolkit
import java.awt.datatransfer.StringSelection

/**
 * Copies [text] to the system clipboard safely. On Windows, another process can hold the clipboard
 * open and cause `setContents` to throw `IllegalStateException`; this helper catches it and invokes
 * [onError] instead of crashing the UI.
 */
fun copyTextSafely(text: String, onError: (String) -> Unit = {}): Boolean =
    runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
        true
    }.getOrElse { failure ->
        onError("Could not copy to clipboard: ${failure.message ?: "clipboard is busy"}")
        false
    }
