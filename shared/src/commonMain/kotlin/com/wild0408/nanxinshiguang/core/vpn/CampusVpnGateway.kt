package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlin.math.min
import kotlin.concurrent.Volatile

/**
 * 共享端校园 VPN 隧道状态机（单飞建立、指数退避、精确失效）。
 */
class CampusVpnGateway(
    private val tunnel: VpnTunnel = UnavailableVpnTunnel,
    private val backoffBaseMillis: Long = 2_000L,
    private val backoffMaxMillis: Long = 30_000L,
) {
    sealed interface State {
        data object Disconnected : State
        data class Connecting(val epoch: Long) : State
        data class Ready(val session: VpnSession) : State
    }

    private val mutex = Mutex()
    private val _stateFlow = MutableStateFlow<State>(State.Disconnected)
    val stateFlow: StateFlow<State> = _stateFlow.asStateFlow()

    @Volatile
    private var state: State = State.Disconnected
        set(value) {
            field = value
            _stateFlow.value = value
        }

    @Volatile
    private var consecutiveFailures: Int = 0

    @Volatile
    private var blockedUntilMillis: Long = 0L

    val isAvailable: Boolean get() = tunnel.isAvailable

    fun currentState(): State = state

    suspend fun ensureReady(userInitiated: Boolean = true): VpnSession {
        if (!tunnel.isAvailable) {
            throw VpnSocketException("当前构建尚未接入校园 VPN 隧道内核")
        }
        return mutex.withLock {
            when (val current = state) {
                is State.Ready -> return@withLock current.session
                is State.Connecting -> Unit
                State.Disconnected -> Unit
            }
            if (!userInitiated) {
                val wait = blockedUntilMillis - currentTimeMillis()
                if (wait > 0) throw VpnSocketException("校园 VPN 正在退避重连，请稍后再试")
            }
            state = State.Connecting(currentTimeMillis())
            try {
                val session = withTimeout(ESTABLISH_TIMEOUT_MS) {
                    tunnel.establish()
                }
                state = State.Ready(session)
                consecutiveFailures = 0
                blockedUntilMillis = 0L
                session
            } catch (e: CancellationException) {
                state = State.Disconnected
                if (e is kotlinx.coroutines.TimeoutCancellationException) {
                    recordFailure()
                    throw VpnSocketException("校园 VPN 建链超时，请检查网络后重试", e)
                }
                throw e
            } catch (e: Throwable) {
                state = State.Disconnected
                recordFailure()
                throw e
            }
        }
    }

    suspend fun invalidate(engineId: Long) {
        mutex.withLock {
            val current = state
            if (current !is State.Ready || current.session.engineId != engineId) return@withLock
            state = State.Disconnected
            runCatching { tunnel.release(current.session) }
        }
    }

    suspend fun reset() {
        mutex.withLock {
            val current = state
            state = State.Disconnected
            consecutiveFailures = 0
            blockedUntilMillis = 0L
            if (current is State.Ready) runCatching { tunnel.release(current.session) }
        }
    }

    private fun recordFailure() {
        consecutiveFailures = min(consecutiveFailures + 1, MAX_FAILURE_SHIFT)
        val delay = backoffBaseMillis shl (consecutiveFailures - 1)
        blockedUntilMillis = currentTimeMillis() + min(delay, backoffMaxMillis)
    }

    private companion object {
        const val MAX_FAILURE_SHIFT = 5
        const val ESTABLISH_TIMEOUT_MS = 18_000L
    }
}
