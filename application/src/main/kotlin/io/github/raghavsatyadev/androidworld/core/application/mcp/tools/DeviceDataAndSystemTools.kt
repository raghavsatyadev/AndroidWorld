package io.github.raghavsatyadev.androidworld.core.application.mcp.tools

import io.github.raghavsatyadev.androidworld.core.application.commands.ShellCommandRunner
import io.github.raghavsatyadev.androidworld.core.application.commands.ShellResult
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.DeviceLinkResult
import io.github.raghavsatyadev.androidworld.core.application.deeplinks.LinkHandlers
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpArgumentException
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpTool
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpToolResult
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalBoolean
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalDouble
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalString
import io.github.raghavsatyadev.androidworld.core.application.mcp.requireString
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbShellCommand
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.content.ContentQueryResult
import io.github.raghavsatyadev.androidworld.core.domain.content.PimTable
import io.github.raghavsatyadev.androidworld.core.domain.sysconfig.DeviceSettingsCommands
import io.github.raghavsatyadev.androidworld.core.domain.sysconfig.ServiceListCommand
import io.github.raghavsatyadev.androidworld.core.domain.sysconfig.SettingsNamespace
import io.github.raghavsatyadev.androidworld.core.domain.sysconfig.SystemPropertyCommands
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

private val PIM_TABLES: Map<String, PimTable> = linkedMapOf(
    "contacts" to PimTable.Contacts,
    "sms_inbox" to PimTable.SmsInbox,
    "sms_sent" to PimTable.SmsSent,
    "call_log" to PimTable.CallLog,
    "calendar" to PimTable.Calendar,
)

private val NAMESPACE = str("namespace", "Settings table.", oneOf = SettingsNamespace.entries.map { it.cli })

private fun namespace(args: JsonObject): SettingsNamespace =
    SettingsNamespace.entries.firstOrNull { it.cli == args.optionalString("namespace") }
        ?: throw McpArgumentException("namespace must be system, secure or global")

/** The command's stdout; a tool failure when it did not run or exited non-zero. */
private suspend fun McpToolEnvironment.output(serial: DeviceSerial, command: AdbShellCommand, context: String): String =
    when (val result = ShellCommandRunner(transport).run(serial, command, 30.seconds)) {
        is ShellResult.Failed -> throw McpToolFailure("$context failed: ${result.reason}")
        is ShellResult.Ran -> {
            if (!result.succeeded) throw McpToolFailure("$context failed: ${result.stderr.ifBlank { result.stdout }.trim()}")
            result.stdout
        }
    }

/** Personal data, system properties / settings / services and deep links. */
fun deviceDataAndSystemTools(env: McpToolEnvironment): List<McpTool> = listOf(
    SimpleTool(
        "read_device_data",
        "Contacts, SMS, call log or calendar events on the device, newest first where dated.",
        readOnly = true,
        inputSchema = schema(
            SERIAL,
            str("table", "What to read.", required = true, oneOf = PIM_TABLES.keys.toList()),
            str("query", "Only rows containing this text."),
            int("limit", "1–500. Default 50."),
        ),
    ) { args, _ ->
        val serial = env.device(args)
        val table = PIM_TABLES[args.requireString("table")] ?: throw McpArgumentException("unknown table")
        val limit = (args.optionalDouble("limit") ?: 50.0).toInt().coerceIn(1, 500)
        val ran = when (val r = ShellCommandRunner(env.transport).run(serial, table.spec.command(), 60.seconds)) {
            is ShellResult.Failed -> throw McpToolFailure(r.reason)
            is ShellResult.Ran -> r
        }
        when (val result = table.spec.parse(ran.stdout, ran.stderr)) {
            ContentQueryResult.Empty -> McpToolResult.text("No ${table.noun} on this device.")
            is ContentQueryResult.PermissionDenied -> McpToolResult.error("Permission denied: ${result.message}")
            is ContentQueryResult.ProviderMissing -> McpToolResult.error("This device has no provider for ${table.noun}: ${result.message}")
            is ContentQueryResult.Error -> McpToolResult.error(result.message)
            is ContentQueryResult.Rows -> {
                val data = table.table(result.rows, TimeZone.currentSystemDefault())
                val query = args.optionalString("query")
                val lines = data.rows
                    .filter { row -> query == null || row.any { it.contains(query, ignoreCase = true) } }
                    .map { row -> row.joinToString(" | ") { it.replace("\n", " ").take(200) } }
                if (lines.isEmpty()) {
                    McpToolResult.text("No ${table.noun} match.")
                } else {
                    McpToolResult.text(data.headers.joinToString(" | ") + "\n" + truncated(limited(lines, limit), 24_000))
                }
            }
        }
    },
    SimpleTool(
        "system_info",
        "System properties, settings or running binder services. Pass key for one property or setting.",
        readOnly = true,
        inputSchema = schema(
            SERIAL,
            str("section", "What to read.", required = true, oneOf = listOf("properties", "settings", "services")),
            NAMESPACE,
            str("key", "Exact property name or setting key."),
            str("query", "Only lines containing this text."),
            int("limit", "1–1000. Default 100."),
        ),
    ) { args, _ ->
        val serial = env.device(args)
        val key = args.optionalString("key")
        val query = args.optionalString("query")
        val limit = (args.optionalDouble("limit") ?: 100.0).toInt().coerceIn(1, 1000)
        fun listing(lines: List<String>): McpToolResult {
            val matching = lines.filter { query == null || it.contains(query, ignoreCase = true) }
            return McpToolResult.text(truncated(limited(matching, limit), 24_000).ifEmpty { "Nothing matches." })
        }
        when (args.requireString("section")) {
            "properties" -> if (key != null) {
                val value = SystemPropertyCommands.parseValue(env.output(serial, SystemPropertyCommands.get(key), "getprop"))
                McpToolResult.text("$key = ${value.ifEmpty { "(not set)" }}")
            } else {
                listing(SystemPropertyCommands.parse(env.output(serial, SystemPropertyCommands.list, "getprop")).map { "${it.name} = ${it.value}" })
            }
            "settings" -> {
                val table = namespace(args)
                if (key != null) {
                    DeviceSettingsCommands.validateKey(key)?.let { throw McpArgumentException(it) }
                    val value = DeviceSettingsCommands.parseGet(env.output(serial, DeviceSettingsCommands.get(table, key), "settings get"))
                    McpToolResult.text("${table.cli} $key = ${value ?: "(not set)"}")
                } else {
                    val entries = DeviceSettingsCommands.parseList(env.output(serial, DeviceSettingsCommands.list(table), "settings list"))
                    listing(entries.map { "${it.key}=${it.value}" })
                }
            }
            "services" -> listing(
                ServiceListCommand.parse(env.output(serial, ServiceListCommand.list, "service list"))
                    .map { "${it.name}${it.interfaceName?.let { name -> "  [$name]" }.orEmpty()}" },
            )
            else -> throw McpArgumentException("section must be properties, settings or services")
        }
    },
    SimpleTool(
        "set_system_value",
        "Write or delete a setting (system/secure/global) or set a system property. Returns the value read back. " +
            "Some settings (adb, Wi-Fi, airplane mode) can disconnect the device.",
        readOnly = false,
        destructive = true,
        inputSchema = schema(
            SERIAL,
            str("target", "What to change.", required = true, oneOf = listOf("setting", "property")),
            str("key", "Setting key or property name.", required = true),
            str("value", "New value (required unless delete)."),
            NAMESPACE,
            bool("delete", "Settings only: delete the key."),
        ),
    ) { args, _ ->
        val serial = env.device(args)
        val key = args.requireString("key")
        val value = (args["value"] as? JsonPrimitive)?.contentOrNull
        val delete = args.optionalBoolean("delete") == true
        when (args.requireString("target")) {
            "setting" -> {
                val table = namespace(args)
                DeviceSettingsCommands.validateKey(key)?.let { throw McpArgumentException(it) }
                val command = if (delete) {
                    DeviceSettingsCommands.delete(table, key)
                } else {
                    DeviceSettingsCommands.put(table, key, value ?: throw McpArgumentException("value is required"))
                }
                env.output(serial, command, "settings ${if (delete) "delete" else "put"}")
                val now = DeviceSettingsCommands.parseGet(env.output(serial, DeviceSettingsCommands.get(table, key), "settings get"))
                val note = DeviceSettingsCommands.riskNote(key)?.let { "\n$it" }.orEmpty()
                McpToolResult.text("${table.cli} $key = ${now ?: "(not set)"}$note")
            }
            "property" -> {
                if (delete) throw McpArgumentException("properties can't be deleted; set an empty value")
                val wanted = value ?: throw McpArgumentException("value is required")
                SystemPropertyCommands.validate(key, wanted)?.let { throw McpArgumentException(it) }
                env.output(serial, SystemPropertyCommands.set(key, wanted), "setprop")
                val now = SystemPropertyCommands.parseValue(env.output(serial, SystemPropertyCommands.get(key), "getprop"))
                if (now == wanted) McpToolResult.text("$key = $now") else McpToolResult.error("$key was not changed; it is still \"$now\".")
            }
            else -> throw McpArgumentException("target must be setting or property")
        }
    },
    SimpleTool(
        "deep_links",
        "Deep link history from AndroidWorld; with url, also which apps on the device would handle it (launches nothing).",
        readOnly = true,
        inputSchema = schema(SERIAL, str("url", "Link to check."), str("package", "Check this app for the url.")),
    ) { args, _ ->
        val links = env.features.deepLinks.orUnavailable("Deep links")
        val history = links.history().joinToString("\n") { entry ->
            val app = entry.packageName.ifEmpty { entry.handledBy.ifEmpty { "any app" } }
            "${entry.uri}  ($app)"
        }.ifEmpty { "No deep link history." }
        val url = args.optionalString("url") ?: return@SimpleTool McpToolResult.text(history)
        val handlers = links.handlers(env.device(args), url, args.optionalString("package").orEmpty())
        val answer = when (handlers) {
            null -> "The device could not say who handles $url."
            is LinkHandlers.OpensDirectly -> "Opens in ${handlers.handler}."
            is LinkHandlers.Chooser -> "Shows a chooser: ${handlers.matches.joinToString()}"
            is LinkHandlers.BrowserFallback -> "Opens in the browser ${handlers.browser}; also declared by ${handlers.matches.joinToString()}"
            is LinkHandlers.HandledBy -> "Handled by ${handlers.handler}."
            is LinkHandlers.NotHandledBy -> "${handlers.packageName} does not handle it; matches: ${handlers.matches.joinToString()}"
            LinkHandlers.Nothing -> "No app handles $url."
        }
        McpToolResult.text("$answer\n\nHistory:\n$history")
    },
    SimpleTool(
        "open_deep_link",
        "Open a deep link on the device and record it in AndroidWorld's history.",
        readOnly = false,
        inputSchema = schema(
            SERIAL,
            str("url", "Link to open.", required = true),
            str("package", "Only this app. Default: any app."),
            bool("cold_start", "Stop the app first (am start -S)."),
        ),
    ) { args, _ ->
        val links = env.features.deepLinks.orUnavailable("Deep links")
        val result = links.open(
            env.device(args),
            args.requireString("url"),
            args.optionalString("package").orEmpty(),
            args.optionalBoolean("cold_start") == true,
        )
        when (result) {
            is DeviceLinkResult.Opened -> McpToolResult.text(result.raw.ifEmpty { "Opened." })
            is DeviceLinkResult.Failed -> McpToolResult.error(result.message)
        }
    },
)
