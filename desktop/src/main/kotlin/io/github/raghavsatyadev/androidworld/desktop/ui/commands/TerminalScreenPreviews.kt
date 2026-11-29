package io.github.raghavsatyadev.androidworld.desktop.ui.commands

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.commands.TerminalLine
import io.github.raghavsatyadev.androidworld.core.application.commands.TerminalState
import io.github.raghavsatyadev.androidworld.core.application.commands.TerminalStatus
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleTerminalState = TerminalState(
    serial = "emulator-5554",
    status = TerminalStatus.Ready,
    directory = "/sdcard/Download",
    lines = listOf(
        TerminalLine.Notice("Shell session opened on emulator-5554."),
        TerminalLine.Command("emulator-5554:/ \$", "cd /sdcard/Download && ls -la"),
        TerminalLine.Output("total 24"),
        TerminalLine.Output("drwxrwx--x 2 root sdcard_rw 4096 2026-11-29 10:12 ."),
        TerminalLine.Output("-rw-rw---- 1 root sdcard_rw 8420 2026-11-29 10:12 trace.json"),
        TerminalLine.Command("emulator-5554:/sdcard/Download \$", "getprop ro.build.version.release"),
        TerminalLine.Output("15"),
    ),
    input = "pm list packages -3",
)

@Preview(name = "Terminal Light", widthDp = 1100, heightDp = 760)
@Composable
fun TerminalScreenLightPreview() {
    PreviewSurface(dark = false) {
        TerminalScreenContent(state = sampleTerminalState, onIntent = {})
    }
}

@Preview(name = "Terminal Dark", widthDp = 1100, heightDp = 760)
@Composable
fun TerminalScreenDarkPreview() {
    PreviewSurface(dark = true) {
        TerminalScreenContent(state = sampleTerminalState, onIntent = {})
    }
}
