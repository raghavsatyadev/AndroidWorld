package io.github.raghavsatyadev.androidworld.desktop.ui.emulator

import io.github.raghavsatyadev.appkit.components.IconTooltip

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.core.application.emulator.screen.EmulatorScreenIntent
import io.github.raghavsatyadev.androidworld.core.application.emulator.screen.EmulatorScreenState
import io.github.raghavsatyadev.androidworld.core.application.emulator.screen.EmulatorScreenStatus
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.EmulatorFrame
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.EmulatorHardware
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.EmulatorKeys
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.FoldPosture
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.ScreenRotation
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.SkinLayout
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.SkinMatcher
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Embedded screen view for running Android emulators over gRPC, with hardware skins,
 * orientation rotation, and foldable posture controls.
 */
@Composable
fun EmulatorScreen(graph: AppGraph) {
    val selected by graph.selectedDevice.state.collectAsState()
    val serial = (selected as? SelectedDeviceState.Online)?.device?.serial?.value
    if (serial == null || !serial.startsWith("emulator-")) {
        EmulatorScreenContent(
            serial = serial,
            state = EmulatorScreenState(),
            skinLayout = null,
            skinBackground = null,
            showFrame = true,
            onToggleFrame = {},
            onIntent = {},
        )
        return
    }

    val vm = graph.emulatorScreen.viewModel
    val state by vm.state.collectAsState()

    LaunchedEffect(serial) {
        vm.handle(EmulatorScreenIntent.Start(serial))
    }
    DisposableEffect(serial) {
        onDispose {
            vm.handle(EmulatorScreenIntent.Stop)
        }
    }

    var showFrame by remember { mutableStateOf(true) }

    val skins = graph.emulatorScreen.skins
    // Re-pick the skin when the frame's aspect changes (e.g. a foldable opening or closing).
    val frameAspectKey = state.frame?.let { f ->
        val a = maxOf(f.width, f.height).toFloat() / minOf(f.width, f.height).coerceAtLeast(1)
        (a * 20).roundToInt()
    }
    val skinPair by produceState<Pair<SkinLayout?, ImageBitmap?>>(
        initialValue = Pair(null, null),
        key1 = state.hardware,
        key2 = frameAspectKey,
    ) {
        val hw = state.hardware
        if (hw == null) {
            value = Pair(null, null)
            return@produceState
        }
        val f = state.frame
        withContext(Dispatchers.IO) {
            val layouts = skins.layouts()
            val name = SkinMatcher.pick(layouts, hw, f?.width ?: 0, f?.height ?: 0)
            val layout = name?.let { layouts[it] }
            val background = name?.let { skins.background(it) }
            value = Pair(layout, background)
        }
    }
    val (skinLayout, skinBackground) = skinPair

    var asciiHintShown by remember(serial) { mutableStateOf(false) }
    EmulatorScreenContent(
        serial = serial,
        state = state,
        skinLayout = skinLayout,
        skinBackground = skinBackground,
        showFrame = showFrame,
        onToggleFrame = { showFrame = !showFrame },
        onIntent = vm::handle,
        onUnsupportedChar = {
            if (!asciiHintShown) {
                asciiHintShown = true
                graph.toast("Only basic ASCII characters can be typed directly on the emulator screen.")
            }
        },
    )
}

/** Stateless embedded emulator screen viewer, controls, and foldable posture strip. */
@Composable
fun EmulatorScreenContent(
    serial: String?,
    state: EmulatorScreenState,
    skinLayout: SkinLayout?,
    skinBackground: ImageBitmap?,
    showFrame: Boolean,
    onToggleFrame: () -> Unit,
    onIntent: (EmulatorScreenIntent) -> Unit,
    onUnsupportedChar: () -> Unit = {},
) {
    if (serial == null) {
        EmptyState(
            "Pick an online device from the menu at the top right to share its screen.",
            icon = Icons.Filled.PhoneAndroid,
        )
        return
    }
    if (!serial.startsWith("emulator-")) {
        EmptyState(
            "The embedded screen works with emulators only. Use Share for phones.",
            icon = Icons.Filled.PhoneAndroid,
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTooltip("Back") {
                EnergyIconButton(onClick = { onIntent(EmulatorScreenIntent.Key(EmulatorKeys.BACK)) }, hue = EnergyHue.Aqua) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
            }
            IconTooltip("Home") {
                EnergyIconButton(onClick = { onIntent(EmulatorScreenIntent.Key(EmulatorKeys.HOME)) }, hue = EnergyHue.Aqua) {
                    Icon(Icons.Filled.Home, "Home")
                }
            }
            IconTooltip("Recent apps") {
                EnergyIconButton(onClick = { onIntent(EmulatorScreenIntent.Key(EmulatorKeys.RECENTS)) }, hue = EnergyHue.Aqua) {
                    Icon(Icons.Filled.Apps, "Recent apps")
                }
            }
            IconTooltip("Rotate left") {
                EnergyIconButton(onClick = { onIntent(EmulatorScreenIntent.RotateLeft) }, hue = EnergyHue.Aqua) {
                    Icon(Icons.Filled.RotateLeft, "Rotate left")
                }
            }
            IconTooltip("Rotate right") {
                EnergyIconButton(onClick = { onIntent(EmulatorScreenIntent.RotateRight) }, hue = EnergyHue.Aqua) {
                    Icon(Icons.Filled.RotateRight, "Rotate right")
                }
            }
            EnergyChip(
                selected = showFrame,
                onClick = onToggleFrame,
                hue = EnergyHue.Aqua,
                label = { Text("Frame") },
            )
            when (val status = state.status) {
                EmulatorScreenStatus.Idle -> {}
                EmulatorScreenStatus.Connecting -> Text(
                    "Connecting…",
                    style = MaterialTheme.typography.bodyMedium,
                )
                EmulatorScreenStatus.Streaming -> Text(
                    "${state.framesPerSecond} fps",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                )
                is EmulatorScreenStatus.Failed -> Text(
                    status.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        val hw = state.hardware
        if (hw?.foldable == true && hw.postures.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (posture in hw.postures) {
                    EnergyChip(
                        selected = state.posture == posture,
                        onClick = { onIntent(EmulatorScreenIntent.SetPosture(posture)) },
                        hue = EnergyHue.Aqua,
                        label = { Text(posture.label) },
                    )
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            val failed = state.status as? EmulatorScreenStatus.Failed
            when {
                state.frame != null -> {
                    EmulatorDeviceView(
                        frame = state.frame,
                        rotation = state.rotation,
                        skin = if (showFrame) skinLayout else null,
                        background = if (showFrame) skinBackground else null,
                        onPointer = { x, y, shown, pressed ->
                            if (failed == null) onIntent(EmulatorScreenIntent.Pointer(x, y, shown, pressed))
                        },
                        onKey = { if (failed == null) onIntent(it) },
                        onUnsupportedChar = onUnsupportedChar,
                    )
                    if (failed != null) {
                        Box(
                            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.72f)),
                        ) {
                            Column(
                                Modifier.fillMaxSize().padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(failed.message, color = MaterialTheme.colorScheme.inverseOnSurface, style = MaterialTheme.typography.bodyLarge)
                                EnergyButton(onClick = { onIntent(EmulatorScreenIntent.Start(serial)) }, hue = EnergyHue.Aqua) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
                state.status is EmulatorScreenStatus.Connecting -> EmptyState(
                    "Connecting to emulator…",
                    loading = true,
                )
                failed != null -> Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(failed.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyLarge)
                    EnergyButton(onClick = { onIntent(EmulatorScreenIntent.Start(serial)) }, hue = EnergyHue.Aqua) {
                        Text("Retry")
                    }
                }
                else -> EmptyState(
                    "Starting emulator screen…",
                    loading = true,
                )
            }
        }
    }
}

@Preview(name = "Emulator Light", widthDp = 960, heightDp = 820)
@Composable
private fun EmulatorScreenLightPreview() {
    EmulatorScreenPreview(dark = false, showFrame = true)
}

@Preview(name = "Emulator Dark", widthDp = 960, heightDp = 820)
@Composable
private fun EmulatorScreenDarkPreview() {
    EmulatorScreenPreview(dark = true, showFrame = false)
}

@Composable
private fun EmulatorScreenPreview(dark: Boolean, showFrame: Boolean) {
    val state = remember {
        val width = 360
        val height = 760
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
        EmulatorScreenState(
            serial = "emulator-5554",
            status = EmulatorScreenStatus.Streaming,
            frame = EmulatorFrame(width, height, bytes, seq = 42, rotation = ScreenRotation.Portrait),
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
    }
    PreviewSurface(dark = dark) {
        EmulatorScreenContent(
            serial = "emulator-5554",
            state = state,
            skinLayout = null,
            skinBackground = null,
            showFrame = showFrame,
            onToggleFrame = {},
            onIntent = {},
        )
    }
}
