package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.common.AppLog
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException

/**
 * 路由感知的 Ktor HTTP 客户端执行器：
 * - 白名单域名且当前校外时经本地回环代理走校园 VPN；
 * - 其他域名直连；
 * - 隧道请求发生传输异常时精确失效旧引擎并自动重试一次。
 */
class CampusVpnHttpRoute(
    private val engineProvider: () -> CampusVpnEngine?,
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
        val route = engine.resolveRoute(url) ?: return block(directClient)
        val client = tunneledClient(route.proxyPort)
        return try {
            block(client)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AppLog.w(TAG, "tunnel request failed (${e::class.simpleName}: ${e.message}), retrying once")
            runCatching { engine.invalidate(route.engineId) }
            val retryRoute = try {
                engine.resolveRoute(url)
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Throwable) {
                null
            }
            val retryClient = if (retryRoute != null) tunneledClient(retryRoute.proxyPort) else directClient
            block(retryClient)
        }
    }

    private fun tunneledClient(proxyPort: Int): HttpClient = clientLock.withLock {
        tunneledClients.getOrPut(proxyPort) { tunnelClientFactory(proxyPort) }
    }

    private companion object {
        const val TAG = "CampusVpnHttpRoute"
    }
}
