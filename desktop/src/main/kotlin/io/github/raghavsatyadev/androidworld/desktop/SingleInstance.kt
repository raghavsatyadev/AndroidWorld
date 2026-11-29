package io.github.raghavsatyadev.androidworld.desktop

import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.channels.FileChannel
import java.nio.channels.FileLock
import java.nio.file.StandardOpenOption
import kotlin.concurrent.thread

/**
 * Keeps AndroidWorld to one running copy. The first copy holds a file lock and listens on a
 * loopback port; a later launch finds the lock taken and coordinates with it:
 * - GUI launch when GUI is running: asks it to raise its window and exits.
 * - GUI launch when headless `--mcp` is running: asks the headless server to shut down (`handoff`),
 *   waits for the lock, and starts the desktop window on the same MCP port.
 * - `--mcp` launch when any copy is running: exits cleanly without disturbing it.
 */
object SingleInstance {
    private const val SHOW = "show"
    private const val HANDOFF = "handoff"
    private const val REPLY_SHOWN = "shown"
    private const val REPLY_HANDING_OFF = "handing_off"
    private val dir = File(System.getProperty("user.home"), ".androidworld")
    private val lockFile = File(dir, "instance.lock")
    private val portFile = File(dir, "instance.port")

    // Held for the life of the process; a dropped reference could let the lock be collected.
    private var channel: FileChannel? = null
    private var lock: FileLock? = null
    private var server: ServerSocket? = null

    /**
     * Returns `true` when this is the owning copy, or `false` when an existing copy remains owner.
     * In [headless] mode, a later GUI launch invokes [onHandoff] so headless can exit and release the lock.
     */
    fun acquire(
        headless: Boolean = false,
        onShow: () -> Unit = {},
        onHandoff: () -> Unit = {},
    ): Boolean {
        dir.mkdirs()
        repeat(2) { attempt ->
            val opened = FileChannel.open(lockFile.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
            val held = runCatching { opened.tryLock() }.getOrNull()
            if (held != null) {
                channel = opened
                lock = held
                listen(headless, onShow, onHandoff)
                return true
            }
            opened.close()
            if (headless) return false
            val reply = askRunningCopy(SHOW)
            if (reply == REPLY_HANDING_OFF && attempt == 0) {
                if (waitForLockRelease()) return@repeat
            }
            return reply == null
        }
        return false
    }

    fun release() {
        runCatching { server?.close() }
        runCatching { lock?.release() }
        runCatching { channel?.close() }
        server = null
        lock = null
        channel = null
    }

    private fun listen(headless: Boolean, onShow: () -> Unit, onHandoff: () -> Unit) {
        val bound = runCatching { ServerSocket(0, 10, InetAddress.getLoopbackAddress()) }.getOrNull() ?: return
        server = bound
        portFile.writeText(bound.localPort.toString())
        thread(isDaemon = true, name = "single-instance") {
            while (!bound.isClosed) {
                val client = runCatching { bound.accept() }.getOrNull() ?: break
                client.use {
                    it.soTimeout = 2_000
                    val line = runCatching { it.getInputStream().bufferedReader().readLine() }.getOrNull()
                    if (line == SHOW || line == HANDOFF) {
                        val reply = if (headless) REPLY_HANDING_OFF else REPLY_SHOWN
                        runCatching {
                            it.getOutputStream().write("$reply\n".toByteArray())
                            it.getOutputStream().flush()
                        }
                        if (headless) {
                            onHandoff()
                            return@thread
                        } else {
                            onShow()
                        }
                    }
                }
            }
        }
    }

    private fun askRunningCopy(command: String): String? {
        repeat(30) {
            val port = runCatching { portFile.readText().trim().toInt() }.getOrNull()
            if (port != null) {
                val reply = runCatching {
                    Socket(InetAddress.getLoopbackAddress(), port).use { socket ->
                        socket.soTimeout = 2_000
                        socket.getOutputStream().write("$command\n".toByteArray())
                        socket.getOutputStream().flush()
                        socket.getInputStream().bufferedReader().readLine() ?: REPLY_SHOWN
                    }
                }.getOrNull()
                if (reply != null) return reply
            }
            Thread.sleep(100)
        }
        return null
    }

    private fun waitForLockRelease(): Boolean {
        repeat(30) {
            val probe = runCatching {
                FileChannel.open(lockFile.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
            }.getOrNull() ?: return false
            val free = runCatching { probe.tryLock()?.also { it.release() } != null }.getOrDefault(false)
            runCatching { probe.close() }
            if (free) return true
            Thread.sleep(100)
        }
        return false
    }
}
