package com.wild0408.nanxinshiguang.core.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 路由策略的**回归锁**。
 *
 * 这四个域对应已经真机验证过的三条业务链路，任何一个判定变化都会导致
 * 校外访问失败或校内白建隧道，因此固定为测试。
 */
class CampusRoutePolicyTest {

    @Test
    fun tunnelHostsCoverVerifiedBusinesses() {
        // 公告
        assertTrue(CampusRoutePolicy.needsTunnel("bulletin.nuist.edu.cn"))
        // 图书馆
        assertTrue(CampusRoutePolicy.needsTunnel("elib.nuist.edu.cn"))
        // 双创换票
        assertTrue(CampusRoutePolicy.needsTunnel("cxcyjy.nuist.edu.cn"))
        // 双创学分
        assertTrue(CampusRoutePolicy.needsTunnel("cxxf.nuist.edu.cn"))
    }

    @Test
    fun portAndCaseAreNormalized() {
        assertTrue(CampusRoutePolicy.needsTunnel("bulletin.nuist.edu.cn:443"))
        assertTrue(CampusRoutePolicy.needsTunnel("Bulletin.NUIST.edu.cn"))
    }

    @Test
    fun authserverNeverUsesTunnel() {
        // 认证域走隧道会与「建隧道需先登录」形成死锁
        assertFalse(CampusRoutePolicy.needsTunnel("authserver.nuist.edu.cn"))
        assertFalse(CampusRoutePolicy.needsTunnel("i.nuist.edu.cn"))
        assertFalse(CampusRoutePolicy.needsTunnel("jwxt.nuist.edu.cn"))
    }

    @Test
    fun controllerHostIsBootstrapOnly() {
        assertFalse(CampusRoutePolicy.needsTunnel("client.vpn.nuist.edu.cn"))
        assertTrue(CampusRoutePolicy.isBootstrapHost("client.vpn.nuist.edu.cn"))
        assertTrue(CampusRoutePolicy.isBootstrapHost("client.vpn.nuist.edu.cn:443"))
    }

    @Test
    fun externalHostsNeverUseTunnel() {
        assertFalse(CampusRoutePolicy.needsTunnel("www.baidu.com"))
        assertFalse(CampusRoutePolicy.needsTunnel("img.hwlsp.cn"))
        assertFalse(CampusRoutePolicy.needsTunnel("api.github.com"))
        assertFalse(CampusRoutePolicy.needsTunnel(""))
    }

    @Test
    fun campusHostDiagnosticsSeparateFromRouting() {
        // 是校内域，但不在隧道白名单
        assertTrue(CampusRoutePolicy.isCampusHost("authserver.nuist.edu.cn"))
        assertFalse(CampusRoutePolicy.needsTunnel("authserver.nuist.edu.cn"))
        // 非校内域
        assertFalse(CampusRoutePolicy.isCampusHost("www.baidu.com"))
        // 形似但不是子域
        assertFalse(CampusRoutePolicy.isCampusHost("notnuist.edu.cn"))
        assertFalse(CampusRoutePolicy.isCampusHost("nuist.edu.cn.evil.com"))
    }
}
