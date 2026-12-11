package io.github.raghavsatyadev.androidworld.core.application.wifi

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTransport
import io.github.raghavsatyadev.androidworld.core.domain.device.DeviceListRefresher
import io.github.raghavsatyadev.androidworld.core.domain.dispatch.DispatcherProvider
import io.github.raghavsatyadev.androidworld.core.domain.wifi.MdnsService
import io.github.raghavsatyadev.androidworld.core.domain.wifi.PairingCode
import io.github.raghavsatyadev.androidworld.core.domain.wifi.PairingCodeResult
import io.github.raghavsatyadev.androidworld.core.domain.wifi.QrPairing
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiEndpoint
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiEndpointResult
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiPairingCommands
import io.github.raghavsatyadev.androidworld.core.domain.wifi.WifiPairingStageResult
import io.github.raghavsatyadev.androidworld.core.domain.wifi.connectServices
import io.github.raghavsatyadev.androidworld.core.domain.wifi.findConnect
import io.github.raghavsatyadev.androidworld.core.domain.wifi.findPairing
import io.github.raghavsatyadev.androidworld.core.domain.wifi.parseConnectStageResult
import io.github.raghavsatyadev.androidworld.core.domain.wifi.parseMdnsCheckAvailable
import io.github.raghavsatyadev.androidworld.core.domain.wifi.parseMdnsServices
import io.github.raghavsatyadev.androidworld.core.domain.wifi.pairingServices
import io.github.raghavsatyadev.androidworld.core.domain.wifi.parsePairStageResult
import io.github.raghavsatyadev.androidworld.core.domain.wifi.resolvePairingEndpoint
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

sealed interface WifiPairStep {
    data object Idle : WifiPairStep

    data class WaitingForScan(val qrPayload: String, val serviceName: String, val polls: Int) : WifiPairStep

    data class Pairing(val endpoint: String) : WifiPairStep

    data object Connecting : WifiPairStep

    data class Done(val message: String) : WifiPairStep

    data class Failed(val reason: String) : WifiPairStep
}

/** Live `adb mdns services` results: phones in pairing mode and already-paired phones ready to connect. */
data class MdnsDiscoveryState(
    val mdnsAvailable: Boolean? = null,
    val pairingServices: List<MdnsService> = emptyList(),
    val connectServices: List<MdnsService> = emptyList(),
    val isScanning: Boolean = false,
)

sealed interface QrPairingIntent {
    data object StartQr : QrPairingIntent

    /** An empty [connectEndpoint] means "find the connect port automatically after pairing". */
    data class PairWithCode(
        val pairingEndpoint: String,
        val code: String,
        val connectEndpoint: String = "",
    ) : QrPairingIntent

    data object Cancel : QrPairingIntent

    /** Starts background mDNS polling for the "Pairing code" tab (cancels a running QR scan). */
    data object StartDiscovery : QrPairingIntent

    data object StopDiscovery : QrPairingIntent

    /** One-click `adb connect` for an already-paired `_adb-tls-connect._tcp` phone. */
    data class ConnectDiscovered(val endpoint: WifiEndpoint) : QrPairingIntent
}

/**
 * Orchestrates Wi-Fi pairing via QR code or manual pairing code.
 *
 * The QR flow mirrors Android Studio: the desktop shows the QR, the phone advertises
 * `_adb-tls-pairing._tcp` with instance name = the QR's `S:` value, and we discover it with `adb mdns services`.
 */
class QrPairingViewModel(
    private val scope: CoroutineScope,
    private val dispatchers: DispatcherProvider,
    private val transport: AdbTransport,
    private val useCase: WifiPairingUseCase,
    private val refresher: DeviceListRefresher,
    private val random: Random = Random.Default,
    private val pollInterval: Duration = 1500.milliseconds,
    private val scanTimeout: Duration = 2.minutes,
    private val connectWait: Duration = 10.seconds,
) {
    private val _state = MutableStateFlow<WifiPairStep>(WifiPairStep.Idle)
    val state: StateFlow<WifiPairStep> = _state.asStateFlow()

    private val _discovery = MutableStateFlow(MdnsDiscoveryState())
    val discovery: StateFlow<MdnsDiscoveryState> = _discovery.asStateFlow()

    private var activeJob: Job? = null
    private var discoveryJob: Job? = null

    fun handle(intent: QrPairingIntent) {
        when (intent) {
            QrPairingIntent.StartQr -> {
                // The QR flow updates [discovery] from its own polls, so a separate poller would double-poll.
                stopDiscoveryJob()
                activeJob?.cancel()
                activeJob = scope.launch(dispatchers.io) {
                    startQrFlow()
                }
            }
            is QrPairingIntent.PairWithCode -> {
                activeJob?.cancel()
                activeJob = scope.launch(dispatchers.io) {
                    pairWithCodeFlow(intent)
                }
            }
            QrPairingIntent.Cancel -> {
                activeJob?.cancel()
                _state.value = WifiPairStep.Idle
            }
            QrPairingIntent.StartDiscovery -> startDiscovery()
            QrPairingIntent.StopDiscovery -> {
                stopDiscoveryJob()
                _discovery.value = MdnsDiscoveryState()
            }
            is QrPairingIntent.ConnectDiscovered -> {
                activeJob?.cancel()
                activeJob = scope.launch(dispatchers.io) {
                    _state.value = WifiPairStep.Connecting
                    connectAndReport(intent.endpoint, failurePrefix = "Connect failed")
                }
            }
        }
    }

    private fun startDiscovery() {
        val current = _state.value
        if (current is WifiPairStep.WaitingForScan || current is WifiPairStep.Failed) {
            activeJob?.cancel()
            _state.value = WifiPairStep.Idle
        }
        if (discoveryJob?.isActive == true) return
        _discovery.update { it.copy(isScanning = true) }
        discoveryJob = scope.launch(dispatchers.io) {
            val check = transport.executeText(WifiPairingCommands.mdnsCheck(5.seconds))
            _discovery.update { it.copy(mdnsAvailable = parseMdnsCheckAvailable(check)) }
            while (true) {
                pollServices()
                delay(pollInterval)
            }
        }
    }

    private fun stopDiscoveryJob() {
        discoveryJob?.cancel()
        discoveryJob = null
        _discovery.update { it.copy(isScanning = false) }
    }

    /** One `adb mdns services` poll; also publishes the result to [discovery] (shared by every flow). */
    private suspend fun pollServices(excludeInstanceName: String? = null): List<MdnsService> {
        val result = transport.executeText(WifiPairingCommands.mdnsServices(5.seconds))
        val services = parseMdnsServices(result.stdout)
        val outcome = result.outcome
        val failed = outcome is AdbOutcome.TransportFailure ||
            outcome is AdbOutcome.Unsupported ||
            (outcome is AdbOutcome.Completed && outcome.exitCode != null && outcome.exitCode != 0)
        _discovery.update {
            it.copy(
                mdnsAvailable = if (outcome is AdbOutcome.Completed || failed) !failed else it.mdnsAvailable,
                pairingServices = services.pairingServices(excludeInstanceName),
                connectServices = services.connectServices(),
            )
        }
        return services
    }

    private suspend fun startQrFlow() {
        val creds = QrPairing.generate(random)
        _state.value = WifiPairStep.WaitingForScan(
            qrPayload = QrPairing.payload(creds),
            serviceName = creds.serviceName,
            polls = 0,
        )

        var pollCount = 0
        val pairingService: MdnsService? = withTimeoutOrNull(scanTimeout) {
            while (true) {
                val services = pollServices(excludeInstanceName = creds.serviceName)
                pollCount++
                _state.value = WifiPairStep.WaitingForScan(
                    qrPayload = QrPairing.payload(creds),
                    serviceName = creds.serviceName,
                    polls = pollCount,
                )
                val pairing = services.findPairing(creds.serviceName)
                if (pairing != null) {
                    return@withTimeoutOrNull pairing
                }
                delay(pollInterval)
            }
            @Suppress("UNREACHABLE_CODE")
            null
        }

        if (pairingService == null) {
            _state.value = WifiPairStep.Failed(
                "No phone scanned the code within 2 minutes. On the phone: Developer options > Wireless debugging > Pair device with QR code."
            )
            return
        }

        val endpoint = pairingService.endpoint
        val code = (PairingCode.parse(creds.password) as PairingCodeResult.Valid).code
        if (!pairStage(endpoint, code)) return
        connectAfterPairing(endpoint)
    }

    /** Runs `adb pair`; on any non-success result sets the matching terminal [state] and returns false. */
    private suspend fun pairStage(endpoint: WifiEndpoint, code: PairingCode): Boolean {
        _state.value = WifiPairStep.Pairing(endpoint.render())
        val pairResult = transport.executeText(WifiPairingCommands.pair(endpoint, code, DEFAULT_WIFI_PAIR_TIMEOUT))
        when (val stage = parsePairStageResult(pairResult)) {
            is WifiPairingStageResult.Failure -> {
                _state.value = WifiPairStep.Failed("Pairing failed: ${stage.reason}")
                return false
            }
            WifiPairingStageResult.TimedOut -> {
                _state.value = WifiPairStep.Failed("Pairing timed out")
                return false
            }
            WifiPairingStageResult.Cancelled -> {
                _state.value = WifiPairStep.Idle
                return false
            }
            WifiPairingStageResult.Success -> return true
        }
    }

    /** After a successful pair, waits for the phone's `_adb-tls-connect._tcp` service on the same host and connects. */
    private suspend fun connectAfterPairing(pairedEndpoint: WifiEndpoint) {
        _state.value = WifiPairStep.Connecting
        val connectService: MdnsService? = withTimeoutOrNull(connectWait) {
            while (true) {
                val found = pollServices().findConnect(pairedEndpoint.host.value)
                if (found != null) {
                    return@withTimeoutOrNull found
                }
                delay(pollInterval)
            }
            @Suppress("UNREACHABLE_CODE")
            null
        }

        if (connectService != null) {
            connectAndReport(connectService.endpoint, failurePrefix = "Paired, but connect failed")
        } else {
            _state.value = WifiPairStep.Done("Paired. adb will connect automatically once the phone is ready.")
            refresher.refresh()
        }
    }

    private suspend fun connectAndReport(endpoint: WifiEndpoint, failurePrefix: String) {
        val connectResult = transport.executeText(WifiPairingCommands.connect(endpoint, DEFAULT_WIFI_CONNECT_TIMEOUT))
        when (val stage = parseConnectStageResult(connectResult)) {
            WifiPairingStageResult.Success -> {
                _state.value = WifiPairStep.Done("Connected to ${endpoint.render()}")
                refresher.refresh()
            }
            is WifiPairingStageResult.Failure -> _state.value = WifiPairStep.Failed("$failurePrefix: ${stage.reason}")
            WifiPairingStageResult.TimedOut -> _state.value = WifiPairStep.Failed("$failurePrefix: Connect timed out")
            WifiPairingStageResult.Cancelled -> _state.value = WifiPairStep.Idle
        }
    }

    private suspend fun pairWithCodeFlow(intent: QrPairingIntent.PairWithCode) {
        val codeResult = PairingCode.parse(intent.code)
        if (codeResult is PairingCodeResult.Invalid) {
            _state.value = WifiPairStep.Failed(codeResult.reason)
            return
        }
        val code = (codeResult as PairingCodeResult.Valid).code

        val snapshot = _discovery.value
        val pairingEndpoint = when (
            val resolved = resolvePairingEndpoint(intent.pairingEndpoint, snapshot.pairingServices, snapshot.connectServices)
        ) {
            is WifiEndpointResult.Invalid -> {
                _state.value = WifiPairStep.Failed(resolved.reason)
                return
            }
            is WifiEndpointResult.Valid -> resolved.endpoint
        }

        if (intent.connectEndpoint.isBlank()) {
            if (pairStage(pairingEndpoint, code)) connectAfterPairing(pairingEndpoint)
            return
        }

        val connectEndpoint = when (val parsed = WifiEndpoint.parse(intent.connectEndpoint)) {
            is WifiEndpointResult.Invalid -> {
                _state.value = WifiPairStep.Failed(parsed.reason)
                return
            }
            is WifiEndpointResult.Valid -> parsed.endpoint
        }

        _state.value = WifiPairStep.Pairing(pairingEndpoint.render())
        when (val outcome = useCase.pairAndConnect(pairingEndpoint, code, connectEndpoint)) {
            WifiPairingOutcome.Success -> _state.value = WifiPairStep.Done("Paired and connected")
            is WifiPairingOutcome.PairFailed -> _state.value = WifiPairStep.Failed("Pairing failed: ${outcome.reason}")
            is WifiPairingOutcome.ConnectFailed -> _state.value = WifiPairStep.Failed("Connect failed: ${outcome.reason}")
            WifiPairingOutcome.TimedOut -> _state.value = WifiPairStep.Failed("Wi-Fi pairing timed out")
            WifiPairingOutcome.Cancelled -> _state.value = WifiPairStep.Idle
        }
    }

    fun dispose() {
        activeJob?.cancel()
        discoveryJob?.cancel()
    }
}
