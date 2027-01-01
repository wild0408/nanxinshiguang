package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException

/**
 * 校园 VPN 路由决策端口：由 [CampusVpnEngine] 实现，便于在无真实隧道的环境测试路由重试逻辑。
 */
interface CampusVpnRouteProvider {
    suspend fun resolveRoute(url: String): CampusVpnRoute?

    /** 非白名单校园业务域直连失败时的强制隧道兜底路由（默认返回 null）。 */
    suspend fun resolveFallbackTunnelRoute(url: String): CampusVpnRoute? = null

    /** 隧道请求失败后：作废旧引擎、重新探测网络并返回新路由（可能为 null 表示应直连）。 */
    suspend fun recoverRoute(url: String, failedEngineId: Long): CampusVpnRoute?

    /** 探测缓存失效（例如直连疑似因缓存「校内」而失败时）。 */
    fun invalidateNetworkCache()
}

/**
 * 路由感知的 Ktor HTTP 客户端执行器：
 * - 白名单域名且当前校外时经本地回环代理走校园 VPN；
 * - 其他域名直连；
 * - 隧道请求发生传输异常时精确失效旧引擎、关闭旧代理客户端，重建隧道后最多重试 2 次；
 * - 白名单域名直连失败时（例如网络刚切换但探测缓存仍为「校内」），刷新探测并改走隧道重试一次。
 */
class CampusVpnHttpRoute(
    private val engineProvider: () -> CampusVpnRouteProvider?,
    private val tunnelClientFactory: (proxyPort: Int) -> HttpClient,
) {
    private val clientLock = VpnBlockingLock()
    private val tunneledClients = mutableMapOf<Int, HttpClient>()
    private val tempTunnelHosts = mutableMapOf<String, Long>()

    suspend fun prepareLoginRoute(url: String) {
        val host = CampusVpnRoutePolicy.hostOfUrl(url)
        if (CampusVpnRoutePolicy.needsTunnel(host) || isTempTunnelHost(host)) {
            engineProvider()?.resolveFallbackTunnelRoute(url)
        }
    }

    suspend fun <T> execute(
        url: String,
        directClient: HttpClient,
        block: suspend (HttpClient) -> T,
    ): T {
        if (kotlin.coroutines.coroutineContext[VpnBootstrap.Key] != null) return block(directClient)
        val engine = engineProvider() ?: return block(directClient)
        val host = CampusVpnRoutePolicy.hostOfUrl(url)
        val needsTunnel = CampusVpnRoutePolicy.needsTunnel(host)
        val supportsFallback = CampusVpnRoutePolicy.supportsTunnelFallback(host)
        val tempTunneled = supportsFallback && isTempTunnelHost(host)
        var route = try {
            if (tempTunneled) engine.resolveFallbackTunnelRoute(url) else engine.resolveRoute(url)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }

        if (route == null) {
            if (!needsTunnel && !supportsFallback) return block(directClient)
            // 白名单域名（可能缓存误判校内）或普通校园业务域（如 jwxt.nuist.edu.cn 校外直连不通）：
            // 先直连一次，失败后改走隧道重试。
            val directError = try {
                return block(directClient)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                AppLog.w(TAG, "direct request failed for $host (${e::class.simpleName}: ${e.message}), trying VPN tunnel")
                e
            }
            engine.invalidateNetworkCache()
            route = try {
                engine.resolveFallbackTunnelRoute(url)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            if (route == null) throw directError
            if (supportsFallback) rememberTempTunnelHost(host)
        }

        var currentRoute: CampusVpnRoute? = route
        var retries = 0
        var lastError: Throwable? = null
        while (currentRoute != null) {
            val active = currentRoute
            try {
                return block(tunneledClient(active.proxyPort))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                lastError = e
                AppLog.w(
                    TAG,
                    "tunnel request failed (${e::class.simpleName}: ${e.message}) " +
                        "engine=${active.engineId}, retry=$retries/$MAX_TUNNEL_RETRIES",
                )
                if (retries >= MAX_TUNNEL_RETRIES) break
                retries++
                currentRoute = try {
                    engine.recoverRoute(url, active.engineId).also { recovered ->
                        if (recovered?.engineId != active.engineId) evictTunneledClient(active.proxyPort)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Throwable) {
                    null
                }
            }
        }
        throw lastError ?: IllegalStateException("校园 VPN 隧道不可用")
    }

    /** 若探测缓存错误地判定为校内，主动失效缓存后重新路由。 */
    fun invalidateNetworkCache() {
        engineProvider()?.invalidateNetworkCache()
    }

    private fun tunneledClient(proxyPort: Int): HttpClient = clientLock.withLock {
        tunneledClients.getOrPut(proxyPort) { tunnelClientFactory(proxyPort) }
    }

    private fun evictTunneledClient(proxyPort: Int) {
        val removed = clientLock.withLock { tunneledClients.remove(proxyPort) }
        runCatching { removed?.close() }
    }

    private fun rememberTempTunnelHost(host: String) {
        if (host.isBlank()) return
        clientLock.withLock {
            tempTunnelHosts[host] = currentTimeMillis() + TEMP_TUNNEL_HOST_TTL_MS
        }
    }

    private fun isTempTunnelHost(host: String): Boolean = clientLock.withLock {
        val expiresAt = tempTunnelHosts[host] ?: return@withLock false
        if (currentTimeMillis() > expiresAt) {
            tempTunnelHosts.remove(host)
            false
        } else {
            true
        }
    }

    private companion object {
        const val TAG = "CampusVpnHttpRoute"
        const val MAX_TUNNEL_RETRIES = 2
        const val TEMP_TUNNEL_HOST_TTL_MS = 10 * 60 * 1000L
    }
}
