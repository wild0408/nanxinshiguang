package com.wild0408.nanxinshiguang.core.common

import android.content.Context
import androidx.annotation.StringRes

/**
 * 为非 Composable 业务层（Repository / ViewModel / Tool）提供 Android 原生字符串访问。
 * 单元测试环境下未调用 [init] 时安全降级为空字符串或占位文本，避免 NPE。
 */
object AppStrings {
    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun get(@StringRes resId: Int, vararg args: Any): String {
        val ctx = appContext ?: return ""
        return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
    }
}
