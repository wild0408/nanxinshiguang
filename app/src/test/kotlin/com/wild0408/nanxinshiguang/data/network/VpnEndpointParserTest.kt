package com.wild0408.nanxinshiguang.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnEndpointParserTest {

    @Test
    fun parsesRealControllerResponse() {
        // 2026-12-01 真机实测返回的原始值
        val raw = "client.vpn.nuist.edu.cn:443||202.195.225.220:443||443"
        val endpoints = parseVpnEndpoints(raw)

        assertEquals(3, endpoints.size)
        assertEquals("client.vpn.nuist.edu.cn" to 443, endpoints[0])
        assertEquals("202.195.225.220" to 443, endpoints[1])
        // 尾段只有端口时沿用上一段 host，因此是 IP + 443
        assertEquals("202.195.225.220" to 443, endpoints[2])
    }

    @Test
    fun parsesSingleHost() {
        assertEquals(
            listOf("gw.nuist.edu.cn" to 8443),
            parseVpnEndpoints("gw.nuist.edu.cn:8443"),
        )
    }

    @Test
    fun ignoresInvalidSegments() {
        val raw = "||  ||gw.nuist.edu.cn:443||bad||host:0||:443||999"
        // 无效段（空、bad、端口 0、缺 host）全部丢弃；
        // 尾段 999 是合法端口，按设计沿用上一段 host 追加。
        assertEquals(
            listOf("gw.nuist.edu.cn" to 443, "gw.nuist.edu.cn" to 999),
            parseVpnEndpoints(raw),
        )
    }

    @Test
    fun returnsEmptyForBlank() {
        assertTrue(parseVpnEndpoints("").isEmpty())
        assertTrue(parseVpnEndpoints("   ").isEmpty())
    }

    @Test
    fun leadingPortWithoutHostIsIgnored() {
        // 首段就是纯端口，没有可沿用的 host，应被丢弃
        assertTrue(parseVpnEndpoints("443").isEmpty())
    }
}

class CampusHostsTest {

    @Test
    fun recognizesCampusSubdomains() {
        assertTrue(CampusHosts.requiresCampusNetwork("jwxt.nuist.edu.cn"))
        assertTrue(CampusHosts.requiresCampusNetwork("elib.nuist.edu.cn"))
        assertTrue(CampusHosts.requiresCampusNetwork("Labor.nuist.edu.cn"))
        assertTrue(CampusHosts.requiresCampusNetwork("client.vpn.nuist.edu.cn:443"))
        assertTrue(CampusHosts.requiresCampusNetwork("nuist.edu.cn"))
    }

    @Test
    fun rejectsExternalHosts() {
        assertFalse(CampusHosts.requiresCampusNetwork("img.hwlsp.cn"))
        assertFalse(CampusHosts.requiresCampusNetwork("api.github.com"))
        // 形似但不是子域，必须排除
        assertFalse(CampusHosts.requiresCampusNetwork("notnuist.edu.cn"))
        assertFalse(CampusHosts.requiresCampusNetwork("nuist.edu.cn.evil.com"))
        assertFalse(CampusHosts.requiresCampusNetwork(""))
    }

    @Test
    fun identifiesVpnBootstrapHost() {
        assertTrue(CampusHosts.isVpnBootstrapHost("client.vpn.nuist.edu.cn"))
        assertTrue(CampusHosts.isVpnBootstrapHost("client.vpn.nuist.edu.cn:443"))
        assertFalse(CampusHosts.isVpnBootstrapHost("jwxt.nuist.edu.cn"))
    }
}
