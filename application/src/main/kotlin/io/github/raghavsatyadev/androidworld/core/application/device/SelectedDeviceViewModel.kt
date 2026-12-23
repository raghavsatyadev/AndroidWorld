package io.github.raghavsatyadev.androidworld.core.application.device

import io.github.raghavsatyadev.androidworld.core.domain.adb.DeviceSerial
import io.github.raghavsatyadev.androidworld.core.domain.device.Device
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceConnectionState
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceRepository
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceSelectionPersistence
import io.github.raghavsatyadev.androidworld.core.domain.device.SelectedDeviceState
import io.github.raghavsatyadev.androidworld.core.domain.dispatch.DispatcherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Owns the one explicit selected-device context for a project (task 009), reduced from
 * [deviceRepository]'s live [DeviceRepository.devices] and a persisted/user-chosen [DeviceSerial].
 *
 * **Single-device default** (`design/designs/ADB Toolbox IA.dc.html`: "with one device the bar is
 * a read-only summary"): once restore has resolved with nothing chosen, and the user has not
 * explicitly cleared the selection, exactly one *online* device is selected and persisted as the
 * explicit context — also replacing a selected serial that is gone, when that one device was never
 * connected alongside it (see [autoSelection]). Every action still receives that exact serial (never
 * a lazily resolved "current device"); with two or more devices nothing is chosen on the user's behalf.
 * [scope]/[dispatchers] follow the same feature-local-child-scope/dispatcher-injection seam as
 * [io.github.raghavsatyadev.androidworld.core.application.shell.ShellViewModel] (ADR 0004).
 *
 * [state] is a single `combine` of three sources — the repository's [StateFlow] (always the latest
 * device list, conflated), the currently intended serial, and whether persistence restore has
 * resolved — so every emission is recomputed from the *current* value of each input; there is no
 * per-emission `launch`/callback path that could let an older recomputation finish after (and
 * clobber) a newer one. The only place genuine out-of-order completion could occur is the
 * persistence *write* side effect triggered by [SelectedDeviceIntent.Select]/[SelectedDeviceIntent.ClearSelection]
 * (writes are real suspend I/O), which [collectLatest] below guards: a write still in flight when a
 * newer selection intent arrives is cancelled, so only the most recent selection is ever persisted.
 */
class SelectedDeviceViewModel(
    private val scope: CoroutineScope,
    private val dispatchers: DispatcherProvider,
    private val deviceRepository: DeviceRepository,
    private val persistence: DeviceSelectionPersistence,
) {
    private val _selectedSerial = MutableStateFlow<DeviceSerial?>(null)
    private val _restored = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)
    private val _autoSwitched = MutableStateFlow(false)
    /** True when the selected device disappeared and AndroidWorld auto-selected another device. */
    val autoSwitched: StateFlow<Boolean> = _autoSwitched

    private val writeRequests = MutableSharedFlow<DeviceSerial?>(extraBufferCapacity = 1)

    @Volatile
    private var explicitSelectionHandled = false

    /** Set by an explicit [SelectedDeviceIntent.ClearSelection]; disables the single-device default. */
    @Volatile
    private var selectionClearedByUser = false

    val state: StateFlow<SelectedDeviceState> =
        combine(deviceRepository.devices, _selectedSerial, _restored, _error, ::reduce)
            .stateIn(scope, SharingStarted.Eagerly, SelectedDeviceState.Loading)

    init {
        restore()
        scope.launch(dispatchers.io) {
            writeRequests.collectLatest { serial -> persistence.writeSelectedSerial(serial) }
        }
        scope.launch(dispatchers.default) {
            // Devices seen connected at the same time as the current selection; see [autoSelection].
            var trackedSelection: DeviceSerial? = null
            val companions = mutableSetOf<DeviceSerial>()
            val seenOnline = mutableSetOf<DeviceSerial>()
            combine(deviceRepository.devices, _selectedSerial, _restored) { devices, serial, restored ->
                devices.filter { it.state == DeviceConnectionState.Online }.forEach { seenOnline += it.serial }
                if (serial != trackedSelection) {
                    trackedSelection = serial
                    companions.clear()
                }
                if (serial != null && devices.any { it.serial == serial }) {
                    companions += devices.map { it.serial } - serial
                }
                val next = autoSelection(devices, serial, restored, companions)
                next?.let { it to (serial != null && serial != it && serial in seenOnline) }
            }.collect { pair ->
                if (pair != null) {
                    val (single, replacedAnother) = pair
                    if (replacedAnother) _autoSwitched.value = true
                    select(single, clearAutoSwitched = false)
                }
            }
        }
    }

    /**
     * The single-device default: with exactly one device connected and online, select it when
     * nothing is selected, or when the selected device is gone and that one device was never
     * connected alongside it (the user swapped phones, or a stale serial was restored). A device
     * that was already connected next to the selection is never switched to — the selected phone
     * rebooting while an emulator runs must not move every action to the emulator.
     */
    private fun autoSelection(
        devices: List<Device>,
        serial: DeviceSerial?,
        restored: Boolean,
        companions: Set<DeviceSerial>,
    ): DeviceSerial? {
        if (!restored || selectionClearedByUser) return null
        val single = devices.singleOrNull()?.takeIf { it.state == DeviceConnectionState.Online } ?: return null
        return when {
            serial == null -> single.serial
            single.serial == serial -> null
            single.serial in companions -> null
            else -> single.serial
        }
    }

    fun handle(intent: SelectedDeviceIntent) {
        when (intent) {
            is SelectedDeviceIntent.Select -> select(intent.serial, clearAutoSwitched = true)
            SelectedDeviceIntent.ClearSelection -> {
                selectionClearedByUser = true
                select(null, clearAutoSwitched = true)
            }
            SelectedDeviceIntent.RetryRestore -> restore()
        }
    }

    private fun select(serial: DeviceSerial?, clearAutoSwitched: Boolean = true) {
        explicitSelectionHandled = true
        if (clearAutoSwitched) _autoSwitched.value = false
        _selectedSerial.value = serial
        writeRequests.tryEmit(serial)
    }

    private fun restore() {
        scope.launch(dispatchers.io) {
            runCatching { persistence.readSelectedSerial() }
                .onSuccess { persisted ->
                    _error.value = null
                    if (!explicitSelectionHandled) _selectedSerial.value = persisted
                    _restored.value = true
                }
                .onFailure { failure ->
                    _error.value = failure.message ?: failure::class.simpleName ?: "Unknown error"
                }
        }
    }

    private fun reduce(
        devices: List<Device>,
        serial: DeviceSerial?,
        restored: Boolean,
        error: String?,
    ): SelectedDeviceState = when {
        error != null -> SelectedDeviceState.Error(error)
        !restored -> SelectedDeviceState.Loading
        serial == null -> SelectedDeviceState.None
        else -> {
            val device = devices.find { it.serial == serial }
            if (device == null) {
                SelectedDeviceState.Disconnected(serial)
            } else {
                when (device.state) {
                    DeviceConnectionState.Online -> SelectedDeviceState.Online(device)
                    DeviceConnectionState.Unauthorized -> SelectedDeviceState.Unauthorized(device)
                    DeviceConnectionState.Offline -> SelectedDeviceState.Offline(device)
                    else -> SelectedDeviceState.Ineligible(device)
                }
            }
        }
    }
}
