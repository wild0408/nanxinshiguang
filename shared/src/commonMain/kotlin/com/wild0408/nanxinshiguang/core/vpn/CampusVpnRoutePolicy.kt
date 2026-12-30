package com.wild0408.nanxinshiguang.core.vpn

/**
 * 共享端「这个请求要不要走校园 VPN」的唯一判定入口（与 Android 端 `CampusRoutePolicy` 对齐）。
 */
object CampusVpnRoutePolicy {
    const val VPN_CONTROLLER_HOST = "client.vpn.nuist.edu.cn"

    private val TUNNEL_HOSTS = setOf(
        "bulletin.nuist.edu.cn",
        "elib.nuist.edu.cn",
        "cxxf.nuist.edu.cn",
        "cxcyjy.nuist.edu.cn",
    )

    fun needsTunnel(host: String): Boolean {
        val normalized = normalize(host)
        if (normalized.isEmpty()) return false
        if (isBootstrapHost(normalized)) return false
        return normalized in TUNNEL_HOSTS
    }

    fun isBootstrapHost(host: String): Boolean = normalize(host) == VPN_CONTROLLER_HOST

    /** 是否属于支持「直连超时后自动切校园 VPN 隧道兜底」的校园业务域（排除 authserver 与 VPN 引导域）。 */
    fun supportsTunnelFallback(host: String): Boolean {
        val normalized = normalize(host)
        if (normalized.isEmpty()) return false
        if (needsTunnel(normalized)) return false
        if (isBootstrapHost(normalized)) return false
        if (normalized == "authserver.nuist.edu.cn") return false
        return isCampusHost(normalized)
    }

    fun isCampusHost(host: String): Boolean {
        val normalized = normalize(host)
        return normalized == "nuist.edu.cn" || normalized.endsWith(".nuist.edu.cn")
    }

    fun hostOfUrl(url: String): String {
        val afterScheme = url.substringAfter("://", "")
        if (afterScheme.isEmpty()) return ""
        return afterScheme.substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .lowercase()
    }

    private fun normalize(host: String): String =
        host.substringBefore(':').lowercase().trim()
}
