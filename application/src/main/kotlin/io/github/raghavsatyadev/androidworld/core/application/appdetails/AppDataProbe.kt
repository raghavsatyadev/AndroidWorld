package io.github.raghavsatyadev.androidworld.core.application.appdetails

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbShellCommand
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.adb.ShellToken
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDataAccess
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDataCommands
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDetails
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDetailsParser
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionCommands
import io.github.raghavsatyadev.androidworld.core.domain.apps.AppLifecycleCommands
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatPidCommand
import io.github.raghavsatyadev.androidworld.core.domain.packages.PackageMetadataCommand
import java.io.File

internal data class AppSnapshot(
    val androidUserId: Int,
    val dangerousPermissions: Set<String>,
    val details: AppDetails?,
    val detailsError: String?,
    val runningPid: String?,
)

internal suspend fun loadAppSnapshot(
    transport: AdbTransport,
    serial: DeviceSerial,
    packageName: String,
): AppSnapshot {
    val userResult = transport.executeText(
        AdbDeviceRequest(
            serial,
            AdbOperation.Shell(AdbShellCommand.of(ShellToken.Literal("am"), ShellToken.Literal("get-current-user"))),
        ),
    )
    val androidUserId = userResult.stdout.trim().toIntOrNull() ?: 0
    val dangerousResult = transport.executeText(PermissionCommands.listDangerous(serial))
    val dangerousPermissions = if (dangerousResult.isCompletedOk()) {
        PermissionCommands.parseDangerous(dangerousResult.stdout)
    } else {
        emptySet()
    }
    val dump = transport.executeText(PackageMetadataCommand.request(serial, packageName))
    val pid = transport.executeText(AdbDeviceRequest(serial, AdbOperation.Shell(LogcatPidCommand.pidOf(packageName))))
    return AppSnapshot(
        androidUserId = androidUserId,
        dangerousPermissions = dangerousPermissions,
        details = if (dump.isCompletedOk()) AppDetailsParser.parse(packageName, dump.stdout, androidUserId, dangerousPermissions) else null,
        detailsError = if (dump.isCompletedOk()) null else "dumpsys package failed: ${dump.outcome}",
        runningPid = pid.stdout.trim().takeIf { pid.isCompletedOk() && it.isNotEmpty() },
    )
}

internal suspend fun forceStopApp(transport: AdbTransport, serial: DeviceSerial, packageName: String): String? {
    val result = transport.executeText(AdbDeviceRequest(serial, AdbOperation.Shell(AppLifecycleCommands.forceStop(packageName))))
    if (result.isCompletedOk()) return null
    return (result.stderr + result.stdout).trim().ifEmpty { result.outcome.toString() }
}

internal suspend fun writeAppPrefsFile(
    transport: AdbTransport,
    serial: DeviceSerial,
    access: AppDataAccess,
    packageName: String,
    fileName: String,
    xmlBytes: ByteArray,
): String? {
    for (command in AppDataCommands.writeCommands("shared_prefs/$fileName", xmlBytes)) {
        val result = transport.executeText(AppDataCommands.inApp(serial, access, packageName, command))
        if (!result.isCompletedOk() || result.stderr.isNotBlank() || result.stdout.isNotBlank()) {
            return (result.stderr + result.stdout).trim().ifEmpty { result.outcome.toString() }
        }
    }
    return null
}

internal sealed interface AccessProbeResult {
    data class Found(val access: AppDataAccess) : AccessProbeResult
    data object None : AccessProbeResult
    data class Error(val reason: String) : AccessProbeResult
}

internal suspend fun probeAppDataAccess(
    transport: AdbTransport,
    serial: DeviceSerial,
    packageName: String,
): AccessProbeResult {
    val root = transport.executeText(AppDataCommands.shellUidRequest(serial))
    if (root.outcome !is AdbOutcome.Completed) return AccessProbeResult.Error("Could not reach device: ${root.outcome}")
    if (AppDataCommands.isRootUid(root)) return AccessProbeResult.Found(AppDataAccess.RootShell)

    val runAs = transport.executeText(AppDataCommands.runAsProbeRequest(serial, packageName))
    if (runAs.outcome !is AdbOutcome.Completed) return AccessProbeResult.Error("Could not reach device: ${runAs.outcome}")
    if (AppDataCommands.isNumericUid(runAs)) return AccessProbeResult.Found(AppDataAccess.RunAs)

    val su = transport.executeText(AppDataCommands.suProbeRequest(serial))
    if (su.outcome !is AdbOutcome.Completed) return AccessProbeResult.Error("Could not reach device: ${su.outcome}")
    if (AppDataCommands.isRootUid(su)) return AccessProbeResult.Found(AppDataAccess.Su)

    return AccessProbeResult.None
}

internal fun deleteTempDbCopy(localPath: String) {
    val parent = File(localPath).parentFile ?: return
    if (parent.name.startsWith("androidworld-db-")) {
        runCatching { parent.deleteRecursively() }
    }
}
