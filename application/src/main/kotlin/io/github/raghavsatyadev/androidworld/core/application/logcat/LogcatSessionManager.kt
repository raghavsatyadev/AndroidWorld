package io.github.raghavsatyadev.androidworld.core.application.logcat

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbStreamEvent
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceCommandContext
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.device.toCommandContext
import io.github.raghavsatyadev.androidworld.core.domain.dispatch.DispatcherProvider
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatAppendResult
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatBuffer
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatBufferCursor
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatBufferPublication
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatCommand
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatEntry
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatEntryAssembler
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatSessionError
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatSessionState
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatStartOutcome
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatStopReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Owns the selected device's single Logcat stream and bounded local history (task 034). */
class LogcatSessionManager(
    private val scope: CoroutineScope,
    private val dispatchers: DispatcherProvider,
    private val selectedDeviceState: StateFlow<SelectedDeviceState>,
    private val transport: AdbTransport,
    val buffer: LogcatBuffer = LogcatBuffer(),
) {
    private val lifecycleMutex = Mutex()
    private val publicationMutex = Mutex()
    private val mutableState = MutableStateFlow<LogcatSessionState>(LogcatSessionState.Idle)
    val state: StateFlow<LogcatSessionState> = mutableState.asStateFlow()

    private val mutablePublication = MutableStateFlow(LogcatBufferPublication(LogcatBufferCursor(0, 0), 0, 0))
    val publication: StateFlow<LogcatBufferPublication> = mutablePublication.asStateFlow()

    private var activeSerial: DeviceSerial? = null
    private var lastConnectedSerial: DeviceSerial? = null
    private var sessionJob: Job? = null
    private var idleStopJob: Job? = null
    @Volatile
    private var screenVisible = true
    private var generation = 0L
    private var lastRecordTimestamp: String? = null
    private val recentRecordKeys = ArrayDeque<String>(RECENT_KEY_LIMIT + 1)
    private val recentRecordKeySet = HashSet<String>(RECENT_KEY_LIMIT * 2)

    init {
        scope.launch(dispatchers.default) {
            selectedDeviceState
                .map { state -> (state.toCommandContext() as? DeviceCommandContext.Eligible)?.serial }
                .distinctUntilChanged()
                .collect { serial ->
                    if (serial == null) {
                        replaceSession(null, LogcatStopReason.DeviceUnavailable)
                    } else {
                        replaceSession(serial, LogcatStopReason.DeviceChanged, startStream = screenVisible)
                    }
                }
        }
    }

    suspend fun start(): LogcatStartOutcome {
        val serial = (selectedDeviceState.value.toCommandContext() as? DeviceCommandContext.Eligible)?.serial
            ?: return LogcatStartOutcome.NoEligibleDevice
        val alreadyActive = lifecycleMutex.withLock {
            activeSerial == serial && sessionJob?.isActive == true
        }
        if (alreadyActive) return LogcatStartOutcome.AlreadyActive

        replaceSession(serial, LogcatStopReason.DeviceChanged)
        return LogcatStartOutcome.Started
    }

    suspend fun stop() {
        replaceSession(null, LogcatStopReason.Requested)
    }

    /** Stops the background stream after an idle period when Logcat is not visible, and resumes it when shown. */
    fun setScreenVisible(visible: Boolean) {
        screenVisible = visible
        idleStopJob?.cancel()
        idleStopJob = null
        if (visible) {
            scope.launch(dispatchers.default) { start() }
        } else {
            idleStopJob = scope.launch(dispatchers.default) {
                delay(IDLE_STOP_DELAY_MS)
                stop()
            }
        }
    }

    suspend fun clear(resetPosition: Boolean = false) {
        publicationMutex.withLock {
            if (resetPosition) {
                lastRecordTimestamp = null
                recentRecordKeys.clear()
                recentRecordKeySet.clear()
            }
            val cleared = buffer.clear()
            mutablePublication.value = LogcatBufferPublication(
                cursor = cleared.cursor,
                entryCount = 0,
                totalBytes = 0,
                rejectedOversizeEntries = mutablePublication.value.rejectedOversizeEntries,
            )
        }
    }

    private suspend fun replaceSession(
        nextSerial: DeviceSerial?,
        stopReason: LogcatStopReason,
        startStream: Boolean = nextSerial != null,
    ) {
        var oldJob: Job? = null
        var oldSerial: DeviceSerial? = null
        var replacementGeneration = 0L
        var shouldStart = false
        var clearForDeviceSwitch = false

        lifecycleMutex.withLock {
            if (startStream && nextSerial != null && activeSerial == nextSerial && sessionJob?.isActive == true) return
            if (!startStream && sessionJob?.isActive != true) {
                if (nextSerial != null && lastConnectedSerial != null && nextSerial != lastConnectedSerial) {
                    clearForDeviceSwitch = true
                }
                if (nextSerial != null) lastConnectedSerial = nextSerial
                if (!clearForDeviceSwitch) return
            } else {
                if (nextSerial != null && lastConnectedSerial != null && nextSerial != lastConnectedSerial) {
                    clearForDeviceSwitch = true
                }
                if (nextSerial != null) lastConnectedSerial = nextSerial

                oldJob = sessionJob
                oldSerial = activeSerial
                generation++
                replacementGeneration = generation
                sessionJob = null
                activeSerial = null
                if (oldJob?.isActive == true && oldSerial != null) {
                    mutableState.value = LogcatSessionState.Stopping(oldSerial!!)
                }
                shouldStart = startStream && nextSerial != null
            }
        }

        oldJob?.cancelAndJoin()
        if (clearForDeviceSwitch) clear(resetPosition = true)
        if (replacementGeneration == 0L) return

        lifecycleMutex.withLock {
            if (generation != replacementGeneration) return
            if (!shouldStart) {
                mutableState.value = LogcatSessionState.Stopped(oldSerial, stopReason)
                return
            }

            val serial = nextSerial ?: return
            activeSerial = serial
            mutableState.value = LogcatSessionState.Starting(serial)
            sessionJob = scope.launch(dispatchers.io) { superviseSession(serial, replacementGeneration) }
        }
    }

    /**
     * Runs the stream and, while this generation is still current, reconnects after a recoverable
     * end (I/O error, timeout, adb exiting): a dropped connection must not leave Logcat dead until
     * the device is re-selected. Waits [RECONNECT_DELAYS_MS] between attempts, starting over once a
     * session produced output; an unsupported device is not retried.
     */
    private suspend fun superviseSession(serial: DeviceSerial, sessionGeneration: Long) {
        try {
            var failures = 0
            while (true) {
                val result = runSession(serial, sessionGeneration)
                if (!result.retriable || !isCurrent(sessionGeneration)) return
                failures = if (result.sawOutput) 1 else failures + 1
                delay(RECONNECT_DELAYS_MS[(failures - 1).coerceAtMost(RECONNECT_DELAYS_MS.lastIndex)])
                if (!isCurrent(sessionGeneration)) return
                updateStateIfCurrent(sessionGeneration, LogcatSessionState.Starting(serial))
            }
        } finally {
            withContext(NonCancellable) {
                lifecycleMutex.withLock {
                    if (generation == sessionGeneration) sessionJob = null
                }
            }
        }
    }

    private class SessionResult(val sawOutput: Boolean, val retriable: Boolean)

    private suspend fun isCurrent(sessionGeneration: Long): Boolean = lifecycleMutex.withLock { generation == sessionGeneration }

    private suspend fun runSession(serial: DeviceSerial, sessionGeneration: Long): SessionResult {
        val assembler = LogcatEntryAssembler()
        val diagnostics = BoundedDiagnostics()
        var sawOutput = false
        var terminalOutcome: AdbOutcome? = null
        val since = publicationMutex.withLock { lastRecordTimestamp }
        var dedupingReconnect = since != null
        try {
            transport.executeStream(LogcatCommand.request(serial, since = since)).collect { event ->
                when (event) {
                    is AdbStreamEvent.Line -> {
                        sawOutput = true
                        updateStateIfCurrent(sessionGeneration, LogcatSessionState.Running(serial))
                        val assembled = assembler.accept(event.text)
                        if (assembled.isNotEmpty()) {
                            dedupingReconnect = appendAll(assembled, dedupingReconnect)
                        }
                    }

                    is AdbStreamEvent.StderrLine -> diagnostics.append(event.text)
                    is AdbStreamEvent.Completed -> terminalOutcome = event.outcome
                }
            }
            appendAll(assembler.finish(), dedupingReconnect)
            val endState = terminalOutcome?.let { resolveTerminalState(serial, it, sawOutput, diagnostics.value()) }
                ?: LogcatSessionState.Error(
                    serial,
                    LogcatSessionError.StreamFailure(
                        "logcat stream ended without a terminal event",
                        diagnostics.value(),
                    ),
                )
            updateStateIfCurrent(sessionGeneration, endState)
            return SessionResult(sawOutput, retriable = endState is LogcatSessionState.Error && terminalOutcome !is AdbOutcome.Unsupported)
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) { appendAll(assembler.finish(), dedupingReconnect) }
            throw cancelled
        } catch (failure: Throwable) {
            appendAll(assembler.finish(), dedupingReconnect)
            updateStateIfCurrent(
                sessionGeneration,
                LogcatSessionState.Error(
                    serial,
                    LogcatSessionError.StreamFailure(
                        failure.message ?: "logcat stream failed",
                        diagnostics.value(),
                    ),
                ),
            )
            return SessionResult(sawOutput, retriable = true)
        }
    }

    private fun resolveTerminalState(
        serial: DeviceSerial,
        outcome: AdbOutcome,
        sawOutput: Boolean,
        diagnostics: String,
    ): LogcatSessionState = when (outcome) {
        is AdbOutcome.Completed -> {
            if (sawOutput) {
                LogcatSessionState.Error(serial, LogcatSessionError.UnexpectedExit(outcome.exitCode, diagnostics))
            } else {
                LogcatSessionState.Error(
                    serial,
                    LogcatSessionError.StartFailure("logcat exited before producing output (exit ${outcome.exitCode})", diagnostics),
                )
            }
        }

        AdbOutcome.Cancelled -> LogcatSessionState.Stopped(serial, LogcatStopReason.Cancelled)
        AdbOutcome.TimedOut -> LogcatSessionState.Error(serial, LogcatSessionError.TimedOut(diagnostics))
        is AdbOutcome.TransportFailure -> LogcatSessionState.Error(
            serial,
            if (sawOutput) {
                LogcatSessionError.StreamFailure(outcome.reason, diagnostics)
            } else {
                LogcatSessionError.StartFailure(outcome.reason, diagnostics)
            },
        )

        is AdbOutcome.Unsupported -> LogcatSessionState.Error(
            serial,
            LogcatSessionError.StartFailure(outcome.reason, diagnostics),
        )
    }

    private suspend fun updateStateIfCurrent(sessionGeneration: Long, state: LogcatSessionState) {
        lifecycleMutex.withLock {
            if (generation == sessionGeneration) mutableState.value = state
        }
    }

    private suspend fun appendAll(entries: List<LogcatEntry>, dedupingReconnect: Boolean = false): Boolean {
        var stillDeduping = dedupingReconnect
        publicationMutex.withLock {
            entries.forEach { entry ->
                if (entry is LogcatEntry.Record) {
                    val key = recordKey(entry)
                    if (stillDeduping) {
                        if (key in recentRecordKeySet) return@forEach
                        stillDeduping = false
                    }
                    val t = entry.record.timestamp
                    lastRecordTimestamp = String.format(
                        java.util.Locale.ROOT,
                        "%02d-%02d %02d:%02d:%02d.%03d",
                        t.month, t.day, t.hour, t.minute, t.second, t.millisecond,
                    )
                    if (recentRecordKeySet.add(key)) {
                        recentRecordKeys.addLast(key)
                        if (recentRecordKeys.size > RECENT_KEY_LIMIT) {
                            recentRecordKeySet.remove(recentRecordKeys.removeFirst())
                        }
                    }
                }
                when (val result = buffer.append(entry)) {
                    is LogcatAppendResult.Added -> mutablePublication.value = LogcatBufferPublication(
                        cursor = result.cursor,
                        entryCount = result.entryCount,
                        totalBytes = result.totalBytes,
                        rejectedOversizeEntries = mutablePublication.value.rejectedOversizeEntries,
                    )

                    is LogcatAppendResult.RejectedOversize -> mutablePublication.value =
                        mutablePublication.value.copy(
                            rejectedOversizeEntries = mutablePublication.value.rejectedOversizeEntries + 1,
                        )
                }
            }
        }
        return stillDeduping
    }

    private fun recordKey(entry: LogcatEntry.Record): String {
        val r = entry.record
        val t = r.timestamp
        return "${t.month}-${t.day} ${t.hour}:${t.minute}:${t.second}.${t.millisecond}|${r.pid.value}|${r.tid.value}|${r.severity.ordinal}|${r.tag.value}|${r.message.value}"
    }

    private companion object {
        val RECONNECT_DELAYS_MS = longArrayOf(1_000, 2_000, 4_000, 8_000, 15_000, 30_000)
        const val RECENT_KEY_LIMIT = 64
        const val IDLE_STOP_DELAY_MS = 60_000L
    }

    private class BoundedDiagnostics(private val maxChars: Int = 8 * 1024) {
        private val text = StringBuilder()

        fun append(line: String) {
            if (text.isNotEmpty()) text.append('\n')
            text.append(line)
            if (text.length > maxChars) text.delete(0, text.length - maxChars)
        }

        fun value(): String = text.toString()
    }
}
