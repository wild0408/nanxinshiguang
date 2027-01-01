package com.wild0408.nanxinshiguang.core.network

import com.wild0408.nanxinshiguang.core.vpn.VpnConnectionManager
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class CampusVpnGateway(
    private val tunnel: VpnTunnel = UnavailableVpnTunnel,
    backoffBaseMillis: Long = 2_000L,
    backoffMaxMillis: Long = 30_000L,
    timeoutMs: Long = 18_000L,
) {

    sealed interface State {
        data object Disconnected : State
        data class Connecting(val epoch: Long) : State
        /** 本地代理已可接收请求。目标连通性由真实业务首次 CONNECT 确认。 */
        data class Ready(val session: VpnSession, val reachedTarget: Boolean = false) : State
    }

    private val state = MutableStateFlow<State>(State.Disconnected)
    val stateFlow: StateFlow<State> = state.asStateFlow()
    val isAvailable: Boolean get() = tunnel.isAvailable
    fun currentState(): State = state.value

    private val manager = VpnConnectionManager(
        establish = tunnel::establish,
        release = tunnel::release,
        engineId = VpnSession::engineId,
        healthy = tunnel::isHealthy,
        stateChanged = { epoch, connecting, session ->
            state.value = when {
                session != null -> State.Ready(session)
                connecting -> State.Connecting(epoch)
                else -> State.Disconnected
            }
        },
        error = { IOException(it) },
        baseMs = backoffBaseMillis,
        maxMs = backoffMaxMillis,
        timeoutMs = timeoutMs,
    )

    suspend fun ensureReady(userInitiated: Boolean = false): VpnSession {
        if (!isAvailable) throw IOException("校园 VPN 隧道不可用")
        return manager.ensureReady(userInitiated)
    }

    internal fun targetConnected(engineId: Long) {
        state.update { current ->
            if (current is State.Ready && current.session.engineId == engineId && !current.reachedTarget) {
                current.copy(reachedTarget = true)
            } else current
        }
    }

    suspend fun invalidate(engineId: Long) = manager.invalidate(engineId)
    suspend fun reset() = manager.reset()
    suspend fun close() = manager.reset(permanent = true)
}
