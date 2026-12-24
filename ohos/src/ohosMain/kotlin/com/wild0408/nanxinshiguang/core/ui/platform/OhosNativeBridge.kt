package com.wild0408.nanxinshiguang.core.ui.platform

import com.wild0408.nanxinshiguang.core.ui.platform.bridge.nanxin_bridge_copy_text
import com.wild0408.nanxinshiguang.core.ui.platform.bridge.nanxin_bridge_haptic
import com.wild0408.nanxinshiguang.core.ui.platform.bridge.nanxin_bridge_open_url
import com.wild0408.nanxinshiguang.core.ui.platform.bridge.nanxin_bridge_show_toast
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped

/**
 * 动态解析 ohosApp 宿主 `napi_init.cpp` 导出的 C 桥接函数。
 *
 * `libkn.so` 与 `libentry.so` 分属独立构建，使用 `dlsym(RTLD_DEFAULT, ...)` 在运行时解析，
 * 避免 Kotlin 共享库在链接阶段强依赖宿主可执行模块。宿主未安装桥接时全部安全降级为空操作。
 */
@OptIn(ExperimentalForeignApi::class)
internal object OhosNativeBridge {
    fun openUrl(url: String) {
        memScoped { nanxin_bridge_open_url(url.cstr.ptr) }
    }

    fun copyText(label: String, text: String) {
        memScoped { nanxin_bridge_copy_text(label.cstr.ptr, text.cstr.ptr) }
    }

    fun showToast(message: String) {
        memScoped { nanxin_bridge_show_toast(message.cstr.ptr) }
    }

    fun performHaptic(kind: String) {
        memScoped { nanxin_bridge_haptic(kind.cstr.ptr) }
    }
}
