package io.github.raghavsatyadev.androidworld.core.application.mcp

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** AI coding agents that AndroidWorld can register its MCP server with in one click. */
enum class McpClient(val displayName: String) {
    ClaudeCode("Claude Code"),
    Antigravity("Antigravity"),
    Cursor("Cursor"),
    VsCode("VS Code"),
    GeminiCli("Gemini CLI"),
    Codex("Codex"),
    Windsurf("Windsurf"),
}

sealed interface McpClientConnection {
    data class Connected(val client: McpClient, val target: String) : McpClientConnection
    data class NotFound(val client: McpClient, val hint: String) : McpClientConnection
    data class Failed(val client: McpClient, val reason: String) : McpClientConnection
}

/** Minimal file I/O abstraction so [McpClientConnector] stays pure and testable. */
interface McpConfigFileStore {
    fun exists(path: String): Boolean
    fun readText(path: String): String
    fun writeText(path: String, content: String)
}

/**
 * Registers the local AndroidWorld MCP server across popular AI coding agents (Claude Code,
 * Antigravity, Cursor, VS Code, Gemini CLI, Codex, Windsurf) while preserving all existing config.
 */
class McpClientConnector(
    private val claudeCode: ClaudeCodeConnector,
    private val files: McpConfigFileStore,
    private val home: String,
    private val appData: String?,
    private val osName: String,
) {
    private val prettyJson = Json { prettyPrint = true }

    suspend fun connect(client: McpClient, url: String, token: String): McpClientConnection = when (client) {
        McpClient.ClaudeCode -> connectClaudeCode(url, token)
        McpClient.Antigravity -> connectAntigravity(url, token)
        McpClient.Cursor -> writeJsonServer(
            client = client,
            path = "$home/.cursor/mcp.json",
            rootKey = "mcpServers",
            entry = httpEntry(urlKey = "url", url = url, token = token),
        )
        McpClient.VsCode -> writeJsonServer(
            client = client,
            path = vsCodeMcpPath(),
            rootKey = "servers",
            entry = httpEntry(urlKey = "url", url = url, token = token, type = "http"),
        )
        McpClient.GeminiCli -> writeJsonServer(
            client = client,
            path = "$home/.gemini/settings.json",
            rootKey = "mcpServers",
            entry = httpEntry(urlKey = "httpUrl", url = url, token = token),
        )
        McpClient.Codex -> writeCodexToml(url, token)
        McpClient.Windsurf -> writeJsonServer(
            client = client,
            path = "$home/.codeium/windsurf/mcp_config.json",
            rootKey = "mcpServers",
            entry = httpEntry(urlKey = "serverUrl", url = url, token = token),
        )
    }

    private suspend fun connectClaudeCode(url: String, token: String): McpClientConnection =
        when (val res = claudeCode.connect(url, token)) {
            ClaudeCodeConnection.Connected -> McpClientConnection.Connected(McpClient.ClaudeCode, "claude mcp (user scope)")
            ClaudeCodeConnection.CliNotFound -> McpClientConnection.NotFound(McpClient.ClaudeCode, "Claude Code CLI not found on PATH")
            is ClaudeCodeConnection.Failed -> McpClientConnection.Failed(McpClient.ClaudeCode, res.reason)
        }

    private fun connectAntigravity(url: String, token: String): McpClientConnection {
        val primary = "$home/.gemini/config/mcp_config.json"
        val legacy = "$home/.gemini/antigravity/mcp_config.json"
        val entry = httpEntry(urlKey = "url", url = url, token = token)
        val first = writeJsonServer(McpClient.Antigravity, primary, "mcpServers", entry)
        if (first is McpClientConnection.Failed) return first
        if (files.exists(legacy)) {
            val second = writeJsonServer(McpClient.Antigravity, legacy, "mcpServers", entry)
            if (second is McpClientConnection.Failed) return second
        }
        return first
    }

    private fun writeJsonServer(
        client: McpClient,
        path: String,
        rootKey: String,
        entry: JsonObject,
    ): McpClientConnection = runCatching {
        val existing = if (files.exists(path)) {
            val raw = files.readText(path).trim()
            if (raw.isEmpty()) JsonObject(emptyMap()) else Json.parseToJsonElement(raw) as? JsonObject
                ?: error("Expected a JSON object in $path")
        } else {
            JsonObject(emptyMap())
        }
        val currentServers = (existing[rootKey] as? JsonObject).orEmpty()
        val updatedServers = JsonObject(currentServers + (MCP_SERVER_NAME to entry))
        val updatedRoot = JsonObject(existing + (rootKey to updatedServers))
        files.writeText(path, prettyJson.encodeToString(JsonObject.serializer(), updatedRoot) + "\n")
        McpClientConnection.Connected(client, path)
    }.getOrElse { e ->
        McpClientConnection.Failed(client, e.message ?: "Could not update $path")
    }

    private fun writeCodexToml(url: String, token: String): McpClientConnection {
        val path = "$home/.codex/config.toml"
        return runCatching {
            val existing = if (files.exists(path)) files.readText(path) else ""
            val updated = upsertCodexMcpSection(existing, url, token)
            files.writeText(path, updated)
            McpClientConnection.Connected(McpClient.Codex, path)
        }.getOrElse { e ->
            McpClientConnection.Failed(McpClient.Codex, e.message ?: "Could not update $path")
        }
    }

    private fun vsCodeMcpPath(): String = when {
        osName.startsWith("Windows", ignoreCase = true) -> {
            val base = appData?.takeIf { it.isNotBlank() } ?: "$home/AppData/Roaming"
            "$base/Code/User/mcp.json"
        }
        osName.contains("Mac", ignoreCase = true) -> "$home/Library/Application Support/Code/User/mcp.json"
        else -> "$home/.config/Code/User/mcp.json"
    }

    private fun httpEntry(urlKey: String, url: String, token: String, type: String? = null): JsonObject = buildJsonObject {
        if (type != null) put("type", type)
        put(urlKey, url)
        putJsonObject("headers") {
            put("Authorization", "Bearer $token")
        }
    }
}

/** Standard `mcpServers` JSON snippet for copying into any other MCP client. */
fun mcpConfigSnippet(url: String, token: String): String {
    val pretty = Json { prettyPrint = true }
    val obj = buildJsonObject {
        putJsonObject("mcpServers") {
            putJsonObject(MCP_SERVER_NAME) {
                put("url", JsonPrimitive(url))
                putJsonObject("headers") {
                    put("Authorization", JsonPrimitive("Bearer $token"))
                }
            }
        }
    }
    return pretty.encodeToString(JsonObject.serializer(), obj)
}

/** Replaces or appends `[mcp_servers.androidworld]` in Codex CLI's `config.toml`. */
internal fun upsertCodexMcpSection(toml: String, url: String, token: String): String {
    val header = "[mcp_servers.$MCP_SERVER_NAME]"
    val section = buildString {
        appendLine(header)
        appendLine("url = \"${escapeToml(url)}\"")
        append("http_headers = { \"Authorization\" = \"Bearer ${escapeToml(token)}\" }")
    }
    val lines = toml.lines()
    val startIdx = lines.indexOfFirst { it.trim() == header }
    if (startIdx < 0) {
        val trimmed = toml.trimEnd()
        return if (trimmed.isEmpty()) "$section\n" else "$trimmed\n\n$section\n"
    }
    var endIdx = startIdx + 1
    while (endIdx < lines.size && !lines[endIdx].trimStart().startsWith("[")) {
        endIdx++
    }
    val before = lines.subList(0, startIdx).joinToString("\n").trimEnd()
    val after = lines.subList(endIdx, lines.size).joinToString("\n").trimStart('\n')
    return buildString {
        if (before.isNotEmpty()) {
            append(before)
            append("\n\n")
        }
        append(section)
        append("\n")
        if (after.isNotEmpty()) {
            append("\n")
            append(after.trimEnd())
            append("\n")
        }
    }
}

private fun escapeToml(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")
