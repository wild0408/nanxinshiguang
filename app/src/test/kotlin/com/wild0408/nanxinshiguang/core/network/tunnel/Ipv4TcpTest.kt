package com.wild0408.nanxinshiguang.core.network.tunnel

import com.wild0408.nanxinshiguang.core.vpn.tunnel.Ipv4Tcp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Ipv4TcpTest {

    @Test
    fun checksumMatchesKnownValue() {
        // RFC 1071 示例：校验和之后整体再校验应为 0xFFFF→取反为 0
        val header = byteArrayOf(
            0x45, 0x00, 0x00, 0x3C, 0x1C, 0x46, 0x40, 0x00,
            0x40, 0x06.toByte(), 0x00, 0x00, 0xAC.toByte(), 0x10, 0x0A, 0x63,
            0xAC.toByte(), 0x10, 0x0A, 0x0C,
        )
        val sum = Ipv4Tcp.checksum(header)
        // 回填后再算一次应为 0
        header[10] = (sum shr 8).toByte()
        header[11] = sum.toByte()
        assertEquals(0, Ipv4Tcp.checksum(header))
    }

    @Test
    fun buildsSynWithExpectedLayout() {
        val packet = Ipv4Tcp.buildPacket(
            srcIp = "10.8.0.5",
            dstIp = "202.195.225.220",
            srcPort = 51234,
            dstPort = 443,
            seq = 0x12345678L,
            ack = 0,
            flags = 0x02,
        )
        assertEquals(40, packet.size)
        assertEquals(0x45, packet[0].toInt() and 0xFF)
        // IPv4 总长度字段包含 IP 头 + TCP 头（无负载时为 40）
        assertEquals(40, ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF))
        assertEquals(6, packet[9].toInt() and 0xFF)
        // TCP 头从 20 开始
        assertEquals(51234, ((packet[20].toInt() and 0xFF) shl 8) or (packet[21].toInt() and 0xFF))
        assertEquals(443, ((packet[22].toInt() and 0xFF) shl 8) or (packet[23].toInt() and 0xFF))
        assertEquals(0x02, packet[33].toInt() and 0xFF) // SYN
        val dataOffset = (packet[32].toInt() and 0xF0) shr 4
        assertEquals(5, dataOffset)
    }

    @Test
    fun parsesOwnSynRoundTrip() {
        val packet = Ipv4Tcp.buildPacket(
            srcIp = "10.8.0.5",
            dstIp = "202.195.225.220",
            srcPort = 51234,
            dstPort = 443,
            seq = 0x12345678L,
            ack = 0,
            flags = 0x02,
        )
        val parsed = Ipv4Tcp.parse(packet)
        assertNotNull(parsed)
        parsed!!
        assertEquals("10.8.0.5", parsed.srcIp)
        assertEquals("202.195.225.220", parsed.dstIp)
        assertEquals(51234, parsed.srcPort)
        assertEquals(443, parsed.dstPort)
        assertEquals(0x12345678L, parsed.seq)
        assertTrue(parsed.isSyn)
        assertTrue(!parsed.isAck)
    }

    @Test
    fun parsesPayloadCorrectly() {
        val payload = "GET / HTTP/1.1\r\n".toByteArray()
        val packet = Ipv4Tcp.buildPacket(
            srcIp = "10.8.0.5",
            dstIp = "1.1.1.1",
            srcPort = 40000,
            dstPort = 80,
            seq = 1,
            ack = 1,
            flags = 0x18, // PSH|ACK
            payload = payload,
        )
        val parsed = Ipv4Tcp.parse(packet)!!
        assertEquals(payload.size, parsed.payload.size)
        assertEquals("GET / HTTP/1.1\r\n", parsed.payload.decodeToString())
        assertTrue(parsed.isPsh)
        assertTrue(parsed.isAck)
    }

    @Test
    fun rejectsNonIpv4AndShortPackets() {
        assertNull(Ipv4Tcp.parse(ByteArray(10)))
        assertNull(Ipv4Tcp.parse(ByteArray(40) { 0x60.toByte() }))
        // IPv4 但是 UDP
        val udp = ByteArray(40).also { it[0] = 0x45; it[9] = 17 }
        assertNull(Ipv4Tcp.parse(udp))
    }

    @Test
    fun detectsRstAndFinFlags() {
        val rst = Ipv4Tcp.buildPacket(
            "1.1.1.1", "10.8.0.5", 443, 40000, 0, 0, 0x14,
        )
        assertTrue(Ipv4Tcp.parse(rst)!!.isRst)
        val fin = Ipv4Tcp.buildPacket(
            "1.1.1.1", "10.8.0.5", 443, 40000, 0, 0, 0x11,
        )
        assertTrue(Ipv4Tcp.parse(fin)!!.isFin)
    }
}
