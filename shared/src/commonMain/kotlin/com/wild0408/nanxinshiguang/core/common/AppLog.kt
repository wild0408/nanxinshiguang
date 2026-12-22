package com.wild0408.nanxinshiguang.core.common

import kotlin.concurrent.Volatile

enum class AppLogLevel { VERBOSE, DEBUG, INFO, WARN, ERROR }

fun interface AppLogSink {
    fun log(level: AppLogLevel, tag: String, message: String, throwable: Throwable?)
}

/**
 * 跨平台统一日志外观（Bridge 模式）。
 *
 * 宿主（Android `AppLogAndroidBridge` / iOS / 鸿蒙）在启动期调用 [install] 注入平台日志输出器；
 * 未注入时（例如纯 JVM 单元测试）默认静默无操作，不依赖 Android Logcat stub。
 *
 * 约定：日志内容不得包含账号、密码、Cookie、Token、Passkey 或学生个人信息。
 */
object AppLog {
    @Volatile
    private var debugEnabled: Boolean = false

    @Volatile
    private var sink: AppLogSink? = null

    fun install(debugEnabled: Boolean, sink: AppLogSink) {
        this.debugEnabled = debugEnabled
        this.sink = sink
    }

    fun reset() {
        debugEnabled = false
        sink = null
    }

    fun v(tag: String, message: String, throwable: Throwable? = null) {
        if (!debugEnabled) return
        emit(AppLogLevel.VERBOSE, tag, message, throwable)
    }

    fun d(tag: String, message: String, throwable: Throwable? = null) {
        if (!debugEnabled) return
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
        val currentSink = sink ?: return
        runCatching { currentSink.log(level, tag, message, throwable) }
    }
}
