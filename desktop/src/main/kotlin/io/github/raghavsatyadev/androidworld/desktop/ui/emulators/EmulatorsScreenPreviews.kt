package io.github.raghavsatyadev.androidworld.desktop.ui.emulators

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.emulator.EmulatorMessage
import io.github.raghavsatyadev.androidworld.core.application.emulator.EmulatorsState
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesState
import io.github.raghavsatyadev.androidworld.core.domain.emulator.Avd
import io.github.raghavsatyadev.androidworld.core.domain.emulator.AvdStatus
import io.github.raghavsatyadev.androidworld.core.domain.emulator.FormFactor
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImage
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val installedImage = SystemImage(
    path = "system-images;android-35;google_apis_playstore;arm64-v8a",
    apiLevel = "35",
    extension = null,
    tag = "google_apis_playstore",
    abi = "arm64-v8a",
    version = "9",
    description = "Google Play ARM 64 v8a System Image",
    installed = true,
)

private val availableImage = SystemImage(
    path = "system-images;android-36;google_apis;x86_64",
    apiLevel = "36",
    extension = null,
    tag = "google_apis",
    abi = "x86_64",
    version = "2",
    description = "Google APIs Intel x86_64 Atom System Image",
    installed = false,
)

private val sampleEmulatorsState = EmulatorsState(
    loading = false,
    headless = true,
    avds = listOf(
        Avd(
            id = "Pixel_9_Pro_API_35",
            name = "Pixel 9 Pro API 35",
            apiLevel = "android-35",
            status = AvdStatus.Online,
            serial = "emulator-5554",
            formFactor = FormFactor.Phone,
            device = "pixel_9_pro",
        ),
        Avd(
            id = "Pixel_Tablet_API_35",
            name = "Pixel Tablet API 35",
            apiLevel = "android-35",
            status = AvdStatus.Offline,
            serial = null,
            formFactor = FormFactor.Tablet,
            device = "pixel_tablet",
        ),
    ),
    profiles = listOf("pixel_9_pro", "pixel_tablet", "tv_4k"),
    message = EmulatorMessage("Started Pixel 9 Pro API 35 headlessly on emulator-5554.", isError = false),
)

private val sampleSystemImagesState = SystemImagesState(
    loading = false,
    loaded = true,
    images = listOf(installedImage, availableImage),
    hostAbis = setOf("arm64-v8a", "x86_64"),
)

@Preview(name = "Emulators Light", widthDp = 1040, heightDp = 1080)
@Composable
fun EmulatorsScreenLightPreview() {
    PreviewSurface(dark = false) {
        EmulatorsScreenContent(
            state = sampleEmulatorsState,
            selectedSerial = "emulator-5554",
            systemImages = sampleSystemImagesState,
            onIntent = {},
            onUseAvd = {},
            onSystemImagesIntent = {},
        )
    }
}

@Preview(name = "Emulators Dark", widthDp = 1040, heightDp = 1080)
@Composable
fun EmulatorsScreenDarkPreview() {
    PreviewSurface(dark = true) {
        EmulatorsScreenContent(
            state = sampleEmulatorsState,
            selectedSerial = "emulator-5554",
            systemImages = sampleSystemImagesState,
            onIntent = {},
            onUseAvd = {},
            onSystemImagesIntent = {},
        )
    }
}
