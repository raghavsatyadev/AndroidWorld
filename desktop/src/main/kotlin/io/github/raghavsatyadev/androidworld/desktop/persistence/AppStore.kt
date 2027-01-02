package io.github.raghavsatyadev.androidworld.desktop.persistence

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Everything the app remembers between runs, in one JSON file. */
@Serializable
data class StoredState(
  val adbPathOverride: String? = null,
  val scrcpyPathOverride: String? = null,
  val captureDirectory: String? = null,
  val logcatBufferSizeKb: Int = 1024,
  val talkBackOnCommand: String? = null,
  val talkBackOffCommand: String? = null,
  val copyScreenshotsToClipboard: Boolean = true,
  val selectedSerial: String? = null,
  val selectedPackageSerial: String? = null,
  val selectedPackageName: String? = null,
  val logMinLevel: String? = null,
  val logPackageFilterOn: Boolean = true,
  val logWrap: Boolean = false,
  val lastView: String? = null,
  val mcpAccess: String = "Off",
  val mcpPort: Int = 0,
  val mcpToken: String? = null,
  val pinnedPackages: List<String> = emptyList(),
  val originalLocales: Map<String, String> = emptyMap(),
  /** Legacy light/dark flag; read only to migrate into [themeMode]. */
  val darkTheme: Boolean? = null,
  /** "LIGHT" or "DARK" (AppThemeMode storage form). */
  val themeMode: String? = null,
  /** Screen share stream settings (scrcpy max_size, max_fps, video_bit_rate). */
  val shareMaxSize: Int = 1280,
  val shareMaxFps: Int = 30,
  val shareBitRate: Int = 8_000_000,
  /**
   * Auto measures decode and link speed and picks the three settings above, again every so often.
   */
  val shareAuto: Boolean = false,
  /**
   * Most recent first, each `host:port` as
   * [io.github.raghavsatyadev.androidworld.core.domain.network.ProxyEndpoint.render] writes it.
   */
  val recentProxies: List<String> = emptyList(),
  val deepLinks: StoredDeepLinks = StoredDeepLinks(),
  val onboardingCompleted: Boolean = false,
)

/** The device deep-link launcher's history and remembered form options. */
@Serializable
data class StoredDeepLinks(
  val history: List<StoredDeepLink> = emptyList(),
  val lastPackage: String = "",
  val coldStart: Boolean = false,
  val commandExpanded: Boolean = false,
)

@Serializable
data class StoredDeepLink(
  val uri: String,
  val packageName: String = "",
  val lastRun: Long = 0,
  val handledBy: String = "",
)

/** Thread-safe read/modify/write over `~/.androidworld/state.json` (atomic replace on save). */
class AppStore(private val file: Path = defaultFile()) {
  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
    encodeDefaults = true
  }

  @Volatile
  private var needsPreSaveBackup = false

  @Volatile
  var state: StoredState = load()
    private set

  @Synchronized
  fun update(change: (StoredState) -> StoredState) {
    val next = change(state)
    if (next == state) return
    state = next
    runCatching { saveOrThrow(next) }
  }

  /** Updates the settings fields and throws if writing to disk fails. */
  @Synchronized
  fun writeSettingsBlocking(settings: io.github.raghavsatyadev.androidworld.core.domain.settings.SettingsState) {
    val next = state.copy(
      adbPathOverride = settings.adbPathOverride,
      scrcpyPathOverride = settings.scrcpyPathOverride,
      captureDirectory = settings.captureDirectory,
      logcatBufferSizeKb = settings.logcatBufferSizeKb,
      talkBackOnCommand = settings.talkBackOnCommand,
      talkBackOffCommand = settings.talkBackOffCommand,
    )
    saveOrThrow(next)
    state = next
  }

  /** The bearer token agents must send; created on first use. */
  fun mcpToken(): String = state.mcpToken ?: regenerateMcpToken()

  fun regenerateMcpToken(): String {
    val bytes = ByteArray(24).also(SecureRandom()::nextBytes)
    val token = bytes.joinToString("") { "%02x".format(it) }
    update { it.copy(mcpToken = token) }
    return token
  }

  private fun load(): StoredState {
    if (!Files.exists(file)) return StoredState()
    var lastError: Exception? = null
    repeat(3) { attempt ->
      try {
        return json.decodeFromString(StoredState.serializer(), Files.readString(file))
      } catch (e: java.io.IOException) {
        lastError = e
        if (attempt < 2) runCatching { Thread.sleep(100) }
      } catch (e: Exception) {
        lastError = e
        return@repeat
      }
    }
    needsPreSaveBackup = true
    runCatching {
      val backup = file.resolveSibling("${file.fileName}.corrupt-${System.currentTimeMillis()}")
      Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING)
      enforceOwnerOnlyFile(backup)
    }
    return StoredState()
  }

  private fun saveOrThrow(value: StoredState) {
    val parent = file.parent
    if (parent != null) {
      val existed = Files.exists(parent)
      Files.createDirectories(parent)
      if (!existed || parent == appDirectory()) {
        enforceOwnerOnlyDirectory(parent)
      }
    }
    if (needsPreSaveBackup && Files.exists(file)) {
      val backup = file.resolveSibling("${file.fileName}.bak-${System.currentTimeMillis()}")
      Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING)
      enforceOwnerOnlyFile(backup)
      needsPreSaveBackup = false
    }
    val tmp = file.resolveSibling("${file.fileName}.tmp")
    createOwnerOnlyEmptyFile(tmp)
    Files.writeString(tmp, json.encodeToString(StoredState.serializer(), value))
    enforceOwnerOnlyFile(tmp)
    try {
      Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    } catch (_: Exception) {
      Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING)
    }
    enforceOwnerOnlyFile(file)
  }

  companion object {
    private val OWNER_ONLY_FILE_PERMS = PosixFilePermissions.fromString("rw-------")
    private val OWNER_ONLY_DIR_PERMS = PosixFilePermissions.fromString("rwx------")

    private fun supportsPosix(path: Path): Boolean =
      "posix" in path.fileSystem.supportedFileAttributeViews()

    internal fun enforceOwnerOnlyFile(path: Path) {
      if (supportsPosix(path) && Files.exists(path)) {
        runCatching { Files.setPosixFilePermissions(path, OWNER_ONLY_FILE_PERMS) }
      }
    }

    internal fun enforceOwnerOnlyDirectory(path: Path) {
      if (supportsPosix(path) && Files.exists(path)) {
        runCatching { Files.setPosixFilePermissions(path, OWNER_ONLY_DIR_PERMS) }
      }
    }

    private fun createOwnerOnlyEmptyFile(path: Path) {
      runCatching { Files.deleteIfExists(path) }
      if (supportsPosix(path)) {
        Files.createFile(path, PosixFilePermissions.asFileAttribute(OWNER_ONLY_FILE_PERMS))
      }
    }

    fun appDirectory(): Path = Path.of(System.getProperty("user.home"), ".androidworld")

    fun defaultFile(): Path = appDirectory().resolve("state.json")
  }
}
