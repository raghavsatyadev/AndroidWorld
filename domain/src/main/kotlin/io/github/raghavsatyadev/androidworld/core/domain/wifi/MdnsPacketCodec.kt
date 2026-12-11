package io.github.raghavsatyadev.androidworld.core.domain.wifi

/**
 * Pure RFC 1035 / RFC 6762 mDNS PTR query encoder and response decoder for ADB wireless services.
 *
 * Used alongside `adb mdns services` because Windows `adb`'s built-in mDNS daemon often misses
 * unsolicited multicast advertisements or caches stale results; a direct unicast query (`QU=1`)
 * to `<phone-ip>:5353` receives the phone's live `_adb-tls-connect._tcp` port and TXT metadata
 * (`given_name`, `name`) in a few milliseconds.
 */
object MdnsPacketCodec {
    private const val TYPE_A = 1
    private const val TYPE_PTR = 12
    private const val TYPE_TXT = 16
    private const val TYPE_SRV = 33
    private const val CLASS_IN_QU = 0x8001

    /** Builds a DNS query packet for `PTR <serviceType>` with the RFC 6762 unicast-response bit set. */
    fun buildPtrQuery(serviceType: String): ByteArray {
        val labels = serviceType.trim('.').split('.').filter { it.isNotEmpty() }
        val out = ArrayList<Byte>(64)
        // Header: ID=0, Flags=0, QDCOUNT=1, ANCOUNT=0, NSCOUNT=0, ARCOUNT=0
        repeat(4) { out.add(0) }
        out.add(0); out.add(1)
        repeat(6) { out.add(0) }
        for (label in labels) {
            val bytes = label.encodeToByteArray()
            out.add(bytes.size.toByte())
            for (b in bytes) out.add(b)
        }
        out.add(0) // root terminator
        out.add(((TYPE_PTR ushr 8) and 0xFF).toByte())
        out.add((TYPE_PTR and 0xFF).toByte())
        out.add(((CLASS_IN_QU ushr 8) and 0xFF).toByte())
        out.add((CLASS_IN_QU and 0xFF).toByte())
        return out.toByteArray()
    }

    /** Parses PTR, SRV, A, and TXT records from an mDNS response into [MdnsService] entries. */
    fun parseResponse(packet: ByteArray, length: Int = packet.size, senderIp: String? = null): List<MdnsService> {
        if (length < 12) return emptyList()
        val qdCount = u16(packet, 4)
        val anCount = u16(packet, 6)
        val nsCount = u16(packet, 8)
        val arCount = u16(packet, 10)
        var offset = 12

        repeat(qdCount) {
            val (_, next) = readName(packet, length, offset) ?: return emptyList()
            offset = next + 4
            if (offset > length) return emptyList()
        }

        val srvByInstance = LinkedHashMap<String, SrvRecord>()
        val ipByHost = LinkedHashMap<String, String>()
        val friendlyByInstance = LinkedHashMap<String, String>()
        val ptrInstances = LinkedHashSet<String>()

        val totalRecords = anCount + nsCount + arCount
        repeat(totalRecords) {
            val (name, afterName) = readName(packet, length, offset) ?: return@repeat
            if (afterName + 10 > length) return@repeat
            val type = u16(packet, afterName)
            val rdLength = u16(packet, afterName + 8)
            val rdStart = afterName + 10
            val rdEnd = rdStart + rdLength
            if (rdEnd > length) return@repeat

            when (type) {
                TYPE_PTR -> {
                    val (target, _) = readName(packet, length, rdStart) ?: (null to rdEnd)
                    if (target != null && isAdbService(target)) ptrInstances += target
                }
                TYPE_SRV -> if (rdLength >= 6) {
                    val port = u16(packet, rdStart + 4)
                    val (target, _) = readName(packet, length, rdStart + 6) ?: (null to rdEnd)
                    if (target != null && isAdbService(name)) {
                        srvByInstance[name] = SrvRecord(port = port, targetHost = target.lowercase())
                    }
                }
                TYPE_A -> if (rdLength == 4) {
                    val ip = "${u8(packet, rdStart)}.${u8(packet, rdStart + 1)}.${u8(packet, rdStart + 2)}.${u8(packet, rdStart + 3)}"
                    ipByHost[name.lowercase()] = ip
                }
                TYPE_TXT -> if (isAdbService(name)) {
                    parseFriendlyName(packet, rdStart, rdEnd)?.let { friendlyByInstance[name] = it }
                }
            }
            offset = rdEnd
        }

        val candidates = (srvByInstance.keys + ptrInstances).distinct()
        return candidates.mapNotNull { fullName ->
            val srv = srvByInstance[fullName] ?: return@mapNotNull null
            val serviceType = extractServiceType(fullName) ?: return@mapNotNull null
            val instanceName = fullName.substringBefore(".$serviceType")
            val ip = ipByHost[srv.targetHost] ?: senderIp ?: return@mapNotNull null
            val endpoint = (WifiEndpoint.parse("$ip:${srv.port}") as? WifiEndpointResult.Valid)?.endpoint ?: return@mapNotNull null
            MdnsService(
                instanceName = instanceName,
                serviceType = serviceType,
                endpoint = endpoint,
                friendlyName = friendlyByInstance[fullName],
            )
        }
    }

    private data class SrvRecord(val port: Int, val targetHost: String)

    private fun isAdbService(name: String): Boolean =
        name.contains("_adb-tls-connect._tcp", ignoreCase = true) ||
            name.contains("_adb-tls-pairing._tcp", ignoreCase = true) ||
            name.contains("_adb._tcp", ignoreCase = true)

    private fun extractServiceType(fullName: String): String? = when {
        fullName.contains("._adb-tls-connect._tcp", ignoreCase = true) -> "_adb-tls-connect._tcp"
        fullName.contains("._adb-tls-pairing._tcp", ignoreCase = true) -> "_adb-tls-pairing._tcp"
        fullName.contains("._adb._tcp", ignoreCase = true) -> "_adb._tcp"
        else -> null
    }

    private fun parseFriendlyName(packet: ByteArray, start: Int, end: Int): String? {
        var pos = start
        var givenName: String? = null
        var modelName: String? = null
        while (pos < end) {
            val len = u8(packet, pos++)
            if (len == 0 || pos + len > end) break
            val entry = packet.decodeToString(pos, pos + len)
            pos += len
            when {
                entry.startsWith("given_name=") -> givenName = entry.removePrefix("given_name=").trim()
                entry.startsWith("name=") -> modelName = entry.removePrefix("name=").trim()
            }
        }
        return givenName?.takeIf { it.isNotEmpty() } ?: modelName?.takeIf { it.isNotEmpty() }
    }

    private fun readName(packet: ByteArray, length: Int, start: Int): Pair<String, Int>? {
        val labels = ArrayList<String>(4)
        var pos = start
        var jumped = false
        var endPos = start
        var steps = 0
        while (pos < length && steps++ < 64) {
            val len = u8(packet, pos)
            if (len == 0) {
                if (!jumped) endPos = pos + 1
                return labels.joinToString(".") to endPos
            }
            if ((len and 0xC0) == 0xC0) {
                if (pos + 1 >= length) return null
                val ptr = ((len and 0x3F) shl 8) or u8(packet, pos + 1)
                if (!jumped) {
                    endPos = pos + 2
                    jumped = true
                }
                pos = ptr
            } else {
                pos++
                if (pos + len > length) return null
                labels += packet.decodeToString(pos, pos + len)
                pos += len
            }
        }
        return null
    }

    private fun u8(bytes: ByteArray, index: Int): Int = bytes[index].toInt() and 0xFF
    private fun u16(bytes: ByteArray, index: Int): Int = (u8(bytes, index) shl 8) or u8(bytes, index + 1)
}
