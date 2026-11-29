package io.github.raghavsatyadev.androidworld.desktop.ui.logcat

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.raghavsatyadev.androidworld.core.application.logcat.LogcatControlsState
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogMessage
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogSeverity
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogTag
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogTimestamp
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatEntry
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatPauseState
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatUnseenState
import io.github.raghavsatyadev.androidworld.core.domain.logcat.ProcessId
import io.github.raghavsatyadev.androidworld.core.domain.logcat.SequencedLogcatEntry
import io.github.raghavsatyadev.androidworld.core.domain.logcat.ThreadId
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewFixtures
import io.github.raghavsatyadev.androidworld.desktop.ui.PreviewSurface

private fun sampleLogRow(
    seq: Long,
    minute: Int,
    second: Int,
    severity: LogSeverity,
    tag: String,
    message: String,
    continuation: List<String> = emptyList(),
) = SequencedLogcatEntry(
    sequence = seq,
    entry = LogcatEntry.Record(
        record = io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatRecord(
            timestamp = LogTimestamp(11, 29, 14, minute, second, 120),
            pid = ProcessId(14820),
            tid = ThreadId(14842),
            severity = severity,
            tag = LogTag(tag),
            message = LogMessage(message),
        ),
        continuationLines = continuation,
    ),
    sizeBytes = message.length + tag.length,
)

private val sampleLogRows = listOf(
    SequencedLogcatEntry(1L, LogcatEntry.DaemonMarker("main", "--------- beginning of main"), 27),
    sampleLogRow(2L, 18, 2, LogSeverity.DEBUG, "ShopViewModel", "Loaded catalog page 1 (24 items in 38ms)"),
    sampleLogRow(3L, 18, 4, LogSeverity.INFO, "CheckoutRepo", "Created payment intent pi_90210_test"),
    sampleLogRow(4L, 18, 5, LogSeverity.WARN, "ImageLoader", "Slow decode on main thread for banner_hero.webp (42ms)"),
    sampleLogRow(
        5L,
        18,
        7,
        LogSeverity.ERROR,
        "BillingClient",
        "Purchase verification timed out after 5000ms",
        continuation = listOf("  at com.example.shop.billing.VerifyKt.verify(Verify.kt:84)"),
    ),
)

private val sampleLogcatState = LogcatControlsState(
    serial = PreviewFixtures.pixelSerial,
    isDeviceEligible = true,
    query = "",
    minSeverity = LogSeverity.DEBUG,
    packageFilterOn = true,
    packageFilterLabel = "Sample Shop",
    wrap = true,
    pauseState = LogcatPauseState.Resumed,
    follow = true,
    unseen = LogcatUnseenState(paused = false, unseenCount = 0, viewTruncated = false),
    visibleCount = sampleLogRows.size,
    totalRetainedCount = sampleLogRows.size,
)

@Preview(name = "Logcat Light", widthDp = 1160, heightDp = 760)
@Composable
fun LogcatScreenLightPreview() {
    PreviewSurface(dark = false) {
        LogcatScreenContent(state = sampleLogcatState, rows = sampleLogRows, onIntent = {})
    }
}

@Preview(name = "Logcat Dark", widthDp = 1160, heightDp = 760)
@Composable
fun LogcatScreenDarkPreview() {
    PreviewSurface(dark = true) {
        LogcatScreenContent(state = sampleLogcatState, rows = sampleLogRows, onIntent = {})
    }
}
