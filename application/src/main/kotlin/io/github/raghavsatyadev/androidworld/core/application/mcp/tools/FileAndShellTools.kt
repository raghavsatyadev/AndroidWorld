package io.github.raghavsatyadev.androidworld.core.application.mcp.tools

import io.github.raghavsatyadev.androidworld.core.application.commands.ShellCommandRunner
import io.github.raghavsatyadev.androidworld.core.application.commands.ShellResult
import io.github.raghavsatyadev.androidworld.core.application.files.ListResult
import io.github.raghavsatyadev.androidworld.core.application.files.LocalItem
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpArgumentException
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpTool
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpToolResult
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalBoolean
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalDouble
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalString
import io.github.raghavsatyadev.androidworld.core.application.mcp.requireString
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbShellCommand
import io.github.raghavsatyadev.androidworld.core.domain.adb.ShellToken
import io.github.raghavsatyadev.androidworld.core.domain.adb.ShellValue
import io.github.raghavsatyadev.androidworld.core.domain.files.FileScope
import io.github.raghavsatyadev.androidworld.core.domain.files.RemotePath
import java.io.File
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.json.JsonObject

private val APP_PACKAGE = str("package", "A debuggable app's package, to work in its private data (run-as). Omit for device storage.")

private fun fileScope(args: JsonObject): FileScope {
    val pkg = args.optionalString("package") ?: return FileScope.Device
    if (!FileScope.PACKAGE_NAME.matches(pkg)) throw McpArgumentException("'$pkg' is not a package name")
    return FileScope.App(pkg)
}

private fun devicePath(path: String): String {
    if (!path.startsWith("/")) throw McpArgumentException("device paths must be absolute: $path")
    return RemotePath.normalize(path)
}

private fun hostFile(path: String): File =
    File(path).also { if (!it.isAbsolute) throw McpArgumentException("paths on this computer must be absolute: $path") }

/** Device files, shell and APK install. */
fun fileAndShellTools(env: McpToolEnvironment): List<McpTool> = listOf(
    SimpleTool(
        "list_files",
        "Files in a device folder. Default: /sdcard, or the app's data folder with package.",
        readOnly = true,
        inputSchema = schema(SERIAL, str("path", "Absolute device folder."), APP_PACKAGE, int("limit", "1–1000. Default 200.")),
    ) { args, _ ->
        val serial = env.device(args)
        val scope = fileScope(args)
        val path = devicePath(args.optionalString("path") ?: scope.home)
        val limit = (args.optionalDouble("limit") ?: 200.0).toInt().coerceIn(1, 1000)
        when (val result = env.features.files.orUnavailable("The file browser").list(serial, scope, path)) {
            is ListResult.Listed -> {
                val lines = result.listing.entries.map { e ->
                    val name = if (e.isDirectory) "${e.name}/" else e.name
                    "${e.permissions}  ${e.size ?: "-"}  ${e.modified}  $name${e.linkTarget?.let { " -> $it" }.orEmpty()}"
                }
                McpToolResult.text("$path\n" + limited(lines, limit).ifEmpty { "(empty)" })
            }
            ListResult.Denied -> McpToolResult.error("Permission denied: $path")
            ListResult.NotADirectory -> McpToolResult.error("Not a folder: $path")
            is ListResult.Failed -> McpToolResult.error(result.reason)
        }
    },
    SimpleTool(
        "push_file",
        "Copy a file or folder from this computer into a device folder, replacing files with the same name.",
        readOnly = false,
        destructive = true,
        inputSchema = schema(
            SERIAL,
            str("local", "Absolute path on this computer.", required = true),
            str("folder", "Absolute device folder to copy into.", required = true),
            APP_PACKAGE,
        ),
    ) { args, _ ->
        val serial = env.device(args)
        val local = hostFile(args.requireString("local"))
        if (!local.exists()) throw McpToolFailure("$local does not exist.")
        val folder = devicePath(args.requireString("folder"))
        val error = env.features.files.orUnavailable("The file browser")
            .push(serial, fileScope(args), LocalItem(local.path, local.isDirectory), folder)
        if (error != null) McpToolResult.error(error) else McpToolResult.text("Pushed ${local.name} to $folder.")
    },
    SimpleTool(
        "pull_file",
        "Copy a file or folder from the device into a folder on this computer. With package, single files only.",
        readOnly = false,
        inputSchema = schema(
            SERIAL,
            str("remote", "Absolute device path.", required = true),
            str("folder", "Absolute folder on this computer.", required = true),
            APP_PACKAGE,
        ),
    ) { args, _ ->
        val serial = env.device(args)
        val remote = devicePath(args.requireString("remote"))
        val folder = hostFile(args.requireString("folder"))
        val error = env.features.files.orUnavailable("The file browser")
            .pull(serial, fileScope(args), remote, isFolder = false, localFolder = folder.path)
        if (error != null) McpToolResult.error(error) else McpToolResult.text("Pulled to ${File(folder, RemotePath.name(remote))}")
    },
    SimpleTool(
        "run_shell",
        "Run a command line in the device shell (sh -c) and return its exit code and output (long output is cut).",
        readOnly = false,
        destructive = true,
        inputSchema = schema(
            SERIAL,
            str("command", "Shell command line.", required = true),
            int("timeout_seconds", "1–300. Default 30."),
        ),
    ) { args, _ ->
        val serial = env.device(args)
        val command = AdbShellCommand.of(
            ShellToken.Literal("sh"),
            ShellToken.Literal("-c"),
            ShellToken.Value(ShellValue.of(args.requireString("command"))),
        )
        val timeout = (args.optionalDouble("timeout_seconds") ?: 30.0).toInt().coerceIn(1, 300).seconds
        when (val result = ShellCommandRunner(env.transport).run(serial, command, timeout)) {
            is ShellResult.Failed -> McpToolResult.error(result.reason)
            is ShellResult.Ran -> {
                val text = buildString {
                    append("exit ${result.exitCode ?: "unknown"}")
                    if (result.stdout.isNotBlank()) append("\n").append(truncated(result.stdout.trimEnd()))
                    if (result.stderr.isNotBlank()) append("\nstderr:\n").append(truncated(result.stderr.trimEnd(), 4_000))
                }
                if (result.succeeded) McpToolResult.text(text) else McpToolResult.error(text)
            }
        }
    },
    SimpleTool(
        "install_apk",
        "Install (or update, keeping data) an APK from this computer on the device.",
        readOnly = false,
        destructive = true,
        inputSchema = schema(
            SERIAL,
            str("path", "Absolute path of the .apk on this computer.", required = true),
            bool("grant_permissions", "Grant all runtime permissions (-g)."),
            bool("allow_downgrade", "Allow an older version code (-d)."),
            bool("test_only", "Allow a test-only APK (-t)."),
        ),
    ) { args, _ ->
        val serial = env.device(args)
        val apk = hostFile(args.requireString("path"))
        if (!apk.isFile || !apk.name.endsWith(".apk", ignoreCase = true)) throw McpToolFailure("$apk is not an APK file.")
        val argv = buildList {
            add("install")
            add("-r")
            if (args.optionalBoolean("grant_permissions") == true) add("-g")
            if (args.optionalBoolean("allow_downgrade") == true) add("-d")
            if (args.optionalBoolean("test_only") == true) add("-t")
            add(apk.path)
        }
        val result = env.transport.executeText(AdbDeviceRequest(serial, AdbOperation.Host(argv), 5.minutes))
        val output = (result.stdout.trim() + "\n" + result.stderr.trim()).trim()
        val outcome = result.outcome
        val installed = outcome is AdbOutcome.Completed && (outcome.exitCode == null || outcome.exitCode == 0) && "Success" in output
        if (installed) {
            McpToolResult.text("Installed ${apk.name} on $serial.")
        } else {
            McpToolResult.error("Install of ${apk.name} failed: ${truncated(output.ifEmpty { outcome.toString() }, 2_000)}")
        }
    },
)
