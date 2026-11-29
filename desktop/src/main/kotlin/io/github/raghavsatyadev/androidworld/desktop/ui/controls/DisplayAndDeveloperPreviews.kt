package io.github.raghavsatyadev.androidworld.desktop.ui.controls

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.display.QuickToggleFieldState
import io.github.raghavsatyadev.androidworld.core.application.display.QuickTogglesViewState
import io.github.raghavsatyadev.androidworld.core.application.display.density.DensityViewState
import io.github.raghavsatyadev.androidworld.core.application.display.developer.DeveloperOptionsViewState
import io.github.raghavsatyadev.androidworld.core.application.display.developer.DeveloperToggle
import io.github.raghavsatyadev.androidworld.core.application.display.toggles.DeviceSettingToggle
import io.github.raghavsatyadev.androidworld.core.application.display.toggles.DeviceSettingTogglesViewState
import io.github.raghavsatyadev.androidworld.core.domain.display.AnimationsSummary
import io.github.raghavsatyadev.androidworld.core.domain.display.TalkBackProfile
import io.github.raghavsatyadev.androidworld.core.domain.display.density.DensityReading
import io.github.raghavsatyadev.androidworld.core.domain.display.developer.BackgroundProcessLimit
import io.github.raghavsatyadev.androidworld.core.domain.display.fontscale.FontScaleState
import io.github.raghavsatyadev.androidworld.core.domain.display.toggles.ScreenRotation
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private val sampleQuickToggles = QuickTogglesViewState(
    darkTheme = QuickToggleFieldState.Idle(true),
    showTouches = QuickToggleFieldState.Idle(true),
    animations = QuickToggleFieldState.Idle(AnimationsSummary.AllOff),
    talkBack = QuickToggleFieldState.Idle(false),
    talkBackProfile = TalkBackProfile.Google,
)

private val sampleSettingToggles = DeviceSettingTogglesViewState(
    toggles = mapOf(
        DeviceSettingToggle.ShowLayoutBounds to QuickToggleFieldState.Idle(true),
        DeviceSettingToggle.GpuOverdraw to QuickToggleFieldState.Idle(false),
        DeviceSettingToggle.GpuProfileBars to QuickToggleFieldState.Idle(false),
        DeviceSettingToggle.PointerLocation to QuickToggleFieldState.Idle(false),
        DeviceSettingToggle.BoldText to QuickToggleFieldState.Idle(false),
        DeviceSettingToggle.InvertColors to QuickToggleFieldState.Idle(false),
        DeviceSettingToggle.AirplaneMode to QuickToggleFieldState.Idle(false),
        DeviceSettingToggle.Wifi to QuickToggleFieldState.Idle(true),
        DeviceSettingToggle.MobileData to QuickToggleFieldState.Idle(true),
    ),
    rotation = QuickToggleFieldState.Idle(ScreenRotation.Portrait),
)

private val sampleFontScale = FontScaleState.Idle(1.15)
private val sampleDensity = DensityViewState.Idle(DensityReading(physicalDpi = 480, overrideDpi = 420))

private val sampleDeveloperState = DeveloperOptionsViewState(
    toggles = mapOf(
        DeveloperToggle.StayAwake to QuickToggleFieldState.Idle(true),
        DeveloperToggle.DontKeepActivities to QuickToggleFieldState.Idle(false),
        DeveloperToggle.ShowViewUpdates to QuickToggleFieldState.Idle(false),
        DeveloperToggle.ShowSurfaceUpdates to QuickToggleFieldState.Idle(false),
    ),
    processLimit = QuickToggleFieldState.Idle(BackgroundProcessLimit.STANDARD),
)

@Preview(name = "Display Light", widthDp = 1040, heightDp = 1280)
@Composable
fun DisplayScreenLightPreview() {
    PreviewSurface(dark = false) {
        DisplayScreenContent(
            eligible = true,
            quick = sampleQuickToggles,
            settings = sampleSettingToggles,
            font = sampleFontScale,
            density = sampleDensity,
            onQuickIntent = {},
            onSettingIntent = {},
            onFontIntent = {},
            onDensityIntent = {},
        )
    }
}

@Preview(name = "Display Dark", widthDp = 1040, heightDp = 1280)
@Composable
fun DisplayScreenDarkPreview() {
    PreviewSurface(dark = true) {
        DisplayScreenContent(
            eligible = true,
            quick = sampleQuickToggles,
            settings = sampleSettingToggles,
            font = sampleFontScale,
            density = sampleDensity,
            onQuickIntent = {},
            onSettingIntent = {},
            onFontIntent = {},
            onDensityIntent = {},
        )
    }
}

@Preview(name = "Developer Light", widthDp = 1040, heightDp = 760)
@Composable
fun DeveloperScreenLightPreview() {
    PreviewSurface(dark = false) {
        DeveloperScreenContent(
            eligible = true,
            state = sampleDeveloperState,
            onIntent = {},
        )
    }
}

@Preview(name = "Developer Dark", widthDp = 1040, heightDp = 760)
@Composable
fun DeveloperScreenDarkPreview() {
    PreviewSurface(dark = true) {
        DeveloperScreenContent(
            eligible = true,
            state = sampleDeveloperState,
            onIntent = {},
        )
    }
}
