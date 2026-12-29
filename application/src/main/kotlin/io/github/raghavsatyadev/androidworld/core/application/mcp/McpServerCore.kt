package io.github.raghavsatyadev.androidworld.core.application.mcp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlinx.coroutines.CancellationException

/** One tool call of a session, for the call log in Settings. */
data class McpCallRecord(
    val summary: String,
    val atMillis: Long,
    val durationMillis: Long,
    val isError: Boolean,
    /** The `serial` the agent passed, or null for the device selected in the app. */
    val device: String? = null,
)

/** One connected agent, as the status-bar chip and Settings show it (design §8, §11). */
data class McpSession(
    val id: String,
    val clientName: String,
    val lastCall: String? = null,
    val lastCallAtMillis: Long? = null,
    val connectedAtMillis: Long = 0,
    val clientVersion: String? = null,
    val callCount: Int = 0,
    val errorCount: Int = 0,
    /** The last [MAX_RECENT_CALLS] calls, newest first. */
    val recentCalls: List<McpCallRecord> = emptyList(),
) {
    /** When the agent last did anything: its last tool call, or its `initialize` if it has made none. */
    val lastActiveMillis: Long get() = lastCallAtMillis ?: connectedAtMillis

    companion object {
        const val MAX_RECENT_CALLS = 20
    }
}

/** What the HTTP layer sends back: a JSON body, or nothing (202) for notifications only. */
data class McpReply(val body: String?, val sessionId: String? = null, val sessionGone: Boolean = false)

/**
 * The transport-independent MCP server (ADR 0015): JSON-RPC 2.0 over the methods `initialize`,
 * `ping`, `tools/list` and `tools/call` plus notifications, with protocol-version negotiation and
 * the access level checked on every call. Sessions are created at `initialize`.
 */
class McpServerCore(
    private val tools: List<McpTool>,
    private val access: () -> McpAccess,
    private val serverVersion: String,
    private val now: () -> Long = System::currentTimeMillis,
    private val newSessionId: () -> String = { java.util.UUID.randomUUID().toString() },
    private val onSessionEnded: (String) -> Unit = {},
    private val onAllSessionsEnded: () -> Unit = {},
) {
    private val sessions = java.util.concurrent.ConcurrentHashMap<String, McpSession>()
    private val disconnected = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** Sessions with their last call, newest first. */
    fun sessions(): List<McpSession> = sessions.values.sortedByDescending { it.lastActiveMillis }

    fun endSession(id: String) {
        sessions.remove(id)
        onSessionEnded(id)
    }

    fun endAllSessions() {
        sessions.clear()
        onAllSessionsEnded()
    }

    /** Ends [id] from the app side: its next request gets HTTP 404, so the agent starts a new session. */
    fun disconnect(id: String) {
        if (sessions.remove(id) != null) {
            disconnected += id
            onSessionEnded(id)
        }
    }

    /** Tools an agent sees at [level]: everything in Full control, read tools in Read only, none when Off. */
    fun visibleTools(level: McpAccess = access()): List<McpTool> = when (level) {
        McpAccess.Off -> emptyList()
        McpAccess.ReadOnly -> tools.filter { it.readOnly }
        McpAccess.FullControl -> tools
    }

    suspend fun handle(body: String, sessionId: String?): McpReply {
        if (sessionId != null && sessionId in disconnected) return McpReply(null, sessionGone = true)
        val parsed = try {
            Json.parseToJsonElement(body)
        } catch (error: Exception) {
            return McpReply(error(JsonNull, PARSE_ERROR, "Parse error: ${error.message}").toString())
        }
        if (sessionId != null && !sessions.containsKey(sessionId) && !isInitializeRequest(parsed)) {
            return McpReply(null, sessionGone = true)
        }
        return when (parsed) {
            is JsonArray -> {
                var created: String? = null
                val replies = parsed.mapNotNull { element ->
                    handleOne(element, sessionId).also { (_, id) -> if (id != null) created = id }.first
                }
                McpReply(if (replies.isEmpty()) null else JsonArray(replies).toString(), created)
            }
            else -> handleOne(parsed, sessionId).let { (reply, created) -> McpReply(reply?.toString(), created) }
        }
    }

    private fun isInitializeRequest(element: JsonElement): Boolean = when (element) {
        is JsonObject -> (element["method"] as? JsonPrimitive)?.contentOrNull == "initialize"
        is JsonArray -> element.any { (it as? JsonObject)?.get("method")?.let { m -> (m as? JsonPrimitive)?.contentOrNull == "initialize" } == true }
        else -> false
    }

    /** The reply (null for a notification) and the session created by `initialize`. */
    private suspend fun handleOne(element: JsonElement, sessionId: String?): Pair<JsonObject?, String?> {
        val message = element as? JsonObject ?: return error(JsonNull, INVALID_REQUEST, "Invalid request") to null
        val id = message["id"]
        val method = (message["method"] as? JsonPrimitive)?.contentOrNull
            ?: return (if (id == null) null else error(id, INVALID_REQUEST, "Missing method")) to null
        val params = message["params"] as? JsonObject ?: JsonObject(emptyMap())
        if (id == null) return null to null // notifications/initialized, notifications/cancelled, …
        return try {
            when (method) {
                "initialize" -> initialize(id, params)
                "ping" -> result(id, JsonObject(emptyMap())) to null
                "tools/list" -> result(id, buildJsonObject { put("tools", toolList()) }) to null
                "tools/call" -> callTool(id, params, sessionId) to null
                else -> error(id, METHOD_NOT_FOUND, "Method not found: $method") to null
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error(id, INTERNAL_ERROR, failure.message ?: failure.toString()) to null
        }
    }

    private fun initialize(id: JsonElement, params: JsonObject): Pair<JsonObject, String> {
        val requested = (params["protocolVersion"] as? JsonPrimitive)?.contentOrNull
        val version = if (requested in SUPPORTED_VERSIONS) requested!! else SUPPORTED_VERSIONS.last()
        val clientInfo = params["clientInfo"] as? JsonObject
        val clientName = clientInfo?.get("name")?.jsonPrimitive?.contentOrNull ?: "Agent"
        val clientVersion = (clientInfo?.get("version") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        val session = McpSession(newSessionId(), clientName.toDisplayName(), connectedAtMillis = now(), clientVersion = clientVersion)
        sessions[session.id] = session
        val result = buildJsonObject {
            put("protocolVersion", version)
            putJsonObject("capabilities") { putJsonObject("tools") { put("listChanged", false) } }
            putJsonObject("serverInfo") {
                put("name", MCP_SERVER_NAME)
                put("title", "AndroidWorld")
                put("version", serverVersion)
            }
            put(
                "instructions",
                "Drives the Android device selected in the AndroidWorld desktop app. Positions are in dp. " +
                    "Call get_ui before tapping; pass return_ui=true to actions to get the next screen in the same call; " +
                    "use screenshot annotate=true and tap mark=N where the UI tree does not show an element; pass serial to target another device.",
            )
        }
        return result(id, result) to session.id
    }

    private fun toolList(): JsonArray = buildJsonArray {
        visibleTools().forEach { tool ->
            add(
                buildJsonObject {
                    put("name", tool.name)
                    put("description", tool.description)
                    put("inputSchema", tool.inputSchema)
                    putJsonObject("annotations") {
                        put("readOnlyHint", tool.readOnly)
                        put("destructiveHint", tool.destructive)
                        put("openWorldHint", false)
                    }
                },
            )
        }
    }

    private suspend fun callTool(id: JsonElement, params: JsonObject, sessionId: String?): JsonObject {
        val name = (params["name"] as? JsonPrimitive)?.contentOrNull ?: return error(id, INVALID_PARAMS, "Missing tool name")
        val tool = tools.firstOrNull { it.name == name } ?: return error(id, INVALID_PARAMS, "Unknown tool: $name")
        if (tool !in visibleTools()) {
            val reason = if (access() == McpAccess.Off) "AndroidWorld: access is Off" else "AndroidWorld: $name needs Full control"
            return result(id, McpToolResult.error(reason).toJson())
        }
        val arguments = params["arguments"] as? JsonObject ?: JsonObject(emptyMap())
        val session = sessionId?.let(sessions::get)
        val clientName = session?.clientName ?: "Agent"
        val startedAt = now()
        val outcome = try {
            tool.call(arguments, McpCallContext(sessionId, clientName))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (bad: McpArgumentException) {
            McpToolResult.error("Invalid arguments: ${bad.message}")
        } catch (failure: Exception) {
            McpToolResult.error(failure.message ?: failure.toString())
        }
        if (session != null) {
            val finishedAt = now()
            val record = McpCallRecord(
                summary = describe(name, arguments),
                atMillis = finishedAt,
                durationMillis = finishedAt - startedAt,
                isError = outcome.isError,
                device = arguments.optionalString("serial"),
            )
            sessions.computeIfPresent(session.id) { _, current ->
                current.copy(
                    lastCall = record.summary,
                    lastCallAtMillis = finishedAt,
                    callCount = current.callCount + 1,
                    errorCount = current.errorCount + if (record.isError) 1 else 0,
                    recentCalls = (listOf(record) + current.recentCalls).take(McpSession.MAX_RECENT_CALLS),
                )
            }
        }
        return result(id, outcome.toJson())
    }

    private fun describe(name: String, arguments: JsonObject): String {
        val args = arguments.entries.filter { it.key != "serial" }.joinToString(", ") { (key, value) ->
            val text = (value as? JsonPrimitive)?.contentOrNull ?: value.toString()
            when (key) {
                "code" -> "code=******" // Wi-Fi pairing codes are never logged.
                in setOf("x", "y", "ref", "text", "package", "key") -> text.take(24)
                else -> "$key=${text.take(16)}"
            }
        }
        return "$name($args)"
    }

    private fun McpToolResult.toJson(): JsonObject = buildJsonObject {
        put(
            "content",
            buildJsonArray {
                content.forEach { item ->
                    add(
                        when (item) {
                            is McpContent.Text -> buildJsonObject {
                                put("type", "text")
                                put("text", item.text)
                            }
                            is McpContent.Image -> buildJsonObject {
                                put("type", "image")
                                put("data", item.base64)
                                put("mimeType", item.mimeType)
                            }
                        },
                    )
                }
            },
        )
        put("isError", isError)
    }

    private fun result(id: JsonElement, result: JsonObject) = buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", id)
        put("result", result)
    }

    private fun error(id: JsonElement, code: Int, message: String) = buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", id)
        putJsonObject("error") {
            put("code", code)
            put("message", message)
        }
    }

    /** "claude-code" → "Claude Code", as the status-bar chip names the agent. */
    private fun String.toDisplayName(): String = KNOWN_CLIENTS[lowercase()]
        ?: split('-', '_', ' ').filter(String::isNotEmpty).joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

    companion object {
        val SUPPORTED_VERSIONS = listOf("2025-03-26", "2025-06-18", "2025-11-25")
        const val PARSE_ERROR = -32700
        const val INVALID_REQUEST = -32600
        const val METHOD_NOT_FOUND = -32601
        const val INVALID_PARAMS = -32602
        const val INTERNAL_ERROR = -32603
        private val KNOWN_CLIENTS = mapOf(
            "claude-code" to "Claude Code",
            "codex-mcp-client" to "Codex",
            "codex" to "Codex",
            "cursor-vscode" to "Cursor",
            "gemini-cli-mcp-client" to "Gemini CLI",
        )
    }
}

/** Reads a required argument of a tool call. */
fun JsonObject.requireString(name: String): String =
    (this[name] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: throw McpArgumentException("'$name' is required")

fun JsonObject.optionalString(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

fun JsonObject.optionalDouble(name: String): Double? = (this[name] as? JsonPrimitive)?.let {
    it.contentOrNull?.toDoubleOrNull() ?: throw McpArgumentException("'$name' must be a number")
}

fun JsonObject.optionalBoolean(name: String): Boolean? = (this[name] as? JsonPrimitive)?.contentOrNull?.let {
    it.toBooleanStrictOrNull() ?: throw McpArgumentException("'$name' must be true or false")
}

