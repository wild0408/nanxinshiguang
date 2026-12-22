package com.wild0408.nanxinshiguang.core.common

import android.util.Log
import com.wild0408.nanxinshiguang.BuildConfig

/**
 * Android Logcat 日志桥接器：在 `MyApplication.onCreate()` 挂载至 `:shared` 的 [AppLog]。
 */
object AppLogAndroidBridge {
    fun install() {
        AppLog.install(debugEnabled = BuildConfig.DEBUG) { level, tag, message, throwable ->
            when (level) {
                AppLogLevel.VERBOSE -> if (throwable != null) Log.v(tag, message, throwable) else Log.v(tag, message)
                AppLogLevel.DEBUG -> if (throwable != null) Log.d(tag, message, throwable) else Log.d(tag, message)
                AppLogLevel.INFO -> if (throwable != null) Log.i(tag, message, throwable) else Log.i(tag, message)
                AppLogLevel.WARN -> if (throwable != null) Log.w(tag, message, throwable) else Log.w(tag, message)
                AppLogLevel.ERROR -> if (throwable != null) Log.e(tag, message, throwable) else Log.e(tag, message)
            }
        }
    }
}
