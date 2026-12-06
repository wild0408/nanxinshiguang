package com.wild0408.nanxinshiguang.core.network

import org.koin.core.annotation.Single

/**
 * Koin 托管的校园 VPN 运行时桥接容器。
 *
 * 用于在不引入全局服务定位器的前提下，
 * 打破 `PortalSession -> CampusVpnGateway -> VpnAuthClient -> PortalSession` 的构造期环路：
 * - `PortalSession` 仅依赖本桥接器与 [CampusNetworkDetector]；
 * - `CampusVpnGateway` 在 Koin 启动装配完成后通过 [attachGateway] 注册自身。
 */
@Single
class CampusVpnRuntimeBridge {

    @Volatile
    var gateway: CampusVpnGateway? = null
        private set

    fun attachGateway(gateway: CampusVpnGateway) {
        this.gateway = gateway
    }
}
