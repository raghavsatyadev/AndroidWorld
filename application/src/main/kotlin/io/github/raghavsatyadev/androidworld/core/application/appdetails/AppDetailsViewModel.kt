package io.github.raghavsatyadev.androidworld.core.application.appdetails

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDataAccess
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDataCommands
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDatabaseTransfer
import io.github.raghavsatyadev.androidworld.core.domain.appdata.AppDetailsParser
import io.github.raghavsatyadev.androidworld.core.domain.appdata.DatabaseCopy
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PrefEntry
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionCommands
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PermissionKind
import io.github.raghavsatyadev.androidworld.core.domain.appdata.PrefValue
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SharedPrefsParse
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SharedPrefsXml
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SqlResult
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SqliteEngine
import io.github.raghavsatyadev.androidworld.core.domain.appdata.SqliteSession
import io.github.raghavsatyadev.androidworld.core.domain.apps.AppLifecycleCommands
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.device.selectedSerialOrNull
import io.github.raghavsatyadev.androidworld.core.domain.dispatch.DispatcherProvider
import io.github.raghavsatyadev.androidworld.core.domain.logcat.LogcatPidCommand
import io.github.raghavsatyadev.androidworld.core.domain.packages.PackageMetadataCommand
import io.github.raghavsatyadev.androidworld.core.domain.deeplinks.DeepLinkAnalysisResult
import io.github.raghavsatyadev.androidworld.core.domain.deeplinks.DeepLinkAnalyzer
import io.github.raghavsatyadev.androidworld.core.domain.deeplinks.DeepLinkCommands
import io.github.raghavsatyadev.androidworld.core.domain.deeplinks.matches
import io.github.raghavsatyadev.androidworld.core.domain.deeplinks.allows
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Rows per database page; the UI pages by the same step. */
const val DATABASE_PAGE_SIZE = 100
private const val MAX_QUERY_ROWS = 500

private const val NO_ACCESS =
    "This app's files are private. Android lets other tools read them only through run-as, which needs " +
        "a debuggable build of the app, or on a rooted device / an emulator without Google Play."

/**
 * The Apps view's detail page for one package: everything `dumpsys package` reports, the running
 * process, and editors for its `shared_prefs/` files and `databases/`.
 *
 * File access is probed once per opened app ([FileAccessState]): a root adb shell, then `run-as`
 * (debuggable apps), then `su`. Edits stay local until saved; saving first force-stops the app so
 * its in-memory copy cannot overwrite the change, then writes the file back — prefs as XML through
 * [AppDataCommands.writeCommands], databases by pushing the checkpointed local copy
 * ([AppDatabaseTransfer]). Every operation runs one at a time, and results for an app that has
 * since been closed or replaced are dropped.
 */
class AppDetailsViewModel(
    private val scope: CoroutineScope,
    private val dispatchers: DispatcherProvider,
    private val transport: AdbTransport,
    private val databases: AppDatabaseTransfer,
    private val sqlite: SqliteEngine,
    selectedDeviceState: StateFlow<SelectedDeviceState>,
    private val deepLinkAnalyzer: DeepLinkAnalyzer? = null,
    private val confirmDiscard: suspend (title: String, detail: String) -> Boolean = { _, _ -> true },
) {
    private val _state = MutableStateFlow(AppDetailsState())
    val state: StateFlow<AppDetailsState> = _state.asStateFlow()

    private val currentSerial = selectedDeviceState
    private val work = Mutex()
    private var generation = 0L
    private var session: SqliteSession? = null
    private var sessionPath: String? = null
    private var loadedPrefs: List<PrefEntry> = emptyList()

    init {
        scope.launch(dispatchers.default) {
            selectedDeviceState.drop(1).collect { deviceState ->
                val current = _state.value
                if (current.serial == null) return@collect
                val onlineSerial = (deviceState as? SelectedDeviceState.Online)?.device?.serial
                when {
                    onlineSerial == current.serial -> _state.update { it.copy(deviceDisconnected = false) }
                    current.hasUnsavedChanges -> _state.update { it.copy(deviceDisconnected = true) }
                    deviceState is SelectedDeviceState.Disconnected -> _state.update { it.copy(deviceDisconnected = true) }
                    else -> handle(AppDetailsIntent.Close)
                }
            }
        }
    }

    fun handle(intent: AppDetailsIntent) {
        when (intent) {
            is AppDetailsIntent.Open -> confirmDiscardIfDirty { open(intent) }
            AppDetailsIntent.Close -> {
                generation++
                _state.value = AppDetailsState()
                enqueue { closeSession() }
            }
            AppDetailsIntent.Refresh -> _state.value.packageName?.let {
                confirmDiscardIfDirty { open(AppDetailsIntent.Open(it, _state.value.label ?: it, _state.value.icon)) }
            }
            AppDetailsIntent.AnalyzeDeepLinks -> analyzeDeepLinks()
            is AppDetailsIntent.OpenDeepLink -> openDeepLink(intent.uri)
            is AppDetailsIntent.GrantPermission -> changePermission(intent.name, PermissionChange.GRANT)
            is AppDetailsIntent.RevokePermission -> changePermission(intent.name, PermissionChange.REVOKE)
            is AppDetailsIntent.ResetPermission -> changePermission(intent.name, PermissionChange.RESET)
            AppDetailsIntent.ResetAllPermissions -> resetAllPermissions()
            is AppDetailsIntent.OpenPrefs -> confirmDiscardIfDirty { enqueue { openPrefs(intent.fileName) } }
            is AppDetailsIntent.PutPref -> putPref(intent)
            is AppDetailsIntent.RemovePref -> {
                val p = _state.value.prefs ?: return
                if (p.loading || p.readFailed) return
                updatePrefs { entries -> entries.filterNot { it.key == intent.key } }
            }
            AppDetailsIntent.SavePrefs -> enqueue { savePrefs() }
            AppDetailsIntent.RevertPrefs -> _state.update { s -> s.copy(prefs = s.prefs?.copy(entries = loadedPrefs, dirty = false, error = null)) }
            is AppDetailsIntent.OpenDatabase -> confirmDiscardIfDirty { enqueue { openDatabase(intent.fileName) } }
            is AppDetailsIntent.ShowTable -> enqueue { showPage(intent.table, 0) }
            is AppDetailsIntent.ShowPage -> enqueue { _state.value.database?.table?.let { showPage(it, intent.offset.coerceAtLeast(0)) } }
            is AppDetailsIntent.EditCell -> enqueue { editCell(intent) }
            is AppDetailsIntent.RunSql -> enqueue { runSql(intent.sql) }
            AppDetailsIntent.SaveDatabase -> enqueue { saveDatabase() }
            AppDetailsIntent.RevertDatabase -> enqueue { _state.value.database?.fileName?.let { openDatabase(it) } }
        }
    }

    private fun confirmDiscardIfDirty(action: () -> Unit) {
        val current = _state.value
        if (!current.hasUnsavedChanges) {
            action()
            return
        }
        val dirtyFiles = listOfNotNull(
            current.prefs?.takeIf { it.dirty }?.fileName,
            current.database?.takeIf { it.dirty }?.fileName,
        ).joinToString(", ")
        scope.launch(dispatchers.default) {
            if (confirmDiscard("Discard unsaved changes?", "You have unsaved edits in $dirtyFiles. Discard them?")) {
                action()
            }
        }
    }

    private fun open(intent: AppDetailsIntent.Open) {
        val serial = currentSerial.value.selectedSerialOrNull ?: return
        val myGeneration = ++generation
        _state.value = AppDetailsState(serial = serial, packageName = intent.packageName, label = intent.label, icon = intent.icon)
        scope.launch(dispatchers.io) {
            work.withLock {
                closeSession()
                val snapshot = loadAppSnapshot(transport, serial, intent.packageName)
                if (myGeneration != generation) return@withLock
                _state.update {
                    it.copy(
                        details = snapshot.details,
                        androidUserId = snapshot.androidUserId,
                        dangerousPermissions = snapshot.dangerousPermissions,
                        detailsError = snapshot.detailsError,
                        runningPid = snapshot.runningPid,
                    )
                }
                restoreDeepLinksFromCache(myGeneration)
                val probe = probeAppDataAccess(transport, serial, intent.packageName)
                if (myGeneration != generation) return@withLock
                val access = when (probe) {
                    is AccessProbeResult.Found -> probe.access
                    AccessProbeResult.None -> {
                        _state.update { it.copy(access = FileAccessState.Unavailable(NO_ACCESS)) }
                        return@withLock
                    }
                    is AccessProbeResult.Error -> {
                        _state.update { it.copy(access = FileAccessState.Error(probe.reason)) }
                        return@withLock
                    }
                }
                val listResult = transport.executeText(inApp(serial, access, intent.packageName, AppDataCommands.LIST_COMMAND))
                if (myGeneration != generation) return@withLock
                if (listResult.outcome !is AdbOutcome.Completed) {
                    _state.update { it.copy(access = FileAccessState.Error("Could not list app files: ${listResult.outcome}")) }
                    return@withLock
                }
                val listing = AppDataCommands.parseListing(listResult)
                _state.update {
                    it.copy(access = FileAccessState.Available(access), sharedPrefsFiles = listing.sharedPrefs, databaseFiles = listing.databases)
                }
            }
        }
    }

    private suspend fun restoreDeepLinksFromCache(expectedGeneration: Long) {
        val analyzer = deepLinkAnalyzer ?: return
        val snapshot = _state.value
        val serial = snapshot.serial ?: return
        val packageName = snapshot.packageName ?: return
        val result = analyzer.analyze(serial, snapshot.androidUserId, packageName, snapshot.details?.versionCode,
            snapshot.details?.lastUpdateTime, snapshot.details?.codePath, refresh = false)
        if (expectedGeneration != generation) return
        if (result is DeepLinkAnalysisResult.Success) _state.update { it.copy(deepLinks = result.analysis) }
    }

    private enum class PermissionChange { GRANT, REVOKE, RESET }

    private fun changePermission(name: String, change: PermissionChange) {
        val snapshot = _state.value
        val serial = snapshot.serial ?: return
        val packageName = snapshot.packageName ?: return
        val permission = snapshot.details?.permissions?.firstOrNull { it.name == name } ?: return
        if (permission.kind != PermissionKind.RUNTIME || !permission.mutable) return
        applyPermissionRequests(name) {
            when (change) {
                PermissionChange.GRANT -> listOf(PermissionCommands.grant(serial, packageName, name, snapshot.androidUserId))
                PermissionChange.REVOKE -> listOf(PermissionCommands.revoke(serial, packageName, name, snapshot.androidUserId))
                PermissionChange.RESET -> PermissionCommands.reset(serial, packageName, name, snapshot.androidUserId)
            }
        }
    }

    private fun resetAllPermissions() {
        val snapshot = _state.value
        val serial = snapshot.serial ?: return
        val packageName = snapshot.packageName ?: return
        val names = snapshot.details?.permissions.orEmpty().filter { it.resettable }.map { it.name }
        if (names.isEmpty()) return
        val myGeneration = generation
        scope.launch(dispatchers.io) {
            work.withLock {
                if (myGeneration != generation) return@withLock
                _state.update { it.copy(permissionBusy = "all permissions", notice = null) }
                val outcome = runResetAllPermissions(
                    transport, serial, packageName, names, snapshot.androidUserId, snapshot.dangerousPermissions,
                )
                if (myGeneration != generation) return@withLock
                _state.update { it.copy(permissionBusy = null, details = outcome.details ?: it.details, notice = outcome.notice) }
            }
        }
    }

    /** Runs [requests] in order, stopping at the first failure, then trusts only a fresh `dumpsys`. */
    private fun applyPermissionRequests(busy: String, requests: () -> List<AdbDeviceRequest>) {
        val snapshot = _state.value
        val serial = snapshot.serial ?: return
        val packageName = snapshot.packageName ?: return
        val myGeneration = generation
        scope.launch(dispatchers.io) {
            work.withLock {
                if (myGeneration != generation) return@withLock
                _state.update { it.copy(permissionBusy = busy, notice = null) }
                val outcome = runSinglePermissionChange(
                    transport, serial, packageName, requests(), snapshot.androidUserId, snapshot.dangerousPermissions,
                )
                if (myGeneration != generation) return@withLock
                _state.update { it.copy(permissionBusy = null, details = outcome.details ?: it.details, notice = outcome.notice) }
            }
        }
    }

    private fun analyzeDeepLinks() {
        val analyzer = deepLinkAnalyzer ?: run {
            _state.update { it.copy(deepLinksError = "Android SDK apkanalyzer is not available") }
            return
        }
        val snapshot = _state.value
        val serial = snapshot.serial ?: return
        val packageName = snapshot.packageName ?: return
        val myGeneration = generation
        _state.update { it.copy(deepLinksLoading = true, deepLinksError = null) }
        scope.launch(dispatchers.io) {
            val result = analyzer.analyze(serial, snapshot.androidUserId, packageName, snapshot.details?.versionCode,
                snapshot.details?.lastUpdateTime, snapshot.details?.codePath, refresh = true)
            if (myGeneration != generation) return@launch
            _state.update { state -> when (result) {
                is DeepLinkAnalysisResult.Success -> state.copy(deepLinks = result.analysis, deepLinksLoading = false)
                is DeepLinkAnalysisResult.Failure -> state.copy(deepLinksLoading = false, deepLinksError = result.message)
                DeepLinkAnalysisResult.NoCache -> state.copy(deepLinksLoading = false)
            } }
        }
    }

    private fun openDeepLink(uri: String) {
        val snapshot = _state.value
        val serial = snapshot.serial ?: return
        val packageName = snapshot.packageName ?: return
        if (snapshot.deepLinks?.catalog?.targets.orEmpty().flatMap { it.patterns }.none { it.matches(uri) }) {
            _state.update { it.copy(notice = "URI does not match an exported static intent filter") }
            return
        }
        val host = Regex("""^[A-Za-z][A-Za-z0-9+.-]*://([^/:?#]+)""").find(uri)?.groupValues?.get(1)
        val verification = snapshot.deepLinks?.verifications?.firstOrNull { it.host.equals(host, true) }
        if (verification != null && !verification.allows(uri)) {
            _state.update { it.copy(notice = "URI is excluded by the active Dynamic App Links rules") }
            return
        }
        val myGeneration = generation
        scope.launch(dispatchers.io) {
            val result = transport.executeText(DeepLinkCommands.open(serial, packageName, uri))
            if (myGeneration != generation) return@launch
            _state.update { it.copy(notice = if (result.completed()) "Deep link opened" else "Open failed: ${(result.stderr + result.stdout).trim()}") }
        }
    }

    // ---- SharedPreferences ----

    private suspend fun openPrefs(fileName: String) {
        val (serial, packageName, access) = target() ?: return
        closeSession()
        _state.update { it.copy(prefs = PrefsEditorState(fileName), database = null, notice = null) }
        val read = transport.executeText(inApp(serial, access, packageName, AppDataCommands.catCommand("shared_prefs/$fileName")))
        val parsed = if (read.completed()) SharedPrefsXml.parse(read.stdout) else SharedPrefsParse.Malformed("could not read the file: ${read.outcome}")
        if (_state.value.prefs?.fileName != fileName) return
        val failed = parsed is SharedPrefsParse.Malformed
        loadedPrefs = (parsed as? SharedPrefsParse.Parsed)?.entries.orEmpty()
        _state.update {
            it.copy(
                prefs = PrefsEditorState(
                    fileName = fileName,
                    entries = loadedPrefs,
                    loading = false,
                    readFailed = failed,
                    error = (parsed as? SharedPrefsParse.Malformed)?.let { m -> "Not a SharedPreferences file (${m.reason})" },
                ),
            )
        }
    }

    private fun putPref(intent: AppDetailsIntent.PutPref) {
        val prefs = _state.value.prefs ?: return
        if (prefs.loading || prefs.readFailed) return
        val key = intent.key.trim()
        val value = PrefValue.fromInput(intent.type, intent.valueInput)
        val entries = prefs.entries
        val error = when {
            key.isEmpty() -> "The key cannot be empty"
            value == null -> "\"${intent.valueInput}\" is not a valid ${intent.type.label}"
            key != intent.originalKey && entries.any { it.key == key } -> "\"$key\" already exists"
            else -> null
        }
        if (error != null) {
            _state.update { s -> s.copy(prefs = s.prefs?.copy(error = error)) }
            return
        }
        updatePrefs { current ->
            val entry = PrefEntry(key, value!!)
            val index = current.indexOfFirst { it.key == intent.originalKey }
            if (intent.originalKey == null || index < 0) current + entry else current.toMutableList().apply { set(index, entry) }
        }
    }

    private fun updatePrefs(transform: (List<PrefEntry>) -> List<PrefEntry>) {
        _state.update { s -> s.copy(prefs = s.prefs?.let { it.copy(entries = transform(it.entries), dirty = true, error = null) }) }
    }

    private suspend fun savePrefs() {
        if (_state.value.deviceDisconnected) return
        val (serial, packageName, access) = target() ?: return
        val prefs = _state.value.prefs ?: return
        if (prefs.loading || prefs.readFailed) return
        _state.update { it.copy(prefs = prefs.copy(saving = true, error = null)) }
        forceStopApp(transport, serial, packageName)?.let { stopError ->
            _state.update { s -> s.copy(prefs = s.prefs?.copy(saving = false, error = "Could not stop $packageName before saving: $stopError")) }
            return
        }
        val xml = SharedPrefsXml.serialize(prefs.entries).encodeToByteArray()
        writeAppPrefsFile(transport, serial, access, packageName, prefs.fileName, xml)?.let { writeError ->
            _state.update { s -> s.copy(prefs = s.prefs?.copy(saving = false, error = "Save failed: $writeError")) }
            return
        }
        openPrefs(prefs.fileName)
        _state.update { it.copy(notice = "Saved ${prefs.fileName} — the app was stopped so it reloads the new values") }
    }

    // ---- Databases ----

    private suspend fun openDatabase(fileName: String) {
        val (serial, packageName, access) = target() ?: return
        closeSession()
        loadedPrefs = emptyList()
        _state.update { it.copy(database = DatabaseEditorState(fileName), prefs = null, notice = null) }
        when (val copy = databases.pull(serial, access, packageName, fileName)) {
            is DatabaseCopy.Failed -> _state.update { s -> s.copy(database = s.database?.copy(loading = false, error = copy.reason)) }
            is DatabaseCopy.Pulled -> {
                val opened = runCatching { sqlite.open(copy.localPath) }
                val newSession = opened.getOrElse { failure ->
                    deleteTempDbCopy(copy.localPath)
                    _state.update { s -> s.copy(database = s.database?.copy(loading = false, error = "Not a readable SQLite database: ${failure.message}")) }
                    return
                }
                session = newSession
                sessionPath = copy.localPath
                val tables = newSession.tables()
                _state.update { s -> s.copy(database = s.database?.copy(tables = tables, loading = false)) }
                tables.firstOrNull()?.let { showPage(it, 0) }
            }
        }
    }

    private suspend fun showPage(table: String, offset: Long) {
        val current = session ?: return
        val page = current.page(table, offset, DATABASE_PAGE_SIZE)
        _state.update { s -> s.copy(database = s.database?.copy(table = table, page = page, offset = offset, loading = false)) }
    }

    private suspend fun editCell(intent: AppDetailsIntent.EditCell) {
        val current = session ?: return
        val database = _state.value.database ?: return
        val table = database.table ?: return
        val rowId = database.page?.rowIds?.getOrNull(intent.rowIndex)
        if (rowId == null) {
            _state.update { s -> s.copy(database = s.database?.copy(error = "Rows of $table cannot be edited here (the table has no rowid)")) }
            return
        }
        val error = current.updateCell(table, rowId, intent.column, intent.value)
        _state.update { s -> s.copy(database = s.database?.copy(dirty = s.database.dirty || error == null, error = error)) }
        showPage(table, database.offset)
    }

    private suspend fun runSql(sql: String) {
        val current = session ?: return
        val result = current.execute(sql, MAX_QUERY_ROWS)
        _state.update { s ->
            s.copy(database = s.database?.copy(queryResult = result, dirty = s.database.dirty || result is SqlResult.Updated, error = null))
        }
        _state.value.database?.let { db -> db.table?.let { showPage(it, db.offset) } }
        if (result is SqlResult.Updated) {
            // Statements may have created or dropped tables.
            val tables = current.tables()
            _state.update { s -> s.copy(database = s.database?.copy(tables = tables)) }
        }
    }

    private suspend fun saveDatabase() {
        if (_state.value.deviceDisconnected) return
        val (serial, packageName, access) = target() ?: return
        val current = session ?: return
        val path = sessionPath ?: return
        val database = _state.value.database ?: return
        _state.update { s -> s.copy(database = s.database?.copy(saving = true, error = null)) }
        forceStopApp(transport, serial, packageName)?.let { stopError ->
            _state.update { s -> s.copy(database = s.database?.copy(saving = false, error = "Could not stop $packageName before saving: $stopError")) }
            return
        }
        current.checkpoint()
        val error = databases.push(serial, access, packageName, database.fileName, path)
        _state.update { s ->
            s.copy(
                database = s.database?.copy(saving = false, dirty = error != null && database.dirty, error = error),
                notice = if (error == null) "Saved ${database.fileName} — the app was stopped so it reopens the new data" else null,
            )
        }
    }

    // ---- shared ----

    private fun enqueue(block: suspend () -> Unit) {
        val myGeneration = generation
        scope.launch(dispatchers.io) {
            work.withLock { if (myGeneration == generation) block() }
        }
    }

    private data class Target(val serial: DeviceSerial, val packageName: String, val access: AppDataAccess)

    private fun target(): Target? {
        val s = _state.value
        val access = (s.access as? FileAccessState.Available)?.access ?: return null
        return Target(s.serial ?: return null, s.packageName ?: return null, access)
    }

    private fun closeSession() {
        runCatching { session?.close() }
        val path = sessionPath
        session = null
        sessionPath = null
        if (path != null) deleteTempDbCopy(path)
    }

    private fun inApp(serial: DeviceSerial, access: AppDataAccess, packageName: String, inner: String) =
        AppDataCommands.inApp(serial, access, packageName, inner)

    private fun AdbTextResult.completed(): Boolean = isCompletedOk()
}
