package com.wild0408.nanxinshiguang.core.network.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.network.VpnAuthClient
import com.wild0408.nanxinshiguang.core.network.VpnSession
import com.wild0408.nanxinshiguang.core.network.VpnTunnel
import com.wild0408.nanxinshiguang.core.vpn.tunnel.TunnelConnection
import com.wild0408.nanxinshiguang.core.vpn.tunnel.TunnelFrame
import com.wild0408.nanxinshiguang.core.vpn.tunnel.TunnelMultiplexer
import com.wild0408.nanxinshiguang.core.vpn.tunnel.TunnelProxyServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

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

    /**
     * 隧道被判死时的回调，由网关注册。
     *
     * 网关据此把状态从 Ready 切回 Disconnected，下次请求就会重建隧道，
     * 而不是一直复用一条已经失效的连接。
     */
    var onTunnelDead: (suspend (engineId: Long) -> Unit)? = null

    private val callbackScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val isAvailable: Boolean = true

    override suspend fun establish(): VpnSession {
        val rules = authClient.obtain()
        val credential = rules.credentials

        AppLog.i(TAG, "establishing tunnel to ${credential.host}:${credential.port}")
        // 整条隧道只握手一次，之后所有 CONNECT 复用同一隧道（多路复用）。
        // 若命中短期缓存的 token 恰好过期被网关拒绝，强制刷新一次 rules 后重试握手。
        val connection = try {
            TunnelConnection.connect(
                host = credential.host,
                port = credential.port,
                user = credential.user,
                token = credential.token,
            )
        } catch (e: TunnelFrame.FrameException) {
            AppLog.w(TAG, "tunnel handshake rejected (${e.message}), refreshing rules and retrying once")
            val fresh = authClient.obtain(forceRefresh = true).credentials
            TunnelConnection.connect(
                host = fresh.host,
                port = fresh.port,
                user = fresh.user,
                token = fresh.token,
            )
        }
        val virtualIp = connection.info.virtualIp

        val engineId = System.nanoTime()
        val mux = TunnelMultiplexer(connection)
        // 隧道被判定死亡时通知网关，后续请求会重建隧道而不是一直复用死连接。
        mux.onDead = {
            callbackScope.launch {
                onTunnelDead?.invoke(engineId)
            }
        }
        mux.start()

        val proxy = TunnelProxyServer(
            mux = mux,
            // 不启用代理认证：HttpURLConnection 不透传手写的 Proxy-Authorization，
            // 强制校验会直接抛 "Failed to authenticate with proxy"。代理仅绑定 127.0.0.1，
            // 且受 Android 应用沙箱隔离，风险可控。
            expectedToken = "",
        )
        val port = proxy.start()
        proxies[engineId] = proxy
        muxes[engineId] = mux
        AppLog.i(TAG, "tunnel ready engine=$engineId proxyPort=$port virtualIp=$virtualIp")

        // proxyToken 留空：代理不校验认证头。
        return VpnSession(
            engineId = engineId,
            proxyPort = port,
            proxyToken = "",
        )
    }

    override suspend fun release(session: VpnSession) {
        proxies.remove(session.engineId)?.stop()
        muxes.remove(session.engineId)?.shutdown()
        AppLog.i(TAG, "tunnel released engine=${session.engineId}")
    }

    private val proxies = java.util.concurrent.ConcurrentHashMap<Long, TunnelProxyServer>()
    private val muxes = java.util.concurrent.ConcurrentHashMap<Long, TunnelMultiplexer>()

    private companion object {
        const val TAG = "KotlinVpnTunnel"
    }
}
