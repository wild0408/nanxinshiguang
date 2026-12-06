package com.wild0408.nanxinshiguang.core.common

import android.util.Log
import com.wild0408.nanxinshiguang.BuildConfig

/**
 * 统一日志出口。
 *
 * 所有生产代码通过本外观输出结构化 logcat 日志，便于统一控制级别、Debug 开关与脱敏。
 * 底层调用通过 [runCatching] 保护，确保在纯 JVM 单元测试环境下不会因 Android stub 抛异常。
 *
 * 约定：日志内容不得包含账号、密码、Cookie、Token、Passkey 或学生个人信息。
 */
object AppLog {
    fun v(tag: String, message: String, throwable: Throwable? = null) {
        if (!BuildConfig.DEBUG) return
        emit(AppLogLevel.VERBOSE, tag, message, throwable)
    }

    fun d(tag: String, message: String, throwable: Throwable? = null) {
        if (!BuildConfig.DEBUG) return
        emit(AppLogLevel.DEBUG, tag, message, throwable)
    }

    fun i(tag: String, message: String, throwable: Throwable? = null) {
        emit(AppLogLevel.INFO, tag, message, throwable)
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        emit(AppLogLevel.WARN, tag, message, throwable)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        emit(AppLogLevel.ERROR, tag, message, throwable)
    }

    private fun emit(level: AppLogLevel, tag: String, message: String, throwable: Throwable?) {
        runCatching {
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

enum class AppLogLevel { VERBOSE, DEBUG, INFO, WARN, ERROR }
