package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** 控制器认证不能递归等待正在创建的隧道。 */
object VpnBootstrap : AbstractCoroutineContextElement(Key) {
    object Key : CoroutineContext.Key<VpnBootstrap>
}

/** 门户登录已持锁时只能复用已有隧道，不能等待依赖同一登录锁的后台任务。 */
object PortalLoginHeld : AbstractCoroutineContextElement(Key) {
    object Key : CoroutineContext.Key<PortalLoginHeld>
}

/** 一个网络/账号代次只允许一个建联任务；等待者取消不影响其他请求。 */
class VpnConnectionManager<S : Any>(
    private val establish: suspend () -> S,
    private val release: suspend (S) -> Unit,
    private val engineId: (S) -> Long,
    private val healthy: (S) -> Boolean,
    private val stateChanged: (epoch: Long, connecting: Boolean, session: S?) -> Unit,
    private val error: (String) -> Exception,
    private val baseMs: Long,
    private val maxMs: Long,
    private val timeoutMs: Long,
) {
    private class Attempt<S> {
        val result = CompletableDeferred<S>()
        lateinit var worker: Job
        lateinit var timer: Job
    }

    private val scope = CoroutineScope(SupervisorJob() + platformIoDispatcher)
    private val mutex = Mutex()
    private var attempt: Attempt<S>? = null
    private var session: S? = null
    private var epoch = 0L
    private var failures = 0
    private var retryAt = TimeSource.Monotonic.markNow()
    private var closed = false

    suspend fun ensureReady(userInitiated: Boolean): S {
        val pending = mutex.withLock {
            if (closed) throw error("校园 VPN 已关闭")
            session?.let { current ->
                if (healthy(current)) return current
                session = null
                stateChanged(epoch, false, null)
                scope.launch { dispose(current) }
            }
            val ctx = currentCoroutineContext()
            if (ctx[VpnBootstrap.Key] != null || ctx[PortalLoginHeld.Key] != null) {
                throw error("认证期间不可递归建联")
            }
            attempt ?: run {
                if (!userInitiated && !retryAt.hasPassedNow()) throw error("校园 VPN 正在退避重连，请稍后再试")
                val next = Attempt<S>()
                attempt = next
                stateChanged(++epoch, true, null)
                next.worker = scope.launch(VpnBootstrap, start = CoroutineStart.LAZY) { connect(next) }
                // 独立计时，阻塞式平台 I/O 即使延迟响应取消也不能拖住等待者。
                next.timer = scope.launch {
                    delay(timeoutMs)
                    if (fail(next, error("校园 VPN 建链超时，请检查网络后重试"))) next.worker.cancel()
                }
                next.worker.start()
                next
            }
        }
        val value = pending.result.await()
        return mutex.withLock {
            if (session !== value || !healthy(value)) throw error("校园 VPN 会话已失效")
            value
        }
    }

    private suspend fun connect(next: Attempt<S>) {
        var owned: S? = null
        try {
            val value = establish()
            owned = value
            currentCoroutineContext().ensureActive()
            mutex.withLock {
                if (attempt !== next) return
                if (!healthy(value)) throw error("校园 VPN 隧道启动失败")
                attempt = null
                session = value
                owned = null
                failures = 0
                retryAt = TimeSource.Monotonic.markNow()
                stateChanged(epoch, false, value)
                next.result.complete(value)
            }
        } catch (t: Throwable) {
            withContext(NonCancellable) { fail(next, t) }
        } finally {
            next.timer.cancel()
            owned?.let { dispose(it) }
        }
    }

    private suspend fun fail(next: Attempt<S>, reason: Throwable): Boolean = mutex.withLock {
        if (attempt !== next) return@withLock false
        attempt = null
        failures = (failures + 1).coerceAtMost(5)
        val backoff = (baseMs shl (failures - 1)).coerceAtMost(maxMs)
        retryAt = TimeSource.Monotonic.markNow() + backoff.milliseconds
        stateChanged(epoch, false, null)
        next.result.completeExceptionally(reason)
        true
    }

    suspend fun invalidate(id: Long) {
        val old = mutex.withLock {
            val current = session ?: return
            if (engineId(current) != id) return
            session = null
            stateChanged(epoch, false, null)
            current
        }
        dispose(old)
    }

    suspend fun reset(permanent: Boolean = false) {
        val (old, pending) = mutex.withLock {
            if (permanent) closed = true
            val snapshot = session to attempt
            session = null
            attempt = null
            failures = 0
            retryAt = TimeSource.Monotonic.markNow()
            stateChanged(++epoch, false, null)
            snapshot
        }
        pending?.let {
            it.result.completeExceptionally(error("校园 VPN 连接已重置"))
            it.timer.cancel()
            it.worker.cancel()
        }
        old?.let { dispose(it) }
        if (permanent) scope.cancel()
    }

    private suspend fun dispose(value: S) = withContext(NonCancellable) { runCatching { release(value) } }
}
