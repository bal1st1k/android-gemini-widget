package com.bal1st1k.geminiwidget.network

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class WakeOnLanTest {

    @Test
    fun parseMac_supportsColonsAndDashesAndCase() {
        val fromColons = WakeOnLan.parseMac("d4:25:8b:dc:4c:cc")
        val fromDashes = WakeOnLan.parseMac("D4-25-8B-DC-4C-CC")
        val expected = byteArrayOf(
            0xD4.toByte(), 0x25.toByte(), 0x8B.toByte(),
            0xDC.toByte(), 0x4C.toByte(), 0xCC.toByte()
        )
        assertArrayEquals(expected, fromColons)
        assertArrayEquals(expected, fromDashes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseMac_rejectsMalformedAddress() {
        WakeOnLan.parseMac("d4:25:8b:dc:4c")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseMac_rejectsNonHexOctet() {
        WakeOnLan.parseMac("d4:25:8b:dc:4c:zz")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseMac_rejectsSignedHexOctet() {
        WakeOnLan.parseMac("-1:23:45:67:89:ab")
    }

    @Test(expected = IllegalArgumentException::class)
    fun sendMagicPacket_rejectsBlankBroadcastIp() {
        WakeOnLan.sendMagicPacket("d4:25:8b:dc:4c:cc", broadcastIp = "   ")
    }

    @Test
    fun buildMagicPacket_produces102BytesWithHeaderAnd16MacRepetitions() {
        val mac = WakeOnLan.parseMac("d4:25:8b:dc:4c:cc")
        val packet = WakeOnLan.buildMagicPacket(mac)

        assertEquals(102, packet.size)
        for (i in 0 until 6) {
            assertEquals(0xFF.toByte(), packet[i])
        }
        for (rep in 0 until 16) {
            val offset = 6 + rep * 6
            assertArrayEquals(mac, packet.copyOfRange(offset, offset + 6))
        }
    }
}
