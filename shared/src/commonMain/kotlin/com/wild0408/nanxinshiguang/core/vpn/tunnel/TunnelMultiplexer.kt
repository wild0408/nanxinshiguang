package com.wild0408.nanxinshiguang.core.vpn.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.vpn.VpnBlockingLock
import com.wild0408.nanxinshiguang.core.vpn.VpnSocketException
import com.wild0408.nanxinshiguang.core.vpn.sleepVpn
import com.wild0408.nanxinshiguang.core.vpn.spawnVpnThread
import com.wild0408.nanxinshiguang.core.vpn.withLock
import kotlin.concurrent.Volatile
import kotlin.random.Random

/**
 * 一条隧道上多路复用多条 TCP 连接。
 */
class TunnelMultiplexer(val tunnel: TunnelConnection) {
    private val stateLock = VpnBlockingLock()
    private val connections = mutableMapOf<Int, TunnelTcpConnection>()

    @Volatile
    private var closed = false

    val isAlive: Boolean get() = !closed

    private var deadNotified = false
    private var started = false

    var onDead: (() -> Unit)? = null

    @Volatile
    var dispatchedPackets: Long = 0
        private set

    @Volatile
    var receivedFrames: Long = 0
        private set

    fun start() {
        val shouldStart = stateLock.withLock {
            if (started) false else {
                started = true
                true
            }
        }
        if (!shouldStart) return
        startHeartbeat()
        spawnVpnThread("vpn-mux-reader") {
            val decoder = TunnelFrame.Decoder()
            var stopReason = "reader eof"
            try {
                while (!closed) {
                    val packets = tunnel.readPackets(decoder) ?: break
                    receivedFrames = decoder.completedFrames
                    if (packets.isEmpty()) continue
                    for (packet in packets) {
                        val tcp = Ipv4Tcp.parse(packet) ?: continue
                        val connection = stateLock.withLock { connections[tcp.dstPort] }
                        connection?.onPacket(tcp)
                        dispatchedPackets++
                    }
                }
            } catch (e: Throwable) {
                stopReason = "reader error: ${e::class.simpleName}: ${e.message}"
                if (!closed) AppLog.w(TAG, "reader stopped: ${e::class.simpleName}: ${e.message}")
            } finally {
                failTunnel(stopReason)
            }
        }
    }

    fun markDead() {
        failTunnel("marked dead by caller")
    }

    private fun failTunnel(reason: String) {
        var shouldNotify = false
        var snapshot: List<TunnelTcpConnection> = emptyList()
        stateLock.withLock {
            if (deadNotified) return
            deadNotified = true
            val wasClosed = closed
            closed = true
            snapshot = connections.values.toList()
            shouldNotify = !wasClosed
        }
        snapshot.forEach { it.onTransportClosed() }
        if (shouldNotify) {
            AppLog.w(TAG, "tunnel dead ($reason)")
            runCatching { onDead?.invoke() }
        }
        runCatching { tunnel.close() }
    }

    fun register(connection: TunnelTcpConnection) {
        stateLock.withLock { connections[connection.localPort] = connection }
    }

    private fun startHeartbeat() {
        spawnVpnThread("vpn-mux-heartbeat") {
            var counter = 0
            var idleTicks = 0
            var lastFrames = receivedFrames
            while (!closed) {
                sleepVpn(HEARTBEAT_INTERVAL_MS)
                if (closed) break
                counter++
                val hbResult = runCatching { tunnel.sendHeartbeat(counter) }
                if (hbResult.isFailure) {
                    val err = hbResult.exceptionOrNull()
                    failTunnel("heartbeat failed: ${err?.message}")
                    break
                }
                if (receivedFrames != lastFrames) {
                    lastFrames = receivedFrames
                    idleTicks = 0
                } else {
                    idleTicks++
                    if (idleTicks >= DEAD_AFTER_IDLE_TICKS) {
                        failTunnel("idle too long")
                        break
                    }
                }
            }
        }
    }

    fun unregister(connection: TunnelTcpConnection) {
        stateLock.withLock {
            if (connections[connection.localPort] === connection) connections.remove(connection.localPort)
        }
    }

    fun allocatePort(): Int {
        stateLock.withLock {
            repeat(MAX_PORT_TRIES) {
                val candidate = Random.nextInt(PORT_RANGE.first, PORT_RANGE.last + 1)
                if (!connections.containsKey(candidate)) return candidate
            }
            throw IllegalStateException("无法分配隧道本地端口")
        }
    }

    fun send(packet: ByteArray) {
        if (closed) throw VpnSocketException("隧道已关闭")
        try {
            tunnel.sendPacket(packet)
        } catch (t: Throwable) {
            spawnVpnThread("vpn-write-failure") { failTunnel("transport write failed") }
            throw t
        }
    }

    val activeConnections: Int get() = stateLock.withLock { connections.size }

    fun shutdown() {
        var snapshot: List<TunnelTcpConnection> = emptyList()
        stateLock.withLock {
            closed = true
            deadNotified = true
            snapshot = connections.values.toList()
            connections.clear()
        }
        snapshot.forEach { it.close() }
        runCatching { tunnel.close() }
    }

    private companion object {
        const val TAG = "TunnelMux"
        val PORT_RANGE = 40000..60000
        const val MAX_PORT_TRIES = 64
        const val HEARTBEAT_INTERVAL_MS = 10_000L
        const val DEAD_AFTER_IDLE_TICKS = 3
    }
}
