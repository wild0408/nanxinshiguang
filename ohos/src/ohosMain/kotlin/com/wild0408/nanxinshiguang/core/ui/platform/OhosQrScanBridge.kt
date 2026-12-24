package com.wild0408.nanxinshiguang.core.ui.platform

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlin.native.CName
import kotlin.experimental.ExperimentalNativeApi

/**
 * 鸿蒙相机扫码协调器：
 * - 共享层 `PlatformUiHost.scanQrCode` 调用 [begin]；
 * - ArkTS Scan Kit 扫码结束后通过 N-API `deliverQrResult` 调用导出函数
 *   `nanxin_qr_scan_result`，再分发回共享层回调。
 */
internal object OhosQrScanBridge {
    private var pendingCallback: ((String?) -> Unit)? = null

    fun begin(onResult: (String?) -> Unit): Boolean {
        // 同一时间只保留最新一次扫码请求；旧回调以取消处理，避免悬挂。
        pendingCallback?.invoke(null)
        pendingCallback = onResult
        val started = OhosNativeBridge.scanQrCode()
        if (!started) {
            if (pendingCallback === onResult) pendingCallback = null
            return false
        }
        return true
    }

    fun deliver(rawValue: String?) {
        val callback = pendingCallback
        pendingCallback = null
        callback?.invoke(rawValue)
    }
}

@OptIn(ExperimentalForeignApi::class, ExperimentalNativeApi::class)
@CName("nanxin_qr_scan_result")
fun nanxinQrScanResult(text: CPointer<ByteVar>?) {
    OhosQrScanBridge.deliver(text?.toKString())
}
