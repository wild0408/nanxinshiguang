package com.wild0408.nanxinshiguang.core.vpn

/** 共享端是否启用应用内校园 VPN（当前 iOS 启用；JVM/桌面暂保持直连）。 */
expect val isSharedVpnPlatformEnabled: Boolean

/** 阻塞锁：隧道线程之间共享状态时使用。 */
expect class VpnBlockingLock() {
    fun lock()
    fun unlock()
}

inline fun <T> VpnBlockingLock.withLock(block: () -> T): T {
    lock()
    try {
        return block()
    } finally {
        unlock()
    }
}

/** TLS 流套接字抽象：JVM 用 SSLSocket，iOS 走 Swift Network.framework 桥接。 */
interface VpnTlsSocket {
    /** 阻塞读取；返回 -1 表示连接关闭或读取失败。 */
    fun read(buffer: ByteArray): Int
    fun write(data: ByteArray): Boolean
    fun close()
}

/** 本地回环监听器抽象。 */
interface VpnLoopbackListener {
    val port: Int
    /** 阻塞等待客户端连接；监听器关闭时返回 null。 */
    fun accept(): VpnLoopbackClient?
    fun close()
}

/** 本地回环客户端连接抽象。 */
interface VpnLoopbackClient {
    /** 阻塞读取；返回空数组代表对端关闭或读失败。 */
    fun read(maxBytes: Int): ByteArray
    fun write(data: ByteArray): Boolean
    fun close()
}

expect fun connectVpnTlsSocket(host: String, port: Int, connectTimeoutMs: Int): VpnTlsSocket
expect fun openVpnLoopbackListener(): VpnLoopbackListener
expect fun resolveVpnIpv4(host: String): String?
expect fun spawnVpnThread(name: String, block: () -> Unit)
expect fun sleepVpn(ms: Long)

/** 安装平台网络变化监听（Wi-Fi / 蜂窝 / 断网切换时回调）；传 null 移除监听。 */
expect fun setPlatformNetworkChangeListener(listener: (() -> Unit)?)

/** 安装应用回到前台监听（用于补查后台期间遗漏的网络切换）；传 null 移除监听。 */
expect fun setPlatformAppForegroundListener(listener: (() -> Unit)?)

/** 隧道远端连接与本地回环地址都必须可解析，解析失败时返回 null。 */
fun parseIpv4(host: String): String? {
    val trimmed = host.trim()
    val parts = trimmed.split('.')
    if (parts.size != 4) return null
    val bytes = IntArray(4)
    for (i in 0 until 4) {
        val value = parts[i].toIntOrNull() ?: return null
        if (value !in 0..255) return null
        bytes[i] = value
    }
    return bytes.joinToString(".")
}
