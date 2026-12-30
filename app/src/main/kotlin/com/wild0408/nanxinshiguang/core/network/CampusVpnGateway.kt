package com.wild0408.nanxinshiguang.core.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.io.IOException
import kotlin.math.min

/**
 * 隧道状态机。语义对齐参考实现，但为独立编写：
 *
 * - **单飞**：并发的 `ensureReady()` 共享同一次启动，不会重复建隧道；
 * - **指数退避**：连续失败后按 2s → 4s → … → 上限 30s 退避，避免流量与耗电打满；
 * - **精确失效**：`invalidate(engineId)` 只作废指定隧道的请求，迟到的失败不会掐断新隧道；
 * - **用户优先**：退避期内用户主动请求（`userInitiated = true`）仍可立即重试。
 *
 * 第 1 期隧道实现为空（[UnavailableVpnTunnel]），因此这里始终停在
 * [State.Disconnected]，所有调用方在 [isAvailable] 为 false 时会直接走直连。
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

    /** 供 UI 订阅的实时隧道状态流（Disconnected / Connecting / Ready）。 */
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

    /** 当前构建是否具备隧道能力；为 false 时调用方应直接直连。 */
    val isAvailable: Boolean get() = tunnel.isAvailable

    /** 供 UI 观察的当前状态快照。 */
    fun currentState(): State = state

    /**
     * 确保隧道就绪。
     *
     * @param userInitiated 用户主动触发时为 true，可无视后台退避窗口
     * @return 可用的隧道会话
     */
    suspend fun ensureReady(userInitiated: Boolean = true): VpnSession {
        if (!tunnel.isAvailable) {
            throw IOException("当前构建尚未接入校园 VPN 隧道内核")
        }
        return mutex.withLock {
            when (val current = state) {
                is State.Ready -> return@withLock current.session
                is State.Connecting -> {
                    // 单飞：已有启动在进行时不应重复建隧道。
                    // 这里的实现选择「等锁」而非共享 Future，因此走到这里说明上一次
                    // 启动已结束（成功或失败），重新判断一次状态即可。
                }
                State.Disconnected -> Unit
            }
            if (!userInitiated) {
                val wait = blockedUntilMillis - System.currentTimeMillis()
                if (wait > 0) throw IOException("校园 VPN 正在退避重连，请稍后再试")
            }
            state = State.Connecting(System.nanoTime())
            try {
                val session = withTimeout(ESTABLISH_TIMEOUT_MS) {
                    tunnel.establish()
                }
                state = State.Ready(session)
                consecutiveFailures = 0
                blockedUntilMillis = 0L
                session
            } catch (e: TimeoutCancellationException) {
                state = State.Disconnected
                recordFailure()
                throw IOException("校园 VPN 建链超时，请检查网络后重试", e)
            } catch (e: CancellationException) {
                state = State.Disconnected
                throw e
            } catch (e: Throwable) {
                state = State.Disconnected
                recordFailure()
                throw e
            }
        }
    }

    /** 仅作废指定隧道的会话；`engineId` 不匹配时视为迟到事件，直接忽略。 */
    suspend fun invalidate(engineId: Long) {
        mutex.withLock {
            val current = state
            if (current !is State.Ready || current.session.engineId != engineId) return@withLock
            state = State.Disconnected
            runCatching { tunnel.release(current.session) }
        }
    }

    /** 彻底重置（解绑账号、切换网络不可恢复时调用）。 */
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
        blockedUntilMillis = System.currentTimeMillis() + min(delay, backoffMaxMillis)
    }

    private companion object {
        /** 2^5 = 32 倍，配合 2s 基数正好触及 30s 上限。 */
        const val MAX_FAILURE_SHIFT = 5
        /** 单次建链总超时上限，避免华为/弱网环境永久卡死在 Connecting 状态。 */
        const val ESTABLISH_TIMEOUT_MS = 18_000L
    }
}
