package com.wild0408.nanxinshiguang.core.ui.components

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast

/**
 * Android Toast 桥接器：在 `MyApplication.onCreate()` 挂载至 `:ui-shared` 的 [ToastManager]。
 */
object AndroidToastBridge {
    fun install(context: Context) {
        val appContext = context.applicationContext
        val mainHandler = Handler(Looper.getMainLooper())
        ToastManager.install { message ->
            if (Looper.myLooper() == Looper.getMainLooper()) {
                Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
            } else {
                mainHandler.post {
                    Toast.makeText(appContext, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
