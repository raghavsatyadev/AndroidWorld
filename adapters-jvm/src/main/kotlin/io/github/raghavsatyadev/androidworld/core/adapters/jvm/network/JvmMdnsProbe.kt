package io.github.raghavsatyadev.androidworld.core.adapters.jvm.network

import io.github.raghavsatyadev.androidworld.core.domain.wifi.MdnsPacketCodec
import io.github.raghavsatyadev.androidworld.core.domain.wifi.MdnsProbePort
import io.github.raghavsatyadev.androidworld.core.domain.wifi.MdnsService
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

/**
 * Direct UDP mDNS prober for ADB wireless services.
 *
 * Sends RFC 6762 PTR queries with the unicast-response (`QU`) bit set so phones reply directly to
 * our ephemeral UDP socket, bypassing Windows `adb`'s slow/stale mDNS cache.
 */
class JvmMdnsProbe(
    private val unicastTimeoutMs: Int = 700,
    private val multicastTimeoutMs: Int = 550,
) : MdnsProbePort {

    override suspend fun queryConnectService(host: String): List<MdnsService> = runCatching {
        val address = InetAddress.getByName(host)
        DatagramSocket().use { socket ->
            socket.soTimeout = unicastTimeoutMs
            val query = MdnsPacketCodec.buildPtrQuery(CONNECT_SERVICE)
            socket.send(DatagramPacket(query, query.size, address, MDNS_PORT))
            collectResponses(socket, budgetMs = unicastTimeoutMs.toLong(), fallbackSenderIp = host)
        }
    }.getOrDefault(emptyList())

    override suspend fun discoverMulticast(): List<MdnsService> = runCatching {
        val group = InetAddress.getByName(MDNS_MULTICAST_GROUP)
        DatagramSocket().use { socket ->
            socket.soTimeout = 200
            for (service in DISCOVERY_SERVICES) {
                val query = MdnsPacketCodec.buildPtrQuery(service)
                socket.send(DatagramPacket(query, query.size, group, MDNS_PORT))
            }
            collectResponses(socket, budgetMs = multicastTimeoutMs.toLong(), fallbackSenderIp = null)
        }
    }.getOrDefault(emptyList())

    private fun collectResponses(socket: DatagramSocket, budgetMs: Long, fallbackSenderIp: String?): List<MdnsService> {
        val found = LinkedHashMap<String, MdnsService>()
        val deadline = System.nanoTime() + budgetMs * 1_000_000L
        val buffer = ByteArray(4096)
        while (true) {
            val remainingMs = ((deadline - System.nanoTime()) / 1_000_000L).toInt()
            if (remainingMs <= 0) break
            socket.soTimeout = remainingMs.coerceAtMost(250)
            val reply = DatagramPacket(buffer, buffer.size)
            try {
                socket.receive(reply)
            } catch (_: SocketTimeoutException) {
                break
            }
            val senderIp = reply.address?.hostAddress ?: fallbackSenderIp
            for (svc in MdnsPacketCodec.parseResponse(reply.data, reply.length, senderIp)) {
                val key = "${svc.kind}:${svc.endpoint.render()}"
                val existing = found[key]
                if (existing == null || (existing.friendlyName == null && svc.friendlyName != null)) {
                    found[key] = svc
                }
            }
        }
        return found.values.toList()
    }

    private companion object {
        const val MDNS_PORT = 5353
        const val MDNS_MULTICAST_GROUP = "224.0.0.251"
        const val CONNECT_SERVICE = "_adb-tls-connect._tcp.local"
        val DISCOVERY_SERVICES = listOf(
            "_adb-tls-pairing._tcp.local",
            "_adb-tls-connect._tcp.local",
            "_adb._tcp.local",
        )
    }
}
