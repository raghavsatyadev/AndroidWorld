package io.github.raghavsatyadev.androidworld.desktop.ui.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyCheckbox
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.di.DeviceControlsModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.DeepLinkLauncherIntent
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.DeepLinkLauncherState
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.HandlersState
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.LaunchBanner
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.LinkHandlers
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.RecentDeviceLink

/** Opens any URI on the device the way a tapped link would, and keeps a history of what was opened. */
@Composable
fun LinkLauncherScreen(controls: DeviceControlsModule) {
    val eligible by controls.eligible.collectAsState()
    val state by controls.links.state.collectAsState()
    LinkLauncherScreenContent(
        eligible = eligible,
        state = state,
        onIntent = controls.links::handle,
        onCopy = controls.copy,
    )
}

/** Stateless deep-link launcher and history screen. */
@Composable
fun LinkLauncherScreenContent(
    eligible: Boolean,
    state: DeepLinkLauncherState,
    onIntent: (DeepLinkLauncherIntent) -> Unit,
    onCopy: (String, String) -> Unit,
) {
    if (!eligible) return NoDevice()
    ControlsPage {
        SectionCard("Open a link") {
            LinkForm(state, onIntent)
            HandlersLine(state)
            ResultBanner(state, onIntent, onCopy)
            CommandPreview(state, onIntent, onCopy)
        }
        LinkHistory(state, onIntent)
    }
}

@Preview(name = "Links Light", widthDp = 1040, heightDp = 820)
@Composable
private fun LinkLauncherScreenLightPreview() {
    LinkLauncherScreenPreview(dark = false)
}

@Preview(name = "Links Dark", widthDp = 1040, heightDp = 820)
@Composable
private fun LinkLauncherScreenDarkPreview() {
    LinkLauncherScreenPreview(dark = true)
}

@Composable
private fun LinkLauncherScreenPreview(dark: Boolean) {
    PreviewSurface(dark = dark) {
        LinkLauncherScreenContent(
            eligible = true,
            state = DeepLinkLauncherState(
                serial = PreviewFixtures.pixelSerial,
                uri = "myapp://product/42?ref=home",
                packageName = "com.example.shop.debug",
                coldStart = true,
                handlers = HandlersState.Ready(
                    LinkHandlers.OpensDirectly(
                        handler = "com.example.shop.debug/.ProductActivity",
                        matches = listOf("com.example.shop.debug/.ProductActivity"),
                    ),
                ),
                preview = "adb -s emulator-5554 shell am start -S -a android.intent.action.VIEW -d \"myapp://product/42?ref=home\" com.example.shop.debug",
                terminalCommand = "adb -s emulator-5554 shell am start -S -a android.intent.action.VIEW -d \"myapp://product/42?ref=home\" com.example.shop.debug",
                history = listOf(
                    RecentDeviceLink("myapp://product/42?ref=home", "com.example.shop.debug", 1_764_410_000_000L, "com.example.shop.debug"),
                    RecentDeviceLink("https://shop.example.com/cart", "", 1_764_390_000_000L, "com.example.shop.debug"),
                ),
            ),
            onIntent = {},
            onCopy = { _, _ -> },
        )
    }
}

@Composable
private fun LinkForm(state: DeepLinkLauncherState, onIntent: (DeepLinkLauncherIntent) -> Unit) {
    val open = { onIntent(DeepLinkLauncherIntent.Open) }
    val uriError = state.uri.isNotBlank() && !state.uriValid
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EnergyTextField(
            value = state.uri,
            onValueChange = { onIntent(DeepLinkLauncherIntent.EditUri(it)) },
            placeholder = "myapp://screen/42 or https://example.com/path",
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
            hue = if (uriError) EnergyHue.Coral else EnergyHue.Cobalt,
            modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { e ->
                if (e.type == KeyEventType.KeyDown && (e.key == Key.Enter || e.key == Key.NumPadEnter) && state.canOpen) {
                    open()
                    true
                } else false
            },
        )
        if (uriError) {
            Text("A link needs a scheme, like https:// or myapp://", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        EnergyTextField(
            value = state.packageName,
            onValueChange = { onIntent(DeepLinkLauncherIntent.EditPackage(it)) },
            placeholder = "Only in app (optional, e.g. com.example.app)",
            singleLine = true,
            hue = EnergyHue.Cobalt,
            modifier = Modifier.width(320.dp),
        )
        Row(
            Modifier.clip(MaterialTheme.shapes.small)
                .toggleable(value = state.coldStart, role = Role.Checkbox) { onIntent(DeepLinkLauncherIntent.SetColdStart(it)) }
                .heightIn(min = 44.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EnergyCheckbox(checked = state.coldStart, onCheckedChange = { onIntent(DeepLinkLauncherIntent.SetColdStart(it)) }, hue = EnergyHue.Cobalt)
            Text("Cold start (stop the app first)")
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
            EnergyButton(onClick = open, enabled = state.canOpen, hue = EnergyHue.Cobalt) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (state.launch.busy) "Opening…" else "Open on device")
            }
        }
    }
}

@Composable
private fun ResultBanner(
    state: DeepLinkLauncherState,
    onIntent: (DeepLinkLauncherIntent) -> Unit,
    copy: (String, String) -> Unit,
) {
    val launch = state.launch
    val banner = remember(launch, state.serial, state.packages) {
        val result = launch.result
        val request = launch.request
        val serial = state.serial
        if (result == null || request == null || serial == null) null
        else LaunchBanner.of(result, serial, request.uri, request.packageName, launch.coldStart, state::label)
    }
    AnimatedVisibility(banner != null, enter = reveal(), exit = conceal()) {
        banner?.let { BannerCard(it, state::label, onIntent, copy) }
    }
}

@Composable
private fun CommandPreview(
    state: DeepLinkLauncherState,
    onIntent: (DeepLinkLauncherIntent) -> Unit,
    copy: (String, String) -> Unit,
) {
    if (state.preview.isBlank()) return
    GlassPanel(
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                state.preview,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.weight(1f).padding(vertical = 6.dp),
            )
            EnergyGhostButton(onClick = { onIntent(DeepLinkLauncherIntent.SetCommandExpanded(!state.commandExpanded)) }) {
                Text(if (state.commandExpanded) "One line" else "Expand")
            }
            AnimatedVisibility(state.terminalCommand.isNotBlank(), enter = reveal(), exit = conceal()) {
                EnergyGhostButton(onClick = { copy(state.terminalCommand, "Command copied") }) {
                    Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                }
            }
        }
    }
}
