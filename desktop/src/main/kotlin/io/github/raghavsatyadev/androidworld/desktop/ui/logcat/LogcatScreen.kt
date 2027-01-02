package io.github.raghavsatyadev.androidworld.desktop.ui.logcat

import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.appkit.components.IconTooltip

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import io.github.raghavsatyadev.appkit.energy.EnergyBadge
import io.github.raghavsatyadev.appkit.energy.EnergyChip
import io.github.raghavsatyadev.appkit.energy.EnergyGhostButton
import io.github.raghavsatyadev.appkit.energy.EnergyHue
import io.github.raghavsatyadev.appkit.energy.EnergyIconButton
import io.github.raghavsatyadev.appkit.energy.EnergyTextField
import io.github.raghavsatyadev.appkit.energy.GlassPanel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface
import io.github.raghavsatyadev.androidworld.desktop.ui.components.EmptyState
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.LocalSemanticColors
import io.github.raghavsatyadev.androidworld.desktop.ui.theme.MonoCodeStyle
import io.github.raghavsatyadev.androidworld.core.application.logcat.LogcatControlsController
import io.github.raghavsatyadev.androidworld.core.application.logcat.LogcatControlsIntent
import io.github.raghavsatyadev.androidworld.core.application.logcat.LogcatControlsState
import io.github.raghavsatyadev.androidworld.core.application.logcat.LogcatFilterUpdate
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogMessage
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogSeverity
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogTag
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogTimestamp
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatEntry
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatPauseState
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatRecord
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatUnseenState
import io.github.raghavsatyadev.androidworld.core.domain.logcat.ProcessId
import io.github.raghavsatyadev.androidworld.core.domain.logcat.SequencedLogcatEntry
import io.github.raghavsatyadev.androidworld.core.domain.logcat.ThreadId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_ROWS = 50_000

/** The core logcat pipeline (filter engine + pause/follow) rendered as an M3E list. */
@Composable
fun LogcatScreen(controller: LogcatControlsController) {
    val state by controller.state.collectAsState()
    // Seed asynchronously off the UI thread so opening Logcat renders immediately without blocking.
    var rows by remember(controller) { mutableStateOf<List<SequencedLogcatEntry>>(emptyList()) }

    LaunchedEffect(controller) {
        val ui = coroutineContext
        withContext(Dispatchers.Default) {
            var current = controller.snapshot().takeLast(MAX_ROWS)
            if (current.isNotEmpty()) {
                val seeded = current
                withContext(ui) { rows = seeded }
            }
            controller.filterUpdates.collect { update ->
                current = when (update) {
                    is LogcatFilterUpdate.Reset -> update.entries.takeLast(MAX_ROWS)
                    is LogcatFilterUpdate.Delta -> {
                        val oldest = update.oldestRetainedSequence
                        val kept = if (oldest == null) current else current.dropWhile { it.sequence < oldest }
                        val lastSeq = kept.lastOrNull()?.sequence ?: Long.MIN_VALUE
                        val fresh = update.appended.filter { it.sequence > lastSeq }
                        if (fresh.isEmpty() && kept.size == current.size) current else (kept + fresh).takeLast(MAX_ROWS)
                    }
                }
                val next = current
                withContext(ui) { rows = next }
            }
        }
    }

    LogcatScreenContent(
        state = state,
        rows = rows,
        onIntent = controller::handle,
    )
}

/** Stateless logcat toolbar and streaming log list. */
@Composable
fun LogcatScreenContent(
    state: LogcatControlsState,
    rows: List<SequencedLogcatEntry>,
    onIntent: (LogcatControlsIntent) -> Unit,
) {
    val listState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()
    val latestFollow by rememberUpdatedState(state.follow)
    val latestOnIntent by rememberUpdatedState(onIntent)
    val scrollAwayConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (latestFollow && source == NestedScrollSource.UserInput && available.y > 0f) {
                    latestOnIntent(LogcatControlsIntent.ManualScrollAway)
                }
                return Offset.Zero
            }
        }
    }
    val scrollbarInteractionSource = remember { MutableInteractionSource() }
    val scrollbarDragged by scrollbarInteractionSource.collectIsDraggedAsState()
    LaunchedEffect(scrollbarDragged) {
        if (!scrollbarDragged) return@LaunchedEffect
        var prevIndex = listState.firstVisibleItemIndex
        var prevOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val movedUp = index < prevIndex || (index == prevIndex && offset < prevOffset)
                if (movedUp && latestFollow) {
                    latestOnIntent(LogcatControlsIntent.ManualScrollAway)
                }
                prevIndex = index
                prevOffset = offset
            }
    }
    LaunchedEffect(rows.lastOrNull()?.sequence, state.follow) {
        if (state.follow && rows.isNotEmpty()) listState.scrollToItem(rows.lastIndex)
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Toolbar(
            onIntent = onIntent,
            query = state.query,
            min = state.minSeverity,
            packageOn = state.packageFilterOn,
            packageLabel = state.packageFilterLabel,
            wrap = state.wrap,
            paused = state.pauseState is LogcatPauseState.Paused,
            follow = state.follow,
            unseen = state.unseen.unseenCount.toInt(),
        )
        GlassPanel(
            modifier = Modifier.fillMaxSize(),
            shape = MaterialTheme.shapes.large,
        ) {
            val hasFilter = state.query.isNotBlank() || state.minSeverity != null || state.packageFilterOn
            if (!state.isDeviceEligible) {
                EmptyState("Logcat starts when an online device is selected.", icon = Icons.AutoMirrored.Outlined.Notes)
            } else if (rows.isEmpty() && (state.totalRetainedCount > 0 || hasFilter)) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (state.packageFilterOn && state.totalRetainedCount > 0) {
                            "No lines match the current filter (the filtered app may not be running)."
                        } else {
                            "No lines match the filter."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (hasFilter) {
                        EnergyGhostButton(onClick = {
                            if (state.query.isNotBlank()) onIntent(LogcatControlsIntent.SetQuery(""))
                            if (state.minSeverity != null) onIntent(LogcatControlsIntent.SetMinSeverity(null))
                            if (state.packageFilterOn) onIntent(LogcatControlsIntent.TogglePackageFilter)
                        }) { Text("Clear filter") }
                    }
                }
            } else if (rows.isEmpty()) {
                EmptyState("Waiting for log lines…", loading = true)
            } else {
                val rowStyle = MonoCodeStyle.copy(fontSize = 12.sp, lineHeight = 16.sp)
                val textMeasurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val measuredMax = remember(rows, state.wrap, rowStyle, density) {
                    if (state.wrap || rows.isEmpty()) 0.dp
                    else {
                        val widestEntry = rows.maxByOrNull(::logEntryMaxLineLength)
                        val widestLine = widestEntry?.let { formatLogEntry(it).lineSequence().maxByOrNull(String::length) }.orEmpty()
                        val widthPx = textMeasurer.measure(widestLine, style = rowStyle, softWrap = false, maxLines = 1).size.width
                        with(density) { widthPx.toDp() } + 24.dp
                    }
                }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxHeight()
                                .nestedScroll(scrollAwayConnection)
                                .let {
                                    if (!state.wrap) {
                                        it.horizontalScroll(horizontalScrollState)
                                            .width(maxOf(maxWidth, measuredMax))
                                    } else {
                                        it.fillMaxWidth()
                                    }
                                },
                            contentPadding = PaddingValues(
                                start = 8.dp,
                                top = 8.dp,
                                end = 16.dp,
                                bottom = if (!state.wrap) 16.dp else 8.dp,
                            ),
                        ) {
                            items(rows, key = { it.sequence }) { LogRow(it, state.wrap) }
                        }
                    }
                    VerticalScrollbar(
                        adapter = rememberScrollbarAdapter(listState),
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                            .padding(end = 2.dp, top = 4.dp, bottom = if (!state.wrap) 14.dp else 4.dp),
                        interactionSource = scrollbarInteractionSource,
                    )
                    if (!state.wrap) {
                        HorizontalScrollbar(
                            adapter = rememberScrollbarAdapter(horizontalScrollState),
                            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                .padding(start = 4.dp, end = 14.dp, bottom = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "Logcat Light", widthDp = 1160, heightDp = 760)
@Composable
private fun LogcatScreenLightPreview() {
    LogcatScreenPreview(dark = false)
}

@Preview(name = "Logcat Dark", widthDp = 1160, heightDp = 760)
@Composable
private fun LogcatScreenDarkPreview() {
    LogcatScreenPreview(dark = true)
}

@Composable
private fun LogcatScreenPreview(dark: Boolean) {
    fun row(seq: Long, min: Int, sec: Int, sev: LogSeverity, tag: String, msg: String, cont: List<String> = emptyList()) =
        SequencedLogcatEntry(
            sequence = seq,
            entry = LogcatEntry.Record(
                record = LogcatRecord(LogTimestamp(11, 29, 14, min, sec, 120), ProcessId(14820), ThreadId(14842), sev, LogTag(tag), LogMessage(msg)),
                continuationLines = cont,
            ),
            sizeBytes = msg.length + tag.length,
        )

    val rows = listOf(
        SequencedLogcatEntry(1L, LogcatEntry.DaemonMarker("main", "--------- beginning of main"), 27),
        row(2L, 18, 2, LogSeverity.DEBUG, "ShopPresenter", "Loaded catalog page 1 (24 items in 38ms)"),
        row(3L, 18, 4, LogSeverity.INFO, "CheckoutRepo", "Created payment intent pi_90210_test"),
        row(4L, 18, 5, LogSeverity.WARN, "ImageLoader", "Slow decode on main thread for banner_hero.webp (42ms)"),
        row(5L, 18, 7, LogSeverity.ERROR, "BillingClient", "Purchase verification timed out after 5000ms", listOf("  at com.example.shop.billing.VerifyKt.verify(Verify.kt:84)")),
    )
    PreviewSurface(dark = dark) {
        LogcatScreenContent(
            state = LogcatControlsState(
                serial = PreviewFixtures.pixelSerial,
                isDeviceEligible = true,
                minSeverity = LogSeverity.DEBUG,
                packageFilterOn = true,
                packageFilterLabel = "Sample Shop",
                wrap = true,
                pauseState = LogcatPauseState.Resumed,
                follow = true,
                unseen = LogcatUnseenState(paused = false, unseenCount = 0, viewTruncated = false),
                visibleCount = rows.size,
                totalRetainedCount = rows.size,
            ),
            rows = rows,
            onIntent = {},
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Toolbar(
    onIntent: (LogcatControlsIntent) -> Unit,
    query: String,
    min: LogSeverity?,
    packageOn: Boolean,
    packageLabel: String?,
    wrap: Boolean,
    paused: Boolean,
    follow: Boolean,
    unseen: Int,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        EnergyTextField(
            value = query,
            onValueChange = { onIntent(LogcatControlsIntent.SetQuery(it)) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            placeholder = "Filter text, tag:, level:",
            singleLine = true,
            hue = EnergyHue.Gold,
            modifier = Modifier.widthIn(min = 240.dp, max = 360.dp),
        )
        listOf(LogSeverity.VERBOSE, LogSeverity.DEBUG, LogSeverity.INFO, LogSeverity.WARN, LogSeverity.ERROR).forEach { level ->
            val levelName = when (level) {
                LogSeverity.VERBOSE -> "Verbose and above"
                LogSeverity.DEBUG -> "Debug and above"
                LogSeverity.INFO -> "Info and above"
                LogSeverity.WARN -> "Warning and above"
                LogSeverity.ERROR, LogSeverity.ASSERT -> "Error and above"
            }
            val levelHue = when (level) {
                LogSeverity.ERROR, LogSeverity.ASSERT -> EnergyHue.Coral
                LogSeverity.WARN -> EnergyHue.Gold
                LogSeverity.INFO -> EnergyHue.Emerald
                LogSeverity.DEBUG -> EnergyHue.Aqua
                LogSeverity.VERBOSE -> EnergyHue.Cobalt
            }
            EnergyChip(
                selected = (min ?: LogSeverity.VERBOSE) == level,
                onClick = { onIntent(LogcatControlsIntent.SetMinSeverity(if (level == LogSeverity.VERBOSE) null else level)) },
                hue = levelHue,
                label = { Text(level.name.first().toString()) },
                modifier = Modifier.semantics { contentDescription = levelName },
            )
        }
        EnergyChip(
            selected = packageOn,
            onClick = { onIntent(LogcatControlsIntent.TogglePackageFilter) },
            hue = EnergyHue.Gold,
            leadingIcon = { Icon(Icons.Filled.FilterAlt, null) },
            label = { Text(packageLabel ?: "All apps", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconTooltip("Wrap lines") {
                EnergyIconButton(onClick = { onIntent(LogcatControlsIntent.ToggleWrap) }, hue = if (wrap) EnergyHue.Gold else EnergyHue.Cobalt) {
                    Icon(Icons.AutoMirrored.Filled.WrapText, "Wrap lines", tint = if (wrap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val pauseLabel = if (paused) "Resume" else "Pause"
            IconTooltip(pauseLabel) {
                EnergyIconButton(onClick = { onIntent(LogcatControlsIntent.TogglePause) }, hue = if (paused) EnergyHue.Gold else EnergyHue.Cobalt) {
                    Icon(if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause, pauseLabel, tint = if (paused) LocalSemanticColors.current.amber.accent else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconTooltip("Follow") {
                EnergyIconButton(onClick = { onIntent(LogcatControlsIntent.ToggleFollow) }, hue = if (follow) EnergyHue.Emerald else EnergyHue.Cobalt) {
                    Icon(Icons.Filled.VerticalAlignBottom, "Follow", tint = if (follow) LocalSemanticColors.current.emerald.accent else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (unseen > 0) EnergyBadge(hue = EnergyHue.Gold) { Text("$unseen new") }
            IconTooltip("Clear") {
                EnergyIconButton(onClick = { onIntent(LogcatControlsIntent.ClearLocal) }, hue = EnergyHue.Coral) { Icon(Icons.Filled.ClearAll, "Clear") }
            }
        }
    }
}

private fun logEntryMaxLineLength(item: SequencedLogcatEntry): Int = when (val e = item.entry) {
    is LogcatEntry.Record -> {
        val r = e.record
        val headerLen = 29 + maxOf(5, r.pid.value.toString().length) + r.tag.value.length + 2 + r.message.value.length
        val contMax = e.continuationLines.maxOfOrNull { it.length } ?: 0
        maxOf(headerLen, contMax)
    }
    is LogcatEntry.DaemonMarker -> e.raw.length
    is LogcatEntry.Malformed -> e.raw.length
}

private fun formatLogEntry(item: SequencedLogcatEntry): String = when (val e = item.entry) {
    is LogcatEntry.Record -> {
        val r = e.record
        val t = r.timestamp
        val time = "%02d-%02d %02d:%02d:%02d.%03d".format(t.month, t.day, t.hour, t.minute, t.second, t.millisecond)
        buildString {
            append(time).append("  ").append(r.pid.value.toString().padStart(5)).append(' ')
            append(r.severity.name.first()).append("  ").append(r.tag.value).append(": ").append(r.message.value)
            e.continuationLines.forEach { append('\n').append(it) }
        }
    }
    is LogcatEntry.DaemonMarker -> e.raw
    is LogcatEntry.Malformed -> e.raw
}

@Composable
private fun LogRow(item: SequencedLogcatEntry, wrap: Boolean) {
    val style = MonoCodeStyle.copy(fontSize = 12.sp, lineHeight = 16.sp)
    val rowModifier = if (wrap) Modifier.fillMaxWidth() else Modifier
    when (val e = item.entry) {
        is LogcatEntry.Record -> {
            Text(
                formatLogEntry(item),
                style = style,
                color = severityColor(e.record.severity),
                softWrap = wrap,
                maxLines = if (wrap) Int.MAX_VALUE else 1 + e.continuationLines.size,
                overflow = TextOverflow.Clip,
                modifier = rowModifier,
            )
        }
        is LogcatEntry.DaemonMarker -> Text(e.raw, style = style, color = MaterialTheme.colorScheme.tertiary, softWrap = wrap, modifier = rowModifier)
        is LogcatEntry.Malformed -> Text(e.raw, style = style, color = MaterialTheme.colorScheme.outline, softWrap = wrap, modifier = rowModifier)
    }
}

@Composable
private fun severityColor(s: LogSeverity): Color = when (s) {
    LogSeverity.VERBOSE -> MaterialTheme.colorScheme.outline
    LogSeverity.DEBUG -> MaterialTheme.colorScheme.onSurfaceVariant
    LogSeverity.INFO -> MaterialTheme.colorScheme.onSurface
    LogSeverity.WARN -> LocalSemanticColors.current.amber.accent
    LogSeverity.ERROR, LogSeverity.ASSERT -> MaterialTheme.colorScheme.error
}
