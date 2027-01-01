package com.wild0408.nanxinshiguang.core.vpn.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import com.wild0408.nanxinshiguang.core.vpn.VpnAuthClient
import com.wild0408.nanxinshiguang.core.vpn.VpnBlockingLock
import com.wild0408.nanxinshiguang.core.vpn.VpnSession
import com.wild0408.nanxinshiguang.core.vpn.VpnTunnel
import com.wild0408.nanxinshiguang.core.vpn.withLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile

/**
 * 基于纯 Kotlin 实现的跨平台校园 VPN 隧道。
 */
class KotlinVpnTunnel(
    private val authClient: VpnAuthClient,
) : VpnTunnel {
    private val stateLock = VpnBlockingLock()
    private val proxies = mutableMapOf<Long, TunnelProxyServer>()
    private val muxes = mutableMapOf<Long, TunnelMultiplexer>()
    private val scope = CoroutineScope(SupervisorJob() + platformIoDispatcher)

    @Volatile
    var onTunnelDead: (suspend (engineId: Long) -> Unit)? = null

    override val isAvailable: Boolean = true

    override suspend fun establish(): VpnSession {
        val rules = authClient.obtain()
        val credential = rules.credentials
        AppLog.i(TAG, "establishing tunnel to ${credential.host}:${credential.port}")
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
        val engineId = nextEngineId()
        val mux = TunnelMultiplexer(connection)
        mux.onDead = {
            scope.launch { onTunnelDead?.invoke(engineId) }
        }
        mux.start()
        val proxy = TunnelProxyServer(
            mux = mux,
            expectedToken = "",
        )
        val port = proxy.start()
        stateLock.withLock {
            proxies[engineId] = proxy
            muxes[engineId] = mux
        }
        AppLog.i(TAG, "tunnel ready engine=$engineId proxyPort=$port virtualIp=${connection.info.virtualIp}")
        return VpnSession(engineId = engineId, proxyPort = port, proxyToken = "")
    }

    override suspend fun release(session: VpnSession) {
        val proxy = stateLock.withLock { proxies.remove(session.engineId) }
        val mux = stateLock.withLock { muxes.remove(session.engineId) }
        runCatching { proxy?.stop() }
        runCatching { mux?.shutdown() }
        AppLog.i(TAG, "tunnel released engine=${session.engineId}")
    }

    fun close() {
        val activeProxies = stateLock.withLock { proxies.values.toList().also { proxies.clear() } }
        val activeMuxes = stateLock.withLock { muxes.values.toList().also { muxes.clear() } }
        activeProxies.forEach { runCatching { it.stop() } }
        activeMuxes.forEach { runCatching { it.shutdown() } }
        scope.cancel()
    }

    private var engineCounter: Long = 0L

    private fun nextEngineId(): Long {
        stateLock.withLock {
            engineCounter += 1
            var id = currentTimeMillis() * 1000 + (engineCounter % 1000)
            if (id <= 0L) id = engineCounter
            return id
        }
    }

    private companion object {
        const val TAG = "KotlinVpnTunnel"
    }
}
