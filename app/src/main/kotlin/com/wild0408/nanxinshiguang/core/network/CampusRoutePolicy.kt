package com.wild0408.nanxinshiguang.core.network

/**
 * 「这个请求要不要走校园 VPN」的**唯一判定入口**。
 *
 * 之前这套判断散在三处（`CampusHosts` 的后缀匹配、`PortalSession` 的双创白名单、
 * 各客户端各自传参），新增一个校内服务时不知道该改哪里，也容易出现
 * 「同一个域在 A 处走隧道、在 B 处直连」的不一致。
 *
 * 现在统一收口到这里。判定只回答「域名是否需要隧道」，
 * **不涉及**校内/校外探测——那是 [CampusNetworkDetector] 的职责，两者正交。
 */
object CampusRoutePolicy {

    /** VPN 控制器：必须直连，否则无法建立隧道。 */
    const val VPN_CONTROLLER_HOST = "client.vpn.nuist.edu.cn"

    /**
     * 允许走隧道的校内主机白名单。
     *
     * 只收**确实需要校内网络**的业务域：
     * - `bulletin` 公告（详情页校外会被拦到认证页）
     * - `elib` 图书馆（OPAC 检索与借阅）
     * - `cxxf` 双创学分系统
     * - `cxcyjy` 双创换票平台
     *
     * 刻意**不**用 `*.nuist.edu.cn` 通配：`authserver` 等认证域若走隧道，
     * 会与「建立隧道需要先登录」形成死锁（已实测踩坑）。
     */
    private val TUNNEL_HOSTS = setOf(
        "bulletin.nuist.edu.cn",
        "elib.nuist.edu.cn",
        "cxxf.nuist.edu.cn",
        "cxcyjy.nuist.edu.cn",
    )

    /**
     * 判断该主机是否应当通过校园 VPN 访问。
     *
     * @param host 主机名，可带端口
     */
    fun needsTunnel(host: String): Boolean {
        val normalized = normalize(host)
        if (normalized.isEmpty()) return false
        if (isBootstrapHost(normalized)) return false
        return normalized in TUNNEL_HOSTS
    }

    /** 是否必须先直连才能完成 VPN 引导（控制器域）。 */
    fun isBootstrapHost(host: String): Boolean = normalize(host) == VPN_CONTROLLER_HOST

    /** 该主机是否属于校内（含认证域），仅用于诊断与日志，不决定路由。 */
    fun isCampusHost(host: String): Boolean {
        val normalized = normalize(host)
        return normalized == "nuist.edu.cn" || normalized.endsWith(".nuist.edu.cn")
    }

    private fun normalize(host: String): String =
        host.substringBefore(':').lowercase().trim()
}
