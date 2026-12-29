package io.github.raghavsatyadev.androidworld.core.application.mcp.tools

import io.github.raghavsatyadev.androidworld.core.application.deeplinks.DeviceDeepLinkUseCase
import io.github.raghavsatyadev.androidworld.core.application.emulator.AvdWiper
import io.github.raghavsatyadev.androidworld.core.application.emulator.EmulatorCli
import io.github.raghavsatyadev.androidworld.core.application.files.DeviceFileService
import io.github.raghavsatyadev.androidworld.core.application.mirroring.MirroringSessionManager
import io.github.raghavsatyadev.androidworld.core.application.recording.RecordingSessionManager
import io.github.raghavsatyadev.androidworld.core.application.sdk.ImageUsers
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesCli
import io.github.raghavsatyadev.androidworld.core.application.sdk.SystemImagesViewModel
import io.github.raghavsatyadev.androidworld.core.application.wifi.WifiPairingUseCase
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceListRefresher
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.EmulatorConnector
import io.github.raghavsatyadev.androidworld.core.domain.emulator.screen.EmulatorEndpointLocator
import kotlinx.coroutines.CoroutineScope

/** AVD and system image use cases, the same ones the Emulators screen drives. */
class McpEmulators(
    val avds: EmulatorCli,
    val wiper: AvdWiper,
    val imageCatalog: SystemImagesCli,
    val images: SystemImagesViewModel,
    val imageUsers: ImageUsers,
)

/**
 * Use cases behind the tools beyond See / Act / Apps / Data. Each is optional: a tool without its use
 * case answers that the feature is not available (the catalog and tests build none of them).
 */
data class McpFeatures(
    /** A provider because the desktop builds its Emulators area on first use. */
    val emulators: (() -> McpEmulators)? = null,
    val files: DeviceFileService? = null,
    val deepLinks: DeviceDeepLinkUseCase? = null,
    val wifiPairing: WifiPairingUseCase? = null,
    val deviceRefresher: DeviceListRefresher? = null,
    val recording: RecordingSessionManager? = null,
    val mirroring: MirroringSessionManager? = null,
    val emulatorEndpoints: EmulatorEndpointLocator? = null,
    val emulatorConnector: EmulatorConnector? = null,
    /** Outlives a tool call, for AVD boots and wipes. */
    val scope: CoroutineScope? = null,
)

internal fun <T : Any> T?.orUnavailable(what: String): T = this ?: throw McpToolFailure("$what is not available in this AndroidWorld run.")

/** [text] cut to [max] characters, saying how much was left out. */
internal fun truncated(text: String, max: Int = 16_000): String =
    if (text.length <= max) text else text.take(max) + "\n... (${text.length - max} more characters omitted)"

/** At most [limit] of [lines], saying how many were left out. */
internal fun limited(lines: List<String>, limit: Int): String {
    val shown = lines.take(limit).joinToString("\n")
    return if (lines.size > limit) "$shown\n... (${lines.size - limit} more; narrow the filter or raise limit)" else shown
}
