package io.github.raghavsatyadev.androidworld.core.domain.logcat

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbShellCommand
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.adb.ShellToken
import io.github.raghavsatyadev.androidworld.core.domain.adb.ShellValue

object LogcatCommand {
    fun request(serial: DeviceSerial, since: String? = null): AdbDeviceRequest {
        val tokens = mutableListOf<ShellToken>(
            ShellToken.Literal("logcat"),
            ShellToken.Literal("-v"),
            ShellToken.Literal("threadtime"),
        )
        if (!since.isNullOrBlank()) {
            tokens += ShellToken.Literal("-T")
            tokens += ShellToken.Value(ShellValue.of(since))
        }
        return AdbDeviceRequest(
            serial = serial,
            operation = AdbOperation.Shell(AdbShellCommand(tokens)),
            timeout = null,
        )
    }
}
