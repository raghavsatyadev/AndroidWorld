package io.github.raghavsatyadev.androidworld.core.application.appdetails

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDataAccess
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDataCommands
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDataListing
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDatabaseTransfer
import io.github.raghavsatyadev.androidworld.core.domain.appdata.DatabaseCopy
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PrefEntry
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SharedPrefsParse
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SharedPrefsXml
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SqlResult
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SqliteEngine

import java.io.File

sealed interface AppDataRead<out T> {
    data class Read<T>(val value: T) : AppDataRead<T>

    data class Failed(val reason: String) : AppDataRead<Nothing>
}

private sealed interface AccessProbe {
    data class Found(val access: AppDataAccess) : AccessProbe
    data object None : AccessProbe
    data class Error(val reason: String) : AccessProbe
}

/**
 * Read-only access to an app's shared preferences and databases (ADR 0011) for the MCP data tools:
 * the same access probe as App details (root shell, run-as, su), files read with `cat`, databases
 * pulled to a host copy and queried there, so nothing on the device changes.
 */
class AppDataReader(
    private val transport: AdbTransport,
    private val databases: AppDatabaseTransfer,
    private val sqlite: SqliteEngine,
) {
    suspend fun access(serial: DeviceSerial, packageName: String): AppDataAccess? =
        (probeAccess(serial, packageName) as? AccessProbe.Found)?.access

    private suspend fun probeAccess(serial: DeviceSerial, packageName: String): AccessProbe {
        val rootResult = transport.executeText(AppDataCommands.shellUidRequest(serial))
        if (rootResult.outcome !is AdbOutcome.Completed) return AccessProbe.Error("adb failed: ${rootResult.outcome}")
        if (AppDataCommands.isRootUid(rootResult)) return AccessProbe.Found(AppDataAccess.RootShell)

        val runAsResult = transport.executeText(AppDataCommands.runAsProbeRequest(serial, packageName))
        if (runAsResult.outcome !is AdbOutcome.Completed) return AccessProbe.Error("adb failed: ${runAsResult.outcome}")
        if (AppDataCommands.isNumericUid(runAsResult)) return AccessProbe.Found(AppDataAccess.RunAs)

        val suResult = transport.executeText(AppDataCommands.suProbeRequest(serial))
        if (suResult.outcome !is AdbOutcome.Completed) return AccessProbe.Error("adb failed: ${suResult.outcome}")
        if (AppDataCommands.isRootUid(suResult)) return AccessProbe.Found(AppDataAccess.Su)

        return AccessProbe.None
    }

    suspend fun listing(serial: DeviceSerial, packageName: String): AppDataRead<Pair<AppDataAccess, AppDataListing>> {
        val access = when (val probe = probeAccess(serial, packageName)) {
            is AccessProbe.Found -> probe.access
            AccessProbe.None -> return noAccess(packageName)
            is AccessProbe.Error -> return AppDataRead.Failed("Could not reach device for $packageName: ${probe.reason}")
        }
        val listResult = transport.executeText(AppDataCommands.inApp(serial, access, packageName, AppDataCommands.LIST_COMMAND))
        if (listResult.outcome !is AdbOutcome.Completed) {
            return AppDataRead.Failed("Could not list private files of $packageName: ${listResult.outcome}")
        }
        val listing = AppDataCommands.parseListing(listResult)
        return AppDataRead.Read(access to listing)
    }

    suspend fun preferences(serial: DeviceSerial, packageName: String, access: AppDataAccess, fileName: String): AppDataRead<List<PrefEntry>> {
        val read = transport.executeText(AppDataCommands.inApp(serial, access, packageName, AppDataCommands.catCommand("shared_prefs/$fileName")))
        if (read.outcome !is AdbOutcome.Completed) return AppDataRead.Failed("Couldn't read shared_prefs/$fileName: ${read.outcome}")
        return when (val parsed = SharedPrefsXml.parse(read.stdout)) {
            is SharedPrefsParse.Parsed -> AppDataRead.Read(parsed.entries)
            is SharedPrefsParse.Malformed -> AppDataRead.Failed("shared_prefs/$fileName is not a preferences file: ${parsed.reason}")
        }
    }

    /** Runs [sql] (a query) on a fresh host copy of the database; the copy is discarded afterwards. */
    suspend fun query(serial: DeviceSerial, packageName: String, access: AppDataAccess, fileName: String, sql: String, maxRows: Int): AppDataRead<SqlResult> {
        val copy = databases.pull(serial, access, packageName, fileName)
        if (copy is DatabaseCopy.Failed) return AppDataRead.Failed(copy.reason)
        val localPath = (copy as DatabaseCopy.Pulled).localPath
        return try {
            val session = sqlite.open(localPath)
            try {
                AppDataRead.Read(session.execute(sql, maxRows))
            } finally {
                session.close()
            }
        } finally {
            deleteTempCopy(localPath)
        }
    }

    private fun deleteTempCopy(localPath: String) {
        val parent = File(localPath).parentFile ?: return
        if (parent.name.startsWith("androidworld-db-")) {
            runCatching { parent.deleteRecursively() }
        }
    }

    private fun noAccess(packageName: String) = AppDataRead.Failed(
        "Can't read the private files of $packageName: it is not debuggable (run-as) and the device is not rooted.",
    )
}
