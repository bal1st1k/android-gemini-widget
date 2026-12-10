package com.bal1st1k.geminiwidget.network

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Builds and sends Wake-on-LAN UDP magic packets over the local network.
 */
object WakeOnLan {

    private const val MAGIC_HEADER_BYTES = 6
    private const val MAC_OCTETS = 6
    private const val MAC_REPETITIONS = 16
    const val MAGIC_PACKET_LENGTH = MAGIC_HEADER_BYTES + MAC_OCTETS * MAC_REPETITIONS

    fun parseMac(mac: String): ByteArray {
        val cleaned = mac.trim()
        val parts = cleaned.split(':', '-')
        if (parts.size != MAC_OCTETS || parts.any { it.length != 2 }) {
            throw IllegalArgumentException("Invalid MAC address: '$mac'")
        }
        val bytes = ByteArray(MAC_OCTETS)
        for (i in 0 until MAC_OCTETS) {
            val part = parts[i]
            if (!part.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                throw IllegalArgumentException("Invalid hex octet '$part' in MAC '$mac'")
            }
            val octet = part.toInt(16)
            bytes[i] = octet.toByte()
        }
        return bytes
    }

    fun buildMagicPacket(macBytes: ByteArray): ByteArray {
        require(macBytes.size == MAC_OCTETS) {
            "MAC address must be $MAC_OCTETS bytes, got ${macBytes.size}"
        }
        val packet = ByteArray(MAGIC_PACKET_LENGTH)
        for (i in 0 until MAGIC_HEADER_BYTES) {
            packet[i] = 0xFF.toByte()
        }
        for (rep in 0 until MAC_REPETITIONS) {
            val offset = MAGIC_HEADER_BYTES + rep * MAC_OCTETS
            System.arraycopy(macBytes, 0, packet, offset, MAC_OCTETS)
        }
        return packet
    }

    fun sendMagicPacket(
        mac: String,
        broadcastIp: String = "255.255.255.255",
        port: Int = 9
    ) {
        require(port in 1..65535) { "Invalid UDP port: $port" }
        val targetIp = broadcastIp.trim()
        require(targetIp.isNotEmpty()) { "Broadcast IP must not be blank" }
        val macBytes = parseMac(mac)
        val payload = buildMagicPacket(macBytes)
        val address = InetAddress.getByName(targetIp)
        DatagramSocket().use { socket ->
            socket.broadcast = true
            val datagram = DatagramPacket(payload, payload.size, address, port)
            socket.send(datagram)
        }
    }
}
