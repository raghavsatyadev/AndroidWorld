package io.github.raghavsatyadev.androidworld.desktop.ui.emulators

import androidx.compose.foundation.layout.Box
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.components.IconTooltip

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import io.github.raghavsatyadev.appkit.energy.EnergySwitch
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.di.EmulatorsModule
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.Caption
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.ControlsPage
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.RefreshButton
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.ContainerSwitch
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.conceal
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.reveal
import io.github.raghavsatyadev.androidworld.core.application.emulator.EmulatorMessage
import io.github.raghavsatyadev.androidworld.core.application.emulator.EmulatorsIntent
import io.github.raghavsatyadev.androidworld.core.application.emulator.EmulatorsState
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesIntent
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesState
import io.github.raghavsatyadev.androidworld.core.domain.emulator.Avd
import io.github.raghavsatyadev.androidworld.core.domain.emulator.AvdStatus
import io.github.raghavsatyadev.androidworld.core.domain.emulator.FormFactor
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImage
import io.github.raghavsatyadev.androidworld.desktop.ui.motion.sharedContainer

/** Every AVD on this computer: start, stop, use, create and delete them through the `android` CLI. */
@Composable
fun EmulatorsScreen(module: EmulatorsModule) {
    val vm = module.emulators
    val state by vm.state.collectAsState()
    val selected by module.selectedSerial.collectAsState()
    val systemImagesState by module.systemImages.state.collectAsState()
    DisposableEffect(vm) {
        vm.handle(EmulatorsIntent.SetVisible(true))
        onDispose { vm.handle(EmulatorsIntent.SetVisible(false)) }
    }
    LaunchedEffect(module.systemImages) {
        module.systemImages.handle(SystemImagesIntent.Load)
    }
    EmulatorsScreenContent(
        state = state,
        selectedSerial = selected,
        systemImages = systemImagesState,
        onIntent = vm::handle,
        onUseAvd = module::use,
        onSystemImagesIntent = module.systemImages::handle,
    )
}

/** Stateless AVD management and system-image installation screen. */
@Composable
fun EmulatorsScreenContent(
    state: EmulatorsState,
    selectedSerial: String?,
    systemImages: SystemImagesState,
    onIntent: (EmulatorsIntent) -> Unit,
    onUseAvd: (Avd) -> Unit,
    onSystemImagesIntent: (SystemImagesIntent) -> Unit,
) {
    if (state.cliMissing) {
        return EmptyState(
            "Google's android CLI isn't installed, so emulators can't be managed here. Install it from developer.android.com/tools/agents.",
            icon = Icons.Filled.ErrorOutline,
        )
    }
    var showImageCatalog by rememberSaveable { mutableStateOf(false) }
    // The system images card grows into the full catalog and shrinks back.
    ContainerSwitch(showImageCatalog, contentKey = { it }) { catalog ->
        if (catalog) {
            Box(Modifier.sharedContainer(IMAGE_CATALOG_KEY)) {
                SystemImagesCatalogScreen(
                    state = systemImages,
                    onIntent = onSystemImagesIntent,
                    onBack = { showImageCatalog = false },
                )
            }
        } else {
            EmulatorsOverview(state, selectedSerial, systemImages, onIntent, onUseAvd, onSystemImagesIntent) {
                showImageCatalog = true
            }
        }
    }
}

private const val IMAGE_CATALOG_KEY = "image-catalog"

@Composable
private fun EmulatorsOverview(
    state: EmulatorsState,
    selectedSerial: String?,
    systemImages: SystemImagesState,
    onIntent: (EmulatorsIntent) -> Unit,
    onUseAvd: (Avd) -> Unit,
    onSystemImagesIntent: (SystemImagesIntent) -> Unit,
    onBrowseCatalog: () -> Unit,
) {
    ControlsPage {
        MessageBanner(state.message) { onIntent(EmulatorsIntent.DismissMessage) }
        SectionCard(
            "Virtual devices",
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .toggleable(
                                value = state.headless,
                                role = Role.Switch,
                                onValueChange = { onIntent(EmulatorsIntent.SetHeadless(it)) },
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Without a window", style = MaterialTheme.typography.labelLarge)
                        EnergySwitch(checked = state.headless, onCheckedChange = null, hue = EnergyHue.Emerald)
                    }
                    RefreshButton { onIntent(EmulatorsIntent.Refresh) }
                }
            },
        ) {
            AvdList(state, selectedSerial, onIntent, onUseAvd)
        }
        CreateCard(state, systemImages.installed, onIntent)
        Box(Modifier.sharedContainer(IMAGE_CATALOG_KEY)) {
            SystemImagesCardContent(
                state = systemImages,
                onIntent = onSystemImagesIntent,
                onBrowseCatalog = onBrowseCatalog,
            )
        }
    }
}

@Preview(name = "Emulators Light", widthDp = 1040, heightDp = 1080)
@Composable
private fun EmulatorsScreenLightPreview() {
    EmulatorsScreenPreview(dark = false)
}

@Preview(name = "Emulators Dark", widthDp = 1040, heightDp = 1080)
@Composable
private fun EmulatorsScreenDarkPreview() {
    EmulatorsScreenPreview(dark = true)
}

@Composable
private fun EmulatorsScreenPreview(dark: Boolean) {
    val installedImage = SystemImage(
        path = "system-images;android-35;google_apis_playstore;arm64-v8a",
        apiLevel = "35",
        extension = null,
        tag = "google_apis_playstore",
        abi = "arm64-v8a",
        version = "9",
        description = "Google Play ARM 64 v8a System Image",
        installed = true,
    )
    val availableImage = SystemImage(
        path = "system-images;android-36;google_apis;x86_64",
        apiLevel = "36",
        extension = null,
        tag = "google_apis",
        abi = "x86_64",
        version = "2",
        description = "Google APIs Intel x86_64 Atom System Image",
        installed = false,
    )
    PreviewSurface(dark = dark) {
        EmulatorsScreenContent(
            state = EmulatorsState(
                loading = false,
                headless = true,
                avds = listOf(
                    Avd("Pixel_9_Pro_API_35", "Pixel 9 Pro API 35", "android-35", AvdStatus.Online, "emulator-5554", FormFactor.Phone, "pixel_9_pro"),
                    Avd("Pixel_Tablet_API_35", "Pixel Tablet API 35", "android-35", AvdStatus.Offline, null, FormFactor.Tablet, "pixel_tablet"),
                ),
                profiles = listOf("pixel_9_pro", "pixel_tablet", "tv_4k"),
                message = EmulatorMessage("Started Pixel 9 Pro API 35 headlessly on emulator-5554.", isError = false),
            ),
            selectedSerial = "emulator-5554",
            systemImages = SystemImagesState(
                loading = false,
                loaded = true,
                images = listOf(installedImage, availableImage),
                hostAbis = setOf("arm64-v8a", "x86_64"),
            ),
            onIntent = {},
            onUseAvd = {},
            onSystemImagesIntent = {},
        )
    }
}

@Composable
private fun AvdList(state: EmulatorsState, selected: String?, onIntent: (EmulatorsIntent) -> Unit, onUseAvd: (Avd) -> Unit) {
    when {
        state.loading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EnergyOpenRing(hue = EnergyHue.Emerald, size = 26.dp)
            Caption("Reading virtual devices…")
        }
        state.avds.isEmpty() -> Caption("No virtual devices yet. Create one below.")
        else -> Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption(
                if (state.headless) "Emulators start without a window; use Screen to see and control one."
                else "Emulators start in their own window.",
            )
            state.avds.forEach { avd ->
                key(avd.id) {
                    AvdRow(
                        avd = avd,
                        busy = state.busy[avd.id],
                        inUse = avd.serial != null && avd.serial == selected,
                        onIntent = onIntent,
                        onUse = { onUseAvd(avd) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateCard(state: EmulatorsState, installed: List<SystemImage>, onIntent: (EmulatorsIntent) -> Unit) {
    var profile by rememberSaveable { mutableStateOf<String?>(null) }
    var image by remember { mutableStateOf<SystemImage?>(null) }
    val selectedImage = image?.takeIf { it in installed }
    val creating = state.creating
    SectionCard("New virtual device") {
        Caption("Pick a device shape and, optionally, an installed system image. Without one, the android CLI picks an image and may download it.")
        if (state.profiles.isEmpty()) {
            val profilesError = state.profilesError
            if (profilesError != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(profilesError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    EnergyGhostButton(onClick = { onIntent(EmulatorsIntent.RetryProfiles) }) { Text("Retry") }
                }
            } else {
                Caption("Reading the device shapes the android CLI offers…")
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.profiles.forEach { option ->
                    EnergyChip(
                        selected = option == (creating ?: profile),
                        onClick = { profile = option },
                        hue = EnergyHue.Emerald,
                        label = { Text(profileLabel(option)) },
                        leadingIcon = { Icon(formFactorIcon(profileFormFactor(option)), null, Modifier.size(16.dp)) },
                        enabled = creating == null,
                    )
                }
            }
        }
        if (installed.isNotEmpty()) {
            Caption("System image")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EnergyChip(
                    selected = selectedImage == null,
                    onClick = { image = null },
                    hue = EnergyHue.Emerald,
                    label = { Text("Pick for me") },
                    enabled = creating == null,
                )
                installed.forEach { item ->
                    EnergyChip(
                        selected = selectedImage == item,
                        onClick = { image = item },
                        hue = EnergyHue.Emerald,
                        label = { Text("${item.osVersionLabel} (${item.apiLabel}) · ${item.services.label} · ${item.abi}") },
                        enabled = creating == null,
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EnergyButton(
                onClick = { profile?.let { onIntent(EmulatorsIntent.Create(it, selectedImage)) } },
                enabled = profile != null && creating == null,
                hue = EnergyHue.Emerald,
            ) {
                Icon(Icons.Filled.Add, null, Modifier.padding(end = 8.dp).size(18.dp))
                Text("Create")
            }
            AnimatedVisibility(creating != null, enter = reveal(), exit = conceal()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EnergyOpenRing(hue = EnergyHue.Emerald, size = 22.dp)
                    Caption("Creating a ${profileLabel(creating.orEmpty()).lowercase()} (may download a system image)…")
                    EnergySecondaryButton(onClick = { onIntent(EmulatorsIntent.CancelCreate) }, hue = EnergyHue.Coral) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

/** The outcome of the last action, toned by whether it worked. */
@Composable
private fun MessageBanner(message: EmulatorMessage?, onDismiss: () -> Unit) {
    AnimatedVisibility(message != null, enter = reveal(), exit = conceal()) {
        val shown = message ?: return@AnimatedVisibility
        val hue = if (shown.isError) EnergyHue.Coral else EnergyHue.Emerald
        GlassPanel(
            shape = MaterialTheme.shapes.large,
            hue = hue,
            glow = { 0.45f },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (shown.isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                    null,
                    tint = if (shown.isError) MaterialTheme.colorScheme.error else LocalSemanticColors.current.emerald.accent,
                )
                Text(shown.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                IconTooltip("Dismiss") {
                    EnergyIconButton(onClick = onDismiss, hue = hue) { Icon(Icons.Filled.Close, "Dismiss") }
                }
            }
        }
    }
}

private fun profileLabel(profile: String): String =
    profile.split('_').joinToString(" ").replaceFirstChar { it.uppercase() }

private fun profileFormFactor(profile: String) = when {
    "tablet" in profile -> FormFactor.Tablet
    "desktop" in profile -> FormFactor.Desktop
    else -> FormFactor.Phone
}
