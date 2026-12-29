package io.github.raghavsatyadev.androidworld.core.application.mcp.tools

import io.github.raghavsatyadev.androidworld.core.application.emulator.CliResult
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpArgumentException
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpTool
import io.github.raghavsatyadev.androidworld.core.application.mcp.McpToolResult
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalBoolean
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalDouble
import io.github.raghavsatyadev.androidworld.core.application.mcp.optionalString
import io.github.raghavsatyadev.androidworld.core.application.mcp.requireString
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesIntent
import io.github.raghavsatyadev.androidworld.core.domain.sdk.SystemImage
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull

/** How long manage_avd waits for a boot or wipe before answering that it is still running. */
private const val AVD_WAIT_MS = 25_000L // under the ~60 s request timeout of common MCP clients

/** A background AVD boot or wipe: [running] while it runs, then its outcome in [note]. */
private data class AvdOperation(val note: String, val running: Boolean)

/** AVD and system image tools. */
fun emulatorAndImageTools(env: McpToolEnvironment): List<McpTool> {
    val operations = ConcurrentHashMap<String, AvdOperation>()
    fun emulators() = env.features.emulators.orUnavailable("Emulator management").invoke()

    fun busy(id: String) {
        val current = operations[id]
        if (current?.running == true) throw McpToolFailure("$id is busy: ${current.note}. Poll list_avds.")
    }

    /** Runs [block] beyond this call; answers with its result, or that it is still running. [keepNote] shows [done] in list_avds. */
    suspend fun background(id: String, doing: String, done: String, keepNote: Boolean, block: suspend () -> CliResult): McpToolResult {
        val scope = env.features.scope.orUnavailable("Emulator management")
        var claimed = false
        operations.compute(id) { _, current ->
            if (current?.running == true) current else AvdOperation(doing, running = true).also { claimed = true }
        }
        if (!claimed) return McpToolResult.error("$id is busy: ${operations[id]?.note}")
        val job = scope.async {
            var note: String? = "$doing was interrupted."
            try {
                block().also { result -> note = if (result is CliResult.Failed) result.message else done.takeIf { keepNote } }
            } finally {
                val finished = note
                if (finished == null) operations.remove(id) else operations[id] = AvdOperation(finished, running = false)
            }
        }
        return when (val result = withTimeoutOrNull(AVD_WAIT_MS) { job.await() }) {
            null -> McpToolResult.text("$doing $id is still running; poll list_avds for the outcome.")
            CliResult.Ok -> McpToolResult.text(done)
            is CliResult.Failed -> McpToolResult.error(result.message)
        }
    }

    return listOf(
        SimpleTool("list_avds", "Android Virtual Devices with API level and running state.", readOnly = true, inputSchema = schema()) { _, _ ->
            val avds = emulators().avds.list()
                ?: throw McpToolFailure("Couldn't list AVDs: is Google's android CLI installed?")
            val lines = avds.map { avd ->
                val operation = operations[avd.id]?.let { "  [${it.note}]" }.orEmpty()
                "${avd.id}  API ${avd.apiLevel}  ${if (avd.running) "running ${avd.serial.orEmpty()}" else avd.status.name.lowercase()}$operation"
            }
            McpToolResult.text(lines.joinToString("\n").ifEmpty { "No virtual devices." })
        },
        SimpleTool(
            "manage_avd",
            "start, stop, delete or wipe (factory reset) a virtual device. delete and wipe need it stopped and ask the user in AndroidWorld first. " +
                "Slow starts and wipes continue in the background; poll list_avds.",
            readOnly = false,
            destructive = true,
            inputSchema = schema(
                str("action", "What to do.", required = true, oneOf = listOf("start", "stop", "delete", "wipe")),
                str("name", "AVD name from list_avds.", required = true),
                bool("headless", "start only: no window. Default true."),
                bool("cold", "start only: boot without the snapshot."),
            ),
        ) { args, context ->
            val action = args.requireString("action")
            val name = args.requireString("name")
            val host = emulators()
            val avd = host.avds.list()?.firstOrNull { it.id == name || it.name == name }
                ?: throw McpToolFailure("No virtual device named $name. Call list_avds.")
            busy(avd.id) // before the running checks: a wipe boots the AVD
            when (action) {
                "start" -> if (avd.running) {
                    McpToolResult.text("${avd.id} is already running as ${avd.serial}.")
                } else {
                    val headless = args.optionalBoolean("headless") ?: true
                    val cold = args.optionalBoolean("cold") == true
                    background(avd.id, "Starting", "${avd.id} is running.", keepNote = false) { host.avds.start(avd.id, headless = headless, cold = cold) }
                }
                "stop" -> when (val result = host.avds.stop(avd.serial ?: avd.id)) {
                    CliResult.Ok -> McpToolResult.text("${avd.id} stopped.").also { operations.remove(avd.id) }
                    is CliResult.Failed -> McpToolResult.error(result.message)
                }
                "delete", "wipe" -> {
                    if (avd.running) throw McpToolFailure("${avd.id} is running; stop it first.")
                    val what = if (action == "delete") "delete the virtual device ${avd.id}" else "wipe all data of the virtual device ${avd.id}"
                    if (!env.confirmation.confirmAction(what, context.clientName)) {
                        McpToolResult.error("Declined by user: $action of ${avd.id} was not done.")
                    } else if (action == "delete") {
                        when (val result = host.avds.remove(avd.id)) {
                            CliResult.Ok -> McpToolResult.text("${avd.id} deleted.").also { operations.remove(avd.id) }
                            is CliResult.Failed -> McpToolResult.error(result.message)
                        }
                    } else {
                        background(avd.id, "Wiping", "${avd.id} was wiped.", keepNote = true) { host.wiper.wipe(avd.id) }
                    }
                }
                else -> throw McpArgumentException("action must be start, stop, delete or wipe")
            }
        },
        SimpleTool(
            "list_system_images",
            "Emulator system images, installed or downloadable, with the current download and its last result.",
            readOnly = true,
            inputSchema = schema(
                bool("installed_only", "Only installed images."),
                str("query", "Filter by path or label, e.g. android-38.0-beta2, google_apis, x86_64."),
                int("limit", "1–300. Default 60."),
            ),
        ) { args, _ ->
            val host = emulators()
            val images = host.imageCatalog.list()
                ?: throw McpToolFailure("Couldn't list system images: is Google's android CLI installed?")
            val installedOnly = args.optionalBoolean("installed_only") == true
            val query = args.optionalString("query")
            val limit = (args.optionalDouble("limit") ?: 60.0).toInt().coerceIn(1, 300)
            val lines = images
                .filter { !installedOnly || it.installed }
                .filter { query == null || it.path.contains(query, true) || "${it.apiLabel} ${it.tagLabel}".contains(query, true) }
                .map { "${it.path}  ${it.apiLabel} ${it.tagLabel}${if (it.installed) "  (installed)" else ""}" }
            val state = host.images.state.value
            val header = listOfNotNull(
                state.task?.let { "In progress: ${it.kind.name.lowercase()} ${it.image.path}" },
                state.message?.let { "Last result: ${it.text}" },
            )
            McpToolResult.text((header + limited(lines, limit).ifEmpty { "No system images match." }).joinToString("\n"))
        },
        SimpleTool(
            "manage_system_image",
            "download or remove a system image, or cancel the download in progress. Downloads run in the background: " +
                "poll list_system_images for the outcome. remove asks the user in AndroidWorld first.",
            readOnly = false,
            destructive = true,
            inputSchema = schema(
                str("action", "What to do.", required = true, oneOf = listOf("download", "remove", "cancel")),
                str("image", "download/remove: path from list_system_images, e.g. system-images/android-38.0-beta2/google_apis/x86_64."),
            ),
        ) { args, context ->
            val action = args.requireString("action")
            val host = emulators()
            val running = host.images.state.value.task
            if (action == "cancel") {
                if (running == null) throw McpToolFailure("No system image download is running.")
                host.images.handle(SystemImagesIntent.Cancel)
                return@SimpleTool McpToolResult.text("Cancelling ${running.image.path}.")
            }
            if (action != "download" && action != "remove") throw McpArgumentException("action must be download, remove or cancel")
            val wanted = args.requireString("image").replace(';', '/').trim()
            if (running != null) throw McpToolFailure("Busy: ${running.kind.name.lowercase()} ${running.image.path}.")
            val image: SystemImage = host.imageCatalog.list()?.firstOrNull { it.path == wanted }
                ?: throw McpToolFailure("No system image $wanted. Call list_system_images and use its path.")
            if (action == "download") {
                if (image.installed) return@SimpleTool McpToolResult.text("${image.path} is already installed.")
                host.images.handle(SystemImagesIntent.Install(image))
                val state = host.images.state.value
                when {
                    state.task?.image?.path == image.path ->
                        McpToolResult.text("Downloading ${image.path}. Poll list_system_images for progress and the result.")
                    state.message?.isError == false -> McpToolResult.text(state.message.text)
                    else -> McpToolResult.error(state.message?.text ?: "The download did not start.")
                }
            } else {
                if (!image.installed) throw McpToolFailure("${image.path} is not installed.")
                val users = host.imageUsers.avdsUsing(image)
                val warning = if (users.isEmpty()) "" else " (used by ${users.joinToString()}, which won't start without it)"
                if (!env.confirmation.confirmAction("remove the system image ${image.path}$warning", context.clientName)) {
                    McpToolResult.error("Declined by user: ${image.path} was not removed.")
                } else {
                    val result = host.imageCatalog.remove(image.path)
                    host.images.handle(SystemImagesIntent.Refresh)
                    when (result) {
                        CliResult.Ok -> McpToolResult.text("Removed ${image.path}.")
                        is CliResult.Failed -> McpToolResult.error(result.message)
                    }
                }
            }
        },
        SimpleTool(
            "create_avd",
            "Create a new Android Virtual Device from a profile (list_profiles=true to inspect profiles) or from an installed system image + name. " +
                "Slow creations continue in the background; poll list_avds.",
            readOnly = false,
            inputSchema = schema(
                bool("list_profiles", "Return available device profiles instead of creating an AVD."),
                str("profile", "Device profile from list_profiles, e.g. pixel_9_pro."),
                str("name", "AVD name when creating from an installed system image."),
                str("image", "Installed system image path from list_system_images (used with name)."),
                str("device", "Hardware device id when creating from an image. Default pixel_6."),
            ),
        ) { args, _ ->
            val host = emulators()
            if (args.optionalBoolean("list_profiles") == true) {
                val profiles = host.avds.profiles()
                return@SimpleTool McpToolResult.text(
                    profiles.joinToString("\n").ifEmpty { "No profiles returned (is Google's android CLI installed?)." },
                )
            }
            val name = args.optionalString("name")?.trim()?.takeIf { it.isNotEmpty() }
            val image = args.optionalString("image")?.trim()?.takeIf { it.isNotEmpty() }
            val profile = args.optionalString("profile")?.trim()?.takeIf { it.isNotEmpty() }
            when {
                name != null && image != null -> {
                    val deviceId = args.optionalString("device")?.trim()?.takeIf { it.isNotEmpty() } ?: "pixel_6"
                    val pkg = image.replace('/', ';')
                    background(name, "Creating", "Created AVD $name.", keepNote = true) {
                        host.imageCatalog.createAvd(name, pkg, deviceId)
                    }
                }
                profile != null -> {
                    background(profile, "Creating", "Created AVD for profile $profile.", keepNote = true) {
                        host.avds.create(profile)
                    }
                }
                else -> throw McpArgumentException("Pass list_profiles=true, profile, or both name and image.")
            }
        },
        SimpleTool(
            "set_emulator_camera",
            "Set the back and/or front camera source on a stopped AVD (updates hw.camera.back / hw.camera.front in config.ini).",
            readOnly = false,
            inputSchema = schema(
                str("name", "AVD name from list_avds.", required = true),
                str("back", "Back camera source.", oneOf = listOf("emulated", "virtualscene", "webcam0", "none")),
                str("front", "Front camera source.", oneOf = listOf("emulated", "virtualscene", "webcam0", "none")),
            ),
        ) { args, _ ->
            val name = args.requireString("name")
            val back = args.optionalString("back")
            val front = args.optionalString("front")
            if (back == null && front == null) throw McpArgumentException("Pass back, front, or both.")
            val host = emulators()
            val avd = host.avds.list()?.firstOrNull { it.id == name || it.name == name }
                ?: throw McpToolFailure("No virtual device named $name. Call list_avds.")
            if (avd.running) throw McpToolFailure("${avd.id} is running; stop it before changing camera config.")
            val avdHome = System.getenv("ANDROID_AVD_HOME")?.let(::File)
                ?: System.getenv("ANDROID_USER_HOME")?.let { File(it, "avd") }
                ?: File(System.getProperty("user.home"), ".android/avd")
            val ini = File(avdHome, "${avd.id}.ini")
            val folder = ini.takeIf { it.isFile }?.readLines()?.firstOrNull { it.startsWith("path=") }
                ?.substringAfter('=')?.trim()?.let(::File)?.takeIf { it.isDirectory }
                ?: File(avdHome, "${avd.id}.avd")
            val configFile = File(folder, "config.ini")
            if (!configFile.isFile) throw McpToolFailure("config.ini not found for ${avd.id} at ${configFile.path}.")
            val updates = buildMap {
                if (back != null) put("hw.camera.back", back)
                if (front != null) put("hw.camera.front", front)
            }
            val lines = configFile.readLines().toMutableList()
            updates.forEach { (key, value) ->
                val idx = lines.indexOfFirst { it.startsWith("$key=") || it.startsWith("$key =") }
                if (idx >= 0) lines[idx] = "$key=$value" else lines += "$key=$value"
            }
            configFile.writeText(lines.joinToString("\n") + "\n")
            McpToolResult.text("Updated ${avd.id} camera config: ${updates.entries.joinToString { "${it.key}=${it.value}" }}.")
        },
    )
}
