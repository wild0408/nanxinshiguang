package com.wild0408.nanxinshiguang.core.ui.platform

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cstr
import kotlinx.cinterop.invoke
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.reinterpret
import platform.dlfcn.RTLD_NOW
import platform.dlfcn.dlopen
import platform.dlfcn.dlsym

/**
 * 动态解析 `ohosApp` 宿主 `libentry.so` 通过 NAPI 导出的 C 桥接函数。
 *
 * `libkn.so` 与 `libentry.so` 独立构建：在运行时 dlopen 宿主库后 dlsym 解析，
 * 避免 libkn.so 链接阶段依赖宿主符号；宿主未安装桥接时安全降级为空操作。
 */
@OptIn(ExperimentalForeignApi::class)
internal object OhosNativeBridge {
    private val entryHandle: COpaquePointer? by lazy {
        memScoped { dlopen("libentry.so".cstr.ptr, RTLD_NOW) }
    }

    private fun sym(name: String): COpaquePointer? {
        val handle = entryHandle
        if (handle != null) {
            memScoped {
                val resolved = dlsym(handle, name.cstr.ptr)
                if (resolved != null) return resolved
            }
        }
        return memScoped { dlsym(null, name.cstr.ptr) }
    }

    private val openUrlFn: CPointer<CFunction<(CPointer<ByteVar>?) -> Unit>>? by lazy {
        sym("nanxin_bridge_open_url")?.reinterpret()
    }
    private val copyTextFn: CPointer<CFunction<(CPointer<ByteVar>?, CPointer<ByteVar>?) -> Unit>>? by lazy {
        sym("nanxin_bridge_copy_text")?.reinterpret()
    }
    private val shareTextFn: CPointer<CFunction<(CPointer<ByteVar>?, CPointer<ByteVar>?) -> Unit>>? by lazy {
        sym("nanxin_bridge_share_text")?.reinterpret()
    }
    private val showToastFn: CPointer<CFunction<(CPointer<ByteVar>?) -> Unit>>? by lazy {
        sym("nanxin_bridge_show_toast")?.reinterpret()
    }
    private val hapticFn: CPointer<CFunction<(CPointer<ByteVar>?) -> Unit>>? by lazy {
        sym("nanxin_bridge_haptic")?.reinterpret()
    }
    private val scanQrCodeFn: CPointer<CFunction<() -> Int>>? by lazy {
        sym("nanxin_bridge_scan_qr_code")?.reinterpret()
    }

    private val fileFn: CPointer<CFunction<(Int, CPointer<ByteVar>?, CPointer<ByteVar>?, Int) -> Int>>? by lazy {
        sym("nanxin_bridge_file")?.reinterpret()
    }
    private val previewFileFn: CPointer<CFunction<(Int, CPointer<ByteVar>?, CPointer<ByteVar>?, CPointer<ByteVar>?, Int) -> Int>>? by lazy {
        sym("nanxin_bridge_preview_file")?.reinterpret()
    }
    private val startLocationFn: CPointer<CFunction<() -> Int>>? by lazy {
        sym("nanxin_bridge_start_location")?.reinterpret()
    }
    private val stopLocationFn: CPointer<CFunction<() -> Unit>>? by lazy {
        sym("nanxin_bridge_stop_location")?.reinterpret()
    }
    private val checkNotificationPermissionFn: CPointer<CFunction<(Int) -> Int>>? by lazy {
        sym("nanxin_bridge_check_notification_permission")?.reinterpret()
    }
    private val requestNotificationPermissionFn: CPointer<CFunction<(Int) -> Int>>? by lazy {
        sym("nanxin_bridge_request_notification_permission")?.reinterpret()
    }
    private val openNotificationSettingsFn: CPointer<CFunction<() -> Unit>>? by lazy {
        sym("nanxin_bridge_open_notification_settings")?.reinterpret()
    }
    private val sendLocalNotificationFn: CPointer<CFunction<(CPointer<ByteVar>?, CPointer<ByteVar>?) -> Int>>? by lazy {
        sym("nanxin_bridge_send_local_notification")?.reinterpret()
    }
    private val vpnTlsConnectFn: CPointer<CFunction<(CPointer<ByteVar>?, Int, Int) -> Int>>? by lazy {
        sym("nanxin_vpn_tls_connect")?.reinterpret()
    }
    private val vpnTlsReadFn: CPointer<CFunction<(Int, CPointer<ByteVar>?, Int) -> Int>>? by lazy {
        sym("nanxin_vpn_tls_read")?.reinterpret()
    }
    private val vpnTlsWriteFn: CPointer<CFunction<(Int, CPointer<ByteVar>?, Int) -> Int>>? by lazy {
        sym("nanxin_vpn_tls_write")?.reinterpret()
    }
    private val vpnTlsCloseFn: CPointer<CFunction<(Int) -> Unit>>? by lazy {
        sym("nanxin_vpn_tls_close")?.reinterpret()
    }
    private val hilogFn: CPointer<CFunction<(Int, CPointer<ByteVar>?, CPointer<ByteVar>?) -> Unit>>? by lazy {
        sym("nanxin_hilog")?.reinterpret()
    }

    fun file(id: Int, name: String?, data: ByteArray?): Boolean {
        val fn = fileFn ?: return false
        if (name == null || data == null) return fn.invoke(id, null, null, 0) != 0
        return memScoped {
            data.usePinned { pinned ->
                fn.invoke(id, name.cstr.ptr, if (data.isEmpty()) null else pinned.addressOf(0), data.size) != 0
            }
        }
    }

    fun openUrl(url: String) {
        val fn = openUrlFn ?: return
        memScoped { fn.invoke(url.cstr.ptr) }
    }

    fun copyText(label: String, text: String) {
        val fn = copyTextFn ?: return
        memScoped { fn.invoke(label.cstr.ptr, text.cstr.ptr) }
    }

    fun shareText(text: String, title: String?) {
        val fn = shareTextFn ?: return
        memScoped { fn.invoke(text.cstr.ptr, (title ?: "").cstr.ptr) }
    }

    fun previewFile(id: Int, name: String, mimeType: String, data: ByteArray): Boolean {
        val fn = previewFileFn ?: return false
        if (data.isEmpty()) return false
        return memScoped {
            data.usePinned { pinned ->
                fn.invoke(id, name.cstr.ptr, mimeType.cstr.ptr, pinned.addressOf(0), data.size) != 0
            }
        }
    }

    fun startLocation(): Boolean {
        val fn = startLocationFn ?: return false
        return fn.invoke() != 0
    }

    fun stopLocation() {
        stopLocationFn?.invoke()
    }

    fun checkNotificationPermission(id: Int): Boolean {
        val fn = checkNotificationPermissionFn ?: return false
        return fn.invoke(id) != 0
    }

    fun requestNotificationPermission(id: Int): Boolean {
        val fn = requestNotificationPermissionFn ?: return false
        return fn.invoke(id) != 0
    }

    fun openNotificationSettings() {
        openNotificationSettingsFn?.invoke()
    }

    fun sendLocalNotification(title: String, body: String): Boolean {
        val fn = sendLocalNotificationFn ?: return false
        return memScoped { fn.invoke(title.cstr.ptr, body.cstr.ptr) != 0 }
    }

    fun vpnTlsConnect(host: String, port: Int, timeoutMs: Int): Int {
        val fn = vpnTlsConnectFn ?: return 0
        return memScoped { fn.invoke(host.cstr.ptr, port, timeoutMs) }
    }

    fun vpnTlsRead(handle: Int, buffer: ByteArray): Int {
        val fn = vpnTlsReadFn ?: return -1
        if (buffer.isEmpty()) return 0
        return buffer.usePinned { pinned ->
            fn.invoke(handle, pinned.addressOf(0), buffer.size)
        }
    }

    fun vpnTlsWrite(handle: Int, data: ByteArray): Boolean {
        val fn = vpnTlsWriteFn ?: return false
        if (data.isEmpty()) return true
        return data.usePinned { pinned ->
            fn.invoke(handle, pinned.addressOf(0), data.size) != 0
        }
    }

    fun vpnTlsClose(handle: Int) {
        vpnTlsCloseFn?.invoke(handle)
    }

    fun hilog(level: Int, tag: String, message: String) {
        val fn = hilogFn ?: return
        memScoped { fn.invoke(level, tag.cstr.ptr, message.cstr.ptr) }
    }

    fun showToast(message: String) {
        val fn = showToastFn ?: return
        memScoped { fn.invoke(message.cstr.ptr) }
    }

    fun performHaptic(kind: String) {
        val fn = hapticFn ?: return
        memScoped { fn.invoke(kind.cstr.ptr) }
    }

    fun scanQrCode(): Boolean {
        val fn = scanQrCodeFn ?: return false
        return fn.invoke() != 0
    }
}
