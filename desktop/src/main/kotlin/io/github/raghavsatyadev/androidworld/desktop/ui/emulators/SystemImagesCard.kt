package io.github.raghavsatyadev.androidworld.desktop.ui.emulators

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyOpenRing
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesIntent
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesState
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesViewModel
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImage
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.appkit.components.IconTooltip
import io.github.raghavsatyadev.androidworld.desktop.ui.components.SectionCard
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.Caption
import io.github.raghavsatyadev.androidworld.desktop.ui.controls.RefreshButton

/**
 * System images summary card on the Emulators screen: lists installed images with prominent OS/service/ABI
 * badges and opens the full-screen catalog to browse, filter, sort, and download new images.
 */
@Composable
fun SystemImagesCard(vm: SystemImagesViewModel, onBrowseCatalog: () -> Unit = {}) {
    val state by vm.state.collectAsState()
    LaunchedEffect(vm) { vm.handle(SystemImagesIntent.Load) }
    SystemImagesCardContent(state = state, onIntent = vm::handle, onBrowseCatalog = onBrowseCatalog)
}

/** Stateless system images card. */
@Composable
fun SystemImagesCardContent(
    state: SystemImagesState,
    onIntent: (SystemImagesIntent) -> Unit,
    onBrowseCatalog: () -> Unit = {},
) {
    if (state.cliMissing) {
        SectionCard("System images") {
            Caption(
                "System images need Google's android CLI and an Android SDK. Set ANDROID_HOME or ANDROID_SDK_ROOT to your SDK folder and restart AndroidWorld.",
            )
        }
        return
    }

    SectionCard(
        "System images",
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EnergySecondaryButton(onClick = onBrowseCatalog, hue = EnergyHue.Emerald) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    val availableCount = state.downloadable.size
                    Text(if (state.loaded && availableCount > 0) "Download image ($availableCount)" else "Download image")
                }
                RefreshButton { onIntent(SystemImagesIntent.Refresh) }
            }
        },
    ) {
        ImageMessageBanner(state.message) { onIntent(SystemImagesIntent.DismissMessage) }
        ImageRunningTaskRow(state.task) { onIntent(SystemImagesIntent.Cancel) }
        if (state.loading && !state.loaded) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EnergyOpenRing(hue = EnergyHue.Emerald, size = 26.dp)
                Caption("Reading system images from the android CLI…")
            }
        } else {
            InstalledSection(
                installed = state.installed,
                hostAbis = state.hostAbis,
                taskRunning = state.task != null,
                onRemove = { onIntent(SystemImagesIntent.Remove(it)) },
            )
        }
    }
}

@Composable
private fun InstalledSection(
    installed: List<SystemImage>,
    hostAbis: Set<String>,
    taskRunning: Boolean,
    onRemove: (SystemImage) -> Unit,
) {
    Text("Installed (${installed.size})", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
    if (installed.isEmpty()) {
        Caption("None installed yet. Click Download image to browse and install one.")
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            installed.forEach { image ->
                key(image.path) {
                    SystemImageRow(
                        image = image,
                        hostAbis = hostAbis,
                    ) {
                        IconTooltip("Delete system image") {
                            EnergyIconButton(
                                onClick = { onRemove(image) },
                                enabled = !taskRunning,
                                hue = EnergyHue.Coral,
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun SystemImagesCardPreviewDark() {
    PreviewSurface(dark = true) {
        Column(Modifier.padding(16.dp)) {
            SystemImagesCardContent(
                state = sampleSystemImagesState(),
                onIntent = {},
                onBrowseCatalog = {},
            )
        }
    }
}

@Preview
@Composable
private fun SystemImagesCardPreviewLight() {
    PreviewSurface(dark = false) {
        Column(Modifier.padding(16.dp)) {
            SystemImagesCardContent(
                state = sampleSystemImagesState(),
                onIntent = {},
                onBrowseCatalog = {},
            )
        }
    }
}
