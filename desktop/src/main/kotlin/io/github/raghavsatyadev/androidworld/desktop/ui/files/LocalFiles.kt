package io.github.raghavsatyadev.androidworld.desktop.ui.files

import io.github.raghavsatyadev.androidworld.core.application.files.LocalItem
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogParent
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openDirectoryPicker
import io.github.vinceglb.filekit.dialogs.openFilePicker
import java.awt.Desktop
import java.awt.KeyboardFocusManager
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.swing.Swing
import kotlinx.coroutines.withContext

/** This computer's side of the file browser and pickers: native FileKit dialogs, drops, and opening folders. */
internal object LocalFiles {
    internal suspend fun dialogSettings(title: String): FileKitDialogSettings {
        val owner = withContext(Dispatchers.Swing) {
            KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow
        }
        return FileKitDialogSettings(title = title, parent = owner?.let { FileKitDialogParent.awt(it) })
    }

    /** Multi-file native picker for pushing files to the connected device. */
    suspend fun chooseFiles(): List<LocalItem> {
        val picked = FileKit.openFilePicker(
            type = FileKitType.File(),
            mode = FileKitMode.Multiple(),
            dialogSettings = dialogSettings("Push files to the device"),
        )
        return picked.orEmpty().map { pf ->
            val f = pf.file
            LocalItem(f.absolutePath, f.isDirectory)
        }
    }

    /** Single-file native picker for tool executable paths in Settings. */
    suspend fun chooseSingleFile(
        title: String,
        initial: String? = null,
        extensions: Set<String>? = null,
    ): String? {
        val initialDir = initial?.takeIf { it.isNotBlank() }?.let(::File)?.let { f ->
            if (f.isDirectory) f else f.parentFile?.takeIf { it.isDirectory }
        }
        val type = if (extensions.isNullOrEmpty()) FileKitType.File() else FileKitType.File(extensions)
        return FileKit.openFilePicker(
            type = type,
            directory = initialDir?.let(::PlatformFile),
            dialogSettings = dialogSettings(title),
        )?.file?.absolutePath
    }

    /** Multi-APK native picker filtered to `.apk` packages. */
    suspend fun chooseApks(): List<File> {
        val picked = FileKit.openFilePicker(
            type = FileKitType.File("apk"),
            mode = FileKitMode.Multiple(),
            dialogSettings = dialogSettings("Install APK on device"),
        )
        return picked.orEmpty().map { it.file }.filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) }
    }

    suspend fun chooseFolder(title: String, initial: String?): String? {
        val dir = initial?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isDirectory }
        return FileKit.openDirectoryPicker(
            directory = dir?.let(::PlatformFile),
            dialogSettings = dialogSettings(title),
        )?.file?.absolutePath
    }

    /** Files and folders dragged from the OS file manager, or empty for any other drop. */
    fun dropped(transferable: Transferable): List<LocalItem> {
        if (!transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) return emptyList()
        val files = runCatching { transferable.getTransferData(DataFlavor.javaFileListFlavor) as List<*> }.getOrNull().orEmpty()
        return files.filterIsInstance<File>().map { LocalItem(it.absolutePath, it.isDirectory) }
    }

    /** `.apk` files dragged from the OS file manager, or empty when no `.apk` is present. */
    fun droppedApks(transferable: Transferable): List<File> {
        if (!transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) return emptyList()
        val files = runCatching { transferable.getTransferData(DataFlavor.javaFileListFlavor) as List<*> }.getOrNull().orEmpty()
        return files.filterIsInstance<File>().filter { it.isFile && it.name.endsWith(".apk", ignoreCase = true) }
    }

    fun open(folder: String) {
        Thread { runCatching { Desktop.getDesktop().open(File(folder)) } }.start()
    }
}
