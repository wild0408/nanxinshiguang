package com.wild0408.nanxinshiguang.core.vpn.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.vpn.VpnBlockingLock
import com.wild0408.nanxinshiguang.core.vpn.VpnSocketException
import com.wild0408.nanxinshiguang.core.vpn.resolveVpnIpv4
import com.wild0408.nanxinshiguang.core.vpn.sleepVpn
import com.wild0408.nanxinshiguang.core.vpn.spawnVpnThread
import com.wild0408.nanxinshiguang.core.vpn.withLock
import kotlin.concurrent.Volatile
import kotlin.random.Random

/**
 * 单条隧道内 TCP 连接的最小实现：序号/确认、有限超时重传、乱序缓冲、FIN/RST 处理。
 */
internal class TunnelTcpConnection(
    private val mux: TunnelMultiplexer,
    private val dstHost: String,
    private val dstPort: Int,
    private val connectTimeoutMs: Int = 10_000,
) {
    private val localIp: String get() = mux.tunnel.info.virtualIp
    val localPort: Int = mux.allocatePort()

    private val lock = VpnBlockingLock()
    private var inbound = ByteArray(0)
    private var dstIp: String = ""

    @Volatile
    private var state = State.CLOSED
    private var sendSeq: Long = 0
    private var sendUna: Long = 0
    private var recvNext: Long = 0
    private var peerWindow: Int = 65535

    private val outOfOrder = mutableMapOf<Long, ByteArray>()
    private val unacked = mutableMapOf<Long, UnackedSegment>()

    @Volatile
    private var peerClosed = false

    @Volatile
    private var reset = false

    private var retransmitStarted = false

    private enum class State { CLOSED, SYN_SENT, ESTABLISHED, FIN_WAIT, CLOSED_WAIT, CLOSING }

    fun connect() {
        dstIp = resolveVpnIpv4(dstHost)
            ?: throw VpnSocketException("隧道内无法解析 $dstHost")
        sendSeq = Random.nextLong(0, 0x7FFFFFFFL)
        sendUna = sendSeq
        state = State.SYN_SENT
        mux.register(this)

        try {
            sendSegment(flags = FLAG_SYN, payload = ByteArray(0))
        } catch (t: Throwable) {
            mux.unregister(this)
            closeSilently()
            throw t
        }
        AppLog.i(TAG, "SYN -> $dstIp:$dstPort localPort=$localPort seq=$sendSeq")

        val deadline = currentTimeMillis() + connectTimeoutMs
        var nextSynAt = currentTimeMillis() + SYN_RETRY_MS
        var synRetries = 0
        while (currentTimeMillis() < deadline) {
            var established = false
            var wasReset = false
            lock.withLock {
                established = state == State.ESTABLISHED
                wasReset = reset
            }
            if (established) {
                AppLog.i(TAG, "connected to $dstIp:$dstPort")
                startRetransmit()
                return
            }
            if (wasReset) throw VpnSocketException("连接被重置：$dstHost:$dstPort")
            if (currentTimeMillis() >= nextSynAt && synRetries < MAX_SYN_RETRIES) {
                synRetries++
                AppLog.w(TAG, "SYN retry $synRetries -> $dstIp:$dstPort")
                runCatching {
                    lock.withLock { sendSegmentLocked(flags = FLAG_SYN, payload = ByteArray(0)) }
                }
                nextSynAt = currentTimeMillis() + SYN_RETRY_MS
            }
            sleepVpn(50)
        }
        mux.unregister(this)
        closeSilently()
        throw VpnSocketException("连接超时：$dstHost:$dstPort")
    }

    fun write(data: ByteArray, offset: Int = 0, length: Int = data.size) {
        if (length <= 0) return
        val chunk = data.copyOfRange(offset, offset + length)
        lock.withLock {
            var sent = 0
            while (sent < chunk.size) {
                val size = minOf(MAX_SEGMENT_PAYLOAD, chunk.size - sent)
                val payload = chunk.copyOfRange(sent, sent + size)
                sendSegmentLocked(flags = FLAG_PSH or FLAG_ACK, payload = payload)
                sent += size
            }
        }
    }

    fun read(buffer: ByteArray, offset: Int = 0, length: Int = buffer.size): Int {
        if (length <= 0) return 0
        while (true) {
            var done = false
            var result = -1
            lock.withLock {
                if (inbound.isNotEmpty()) {
                    val read = minOf(length, inbound.size)
                    inbound.copyInto(buffer, offset, 0, read)
                    inbound = if (read < inbound.size) inbound.copyOfRange(read, inbound.size) else ByteArray(0)
                    result = read
                    done = true
                } else if (peerClosed || reset) {
                    result = -1
                    done = true
                }
            }
            if (done) return result
            sleepVpn(READ_WAIT_MS)
        }
    }

    fun close() {
        lock.withLock {
            if (state == State.ESTABLISHED) {
                runCatching {
                    sendSegmentLocked(flags = FLAG_FIN or FLAG_ACK, payload = ByteArray(0))
                }
                state = State.FIN_WAIT
            }
        }
        mux.unregister(this)
        closeSilently()
    }

    private fun sendSegment(flags: Int, payload: ByteArray) {
        lock.withLock { sendSegmentLocked(flags, payload) }
    }

    private fun sendSegmentLocked(flags: Int, payload: ByteArray) {
        val packet = Ipv4Tcp.buildPacket(
            srcIp = localIp,
            dstIp = dstIp,
            srcPort = localPort,
            dstPort = dstPort,
            seq = sendSeq,
            ack = if (flags and FLAG_ACK != 0) recvNext else 0,
            flags = flags,
            payload = payload,
            window = RECEIVE_WINDOW,
        )
        mux.send(packet)
        if (payload.isNotEmpty() || flags and FLAG_SYN != 0) {
            unacked[sendSeq] = UnackedSegment(payload, currentTimeMillis(), flags)
        }
        sendSeq += payload.size + if (flags and (FLAG_SYN or FLAG_FIN) != 0) 1 else 0
    }

    fun onPacket(tcp: Ipv4Tcp.ParsedTcp) {
        if (tcp.srcPort != dstPort || tcp.dstPort != localPort) return
        if (tcp.isRst) {
            reset = true
            return
        }
        lock.withLock {
            if (tcp.isAck) {
                val ack = tcp.ack
                if (ack > sendUna) {
                    val acknowledged = unacked.keys.filter { it < ack }
                    acknowledged.forEach { unacked.remove(it) }
                    sendUna = ack
                }
                peerWindow = tcp.window ?: peerWindow
            }

            if (tcp.isSyn && tcp.isAck && state == State.SYN_SENT) {
                recvNext = (tcp.seq + 1) and 0xFFFFFFFFL
                sendUna = tcp.ack and 0xFFFFFFFFL
                sendSeq = sendUna
                unacked.clear()
                sendSegmentLocked(flags = FLAG_ACK, payload = ByteArray(0))
                state = State.ESTABLISHED
                return
            }

            val payload = tcp.payload
            if (payload.isNotEmpty()) {
                val seq = tcp.seq
                when {
                    seq == recvNext -> {
                        inbound += payload
                        recvNext = (recvNext + payload.size) and 0xFFFFFFFFL
                        drainOutOfOrder()
                        runCatching { sendSegmentLocked(FLAG_ACK, ByteArray(0)) }
                    }
                    seq > recvNext && outOfOrder.size < MAX_OUT_OF_ORDER -> {
                        outOfOrder[seq] = payload
                        runCatching { sendSegmentLocked(FLAG_ACK, ByteArray(0)) }
                    }
                    else -> {
                        runCatching { sendSegmentLocked(FLAG_ACK, ByteArray(0)) }
                    }
                }
            }

            if (tcp.isFin) {
                recvNext = (recvNext + 1) and 0xFFFFFFFFL
                peerClosed = true
                runCatching { sendSegmentLocked(FLAG_ACK, ByteArray(0)) }
            }
        }
    }

    private fun drainOutOfOrder() {
        while (outOfOrder.isNotEmpty()) {
            val firstKey = outOfOrder.keys.minOrNull() ?: return
            if (firstKey != recvNext) return
            val payload = outOfOrder.remove(firstKey) ?: return
            inbound += payload
            recvNext = (recvNext + payload.size) and 0xFFFFFFFFL
        }
    }

    fun onTransportClosed() {
        reset = true
    }

    private fun startRetransmit() {
        val shouldStart = lock.withLock {
            if (retransmitStarted) false else {
                retransmitStarted = true
                true
            }
        }
        if (!shouldStart) return
        spawnVpnThread("vpn-tcp-retransmit") {
            while (!peerClosed && !reset) {
                sleepVpn(RETRANSMIT_TICK_MS)
                val now = currentTimeMillis()
                val resendCount = lock.withLock {
                    if (state == State.CLOSED) return@withLock 0
                    val stale = unacked.entries
                        .filter { now - it.value.sentAt > RETRANSMIT_TIMEOUT_MS }
                    stale.take(MAX_RETRANSMIT_BATCH).forEach { entry ->
                        val packet = Ipv4Tcp.buildPacket(
                            srcIp = localIp,
                            dstIp = dstIp,
                            srcPort = localPort,
                            dstPort = dstPort,
                            seq = entry.key,
                            ack = recvNext,
                            flags = FLAG_PSH or FLAG_ACK,
                            payload = entry.value.payload,
                            window = RECEIVE_WINDOW,
                        )
                        runCatching { mux.send(packet) }
                        unacked[entry.key] = UnackedSegment(
                            entry.value.payload, now, FLAG_PSH or FLAG_ACK,
                        )
                    }
                    stale.size
                }
                if (resendCount > 0) AppLog.d(TAG, "retransmit $resendCount segments")
            }
        }
    }

    private fun closeSilently() {
        lock.withLock {
            state = State.CLOSED
            reset = true
        }
    }

    private data class UnackedSegment(
        val payload: ByteArray,
        val sentAt: Long,
        val flags: Int,
    )

    private companion object {
        const val TAG = "TunnelTcp"
        const val FLAG_FIN = 0x01
        const val FLAG_SYN = 0x02
        const val FLAG_RST = 0x04
        const val FLAG_PSH = 0x08
        const val FLAG_ACK = 0x10
        const val MAX_SEGMENT_PAYLOAD = 1400
        const val MAX_OUT_OF_ORDER = 32
        const val RECEIVE_WINDOW = 65535
        const val READ_WAIT_MS = 16L
        const val SYN_RETRY_MS = 1_200L
        const val MAX_SYN_RETRIES = 5
        const val RETRANSMIT_TICK_MS = 200L
        const val RETRANSMIT_TIMEOUT_MS = 1000L
        const val MAX_RETRANSMIT_BATCH = 4
    }
}
