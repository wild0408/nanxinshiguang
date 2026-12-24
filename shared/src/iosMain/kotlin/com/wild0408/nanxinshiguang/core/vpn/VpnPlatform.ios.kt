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
    // 为规避 Kotlin/Native ObjC 闭包对 Long/Int/Boolean 的 KotlinLong/KotlinInt/KotlinBoolean
    // 装箱桥接差异，底层句柄与布尔结果统一以十进制字符串传递；字节流仍走 ByteArray。
    var connectTlsDelegate: ((host: String, port: String, timeoutMs: String) -> String)? = null
    var tlsReadDelegate: ((handle: String, maxBytes: String) -> ByteArray)? = null
    var tlsWriteDelegate: ((handle: String, data: ByteArray) -> String)? = null
    var tlsCloseDelegate: ((handle: String) -> Unit)? = null

    var openListenerDelegate: (() -> String)? = null
    var listenerPortDelegate: ((handle: String) -> String)? = null
    var acceptDelegate: ((handle: String) -> String)? = null
    var listenerCloseDelegate: ((handle: String) -> Unit)? = null

    var clientReadDelegate: ((handle: String, maxBytes: String) -> ByteArray)? = null
    var clientWriteDelegate: ((handle: String, data: ByteArray) -> String)? = null
    var clientCloseDelegate: ((handle: String) -> Unit)? = null

    var resolveIpv4Delegate: ((host: String) -> String)? = null
}

/**
 * 由 iOS Swift 宿主 NWPathMonitor 经 `MainViewControllerKt.notifyIosNetworkChanged()` 转入。
 */
object IosNetworkChangeBridge {
    var onNetworkChanged: (() -> Unit)? = null
    var onAppForeground: (() -> Unit)? = null

    fun notifyChanged() {
        onNetworkChanged?.invoke()
    }

    fun notifyForeground() {
        onAppForeground?.invoke()
    }
}

actual fun setPlatformNetworkChangeListener(listener: (() -> Unit)?) {
    IosNetworkChangeBridge.onNetworkChanged = listener
}

actual fun setPlatformAppForegroundListener(listener: (() -> Unit)?) {
    IosNetworkChangeBridge.onAppForeground = listener
}

actual class VpnBlockingLock actual constructor() {
    private val delegate = NSRecursiveLock()

    actual fun lock() = delegate.lock()

    actual fun unlock() = delegate.unlock()
}

private class IosVpnTlsSocket(private val handle: Long) : VpnTlsSocket {
    private val handleText = handle.toString()

    override fun read(buffer: ByteArray): Int {
        val delegate = IosVpnSocketBridge.tlsReadDelegate
            ?: throw VpnSocketException("iOS VPN TLS 桥接未安装")
        val bytes = delegate(handleText, buffer.size.toString())
        if (bytes.isEmpty()) return -1
        val count = minOf(bytes.size, buffer.size)
        bytes.copyInto(buffer, 0, 0, count)
        return count
    }

    override fun write(data: ByteArray): Boolean =
        IosVpnSocketBridge.tlsWriteDelegate?.invoke(handleText, data) == "1"

    override fun close() {
        IosVpnSocketBridge.tlsCloseDelegate?.invoke(handleText)
    }
}

private class IosLoopbackClient(private val handle: Long) : VpnLoopbackClient {
    private val handleText = handle.toString()

    override fun read(maxBytes: Int): ByteArray {
        val delegate = IosVpnSocketBridge.clientReadDelegate
            ?: throw VpnSocketException("iOS VPN 回环代理桥接未安装")
        return delegate(handleText, maxBytes.toString())
    }

    override fun write(data: ByteArray): Boolean =
        IosVpnSocketBridge.clientWriteDelegate?.invoke(handleText, data) == "1"

    override fun close() {
        IosVpnSocketBridge.clientCloseDelegate?.invoke(handleText)
    }
}

private class IosLoopbackListener(private val handle: Long) : VpnLoopbackListener {
    private val handleText = handle.toString()

    override val port: Int = IosVpnSocketBridge.listenerPortDelegate?.invoke(handleText)?.toIntOrNull() ?: 0

    override fun accept(): VpnLoopbackClient? {
        val delegate = IosVpnSocketBridge.acceptDelegate
            ?: throw VpnSocketException("iOS VPN 回环代理桥接未安装")
        val clientHandle = delegate(handleText).toLongOrNull() ?: 0L
        return if (clientHandle > 0L) IosLoopbackClient(clientHandle) else null
    }

    override fun close() {
        IosVpnSocketBridge.listenerCloseDelegate?.invoke(handleText)
    }
}

actual fun connectVpnTlsSocket(host: String, port: Int, connectTimeoutMs: Int): VpnTlsSocket {
    val delegate = IosVpnSocketBridge.connectTlsDelegate
        ?: throw VpnSocketException("iOS VPN TLS 桥接未安装")
    val handle = delegate(host, port.toString(), connectTimeoutMs.toString()).toLongOrNull() ?: 0L
    if (handle <= 0L) throw VpnSocketException("TLS 连接失败：$host:$port")
    return IosVpnTlsSocket(handle)
}

actual fun openVpnLoopbackListener(): VpnLoopbackListener {
    val delegate = IosVpnSocketBridge.openListenerDelegate
        ?: throw VpnSocketException("iOS VPN 回环代理桥接未安装")
    val handle = delegate().toLongOrNull() ?: 0L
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
