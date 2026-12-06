package com.wild0408.nanxinshiguang.core.network

/**
 * 解析 VPN 控制器下发的网关地址串。
 *
 * 实测格式为 `host:port||ip:port||port`：前段是域名，中段是 IP，
 * 尾段是纯端口号，表示沿用上一段的 host。非法段直接忽略。
 *
 * 抽成顶层函数是为了可单元测试——这是整条凭据链路里最容易出错的解析。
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
