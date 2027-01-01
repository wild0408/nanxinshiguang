package com.wild0408.nanxinshiguang.core.vpn.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.vpn.VpnBlockingLock
import com.wild0408.nanxinshiguang.core.vpn.VpnLoopbackClient
import com.wild0408.nanxinshiguang.core.vpn.VpnLoopbackListener
import com.wild0408.nanxinshiguang.core.vpn.VpnSocketException
import com.wild0408.nanxinshiguang.core.vpn.openVpnLoopbackListener
import com.wild0408.nanxinshiguang.core.vpn.spawnVpnThread
import com.wild0408.nanxinshiguang.core.vpn.withLock
import kotlin.concurrent.Volatile
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * 本地 HTTP CONNECT 代理：把标准代理请求翻译成隧道内 TCP 连接。
 */
class TunnelProxyServer(
    private val mux: TunnelMultiplexer,
    private val expectedUser: String = "vpn",
    private val expectedToken: String,
    private val onTargetConnected: () -> Unit = {},
) {
    private var listener: VpnLoopbackListener? = null

    var port: Int = 0
        private set

    private val stateLock = VpnBlockingLock()
    private var activeConnections = 0

    @Volatile
    private var running = false

    val isRunning: Boolean get() = running

    fun start(): Int {
        val opened = openVpnLoopbackListener()
        val openedPort = opened.port
        if (openedPort !in 1..65535) {
            runCatching { opened.close() }
            throw VpnSocketException("无法创建本地代理监听端口")
        }
        listener = opened
        port = openedPort
        running = true
        spawnVpnThread("vpn-proxy-accept") { acceptLoop(opened) }
        AppLog.i(TAG, "proxy listening on 127.0.0.1:$port")
        return port
    }

    fun stop() {
        running = false
        runCatching { listener?.close() }
    }

    private fun acceptLoop(opened: VpnLoopbackListener) {
        while (running) {
            val client = try {
                opened.accept()
            } catch (e: Throwable) {
                if (running) AppLog.w(TAG, "accept failed: ${e.message}")
                null
            }
            if (client == null) {
                if (!running) break
                continue
            }
            val accepted = stateLock.withLock {
                if (activeConnections >= MAX_CONNECTIONS) {
                    false
                } else {
                    activeConnections++
                    true
                }
            }
            if (!accepted) {
                AppLog.w(TAG, "too many connections, rejecting")
                runCatching { client.close() }
                continue
            }
            spawnVpnThread("vpn-proxy-client") { handleClient(client) }
        }
    }

    private fun handleClient(client: VpnLoopbackClient) {
        var tcp: TunnelTcpConnection? = null
        try {
            val input = LoopbackInput(client)
            val target = readConnectRequest(input)
            if (target == null) {
                writeResponse(client, 400, "Bad Request")
                return
            }
            if (!authorized(target.authHeader)) {
                writeResponse(client, 407, "Proxy Authentication Required")
                return
            }

            val conn = TunnelTcpConnection(
                mux = mux,
                dstHost = target.host,
                dstPort = target.port,
                connectTimeoutMs = TUNNEL_TCP_CONNECT_TIMEOUT_MS,
            )
            tcp = conn
            try {
                conn.connect()
            } catch (e: Throwable) {
                // 单个目标的 DNS、RST 或超时不代表共享传输已经断开。
                AppLog.w(TAG, "target tcp connect failed: ${e.message}")
                runCatching { writeResponse(client, 502, "Bad Gateway") }
                throw e
            }

            writeResponse(client, 200, "Connection Established")
            onTargetConnected()
            AppLog.i(TAG, "CONNECT ${target.host}:${target.port} established")

            spawnVpnThread("vpn-proxy-upstream") {
                val buffer = ByteArray(8 * 1024)
                try {
                    while (true) {
                        val read = conn.read(buffer)
                        if (read <= 0) break
                        if (!client.write(buffer.copyOf(read))) break
                    }
                } catch (_: Throwable) {
                } finally {
                    runCatching { client.close() }
                }
            }
            pump(input, conn, client)
        } catch (e: Throwable) {
            AppLog.w(TAG, "client failed: ${e::class.simpleName}: ${e.message}")
        } finally {
            runCatching { client.close() }
            runCatching { tcp?.close() }
            stateLock.withLock { activeConnections = (activeConnections - 1).coerceAtLeast(0) }
        }
    }

    private data class Target(val host: String, val port: Int, val authHeader: String?)

    private class LoopbackInput(private val client: VpnLoopbackClient) {
        private var pending = ByteArray(0)
        private var offset = 0

        fun readByte(): Int {
            if (offset >= pending.size) {
                pending = client.read(4096)
                offset = 0
                if (pending.isEmpty()) return -1
            }
            return pending[offset++].toInt() and 0xFF
        }

        fun readChunk(buffer: ByteArray): Int {
            if (offset < pending.size) {
                val count = minOf(buffer.size, pending.size - offset)
                pending.copyInto(buffer, 0, offset, offset + count)
                offset += count
                return count
            }
            val chunk = client.read(buffer.size)
            if (chunk.isEmpty()) return 0
            val count = minOf(chunk.size, buffer.size)
            chunk.copyInto(buffer, 0, 0, count)
            if (count < chunk.size) {
                pending = chunk
                offset = count
            }
            return count
        }
    }

    private fun readConnectRequest(input: LoopbackInput): Target? {
        val header = StringBuilder()
        while (header.length < MAX_HEADER_BYTES) {
            val b = input.readByte()
            if (b < 0) return null
            header.append(b.toChar())
            if (header.endsWith("\r\n\r\n")) break
        }
        val lines = header.toString().split("\r\n")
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

    @OptIn(ExperimentalEncodingApi::class)
    private fun authorized(authHeader: String?): Boolean {
        if (expectedToken.isEmpty()) return true
        if (authHeader == null) return false
        if (!authHeader.startsWith("Basic ", ignoreCase = true)) return false
        val decoded = runCatching {
            Base64.decode(authHeader.substring(6).trim()).decodeToString()
        }.getOrNull() ?: return false
        return decoded == "$expectedUser:$expectedToken"
    }

    private fun writeResponse(client: VpnLoopbackClient, code: Int, message: String) {
        val text = "HTTP/1.1 $code $message\r\n\r\n"
        client.write(text.encodeToByteArray())
    }

    private fun pump(input: LoopbackInput, tcp: TunnelTcpConnection, client: VpnLoopbackClient) {
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val read = input.readChunk(buffer)
            if (read <= 0) break
            try {
                tcp.write(buffer, 0, read)
            } catch (_: Throwable) {
                break
            }
        }
        runCatching { tcp.close() }
    }

    private companion object {
        const val TAG = "VpnProxy"
        const val MAX_CONNECTIONS = 48
        const val MAX_HEADER_BYTES = 8192
        const val TUNNEL_TCP_CONNECT_TIMEOUT_MS = 6_000
    }
}
