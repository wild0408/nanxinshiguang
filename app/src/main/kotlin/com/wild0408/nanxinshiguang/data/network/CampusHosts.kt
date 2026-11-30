package com.wild0408.nanxinshiguang.data.network

/**
 * 校内域名判定。
 *
 * 用途：当请求命中这些域名时，才需要考虑校园 VPN；其余请求（公告 CDN、
 * 日签接口、WebDAV、GitHub 更新检查等）必须保持直连，避免无谓地建隧道。
 *
 * 判定依据是「域名后缀」而不是硬编码完整列表，这样新增 `*.nuist.edu.cn`
 * 子域时无需改代码；同时保留少量非该根域的校内地址。
 */
object CampusHosts {

    /** 校园根域：其下所有子域都视为校内。 */
    private const val CAMPUS_ROOT_SUFFIX = ".nuist.edu.cn"

    /** 根域本身也视为校内（极少数接口直接用根域）。 */
    private const val CAMPUS_ROOT = "nuist.edu.cn"

    /** VPN 控制器：必须直连，绝不能走隧道（否则无法建立隧道）。 */
    const val VPN_CONTROLLER_HOST = "client.vpn.nuist.edu.cn"

    /**
     * 是否属于需要「校内网络」才能访问的主机。
     *
     * @param host 已小写化的主机名，可带端口
     */
    fun requiresCampusNetwork(host: String): Boolean {
        val normalized = host.substringBefore(':').lowercase().trim()
        if (normalized.isEmpty()) return false
        return normalized == CAMPUS_ROOT || normalized.endsWith(CAMPUS_ROOT_SUFFIX)
    }

    /** 是否必须先直连才能完成 VPN 引导（控制器域）。 */
    fun isVpnBootstrapHost(host: String): Boolean {
        val normalized = host.substringBefore(':').lowercase().trim()
        return normalized == VPN_CONTROLLER_HOST
    }
}
