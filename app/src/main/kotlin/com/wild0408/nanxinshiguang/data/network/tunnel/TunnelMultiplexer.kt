package com.wild0408.nanxinshiguang.data.network.tunnel

import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 一条隧道上多路复用多条 TCP 连接。
 *
 * 为什么需要：早期实现「每条 CONNECT 各建一条隧道」，每次约 200ms 握手。
 * 公告页一次加载会产生多个并发请求（页面、图片、附件），开销叠加非常明显。
 *
 * 职责：
 * - 持有唯一一条 [TunnelConnection] 与**唯一读取线程**，避免多个连接抢读同一字节流；
 * - 按「本地端口」分发入站包到对应连接；
 * - 统一写出，序列化并发写。
 *
 * 分工边界：TCP 状态机仍在 [TunnelTcpConnection]，这里只管帧的收发与路由。
 */
internal class TunnelMultiplexer(val tunnel: TunnelConnection) {

    private val connections = ConcurrentHashMap<Int, TunnelTcpConnection>()

    @Volatile
    private var closed = false

    private val deadNotified = AtomicBoolean(false)

    private var readerThread: Thread? = null
    private var heartbeatThread: Thread? = null

    /** 隧道被判定死亡时回调，供网关精确失效该引擎。 */
    var onDead: (() -> Unit)? = null

    /** 已分发的入站包数量，便于排查。 */
    @Volatile
    var dispatchedPackets: Long = 0
        private set

    fun start() {
        if (readerThread != null) return
        startHeartbeat()
        readerThread = Thread({
            val decoder = TunnelFrame.Decoder()
            var stopReason = "reader eof"
            try {
                while (!closed) {
                    val packets = tunnel.readPackets(decoder) ?: break
                    if (packets.isEmpty()) continue
                    for (packet in packets) {
                        val tcp = Ipv4Tcp.parse(packet) ?: continue
                        // 入站包的目的端口就是本端连接的源端口
                        connections[tcp.dstPort]?.onPacket(tcp)
                        dispatchedPackets++
                    }
                }
            } catch (e: Throwable) {
                stopReason = "reader error: ${e::class.simpleName}: ${e.message}"
                if (!closed) Log.w(TAG, "reader stopped: ${e::class.simpleName}: ${e.message}")
            } finally {
                // 隧道断开（例如系统休眠中断 TLS Socket）：必须立刻通知网关失效，
                // 否则网关会继续复用这条僵尸隧道，导致下次请求直接撞 Broken pipe。
                failTunnel(stopReason)
            }
        }, "vpn-mux-reader").apply {
            isDaemon = true
            start()
        }
    }

    /**
     * 主动判定隧道死亡。
     *
     * 由代理在「隧道内 TCP 建连失败」时调用——这种情况几乎必然是底层连接已被
     * 网关断开，继续复用只会让后续请求逐个等到超时。
     */
    fun markDead() {
        failTunnel("marked dead by caller")
    }

    /** 统一收敛隧道死亡状态（幂等），确保只通知网关一次。 */
    private fun failTunnel(reason: String) {
        if (!deadNotified.compareAndSet(false, true)) return
        val wasClosed = closed
        closed = true
        connections.values.forEach { it.onTransportClosed() }
        if (!wasClosed) {
            Log.w(TAG, "tunnel dead ($reason)")
            runCatching { onDead?.invoke() }
        }
        runCatching { tunnel.close() }
    }

    fun register(connection: TunnelTcpConnection) {
        connections[connection.localPort] = connection
    }

    /**
     * 隧道保活。
     *
     * 网关在空闲一段时间后会静默丢弃隧道，而阻塞的 `read()` 察觉不到这件事，
     * 表现为「一开始正常，过一会儿所有请求都超时」。因此必须周期性发心跳，
     * 并在长时间收不到任何入站数据时主动判定隧道死亡。
     */
    private fun startHeartbeat() {
        heartbeatThread = Thread({
            var counter = 0
            var idleTicks = 0
            var lastDispatched = dispatchedPackets
            while (!closed) {
                try {
                    Thread.sleep(HEARTBEAT_INTERVAL_MS)
                } catch (e: InterruptedException) {
                    break
                }
                if (closed) break
                counter++
                val hbResult = runCatching { tunnel.sendHeartbeat(counter) }
                if (hbResult.isFailure) {
                    val err = hbResult.exceptionOrNull()
                    failTunnel("heartbeat failed: ${err?.javaClass?.simpleName}: ${err?.message}")
                    break
                }

                // 有新鲜入站数据说明链路健康；连续多次完全无数据则认为已死
                if (dispatchedPackets != lastDispatched) {
                    lastDispatched = dispatchedPackets
                    idleTicks = 0
                } else {
                    idleTicks++
                    if (idleTicks >= DEAD_AFTER_IDLE_TICKS) {
                        failTunnel("idle too long")
                        break
                    }
                }
            }
        }, "vpn-mux-heartbeat").apply {
            isDaemon = true
            start()
        }
    }

    fun unregister(connection: TunnelTcpConnection) {
        connections.remove(connection.localPort, connection)
    }

    /** 分配一个未被占用的本地端口。 */
    fun allocatePort(): Int {
        repeat(MAX_PORT_TRIES) {
            val candidate = PORT_RANGE.random()
            if (!connections.containsKey(candidate)) return candidate
        }
        throw IllegalStateException("无法分配隧道本地端口")
    }

    /** 统一写出；TunnelConnection 内部已按 output 加锁，这里无需再同步。 */
    fun send(packet: ByteArray) {
        if (closed) throw java.io.IOException("隧道已关闭")
        tunnel.sendPacket(packet)
    }

    /** 当前活跃连接数，用于上限判断。 */
    val activeConnections: Int get() = connections.size

    fun shutdown() {
        closed = true
        deadNotified.set(true)
        runCatching { readerThread?.interrupt() }
        runCatching { heartbeatThread?.interrupt() }
        connections.values.forEach { it.close() }
        connections.clear()
        runCatching { tunnel.close() }
    }

    private companion object {
        const val TAG = "TunnelMux"
        val PORT_RANGE = 40000..60000
        const val MAX_PORT_TRIES = 64

        /** 心跳间隔：网关空闲超时通常几十秒，10 秒足够稳妥。 */
        const val HEARTBEAT_INTERVAL_MS = 10_000L

        /**
         * 连续多少个心跳周期完全没有入站数据就判定隧道死亡。
         *
         * 取 2（约 20 秒）：原来的 4 个周期（40 秒）太长，
         * 期间所有请求都会卡在死隧道上等到超时。
         */
        const val DEAD_AFTER_IDLE_TICKS = 2
    }
}
