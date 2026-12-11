package io.github.raghavsatyadev.androidworld.core.domain.wifi

import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbOutcome
import io.github.raghavsatyadev.androidworld.core.domain.adb.AdbTextResult

enum class MdnsServiceKind {
    Pairing,
    Connect,
    Other,
}

data class MdnsService(
    val instanceName: String,
    val serviceType: String,
    val endpoint: WifiEndpoint,
    val friendlyName: String? = null,
) {
    val kind: MdnsServiceKind = when {
        serviceType.contains("_adb-tls-pairing") -> MdnsServiceKind.Pairing
        serviceType.contains("_adb-tls-connect") || serviceType.contains("_adb._tcp") -> MdnsServiceKind.Connect
        else -> MdnsServiceKind.Other
    }
}

/** Direct mDNS probe port used alongside `adb mdns services` to avoid stale/missed multicast cache on Windows. */
interface MdnsProbePort {
    suspend fun discoverMulticast(): List<MdnsService> = emptyList()

    suspend fun queryConnectService(host: String): List<MdnsService> = emptyList()
}

object NoOpMdnsProbe : MdnsProbePort

fun parseMdnsServices(output: String): List<MdnsService> {
    val lines = output.lines()
    val services = mutableListOf<MdnsService>()
    for (rawLine in lines) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("List of discovered mdns services")) {
            continue
        }
        val fields = if (line.contains('\t')) {
            line.split('\t').map { it.trim() }.filter { it.isNotEmpty() }
        } else {
            line.split(Regex("\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        }
        if (fields.size != 3) {
            continue
        }
        val instanceName = fields[0]
        val serviceType = fields[1]
        val endpointResult = WifiEndpoint.parse(fields[2])
        if (endpointResult is WifiEndpointResult.Valid) {
            services.add(MdnsService(instanceName = instanceName, serviceType = serviceType, endpoint = endpointResult.endpoint))
        }
    }
    return services
}

fun List<MdnsService>.findPairing(serviceName: String): MdnsService? =
    firstOrNull { it.kind == MdnsServiceKind.Pairing && it.instanceName.equals(serviceName, ignoreCase = true) }

fun List<MdnsService>.findConnect(host: String, pairedGuid: String? = null): MdnsService? {
    firstOrNull { it.kind == MdnsServiceKind.Connect && it.endpoint.host.value == host }?.let { return it }
    if (pairedGuid.isNullOrBlank()) return null
    val guidPrefix = pairedGuid.substringBeforeLast('-', missingDelimiterValue = pairedGuid)
    return firstOrNull {
        it.kind == MdnsServiceKind.Connect && (
            it.instanceName.equals(pairedGuid, ignoreCase = true) ||
                (guidPrefix.length >= 6 && it.instanceName.startsWith(guidPrefix, ignoreCase = true))
            )
    }
}

/** `_adb-tls-pairing._tcp` services (phones showing a pairing code), deduplicated by endpoint. */
fun List<MdnsService>.pairingServices(excludeInstanceName: String? = null): List<MdnsService> =
    filter {
        it.kind == MdnsServiceKind.Pairing &&
            (excludeInstanceName == null || !it.instanceName.equals(excludeInstanceName, ignoreCase = true))
    }.distinctBy { it.endpoint.render() }

/** `_adb-tls-connect._tcp` services (already-paired phones with wireless debugging on), deduplicated by endpoint. */
fun List<MdnsService>.connectServices(): List<MdnsService> =
    filter { it.kind == MdnsServiceKind.Connect }.distinctBy { it.endpoint.render() }

/** Friendly label: TXT `given_name`/`name` when available, otherwise instance name without `adb-` and `-xxxxxx`. */
fun MdnsService.displayLabel(): String {
    friendlyName?.takeIf { it.isNotBlank() }?.let { return it }
    val trimmed = instanceName.removePrefix("adb-")
    val withoutSuffix = trimmed.replace(Regex("-[A-Za-z0-9]{6}$"), "")
    return withoutSuffix.ifBlank { instanceName }
}

/**
 * Resolves what the user typed in the "IP address & port" field to a pairing endpoint: blank (uses the
 * single discovered pairing device), `host:port`, or a bare port completed with the discovered phone IP.
 */
fun resolvePairingEndpoint(
    rawInput: String,
    discoveredPairing: List<MdnsService>,
    discoveredConnect: List<MdnsService>,
): WifiEndpointResult {
    val trimmed = rawInput.trim()
    if (trimmed.isEmpty()) {
        return if (discoveredPairing.size == 1) {
            WifiEndpointResult.Valid(discoveredPairing.first().endpoint)
        } else {
            WifiEndpointResult.Invalid("Select a discovered device or enter its IP:port (or port)")
        }
    }
    if (trimmed.contains(':')) return WifiEndpoint.parse(rawInput)
    val portResult = WifiPort.parse(trimmed) as? WifiPortResult.Valid ?: return WifiEndpoint.parse(rawInput)
    val port = portResult.port
    discoveredPairing.firstOrNull { it.endpoint.port == port }?.let { return WifiEndpointResult.Valid(it.endpoint) }
    val hosts = (discoveredPairing + discoveredConnect).map { it.endpoint.host }.distinct()
    return if (hosts.size == 1) {
        WifiEndpointResult.Valid(WifiEndpoint(hosts.first(), port))
    } else {
        WifiEndpointResult.Invalid("Could not auto-detect phone IP - enter IP:port (e.g. 192.168.1.20:$port)")
    }
}

/** `adb mdns check` prints `mdns daemon version [...]` when discovery works. */
fun parseMdnsCheckAvailable(result: AdbTextResult): Boolean {
    val outcome = result.outcome as? AdbOutcome.Completed ?: return false
    if (outcome.exitCode != null && outcome.exitCode != 0) return false
    val text = (result.stdout + "\n" + result.stderr).lowercase()
    return listOf("disabled", "not available", "failed").none { text.contains(it) }
}
