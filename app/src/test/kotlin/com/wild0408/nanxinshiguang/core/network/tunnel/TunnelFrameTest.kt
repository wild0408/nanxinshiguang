package com.wild0408.nanxinshiguang.core.network.tunnel

import com.wild0408.nanxinshiguang.core.vpn.tunnel.TunnelFrame
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 帧格式金标准测试。
 *
 * 期望值取自对同一协议的独立公开描述（握手 21 字节布局、数据帧 12 字节头、
 * 心跳计数器小端），用于保证本实现与网关实际报文逐字节一致。
 */
class TunnelFrameTest {

    @Test
    fun handshakeByteLayoutMatchesProtocol() {
        // user="u", token="t" → 总长 21
        val expected = byteArrayOf(
            1, 1, 0, 21, 0, 0, 0, 0, 1, 0, 0, 0,
            1, 0, 1, 'u'.code.toByte(),
            2, 0, 1, 't'.code.toByte(),
            0xFF.toByte(),
        )
        assertArrayEquals(expected, TunnelFrame.encodeHandshake("u", "t"))
    }

    @Test
    fun handshakeTotalLengthIsBigEndian() {
        val frame = TunnelFrame.encodeHandshake("202583470122", "5147a0c5-77ef-4457-9ad0-c5bbd3d4501f")
        val total = ((frame[2].toInt() and 0xFF) shl 8) or (frame[3].toInt() and 0xFF)
        assertEquals(frame.size, total)
        assertEquals(1, frame[0].toInt())
        assertEquals(1, frame[1].toInt())
        assertEquals(1, frame[8].toInt())
        // 终止符必须是最后一个字节
        assertEquals(0xFF, frame.last().toInt() and 0xFF)
    }

    @Test
    fun dataFrameHeaderMatchesProtocol() {
        val packet = ByteArray(20).also { it[0] = 0x45 }
        val frame = TunnelFrame.encodeData(packet)
        val expectedHeader = byteArrayOf(1, 4, 0, 32, 0, 0, 0, 0, 0, 0, 0, 0x29)
        assertArrayEquals(expectedHeader, frame.copyOfRange(0, 12))
        assertArrayEquals(packet, frame.copyOfRange(12, frame.size))
    }

    @Test
    fun heartbeatCounterIsLittleEndian() {
        val frame = TunnelFrame.encodeHeartbeat(0x12345678)
        assertEquals(16, frame.size)
        assertArrayEquals(
            byteArrayOf(0x78, 0x56, 0x34, 0x12),
            frame.copyOfRange(12, 16),
        )
        // 头部固定字段
        assertEquals(1, frame[0].toInt())
        assertEquals(1, frame[1].toInt())
        assertEquals(16, frame[3].toInt())
        assertEquals(3, frame[8].toInt())
    }

    @Test
    fun parsesHandshakeTlvWithBinaryIpAndTextDns() {
        val body = byteArrayOf(
            0x0B, 0, 4, 1, 1, 8, 42,
            0x24, 0, 9,
            '1'.code.toByte(), '2'.code.toByte(), '7'.code.toByte(), '.'.code.toByte(),
            '0'.code.toByte(), '.'.code.toByte(), '0'.code.toByte(), '.'.code.toByte(),
            '1'.code.toByte(),
            0xFF.toByte(),
        )
        val info = TunnelFrame.parseHandshakeTlv(body)
        assertEquals("1.1.8.42", info.virtualIp)
        assertEquals("127.0.0.1", info.dns)
    }

    @Test
    fun rejectsHandshakeWithoutVirtualIp() {
        val body = byteArrayOf(0x24, 0, 9, '1'.code.toByte(), 0xFF.toByte())
        assertThrows(TunnelFrame.FrameException::class.java) {
            TunnelFrame.parseHandshakeTlv(body)
        }
    }

    @Test
    fun rejectsNonZeroHandshakeCode() {
        val header = ByteArray(12).also {
            it[0] = 1; it[1] = 2; it[3] = 12; it[8] = 1
            it[10] = 0x00; it[11] = 0x05
        }
        assertThrows(TunnelFrame.FrameException::class.java) {
            TunnelFrame.decodeHandshake(header, ByteArray(0))
        }
    }

    @Test
    fun decoderHandlesFragmentationAtEverySplit() {
        // 一个控制帧 + 一个数据帧，验证任意切分点都能正确重组
        val wire = byteArrayOf(1, 2, 0, 8, 0, 0, 0, 0, 1, 4, 0, 28, 0, 0, 0, 0) +
            ByteArray(20) { 0x45 }

        for (split in 0..wire.size) {
            val decoder = TunnelFrame.Decoder()
            val packets = decoder.push(wire.copyOfRange(0, split)).toMutableList()
            packets += decoder.push(wire.copyOfRange(split, wire.size))
            assertEquals("split=$split", 1, packets.size)
            assertArrayEquals(ByteArray(20) { 0x45 }, packets[0])
            assertEquals(2L, decoder.completedFrames)
        }
    }

    @Test
    fun decoderRejectsMalformedHeader() {
        val decoder = TunnelFrame.Decoder()
        // type=4 但长度 7 < 8
        assertThrows(TunnelFrame.FrameException::class.java) {
            decoder.push(byteArrayOf(1, 4, 0, 7, 0, 0, 0, 0))
        }
    }

    @Test
    fun decoderRejectsCorruptIpv4() {
        val decoder = TunnelFrame.Decoder()
        // 声明 28 字节，但内层包不足 20 字节
        val wire = byteArrayOf(1, 4, 0, 28, 0, 0, 0, 0) + ByteArray(4)
        val error = assertThrows(TunnelFrame.FrameException::class.java) {
            // 补足长度后再喂，确保走到内层校验
            decoder.push(wire + ByteArray(16))
        }
        assertTrue(error.message!!.contains("IPv4"))
    }
}
