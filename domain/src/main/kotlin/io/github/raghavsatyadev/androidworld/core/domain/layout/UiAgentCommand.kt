package io.github.raghavsatyadev.androidworld.core.domain.layout

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbShellCommand
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.adb.ShellToken
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Duration.Companion.seconds

/**
 * Command builders and wire protocol helpers for the on-device `UiAgentMain` entry point.
 *
 * The helper runs as a warm `app_process` daemon listening on an abstract UNIX socket
 * (`localabstract:<socketName>`), forwarded to a dynamically allocated localhost TCP port via
 * `adb forward tcp:0 localabstract:<socketName>`.
 */
object UiAgentCommand {
    const val READY_HEADER = "ANDROIDWORLD-UI-AGENT 1"
    const val CMD_TREE = "tree"
    const val CMD_SHOT = "shot"
    const val CMD_PING = "ping"
    const val CMD_QUIT = "quit"

    private const val MAIN_CLASS = "io.github.raghavsatyadev.androidworld.core.devicehelper.UiAgentMain"

    /** Starts the warm on-device UI daemon listening on [socketName]. */
    fun serveRequest(serial: DeviceSerial, remotePath: String, socketName: String): AdbDeviceRequest {
        val literals = listOf("CLASSPATH=$remotePath", "app_process", "/", MAIN_CLASS, "serve", socketName)
        return AdbDeviceRequest(
            serial,
            AdbOperation.Shell(AdbShellCommand.of(*literals.map { ShellToken.Literal(it) }.toTypedArray())),
        )
    }

    /** Forwards a dynamically allocated host TCP port to the daemon's abstract socket. */
    fun forwardRequest(serial: DeviceSerial, socketName: String): AdbDeviceRequest =
        AdbDeviceRequest(
            serial,
            AdbOperation.Host(listOf("forward", "tcp:0", "localabstract:$socketName")),
            timeout = 10.seconds,
        )

    /** Removes a previously created host TCP forward. */
    fun removeForwardRequest(serial: DeviceSerial, localPort: Int): AdbDeviceRequest =
        AdbDeviceRequest(
            serial,
            AdbOperation.Host(listOf("forward", "--remove", "tcp:$localPort")),
            timeout = 5.seconds,
        )

    /** Parses the port number printed by `adb forward tcp:0 ...`. */
    fun parseForwardPort(result: AdbTextResult): Int? {
        if (result.outcome !is AdbOutcome.Completed) return null
        val code = result.outcome.exitCode
        if (code != null && code != 0) return null
        return result.stdout.trim().toIntOrNull()?.takeIf { it in 1..65535 }
    }

    /** Encodes a `type` command carrying arbitrary UTF-8 [text] as Base64 on one line. */
    @OptIn(ExperimentalEncodingApi::class)
    fun encodeTypeCommand(text: String): String = "type ${Base64.encode(text.encodeToByteArray())}"

    fun encodeTapCommand(x: Int, y: Int): String = "tap $x $y"

    fun encodeLongPressCommand(x: Int, y: Int, durationMs: Int): String = "longpress $x $y $durationMs"

    fun encodeSwipeCommand(x1: Int, y1: Int, x2: Int, y2: Int, durationMs: Int): String =
        "swipe $x1 $y1 $x2 $y2 $durationMs"

    fun encodeKeyCommand(keyCode: Int): String = "key $keyCode"
}
