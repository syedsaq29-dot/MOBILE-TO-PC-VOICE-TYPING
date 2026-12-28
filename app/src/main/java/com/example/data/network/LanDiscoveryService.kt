package com.example.data.network

import android.content.Context
import android.net.Network
import android.net.wifi.WifiManager
import com.example.data.protocol.LanBeacon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.SocketTimeoutException

class LanDiscoveryService(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val DISCOVERY_PORT = 49216
        const val DISCOVERY_QUERY = "PHONE2PC_DISCOVER_V1"

        fun extractUrls(beacon: LanBeacon): List<String> {
            return (beacon.lanUrls + beacon.wsUrl)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
    }

    suspend fun discoverPcs(
        timeoutMs: Int = 1800,
        wifiNetwork: Network? = null
    ): List<LanBeacon> = withContext(Dispatchers.IO) {
        val discovered = linkedMapOf<String, LanBeacon>()
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("phone2pc_lan_scan")?.apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }

        val targets = collectBroadcastTargets(wifiManager)
        val perPassTimeout = if (wifiNetwork != null) (timeoutMs / 2).coerceAtLeast(700) else timeoutMs

        try {
            // 1. Try bound to the active Wi-Fi Network first (crucial when 5G is ON and Wi-Fi has no internet)
            if (wifiNetwork != null) {
                discoverWithSocket(targets, perPassTimeout, wifiNetwork, discovered)
            }
            // 2. Also probe unbound/default routing when nothing found yet (covers Android Mobile Hotspot host mode)
            if (discovered.isEmpty()) {
                discoverWithSocket(targets, perPassTimeout, null, discovered)
            }
        } finally {
            runCatching {
                if (multicastLock?.isHeld == true) multicastLock.release()
            }
        }
        discovered.values.toList()
    }

    private suspend fun discoverWithSocket(
        targets: Set<InetAddress>,
        timeoutMs: Int,
        bindNetwork: Network?,
        discovered: MutableMap<String, LanBeacon>
    ) {
        var socket: DatagramSocket? = null
        try {
            val activeSocket = DatagramSocket().apply {
                broadcast = true
                soTimeout = 350
            }
            socket = activeSocket
            if (bindNetwork != null) {
                runCatching { bindNetwork.bindSocket(activeSocket) }
            }

            val queryBytes = DISCOVERY_QUERY.toByteArray(Charsets.UTF_8)

            fun sendProbes() {
                targets.forEach { address ->
                    runCatching {
                        activeSocket.send(DatagramPacket(queryBytes, queryBytes.size, address, DISCOVERY_PORT))
                    }
                }
            }

            sendProbes()

            val deadline = System.currentTimeMillis() + timeoutMs
            var sentSecondProbe = false
            val buffer = ByteArray(4096)
            while (System.currentTimeMillis() < deadline) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    activeSocket.receive(packet)
                    val payload = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                    val beacon = runCatching { json.decodeFromString<LanBeacon>(payload) }.getOrNull()
                    if (beacon != null && beacon.pcId.isNotBlank()) {
                        // Also synthesize URL from actual UDP sender IP so offline hotspot / multi-NIC always works
                        val senderIp = packet.address?.hostAddress?.takeIf { !it.isNullOrBlank() }
                        val senderUrl = senderIp?.let { "ws://$it:${beacon.port}/ws" }
                        val mergedUrls = buildList {
                            if (senderUrl != null) add(senderUrl)
                            addAll(beacon.lanUrls)
                            if (beacon.wsUrl.isNotBlank()) add(beacon.wsUrl)
                        }.distinct()
                        discovered[beacon.pcId] = beacon.copy(
                            wsUrl = senderUrl ?: beacon.wsUrl,
                            lanUrls = mergedUrls
                        )
                    }
                } catch (_: SocketTimeoutException) {
                    if (!sentSecondProbe) {
                        sentSecondProbe = true
                        delay(80)
                        sendProbes()
                    }
                }
            }
        } catch (_: Exception) {
            // Network unavailable or socket error
        } finally {
            runCatching { socket?.close() }
        }
    }

    suspend fun resolveLanUrlsForPc(
        pcId: String,
        timeoutMs: Int = 1400,
        wifiNetwork: Network? = null
    ): List<String> {
        if (pcId.isBlank()) return emptyList()
        val match = discoverPcs(timeoutMs = timeoutMs, wifiNetwork = wifiNetwork)
            .firstOrNull { it.pcId == pcId } ?: return emptyList()
        return extractUrls(match)
    }

    private fun collectBroadcastTargets(wifiManager: WifiManager?): Set<InetAddress> = buildSet {
        add(InetAddress.getByName("255.255.255.255"))

        // Enumerate all active IPv4 interfaces (covers Wi-Fi, Ethernet, USB tethering, AND offline Mobile Hotspot)
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                iface.interfaceAddresses.forEach { ifAddr ->
                    if (ifAddr.address is Inet4Address) {
                        ifAddr.broadcast?.let { add(it) }
                    }
                }
            }
        }

        // Also check WifiManager DHCP broadcast as fallback on older Android builds
        runCatching {
            @Suppress("DEPRECATION")
            val dhcp = wifiManager?.dhcpInfo
            if (dhcp != null && dhcp.netmask != 0) {
                val broadcastInt = (dhcp.ipAddress and dhcp.netmask) or dhcp.netmask.inv()
                val quads = ByteArray(4) { i -> ((broadcastInt shr (i * 8)) and 0xFF).toByte() }
                add(InetAddress.getByAddress(quads))
            }
        }
    }
}
