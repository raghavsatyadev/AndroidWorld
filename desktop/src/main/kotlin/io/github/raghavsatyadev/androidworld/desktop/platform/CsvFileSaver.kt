package io.github.raghavsatyadev.androidworld.desktop.platform

import io.github.raghavsatyadev.androidworld.desktop.ui.files.LocalFiles
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.dialogs.openFileSaver
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Asks where to save [csv] with the native FileKit save dialog (owned by the active window) and
 * writes it as UTF-8 with a BOM so Excel opens non-ASCII names correctly. Returns the file
 * written, or null when cancelled.
 */
suspend fun saveCsvWithDialog(suggestedName: String, csv: String): File? {
    val baseName = if (suggestedName.endsWith(".csv", ignoreCase = true)) {
        suggestedName.dropLast(4)
    } else {
        suggestedName
    }
    val picked = FileKit.openFileSaver(
        suggestedName = baseName,
        extension = "csv",
        dialogSettings = LocalFiles.dialogSettings("Export CSV"),
    )?.file ?: return null
    val target = if (picked.name.endsWith(".csv", ignoreCase = true)) picked else File(picked.parentFile, "${picked.name}.csv")
    withContext(Dispatchers.IO) {
        target.writeText("\uFEFF" + csv, Charsets.UTF_8)
    }
    return target
}
