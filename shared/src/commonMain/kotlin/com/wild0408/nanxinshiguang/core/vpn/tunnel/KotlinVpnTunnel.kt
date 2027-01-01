package com.wild0408.nanxinshiguang.core.vpn.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import com.wild0408.nanxinshiguang.core.vpn.VpnAuthClient
import com.wild0408.nanxinshiguang.core.vpn.VpnBlockingLock
import com.wild0408.nanxinshiguang.core.vpn.VpnSession
import com.wild0408.nanxinshiguang.core.vpn.VpnTunnel
import com.wild0408.nanxinshiguang.core.vpn.withLock
import com.wild0408.nanxinshiguang.core.vpn.VpnRules
import com.wild0408.nanxinshiguang.core.vpn.VpnSocketException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile

/**
 * 基于纯 Kotlin 实现的跨平台校园 VPN 隧道。
 */
class KotlinVpnTunnel(
    private val obtainRules: suspend (Boolean) -> VpnRules,
    private val currentOwner: () -> String?,
) : VpnTunnel {
    constructor(authClient: VpnAuthClient) : this(authClient::obtain, authClient::currentOwner)

    @Volatile
    var onTargetConnected: ((Long) -> Unit)? = null

    private var closed = false
    private val stateLock = VpnBlockingLock()
    private val owners = mutableMapOf<Long, String>()
    private val proxies = mutableMapOf<Long, TunnelProxyServer>()
    private val muxes = mutableMapOf<Long, TunnelMultiplexer>()
    private val scope = CoroutineScope(SupervisorJob() + platformIoDispatcher)

    @Volatile
    var onTunnelDead: (suspend (engineId: Long) -> Unit)? = null

    override val isAvailable: Boolean = true

    override fun isHealthy(session: VpnSession): Boolean = stateLock.withLock {
        !closed && owners[session.engineId] == currentOwner() &&
            proxies[session.engineId]?.isRunning == true && muxes[session.engineId]?.isAlive == true
    }

    private suspend fun dial(rules: VpnRules): TunnelConnection {
        if (rules.requiresSpa) throw VpnSocketException("网关要求 SPA，请使用学校官方 VPN 客户端")
        val credential = rules.credentials
        return connectCandidates(rules.endpoints) { host, port ->
            // 为后续候选保留时间，单节点仍由网关的总超时负责。
            if (rules.endpoints.size == 1) {
                TunnelConnection.connect(host, port, credential.user, credential.token)
            } else {
                var opened: TunnelConnection? = null
                try {
                    withTimeoutOrNull(5_000L) {
                        TunnelConnection.connect(host, port, credential.user, credential.token).also { opened = it }
                    } ?: throw VpnSocketException("候选网关连接超时")
                } catch (t: Throwable) {
                    opened?.close()
                    throw t
                }
            }
        }
    }

    override suspend fun establish(): VpnSession {
        val rules = obtainRules(false)
        val owner = rules.owner ?: throw VpnSocketException("未绑定校园账号")
        val connection = try {
            dial(rules)
        } catch (e: TunnelFrame.FrameException) {
            // 握手拒绝时只刷新一次凭据，不轮询其他节点。
            val fresh = obtainRules(true)
            if (fresh.owner != owner) throw VpnSocketException("账号已切换")
            dial(fresh)
        }
        val engineId = nextEngineId()
        val mux = TunnelMultiplexer(connection)
        val proxy = TunnelProxyServer(mux = mux, expectedToken = "") { onTargetConnected?.invoke(engineId) }
        try {
            currentCoroutineContext().ensureActive()
            mux.onDead = { scope.launch { onTunnelDead?.invoke(engineId) } }
            mux.start()
            val port = proxy.start()
            currentCoroutineContext().ensureActive()
            stateLock.withLock {
                check(!closed && owner == currentOwner() && mux.isAlive && proxy.isRunning) { "隧道已关闭" }
                owners[engineId] = owner
                proxies[engineId] = proxy
                muxes[engineId] = mux
            }
            return VpnSession(engineId, port)
        } catch (t: Throwable) {
            runCatching { proxy.stop() }
            runCatching { mux.shutdown() }
            connection.close()
            throw t
        }
    }

    override suspend fun release(session: VpnSession) {
        val proxy = stateLock.withLock {
            owners.remove(session.engineId)
            proxies.remove(session.engineId)
        }
        val mux = stateLock.withLock { muxes.remove(session.engineId) }
        runCatching { proxy?.stop() }
        runCatching { mux?.shutdown() }
        AppLog.i(TAG, "tunnel released engine=${session.engineId}")
    }

    fun close() {
        val activeProxies = stateLock.withLock {
            closed = true
            owners.clear()
            proxies.values.toList().also { proxies.clear() }
        }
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

// 仅尝试控制器下发的节点。等待过久时通过 TunnelConnection 的取消钩子关闭迟到连接。
internal suspend fun <T : Any> connectCandidates(
    endpoints: List<Pair<String, Int>>,
    connect: suspend (String, Int) -> T,
): T {
    val candidates = endpoints.distinct().take(3)
    var failure: Throwable? = null
    for (address in candidates) {
        currentCoroutineContext().ensureActive()
        try {
            return connect(address.first, address.second)
        } catch (e: CancellationException) {
            throw e
        } catch (e: TunnelFrame.FrameException) {
            throw e
        } catch (e: VpnSocketException) {
            failure = e
        }
    }
    throw failure ?: VpnSocketException("控制器未返回可用网关")
}
