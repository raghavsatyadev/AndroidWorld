package io.github.raghavsatyadev.androidworld.desktop.ui.mirror

import io.github.raghavsatyadev.appkit.components.IconTooltip

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyButton
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergySecondaryButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.androidworld.desktop.di.AppGraph
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.HowToInstallLink
import io.github.raghavsatyadev.androidworld.desktop.ui.settings.rememberMissingTool
import io.github.raghavsatyadev.androidworld.desktop.mirror.AndroidKey
import io.github.raghavsatyadev.androidworld.desktop.mirror.AutoTune
import io.github.raghavsatyadev.androidworld.desktop.mirror.LinkSpeed
import io.github.raghavsatyadev.androidworld.desktop.mirror.ScrcpyMirror
import io.github.raghavsatyadev.androidworld.desktop.mirror.ScrcpySetup
import io.github.raghavsatyadev.androidworld.desktop.mirror.ScrcpyUpdateCheck
import io.github.raghavsatyadev.androidworld.desktop.mirror.ShareOptions
import io.github.raghavsatyadev.androidworld.desktop.mirror.StreamMeasure
import io.github.raghavsatyadev.androidworld.desktop.mirror.TouchAction
import io.github.raghavsatyadev.androidworld.desktop.mirror.encodePng
import io.github.raghavsatyadev.androidworld.desktop.mirror.findScrcpyServer
import io.github.raghavsatyadev.androidworld.desktop.mirror.saveSnapshot
import io.github.raghavsatyadev.androidworld.desktop.platform.copyTextSafely
import io.github.raghavsatyadev.androidworld.desktop.persistence.StoredState
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.core.adapters.jvm.capture.DesktopRevealInFileManager
import io.github.raghavsatyadev.androidworld.core.adapters.jvm.capture.SettingsBackedCaptureDestination
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingIntent
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingPresentationState
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingViewState
import io.github.raghavsatyadev.androidworld.core.domain.capture.TimestampFileNamePolicy
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.devicecontext.ControlPolicy
import io.github.raghavsatyadev.androidworld.core.domain.discovery.DiscoveryOutcome
import io.github.raghavsatyadev.androidworld.core.domain.discovery.ToolId
import io.github.raghavsatyadev.androidworld.core.domain.feedback.FeedbackAction
import io.github.raghavsatyadev.androidworld.core.domain.feedback.FeedbackSeverity
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Live screen share of the selected device through scrcpy's server, with touch and nav keys. */
@Composable
fun MirrorScreen(graph: AppGraph) {
    val selected by graph.selectedDevice.state.collectAsState()
    val serial = (selected as? SelectedDeviceState.Online)?.device?.serial?.value
    val recordingState by graph.recording.state.collectAsState()
    if (serial == null) {
        MirrorScreenContent(
            serial = null,
            running = false,
            frame = null,
            error = null,
            missingTool = null,
            updateWarning = null,
            options = ShareOptions(),
            auto = true,
            recordingState = recordingState,
            onToggleShare = {},
            onKey = {},
            onTouch = { _, _, _, _, _ -> },
            onRecordingIntent = {},
            onAuto = {},
            onOptions = {},
            onSnapshot = {},
            onRotate = {},
        )
        return
    }
    val mirror = remember(serial) { ScrcpyMirror() }
    var running by remember(serial) { mutableStateOf(false) }
    var frame by remember(serial) { mutableStateOf<ImageBitmap?>(null) }
    var error by remember(serial) { mutableStateOf<String?>(null) }
    // Checked again after each failed start, so the link goes away once the tool is installed.
    val missing = rememberMissingTool(graph, ToolId.Scrcpy, ToolId.Adb, key = error)
    var updateWarning by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        updateWarning = withContext(Dispatchers.IO) {
            val scrcpy = (graph.toolLocator.locate(ToolId.Scrcpy) as? DiscoveryOutcome.Found)?.tool
            scrcpy?.let { ScrcpyUpdateCheck.warning(it.version.raw) }
        }
    }
    var options by remember { mutableStateOf(graph.store.state.shareOptions()) }
    var auto by remember { mutableStateOf(graph.store.state.shareAuto) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val windowVisible by graph.windowVisible.collectAsState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(windowVisible) {
        if (!windowVisible && running) {
            running = false
            frame = null
        }
    }

    fun apply(picked: ShareOptions) {
        options = picked
        graph.store.update { it.copy(shareMaxSize = picked.maxSize, shareMaxFps = picked.maxFps, shareBitRate = picked.bitRate) }
    }

    if (running && auto && frame != null) {
        // Not keyed on options: the stream restarting with a new pick must not restart the timer.
        LaunchedEffect(serial) {
            delay(AUTO_WARM_UP_MS)
            var firstCheck = true
            while (true) {
                val measure = measureStream(graph, mirror, serial)
                val image = frame
                if (measure == null || image == null || viewSize == IntSize.Zero) {
                    delay(AUTO_RETRY_MS)
                    continue
                }
                val aspect = minOf(image.width, image.height).toDouble() / maxOf(image.width, image.height)
                val scale = minOf(viewSize.width.toFloat() / image.width, viewSize.height.toFloat() / image.height)
                val picked = AutoTune.next(options, (maxOf(image.width, image.height) * scale).toInt(), aspect, measure)
                if (picked != options) {
                    apply(picked)
                    graph.toast("Auto set ${AutoTune.describe(picked, aspect, measure)}")
                }
                // The first measurement runs before the JVM has compiled the decoder and reads slow, so look again soon.
                delay(if (firstCheck) AUTO_SECOND_LOOK_MS else AutoTune.recheckSeconds(serial, measure.linkMbps) * 1000)
                firstCheck = false
            }
        }
    }

    if (running) {
        // A new options value cancels this effect and starts a fresh stream with the new settings.
        LaunchedEffect(serial, options) {
            error = null
            frame = null
            try {
                val setup = resolveSetup(graph) ?: error(
                    when (missingTool(graph)) {
                        ToolId.Adb -> "adb was not found."
                        ToolId.Scrcpy -> "scrcpy was not found. AndroidWorld needs scrcpy 3 or newer."
                        null -> "scrcpy is installed, but scrcpy-server or its version could not be read. Reinstall scrcpy 3 or newer."
                    },
                )
                mirror.frames(setup, serial, options).flowOn(Dispatchers.IO).collect { frame = it }
                frame = null
                error = "The device stopped sharing its screen."
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                frame = null
                error = e.message ?: e.toString()
            }
            running = false
        }
    }

    MirrorScreenContent(
        serial = serial,
        running = running,
        frame = frame,
        error = error,
        missingTool = missing,
        updateWarning = updateWarning,
        options = options,
        auto = auto,
        recordingState = recordingState,
        onToggleShare = {
            if (running) {
                running = false
                frame = null
            } else {
                running = true
            }
        },
        onKey = mirror::key,
        onTouch = mirror::touch,
        onRecordingIntent = graph.recording::handle,
        onAuto = { on ->
            auto = on
            graph.store.update { it.copy(shareAuto = on) }
        },
        onOptions = { picked ->
            // A hand-picked setting would be overwritten at the next check, so it turns Auto off.
            auto = false
            graph.store.update { it.copy(shareAuto = false) }
            apply(picked)
        },
        onSnapshot = { frame?.let { image -> scope.launch { saveFrame(graph, image) } } },
        onRotate = mirror::rotate,
        onViewSizeChange = { viewSize = it },
        onCommandCopied = { graph.toast("Command copied") },
        onCopyError = { text ->
            if (copyTextSafely(text, onError = { graph.toast(it, FeedbackSeverity.Error) })) {
                graph.toast("Error details copied")
            }
        },
    )
}

/** Stateless screen-sharing workspace: toolbar, stream controls, recording strip, and device canvas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MirrorScreenContent(
    serial: String?,
    running: Boolean,
    frame: ImageBitmap?,
    error: String?,
    missingTool: ToolId?,
    updateWarning: String?,
    options: ShareOptions,
    auto: Boolean,
    recordingState: RecordingViewState,
    onToggleShare: () -> Unit,
    onKey: (Int) -> Unit,
    onTouch: (Int, Int, Int, Int, Int) -> Unit,
    onRecordingIntent: (RecordingIntent) -> Unit,
    onAuto: (Boolean) -> Unit,
    onOptions: (ShareOptions) -> Unit,
    onSnapshot: () -> Unit,
    onRotate: () -> Unit,
    onViewSizeChange: (IntSize) -> Unit = {},
    onCommandCopied: () -> Unit = {},
    onCopyError: (String) -> Unit = {},
) {
    if (serial == null) {
        EmptyState("Pick an online device from the menu at the top right to share its screen.", icon = Icons.Filled.PhoneAndroid)
        return
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (running) {
                EnergySecondaryButton(onClick = onToggleShare, hue = EnergyHue.Coral) {
                    Icon(Icons.Filled.Stop, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Stop sharing")
                }
            } else {
                EnergyButton(onClick = onToggleShare, hue = EnergyHue.Aqua) {
                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share screen")
                }
            }
            IconTooltip("Back") {
                EnergyIconButton(onClick = { onKey(AndroidKey.BACK) }, enabled = running, hue = EnergyHue.Aqua) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            }
            IconTooltip("Home") {
                EnergyIconButton(onClick = { onKey(AndroidKey.HOME) }, enabled = running, hue = EnergyHue.Aqua) { Icon(Icons.Filled.Home, "Home") }
            }
            IconTooltip("Recent apps") {
                EnergyIconButton(onClick = { onKey(AndroidKey.APP_SWITCH) }, enabled = running, hue = EnergyHue.Aqua) { Icon(Icons.Filled.Apps, "Recent apps") }
            }
            RecordingControlsContent(recordingState, onRecordingIntent)
        }
        if (error != null || missingTool != null) {
            val headline = error?.lineSequence()?.firstOrNull().orEmpty()
            val hasDetails = error != null && '\n' in error
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (headline.isNotEmpty()) {
                    Text(headline, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f, fill = false))
                }
                if (hasDetails && error != null) {
                    EnergyGhostButton(onClick = { onCopyError(error) }) { Text("Copy details") }
                }
                missingTool?.let { HowToInstallLink(it, onCommandCopied = onCommandCopied) }
            }
        }
        updateWarning?.let {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.tertiary)
                Text(it, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
            }
        }
        ShareControls(
            running = running,
            canSnapshot = frame != null,
            options = options,
            auto = auto,
            onAuto = onAuto,
            onOptions = onOptions,
            onSnapshot = onSnapshot,
            onRotate = onRotate,
        )
        Box(Modifier.fillMaxSize().onSizeChanged(onViewSizeChange), contentAlignment = Alignment.Center) {
            when {
                frame != null && running -> DeviceFrame(frame, onTouch)
                running -> EmptyState("Starting screen share…", loading = true)
                else -> EmptyState("Share the device screen here. Click and drag on it to tap and swipe.", icon = Icons.Filled.PhoneAndroid)
            }
        }
    }
}

@Preview(name = "Mirror Light", widthDp = 1120, heightDp = 820)
@Composable
private fun MirrorScreenLightPreview() {
    MirrorScreenPreview(dark = false)
}

@Preview(name = "Mirror Dark", widthDp = 1120, heightDp = 820)
@Composable
private fun MirrorScreenDarkPreview() {
    MirrorScreenPreview(dark = true)
}

@Composable
private fun MirrorScreenPreview(dark: Boolean) {
    PreviewSurface(dark = dark) {
        MirrorScreenContent(
            serial = PreviewFixtures.phoneSerial.value,
            running = true,
            frame = PreviewFixtures.sampleScreenBitmap,
            error = null,
            missingTool = null,
            updateWarning = null,
            options = ShareOptions(maxSize = 1280, maxFps = 60, bitRate = 8_000_000),
            auto = true,
            recordingState = RecordingViewState(
                controlPolicy = ControlPolicy.Enabled,
                presentationState = RecordingPresentationState.Recording,
                elapsedLabel = "00:18",
            ),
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

@Composable
private fun DeviceFrame(image: ImageBitmap, onTouch: (Int, Int, Int, Int, Int) -> Unit) {
    var box by remember { mutableStateOf(IntSize.Zero) }
    // Maps a pointer position in the view to device-frame pixels, following ContentScale.Fit.
    fun toFrame(p: Offset): Pair<Int, Int>? {
        if (box.width == 0 || box.height == 0) return null
        val scale = minOf(box.width.toFloat() / image.width, box.height.toFloat() / image.height)
        val left = (box.width - image.width * scale) / 2
        val top = (box.height - image.height * scale) / 2
        val x = ((p.x - left) / scale).toInt()
        val y = ((p.y - top) / scale).toInt()
        return if (x in 0 until image.width && y in 0 until image.height) x to y else null
    }
    Image(
        bitmap = image,
        contentDescription = "Device screen",
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
            .onSizeChanged { box = it }
            .pointerInput(image.width, image.height) {
                var down = false
                var lastX = 0
                var lastY = 0
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            val point = toFrame(change.position)
                            when (event.type) {
                                PointerEventType.Press -> point?.let { (x, y) ->
                                    down = true
                                    lastX = x
                                    lastY = y
                                    onTouch(TouchAction.DOWN, x, y, image.width, image.height)
                                }
                                PointerEventType.Move -> if (down && point != null) {
                                    lastX = point.first
                                    lastY = point.second
                                    onTouch(TouchAction.MOVE, point.first, point.second, image.width, image.height)
                                }
                                PointerEventType.Release -> if (down) {
                                    down = false
                                    val (x, y) = point ?: clampToFrame(change.position, box, image)
                                    onTouch(TouchAction.UP, x, y, image.width, image.height)
                                }
                            }
                            change.consume()
                        }
                    }
                } finally {
                    if (down) onTouch(TouchAction.UP, lastX, lastY, image.width, image.height)
                }
            },
    )
}

private fun clampToFrame(p: Offset, box: IntSize, image: ImageBitmap): Pair<Int, Int> {
    val scale = minOf(box.width.toFloat() / image.width, box.height.toFloat() / image.height)
    val x = ((p.x - (box.width - image.width * scale) / 2) / scale).toInt().coerceIn(0, image.width - 1)
    val y = ((p.y - (box.height - image.height * scale) / 2) / scale).toInt().coerceIn(0, image.height - 1)
    return x to y
}

private fun StoredState.shareOptions() = ShareOptions(shareMaxSize, shareMaxFps, shareBitRate).normalized()

private suspend fun saveFrame(graph: AppGraph, image: ImageBitmap) {
    try {
        val location = withContext(Dispatchers.IO) {
            saveSnapshot(image.encodePng(), SettingsBackedCaptureDestination(graph.adapters.settings), TimestampFileNamePolicy())
        }
        graph.toast(
            "Screenshot saved to ${location.displayPath}",
            FeedbackSeverity.Success,
            FeedbackAction("Show") { DesktopRevealInFileManager().reveal(location) },
        )
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        graph.toast("Could not save the screenshot. ${e.message.orEmpty()}", FeedbackSeverity.Error)
    }
}

/** Times key frame decoding on the running stream and the adb link; null when a tool or the stream is missing. */
private suspend fun measureStream(graph: AppGraph, mirror: ScrcpyMirror, serial: String): StreamMeasure? {
    val setup = resolveSetup(graph) ?: return null
    val cost = mirror.keyframeCost() ?: return null
    return StreamMeasure(cost, withContext(Dispatchers.IO) { LinkSpeed.measureMbps(setup.adb, serial) })
}

private const val AUTO_WARM_UP_MS = 2_000L
private const val AUTO_RETRY_MS = 5_000L
private const val AUTO_SECOND_LOOK_MS = 15_000L

private suspend fun missingTool(graph: AppGraph): ToolId? =
    listOf(ToolId.Adb, ToolId.Scrcpy).firstOrNull { graph.toolLocator.locate(it) !is DiscoveryOutcome.Found }

private suspend fun resolveSetup(graph: AppGraph): ScrcpySetup? {
    val scrcpy = (graph.toolLocator.locate(ToolId.Scrcpy) as? DiscoveryOutcome.Found)?.tool ?: return null
    val adb = (graph.toolLocator.locate(ToolId.Adb) as? DiscoveryOutcome.Found)?.tool?.path?.value ?: return null
    val server = findScrcpyServer(scrcpy.path.value) ?: return null
    val version = Regex("""\d+\.\d+(\.\d+)?""").find(scrcpy.version.raw)?.value ?: return null
    return ScrcpySetup(adb, server, version)
}
