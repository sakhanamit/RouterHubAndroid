package com.routerhub.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.MulticastSocket
import java.net.URI
import java.util.Locale
import java.util.regex.Pattern

/**
 * Aggregated Stage 3 protocol metadata discovered for a single IP address.
 */
data class ProtocolDeviceInfo(
    val ip: String,
    val deviceName: String? = null,
    val hostname: String? = null,
    val manufacturer: String? = null,
    val modelName: String? = null,
    val services: List<String> = emptyList()
)

/**
 * Stage 3: Active protocol discovery using UPnP/SSDP, mDNS/Bonjour, and NetBIOS Name Service.
 */
object ProtocolDiscovery {

    private val SSDP_MULTICAST_IP = "239.255.255.250"
    private const val SSDP_PORT = 1900

    private val MDNS_MULTICAST_IP = "224.0.0.251"
    private const val MDNS_PORT = 5353

    private const val NETBIOS_NS_PORT = 137

    /**
     * Broadcasts SSDP M-SEARCH across the local network and fetches UPnP device XML metadata.
     */
    suspend fun discoverUpnpDevices(timeoutMs: Int = 1400): Map<String, ProtocolDeviceInfo> =
        withContext(Dispatchers.IO) {
            val rawResponses = mutableMapOf<String, MutableList<Map<String, String>>>()

            try {
                DatagramSocket().use { socket ->
                    socket.soTimeout = 350
                    socket.broadcast = true

                    val mSearch = buildString {
                        append("M-SEARCH * HTTP/1.1\r\n")
                        append("HOST: 239.255.255.250:1900\r\n")
                        append("MAN: \"ssdp:discover\"\r\n")
                        append("MX: 1\r\n")
                        append("ST: ssdp:all\r\n")
                        append("\r\n")
                    }.toByteArray(Charsets.US_ASCII)

                    val group = InetAddress.getByName(SSDP_MULTICAST_IP)
                    socket.send(DatagramPacket(mSearch, mSearch.size, group, SSDP_PORT))

                    val deadline = System.currentTimeMillis() + timeoutMs
                    val buffer = ByteArray(2048)
                    while (System.currentTimeMillis() < deadline) {
                        try {
                            val packet = DatagramPacket(buffer, buffer.size)
                            socket.receive(packet)
                            val ip = packet.address?.hostAddress ?: continue
                            val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                            val headers = parseSsdpResponse(text)
                            if (headers.isNotEmpty()) {
                                rawResponses.getOrPut(ip) { mutableListOf() }.add(headers)
                            }
                        } catch (_: Exception) {
                            // Socket read window tick or timeout
                        }
                    }
                }
            } catch (_: Exception) {
                // SSDP unavailable
            }

            // Fetch UPnP XML descriptions concurrently for each discovered IP
            val jobs = rawResponses.map { (ip, headerList) ->
                async {
                    val location = headerList.firstNotNullOfOrNull { it["location"] }
                    val xmlInfo = if (!location.isNullOrBlank()) fetchUpnpXml(location) else null
                    val serviceTypes = headerList.mapNotNull { h ->
                        val st = h["st"] ?: h["nt"]
                        formatUpnpService(st)
                    }.distinct()

                    val info = ProtocolDeviceInfo(
                        ip = ip,
                        deviceName = xmlInfo?.deviceName,
                        manufacturer = xmlInfo?.manufacturer,
                        modelName = xmlInfo?.modelName,
                        services = (serviceTypes + listOf("UPnP")).distinct()
                    )
                    ip to info
                }
            }

            jobs.awaitAll().toMap()
        }

    internal fun parseSsdpResponse(raw: String): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        raw.lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim().lowercase(Locale.ROOT)
                val value = line.substring(idx + 1).trim()
                if (value.isNotEmpty()) {
                    headers[key] = value
                }
            }
        }
        return headers
    }

    internal fun parseUpnpXml(xml: String): ProtocolDeviceInfo {
        fun extractTag(tag: String): String? {
            val matcher = Pattern.compile("(?is)<$tag[^>]*>(.*?)</$tag>").matcher(xml)
            return if (matcher.find()) {
                matcher.group(1)?.trim()?.takeIf { it.isNotBlank() && it.length <= 60 }
            } else null
        }

        return ProtocolDeviceInfo(
            ip = "",
            deviceName = extractTag("friendlyName"),
            manufacturer = extractTag("manufacturer"),
            modelName = extractTag("modelName") ?: extractTag("modelDescription")
        )
    }

    private fun fetchUpnpXml(locationUrl: String): ProtocolDeviceInfo? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URI(locationUrl).toURL()
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 500
                readTimeout = 500
                requestMethod = "GET"
                setRequestProperty("User-Agent", "RouterHub/1.4")
            }
            conn.inputStream.use { input ->
                val text = BufferedReader(InputStreamReader(input)).readText()
                parseUpnpXml(text)
            }
        } catch (_: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    private fun formatUpnpService(st: String?): String? {
        if (st.isNullOrBlank()) return null
        return when {
            st.contains("InternetGatewayDevice", true) -> "UPnP IGD"
            st.contains("WANIPConnection", true) -> "UPnP WAN"
            st.contains("MediaRenderer", true) -> "DLNA Renderer"
            st.contains("MediaServer", true) -> "DLNA Media"
            st.contains("ContentDirectory", true) -> "DLNA Content"
            else -> null
        }
    }

    /**
     * Queries mDNS (224.0.0.251:5353) for DNS-SD services, `.local` hostnames, and device names.
     */
    suspend fun discoverMdnsDevices(timeoutMs: Int = 1100): Map<String, ProtocolDeviceInfo> =
        withContext(Dispatchers.IO) {
            val result = mutableMapOf<String, ProtocolDeviceInfo>()
            val serviceQueries = listOf(
                "_services._dns-sd._udp.local",
                "_http._tcp.local",
                "_googlecast._tcp.local",
                "_airplay._tcp.local",
                "_ipp._tcp.local",
                "_smb._tcp.local"
            )

            try {
                MulticastSocket().use { socket ->
                    socket.soTimeout = 300
                    val group = InetAddress.getByName(MDNS_MULTICAST_IP)

                    for (qName in serviceQueries) {
                        val packetBytes = buildMdnsPtrQuery(qName)
                        socket.send(DatagramPacket(packetBytes, packetBytes.size, group, MDNS_PORT))
                    }

                    val deadline = System.currentTimeMillis() + timeoutMs
                    val buffer = ByteArray(4096)
                    while (System.currentTimeMillis() < deadline) {
                        try {
                            val packet = DatagramPacket(buffer, buffer.size)
                            socket.receive(packet)
                            val ip = packet.address?.hostAddress ?: continue
                            val parsed = parseMdnsResponse(packet.data, packet.length, ip)
                            val existing = result[ip]
                            result[ip] = mergeProtocolInfo(existing, parsed)
                        } catch (_: Exception) {
                            // Timeout tick
                        }
                    }
                }
            } catch (_: Exception) {
                // Multicast unavailable on this interface
            }

            result
        }

    internal fun buildMdnsPtrQuery(serviceName: String): ByteArray {
        val out = ByteArrayOutputStream()
        // DNS Header: ID=0, Flags=0, QDCOUNT=1, ANCOUNT=0, NSCOUNT=0, ARCOUNT=0
        out.write(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        for (label in serviceName.trimEnd('.').split('.')) {
            val bytes = label.toByteArray(Charsets.UTF_8)
            out.write(bytes.size and 0xFF)
            out.write(bytes)
        }
        out.write(0x00) // Root terminator
        // QTYPE = PTR (12), QCLASS = IN (1)
        out.write(byteArrayOf(0x00, 0x0C, 0x00, 0x01))
        return out.toByteArray()
    }

    internal fun parseMdnsResponse(data: ByteArray, length: Int, sourceIp: String): ProtocolDeviceInfo {
        if (length < 12) return ProtocolDeviceInfo(ip = sourceIp)

        val qdCount = ((data[4].toInt() and 0xFF) shl 8) or (data[5].toInt() and 0xFF)
        val anCount = ((data[6].toInt() and 0xFF) shl 8) or (data[7].toInt() and 0xFF)
        val nsCount = ((data[8].toInt() and 0xFF) shl 8) or (data[9].toInt() and 0xFF)
        val arCount = ((data[10].toInt() and 0xFF) shl 8) or (data[11].toInt() and 0xFF)

        var offset = 12

        // Skip questions
        for (i in 0 until qdCount) {
            val (_, next) = readDnsName(data, length, offset)
            offset = next + 4
            if (offset > length) return ProtocolDeviceInfo(ip = sourceIp)
        }

        val services = mutableListOf<String>()
        var hostname: String? = null
        var deviceName: String? = null

        val totalRecords = anCount + nsCount + arCount
        for (i in 0 until totalRecords) {
            if (offset >= length) break
            val (rrName, afterName) = readDnsName(data, length, offset)
            offset = afterName
            if (offset + 10 > length) break

            val type = ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
            val rdLength = ((data[offset + 8].toInt() and 0xFF) shl 8) or (data[offset + 9].toInt() and 0xFF)
            offset += 10
            if (offset + rdLength > length) break

            when (type) {
                1 -> { // A record -> rrName is hostname.local
                    if (rrName.endsWith(".local", ignoreCase = true) && hostname == null) {
                        hostname = rrName
                    }
                }
                12 -> { // PTR record
                    val (target, _) = readDnsName(data, length, offset)
                    extractFriendlyMdnsService(target)?.let { services.add(it) }
                    if (target.contains("._") && deviceName == null) {
                        val candidate = target.substringBefore("._").trim()
                        if (candidate.isNotBlank() && !candidate.startsWith("_")) {
                            deviceName = candidate
                        }
                    }
                }
                33 -> { // SRV record (6 bytes priority/weight/port + target hostname)
                    if (rdLength > 6) {
                        val (target, _) = readDnsName(data, length, offset + 6)
                        if (target.endsWith(".local", ignoreCase = true) && hostname == null) {
                            hostname = target
                        }
                    }
                }
            }
            offset += rdLength
        }

        return ProtocolDeviceInfo(
            ip = sourceIp,
            deviceName = deviceName,
            hostname = hostname,
            services = (services + if (hostname != null || services.isNotEmpty()) listOf("mDNS") else emptyList()).distinct()
        )
    }

    private fun readDnsName(data: ByteArray, length: Int, startOffset: Int): Pair<String, Int> {
        val parts = mutableListOf<String>()
        var pos = startOffset
        var endPos = -1
        var jumps = 0

        while (pos < length && jumps < 16) {
            val len = data[pos].toInt() and 0xFF
            if (len == 0) {
                if (endPos == -1) endPos = pos + 1
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (pos + 1 >= length) break
                if (endPos == -1) endPos = pos + 2
                val pointer = ((len and 0x3F) shl 8) or (data[pos + 1].toInt() and 0xFF)
                pos = pointer
                jumps++
            } else {
                pos++
                if (pos + len > length) break
                parts.add(String(data, pos, len, Charsets.UTF_8))
                pos += len
            }
        }
        if (endPos == -1) endPos = pos
        return Pair(parts.joinToString("."), endPos)
    }

    private fun extractFriendlyMdnsService(name: String): String? {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.contains("_googlecast") -> "Google Cast"
            lower.contains("_airplay") -> "AirPlay"
            lower.contains("_ipp") || lower.contains("_printer") -> "IPP Print"
            lower.contains("_smb") -> "SMB Share"
            lower.contains("_ssh") -> "SSH"
            lower.contains("_http") -> "mDNS HTTP"
            lower.contains("_homekit") || lower.contains("_hap") -> "HomeKit"
            else -> null
        }
    }

    /**
     * Sends a unicast DNS PTR query for `d.c.b.a.in-addr.arpa` to either the target host's
     * mDNS port (5353) or the router's local DNS server (53) to resolve `.local` or DHCP hostnames.
     */
    fun queryReversePtr(targetIp: String, dnsServerIp: String, port: Int, timeoutMs: Int = 220): String? {
        val octets = targetIp.split('.')
        if (octets.size != 4) return null
        val arpaName = "${octets[3]}.${octets[2]}.${octets[1]}.${octets[0]}.in-addr.arpa"

        return try {
            DatagramSocket().use { socket ->
                socket.soTimeout = timeoutMs
                val query = buildMdnsPtrQuery(arpaName)
                val serverAddr = InetAddress.getByName(dnsServerIp)
                socket.send(DatagramPacket(query, query.size, serverAddr, port))
                val buf = ByteArray(1024)
                val response = DatagramPacket(buf, buf.size)
                socket.receive(response)
                parsePtrHostname(buf, response.length)
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun parsePtrHostname(data: ByteArray, length: Int): String? {
        if (length < 12) return null
        val qdCount = ((data[4].toInt() and 0xFF) shl 8) or (data[5].toInt() and 0xFF)
        val anCount = ((data[6].toInt() and 0xFF) shl 8) or (data[7].toInt() and 0xFF)
        if (anCount <= 0) return null

        var offset = 12
        for (i in 0 until qdCount) {
            val (_, next) = readDnsName(data, length, offset)
            offset = next + 4
            if (offset > length) return null
        }

        for (i in 0 until anCount) {
            if (offset >= length) break
            val (_, afterName) = readDnsName(data, length, offset)
            offset = afterName
            if (offset + 10 > length) break

            val type = ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
            val rdLength = ((data[offset + 8].toInt() and 0xFF) shl 8) or (data[offset + 9].toInt() and 0xFF)
            offset += 10
            if (offset + rdLength > length) break

            if (type == 12) { // PTR
                val (target, _) = readDnsName(data, length, offset)
                if (target.isNotBlank() && !target.endsWith(".in-addr.arpa", ignoreCase = true)) {
                    return target.trimEnd('.')
                }
            }
            offset += rdLength
        }
        return null
    }

    /**
     * Queries a target IP via NetBIOS Name Service (137/udp NBSTAT) to retrieve Windows/Samba
     * computer name and active NetBIOS services.
     */
    fun queryNetBiosInfo(ip: String, timeoutMs: Int = 160): ProtocolDeviceInfo? {
        return try {
            DatagramSocket().use { socket ->
                socket.soTimeout = timeoutMs
                val query = byteArrayOf(
                    0x13, 0x37, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                    0x20, 0x43, 0x4b, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                    0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
                    0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x00,
                    0x00, 0x21, 0x00, 0x01
                )
                val address = InetAddress.getByName(ip)
                socket.send(DatagramPacket(query, query.size, address, NETBIOS_NS_PORT))
                val buf = ByteArray(512)
                val response = DatagramPacket(buf, buf.size)
                socket.receive(response)
                parseNetBiosResponse(buf, response.length, ip)
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseNetBiosResponse(buf: ByteArray, length: Int, ip: String): ProtocolDeviceInfo? {
        if (length <= 57) return null
        val numNames = buf[56].toInt() and 0xFF
        if (numNames <= 0) return null

        var hostname: String? = null
        val services = mutableListOf<String>()
        var offset = 57

        for (i in 0 until numNames) {
            if (offset + 18 > length) break
            val rawName = String(buf, offset, 15, Charsets.US_ASCII).trim()
            val suffix = buf[offset + 15].toInt() and 0xFF
            val flags = ((buf[offset + 16].toInt() and 0xFF) shl 8) or (buf[offset + 17].toInt() and 0xFF)
            val isGroup = (flags and 0x8000) != 0

            if (rawName.isNotBlank() && rawName != "__MSBROWSE__") {
                if (!isGroup && suffix == 0x00 && hostname == null) {
                    hostname = rawName
                } else if (!isGroup && suffix == 0x20) {
                    services.add("SMB File Server")
                }
            }
            offset += 18
        }

        if (hostname == null && services.isEmpty()) return null
        services.add("NetBIOS")
        return ProtocolDeviceInfo(
            ip = ip,
            deviceName = hostname,
            hostname = hostname,
            services = services.distinct()
        )
    }

    fun mergeProtocolInfo(a: ProtocolDeviceInfo?, b: ProtocolDeviceInfo?): ProtocolDeviceInfo {
        if (a == null && b == null) return ProtocolDeviceInfo(ip = "")
        if (a == null) return b!!
        if (b == null) return a
        return ProtocolDeviceInfo(
            ip = a.ip.ifBlank { b.ip },
            deviceName = a.deviceName ?: b.deviceName,
            hostname = a.hostname ?: b.hostname,
            manufacturer = a.manufacturer ?: b.manufacturer,
            modelName = a.modelName ?: b.modelName,
            services = (a.services + b.services).distinct()
        )
    }
}
