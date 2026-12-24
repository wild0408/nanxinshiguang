package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.vpn.tunnel.Ipv4Tcp
import com.wild0408.nanxinshiguang.core.vpn.tunnel.TunnelFrame
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class VpnCoreTest {
    @Test
    fun tunnelFrame_handshakeAndDataDecoder() {
        val handshake = TunnelFrame.encodeHandshake("202583470122", "token-123")
        assertEquals(1, handshake[0].toInt())
        assertEquals(1, handshake[1].toInt())
        val total = ((handshake[2].toInt() and 0xFF) shl 8) or (handshake[3].toInt() and 0xFF)
        assertEquals(handshake.size, total)

        val tlvBody = byteArrayOf(
            0x0B, 0x00, 0x04, 10, 20, 30, 40,
            0x24, 0x00, 0x03, '1'.code.toByte(), '.'.code.toByte(), '1'.code.toByte(),
            0xFF.toByte(),
        )
        val header = ByteArray(12).apply {
            this[0] = 1
            this[1] = 2
            this[8] = 1
            val length = 12 + tlvBody.size
            this[2] = (length shr 8).toByte()
            this[3] = length.toByte()
        }
        val info = TunnelFrame.decodeHandshake(header, tlvBody)
        assertEquals("10.20.30.40", info.virtualIp)
        assertEquals("1.1", info.dns)

        val packet = Ipv4Tcp.buildPacket(
            srcIp = "10.20.30.40",
            dstIp = "10.20.30.1",
            srcPort = 40000,
            dstPort = 443,
            seq = 1000,
            ack = 0,
            flags = 0x02,
        )
        val frame = TunnelFrame.encodeData(packet)
        val wire = byteArrayOf(1, 4, 0, (8 + packet.size).toByte(), 0, 0, 0, 0) + packet
        val decoder = TunnelFrame.Decoder()
        assertEquals(frame.size, wire.size + 4)
        val first = decoder.push(wire.copyOfRange(0, 5))
        assertTrue(first.isEmpty())
        val second = decoder.push(wire.copyOfRange(5, wire.size))
        assertEquals(1, second.size)
        assertContentEquals(packet, second.single())
        assertEquals(1L, decoder.completedFrames)
    }

    @Test
    fun routePolicy_matchesAndroidWhitelist() {
        assertTrue(CampusVpnRoutePolicy.needsTunnel("bulletin.nuist.edu.cn"))
        assertTrue(CampusVpnRoutePolicy.needsTunnel("elib.nuist.edu.cn:443"))
        assertTrue(CampusVpnRoutePolicy.needsTunnel("cxxf.nuist.edu.cn"))
        assertTrue(CampusVpnRoutePolicy.needsTunnel("cxcyjy.nuist.edu.cn"))
        assertFalse(CampusVpnRoutePolicy.needsTunnel("authserver.nuist.edu.cn"))
        assertFalse(CampusVpnRoutePolicy.needsTunnel("client.vpn.nuist.edu.cn"))
        assertFalse(CampusVpnRoutePolicy.needsTunnel("www.baidu.com"))
        assertTrue(CampusVpnRoutePolicy.isBootstrapHost("client.vpn.nuist.edu.cn:443"))
        assertEquals("bulletin.nuist.edu.cn", CampusVpnRoutePolicy.hostOfUrl("https://bulletin.nuist.edu.cn/a?b=1"))
    }

    @Test
    fun endpointParser_parsesHostIpAndTrailingPort() {
        val endpoints = parseVpnEndpoints("client.vpn.nuist.edu.cn:443||202.195.225.220:443||443")
        assertEquals("client.vpn.nuist.edu.cn" to 443, endpoints[0])
        assertEquals("202.195.225.220" to 443, endpoints[1])
        assertEquals("202.195.225.220" to 443, endpoints[2])
        assertTrue(parseVpnEndpoints("443").isEmpty())
    }

    @Test
    fun gateway_singleFlightAndExactInvalidate() = runBlocking {
        val tunnel = FakeVpnTunnel()
        val gateway = CampusVpnGateway(tunnel)
        val session = gateway.ensureReady()
        assertIs<CampusVpnGateway.State.Ready>(gateway.currentState())
        assertEquals(1, tunnel.establishCalls)

        gateway.invalidate(session.engineId + 1)
        assertIs<CampusVpnGateway.State.Ready>(gateway.currentState())

        gateway.invalidate(session.engineId)
        assertIs<CampusVpnGateway.State.Disconnected>(gateway.currentState())
        assertEquals(1, tunnel.released.size)
    }

    private class FakeVpnTunnel : VpnTunnel {
        var establishCalls = 0
        val released = mutableListOf<VpnSession>()
        override val isAvailable: Boolean = true
        override suspend fun establish(): VpnSession {
            establishCalls++
            return VpnSession(engineId = 7L, proxyPort = 12345)
        }
        override suspend fun release(session: VpnSession) {
            released += session
        }
    }
}
