package com.wild0408.nanxinshiguang.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 全部桌面小组件 Provider 的公共基类：
 * 1. 统一使用 goAsync() + IO 协程保护广播执行，避免系统提前回收进程；
 * 2. 统一在 onEnabled() 注册周期刷新；
 * 3. 在 onDisabled() 进行全局 6 类小组件实例计数检查，仅当桌面全部移除时才取消周期任务；
 * 4. 响应桌面拖拽缩放事件（onAppWidgetOptionsChanged）。
 */
abstract class BaseWidgetProvider : AppWidgetProvider() {

    protected open val logTag: String
        get() = javaClass.simpleName

    protected fun runAsyncBroadcast(
        timeoutMs: Long = 8_000L,
        block: suspend () -> Unit,
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(timeoutMs) {
                    block()
                }
            } catch (e: Exception) {
                AppLog.e(logTag, "小组件广播任务执行失败", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val appContext = context.applicationContext
        runAsyncBroadcast {
            onWidgetUpdate(appContext, appWidgetManager, appWidgetIds)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val appContext = context.applicationContext
        runAsyncBroadcast {
            onWidgetUpdate(appContext, appWidgetManager, intArrayOf(appWidgetId))
            AppLog.d(logTag, "小组件尺寸变化后刷新，原因: ${WidgetUpdateReason.RESIZE}")
        }
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        val appContext = context.applicationContext
        WorkManagerHelper.schedulePeriodicWork(appContext)
        WidgetMidnightRefreshReceiver.scheduleNextMidnight(appContext)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        val appContext = context.applicationContext
        if (!WorkManagerHelper.hasAnyActiveWidgets(appContext)) {
            WorkManagerHelper.cancelAllWork(appContext)
            WidgetMidnightRefreshReceiver.cancelMidnight(appContext)
        }
    }

    protected abstract suspend fun onWidgetUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    )
}
