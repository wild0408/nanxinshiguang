package com.wild0408.nanxinshiguang.core.network

/**
 * Android 侧校园 VPN 路由策略类型别名：统一指向 `:shared` 的 [com.wild0408.nanxinshiguang.core.vpn.CampusVpnRoutePolicy]，
 * 确保四端使用同一份校内隧道域名白名单与判定逻辑。
 */
typealias CampusRoutePolicy = com.wild0408.nanxinshiguang.core.vpn.CampusVpnRoutePolicy
