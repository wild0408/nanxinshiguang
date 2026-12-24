package com.wild0408.nanxinshiguang.core.vpn

import platform.Foundation.NSThread
import platform.Foundation.NSRecursiveLock
import platform.darwin.DISPATCH_QUEUE_PRIORITY_DEFAULT
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_global_queue

actual val isSharedVpnPlatformEnabled: Boolean = true

/**
 * iOS 宿主 Swift 侧（Network.framework + Darwin socket）通过
 * `MainViewControllerKt.installIosVpnSocketBridge(...)` 注入的底层网络桥接。
 */
object IosVpnSocketBridge {
    var connectTlsDelegate: ((host: String, port: Int, timeoutMs: Int) -> Long)? = null
    var tlsReadDelegate: ((handle: Long, maxBytes: Int) -> ByteArray)? = null
    var tlsWriteDelegate: ((handle: Long, data: ByteArray) -> Boolean)? = null
    var tlsCloseDelegate: ((handle: Long) -> Unit)? = null

    var openListenerDelegate: (() -> Long)? = null
    var listenerPortDelegate: ((handle: Long) -> Int)? = null
    var acceptDelegate: ((handle: Long) -> Long)? = null
    var listenerCloseDelegate: ((handle: Long) -> Unit)? = null

    var clientReadDelegate: ((handle: Long, maxBytes: Int) -> ByteArray)? = null
    var clientWriteDelegate: ((handle: Long, data: ByteArray) -> Boolean)? = null
    var clientCloseDelegate: ((handle: Long) -> Unit)? = null

    var resolveIpv4Delegate: ((host: String) -> String)? = null
}

actual class VpnBlockingLock actual constructor() {
    private val delegate = NSRecursiveLock()

    actual fun lock() = delegate.lock()

    actual fun unlock() = delegate.unlock()
}

private class IosVpnTlsSocket(private val handle: Long) : VpnTlsSocket {
    override fun read(buffer: ByteArray): Int {
        val delegate = IosVpnSocketBridge.tlsReadDelegate
            ?: throw VpnSocketException("iOS VPN TLS 桥接未安装")
        val bytes = delegate(handle, buffer.size)
        if (bytes.isEmpty()) return -1
        val count = minOf(bytes.size, buffer.size)
        bytes.copyInto(buffer, 0, 0, count)
        return count
    }

    override fun write(data: ByteArray): Boolean =
        IosVpnSocketBridge.tlsWriteDelegate?.invoke(handle, data) ?: false

    override fun close() {
        IosVpnSocketBridge.tlsCloseDelegate?.invoke(handle)
    }
}

private class IosLoopbackClient(private val handle: Long) : VpnLoopbackClient {
    override fun read(maxBytes: Int): ByteArray {
        val delegate = IosVpnSocketBridge.clientReadDelegate
            ?: throw VpnSocketException("iOS VPN 回环代理桥接未安装")
        return delegate(handle, maxBytes)
    }

    override fun write(data: ByteArray): Boolean =
        IosVpnSocketBridge.clientWriteDelegate?.invoke(handle, data) ?: false

    override fun close() {
        IosVpnSocketBridge.clientCloseDelegate?.invoke(handle)
    }
}

private class IosLoopbackListener(private val handle: Long) : VpnLoopbackListener {
    override val port: Int = IosVpnSocketBridge.listenerPortDelegate?.invoke(handle) ?: 0

    override fun accept(): VpnLoopbackClient? {
        val delegate = IosVpnSocketBridge.acceptDelegate
            ?: throw VpnSocketException("iOS VPN 回环代理桥接未安装")
        val clientHandle = delegate(handle)
        return if (clientHandle > 0L) IosLoopbackClient(clientHandle) else null
    }

    override fun close() {
        IosVpnSocketBridge.listenerCloseDelegate?.invoke(handle)
    }
}

actual fun connectVpnTlsSocket(host: String, port: Int, connectTimeoutMs: Int): VpnTlsSocket {
    val delegate = IosVpnSocketBridge.connectTlsDelegate
        ?: throw VpnSocketException("iOS VPN TLS 桥接未安装")
    val handle = delegate(host, port, connectTimeoutMs)
    if (handle <= 0L) throw VpnSocketException("TLS 连接失败：$host:$port")
    return IosVpnTlsSocket(handle)
}

actual fun openVpnLoopbackListener(): VpnLoopbackListener {
    val delegate = IosVpnSocketBridge.openListenerDelegate
        ?: throw VpnSocketException("iOS VPN 回环代理桥接未安装")
    val handle = delegate()
    if (handle <= 0L) throw VpnSocketException("无法创建本地代理监听端口")
    return IosLoopbackListener(handle)
}

actual fun resolveVpnIpv4(host: String): String? {
    parseIpv4(host)?.let { return it }
    val delegate = IosVpnSocketBridge.resolveIpv4Delegate ?: return null
    return runCatching { delegate(host) }.getOrNull()?.takeIf { it.isNotBlank() }
}

actual fun spawnVpnThread(name: String, block: () -> Unit) {
    val queue = dispatch_get_global_queue(DISPATCH_QUEUE_PRIORITY_DEFAULT.toLong(), 0u)
    dispatch_async(queue) { block() }
}

actual fun sleepVpn(ms: Long) {
    if (ms <= 0L) return
    NSThread.sleepForTimeInterval(ms / 1000.0)
}
