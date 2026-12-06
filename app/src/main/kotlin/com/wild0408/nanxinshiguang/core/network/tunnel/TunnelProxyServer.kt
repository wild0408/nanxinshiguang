package com.wild0408.nanxinshiguang.core.network.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger

/**
 * 本地 HTTP CONNECT 代理。
 *
 * 作用：把「标准 HTTP 代理协议」翻译成隧道内的 TCP 连接，
 * 这样业务侧只需把 `Proxy` 指向 `127.0.0.1:port` 即可走 VPN，
 * 无需改动任何 HTTP 客户端代码，也**不需要在隧道里实现 TLS**——
 * HTTPS 的 TLS 由业务侧对原始 CONNECT 流自行完成。
 *
 * 每条 CONNECT 请求独立建一条隧道（对应一条 [TunnelTcpConnection]），
 * 这是本项目选择的最小可用策略：简单、无状态复用问题。
 */
internal class TunnelProxyServer(
    /** 共享多路复用器：整条隧道只握手一次，所有 CONNECT 复用。 */
    private val mux: TunnelMultiplexer,
    private val expectedUser: String = "vpn",
    private val expectedToken: String,
) {

    private var serverSocket: ServerSocket? = null

    /** 实际监听的端口；启动后有效。 */
    var port: Int = 0
        private set

    private val activeConnections = AtomicInteger(0)

    @Volatile
    private var running = false

    /** 启动监听（随机端口）。 */
    fun start(): Int {
        val socket = ServerSocket(0, BACKLOG, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        port = socket.localPort
        running = true
        Thread({ acceptLoop(socket) }, "vpn-proxy-accept").apply {
            isDaemon = true
            start()
        }
        AppLog.i(TAG, "proxy listening on 127.0.0.1:$port")
        return port
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
    }

    private fun acceptLoop(socket: ServerSocket) {
        while (running) {
            val client = try {
                socket.accept()
            } catch (e: Exception) {
                if (running) AppLog.w(TAG, "accept failed: ${e.message}")
                break
            }
            if (activeConnections.get() >= MAX_CONNECTIONS) {
                AppLog.w(TAG, "too many connections, rejecting")
                runCatching { client.close() }
                continue
            }
            activeConnections.incrementAndGet()
            Thread({ handleClient(client) }, "vpn-proxy-client").apply {
                isDaemon = true
                start()
            }
        }
    }

    private fun handleClient(client: Socket) {
        var tcp: TunnelTcpConnection? = null
        try {
            client.soTimeout = HANDSHAKE_TIMEOUT_MS
            val input = BufferedInputStream(client.getInputStream())
            val output = client.getOutputStream()

            val target = readConnectRequest(input)
            if (target == null) {
                writeResponse(output, 400, "Bad Request")
                return
            }
            if (!authorized(target.authHeader)) {
                writeResponse(output, 407, "Proxy Authentication Required")
                return
            }

            // 复用共享隧道，仅新建一条 TCP 连接。
            //
            // 建连失败（SYN 无响应）几乎必然是隧道底层已被网关断开：
            // 此时必须**立即**判定隧道死亡，否则后续请求会继续复用这条死隧道，
            // 每个都卡到超时才失败（实测会连续 30 秒超时，体验极差）。
            val conn = TunnelTcpConnection(mux, target.host, target.port)
            tcp = conn
            try {
                conn.connect()
            } catch (e: IOException) {
                AppLog.w(TAG, "tunnel tcp connect failed, marking tunnel dead: ${e.message}")
                mux.markDead()
                runCatching { writeResponse(output, 502, "Bad Gateway") }
                throw e
            }

            writeResponse(output, 200, "Connection Established")
            client.soTimeout = 0
            AppLog.i(TAG, "CONNECT ${target.host}:${target.port} established")

            // 双向转发：隧道 → 客户端 必须单独一个线程，否则浏览器发出的
            // TLS ClientHello 永远等不到 ServerHello。
            val upstream = pumpTunnelToClient(conn, client.getOutputStream())
            pump(client.getInputStream(), conn)
            runCatching { upstream.interrupt() }
        } catch (e: Throwable) {
            AppLog.w(TAG, "client failed: ${e::class.simpleName}: ${e.message}")
        } finally {
            runCatching { client.close() }
            runCatching { tcp?.close() }
            activeConnections.decrementAndGet()
        }
    }

    /** 隧道 → 客户端。 */
    private fun pumpTunnelToClient(
        tcp: TunnelTcpConnection,
        output: OutputStream,
    ): Thread {
        val thread = Thread({
            val buffer = ByteArray(8 * 1024)
            try {
                while (true) {
                    val read = tcp.read(buffer)
                    if (read <= 0) break
                    synchronized(output) {
                        output.write(buffer, 0, read)
                        output.flush()
                    }
                }
            } catch (e: Throwable) {
                // 连接关闭属正常路径
            } finally {
                runCatching { output.close() }
            }
        }, "vpn-proxy-upstream").apply {
            isDaemon = true
            start()
        }
        return thread
    }

    /** CONNECT 的目标与认证头。 */
    private data class Target(val host: String, val port: Int, val authHeader: String?)

    private fun readConnectRequest(input: InputStream): Target? {
        val header = StringBuilder()
        while (header.length < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b < 0) return null
            header.append(b.toChar())
            if (header.endsWith("\r\n\r\n")) break
        }
        val lines = header.split("\r\n")
        val requestLine = lines.firstOrNull().orEmpty()
        val parts = requestLine.split(' ')
        if (parts.size < 2 || !parts[0].equals("CONNECT", ignoreCase = true)) return null
        val authority = parts[1]
        val host = authority.substringBefore(':')
        val port = authority.substringAfter(':', "443").toIntOrNull() ?: return null
        if (host.isBlank() || port !in 1..65535) return null
        val auth = lines.firstOrNull {
            it.startsWith("Proxy-Authorization:", ignoreCase = true)
        }?.substringAfter(':')?.trim()
        return Target(host, port, auth)
    }

    private fun authorized(authHeader: String?): Boolean {
        // 代理只监听回环地址，外部无法访问；token 为空的场景（如探针）直接放行，
        // 非空时仍严格校验，避免同机其他应用误用。
        if (expectedToken.isEmpty()) return true
        if (authHeader == null) return false
        if (!authHeader.startsWith("Basic ", ignoreCase = true)) return false
        val decoded = runCatching {
            String(Base64.getDecoder().decode(authHeader.substring(6).trim()))
        }.getOrNull() ?: return false
        // 期望形如 "vpn:<token>"
        return decoded == "$expectedUser:$expectedToken"
    }

    private fun writeResponse(output: OutputStream, code: Int, message: String) {
        val text = "HTTP/1.1 $code $message\r\n\r\n"
        output.write(text.toByteArray(Charsets.US_ASCII))
        output.flush()
    }

    /** 业务 → 隧道。 */
    private fun pump(input: InputStream, tcp: TunnelTcpConnection) {
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val read = try {
                input.read(buffer)
            } catch (e: Exception) {
                break
            }
            if (read <= 0) break
            try {
                tcp.write(buffer, 0, read)
            } catch (e: Exception) {
                break
            }
        }
        runCatching { tcp.close() }
    }

    private companion object {
        const val TAG = "VpnProxy"
        const val BACKLOG = 16
        const val MAX_CONNECTIONS = 48
        const val MAX_HEADER_BYTES = 8192
        const val HANDSHAKE_TIMEOUT_MS = 20_000
    }
}
