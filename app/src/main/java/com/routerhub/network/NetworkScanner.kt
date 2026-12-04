package com.routerhub.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import com.routerhub.model.DeviceType
import com.routerhub.model.NetworkDevice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.FileReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.util.Locale
import java.util.regex.Pattern

object NetworkScanner {

    private val PORTS_TO_CHECK = intArrayOf(
        80, 443, 8080, 8443, 22, 23, 445, 139, 5357, 3389, 8008, 8009, 7000, 62078, 5555, 9100, 631, 554, 5000
    )

    fun getServiceName(port: Int): String = when (port) {
        80 -> "HTTP Web"
        443 -> "HTTPS SSL"
        8080 -> "HTTP Alt"
        8443 -> "HTTPS Alt"
        22 -> "SSH"
        23 -> "Telnet"
        445 -> "SMB"
        139 -> "NetBIOS"
        5357 -> "Windows WSD"
        3389 -> "RDP"
        8008 -> "Google Cast"
        8009 -> "Cast SSL"
        7000 -> "AirPlay"
        62078 -> "Apple Sync"
        5555 -> "Android ADB"
        9100 -> "Raw Print"
        631 -> "IPP Print"
        554 -> "RTSP Camera"
        5000 -> "UPnP / NAS"
        else -> "Port $port"
    }

    enum class NetworkConnectionType {
        WIFI,
        CELLULAR,
        DISCONNECTED,
        OTHER
    }

    /**
     * Determines the active network transport type.
     * RouterHub is designed exclusively for local Wi-Fi router management and local network security.
     */
    fun getNetworkConnectionType(context: Context): NetworkConnectionType {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return NetworkConnectionType.DISCONNECTED
            val activeNetwork = cm.activeNetwork ?: return NetworkConnectionType.DISCONNECTED
            val caps = cm.getNetworkCapabilities(activeNetwork) ?: return NetworkConnectionType.DISCONNECTED
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkConnectionType.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkConnectionType.CELLULAR
                else -> NetworkConnectionType.OTHER
            }
        } catch (_: Exception) {
            NetworkConnectionType.DISCONNECTED
        }
    }

    /**
     * Verifies whether the device is currently connected to a Wi-Fi network.
     */
    fun isWifiConnected(context: Context): Boolean {
        return getNetworkConnectionType(context) == NetworkConnectionType.WIFI
    }

    fun detectGatewayAndIp(context: Context): Pair<String?, String?> {
        // Enforce Wi-Fi only: Never resolve mobile carrier IP/gateways as local routers
        if (!isWifiConnected(context)) {
            return Pair(null, null)
        }
        try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
            val dhcp = wm?.dhcpInfo
            if (dhcp != null && dhcp.gateway != 0 && dhcp.ipAddress != 0) {
                val gateway = formatIntToIp(dhcp.gateway)
                val ownIp = formatIntToIp(dhcp.ipAddress)
                if (gateway != "0.0.0.0" && ownIp != "0.0.0.0") {
                    return Pair(gateway, ownIp)
                }
            }
        } catch (_: Exception) {
            // Fallback to ConnectivityManager LinkProperties
        }

        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val linkProps = cm.getLinkProperties(cm.activeNetwork) ?: return Pair(null, null)

            val gateway = linkProps.routes
                .firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
                ?.gateway?.hostAddress

            val ownIp = linkProps.linkAddresses
                .map { it.address }
                .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress

            Pair(gateway, ownIp)
        } catch (_: Exception) {
            Pair(null, null)
        }
    }

    fun formatIntToIp(ipInt: Int): String {
        return "${ipInt and 0xFF}.${ipInt shr 8 and 0xFF}.${ipInt shr 16 and 0xFF}.${ipInt shr 24 and 0xFF}"
    }

    /**
     * Reads /proc/net/arp and falls back to `ip neigh` (for Android 10+ SELinux restrictions)
     * to retrieve IP -> MAC mappings known to the kernel.
     */
    fun readArpTable(): Map<String, String> {
        val arpMap = mutableMapOf<String, String>()
        try {
            BufferedReader(FileReader("/proc/net/arp")).use { reader ->
                reader.readLine() // skip header
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val tokens = line!!.trim().split("\\s+".toRegex())
                    if (tokens.size >= 4) {
                        val ip = tokens[0]
                        val flags = tokens[2]
                        val mac = tokens[3]
                        if (flags != "0x0" && mac != "00:00:00:00:00:00" && mac.length == 17) {
                            arpMap[ip] = mac.uppercase(Locale.ROOT)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // /proc/net/arp restricted on Android 10+
        }

        // Merge from `ip neigh` for Android 10+ or stale/incomplete entries not in /proc/net/arp
        try {
            val process = Runtime.getRuntime().exec(arrayOf("ip", "neigh", "show"))
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val tokens = line!!.trim().split("\\s+".toRegex())
                    if (tokens.isNotEmpty() && tokens[0].contains(".")) {
                        val ip = tokens[0]
                        val lladdrIdx = tokens.indexOf("lladdr")
                        if (lladdrIdx != -1 && lladdrIdx + 1 < tokens.size) {
                            val mac = tokens[lladdrIdx + 1]
                            val state = tokens.lastOrNull() ?: ""
                            if (mac.length == 17 && mac != "00:00:00:00:00:00" &&
                                state != "FAILED" && state != "INCOMPLETE" && !arpMap.containsKey(ip)
                            ) {
                                arpMap[ip] = mac.uppercase(Locale.ROOT)
                            }
                        }
                    }
                }
            }
            process.destroy()
        } catch (_: Exception) {
            // ip neigh unavailable
        }
        return arpMap
    }

    fun lookupVendor(mac: String?, isGateway: Boolean = false): String {
        return OuiVendorDatabase.lookupVendor(mac, isGateway)
    }

    /**
     * Extracts structured Brand and Model names from network parameters.
     */
    fun extractBrandAndModel(
        vendor: String?,
        mac: String?,
        hostname: String?,
        httpTitle: String?,
        openPorts: List<Int>,
        isGateway: Boolean,
        isThisDevice: Boolean
    ): Pair<String, String> {
        if (isThisDevice) {
            val b = Build.MANUFACTURER.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            val m = Build.MODEL
            return Pair(b, m)
        }

        val cleanVendor = if (isGateway && (vendor == null || vendor.contains("Private MAC") || vendor == "Unknown")) {
            "Gateway Router"
        } else {
            vendor ?: "Unknown"
        }
        val lowerHost = (hostname ?: "").lowercase(Locale.ROOT)
        val lowerTitle = (httpTitle ?: "").lowercase(Locale.ROOT)

        // 1. Determine Brand
        var detectedBrand = when {
            cleanVendor.contains("TP-Link", true) -> "TP-Link"
            cleanVendor.contains("ASUS", true) -> "ASUS"
            cleanVendor.contains("Netgear", true) -> "Netgear"
            cleanVendor.contains("D-Link", true) -> "D-Link"
            cleanVendor.contains("Cisco", true) -> "Cisco"
            cleanVendor.contains("Linksys", true) -> "Linksys"
            cleanVendor.contains("Ubiquiti", true) || cleanVendor.contains("UniFi", true) -> "Ubiquiti"
            cleanVendor.contains("MikroTik", true) -> "MikroTik"
            cleanVendor.contains("Tenda", true) -> "Tenda"
            cleanVendor.contains("Mercusys", true) -> "Mercusys"
            cleanVendor.contains("Apple", true) -> "Apple"
            cleanVendor.contains("Samsung", true) -> "Samsung"
            cleanVendor.contains("Xiaomi", true) || cleanVendor.contains("Redmi", true) -> "Xiaomi"
            cleanVendor.contains("OnePlus", true) -> "OnePlus"
            cleanVendor.contains("Oppo", true) -> "Oppo"
            cleanVendor.contains("Realme", true) -> "Realme"
            cleanVendor.contains("Vivo", true) || cleanVendor.contains("iQOO", true) -> "Vivo"
            cleanVendor.contains("Huawei", true) || cleanVendor.contains("Honor", true) -> "Huawei"
            cleanVendor.contains("Motorola", true) -> "Motorola"
            cleanVendor.contains("Google", true) || cleanVendor.contains("Nest", true) -> "Google"
            cleanVendor.contains("Amazon", true) -> "Amazon"
            cleanVendor.contains("Sony", true) || cleanVendor.contains("PlayStation", true) -> "Sony"
            cleanVendor.contains("Microsoft", true) || cleanVendor.contains("Xbox", true) -> "Microsoft"
            cleanVendor.contains("HP", true) -> "HP"
            cleanVendor.contains("Canon", true) -> "Canon"
            cleanVendor.contains("Epson", true) -> "Epson"
            cleanVendor.contains("Brother", true) -> "Brother"
            cleanVendor.contains("Dell", true) -> "Dell"
            cleanVendor.contains("Lenovo", true) -> "Lenovo"
            cleanVendor.contains("Intel", true) -> "Intel"
            cleanVendor.contains("Espressif", true) -> "Espressif"
            cleanVendor.contains("Tuya", true) -> "Tuya"
            cleanVendor.contains("Philips", true) -> "Philips"
            cleanVendor.contains("Sonos", true) -> "Sonos"
            cleanVendor.contains("LG", true) -> "LG"
            cleanVendor.contains("Synology", true) -> "Synology"
            cleanVendor.contains("QNAP", true) -> "QNAP"
            cleanVendor.contains("Raspberry", true) -> "Raspberry Pi"
            cleanVendor.contains("Roku", true) -> "Roku"
            else -> null
        }

        if (detectedBrand == null) {
            detectedBrand = when {
                openPorts.contains(62078) || openPorts.contains(7000) -> "Apple"
                openPorts.contains(5357) || openPorts.contains(3389) -> "Windows PC"
                openPorts.contains(5555) -> "Android"
                lowerTitle.contains("tp-link") || lowerHost.contains("tplink") -> "TP-Link"
                lowerTitle.contains("asus") || lowerHost.contains("asus") -> "ASUS"
                lowerTitle.contains("netgear") || lowerHost.contains("netgear") -> "Netgear"
                lowerTitle.contains("d-link") || lowerHost.contains("dlink") -> "D-Link"
                lowerTitle.contains("openwrt") || lowerTitle.contains("luci") -> "OpenWrt"
                lowerTitle.contains("ubiquiti") || lowerTitle.contains("unifi") -> "Ubiquiti"
                lowerTitle.contains("mikrotik") || lowerHost.contains("mikrotik") -> "MikroTik"
                lowerHost.contains("iphone") || lowerHost.contains("ipad") || lowerHost.contains("macbook") || lowerHost.contains("apple") -> "Apple"
                lowerHost.contains("galaxy") || lowerHost.contains("samsung") -> "Samsung"
                lowerHost.contains("pixel") -> "Google"
                lowerHost.contains("desktop") || lowerHost.contains("laptop") -> "Windows PC"
                isGateway -> "Gateway Router"
                cleanVendor.contains("Private MAC") -> "Private MAC"
                else -> if (cleanVendor != "Unknown") cleanVendor else "Network Client"
            }
        }

        // 2. Determine Model
        var detectedModel: String? = null

        // Try extracting model from HTTP title (often holds exact model like Archer C6, RT-AC68U)
        if (!httpTitle.isNullOrBlank()) {
            val t = httpTitle.trim()
            val cleaned = t.replace(Regex("(?i)^(tp-link|asus|netgear|d-link|tenda|mercusys|wireless|router|home|admin|login|portal)\\s*"), "")
                .replace(Regex("(?i)\\s*(router|management|console|web\\s*interface|portal|login|administration)$"), "")
                .trim()
            if (cleaned.length in 2..40) {
                detectedModel = cleaned
            } else if (t.length <= 40) {
                detectedModel = t
            }
        }

        // Try extracting model from canonical hostname
        if (detectedModel.isNullOrBlank() && !hostname.isNullOrBlank()) {
            val h = hostname.trim()
            val friendly = h.replace(".local", "").replace(".lan", "").replace(".home", "")
                .replace("-", " ").replace("_", " ")
            if (friendly.length in 3..35 && !friendly.all { it.isDigit() || it == '.' }) {
                detectedModel = friendly.split(" ").filter { it.isNotBlank() }
                    .joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
            }
        }

        // Fallback to role-based model name
        if (detectedModel.isNullOrBlank()) {
            detectedModel = when {
                isGateway -> "Primary Gateway"
                openPorts.contains(9100) || openPorts.contains(631) -> "$detectedBrand Network Printer"
                openPorts.contains(554) -> "$detectedBrand IP Camera"
                openPorts.contains(8008) || openPorts.contains(8009) -> "$detectedBrand Smart TV / Streamer"
                openPorts.contains(5000) -> "$detectedBrand NAS Storage"
                openPorts.contains(445) || openPorts.contains(139) -> "$detectedBrand Workstation"
                detectedBrand == "Espressif" -> "ESP32 / ESP8266 IoT Chip"
                detectedBrand == "Tuya" -> "Smart Life IoT Device"
                detectedBrand == "Philips" -> "Hue Smart Lighting Bridge"
                detectedBrand == "Sonos" -> "Wireless Audio Speaker"
                detectedBrand == "Roku" -> "Roku Streaming Device"
                detectedBrand == "Apple" -> "Apple Device"
                detectedBrand == "Samsung" -> "Samsung Device"
                detectedBrand == "Motorola" -> "Motorola Phone"
                detectedBrand == "Private MAC" -> "Wi-Fi Device (Private MAC)"
                detectedBrand == "Network Client" || detectedBrand == "Network Device" -> "Network Client"
                openPorts.contains(80) || openPorts.contains(443) || openPorts.contains(8080) -> "$detectedBrand Web Console"
                else -> "$detectedBrand Device"
            }
        }

        return Pair(detectedBrand, detectedModel)
    }

    /**
     * Stage 1: Broadcasts lightweight ARP-triggering probes across all 254 hosts on the subnet
     * and reads the resulting kernel ARP/neighbor cache to map IP -> MAC addresses.
     */
    suspend fun broadcastArpSweep(subnetPrefix: String): Map<String, String> = withContext(Dispatchers.IO) {
        val probeJobs = (1..254).map { hostNum ->
            async {
                val ip = "$subnetPrefix.$hostNum"
                try {
                    java.net.DatagramSocket().use { udp ->
                        val payload = byteArrayOf(0x00)
                        val addr = InetAddress.getByName(ip)
                        udp.send(java.net.DatagramPacket(payload, payload.size, addr, 9))
                        udp.send(java.net.DatagramPacket(payload, payload.size, addr, 5353))
                    }
                } catch (_: Exception) {}
                try {
                    InetAddress.getByName(ip).isReachable(160)
                } catch (_: Exception) {}
            }
        }
        probeJobs.awaitAll()
        kotlinx.coroutines.delay(150)
        readArpTable()
    }

    suspend fun scanHost(
        ip: String,
        gatewayIp: String?,
        ownIp: String?,
        cachedMacs: Map<String, String>,
        protocolInfo: ProtocolDeviceInfo? = null
    ): NetworkDevice? = withContext(Dispatchers.IO) {
        val isGateway = (ip == gatewayIp)
        val isThisDevice = (ip == ownIp)

        var minLatency: Long? = null
        var isAlive = isGateway || isThisDevice || cachedMacs.containsKey(ip)

        // 1. Initial quick reachability probe if not already known
        if (!isAlive) {
            try {
                val start = System.currentTimeMillis()
                val reachable = InetAddress.getByName(ip).isReachable(180)
                if (reachable) {
                    isAlive = true
                    minLatency = System.currentTimeMillis() - start
                }
            } catch (_: Exception) {}
        }

        // If not ICMP responsive, probe common web ports 80/443 with fast timeout
        if (!isAlive) {
            for (probePort in intArrayOf(80, 443)) {
                try {
                    val start = System.currentTimeMillis()
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(ip, probePort), 160)
                        isAlive = true
                        minLatency = System.currentTimeMillis() - start
                    }
                    if (isAlive) break
                } catch (_: Exception) {}
            }
        }

        // Check ARP table
        val mac = cachedMacs[ip] ?: readArpForIp(ip)
        if (mac != null && mac != "00:00:00:00:00:00") {
            isAlive = true
        }

        if (!isAlive) return@withContext null

        // 2. For active hosts, probe ports concurrently with low overhead
        val openPorts = mutableListOf<Int>()
        val portJobs = PORTS_TO_CHECK.map { port ->
            async {
                val start = System.currentTimeMillis()
                try {
                    Socket().use { socket ->
                        socket.connect(InetSocketAddress(ip, port), 200)
                        val elapsed = System.currentTimeMillis() - start
                        Pair(port, elapsed)
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }

        val probed = portJobs.awaitAll().filterNotNull()
        for ((port, latency) in probed) {
            openPorts.add(port)
            if (minLatency == null || latency < minLatency!!) {
                minLatency = latency
            }
        }

        // 4. Stage 3 Protocol Querying: NetBIOS (137/udp), Unicast mDNS PTR (5353/udp), Router DNS PTR (53/udp), & Java DNS
        val netBiosInfo = ProtocolDiscovery.queryNetBiosInfo(ip)
        val mergedProto = ProtocolDiscovery.mergeProtocolInfo(protocolInfo, netBiosInfo)
        val ptrHost = mergedProto.hostname
            ?: ProtocolDiscovery.queryReversePtr(ip, ip, 5353)
            ?: (if (!gatewayIp.isNullOrBlank()) ProtocolDiscovery.queryReversePtr(ip, gatewayIp, 53) else null)
            ?: try {
                val resolved = InetAddress.getByName(ip).canonicalHostName
                if (resolved != ip && resolved.isNotBlank()) resolved else null
            } catch (_: Exception) {
                null
            }
        val hostname = ptrHost

        // 5. Check HTTP HTML Title and Server Headers (Great for Routers, Printers, Cameras)
        val httpTitle = if (openPorts.contains(80) || openPorts.contains(443) || openPorts.contains(8080)) {
            val port = if (openPorts.contains(80)) 80 else if (openPorts.contains(443)) 443 else 8080
            fetchTitleAndBanner(ip, port)
        } else null

        // 6. Stage 2 OUI Vendor Lookup & Stage 3 Classification
        val vendor = OuiVendorDatabase.lookupVendor(mac, isGateway).let { v ->
            if (v == "Network Client" && !mergedProto.manufacturer.isNullOrBlank()) mergedProto.manufacturer else v
        }
        val effectiveTitle = httpTitle ?: mergedProto.deviceName ?: mergedProto.modelName
        val deviceType = classifyDevice(
            isGateway = isGateway,
            isThisDevice = isThisDevice,
            openPorts = openPorts,
            vendor = vendor,
            httpTitle = effectiveTitle,
            hostname = hostname
        )

        val portServices = openPorts.map { getServiceName(it) }
        val services = (portServices + mergedProto.services).distinct()
        val (brand, model) = extractBrandAndModel(
            vendor = vendor,
            mac = mac,
            hostname = hostname,
            httpTitle = effectiveTitle,
            openPorts = openPorts,
            isGateway = isGateway,
            isThisDevice = isThisDevice
        )

        NetworkDevice(
            ip = ip,
            mac = mac,
            hostname = hostname,
            vendor = vendor,
            brand = brand,
            model = mergedProto.modelName ?: model,
            deviceType = deviceType,
            isGateway = isGateway,
            isThisDevice = isThisDevice,
            openPorts = openPorts,
            services = services,
            pingMs = minLatency,
            httpTitle = effectiveTitle
        )
    }

    private fun readArpForIp(targetIp: String): String? {
        try {
            BufferedReader(FileReader("/proc/net/arp")).use { reader ->
                reader.readLine() // header
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val tokens = line!!.trim().split("\\s+".toRegex())
                    if (tokens.size >= 4 && tokens[0] == targetIp) {
                        val flags = tokens[2]
                        val mac = tokens[3]
                        if (flags != "0x0" && mac != "00:00:00:00:00:00" && mac.length == 17) {
                            return mac.uppercase(Locale.ROOT)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // /proc/net/arp restricted on Android 10+
        }

        return try {
            val process = Runtime.getRuntime().exec(arrayOf("ip", "neigh", "show", targetIp))
            var foundMac: String? = null
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val tokens = line!!.trim().split("\\s+".toRegex())
                    val lladdrIdx = tokens.indexOf("lladdr")
                    if (lladdrIdx != -1 && lladdrIdx + 1 < tokens.size) {
                        val mac = tokens[lladdrIdx + 1]
                        val state = tokens.lastOrNull() ?: ""
                        if (mac.length == 17 && mac != "00:00:00:00:00:00" &&
                            state != "FAILED" && state != "INCOMPLETE"
                        ) {
                            foundMac = mac.uppercase(Locale.ROOT)
                            break
                        }
                    }
                }
            }
            process.destroy()
            foundMac
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchTitleAndBanner(ip: String, port: Int): String? {
        val scheme = if (port == 443 || port == 8443) "https" else "http"
        val portSuffix = if (port == 80 || port == 443) "" else ":$port"
        var conn: HttpURLConnection? = null
        return try {
            val url = URI("$scheme://$ip$portSuffix/").toURL()
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 400
                readTimeout = 400
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0")
            }

            val server = conn.getHeaderField("Server")
            val auth = conn.getHeaderField("WWW-Authenticate")

            // Read the initial HTML response body to find <title>
            var bodyTitle: String? = null
            try {
                conn.inputStream.use { input ->
                    val reader = BufferedReader(InputStreamReader(input))
                    val buffer = CharArray(2048)
                    val read = reader.read(buffer)
                    if (read > 0) {
                        val snippet = String(buffer, 0, read)
                        val matcher = Pattern.compile("(?i)<title[^>]*>(.*?)</title>").matcher(snippet)
                        if (matcher.find()) {
                            val raw = matcher.group(1)?.trim()
                            if (!raw.isNullOrBlank() && raw.length < 50) {
                                bodyTitle = raw
                            }
                        }
                    }
                }
            } catch (_: Exception) {}

            when {
                !bodyTitle.isNullOrBlank() -> bodyTitle
                !server.isNullOrBlank() -> server.trim()
                !auth.isNullOrBlank() -> auth.trim()
                else -> null
            }
        } catch (_: Exception) {
            null
        } finally {
            try { conn?.disconnect() } catch (_: Exception) {}
        }
    }

    fun classifyDevice(
        isGateway: Boolean = false,
        isThisDevice: Boolean = false,
        openPorts: List<Int> = emptyList(),
        vendor: String = "Unknown",
        httpTitle: String? = null,
        hostname: String? = null
    ): DeviceType {
        if (isGateway) return DeviceType.ROUTER
        if (isThisDevice) return DeviceType.PHONE

        val lowerHost = (hostname ?: "").lowercase(Locale.ROOT)
        val lowerTitle = (httpTitle ?: "").lowercase(Locale.ROOT)

        if (lowerTitle.contains("router") || lowerTitle.contains("luci") || lowerTitle.contains("tp-link") ||
            lowerTitle.contains("d-link") || lowerTitle.contains("netgear") || lowerTitle.contains("asus") ||
            lowerTitle.contains("tenda") || lowerTitle.contains("mercusys") || lowerTitle.contains("wireless") ||
            lowerTitle.contains("unifi") || lowerTitle.contains("mikrotik")
        ) {
            return DeviceType.ROUTER
        }

        if (openPorts.contains(554) || lowerHost.contains("camera") || lowerHost.contains("dvr") || lowerHost.contains("nvr") || lowerTitle.contains("camera")) {
            return DeviceType.CAMERA
        }
        if (openPorts.contains(5000) || vendor.contains("Synology") || vendor.contains("QNAP") || lowerHost.contains("nas") || lowerTitle.contains("nas") || lowerTitle.contains("diskstation")) {
            return DeviceType.STORAGE
        }
        if (openPorts.contains(9100) || openPorts.contains(631) || lowerHost.contains("printer") || vendor.contains("Printer") || vendor.contains("Canon") || vendor.contains("Epson") || vendor.contains("Brother")) {
            return DeviceType.PRINTER
        }
        if (openPorts.contains(8008) || openPorts.contains(8009) || lowerHost.contains("chromecast") || lowerHost.contains("tv") || lowerHost.contains("roku") || vendor.contains("TV") || vendor.contains("Sonos")) {
            return DeviceType.TV
        }
        if (openPorts.contains(445) || openPorts.contains(139) || openPorts.contains(5357) || openPorts.contains(3389) || lowerHost.contains("desktop") || lowerHost.contains("laptop") || (!vendor.contains("Private MAC") && (vendor.contains("PC") || vendor.contains("Dell") || vendor.contains("Lenovo") || vendor.contains("Intel")))) {
            return DeviceType.COMPUTER
        }
        if (vendor.contains("Espressif") || vendor.contains("Tuya") || vendor.contains("Smart Home") || vendor.contains("Smart IoT") || vendor.contains("Philips") || vendor.contains("Amazon") || lowerHost.contains("esp") || lowerHost.contains("iot")) {
            return DeviceType.IOT
        }
        if (openPorts.contains(62078) || openPorts.contains(5555) || openPorts.contains(7000) || vendor.contains("Apple") || vendor.contains("Samsung") || vendor.contains("Huawei") || vendor.contains("Xiaomi") ||
            vendor.contains("OnePlus") || vendor.contains("Oppo") || vendor.contains("Realme") || vendor.contains("Vivo") ||
            vendor.contains("Honor") || vendor.contains("Motorola") || vendor.contains("Private MAC") ||
            lowerHost.contains("phone") || lowerHost.contains("galaxy") || lowerHost.contains("iphone")
        ) {
            return DeviceType.PHONE
        }
        if (vendor.contains("TP-Link") || vendor.contains("Netgear") || vendor.contains("D-Link") || vendor.contains("ASUS") || vendor.contains("Tenda") || vendor.contains("Cisco") || vendor.contains("Linksys") || vendor.contains("Ubiquiti") || vendor.contains("MikroTik")) {
            return DeviceType.ROUTER
        }

        return DeviceType.UNKNOWN
    }

    /**
     * Multi-Stage Discovery Engine:
     *   Stage 1: Broadcast ARP-triggering probes across the subnet to map IP -> MAC.
     *   Stage 2: Extract OUI from MAC and query OuiVendorDatabase for manufacturer.
     *   Stage 3: Query discovered devices via mDNS, NetBIOS, UPnP, and port/HTTP probes.
     */
    suspend fun scanSubnet(
        subnetPrefix: String,
        gatewayIp: String?,
        ownIp: String?,
        context: Context? = null,
        onProgress: (scanned: Int, total: Int, foundDevice: NetworkDevice?) -> Unit
    ): List<NetworkDevice> = withContext(Dispatchers.IO) {
        val totalHosts = 254
        var scannedCount = 0
        val discovered = mutableListOf<NetworkDevice>()

        val multicastLock = try {
            val wm = context?.applicationContext?.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
            wm?.createMulticastLock("RouterHubMulticast")?.apply {
                setReferenceCounted(true)
                acquire()
            }
        } catch (_: Exception) {
            null
        }

        try {
            // Stage 1 (+ parallel Stage 3 multicast discovery for UPnP & mDNS with MulticastLock held)
            val upnpJob = async { ProtocolDiscovery.discoverUpnpDevices() }
            val mdnsJob = async { ProtocolDiscovery.discoverMdnsDevices() }
            val arpMap = broadcastArpSweep(subnetPrefix).toMutableMap()
            val upnpMap = upnpJob.await()
            val mdnsMap = mdnsJob.await()

            val protocolMap = mutableMapOf<String, ProtocolDeviceInfo>()
            (upnpMap.keys + mdnsMap.keys).distinct().forEach { ip ->
                protocolMap[ip] = ProtocolDiscovery.mergeProtocolInfo(upnpMap[ip], mdnsMap[ip])
            }

            // Stage 2 & 3: Scan hosts in concurrent batches, resolving OUI vendor + NetBIOS/PTR/ports/HTTP
            (1..totalHosts).chunked(40).forEach { batch ->
                val jobs = batch.map { hostNum ->
                    async {
                        val ip = "$subnetPrefix.$hostNum"
                        val device = scanHost(ip, gatewayIp, ownIp, arpMap, protocolMap[ip])
                        Pair(ip, device)
                    }
                }
                val results = jobs.awaitAll()
                val updatedArp = readArpTable()

                for ((ip, device) in results) {
                    scannedCount++
                    val arpMac = updatedArp[ip]
                    val finalDevice = if (device != null) {
                        val resolvedMac = device.mac ?: arpMac
                        val resolvedVendor = if (resolvedMac != null) OuiVendorDatabase.lookupVendor(resolvedMac, device.isGateway) else (device.vendor ?: "Unknown")
                        val resolvedType = classifyDevice(
                            isGateway = device.isGateway,
                            isThisDevice = device.isThisDevice,
                            openPorts = device.openPorts,
                            vendor = resolvedVendor,
                            httpTitle = device.httpTitle,
                            hostname = device.hostname
                        )
                        val (brand, model) = extractBrandAndModel(
                            vendor = resolvedVendor,
                            mac = resolvedMac,
                            hostname = device.hostname,
                            httpTitle = device.httpTitle,
                            openPorts = device.openPorts,
                            isGateway = device.isGateway,
                            isThisDevice = device.isThisDevice
                        )
                        device.copy(
                            mac = resolvedMac,
                            vendor = resolvedVendor,
                            deviceType = resolvedType,
                            brand = brand,
                            model = device.model ?: model
                        )
                    } else if (arpMac != null || protocolMap.containsKey(ip)) {
                        scanHost(ip, gatewayIp, ownIp, updatedArp, protocolMap[ip])
                    } else null

                    if (finalDevice != null) {
                        discovered.add(finalDevice)
                    }
                    withContext(Dispatchers.Main) {
                        onProgress(scannedCount, totalHosts, finalDevice)
                    }
                }
            }
        } finally {
            try {
                if (multicastLock != null && multicastLock.isHeld) {
                    multicastLock.release()
                }
            } catch (_: Exception) {}
        }

        // Sort: Gateway first, then This Device, then routers, then by IP
        discovered.sortedWith(
            compareByDescending<NetworkDevice> { it.isGateway }
                .thenByDescending { it.isThisDevice }
                .thenByDescending { it.deviceType == DeviceType.ROUTER }
                .thenBy { it.ip.substringAfterLast(".").toIntOrNull() ?: 0 }
        )
    }

    /**
     * Specifically scans and discovers all router candidates on the network.
     * Probes gateway IP, common router IPs, and local subnet hosts with web/router services.
     */
    suspend fun discoverRouters(
        subnetPrefix: String,
        gatewayIp: String?,
        ownIp: String?,
        onRouterDiscovered: (NetworkDevice) -> Unit
    ): List<NetworkDevice> = withContext(Dispatchers.IO) {
        val discoveredList = mutableListOf<NetworkDevice>()
        val seenIps = mutableSetOf<String>()
        val initialArp = readArpTable()

        suspend fun checkAndAddRouter(device: NetworkDevice) {
            val isRouter = device.isGateway ||
                    device.deviceType == DeviceType.ROUTER ||
                    device.openPorts.contains(80) ||
                    device.openPorts.contains(443) ||
                    device.openPorts.contains(8080) ||
                    device.openPorts.contains(8443) ||
                    (device.vendor != null && (
                        device.vendor.contains("TP-Link", ignoreCase = true) ||
                        device.vendor.contains("Netgear", ignoreCase = true) ||
                        device.vendor.contains("ASUS", ignoreCase = true) ||
                        device.vendor.contains("D-Link", ignoreCase = true) ||
                        device.vendor.contains("Tenda", ignoreCase = true) ||
                        device.vendor.contains("Mercusys", ignoreCase = true) ||
                        device.vendor.contains("Cisco", ignoreCase = true) ||
                        device.vendor.contains("Linksys", ignoreCase = true) ||
                        device.vendor.contains("Ubiquiti", ignoreCase = true) ||
                        device.vendor.contains("MikroTik", ignoreCase = true) ||
                        device.vendor.contains("Router", ignoreCase = true)
                    )) ||
                    (device.httpTitle != null && (
                        device.httpTitle.contains("router", ignoreCase = true) ||
                        device.httpTitle.contains("admin", ignoreCase = true) ||
                        device.httpTitle.contains("luci", ignoreCase = true) ||
                        device.httpTitle.contains("gateway", ignoreCase = true) ||
                        device.httpTitle.contains("unifi", ignoreCase = true) ||
                        device.httpTitle.contains("wireless", ignoreCase = true)
                    ))

            if (isRouter && seenIps.add(device.ip)) {
                discoveredList.add(device)
                withContext(Dispatchers.Main) {
                    onRouterDiscovered(device)
                }
            }
        }

        // Priority 1: Check default gateway immediately if available
        if (gatewayIp != null) {
            scanHost(gatewayIp, gatewayIp, ownIp, initialArp)?.let { checkAndAddRouter(it) }
        }

        // Priority 2: Probe most common router host IPs in parallel
        val priorityIps = listOfNotNull(
            gatewayIp,
            "$subnetPrefix.1",
            "$subnetPrefix.254",
            "$subnetPrefix.2",
            "$subnetPrefix.100",
            "192.168.0.1",
            "192.168.1.1",
            "192.168.2.1",
            "192.168.10.1",
            "192.168.0.254",
            "192.168.1.254",
            "10.0.0.1",
            "10.0.1.1"
        ).distinct().filter { !seenIps.contains(it) }

        val priorityJobs = priorityIps.map { ip ->
            async {
                scanHost(ip, gatewayIp, ownIp, initialArp)
            }
        }
        priorityJobs.awaitAll().filterNotNull().forEach { checkAndAddRouter(it) }

        // Priority 3: Full subnet sweep in concurrent batches for any secondary APs/routers
        (1..254).chunked(40).forEach { batch ->
            val jobs = batch.mapNotNull { hostNum ->
                val ip = "$subnetPrefix.$hostNum"
                if (!seenIps.contains(ip)) {
                    async { scanHost(ip, gatewayIp, ownIp, initialArp) }
                } else null
            }

            val results = jobs.awaitAll().filterNotNull()
            val updatedArp = readArpTable()
            for (res in results) {
                val resolvedMac = if (res.mac == null && updatedArp.containsKey(res.ip)) updatedArp[res.ip] else res.mac
                val resolvedVendor = if (resolvedMac != null) lookupVendor(resolvedMac) else res.vendor
                val (brand, model) = extractBrandAndModel(
                    vendor = resolvedVendor,
                    mac = resolvedMac,
                    hostname = res.hostname,
                    httpTitle = res.httpTitle,
                    openPorts = res.openPorts,
                    isGateway = res.isGateway,
                    isThisDevice = res.isThisDevice
                )
                val finalDevice = res.copy(
                    mac = resolvedMac,
                    vendor = resolvedVendor,
                    brand = brand,
                    model = model
                )
                checkAndAddRouter(finalDevice)
            }
        }

        discoveredList.sortedWith(
            compareByDescending<NetworkDevice> { it.isGateway }
                .thenByDescending { it.deviceType == DeviceType.ROUTER }
                .thenBy { it.ip.substringAfterLast(".").toIntOrNull() ?: 0 }
        )
    }
}
