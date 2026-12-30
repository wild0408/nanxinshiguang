package com.wild0408.nanxinshiguang.core.vpn

import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.locks.ReentrantLock
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * JVM/桌面端当前暂不启用共享 VPN 路由（Android 使用 :app 自带隧道实现）；
 * 保留完整 JVM socket 实现以便协议测试与后续桌面端接入。
 */
actual val isSharedVpnPlatformEnabled: Boolean = false

actual class VpnBlockingLock actual constructor() {
    private val delegate = ReentrantLock()

    actual fun lock() = delegate.lock()

    actual fun unlock() = delegate.unlock()
}

private class JvmVpnTlsSocket(
    private val socket: SSLSocket,
) : VpnTlsSocket {
    private val input = socket.inputStream
    private val output = socket.outputStream
    private val writeLock = VpnBlockingLock()

    override fun read(buffer: ByteArray): Int = try {
        input.read(buffer)
    } catch (_: Throwable) {
        -1
    }

    override fun write(data: ByteArray): Boolean = try {
        writeLock.withLock {
            output.write(data)
            output.flush()
        }
        true
    } catch (_: Throwable) {
        false
    }

    override fun close() {
        runCatching { socket.close() }
    }
}

private class JvmLoopbackClient(
    private val socket: Socket,
) : VpnLoopbackClient {
    private val input = socket.getInputStream()
    private val output = socket.getOutputStream()
    private val writeLock = VpnBlockingLock()

    override fun read(maxBytes: Int): ByteArray {
        if (maxBytes <= 0) return ByteArray(0)
        val buffer = ByteArray(maxBytes)
        return try {
            val read = input.read(buffer)
            if (read <= 0) ByteArray(0) else buffer.copyOf(read)
        } catch (_: Throwable) {
            ByteArray(0)
        }
    }

    override fun write(data: ByteArray): Boolean = try {
        writeLock.withLock {
            output.write(data)
            output.flush()
        }
        true
    } catch (_: Throwable) {
        false
    }

    override fun close() {
        runCatching { socket.close() }
    }
}

private class JvmLoopbackListener(
    private val server: ServerSocket,
) : VpnLoopbackListener {
    override val port: Int = server.localPort

    override fun accept(): VpnLoopbackClient? = try {
        JvmLoopbackClient(server.accept())
    } catch (_: Throwable) {
        null
    }

    override fun close() {
        runCatching { server.close() }
    }
}

actual fun connectVpnTlsSocket(host: String, port: Int, connectTimeoutMs: Int): VpnTlsSocket {
    val raw = Socket()
    try {
        val safeTimeout = connectTimeoutMs.coerceIn(3_000, 15_000)
        raw.tcpNoDelay = true
        // 握手阶段必须设置读超时，防止华为/弱网丢包时 TLS 握手永久阻塞
        raw.soTimeout = safeTimeout
        raw.connect(InetSocketAddress(host, port), safeTimeout)
        val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
            .createSocket(raw, host, port, true) as SSLSocket
        ssl.soTimeout = safeTimeout
        // 仅在 host 为合法域名（非纯 IPv4 字面量）时设置 SNI，避免部分 Android/HarmonyOS Conscrypt 抛异常
        if (parseIpv4(host) == null && ':' !in host) {
            ssl.sslParameters = ssl.sslParameters.apply {
                serverNames = listOf(SNIHostName(host))
            }
        }
        ssl.startHandshake()
        // 握手完成后放开长连接空闲读超时，由隧道心跳与保活机制判定死链
        ssl.soTimeout = 0
        return JvmVpnTlsSocket(ssl)
    } catch (t: Throwable) {
        runCatching { raw.close() }
        throw VpnSocketException("TLS 连接失败：${host}:${port}（${t.message ?: t::class.simpleName}）", t)
    }
}

actual fun openVpnLoopbackListener(): VpnLoopbackListener {
    val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
    return JvmLoopbackListener(server)
}

actual fun resolveVpnIpv4(host: String): String? = runCatching {
    parseIpv4(host) ?: InetAddress.getAllByName(host)
        .filterIsInstance<Inet4Address>()
        .firstOrNull()
        ?.hostAddress
}.getOrNull()

actual fun spawnVpnThread(name: String, block: () -> Unit) {
    Thread(block, name).apply {
        isDaemon = true
        start()
    }
}

actual fun sleepVpn(ms: Long) {
    try {
        Thread.sleep(ms)
    } catch (_: InterruptedException) {
    }
}

actual fun setPlatformNetworkChangeListener(listener: (() -> Unit)?) {
    // JVM/桌面端当前不启用共享 VPN 路由，无需监听网络变化。
}

actual fun setPlatformAppForegroundListener(listener: (() -> Unit)?) {
    // JVM/桌面端当前不启用共享 VPN 路由，无需监听前后台切换。
}
