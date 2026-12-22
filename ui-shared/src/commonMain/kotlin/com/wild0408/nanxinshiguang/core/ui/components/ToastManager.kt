package com.wild0408.nanxinshiguang.core.ui.components

import kotlin.concurrent.Volatile

/**
 * 跨平台 Toast 管理器（Bridge 模式）：
 * Android / Desktop / iOS / 鸿蒙宿主在启动期调用 [install] 注入提示实现；
 * 未注入时安全忽略，不依赖 `android.widget.Toast`。
 */
object ToastManager {
    @Volatile
    private var handler: ((String) -> Unit)? = null

    fun install(handler: (String) -> Unit) {
        this.handler = handler
    }

    fun reset() {
        this.handler = null
    }

    fun show(message: String) {
        if (message.isNotBlank()) {
            handler?.invoke(message)
        }
    }
}
