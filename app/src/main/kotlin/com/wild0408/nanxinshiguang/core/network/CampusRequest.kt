package com.wild0408.nanxinshiguang.core.network

import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
 *   不会透传手写 `Proxy-Authorization`（实测会抛 authenticate 失败）；
 * - **原生挂起**：路由判定、隧道建连与失效均通过 `suspend` 调用完成，避免阻塞协程线程。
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
    suspend fun openConnection(
        url: String,
        gateway: CampusVpnGateway,
        detector: CampusNetworkDetector? = null,
        timeoutMs: Int = 15_000,
    ): HttpURLConnection = withContext(Dispatchers.IO) {
        openConnectionInternal(url, gateway, detector, timeoutMs)
    }

    /**
     * 强制经校园 VPN 隧道打开连接（用于非白名单校园业务域如 `jwxt.nuist.edu.cn` 在校外直连超时后的自动降级兜底）。
     * 若网关不可用或建链失败则直接抛出异常，由调用方决定是否保留原始错误。
     */
    suspend fun openForcedTunnelConnection(
        url: String,
        gateway: CampusVpnGateway,
        timeoutMs: Int = 20_000,
    ): HttpURLConnection = withContext(Dispatchers.IO) {
        if (!gateway.isAvailable) {
            throw IOException("校园 VPN 隧道不可用")
        }
        val session = gateway.ensureReady(userInitiated = true)
        newConnection(url, session, timeoutMs)
    }

    /**
     * 在校园路由连接上执行一次请求，并在「命中死隧道」时失效旧引擎后自动重试 1 次。
     *
     * 适用场景：应用从后台唤醒瞬间底层隧道恰好已断，首次代理请求会抛出 [IOException]；
     * 若只依赖异步 `onDead` 回调，调用方仍会失败一次。这里挂起等待 `invalidate(engineId)`
     * 后再建新隧道重试，消除首刷必败问题。
     *
     * 注意：[block] 仅应在传输层异常（连接/读写失败）时抛出 [IOException]；
     * 业务 HTTP 状态码错误（如 404/500）建议通过返回值在外部处理，避免误杀健康隧道。
     */
    suspend fun <T> executeWithConnection(
        url: String,
        gateway: CampusVpnGateway,
        detector: CampusNetworkDetector? = null,
        timeoutMs: Int = 15_000,
        block: (HttpURLConnection) -> T,
    ): T = withContext(Dispatchers.IO) {
        val firstRoute = decideRoute(url, gateway, detector)
        val firstTimeout = if (firstRoute is Route.DirectFallback) {
            minOf(timeoutMs, FALLBACK_DIRECT_TIMEOUT_MS)
        } else {
            timeoutMs
        }
        val firstConn = newConnection(url, (firstRoute as? Route.Tunnel)?.session, firstTimeout)
        try {
            return@withContext block(firstConn)
        } catch (e: IOException) {
            if (firstRoute !is Route.Tunnel) throw e
            AppLog.w(
                TAG,
                "tunnel request failed (${e::class.simpleName}: ${e.message}), invalidating engine=${firstRoute.session.engineId} and retrying once",
            )
            // 先失效旧引擎，避免与异步 onDead 回调竞态导致重试仍拿到同一条死隧道。
            try {
                gateway.invalidate(firstRoute.session.engineId)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                // 失效旧引擎异常不阻断后续重建与重试
            }
            val retryRoute = decideRoute(url, gateway, detector)
            val retryTimeout = if (retryRoute is Route.DirectFallback) {
                minOf(timeoutMs, FALLBACK_DIRECT_TIMEOUT_MS)
            } else {
                timeoutMs
            }
            val retryConn = newConnection(url, (retryRoute as? Route.Tunnel)?.session, retryTimeout)
            return@withContext try {
                block(retryConn)
            } finally {
                retryConn.disconnect()
            }
        } finally {
            firstConn.disconnect()
        }
    }

    private suspend fun openConnectionInternal(
        url: String,
        gateway: CampusVpnGateway,
        detector: CampusNetworkDetector?,
        timeoutMs: Int,
    ): HttpURLConnection {
        val route = decideRoute(url, gateway, detector)
        return when (route) {
            is Route.Direct -> newConnection(url, null, timeoutMs)
            is Route.DirectFallback -> newConnection(url, null, minOf(timeoutMs, FALLBACK_DIRECT_TIMEOUT_MS))
            // 直接交给调用方发起。若隧道已死，代理侧会在建 TCP 失败时立即
            // `markDead()`，网关随之失效该引擎，下次请求自动重建——
            // 不需要在这里做「预探测」（实测连本地代理成功但隧道已死，预探测无效）。
            is Route.Tunnel -> newConnection(url, route.session, timeoutMs)
        }
    }

    private sealed interface Route {
        data object Direct : Route
        /** 校外且 VPN 建连失败时的快速降级直连（缩短超时，避免内网黑洞长时间阻塞全局锁）。 */
        data object DirectFallback : Route
        data class Tunnel(val session: VpnSession) : Route
    }

    private suspend fun decideRoute(
        url: String,
        gateway: CampusVpnGateway,
        detector: CampusNetworkDetector?,
    ): Route {
        val host = runCatching { URL(url).host }.getOrNull().orEmpty()
        // 路由判定统一由 CampusRoutePolicy 决定：非白名单域直连，控制器域强制直连。
        if (!CampusRoutePolicy.needsTunnel(host)) return Route.Direct
        if (!gateway.isAvailable) return Route.Direct

        val onCampus = if (detector != null) {
            try {
                detector.detect() == CampusNetworkState.OnCampus
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                false
            }
        } else {
            false
        }
        if (onCampus) return Route.Direct

        return try {
            val session = gateway.ensureReady()
            Route.Tunnel(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AppLog.w(TAG, "vpn not ready, fallback direct: ${e::class.simpleName}: ${e.message}")
            Route.DirectFallback
        }
    }

    private const val FALLBACK_DIRECT_TIMEOUT_MS = 4_000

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
