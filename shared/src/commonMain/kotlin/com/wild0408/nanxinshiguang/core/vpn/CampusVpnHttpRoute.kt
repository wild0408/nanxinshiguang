package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.common.AppLog
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException

/**
 * 校园 VPN 路由决策端口：由 [CampusVpnEngine] 实现，便于在无真实隧道的环境测试路由重试逻辑。
 */
interface CampusVpnRouteProvider {
    suspend fun resolveRoute(url: String): CampusVpnRoute?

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

    suspend fun <T> execute(
        url: String,
        directClient: HttpClient,
        block: suspend (HttpClient) -> T,
    ): T {
        val engine = engineProvider() ?: return block(directClient)
        val needsTunnel = CampusVpnRoutePolicy.needsTunnel(CampusVpnRoutePolicy.hostOfUrl(url))
        var route = try {
            engine.resolveRoute(url)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }

        if (route == null) {
            if (!needsTunnel) return block(directClient)
            // 可能探测缓存仍为「校内」：先直连一次，失败后刷新探测并改走隧道。
            val directError = try {
                return block(directClient)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                AppLog.w(TAG, "direct request failed for tunnel host (${e::class.simpleName}: ${e.message}), refreshing probe")
                e
            }
            engine.invalidateNetworkCache()
            route = try {
                engine.resolveRoute(url)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            }
            if (route == null) throw directError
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
                evictTunneledClient(active.proxyPort)
                if (retries >= MAX_TUNNEL_RETRIES) break
                retries++
                currentRoute = try {
                    engine.recoverRoute(url, active.engineId)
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

    private companion object {
        const val TAG = "CampusVpnHttpRoute"
        const val MAX_TUNNEL_RETRIES = 2
    }
}
