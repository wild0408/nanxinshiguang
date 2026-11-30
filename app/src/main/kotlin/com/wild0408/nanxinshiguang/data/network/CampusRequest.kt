package com.wild0408.nanxinshiguang.data.network

import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

/**
 * 校园请求的便捷入口：为 `HttpURLConnection` 型客户端提供「按需走隧道」的连接。
 *
 * 只服务明确需要校内网络的模块（当前为信息公告与图书馆），
 * 其余请求保持直连，避免无谓地建隧道。
 *
 * 设计要点：
 * - **零回归**：隧道不可用时与改造前完全一致（纯直连）；
 * - **失败降级**：建隧道失败时记录日志并回退直连，由目标返回真实错误，
 *   而不是让整页功能直接不可用；
 * - **不做代理认证**：代理只绑定回环地址，且 `HttpURLConnection`
 *   不会透传手写 `Proxy-Authorization`（实测会抛 authenticate 失败）。
 */
object CampusRequest {

    private const val TAG = "CampusRequest"

    /**
     * 打开一个可能走隧道的连接。
     *
     * @param url 目标地址
     * @param gateway 隧道网关，用于判断是否具备隧道能力
     * @param detector 校园网探测器；已在校内时直连
     */
    fun openConnection(
        url: String,
        gateway: CampusVpnGateway,
        detector: CampusNetworkDetector? = null,
        timeoutMs: Int = 15_000,
    ): HttpURLConnection = openConnectionInternal(url, gateway, detector, timeoutMs)

    private fun openConnectionInternal(
        url: String,
        gateway: CampusVpnGateway,
        detector: CampusNetworkDetector?,
        timeoutMs: Int,
    ): HttpURLConnection {
        val route = decideRoute(url, gateway, detector)
        return when (route) {
            is Route.Direct -> newConnection(url, null, timeoutMs)
            is Route.Tunnel -> try {
                newConnection(url, route.session, timeoutMs)
            } catch (e: IOException) {
                Log.w(TAG, "tunnel connect failed, fallback direct: ${e.message}")
                newConnection(url, null, timeoutMs)
            }
        }
    }

    private sealed interface Route {
        data object Direct : Route
        data class Tunnel(val session: VpnSession) : Route
    }

    private fun decideRoute(
        url: String,
        gateway: CampusVpnGateway,
        detector: CampusNetworkDetector?,
    ): Route {
        val host = runCatching { URL(url).host }.getOrNull().orEmpty()
        // 非校内域名直接直连，不触碰隧道状态机
        if (!CampusHosts.requiresCampusNetwork(host)) return Route.Direct
        // 控制器域必须直连（它是建立隧道的引导出口）
        if (CampusHosts.isVpnBootstrapHost(host)) return Route.Direct
        if (!gateway.isAvailable) return Route.Direct

        // 探测器是 suspend，这里在 IO 线程上同步等待结果
        val onCampus = detector != null && runCatching {
            kotlinx.coroutines.runBlocking { detector.detect() }
        }.getOrNull() == CampusNetworkState.OnCampus
        if (onCampus) return Route.Direct

        return try {
            val session = kotlinx.coroutines.runBlocking { gateway.ensureReady() }
            Route.Tunnel(session)
        } catch (e: Throwable) {
            Log.w(TAG, "vpn not ready, fallback direct: ${e::class.simpleName}: ${e.message}")
            Route.Direct
        }
    }

    private fun newConnection(
        url: String,
        session: VpnSession?,
        timeoutMs: Int,
    ): HttpURLConnection {
        val conn = if (session == null) {
            URL(url).openConnection() as HttpURLConnection
        } else {
            val proxy = Proxy(
                Proxy.Type.HTTP,
                InetSocketAddress("127.0.0.1", session.proxyPort),
            )
            URL(url).openConnection(proxy) as HttpURLConnection
        }
        return conn.apply {
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            instanceFollowRedirects = false
        }
    }
}
