package com.wild0408.nanxinshiguang.core.ui.components

import android.content.Context
import android.widget.Toast
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private object AndroidToastHelper : KoinComponent {
    val context: Context by inject()
}

fun showPlatformToast(message: String) {
    Toast.makeText(
        AndroidToastHelper.context,
        message,
        Toast.LENGTH_SHORT
    ).show()
}

/**
 * 全局 Toast 管理器
 */
object ToastManager {
    fun show(message: String) {
        if (message.isNotBlank()) {
            showPlatformToast(message)
        }
    }
}
