package io.github.raghavsatyadev.androidworld.desktop.persistence

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/**
 * Lets an AI agent read and set every AndroidWorld setting as one JSON file in `~/.androidworld`:
 * - `settings.current.json` holds every setting, rewritten at start and after each import.
 * - `settings-import.json`, written by the agent, is applied at start and within a few seconds
 *   while the app runs, then renamed to `settings-import.applied.json`.
 * - `settings-import.result.json` says what was applied, ignored or rejected.
 *
 * Import is a patch over [StoredState]: only the keys present change (`deepLinks` merges field by
 * field). The format is published as `docs/settings.schema.json`; see `docs/agent-settings.md`.
 */
class AgentSettingsFolder(private val store: AppStore, private val dir: Path = AppStore.appDirectory()) {

    /** Applies a waiting import before anything reads the settings. */
    fun applyPending() {
        runCatching { applyIfPresent() }
        runCatching { writeCurrent() }
    }

    fun start(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(POLL_MS)
                runCatching { if (applyIfPresent()) writeCurrent() }
            }
        }
    }

    private fun applyIfPresent(): Boolean {
        val drop = dir.resolve(IMPORT)
        if (!Files.isRegularFile(drop)) return false
        Files.writeString(dir.resolve(RESULT), importJson(Files.readString(drop)))
        Files.move(drop, dir.resolve(APPLIED), StandardCopyOption.REPLACE_EXISTING)
        return true
    }

    private fun writeCurrent() {
        Files.createDirectories(dir)
        Files.writeString(dir.resolve(CURRENT), exportJson())
    }

    fun exportJson(): String = json.encodeToString(JsonObject.serializer(), buildJsonObject {
        put("\$schema", SCHEMA_URL)
        put("schemaVersion", SCHEMA_VERSION)
        put("app", APP_ID)
        settingsTree(store.state).forEach { (k, v) -> put(k, v) }
    })

    /** Applies [text] and returns the result document as JSON. */
    fun importJson(text: String): String {
        val patch = try {
            json.parseToJsonElement(text).jsonObject
        } catch (e: Exception) {
            return result(emptyList(), emptyList(), listOf("Not a valid settings file: ${e.message}"))
        }
        val app = (patch["app"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: APP_ID
        if (app != APP_ID) return result(emptyList(), emptyList(), listOf("This file is for \"$app\""))
        val applied = mutableListOf<String>()
        val ignored = mutableListOf<String>()
        val errors = mutableListOf<String>()
        store.update { current ->
            val base = settingsTree(current)
            val merged = base.toMutableMap()
            for ((key, value) in patch) {
                when {
                    key in HEADER_KEYS -> Unit
                    key !in base -> ignored += key
                    key == "deepLinks" && value is JsonObject -> {
                        val old = base.getValue(key).jsonObject
                        ignored += (value.keys - old.keys).map { "deepLinks.$it" }
                        merged[key] = JsonObject(old + value.filterKeys { it in old })
                    }
                    else -> merged[key] = value
                }
            }
            // Check each changed key on its own, so one bad value doesn't block the rest.
            var next = current
            for (key in patch.keys.filter { it !in HEADER_KEYS && it in base }) {
                val trial = settingsTree(next).toMutableMap().apply { put(key, merged.getValue(key)) }
                val decoded = runCatching { decode(trial, next) }
                val problem = decoded.exceptionOrNull()?.message?.lineSequence()?.firstOrNull()
                    ?: decoded.getOrNull()?.let(::check)
                if (problem == null) {
                    next = decoded.getOrThrow()
                    applied += key
                } else {
                    errors += "$key: $problem"
                }
            }
            next
        }
        return result(applied, ignored, errors)
    }

    private fun settingsTree(state: StoredState): JsonObject =
        JsonObject(json.encodeToJsonElement(StoredState.serializer(), state).jsonObject - INTERNAL_KEYS)

    /** [tree] over [base]: the internal fields keep their current values. */
    private fun decode(tree: Map<String, kotlinx.serialization.json.JsonElement>, base: StoredState): StoredState {
        val full = json.encodeToJsonElement(StoredState.serializer(), base).jsonObject + tree
        return json.decodeFromJsonElement(StoredState.serializer(), JsonObject(full))
    }

    /** Returns what is wrong with [s], or null. */
    private fun check(s: StoredState): String? = when {
        s.mcpAccess !in MCP_ACCESS -> "mcpAccess must be one of $MCP_ACCESS"
        s.logMinLevel != null && s.logMinLevel !in LOG_LEVELS -> "logMinLevel must be null or one of $LOG_LEVELS"
        s.mcpPort !in 0..65535 -> "mcpPort must be 0 (any free port) to 65535"
        s.logcatBufferSizeKb <= 0 -> "logcatBufferSizeKb must be above 0"
        s.shareMaxSize < 0 || s.shareMaxFps <= 0 || s.shareBitRate <= 0 -> "share values must be above 0"
        else -> null
    }

    private fun result(applied: List<String>, ignored: List<String>, errors: List<String>): String =
        json.encodeToString(JsonObject.serializer(), buildJsonObject {
            put("ok", errors.isEmpty())
            put("applied", JsonArray(applied.map(::JsonPrimitive)))
            put("ignored", JsonArray(ignored.map(::JsonPrimitive)))
            put("errors", JsonArray(errors.map(::JsonPrimitive)))
            put("note", "Restart AndroidWorld for the window and the MCP server to use the new values.")
        })

    private companion object {
        const val SCHEMA_VERSION = 1
        const val APP_ID = "androidworld"
        const val SCHEMA_URL =
            "https://raw.githubusercontent.com/raghavsatyadev/AndroidWorld/master/docs/settings.schema.json"
        const val IMPORT = "settings-import.json"
        const val APPLIED = "settings-import.applied.json"
        const val RESULT = "settings-import.result.json"
        const val CURRENT = "settings.current.json"
        const val POLL_MS = 3_000L
        val HEADER_KEYS = setOf("\$schema", "schemaVersion", "app")

        /** What the app remembers about the session or a device, not a user choice. */
        val INTERNAL_KEYS = setOf("selectedSerial", "selectedPackageSerial", "selectedPackageName", "lastView", "originalLocales")
        val MCP_ACCESS = listOf("Off", "ReadOnly", "FullControl")
        val LOG_LEVELS = listOf("VERBOSE", "DEBUG", "INFO", "WARN", "ERROR", "ASSERT")
        val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }
    }
}
