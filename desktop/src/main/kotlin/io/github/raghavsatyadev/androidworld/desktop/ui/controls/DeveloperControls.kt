package io.github.raghavsatyadev.androidworld.desktop.ui.controls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.desktop.di.DeviceControlsModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.core.application.display.QuickToggleFieldState
import io.github.raghavsatyadev.androidworld.core.application.display.developer.DeveloperOptionsIntent
import io.github.raghavsatyadev.androidworld.core.application.display.developer.DeveloperOptionsViewState
import io.github.raghavsatyadev.androidworld.core.application.display.developer.DeveloperToggle
import io.github.raghavsatyadev.androidworld.core.application.display.valueOrNull
import io.github.raghavsatyadev.androidworld.core.domain.display.developer.BackgroundProcessLimit

/** Developer options that are useful while testing an app's lifecycle and rendering. */
@Composable
fun DeveloperScreen(controls: DeviceControlsModule) {
    val eligible by controls.eligible.collectAsState()
    val state by controls.developer.state.collectAsState()
    DeveloperScreenContent(
        eligible = eligible,
        state = state,
        onIntent = controls.developer::handle,
    )
}

/** Stateless developer options controls page. */
@Composable
fun DeveloperScreenContent(
    eligible: Boolean,
    state: DeveloperOptionsViewState,
    onIntent: (DeveloperOptionsIntent) -> Unit,
) {
    if (!eligible) return NoDevice()
    ControlsPage {
        SectionCard("Developer options", trailing = { RefreshButton { onIntent(DeveloperOptionsIntent.Refresh) } }) {
            DEVELOPER_TOGGLES.forEach { (toggle, label, description) ->
                FieldSwitch(
                    label, state.toggles[toggle] ?: QuickToggleFieldState.Loading,
                    { onIntent(DeveloperOptionsIntent.SetToggle(toggle, it)) },
                    description = description,
                )
            }
        }
        SectionCard("Background process limit") {
            Caption("Fewer background processes shows how an app recovers after it is killed.")
            val field = state.processLimit
            ChoiceGroup(
                options = BackgroundProcessLimit.PRESETS,
                selected = field.valueOrNull(),
                label = { if (it < 0) "Standard" else it.toString() },
                onSelect = { onIntent(DeveloperOptionsIntent.SetProcessLimit(it)) },
                enabled = field !is QuickToggleFieldState.Loading && field !is QuickToggleFieldState.Applying,
            )
            field.valueOrNull()?.let { Caption(BackgroundProcessLimit.label(it)) }
            FieldError(field)
        }
    }
}

@Preview(name = "Developer Light", widthDp = 1040, heightDp = 760)
@Composable
private fun DeveloperScreenLightPreview() {
    DeveloperScreenPreview(dark = false)
}

@Preview(name = "Developer Dark", widthDp = 1040, heightDp = 760)
@Composable
private fun DeveloperScreenDarkPreview() {
    DeveloperScreenPreview(dark = true)
}

@Composable
private fun DeveloperScreenPreview(dark: Boolean) {
    PreviewSurface(dark = dark) {
        DeveloperScreenContent(
            eligible = true,
            state = DeveloperOptionsViewState(
                toggles = mapOf(
                    DeveloperToggle.StayAwake to QuickToggleFieldState.Idle(true),
                    DeveloperToggle.DontKeepActivities to QuickToggleFieldState.Idle(false),
                    DeveloperToggle.ShowViewUpdates to QuickToggleFieldState.Idle(false),
                    DeveloperToggle.ShowSurfaceUpdates to QuickToggleFieldState.Idle(false),
                ),
                processLimit = QuickToggleFieldState.Idle(BackgroundProcessLimit.STANDARD),
            ),
            onIntent = {},
        )
    }
}

private val DEVELOPER_TOGGLES = listOf(
    Triple(DeveloperToggle.StayAwake, "Stay awake", "The screen stays on while charging."),
    Triple(DeveloperToggle.DontKeepActivities, "Don't keep activities", "Destroys every activity as soon as you leave it."),
    Triple(DeveloperToggle.ShowViewUpdates, "Show view updates", "Flashes views when they redraw."),
    Triple(DeveloperToggle.ShowSurfaceUpdates, "Show surface updates", "Flashes whole windows when they update."),
)
