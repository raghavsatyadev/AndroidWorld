package io.github.raghavsatyadev.androidworld.core.application.network

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbDeviceRequest
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOperation
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbShellCommand
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceCommandContext
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.device.selectedSerialOrNull
import io.github.raghavsatyadev.androidworld.core.domain.device.toCommandContext
import io.github.raghavsatyadev.androidworld.core.domain.devicecontext.OverrideResetOutcome
import io.github.raghavsatyadev.androidworld.core.domain.devicecontext.OverrideResetUseCase
import io.github.raghavsatyadev.androidworld.core.domain.dispatch.DispatcherProvider
import io.github.raghavsatyadev.androidworld.core.domain.network.HostIpv4Result
import io.github.raghavsatyadev.androidworld.core.domain.network.HostNetworkInfo
import io.github.raghavsatyadev.androidworld.core.domain.network.NetworkRecentsPersistence
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyCommands
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyEndpoint
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyHost
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyHostResult
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyPort
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyPortResult
import io.github.raghavsatyadev.androidworld.core.domain.network.ProxyReadState
import io.github.raghavsatyadev.androidworld.core.domain.network.RecentProxyEndpoints
import io.github.raghavsatyadev.androidworld.core.domain.network.parseProxyReadback
import io.github.raghavsatyadev.androidworld.core.domain.network.resolveHostIpv4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

private sealed interface ProxyWorkItem {
    val generation: Long

    data class Read(val serial: DeviceSerial, override val generation: Long) : ProxyWorkItem
    data class Enable(
        val serial: DeviceSerial,
        override val generation: Long,
        val endpoint: ProxyEndpoint,
        val completion: CompletableDeferred<OverrideResetOutcome>? = null,
    ) : ProxyWorkItem
    data class Reset(
        val serial: DeviceSerial,
        override val generation: Long,
        val completion: CompletableDeferred<OverrideResetOutcome>? = null,
    ) : ProxyWorkItem
    data class ResolveIp(override val generation: Long) : ProxyWorkItem
}

/**
 * Owns global-proxy state for the currently selected device (task 030), extended by task 032 with
 * live form editing, "Use my computer IP" resolution, and a persisted per-project MRU recents list:
 * reads on selection and on reconnect, applies enable/reset, and always reflects device-truth
 * readback — never the last requested value (the same principle tasks 026/027 use). All
 * device-touching work (reads, writes, and host-IP resolution alike) flows through one [workItems]
 * channel drained by a single consumer coroutine, so concurrent apply calls are serialized rather
 * than racing each other; every result is checked against [generation] before being applied, so a
 * result that lands after the selected device changed is discarded rather than clobbering the new
 * device's state (this also cancels a stale "Use my computer IP" lookup across a device switch).
 *
 * [hostInput]/[portInput]/[hostError]/[portError] track live form text independent of device state,
 * and are deliberately *not* reset when the selected device changes (`design/README.md`'s recents
 * are project-scoped, not per-serial) — only [ProxyViewState.readState]/[ProxyViewState.error]/
 * [ProxyViewState.isBusy] are, since those are genuinely per-serial truth.
 *
 * [recentsPersistence] is read once at construction and written to whenever an [ProxyIntent.Enable]
 * successfully reads back [ProxyReadState.Active] — never on every keystroke, and never for a
 * [ProxyIntent.SelectRecent] fill (which must never itself enable).
 *
 * [scope]/[dispatchers] follow the same feature-local-child-scope/dispatcher-injection seam as
 * [io.github.raghavsatyadev.androidworld.core.application.device.SelectedDeviceViewModel] (ADR 0004).
 */
class ProxyController(
    private val scope: CoroutineScope,
    private val dispatchers: DispatcherProvider,
    private val transport: AdbTransport,
    selectedDeviceState: StateFlow<SelectedDeviceState>,
    private val hostNetworkInfo: HostNetworkInfo,
    private val recentsPersistence: NetworkRecentsPersistence,
) : OverrideResetUseCase {
    private val _state = MutableStateFlow(ProxyViewState())
    val state: StateFlow<ProxyViewState> = _state.asStateFlow()

    private val workItems = Channel<ProxyWorkItem>(Channel.UNLIMITED)

    private var currentSerial: DeviceSerial? = null
    private var currentContext: DeviceCommandContext = selectedDeviceState.value.toCommandContext()
    private var eligibleSinceLastRead = false
    private var generation = 0L

    init {
        scope.launch(dispatchers.io) {
            val recents = runCatching { recentsPersistence.readRecents() }.getOrDefault(emptyList())
            _state.update { it.copy(recents = recents) }
        }
        scope.launch {
            selectedDeviceState.collect { onDeviceStateChanged(it) }
        }
        scope.launch(dispatchers.io) {
            for (item in workItems) processItem(item)
        }
    }

    fun handle(intent: ProxyIntent) {
        when (intent) {
            is ProxyIntent.Enable -> enable(intent.hostInput, intent.portInput)
            ProxyIntent.Reset -> reset()
            is ProxyIntent.EditHost -> editHost(intent.text)
            is ProxyIntent.EditPort -> editPort(intent.text)
            is ProxyIntent.SelectRecent -> selectRecent(intent.endpoint)
            ProxyIntent.UseComputerIp -> useComputerIp()
            ProxyIntent.Refresh -> refresh()
        }
    }

    private fun refresh() {
        val eligible = currentContext as? DeviceCommandContext.Eligible ?: return
        enqueue(ProxyWorkItem.Read(eligible.serial, generation))
    }

    private fun onDeviceStateChanged(deviceState: SelectedDeviceState) {
        val serial = deviceState.selectedSerialOrNull
        if (serial != currentSerial) {
            currentSerial = serial
            eligibleSinceLastRead = false
            generation++
            // Only per-serial truth resets here — hostInput/portInput/recents are project-scoped
            // form/MRU state, not device state, and must survive a device switch untouched.
            _state.update {
                it.copy(
                    serial = serial,
                    readState = null,
                    isBusy = false,
                    isResolvingIp = false,
                    error = null,
                )
            }
        }
        currentContext = deviceState.toCommandContext()
        when (val context = currentContext) {
            is DeviceCommandContext.Eligible -> {
                _state.update { it.copy(isDeviceEligible = true) }
                if (!eligibleSinceLastRead) {
                    eligibleSinceLastRead = true
                    enqueue(ProxyWorkItem.Read(context.serial, generation))
                }
            }
            is DeviceCommandContext.Disabled -> {
                eligibleSinceLastRead = false
                _state.update { it.copy(isDeviceEligible = false) }
            }
        }
    }

    private fun editHost(text: String) {
        val hostError = if (text.isBlank()) null else (ProxyHost.parse(text) as? ProxyHostResult.Invalid)?.reason
        _state.update { it.copy(hostInput = text, hostError = hostError, ipChoices = emptyList()) }
    }

    private fun editPort(text: String) {
        val portError = if (text.isBlank()) null else (ProxyPort.parse(text) as? ProxyPortResult.Invalid)?.reason
        _state.update { it.copy(portInput = text, portError = portError) }
    }

    private fun selectRecent(endpoint: ProxyEndpoint) {
        _state.update {
            it.copy(
                hostInput = endpoint.host.value,
                portInput = endpoint.port.value.toString(),
                hostError = null,
                portError = null,
            )
        }
    }

    private fun useComputerIp() {
        _state.update { it.copy(isResolvingIp = true, error = null, ipChoices = emptyList()) }
        enqueue(ProxyWorkItem.ResolveIp(generation))
    }

    private fun enable(hostInput: String, portInput: String) {
        val eligible = currentContext as? DeviceCommandContext.Eligible ?: run {
            _state.update { it.copy(error = "No device selected") }
            return
        }
        val hostResult = ProxyHost.parse(hostInput)
        val portResult = ProxyPort.parse(portInput)
        val invalidReason = ((hostResult as? ProxyHostResult.Invalid)?.reason)
            ?: (portResult as? ProxyPortResult.Invalid)?.reason
        if (invalidReason != null) {
            _state.update { it.copy(error = invalidReason) }
            return
        }
        val endpoint = ProxyEndpoint(
            (hostResult as ProxyHostResult.Valid).host,
            (portResult as ProxyPortResult.Valid).port,
        )
        enqueue(ProxyWorkItem.Enable(eligible.serial, generation, endpoint))
    }

    private fun reset() {
        val eligible = currentContext as? DeviceCommandContext.Eligible ?: run {
            _state.update { it.copy(error = "No device selected") }
            return
        }
        enqueue(ProxyWorkItem.Reset(eligible.serial, generation))
    }

    // --- task 041: OverrideResetUseCase — reset-all/reconnect re-apply, never issuing a command
    // itself; both route through the exact same work-item queue enable()/reset() above use, so a
    // coordinator-triggered mutation is serialized against any in-flight UI-triggered one rather
    // than racing it. Both refuse to act on a serial other than the one this controller currently
    // tracks — this controller (task 030/032) only ever remembers state for the selected device.

    override val featureId: String = "proxy"

    override fun currentValue(serial: DeviceSerial): String? {
        val current = _state.value
        if (current.serial != serial) return null
        return (current.readState as? ProxyReadState.Active)?.endpoint?.render()
    }

    override suspend fun reset(serial: DeviceSerial): OverrideResetOutcome {
        if (serial != currentSerial) return OverrideResetOutcome.Failed("Device changed")
        val completion = CompletableDeferred<OverrideResetOutcome>()
        enqueue(ProxyWorkItem.Reset(serial, generation, completion))
        return completion.await()
    }

    override suspend fun reapply(serial: DeviceSerial, value: String): OverrideResetOutcome {
        if (serial != currentSerial) return OverrideResetOutcome.Failed("Device changed")
        val endpoint = parseEndpointToken(value)
            ?: return OverrideResetOutcome.Failed("Invalid stored proxy endpoint: $value")
        val completion = CompletableDeferred<OverrideResetOutcome>()
        enqueue(ProxyWorkItem.Enable(serial, generation, endpoint, completion))
        return completion.await()
    }

    private fun enqueue(item: ProxyWorkItem) {
        workItems.trySend(item)
    }

    private suspend fun processItem(item: ProxyWorkItem) {
        if (item.generation != generation) {
            item.completionOrNull()?.complete(OverrideResetOutcome.Failed("Device changed"))
            return
        }
        if (item !is ProxyWorkItem.ResolveIp) setBusy(item.generation, true)
        when (item) {
            is ProxyWorkItem.Read -> {
                val readResult = readProxy(item.serial)
                applyReadResult(item.generation, readResult)
            }
            is ProxyWorkItem.Enable -> {
                applyWrite(item.generation, item.serial, ProxyCommands.enable(item.endpoint))
                recordRecentIfActive(item.generation)
                item.completion?.complete(outcomeFor(item.generation))
            }
            is ProxyWorkItem.Reset -> {
                applyWrite(item.generation, item.serial, ProxyCommands.reset())
                item.completion?.complete(outcomeFor(item.generation))
            }
            is ProxyWorkItem.ResolveIp -> applyIpResolution(item.generation, hostNetworkInfo.resolveHostIpv4())
        }
    }

    private fun outcomeFor(generationAtDispatch: Long): OverrideResetOutcome {
        if (generationAtDispatch != generation) return OverrideResetOutcome.Failed("Device changed")
        val error = _state.value.error
        return if (error != null) OverrideResetOutcome.Failed(error) else OverrideResetOutcome.Success
    }

    private suspend fun applyWrite(generationAtDispatch: Long, serial: DeviceSerial, command: AdbShellCommand) {
        val writeResult = transport.executeText(
            AdbDeviceRequest(serial, AdbOperation.Shell(command), timeout = COMMAND_TIMEOUT),
        )
        if (generationAtDispatch != generation) return
        val outcome = writeResult.outcome
        if (outcome !is AdbOutcome.Completed) {
            applyFailure(generationAtDispatch, outcome)
            return
        }
        if (outcome.exitCode != null && outcome.exitCode != 0) {
            val detail = (writeResult.stderr.trim() + "\n" + writeResult.stdout.trim()).trim()
                .ifEmpty { "Device rejected proxy change (exit ${outcome.exitCode})" }
            _state.update { it.copy(isBusy = false, error = detail) }
            return
        }
        val readResult = readProxy(serial)
        applyReadResult(generationAtDispatch, readResult)
    }

    private suspend fun readProxy(serial: DeviceSerial): AdbTextResult =
        transport.executeText(AdbDeviceRequest(serial, AdbOperation.Shell(ProxyCommands.read()), timeout = COMMAND_TIMEOUT))

    private fun applyReadResult(generationAtDispatch: Long, result: AdbTextResult) {
        if (generationAtDispatch != generation) return
        when (result.outcome) {
            is AdbOutcome.Completed -> {
                val output = result.stdout.ifBlank { result.stderr }
                _state.update { it.copy(readState = parseProxyReadback(output), isBusy = false, error = null) }
            }
            else -> applyFailure(generationAtDispatch, result.outcome)
        }
    }

    private suspend fun recordRecentIfActive(generationAtDispatch: Long) {
        if (generationAtDispatch != generation) return
        val active = _state.value.readState as? ProxyReadState.Active ?: return
        var updated: List<ProxyEndpoint> = emptyList()
        _state.update { current ->
            updated = RecentProxyEndpoints(current.recents).withMostRecent(active.endpoint).endpoints
            current.copy(recents = updated)
        }
        try {
            recentsPersistence.writeRecents(updated)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            if (generationAtDispatch == generation) {
                val detail = failure.message?.takeIf { it.isNotBlank() } ?: "unknown error"
                _state.update { it.copy(error = "Failed to save recent proxy endpoints: $detail") }
            }
        }
    }

    private fun applyIpResolution(generationAtDispatch: Long, result: HostIpv4Result) {
        if (generationAtDispatch != generation) return
        _state.update { current ->
            when (result) {
                is HostIpv4Result.Resolved -> current.copy(
                    hostInput = result.candidate.ipv4Address,
                    hostError = null,
                    isResolvingIp = false,
                )
                is HostIpv4Result.Ambiguous -> current.copy(isResolvingIp = false, ipChoices = result.candidates)
                HostIpv4Result.NotFound -> current.copy(
                    isResolvingIp = false,
                    error = "No usable network interface found",
                )
                is HostIpv4Result.DiscoveryFailed -> current.copy(isResolvingIp = false, error = result.reason)
            }
        }
    }

    private fun applyFailure(generationAtDispatch: Long, outcome: AdbOutcome) {
        if (generationAtDispatch != generation) return
        val message = when (outcome) {
            is AdbOutcome.TimedOut -> "Timed out"
            is AdbOutcome.Cancelled -> "Cancelled"
            is AdbOutcome.TransportFailure -> outcome.reason
            is AdbOutcome.Unsupported -> outcome.reason
            is AdbOutcome.Completed -> "Unexpected failure"
        }
        _state.update { it.copy(isBusy = false, error = message) }
    }

    private fun setBusy(generationAtDispatch: Long, busy: Boolean) {
        if (generationAtDispatch != generation) return
        _state.update { it.copy(isBusy = busy) }
    }

    private companion object {
        val COMMAND_TIMEOUT = 10.seconds
    }
}

private fun ProxyWorkItem.completionOrNull(): CompletableDeferred<OverrideResetOutcome>? = when (this) {
    is ProxyWorkItem.Enable -> completion
    is ProxyWorkItem.Reset -> completion
    is ProxyWorkItem.Read, is ProxyWorkItem.ResolveIp -> null
}

/**
 * Parses task 041's opaque proxy override token (the same text [ProxyEndpoint.render] produces)
 * back into an endpoint, splitting on the last `:` exactly like [ProxyEndpoint.render] documents.
 */
private fun parseEndpointToken(value: String): ProxyEndpoint? {
    val separatorIndex = value.lastIndexOf(':')
    if (separatorIndex <= 0) return null
    val hostResult = ProxyHost.parse(value.substring(0, separatorIndex))
    val portResult = ProxyPort.parse(value.substring(separatorIndex + 1))
    if (hostResult !is ProxyHostResult.Valid || portResult !is ProxyPortResult.Valid) return null
    return ProxyEndpoint(hostResult.host, portResult.port)
}
