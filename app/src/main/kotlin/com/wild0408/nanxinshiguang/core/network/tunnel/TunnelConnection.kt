package com.wild0408.nanxinshiguang.core.network.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * 校园 VPN 隧道的一条**已认证连接**。
 *
 * 职责：TLS 建连 → Enlink 握手 → 维持心跳 → 收发 IPv4 帧。
 * 不涉及 TCP 状态机，那是上层 [TunnelTcpStack] 的事情，
 * 这样协议层可以先用 SYN 探测独立验证。
 *
 * 安全：始终走系统 CA 校验，**不关闭证书验证**；SNI 使用网关域名。
 */
internal class TunnelConnection private constructor(
    private val socket: Socket,
    private val input: InputStream,
    private val output: OutputStream,
    val info: TunnelFrame.HandshakeInfo,
    val endpointHost: String,
    val endpointPort: Int,
) {

    @Volatile
    private var closed = false

    /** 发送一个 IPv4 包。 */
    fun sendPacket(packet: ByteArray) {
        check(!closed) { "隧道已关闭" }
        val frame = TunnelFrame.encodeData(packet)
        synchronized(output) {
            output.write(frame)
            output.flush()
        }
    }

    /**
     * 读取一批 IPv4 包；无数据时阻塞。
     *
     * 读到流结束返回 `null`，由上层判定隧道已断。
     */
    fun readPackets(decoder: TunnelFrame.Decoder): List<ByteArray>? {
        val buffer = ByteArray(READ_BUFFER)
        val read = input.read(buffer)
        if (read <= 0) return null
        return decoder.push(buffer.copyOf(read))
    }

    /** 发送心跳；计数器由调用方递增，便于发现半开连接。 */
    fun sendHeartbeat(counter: Int) {
        if (closed) return
        val frame = TunnelFrame.encodeHeartbeat(counter)
        synchronized(output) {
            output.write(frame)
            output.flush()
        }
    }

    fun close() {
        closed = true
        runCatching { socket.close() }
    }

    companion object {
        private const val TAG = "TunnelConnection"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 0
        private const val READ_BUFFER = 16 * 1024

        /**
         * 建立并认证一条隧道。
         *
         * @param host 网关域名（来自 rules 的 `server` 首段）
         * @param port 网关端口
         * @param user 学号
         * @param token 控制器下发的隧道令牌
         */
        suspend fun connect(
            host: String,
            port: Int,
            user: String,
            token: String,
        ): TunnelConnection = withContext(Dispatchers.IO) {
            return@withContext connectBlocking(host, port, user, token)
        }

        /**
         * 阻塞版建立连接，供不支持挂起函数的后台线程使用
         * （如本地代理的连接处理线程）。
         */
        fun connectBlocking(
            host: String,
            port: Int,
            user: String,
            token: String,
        ): TunnelConnection {
            val raw = Socket()
            raw.soTimeout = READ_TIMEOUT_MS
            raw.tcpNoDelay = true
            raw.connect(InetSocketAddress(host, port), CONNECT_TIMEOUT_MS)

            val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(raw, host, port, true) as SSLSocket
            ssl.sslParameters = ssl.sslParameters.apply {
                // 必须显式设置 SNI，否则网关可能拒绝或返回错误证书链
                serverNames = listOf(javax.net.ssl.SNIHostName(host))
            }
            ssl.startHandshake()

            val input = BufferedInputStream(ssl.getInputStream(), READ_BUFFER)
            val output = BufferedOutputStream(ssl.getOutputStream(), READ_BUFFER)

            // 握手
            val handshake = TunnelFrame.encodeHandshake(user, token)
            output.write(handshake)
            output.flush()

            val header = ByteArray(12)
            readFully(input, header)
            val total = (((header[2].toInt() and 0xFF) shl 8) or (header[3].toInt() and 0xFF))
            if (total < 12 || total > TunnelFrame.MAX_FRAME) {
                throw TunnelFrame.FrameException("握手响应长度不合法：$total")
            }
            val body = ByteArray(total - 12)
            if (body.isNotEmpty()) readFully(input, body)
            val info = TunnelFrame.decodeHandshake(header, body)
            AppLog.i(TAG, "tunnel ready virtualIp=${info.virtualIp} dns=${info.dns} gw=$host:$port")

            return TunnelConnection(ssl, input, output, info, host, port)
        }

        private fun readFully(input: InputStream, target: ByteArray) {
            var offset = 0
            while (offset < target.size) {
                val read = input.read(target, offset, target.size - offset)
                if (read <= 0) throw TunnelFrame.FrameException("握手响应提前结束")
                offset += read
            }
        }
    }
}
