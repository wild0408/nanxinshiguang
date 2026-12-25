package com.wild0408.nanxinshiguang.core.ui.platform

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.CName

/**
 * 鸿蒙应用内附件预览桥接协调器（`@kit.PreviewKit` `filePreview`）：
 * 仅允许同时发起一个预览请求，回调按请求 ID 精确匹配。
 */
internal object OhosPreviewBridge {
    private var requestId = 0
    private var pending: ((Boolean) -> Unit)? = null

    fun start(name: String, mimeType: String?, data: ByteArray, onResult: (Boolean) -> Unit): Boolean {
        if (pending != null || data.isEmpty()) return false
        pending = onResult
        val started = OhosNativeBridge.previewFile(++requestId, name, mimeType.orEmpty(), data)
        if (!started) pending = null
        return started
    }

    fun complete(id: Int, ok: Boolean) {
        if (id != requestId) return
        val callback = pending ?: return
        pending = null
        callback(ok)
    }
}

@OptIn(ExperimentalNativeApi::class)
@CName("nanxin_preview_result")
fun nanxinPreviewResult(id: Int, ok: Int) {
    OhosPreviewBridge.complete(id, ok != 0)
}
