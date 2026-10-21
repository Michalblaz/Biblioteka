package org.example.project.core.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

actual suspend fun discoverLanHosts(): List<DiscoveredLanHost> = withContext(Dispatchers.IO) {
    val result = linkedMapOf<String, DiscoveredLanHost>()
    try {
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.soTimeout = 650
            val request = LAN_DISCOVERY_REQUEST.encodeToByteArray()
            socket.send(DatagramPacket(
                request, request.size, InetAddress.getByName("255.255.255.255"), LAN_DISCOVERY_PORT
            ))
            repeat(5) {
                val bytes = ByteArray(256)
                val packet = DatagramPacket(bytes, bytes.size)
                try {
                    socket.receive(packet)
                    val ip = packet.address.hostAddress.orEmpty()
                    val msg = String(packet.data, packet.offset, packet.length, Charsets.UTF_8)
                    if (isPrivateLanAddress(ip) && msg.startsWith(LAN_DISCOVERY_REPLY + "|")) {
                        val name = msg.substringAfter('|').take(60).ifBlank { "Komputer" }
                        result[ip] = DiscoveredLanHost(ip, name)
                    }
                } catch (_: SocketTimeoutException) {
                    return@use
                }
            }
        }
    } catch (_: Exception) { /* User can type IP manually. */ }
    result.values.toList()
}
