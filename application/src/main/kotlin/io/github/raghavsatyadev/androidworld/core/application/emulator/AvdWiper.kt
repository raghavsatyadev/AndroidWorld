package io.github.raghavsatyadev.androidworld.core.application.emulator

import io.github.raghavsatyadev.androidworld.core.domain.process.ProcessCommand
import io.github.raghavsatyadev.androidworld.core.domain.process.ProcessEvent
import io.github.raghavsatyadev.androidworld.core.domain.process.ProcessExecutor
import io.github.raghavsatyadev.androidworld.core.domain.process.ProcessOutcome
import io.github.raghavsatyadev.androidworld.core.domain.process.ProcessOutputKind
import io.github.raghavsatyadev.androidworld.core.domain.process.ProcessRequest
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.last

/**
 * Factory-resets a stopped AVD with the SDK `emulator` binary (the `android` CLI has no wipe): boots it
 * headless with `-wipe-data` and lets it quit once booted. [executable] is null when the SDK has no emulator.
 */
class AvdWiper(private val processes: ProcessExecutor, private val executable: () -> String?) {
    suspend fun wipe(avdId: String): CliResult {
        val exe = executable() ?: return CliResult.Failed("The Android SDK emulator binary wasn't found.")
        val args = listOf("-avd", avdId, "-wipe-data", "-no-snapshot-load", "-no-window", "-no-audio", "-no-boot-anim", "-quit-after-boot", "300")
        val outcome = processes.execute(ProcessRequest(ProcessCommand(exe, args), ProcessOutputKind.Detached, timeout = 8.minutes))
            .filterIsInstance<ProcessEvent.Completed>().last().outcome
        return when (outcome) {
            is ProcessOutcome.Completed ->
                if (outcome.exitCode == 0) CliResult.Ok else CliResult.Failed("Wipe failed: the emulator exited with ${outcome.exitCode}.")
            ProcessOutcome.TimedOut -> CliResult.Failed("Wipe timed out after 8 minutes and the emulator was stopped.")
            is ProcessOutcome.StartFailure -> CliResult.Failed(outcome.reason)
        }
    }
}
