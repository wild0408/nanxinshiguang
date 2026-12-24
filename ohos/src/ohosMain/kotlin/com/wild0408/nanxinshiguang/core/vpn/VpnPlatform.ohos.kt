package com.wild0408.nanxinshiguang.core.vpn

import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** HarmonyOS 端暂不启用共享隧道（与桌面端一致，先保持系统网络直连）。 */
actual val isSharedVpnPlatformEnabled: Boolean = false

actual class VpnBlockingLock actual constructor() {
    private val mutex = Mutex()

    actual fun lock() {
        // 仅在共享 VPN 启用时使用；OHOS 端当前关闭共享隧道，阻塞锁保持可重入性安全。
        runBlocking { mutex.lock() }
    }

    actual fun unlock() {
        mutex.unlock()
    }
}

actual fun connectVpnTlsSocket(host: String, port: Int, connectTimeoutMs: Int): VpnTlsSocket {
    error("HarmonyOS 端暂未启用共享 VPN 隧道：$host:$port")
}

actual fun openVpnLoopbackListener(): VpnLoopbackListener {
    error("HarmonyOS 端暂未启用共享 VPN 隧道")
}

actual fun resolveVpnIpv4(host: String): String? = parseIpv4(host)

actual fun spawnVpnThread(name: String, block: () -> Unit) {
    block()
}

actual fun sleepVpn(ms: Long) {
    runBlocking { delay(ms) }
}

actual fun setPlatformNetworkChangeListener(listener: (() -> Unit)?) = Unit

actual fun setPlatformAppForegroundListener(listener: (() -> Unit)?) = Unit
