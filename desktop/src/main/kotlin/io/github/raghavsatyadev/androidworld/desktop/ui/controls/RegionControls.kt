package io.github.raghavsatyadev.androidworld.desktop.ui.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import io.github.raghavsatyadev.androidworld.desktop.ui.components.desktopHover
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.di.DeviceControlsModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.fadeThrough
import io.github.raghavsatyadev.androidworld.core.application.locale.DeviceLocaleState
import io.github.raghavsatyadev.androidworld.core.application.locale.LocaleIntent
import io.github.raghavsatyadev.androidworld.core.application.locale.LocaleViewState
import io.github.raghavsatyadev.androidworld.core.application.locale.LocationIntent
import io.github.raghavsatyadev.androidworld.core.application.locale.LocationViewState
import io.github.raghavsatyadev.androidworld.core.domain.location.EmulatorLocationCommand
import io.github.raghavsatyadev.androidworld.core.domain.location.GeoPoint

/** Language & region, and the emulator's GPS location. */
@Composable
fun RegionScreen(controls: DeviceControlsModule) {
    val eligible by controls.eligible.collectAsState()
    val locale by controls.locale.state.collectAsState()
    val location by controls.location.state.collectAsState()
    RegionScreenContent(
        eligible = eligible,
        locale = locale,
        location = location,
        onLocaleIntent = controls.locale::handle,
        onLocationIntent = controls.location::handle,
    )
}

/** Stateless language, region, and emulator location controls page. */
@Composable
fun RegionScreenContent(
    eligible: Boolean,
    locale: LocaleViewState,
    location: LocationViewState,
    onLocaleIntent: (LocaleIntent) -> Unit,
    onLocationIntent: (LocationIntent) -> Unit,
) {
    if (!eligible) return NoDevice()
    ControlsPage {
        LocaleCard(locale, onLocaleIntent)
        LocationCard(location, onLocationIntent)
    }
}

@Preview(name = "Region Light", widthDp = 1040, heightDp = 960)
@Composable
private fun RegionScreenLightPreview() {
    RegionScreenPreview(dark = false)
}

@Preview(name = "Region Dark", widthDp = 1040, heightDp = 960)
@Composable
private fun RegionScreenDarkPreview() {
    RegionScreenPreview(dark = true)
}

@Composable
private fun RegionScreenPreview(dark: Boolean) {
    PreviewSurface(dark = dark) {
        RegionScreenContent(
            eligible = true,
            locale = LocaleViewState(
                locale = DeviceLocaleState(current = "ar-XB", original = "en-US"),
                loading = false,
            ),
            location = LocationViewState(
                emulator = true,
                current = "Tokyo" to GeoPoint.of(35.6762, 139.6503)!!,
            ),
            onLocaleIntent = {},
            onLocationIntent = {},
        )
    }
}

@Composable
private fun LocaleCard(state: LocaleViewState, onIntent: (LocaleIntent) -> Unit) {
    val busy = state.loading || state.applying != null
    SectionCard("Language", trailing = { RefreshButton { onIntent(LocaleIntent.Refresh) } }) {
        val current = state.locale
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                when {
                    state.applying != null -> "Switching to ${state.applying}…"
                    current == null -> "Reading…"
                    current.overridden -> "Now ${current.current} (was ${current.original})"
                    else -> "Now ${current.current}"
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            EnergySecondaryButton(onClick = { onIntent(LocaleIntent.Reset) }, enabled = !busy && current?.overridden == true, hue = EnergyHue.Cobalt) {
                Text("Reset to ${current?.original ?: "original"}")
            }
        }
        EnergyTextField(
            value = state.query,
            onValueChange = { onIntent(LocaleIntent.Search(it)) },
            placeholder = "Search languages and regions",
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            singleLine = true,
            hue = EnergyHue.Cobalt,
            modifier = Modifier.fillMaxWidth(),
        )
        Caption(if (state.searching) "Matches" else "Test locales: these catch truncation and right-to-left bugs.")
        AnimatedContent(state.rows, transitionSpec = fadeThrough(), contentKey = { rows -> rows.map { it.tag } }) { rows ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (rows.isEmpty()) Caption("No language matches “${state.query}”.")
                rows.forEach { row ->
                    val isCurrent = current?.current.equals(row.tag, ignoreCase = true)
                    GlassPanel(
                        shape = MaterialTheme.shapes.medium,
                        hue = if (isCurrent) EnergyHue.Cobalt else null,
                        glow = { if (isCurrent) 0.40f else 0f },
                        modifier = Modifier.fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .desktopHover(MaterialTheme.shapes.medium)
                            .selectable(selected = isCurrent, enabled = !busy, role = Role.RadioButton) {
                                onIntent(LocaleIntent.Apply(row.tag))
                            },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(row.tag, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleSmall)
                                Text(row.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (isCurrent) EnergyBadge(hue = EnergyHue.Cobalt) { Text("Current") }
                        }
                    }
                }
            }
        }
        ErrorText(state.error)
    }
}

@Composable
private fun LocationCard(state: LocationViewState, onIntent: (LocationIntent) -> Unit) {
    SectionCard("Location") {
        if (!state.emulator) {
            Caption("Setting a GPS fix works on emulators only; a phone uses its own location.")
            return@SectionCard
        }
        Text(
            state.current?.let { (name, point) -> "${name ?: "Custom"}: ${point.latitude}, ${point.longitude}" }
                ?: "No fix set in this session.",
            style = MaterialTheme.typography.titleMedium,
        )
        ChoiceGroup(
            options = EmulatorLocationCommand.cities.map { it.name },
            selected = state.current?.first,
            label = { it },
            onSelect = { onIntent(LocationIntent.Preset(it)) },
            enabled = !state.applying,
        )
        var latitude by rememberSaveable { mutableStateOf("") }
        var longitude by rememberSaveable { mutableStateOf("") }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.width(200.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EnergyTextField(
                    value = latitude,
                    onValueChange = { latitude = it },
                    placeholder = "Latitude",
                    singleLine = true,
                    hue = if (state.latitudeError != null) EnergyHue.Coral else EnergyHue.Cobalt,
                    modifier = Modifier.width(200.dp),
                )
                state.latitudeError?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
            }
            Column(Modifier.width(200.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EnergyTextField(
                    value = longitude,
                    onValueChange = { longitude = it },
                    placeholder = "Longitude",
                    singleLine = true,
                    hue = if (state.longitudeError != null) EnergyHue.Coral else EnergyHue.Cobalt,
                    modifier = Modifier.width(200.dp),
                )
                state.longitudeError?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error) }
            }
            EnergySecondaryButton(
                onClick = { onIntent(LocationIntent.Custom(latitude, longitude)) },
                enabled = !state.applying && latitude.isNotBlank() && longitude.isNotBlank(),
                hue = EnergyHue.Cobalt,
            ) { Text("Set") }
        }
    }
}
