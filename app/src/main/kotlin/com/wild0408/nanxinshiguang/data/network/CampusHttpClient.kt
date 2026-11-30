package com.wild0408.nanxinshiguang.data.network

import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.util.Base64

/**
 * 一次校园请求的路由决策结果。
 */
sealed interface CampusRoute {
    /** 直连，不经过任何代理。 */
    data object Direct : CampusRoute

    /** 经过本地回环 HTTP 代理（校园 VPN 隧道）。 */
    data class Tunnel(val session: VpnSession) : CampusRoute
}

/**
 * 校园网络统一出口。
 *
 * 设计目标：
 * 1. **单点选路**：由这里统一决定直连还是走隧道，业务侧不再各自开连接；
 * 2. **零回归**：隧道未接入时（[CampusVpnGateway.isAvailable] 为 false）行为与改造前一致；
 * 3. **可覆盖**：[forceVpn] 允许个别请求强制走隧道。
 *
 * 目前只覆盖 `HttpURLConnection` 形态（项目内 8 处调用点都是这一形态）。
 * ktor 侧后续可复用同一套选路结果，通过 `engine { proxy = ... }` 接入。
 */
class CampusHttpClient(
    private val gateway: CampusVpnGateway,
    private val detector: CampusNetworkDetector = UnknownCampusNetworkDetector,
) {

    /**
     * 决定本次请求的路由。
     *
     * @param forceVpn 强制走隧道；隧道不可用时抛异常而不是静默降级，
     *                 避免用户以为已经加密而实际直连。
     */
    suspend fun resolveRoute(forceVpn: Boolean = false): CampusRoute {
        if (forceVpn) {
            if (!gateway.isAvailable) {
                throw IOException("当前构建尚未接入校园 VPN，无法强制走隧道")
            }
            return CampusRoute.Tunnel(gateway.ensureReady())
        }
        if (!gateway.isAvailable) return CampusRoute.Direct
        // 已确认在校内时直连即可，省掉建隧道的时间与耗电。
        if (detector.detect() == CampusNetworkState.OnCampus) return CampusRoute.Direct
        return CampusRoute.Tunnel(gateway.ensureReady())
    }

    /**
     * 打开一个已按路由配置好的连接。
     *
     * 调用方负责 `disconnect()`；本方法只做选路与代理装配，不读取响应。
     *
     * @param onProxyAuth 隧道模式下用于给 `Proxy-Authorization` 提供凭据，
     *                    默认使用 `Basic vpn:<token>`（与本地代理约定一致）
     */
    suspend fun openConnection(
        url: String,
        method: String = "GET",
        forceVpn: Boolean = false,
    ): HttpURLConnection {
        val route = resolveRoute(forceVpn)
        val conn = when (route) {
            CampusRoute.Direct -> URL(url).openConnection() as HttpURLConnection
            is CampusRoute.Tunnel -> {
                val proxy = Proxy(
                    Proxy.Type.HTTP,
                    InetSocketAddress("127.0.0.1", route.session.proxyPort),
                )
                val credential = Base64.getEncoder()
                    .encodeToString("vpn:${route.session.proxyToken}".toByteArray())
                (URL(url).openConnection(proxy) as HttpURLConnection).apply {
                    setRequestProperty("Proxy-Authorization", "Basic $credential")
                }
            }
        }
        return conn.apply {
            requestMethod = method
            instanceFollowRedirects = false
        }
    }

    /**
     * 读取响应正文，并在隧道连接异常时精确作废对应引擎。
     *
     * 之所以在这里兜底：隧道失效通常表现为 `IOException`，
     * 若不作废，后续请求会一直复用已经死掉的引擎。
     */
    suspend fun readBody(conn: HttpURLConnection, tunnelSession: VpnSession?): String {
        return try {
            val status = conn.responseCode
            val stream: InputStream? = if (status >= 400) conn.errorStream else conn.inputStream
            stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } catch (e: IOException) {
            if (tunnelSession != null) {
                runCatching { gateway.invalidate(tunnelSession.engineId) }
            }
            throw e
        }
    }
}
