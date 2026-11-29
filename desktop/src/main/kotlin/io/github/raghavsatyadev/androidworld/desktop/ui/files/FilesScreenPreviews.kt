package io.github.raghavsatyadev.androidworld.desktop.ui.files

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.files.FileBrowserMessage
import io.github.raghavsatyadev.androidworld.core.application.files.FileBrowserState
import io.github.raghavsatyadev.androidworld.core.domain.files.FileScope
import io.github.raghavsatyadev.androidworld.core.domain.files.RemoteEntry
import io.github.raghavsatyadev.androidworld.core.domain.files.RemoteEntryType
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleFilesState = FileBrowserState(
    serial = "emulator-5554",
    scope = FileScope.Device,
    path = "/sdcard/Download",
    pullFolder = "C:\\Users\\Raghav\\Downloads\\AndroidWorld",
    selected = setOf("ui-dump.xml"),
    message = FileBrowserMessage("Pulled 2 items to C:\\Users\\Raghav\\Downloads\\AndroidWorld", isError = false, revealPath = "C:\\Users\\Raghav\\Downloads\\AndroidWorld"),
    entries = listOf(
        RemoteEntry("Screenshots", RemoteEntryType.Directory, "drwxrwx--x", "root", "sdcard_rw", null, "2026-11-29 11:05"),
        RemoteEntry("ui-dump.xml", RemoteEntryType.File, "-rw-rw----", "root", "sdcard_rw", 48_120L, "2026-11-29 14:22"),
        RemoteEntry("recording-01.mp4", RemoteEntryType.File, "-rw-rw----", "root", "sdcard_rw", 4_820_912L, "2026-11-28 19:40"),
        RemoteEntry("latest-apk", RemoteEntryType.Link, "lrwxrwxrwx", "root", "sdcard_rw", null, "2026-11-27 08:15", linkTarget = "/data/local/tmp/app-debug.apk"),
    ),
)

@Preview(name = "Files Light", widthDp = 1100, heightDp = 760)
@Composable
fun FilesScreenLightPreview() {
    PreviewSurface(dark = false) {
        FilesScreenContent(state = sampleFilesState, onIntent = {})
    }
}

@Preview(name = "Files Dark", widthDp = 1100, heightDp = 760)
@Composable
fun FilesScreenDarkPreview() {
    PreviewSurface(dark = true) {
        FilesScreenContent(state = sampleFilesState, onIntent = {})
    }
}
