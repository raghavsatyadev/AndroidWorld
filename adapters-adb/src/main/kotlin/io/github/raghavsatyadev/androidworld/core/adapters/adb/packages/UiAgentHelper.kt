package io.github.raghavsatyadev.androidworld.core.adapters.adb.packages

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbStreamEvent
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.layout.DeviceUiAgent
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiAgentCommand
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiAgentOutcomeUnknownException
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiAgentTreeParser
import io.github.raghavsatyadev.androidworld.core.domain.layout.UiNode
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [DeviceUiAgent] backed by a warm on-device `UiAgentMain` daemon pushed through the shared
 * [DeviceHelperDeployment].
 *
 * Keeps one `app_process` + `UiAutomation` session alive per connected device over an abstract
 * UNIX socket forwarded via `adb forward tcp:0 localabstract:...`. Subsequent [readTree] and
 * [typeText] calls reuse the warm connection over localhost TCP in tens of milliseconds.
 */
class UiAgentHelper(
    private val transport: AdbTransport,
    private val deployment: DeviceHelperDeployment,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    private val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
    private val startTimeoutMs: Long = DEFAULT_START_TIMEOUT_MS,
    private val idleTimeoutMs: Long = DEFAULT_IDLE_TIMEOUT_MS,
    private val socketFactory: (Int) -> Socket = { port ->
        Socket().apply {
            tcpNoDelay = true
            soTimeout = readTimeoutMs
            connect(InetSocketAddress("127.0.0.1", port), connectTimeoutMs)
        }
    },
) : DeviceUiAgent, AutoCloseable {

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val locks = ConcurrentHashMap<DeviceSerial, Mutex>()
    private val sessions = ConcurrentHashMap<DeviceSerial, Session>()
    private val socketSeq = AtomicInteger(0)

    override suspend fun readTree(serial: DeviceSerial): UiNode? {
        val response = sendCommand(serial, UiAgentCommand.CMD_TREE, idempotent = true) ?: return null
        return UiAgentTreeParser.parseTree(response)
    }

    override suspend fun screenshot(serial: DeviceSerial): ByteArray? {
        val response = sendCommand(serial, UiAgentCommand.CMD_SHOT, idempotent = true) ?: return null
        return UiAgentTreeParser.parseScreenshot(response)
    }

    override suspend fun typeText(serial: DeviceSerial, text: String): Boolean {
        val response = sendCommand(serial, UiAgentCommand.encodeTypeCommand(text), idempotent = false) ?: return false
        return UiAgentTreeParser.isOkResponse(response)
    }

    override suspend fun tap(serial: DeviceSerial, x: Int, y: Int): Boolean {
        val response = sendCommand(serial, UiAgentCommand.encodeTapCommand(x, y), idempotent = false) ?: return false
        return UiAgentTreeParser.isOkResponse(response)
    }

    override suspend fun longPress(serial: DeviceSerial, x: Int, y: Int, durationMs: Int): Boolean {
        val response = sendCommand(serial, UiAgentCommand.encodeLongPressCommand(x, y, durationMs), idempotent = false) ?: return false
        return UiAgentTreeParser.isOkResponse(response)
    }

    override suspend fun swipe(serial: DeviceSerial, x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int): Boolean {
        val response = sendCommand(serial, UiAgentCommand.encodeSwipeCommand(x1, y1, x2, y2, durationMs), idempotent = false) ?: return false
        return UiAgentTreeParser.isOkResponse(response)
    }

    override suspend fun pressKey(serial: DeviceSerial, keyCode: Int): Boolean {
        val response = sendCommand(serial, UiAgentCommand.encodeKeyCommand(keyCode), idempotent = false) ?: return false
        return UiAgentTreeParser.isOkResponse(response)
    }

    override suspend fun release(serial: DeviceSerial) = disconnect(serial)

    /** Stops and cleans up any warm daemon running for [serial]. */
    suspend fun disconnect(serial: DeviceSerial) {
        val lock = locks.computeIfAbsent(serial) { Mutex() }
        lock.withLock {
            sessions.remove(serial)?.let { teardown(serial, it) }
        }
    }

    override fun close() {
        val active = sessions.entries.toList()
        sessions.clear()
        for ((_, session) in active) {
            session.idleJob?.cancel()
            runCatching { session.socket.close() }
            session.daemonJob.cancel()
        }
        scope.cancel()
    }

    private sealed interface ExchangeResult {
        data class Replied(val line: String) : ExchangeResult
        data object NotSent : ExchangeResult
        data object SentNoReply : ExchangeResult
    }

    private suspend fun sendCommand(serial: DeviceSerial, command: String, idempotent: Boolean): String? {
        val lock = locks.computeIfAbsent(serial) { Mutex() }
        return lock.withLock {
            // Try existing warm session first; if it died before writing, start fresh once.
            sessions[serial]?.let { existing ->
                existing.idleJob?.cancel()
                when (val res = exchange(existing, command)) {
                    is ExchangeResult.Replied -> {
                        scheduleIdleDisconnect(serial, existing)
                        return@withLock res.line
                    }
                    ExchangeResult.SentNoReply -> {
                        sessions.remove(serial)
                        teardown(serial, existing)
                        if (!idempotent) {
                            throw UiAgentOutcomeUnknownException(
                                "Command was sent to the device but no reply arrived in time; outcome unknown (not retried).",
                            )
                        }
                    }
                    ExchangeResult.NotSent -> {
                        sessions.remove(serial)
                        teardown(serial, existing)
                    }
                }
            }
            val fresh = startSession(serial, retryOnStaleDeployment = true) ?: return@withLock null
            sessions[serial] = fresh
            when (val res = exchange(fresh, command)) {
                is ExchangeResult.Replied -> {
                    scheduleIdleDisconnect(serial, fresh)
                    res.line
                }
                ExchangeResult.SentNoReply -> {
                    sessions.remove(serial)
                    teardown(serial, fresh)
                    if (!idempotent) {
                        throw UiAgentOutcomeUnknownException(
                            "Command was sent to the device but no reply arrived in time; outcome unknown (not retried).",
                        )
                    }
                    null
                }
                ExchangeResult.NotSent -> {
                    sessions.remove(serial)
                    teardown(serial, fresh)
                    null
                }
            }
        }
    }

    private fun scheduleIdleDisconnect(serial: DeviceSerial, session: Session) {
        session.idleJob?.cancel()
        if (idleTimeoutMs <= 0L) return
        session.idleJob = scope.launch {
            delay(idleTimeoutMs)
            val lock = locks.computeIfAbsent(serial) { Mutex() }
            lock.withLock {
                if (sessions[serial] === session) {
                    sessions.remove(serial)
                    teardown(serial, session)
                }
            }
        }
    }

    private suspend fun startSession(serial: DeviceSerial, retryOnStaleDeployment: Boolean = false): Session? {
        val remotePath = deployment.ensureDeployed(serial) ?: return null
        val socketName = "androidworld-ui-${ProcessHandle.current().pid()}-${socketSeq.incrementAndGet()}"
        val ready = CompletableDeferred<Boolean>()
        val daemonJob = scope.launch {
            try {
                transport.executeStream(UiAgentCommand.serveRequest(serial, remotePath, socketName)).collect { event ->
                    if (event is AdbStreamEvent.Line && event.text.trim() == UiAgentCommand.READY_HEADER) {
                        ready.complete(true)
                    }
                }
            } finally {
                if (!ready.isCompleted) ready.complete(false)
            }
        }

        val started = withTimeoutOrNull(startTimeoutMs) { ready.await() } == true
        if (!started) {
            daemonJob.cancel()
            deployment.forget(serial)
            if (retryOnStaleDeployment) {
                return startSession(serial, retryOnStaleDeployment = false)
            }
            return null
        }

        val port = UiAgentCommand.parseForwardPort(transport.executeText(UiAgentCommand.forwardRequest(serial, socketName)))
        if (port == null) {
            daemonJob.cancel()
            return null
        }

        val socket = withContext(ioDispatcher) {
            runCatching { socketFactory(port) }.getOrNull()
        }
        if (socket == null) {
            daemonJob.cancel()
            runCatching { transport.executeText(UiAgentCommand.removeForwardRequest(serial, port)) }
            return null
        }

        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
        val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))
        return Session(daemonJob, port, socket, reader, writer)
    }

    private suspend fun exchange(session: Session, command: String): ExchangeResult {
        if (!session.daemonJob.isActive || session.socket.isClosed) return ExchangeResult.NotSent
        return withContext(ioDispatcher) {
            try {
                session.writer.write(command)
                session.writer.write('\n'.code)
                session.writer.flush()
            } catch (_: Exception) {
                return@withContext ExchangeResult.NotSent
            }
            try {
                val line = session.reader.readLine()
                if (line != null) ExchangeResult.Replied(line) else ExchangeResult.SentNoReply
            } catch (_: Exception) {
                ExchangeResult.SentNoReply
            }
        }
    }

    private suspend fun teardown(serial: DeviceSerial, session: Session) {
        session.idleJob?.cancel()
        withContext(NonCancellable + ioDispatcher) {
            runCatching {
                session.writer.write(UiAgentCommand.CMD_QUIT)
                session.writer.write('\n'.code)
                session.writer.flush()
            }
            runCatching { session.socket.close() }
            session.daemonJob.cancel()
            runCatching { transport.executeText(UiAgentCommand.removeForwardRequest(serial, session.localPort)) }
        }
    }

    private class Session(
        val daemonJob: Job,
        val localPort: Int,
        val socket: Socket,
        val reader: BufferedReader,
        val writer: BufferedWriter,
        @Volatile var idleJob: Job? = null,
    )

    private companion object {
        const val DEFAULT_CONNECT_TIMEOUT_MS = 2_000
        const val DEFAULT_READ_TIMEOUT_MS = 10_000
        const val DEFAULT_START_TIMEOUT_MS = 6_000L
        const val DEFAULT_IDLE_TIMEOUT_MS = 60_000L
    }
}
