package com.wild0408.nanxinshiguang.data.network.tunnel

import android.util.Log
import com.wild0408.nanxinshiguang.data.network.VpnAuthClient
import com.wild0408.nanxinshiguang.data.network.VpnSession
import com.wild0408.nanxinshiguang.data.network.VpnTunnel

/**
 * 基于纯 Kotlin 实现的校园 VPN 隧道。
 *
 * 一次 [establish] 会：
 * 1. 通过 [VpnAuthClient] 换取控制器凭据；
 * 2. 用「凭据 + 隧道网关」建立一条已认证的 [TunnelConnection]；
 * 3. 在本地起 [TunnelProxyServer]，对外暴露 HTTP CONNECT 代理。
 *
 * 后续业务只需把 HTTP 代理指向 `127.0.0.1:<proxyPort>`。
 * 多条业务连接各自建隧道，因此这里只负责「凭据 + 代理」的生命周期。
 */
class KotlinVpnTunnel(
    private val authClient: VpnAuthClient,
) : VpnTunnel {

    override val isAvailable: Boolean = true

    override suspend fun establish(): VpnSession {
        val rules = authClient.obtain()
        val credential = rules.credentials

        Log.i(TAG, "establishing tunnel to ${credential.host}:${credential.port}")
        // 先用一次握手验证网关可用，避免代理起来后才发现凭据失效。
        val probe = TunnelConnection.connect(
            host = credential.host,
            port = credential.port,
            user = credential.user,
            token = credential.token,
        )
        val virtualIp = probe.info.virtualIp
        probe.close()

        val engineId = System.nanoTime()
        val proxy = TunnelProxyServer(
            tunnelFactory = {
                TunnelConnection.connectBlocking(
                    host = credential.host,
                    port = credential.port,
                    user = credential.user,
                    token = credential.token,
                )
            },
            expectedToken = credential.token,
        )
        val port = proxy.start()
        proxies[engineId] = proxy
        Log.i(TAG, "tunnel ready engine=$engineId proxyPort=$port virtualIp=$virtualIp")

        // proxyToken 用控制器 token，供本地代理校验 Proxy-Authorization。
        return VpnSession(
            engineId = engineId,
            proxyPort = port,
            proxyToken = credential.token,
        )
    }

    override suspend fun release(session: VpnSession) {
        proxies.remove(session.engineId)?.stop()
        Log.i(TAG, "tunnel released engine=${session.engineId}")
    }

    private val proxies = java.util.concurrent.ConcurrentHashMap<Long, TunnelProxyServer>()

    private companion object {
        const val TAG = "KotlinVpnTunnel"
    }
}
