package com.wild0408.nanxinshiguang.core.vpn.tunnel

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.vpn.VpnBlockingLock
import com.wild0408.nanxinshiguang.core.vpn.VpnSocketException
import com.wild0408.nanxinshiguang.core.vpn.VpnTlsSocket
import com.wild0408.nanxinshiguang.core.vpn.connectVpnTlsSocket
import com.wild0408.nanxinshiguang.core.vpn.spawnVpnThread
import com.wild0408.nanxinshiguang.core.vpn.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.concurrent.Volatile
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 一条已认证的校园 VPN 隧道连接：TLS 建连 → Enlink 握手 → 收发 IPv4 帧。
 */
class TunnelConnection private constructor(
    private val socket: VpnTlsSocket,
    val info: TunnelFrame.HandshakeInfo,
    val endpointHost: String,
    val endpointPort: Int,
) {
    private val writeLock = VpnBlockingLock()

    @Volatile
    private var closed = false

    fun sendPacket(packet: ByteArray) {
        check(!closed) { "隧道已关闭" }
        val frame = TunnelFrame.encodeData(packet)
        writeLock.withLock {
            if (!socket.write(frame)) throw VpnSocketException("隧道写入失败")
        }
    }

    fun readPackets(decoder: TunnelFrame.Decoder): List<ByteArray>? {
        val buffer = ByteArray(READ_BUFFER)
        val read = socket.read(buffer)
        if (read <= 0) return null
        return decoder.push(buffer.copyOf(read))
    }

    fun sendHeartbeat(counter: Int) {
        if (closed) return
        val frame = TunnelFrame.encodeHeartbeat(counter)
        writeLock.withLock {
            if (!socket.write(frame)) throw VpnSocketException("隧道心跳写入失败")
        }
    }

    fun close() {
        closed = true
        runCatching { socket.close() }
    }

    companion object {
        private const val TAG = "TunnelConnection"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_BUFFER = 16 * 1024

        suspend fun connect(
            host: String,
            port: Int,
            user: String,
            token: String,
        ): TunnelConnection = suspendCancellableCoroutine { cont ->
            var activeSocket: VpnTlsSocket? = null
            var cancelled = false
            val lock = VpnBlockingLock()
            cont.invokeOnCancellation {
                val toClose = lock.withLock {
                    cancelled = true
                    activeSocket
                }
                if (toClose != null) runCatching { toClose.close() }
            }
            spawnVpnThread("vpn-handshake") {
                try {
                    val conn = connectBlocking(host, port, user, token) { socket ->
                        val alreadyCancelled = lock.withLock {
                            activeSocket = socket
                            cancelled
                        }
                        if (alreadyCancelled) runCatching { socket.close() }
                    }
                    if (cont.isActive) {
                        cont.resume(conn)
                    } else {
                        conn.close()
                    }
                } catch (t: Throwable) {
                    if (cont.isActive) cont.resumeWithException(t)
                }
            }
        }

        fun connectBlocking(
            host: String,
            port: Int,
            user: String,
            token: String,
            onSocketOpened: ((VpnTlsSocket) -> Unit)? = null,
        ): TunnelConnection {
            val socket = connectVpnTlsSocket(host, port, CONNECT_TIMEOUT_MS)
            onSocketOpened?.invoke(socket)
            try {
                val handshake = TunnelFrame.encodeHandshake(user, token)
                if (!socket.write(handshake)) throw VpnSocketException("隧道握手写入失败")
                val header = ByteArray(12)
                readFully(socket, header)
                val total = ((header[2].toInt() and 0xFF) shl 8) or (header[3].toInt() and 0xFF)
                if (total < 12 || total > TunnelFrame.MAX_FRAME) {
                    throw TunnelFrame.FrameException("握手响应长度不合法：$total")
                }
                val body = ByteArray(total - 12)
                if (body.isNotEmpty()) readFully(socket, body)
                val info = TunnelFrame.decodeHandshake(header, body)
                AppLog.i(TAG, "tunnel ready virtualIp=${info.virtualIp} dns=${info.dns} gw=$host:$port")
                return TunnelConnection(socket, info, host, port)
            } catch (t: Throwable) {
                runCatching { socket.close() }
                throw t
            }
        }

        private fun readFully(socket: VpnTlsSocket, target: ByteArray) {
            var offset = 0
            while (offset < target.size) {
                val remaining = target.size - offset
                val chunk = ByteArray(remaining)
                val read = socket.read(chunk)
                if (read <= 0) throw TunnelFrame.FrameException("握手响应提前结束")
                chunk.copyInto(target, offset, 0, read)
                offset += read
            }
        }
    }
}
