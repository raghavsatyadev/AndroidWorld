package io.github.raghavsatyadev.androidworld.desktop.ui.emulator

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.emulator.screen.EmulatorScreenState
import io.github.raghavsatyadev.androidworld.core.application.emulator.screen.EmulatorScreenStatus
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.EmulatorFrame
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.EmulatorHardware
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.FoldPosture
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.ScreenRotation
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private fun sampleEmulatorFrame(width: Int = 360, height: Int = 760): EmulatorFrame {
    val bytes = ByteArray(width * height * 4)
    for (y in 0 until height) {
        val ratio = y.toFloat() / height
        val r = (24 + ratio * 20).toInt().toByte()
        val g = (42 + ratio * 95).toInt().toByte()
        val b = (68 + ratio * 75).toInt().toByte()
        for (x in 0 until width) {
            val offset = (y * width + x) * 4
            bytes[offset] = r
            bytes[offset + 1] = g
            bytes[offset + 2] = b
            bytes[offset + 3] = 0xFF.toByte()
        }
    }
    return EmulatorFrame(
        width = width,
        height = height,
        rgba = bytes,
        seq = 42,
        rotation = ScreenRotation.Portrait,
    )
}

private val sampleEmulatorState = EmulatorScreenState(
    serial = "emulator-5554",
    status = EmulatorScreenStatus.Streaming,
    frame = sampleEmulatorFrame(),
    hardware = EmulatorHardware(
        width = 1080,
        height = 2400,
        density = 420,
        postures = listOf(FoldPosture.Closed, FoldPosture.HalfOpened, FoldPosture.Opened),
        skinName = "pixel_9_pro",
    ),
    rotation = ScreenRotation.Portrait,
    posture = FoldPosture.Opened,
    framesPerSecond = 60,
)

@Preview(name = "Emulator Light", widthDp = 960, heightDp = 820)
@Composable
fun EmulatorScreenLightPreview() {
    PreviewSurface(dark = false) {
        EmulatorScreenContent(
            serial = "emulator-5554",
            state = sampleEmulatorState,
            skinLayout = null,
            skinBackground = null,
            showFrame = true,
            onToggleFrame = {},
            onIntent = {},
        )
    }
}

@Preview(name = "Emulator Dark", widthDp = 960, heightDp = 820)
@Composable
fun EmulatorScreenDarkPreview() {
    PreviewSurface(dark = true) {
        EmulatorScreenContent(
            serial = "emulator-5554",
            state = sampleEmulatorState,
            skinLayout = null,
            skinBackground = null,
            showFrame = false,
            onToggleFrame = {},
            onIntent = {},
        )
    }
}
