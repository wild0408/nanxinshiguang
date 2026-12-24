package com.wild0408.nanxinshiguang.core.vpn

/**
 * 解析 VPN 控制器下发的网关地址串（`host:port||ip:port||port`）。
 */
internal fun parseVpnEndpoints(raw: String): List<Pair<String, Int>> {
    val result = mutableListOf<Pair<String, Int>>()
    for (part in raw.split("||")) {
        val value = part.trim()
        if (value.isEmpty()) continue
        val singlePort = value.toIntOrNull()
        if (singlePort != null) {
            val last = result.lastOrNull() ?: continue
            if (singlePort in 1..65535) result.add(last.first to singlePort)
            continue
        }
        val segments = value.split(':')
        if (segments.size != 2) continue
        val host = segments[0].trim()
        val port = segments[1].trim().toIntOrNull() ?: continue
        if (host.isEmpty() || port !in 1..65535) continue
        result.add(host to port)
    }
    return result
}
