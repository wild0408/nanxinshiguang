@file:OptIn(ExperimentalForeignApi::class, ObsoleteWorkersApi::class, ExperimentalNativeApi::class)

package com.wild0408.nanxinshiguang.core.vpn

import com.wild0408.nanxinshiguang.core.ui.platform.OhosNativeBridge
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.cstr
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.posix.AF_INET
import platform.posix.INADDR_LOOPBACK
import platform.posix.MSG_NOSIGNAL
import platform.posix.PTHREAD_MUTEX_RECURSIVE
import platform.posix.SHUT_RDWR
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_REUSEADDR
import platform.posix.accept
import platform.posix.addrinfo
import platform.posix.bind
import platform.posix.close
import platform.posix.freeaddrinfo
import platform.posix.getaddrinfo
import platform.posix.getsockname
import platform.posix.listen
import platform.posix.memset
import platform.posix.pthread_mutex_init
import platform.posix.pthread_mutex_lock
import platform.posix.pthread_mutex_unlock
import platform.posix.pthread_mutex_t
import platform.posix.pthread_mutexattr_destroy
import platform.posix.pthread_mutexattr_init
import platform.posix.pthread_mutexattr_settype
import platform.posix.pthread_mutexattr_t
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.shutdown
import platform.posix.sockaddr
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.usleep
import kotlin.concurrent.AtomicInt
import kotlin.concurrent.Volatile
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.CName
import kotlin.native.concurrent.ObsoleteWorkersApi
import kotlin.native.concurrent.Worker

/** HarmonyOS 端启用共享校园 VPN 隧道（POSIX 回环代理 + ArkTS NetworkKit TLSSocket 桥接）。 */
actual val isSharedVpnPlatformEnabled: Boolean = true

private object OhosVpnEventBridge {
    @Volatile
    var onNetworkChanged: (() -> Unit)? = null

    @Volatile
    var onAppForeground: (() -> Unit)? = null
}

@CName("nanxin_vpn_network_changed")
fun nanxinVpnNetworkChanged() {
    OhosVpnEventBridge.onNetworkChanged?.invoke()
}

@CName("nanxin_vpn_app_foreground")
fun nanxinVpnAppForeground() {
    OhosVpnEventBridge.onAppForeground?.invoke()
}

actual fun setPlatformNetworkChangeListener(listener: (() -> Unit)?) {
    OhosVpnEventBridge.onNetworkChanged = listener
}

actual fun setPlatformAppForegroundListener(listener: (() -> Unit)?) {
    OhosVpnEventBridge.onAppForeground = listener
}

actual class VpnBlockingLock actual constructor() {
    private val mutex = nativeHeap.alloc<pthread_mutex_t>()

    init {
        memScoped {
            val attr = alloc<pthread_mutexattr_t>()
            pthread_mutexattr_init(attr.ptr)
            pthread_mutexattr_settype(attr.ptr, PTHREAD_MUTEX_RECURSIVE)
            pthread_mutex_init(mutex.ptr, attr.ptr)
            pthread_mutexattr_destroy(attr.ptr)
        }
    }

    actual fun lock() {
        pthread_mutex_lock(mutex.ptr)
    }

    actual fun unlock() {
        pthread_mutex_unlock(mutex.ptr)
    }
}

private class OhosVpnTlsSocket(private val handle: Int) : VpnTlsSocket {
    private val closed = AtomicInt(0)

    override fun read(buffer: ByteArray): Int {
        if (closed.value != 0) return -1
        return OhosNativeBridge.vpnTlsRead(handle, buffer)
    }

    override fun write(data: ByteArray): Boolean {
        if (closed.value != 0) return false
        return OhosNativeBridge.vpnTlsWrite(handle, data)
    }

    override fun close() {
        if (closed.compareAndSet(0, 1)) {
            OhosNativeBridge.vpnTlsClose(handle)
        }
    }
}

private class OhosLoopbackClient(private val fd: Int) : VpnLoopbackClient {
    private val closed = AtomicInt(0)

    override fun read(maxBytes: Int): ByteArray {
        if (closed.value != 0 || maxBytes <= 0) return ByteArray(0)
        val buf = ByteArray(maxBytes)
        val count = buf.usePinned { pinned ->
            recv(fd, pinned.addressOf(0), maxBytes.convert(), 0).toInt()
        }
        return if (count <= 0) ByteArray(0) else buf.copyOf(count)
    }

    override fun write(data: ByteArray): Boolean {
        if (closed.value != 0) return false
        if (data.isEmpty()) return true
        var offset = 0
        return data.usePinned { pinned ->
            while (offset < data.size) {
                val sent = send(
                    fd,
                    pinned.addressOf(offset),
                    (data.size - offset).convert(),
                    MSG_NOSIGNAL,
                ).toInt()
                if (sent <= 0) return@usePinned false
                offset += sent
            }
            true
        }
    }

    override fun close() {
        if (closed.compareAndSet(0, 1)) {
            shutdown(fd, SHUT_RDWR)
            close(fd)
        }
    }
}

private class OhosLoopbackListener(
    private val fd: Int,
    override val port: Int,
) : VpnLoopbackListener {
    private val closed = AtomicInt(0)

    override fun accept(): VpnLoopbackClient? {
        if (closed.value != 0) return null
        val clientFd = accept(fd, null, null)
        return if (clientFd >= 0) OhosLoopbackClient(clientFd) else null
    }

    override fun close() {
        if (closed.compareAndSet(0, 1)) {
            shutdown(fd, SHUT_RDWR)
            close(fd)
        }
    }
}

actual fun connectVpnTlsSocket(host: String, port: Int, connectTimeoutMs: Int): VpnTlsSocket {
    val handle = OhosNativeBridge.vpnTlsConnect(host, port, connectTimeoutMs)
    if (handle <= 0) {
        throw VpnSocketException("HarmonyOS TLS 连接失败：$host:$port")
    }
    return OhosVpnTlsSocket(handle)
}

actual fun openVpnLoopbackListener(): VpnLoopbackListener = memScoped {
    val fd = socket(AF_INET, SOCK_STREAM, 0)
    if (fd < 0) throw VpnSocketException("无法创建本地代理 socket")
    val opt = alloc<IntVar>().apply { value = 1 }
    setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, opt.ptr, sizeOf<IntVar>().convert())

    val addr = alloc<sockaddr_in>()
    memset(addr.ptr, 0, sizeOf<sockaddr_in>().convert())
    addr.sin_family = AF_INET.convert()
    addr.sin_port = 0u
    addr.sin_addr.s_addr = htonlLoopback()

    if (bind(fd, addr.ptr.reinterpret<sockaddr>(), sizeOf<sockaddr_in>().convert()) != 0) {
        close(fd)
        throw VpnSocketException("无法绑定 127.0.0.1 代理端口")
    }
    if (listen(fd, 64) != 0) {
        close(fd)
        throw VpnSocketException("无法监听本地代理端口")
    }
    val boundAddr = alloc<sockaddr_in>()
    val boundLen = alloc<UIntVar>().apply { value = sizeOf<sockaddr_in>().convert() }
    if (getsockname(fd, boundAddr.ptr.reinterpret<sockaddr>(), boundLen.ptr) != 0) {
        close(fd)
        throw VpnSocketException("无法读取本地代理端口")
    }
    val port = ntohsPort(boundAddr.sin_port)
    OhosLoopbackListener(fd, port)
}

private fun htonlLoopback(): UInt {
    val v = INADDR_LOOPBACK.toUInt()
    return ((v and 0xFFu) shl 24) or
        (((v shr 8) and 0xFFu) shl 16) or
        (((v shr 16) and 0xFFu) shl 8) or
        ((v shr 24) and 0xFFu)
}

private fun ntohsPort(netPort: UShort): Int {
    val v = netPort.toInt() and 0xFFFF
    return ((v and 0xFF) shl 8) or ((v shr 8) and 0xFF)
}

actual fun resolveVpnIpv4(host: String): String? {
    parseIpv4(host)?.let { return it }
    return memScoped {
        val hints = alloc<addrinfo>()
        memset(hints.ptr, 0, sizeOf<addrinfo>().convert())
        hints.ai_family = AF_INET
        hints.ai_socktype = SOCK_STREAM
        val resPtr = alloc<CPointerVar<addrinfo>>()
        if (getaddrinfo(host.cstr.ptr, null, hints.ptr, resPtr.ptr) != 0) {
            return@memScoped null
        }
        try {
            val first = resPtr.value?.pointed ?: return@memScoped null
            val sin = first.ai_addr?.reinterpret<sockaddr_in>()?.pointed ?: return@memScoped null
            val bytes = sin.sin_addr.ptr.reinterpret<UByteVar>()
            "${bytes[0]}.${bytes[1]}.${bytes[2]}.${bytes[3]}"
        } finally {
            resPtr.value?.let { freeaddrinfo(it) }
        }
    }
}

actual fun spawnVpnThread(name: String, block: () -> Unit) {
    val worker = Worker.start(name = name)
    worker.executeAfter(0L) {
        try {
            block()
        } finally {
            worker.requestTermination(processScheduledJobs = false)
        }
    }
}

actual fun sleepVpn(ms: Long) {
    var remaining = ms
    while (remaining > 0L) {
        val chunk = minOf(remaining, 1000L)
        usleep((chunk * 1000L).convert())
        remaining -= chunk
    }
}
