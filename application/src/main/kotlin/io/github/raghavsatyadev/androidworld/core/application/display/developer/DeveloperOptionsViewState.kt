package io.github.raghavsatyadev.androidworld.core.application.display.developer

import io.github.raghavsatyadev.androidworld.core.application.display.QuickToggleFieldState

/** The Developer-options switches of the Quick toggles section, in display order. */
enum class DeveloperToggle {
    StayAwake,
    DontKeepActivities,
    ShowViewUpdates,
    ShowSurfaceUpdates,
    ShowRefreshRate,
    ForceRtl,
    ShowAnrBackground,
    StrictModeVisual,
    VerifyAppsOverUsb,
    ForceResizableActivities,
}

/**
 * State of [DeveloperOptionsViewModel]: one field per [DeveloperToggle], the animation scale (Float, 1 =
 * normal), the screen timeout (ms) and the background process limit ([io.github.raghavsatyadev.androidworld.core.domain.display.developer.BackgroundProcessLimit.STANDARD] when not overridden).
 */
data class DeveloperOptionsViewState(
    val toggles: Map<DeveloperToggle, QuickToggleFieldState<Boolean>> =
        DeveloperToggle.entries.associateWith { QuickToggleFieldState.Loading },
    val animationScale: QuickToggleFieldState<Float> = QuickToggleFieldState.Loading,
    val screenTimeoutMs: QuickToggleFieldState<Int> = QuickToggleFieldState.Loading,
    val processLimit: QuickToggleFieldState<Int> = QuickToggleFieldState.Loading,
)

sealed interface DeveloperOptionsIntent {
    data class SetToggle(val toggle: DeveloperToggle, val enabled: Boolean) : DeveloperOptionsIntent

    data class SetAnimationScale(val scale: Float) : DeveloperOptionsIntent

    data class SetScreenTimeout(val timeoutMs: Int) : DeveloperOptionsIntent

    data class SetProcessLimit(val limit: Int) : DeveloperOptionsIntent

    data object Refresh : DeveloperOptionsIntent
}
