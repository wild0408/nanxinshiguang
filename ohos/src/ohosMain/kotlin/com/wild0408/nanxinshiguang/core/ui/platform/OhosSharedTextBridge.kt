package com.wild0408.nanxinshiguang.core.ui.platform

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.CName

/**
 * 鸿蒙 Share Kit 入站纯文本分发桥（用于接收从系统「信息」等应用分享到南信时光的取件短信）。
 *
 * 在 Compose 根组件尚未挂载前收到的分享文本会暂存到 [pending]，监听注册后立即按序回放。
 */
internal object OhosSharedTextBridge {
    private val pending = mutableListOf<String>()
    private var listener: ((String) -> Unit)? = null

    fun deliver(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val current = listener
        if (current != null) {
            current(trimmed)
        } else {
            pending += trimmed
        }
    }

    fun register(onText: (String) -> Unit): () -> Unit {
        listener = onText
        if (pending.isNotEmpty()) {
            val queued = pending.toList()
            pending.clear()
            queued.forEach(onText)
        }
        return {
            if (listener === onText) {
                listener = null
            }
        }
    }
}

@OptIn(ExperimentalNativeApi::class, ExperimentalForeignApi::class)
@CName("nanxin_deliver_shared_text")
fun nanxinDeliverSharedText(text: CPointer<ByteVar>?) {
    val value = text?.toKString().orEmpty()
    if (value.isNotBlank()) {
        OhosSharedTextBridge.deliver(value)
    }
}
