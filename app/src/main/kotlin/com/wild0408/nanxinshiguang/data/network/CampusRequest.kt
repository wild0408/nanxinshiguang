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

    /** 隧道可达性探测的超时：远小于正常请求超时，避免白等。 */
    private const val PROBE_TIMEOUT_MS = 3_000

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
            // 直接交给调用方发起。若隧道已死，代理侧会在建 TCP 失败时立即
            // `markDead()`，网关随之失效该引擎，下次请求自动重建——
            // 不需要在这里做「预探测」（实测连本地代理成功但隧道已死，预探测无效）。
            is Route.Tunnel -> newConnection(url, route.session, timeoutMs)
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
        // 路由判定统一由 CampusRoutePolicy 决定：非白名单域直连，控制器域强制直连。
        if (!CampusRoutePolicy.needsTunnel(host)) return Route.Direct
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
