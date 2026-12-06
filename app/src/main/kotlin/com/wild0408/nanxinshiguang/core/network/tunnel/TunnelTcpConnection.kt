package com.wild0408.nanxinshiguang.core.network.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * 单条 TCP 连接的最小实现（跑在 [TunnelConnection] 之上）。
 *
 * 设计取舍（先可用，再可靠）：
 * - **只处理一条连接**：并发靠「每条 CONNECT 各建一条隧道」实现，避免多路复用的复杂度；
 * - **阻塞式收发**：读写各自一个线程，与上游 CONNECT 代理的阻塞语义天然契合；
 * - **必要可靠性**：序号/确认、有限超时重传、乱序缓冲、FIN/RST 处理；
 * - **暂不实现**：拥塞控制、窗口缩放、SACK、时间戳选项。
 *
 * 用法：
 * ```
 * val tcp = TunnelTcpConnection(connection, dstHost, dstPort)
 * tcp.connect()          // 三次握手
 * tcp.write(bytes)       // 发送
 * tcp.read()             // 读取（阻塞）
 * tcp.close()            // 四次挥手
 * ```
 */
internal class TunnelTcpConnection(
    private val mux: TunnelMultiplexer,
    private val dstHost: String,
    private val dstPort: Int,
    private val connectTimeoutMs: Int = 10_000,
) {

    /** 本端在隧道内的虚拟 IP（由握手结果提供）。 */
    private val localIp: String get() = mux.tunnel.info.virtualIp

    /** 本端端口：由多路复用器分配，入站包据此分发到本连接。 */
    val localPort: Int = mux.allocatePort()


    /** 上游（业务侧）读到的字节：由接收线程写入，`read()` 消费。 */
    private val inbound = ByteArrayOutputStream()

    private val lock = Object()

    private var dstIp: String = ""

    private var srcPort: Int = 0
    private var dstIpBytes: ByteArray = ByteArray(0)

    // TCP 状态
    private var state = State.CLOSED
    private var sendSeq: Long = 0        // 下一个要发送的序号
    private var sendUna: Long = 0        // 最早未确认序号
    private var recvNext: Long = 0       // 期望收到的下一个序号
    private var peerWindow: Int = 65535

    // 乱序段缓存：seq -> payload
    private val outOfOrder = sortedMapOf<Long, ByteArray>()

    // 未确认段：seq -> (payload, 发送时间)
    private val unacked = sortedMapOf<Long, UnackedSegment>()

    @Volatile
    private var peerClosed = false

    @Volatile
    private var reset = false

    private var input: InputStream? = null
    private var reader: Thread? = null
    private var retransmitTimer: Thread? = null

    private enum class State { CLOSED, SYN_SENT, ESTABLISHED, FIN_WAIT, CLOSED_WAIT, CLOSING }

    /** 建立连接（三次握手）。失败抛 [IOException]。 */
    fun connect() {
        dstIp = resolveIpv4(dstHost)
            ?: throw IOException("隧道内无法解析 $dstHost")
        dstIpBytes = dstIp.split('.').map { it.toInt().toByte() }.toByteArray()
        // 初始序号取随机 31 位，避免与历史连接重号
        sendSeq = kotlin.random.Random.nextLong(0, 0x7FFFFFFFL)
        sendUna = sendSeq
        state = State.SYN_SENT
        // 先注册再发 SYN：SYN-ACK 可能在我们进入等待前就到达
        mux.register(this)

        sendSegment(flags = FLAG_SYN, payload = ByteArray(0))
        AppLog.i(TAG, "SYN -> $dstIp:$dstPort localPort=$localPort seq=$sendSeq")

        val deadline = System.currentTimeMillis() + connectTimeoutMs
        var nextSynAt = System.currentTimeMillis() + SYN_RETRY_MS
        var synRetries = 0
        synchronized(lock) {
            while (System.currentTimeMillis() < deadline) {
                if (state == State.ESTABLISHED) {
                    AppLog.i(TAG, "connected to $dstIp:$dstPort")
                    startRetransmit()
                    return
                }
                if (reset) throw IOException("连接被重置：$dstHost:$dstPort")
                // SYM 无响应时重发几次：隧道刚建立时偶发丢包，
                // 重发比直接判死更省事，且能显著降低首次请求失败率。
                if (System.currentTimeMillis() >= nextSynAt && synRetries < MAX_SYN_RETRIES) {
                    synRetries++
                    AppLog.w(TAG, "SYN retry $synRetries -> $dstIp:$dstPort")
                    runCatching {
                        sendSegmentLocked(flags = FLAG_SYN, payload = ByteArray(0))
                    }
                    nextSynAt = System.currentTimeMillis() + SYN_RETRY_MS
                }
                lock.wait(50)
            }
        }
        mux.unregister(this)
        closeSilently()
        throw IOException("连接超时：$dstHost:$dstPort")
    }

    /** 发送应用数据，阻塞直到写入隧道。 */
    fun write(data: ByteArray, offset: Int = 0, length: Int = data.size) {
        if (length <= 0) return
        val chunk = data.copyOfRange(offset, offset + length)
        synchronized(lock) {
            var sent = 0
            while (sent < chunk.size) {
                val size = minOf(MAX_SEGMENT_PAYLOAD, chunk.size - sent)
                val payload = chunk.copyOfRange(sent, sent + size)
                sendSegmentLocked(flags = FLAG_PSH or FLAG_ACK, payload = payload)
                sent += size
            }
        }
    }

    /**
     * 读取数据；返回 -1 表示对端关闭。
     *
     * 阻塞实现：无数据时等待接收线程唤醒。
     */
    fun read(buffer: ByteArray, offset: Int = 0, length: Int = buffer.size): Int {
        var read = -1
        synchronized(lock) {
            while (true) {
                if (inbound.size() > 0) {
                    val all = inbound.toByteArray()
                    read = minOf(length, all.size)
                    all.copyInto(buffer, offset, 0, read)
                    inbound.reset()
                    if (read < all.size) inbound.write(all, read, all.size - read)
                    return read
                }
                if (peerClosed || reset) return -1
                lock.wait(READ_WAIT_MS)
            }
        }
    }

    /** 关闭连接（尽力而为，不等待挥手完成）。 */
    fun close() {
        synchronized(lock) {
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

    // ---- 内部实现 ----

    private fun sendSegment(flags: Int, payload: ByteArray) {
        synchronized(lock) { sendSegmentLocked(flags, payload) }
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
            unacked[sendSeq] = UnackedSegment(payload, System.currentTimeMillis(), flags)
        }
        sendSeq += payload.size + if (flags and (FLAG_SYN or FLAG_FIN) != 0) 1 else 0
    }

    /** 由多路复用器分发入站包。 */
    fun onPacket(tcp: Ipv4Tcp.ParsedTcp) {
        if (tcp.srcPort != dstPort || tcp.dstPort != localPort) return

        if (tcp.isRst) {
            synchronized(lock) { reset = true; lock.notifyAll() }
            return
        }

        synchronized(lock) {
            // 处理 ACK
            if (tcp.isAck) {
                val ack = tcp.ack
                if (ack > sendUna) {
                    val iterator = unacked.entries.iterator()
                    while (iterator.hasNext()) {
                        val entry = iterator.next()
                        if (entry.key < ack) iterator.remove()
                    }
                    sendUna = ack
                }
                peerWindow = tcp.window ?: peerWindow
            }

            if (tcp.isSyn && tcp.isAck && state == State.SYN_SENT) {
                recvNext = (tcp.seq + 1) and 0xFFFFFFFFL
                sendUna = (tcp.ack) and 0xFFFFFFFFL
                sendSeq = sendUna
                // 完成三次握手的第三段
                unacked.clear()
                sendSegmentLocked(flags = FLAG_ACK, payload = ByteArray(0))
                state = State.ESTABLISHED
                lock.notifyAll()
                return
            }

            val payload = tcp.payload
            if (payload.isNotEmpty()) {
                val seq = tcp.seq
                when {
                    seq == recvNext -> {
                        inbound.write(payload)
                        recvNext = (recvNext + payload.size) and 0xFFFFFFFFL
                        drainOutOfOrder()
                        // 立即确认，简化实现
                        runCatching { sendSegmentLocked(FLAG_ACK, ByteArray(0)) }
                    }
                    seq > recvNext && outOfOrder.size < MAX_OUT_OF_ORDER -> {
                        outOfOrder[seq] = payload
                        runCatching { sendSegmentLocked(FLAG_ACK, ByteArray(0)) }
                    }
                    else -> {
                        // 重复段：再确认一次，帮助对端推进
                        runCatching { sendSegmentLocked(FLAG_ACK, ByteArray(0)) }
                    }
                }
                lock.notifyAll()
            }

            if (tcp.isFin) {
                recvNext = (recvNext + 1) and 0xFFFFFFFFL
                peerClosed = true
                runCatching { sendSegmentLocked(FLAG_ACK, ByteArray(0)) }
                lock.notifyAll()
            }
        }
    }

    private fun drainOutOfOrder() {
        while (outOfOrder.isNotEmpty()) {
            val firstKey = outOfOrder.firstKey()
            if (firstKey != recvNext) return
            val payload = outOfOrder.remove(firstKey) ?: return
            inbound.write(payload)
            recvNext = (recvNext + payload.size) and 0xFFFFFFFFL
        }
    }

    /** 隧道断开时由多路复用器调用，唤醒所有阻塞的读写。 */
    fun onTransportClosed() {
        synchronized(lock) {
            reset = true
            lock.notifyAll()
        }
    }

    private fun startRetransmit() {
        retransmitTimer = Thread({
            while (!peerClosed && !reset) {
                try {
                    Thread.sleep(RETRANSMIT_TICK_MS)
                } catch (e: InterruptedException) {
                    break
                }
                val now = System.currentTimeMillis()
                val resendCount = synchronized(lock) {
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
        }, "vpn-tcp-retransmit").apply { isDaemon = true; start() }
    }

    private fun closeSilently() {
        runCatching { retransmitTimer?.interrupt() }
        synchronized(lock) {
            state = State.CLOSED
            lock.notifyAll()
        }
    }

    private fun resolveIpv4(host: String): String? = runCatching {
        java.net.InetAddress.getAllByName(host)
            .filterIsInstance<java.net.Inet4Address>()
            .firstOrNull()?.hostAddress
    }.getOrNull()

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
        const val READ_WAIT_MS = 200L

        /** 建连阶段 SYN 重发间隔。 */
        const val SYN_RETRY_MS = 1_200L

        /** SYN 最多重发次数，配合 10s 总超时可重发约 6 次。 */
        const val MAX_SYN_RETRIES = 5
        const val RETRANSMIT_TICK_MS = 200L
        const val RETRANSMIT_TIMEOUT_MS = 1000L
        const val MAX_RETRANSMIT_BATCH = 4
    }
}
