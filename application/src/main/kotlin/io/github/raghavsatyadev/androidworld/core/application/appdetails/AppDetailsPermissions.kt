package io.github.raghavsatyadev.androidworld.core.application.appdetails

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDetails
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDetailsParser
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionCommands
import io.github.raghavsatyadev.androidworld.core.domain.packages.PackageMetadataCommand

internal data class PermissionBatchOutcome(
    val details: AppDetails?,
    val notice: String,
)

internal suspend fun runResetAllPermissions(
    transport: AdbTransport,
    serial: DeviceSerial,
    packageName: String,
    names: List<String>,
    androidUserId: Int,
    dangerousPermissions: Set<String>,
): PermissionBatchOutcome {
    var failedCount = 0
    for (name in names) {
        val requests = PermissionCommands.reset(serial, packageName, name, androidUserId)
        if (requests.any { !transport.executeText(it).isCompletedOk() }) failedCount++
    }
    val dump = transport.executeText(PackageMetadataCommand.request(serial, packageName))
    val details = if (dump.isCompletedOk()) {
        AppDetailsParser.parse(packageName, dump.stdout, androidUserId, dangerousPermissions)
    } else null
    val notice = when {
        failedCount > 0 && dump.isCompletedOk() -> "Reset permissions ($failedCount failed)"
        failedCount > 0 -> "Reset permissions ($failedCount failed); refresh also failed"
        dump.isCompletedOk() -> "Permission state refreshed"
        else -> "Permission changed, but refresh failed"
    }
    return PermissionBatchOutcome(details, notice)
}

internal suspend fun runSinglePermissionChange(
    transport: AdbTransport,
    serial: DeviceSerial,
    packageName: String,
    requests: List<AdbDeviceRequest>,
    androidUserId: Int,
    dangerousPermissions: Set<String>,
): PermissionBatchOutcome {
    for (request in requests) {
        val result = transport.executeText(request)
        if (!result.isCompletedOk()) {
            val detail = (result.stderr + result.stdout).trim().ifEmpty { result.outcome.toString() }
            return PermissionBatchOutcome(null, "Permission change failed: $detail")
        }
    }
    val dump = transport.executeText(PackageMetadataCommand.request(serial, packageName))
    val details = if (dump.isCompletedOk()) {
        AppDetailsParser.parse(packageName, dump.stdout, androidUserId, dangerousPermissions)
    } else null
    val notice = if (dump.isCompletedOk()) "Permission state refreshed" else "Permission changed, but refresh failed"
    return PermissionBatchOutcome(details, notice)
}

internal fun AdbTextResult.isCompletedOk(): Boolean {
    val result = outcome
    return result is AdbOutcome.Completed && (result.exitCode == null || result.exitCode == 0)
}
