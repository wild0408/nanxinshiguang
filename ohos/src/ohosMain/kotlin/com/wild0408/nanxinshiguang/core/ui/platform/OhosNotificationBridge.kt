package com.wild0408.nanxinshiguang.core.ui.platform

import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.CName

/**
 * 鸿蒙通知权限桥接协调器（`@kit.NotificationKit` `notificationManager`）：
 * 支持并发发起多次查询/授权请求，按请求 ID 精确分发结果。
 */
internal object OhosNotificationBridge {
    private var nextId = 0
    private val pending = mutableMapOf<Int, (Boolean) -> Unit>()

    fun checkPermission(onResult: (Boolean) -> Unit) {
        val id = ++nextId
        pending[id] = onResult
        val started = OhosNativeBridge.checkNotificationPermission(id)
        if (!started) {
            pending.remove(id)
            onResult(false)
        }
    }

    fun requestPermission(onResult: (Boolean) -> Unit) {
        val id = ++nextId
        pending[id] = onResult
        val started = OhosNativeBridge.requestNotificationPermission(id)
        if (!started) {
            pending.remove(id)
            onResult(false)
        }
    }

    fun complete(id: Int, granted: Boolean) {
        val callback = pending.remove(id) ?: return
        callback(granted)
    }
}

@OptIn(ExperimentalNativeApi::class)
@CName("nanxin_notification_permission_result")
fun nanxinNotificationPermissionResult(id: Int, granted: Int) {
    OhosNotificationBridge.complete(id, granted != 0)
}
