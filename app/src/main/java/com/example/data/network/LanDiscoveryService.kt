package com.example.data.network

import android.content.Context
import android.net.wifi.WifiManager
import com.example.data.protocol.LanBeacon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

class LanDiscoveryService(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val DISCOVERY_PORT = 49216
        const val DISCOVERY_QUERY = "PHONE2PC_DISCOVER_V1"
    }

    suspend fun discoverPcs(timeoutMs: Int = 1800): List<LanBeacon> = withContext(Dispatchers.IO) {
        val discovered = linkedMapOf<String, LanBeacon>()
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = wifiManager?.createMulticastLock("phone2pc_lan_scan")?.apply {
            setReferenceCounted(false)
            runCatching { acquire() }
        }

        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket().apply {
                broadcast = true
                soTimeout = 450
            }

            val queryBytes = DISCOVERY_QUERY.toByteArray(Charsets.UTF_8)
            val targets = buildSet {
                add(InetAddress.getByName("255.255.255.255"))
                runCatching {
                    val dhcp = wifiManager?.dhcpInfo
                    if (dhcp != null && dhcp.netmask != 0) {
                        val broadcastInt = (dhcp.ipAddress and dhcp.netmask) or dhcp.netmask.inv()
                        val quads = ByteArray(4) { i -> ((broadcastInt shr (i * 8)) and 0xFF).toByte() }
                        add(InetAddress.getByAddress(quads))
                    }
                }
            }

            targets.forEach { address ->
                runCatching {
                    socket.send(DatagramPacket(queryBytes, queryBytes.size, address, DISCOVERY_PORT))
                }
            }

            val deadline = System.currentTimeMillis() + timeoutMs
            val buffer = ByteArray(2048)
            while (System.currentTimeMillis() < deadline) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                    val payload = String(packet.data, 0, packet.length, Charsets.UTF_8).trim()
                    val beacon = runCatching { json.decodeFromString<LanBeacon>(payload) }.getOrNull()
                    if (beacon != null) {
                        discovered[beacon.pcId] = beacon
                    }
                } catch (_: SocketTimeoutException) {
                    // Continue until deadline
                }
            }
        } catch (_: Exception) {
            // Network unavailable or socket error
        } finally {
            runCatching { socket?.close() }
            runCatching {
                if (multicastLock?.isHeld == true) multicastLock.release()
            }
        }
        discovered.values.toList()
    }
}
