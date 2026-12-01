package com.wild0408.nanxinshiguang.data.network

/**
 * 校内域名辅助判定。
 *
 * **路由决策请使用 [CampusRoutePolicy]**；本对象只保留「是不是校内域」这类
 * 诊断性判断，避免与真正的隧道白名单混淆。
 */
object CampusHosts {

    /** VPN 控制器：必须直连，绝不能走隧道（否则无法建立隧道）。 */
    const val VPN_CONTROLLER_HOST = CampusRoutePolicy.VPN_CONTROLLER_HOST

    /**
     * 该主机是否属于校内域（`nuist.edu.cn` 及其子域）。
     *
     * 注意：**校内域不等于必须走隧道**。是否需要隧道由
     * [CampusRoutePolicy.needsTunnel] 按白名单决定。
     */
    fun isCampusHost(host: String): Boolean = CampusRoutePolicy.isCampusHost(host)

    /** 是否必须先直连才能完成 VPN 引导（控制器域）。 */
    fun isVpnBootstrapHost(host: String): Boolean = CampusRoutePolicy.isBootstrapHost(host)
}
