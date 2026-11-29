package io.github.raghavsatyadev.androidworld.desktop.ui.mirror

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingPresentationState
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingViewState
import io.github.raghavsatyadev.androidworld.core.domain.devicecontext.ControlPolicy
import io.github.raghavsatyadev.androidworld.desktop.mirror.ShareOptions
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleRecordingState = RecordingViewState(
    controlPolicy = ControlPolicy.Enabled,
    presentationState = RecordingPresentationState.Recording,
    elapsedLabel = "00:18",
)

@Preview(name = "Mirror Light", widthDp = 1120, heightDp = 820)
@Composable
fun MirrorScreenLightPreview() {
    PreviewSurface(dark = false) {
        MirrorScreenContent(
            serial = PreviewFixtures.phoneSerial.value,
            running = true,
            frame = PreviewFixtures.sampleScreenBitmap,
            error = null,
            missingTool = null,
            updateWarning = null,
            options = ShareOptions(maxSize = 1280, maxFps = 60, bitRate = 8_000_000),
            auto = true,
            recordingState = sampleRecordingState,
            onToggleShare = {},
            onKey = {},
            onTouch = { _, _, _, _, _ -> },
            onRecordingIntent = {},
            onAuto = {},
            onOptions = {},
            onSnapshot = {},
            onRotate = {},
        )
    }
}

@Preview(name = "Mirror Dark", widthDp = 1120, heightDp = 820)
@Composable
fun MirrorScreenDarkPreview() {
    PreviewSurface(dark = true) {
        MirrorScreenContent(
            serial = PreviewFixtures.phoneSerial.value,
            running = true,
            frame = PreviewFixtures.sampleScreenBitmap,
            error = null,
            missingTool = null,
            updateWarning = null,
            options = ShareOptions(maxSize = 1280, maxFps = 60, bitRate = 8_000_000),
            auto = true,
            recordingState = sampleRecordingState,
            onToggleShare = {},
            onKey = {},
            onTouch = { _, _, _, _, _ -> },
            onRecordingIntent = {},
            onAuto = {},
            onOptions = {},
            onSnapshot = {},
            onRotate = {},
        )
    }
}
