package io.github.raghavsatyadev.androidworld.core.application.mcp.tools

import io.github.raghavsatyadev.androidworld.core.application.mcp.McpTool
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpToolResult
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalString
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbShellCommand
import io.github.raghavsatyadev.androidworld.core.domain.adb.ShellToken
import io.github.raghavsatyadev.androidworld.core.domain.adb.ShellValue

/**
 * Diagnostics & lifecycle MCP tools: releasing Android's single `UiAutomation` slot before
 * instrumentation tests, inspecting scheduled JobScheduler/WorkManager jobs, and reading a
 * bounded summary of the latest app crash.
 */
fun diagnosticsTools(env: McpToolEnvironment): List<McpTool> = listOf(
    SimpleTool(
        "release_ui_agent",
        "Disconnect AndroidWorld's warm on-device UiAutomation helper immediately so Espresso / UI Automator / " +
            "connectedAndroidTest can claim Android's single UiAutomation slot. It reconnects automatically on the next get_ui.",
        readOnly = false,
        inputSchema = schema(SERIAL),
    ) { args, _ ->
        val serial = env.device(args)
        env.uiAgent?.release(serial)
        McpToolResult.text("Released on-device UI agent on $serial.")
    },
    SimpleTool(
        "get_work_jobs",
        "Inspect scheduled WorkManager / JobScheduler jobs for an app (state, unsatisfied constraints, backoff). " +
            "Default: the app in front.",
        readOnly = true,
        inputSchema = schema(SERIAL, str("package", "Package name (defaults to foreground app).")),
    ) { args, _ ->
        val serial = env.device(args)
        val pkg = env.packageOrForeground(serial, args)
        val request = AdbDeviceRequest(
            serial,
            AdbOperation.Shell(
                AdbShellCommand.of(
                    ShellToken.Literal("dumpsys"),
                    ShellToken.Literal("jobscheduler"),
                    ShellToken.Value(ShellValue.of(pkg)),
                ),
            ),
        )
        val output = env.requireShell(request, "get_work_jobs").stdout
        McpToolResult.text(summarizeJobScheduler(pkg, output))
    },
    SimpleTool(
        "get_last_crash",
        "Bounded summary of the most recent fatal crash in the crash log buffer (optionally filtered by package).",
        readOnly = true,
        inputSchema = schema(SERIAL, str("package", "Optional package filter (omit to see latest crash on device).")),
    ) { args, _ ->
        val serial = env.device(args)
        val pkg = args.optionalString("package")?.takeIf { it.isNotBlank() }
        val request = AdbDeviceRequest(
            serial,
            AdbOperation.Shell(
                AdbShellCommand.of(
                    ShellToken.Literal("logcat"),
                    ShellToken.Literal("-b"),
                    ShellToken.Literal("crash"),
                    ShellToken.Literal("-d"),
                    ShellToken.Literal("-v"),
                    ShellToken.Literal("brief"),
                    ShellToken.Literal("-t"),
                    ShellToken.Literal("160"),
                ),
            ),
        )
        val output = env.requireShell(request, "get_last_crash").stdout
        McpToolResult.text(summarizeLastCrash(output, pkg))
    },
)

/** Extracts compact per-job summaries from `dumpsys jobscheduler <pkg>`. */
internal fun summarizeJobScheduler(pkg: String, dumpsys: String): String {
    if (dumpsys.isBlank()) return "No JobScheduler data returned for $pkg."
    val lines = dumpsys.lines()
    val jobs = mutableListOf<String>()
    val current = mutableListOf<String>()
    var inJob = false

    fun flush() {
        if (current.isNotEmpty()) {
            jobs += current.joinToString("\n")
            current.clear()
        }
        inJob = false
    }

    for (raw in lines) {
        val trimmed = raw.trim()
        if (trimmed.startsWith("JOB #")) {
            flush()
            inJob = true
            current += trimmed
            continue
        }
        if (!inJob) continue
        if (trimmed.isEmpty() || trimmed.startsWith("Active jobs:") || trimmed.startsWith("Pending queue:")) {
            flush()
            continue
        }
        if (
            trimmed.startsWith("Service:") ||
            trimmed.startsWith("Tag:") ||
            trimmed.startsWith("Required constraints:") ||
            trimmed.startsWith("Satisfied constraints:") ||
            trimmed.startsWith("Unsatisfied constraints:") ||
            trimmed.startsWith("Extras:") ||
            trimmed.startsWith("State:") ||
            trimmed.startsWith("Backoff:") ||
            trimmed.startsWith("Ready:") ||
            trimmed.contains("SystemJobService")
        ) {
            current += "  $trimmed"
        }
    }
    flush()

    val pkgPattern = Regex("(^|[^A-Za-z0-9_.])${Regex.escape(pkg)}([^A-Za-z0-9_.]|$)")
    val matching = jobs.filter { pkgPattern.containsMatchIn(it) }
    if (matching.isEmpty()) return "No scheduled jobs found for $pkg."
    val shown = matching.take(MAX_JOBS)
    val suffix = if (matching.size > MAX_JOBS) "\n... (${matching.size - MAX_JOBS} more jobs omitted)" else ""
    return "Jobs for $pkg (${matching.size}):\n" + shown.joinToString("\n\n") + suffix
}

/** Extracts the most recent fatal crash block (max 60 lines) from `logcat -b crash -d`. */
internal fun summarizeLastCrash(logcat: String, packageFilter: String?): String {
    val lines = logcat.lines().filter { it.isNotBlank() && !it.startsWith("---------") }
    if (lines.isEmpty()) return "No crashes in the crash log buffer."

    val blocks = mutableListOf<MutableList<String>>()
    for (line in lines) {
        if (line.contains("FATAL EXCEPTION:") || line.contains("*** *** *** ***")) {
            blocks += mutableListOf(line)
        } else if (blocks.isNotEmpty()) {
            blocks.last() += line
        }
    }
    val candidate = if (packageFilter != null) {
        blocks.lastOrNull { block -> block.any { it.contains(packageFilter, ignoreCase = true) } }
    } else {
        blocks.lastOrNull()
    }
    if (candidate == null) {
        return if (packageFilter != null) {
            "No fatal crash found for $packageFilter in the crash log buffer."
        } else {
            lines.takeLast(MAX_CRASH_LINES).joinToString("\n")
        }
    }
    val clipped = candidate.take(MAX_CRASH_LINES)
    val suffix = if (candidate.size > MAX_CRASH_LINES) "\n... (${candidate.size - MAX_CRASH_LINES} lines omitted)" else ""
    return clipped.joinToString("\n") + suffix
}

private const val MAX_JOBS = 25
private const val MAX_CRASH_LINES = 60
