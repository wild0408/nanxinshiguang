package com.wild0408.nanxinshiguang.core.sync

import android.content.Context
import com.wild0408.nanxinshiguang.core.common.AppLog
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.wild0408.nanxinshiguang.core.common.ScheduleWidgetRefreshReason
import com.wild0408.nanxinshiguang.core.common.WidgetRefreshTrigger
import com.wild0408.nanxinshiguang.feature.settings.data.StyleSettingsRepository
import com.wild0408.nanxinshiguang.service.CourseNotificationWorker
import com.wild0408.nanxinshiguang.service.DndSchedulerWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import org.koin.core.annotation.Single

/**
 * 平台层同步管理器（Android 端）。
 * 仅负责响应共享层 (KMP) 的同步完成信号与 Android 本地样式更新，执行系统 Widget 刷新及 WorkManager 调度。
 */
@Single(createdAtStart = true)
class SyncManager(
    private val appContext: Context,
    private val widgetDataSynchronizer: WidgetDataSynchronizer,
    private val styleSettingsRepository: StyleSettingsRepository,
    private val widgetRefreshTrigger: WidgetRefreshTrigger,
) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    init {
        // 1. 监听 KMP 共享层的同步完成信号（包含了课表变更与通知/自动化设置变更）
        widgetDataSynchronizer.syncCompletedFlow
            .onEach {
                AppLog.d("SyncManager", "收到共享层同步完成通知，正在调度 Worker 任务及刷新小组件...")
                triggerNotificationWorker()
                DndSchedulerWorker.enqueueWork(appContext)
                widgetRefreshTrigger.refreshScheduleWidgets(ScheduleWidgetRefreshReason.COURSE_CHANGED)
            }
            .launchIn(scope)

        // 2. 监听 Android 端专属的样式更新事件
        styleSettingsRepository.styleUpdatedFlow
            .onEach {
                AppLog.d("SyncManager", "收到样式更改通知，正在刷新小组件...")
                widgetRefreshTrigger.refreshScheduleWidgets(ScheduleWidgetRefreshReason.MANUAL)
            }
            .launchIn(scope)

        AppLog.d("SyncManager", "Android 平台同步调度器初始化完毕。")
    }

    private fun triggerNotificationWorker() {
        val workRequest = OneTimeWorkRequestBuilder<CourseNotificationWorker>().build()
        WorkManager.getInstance(appContext).enqueueUniqueWork(
            "CourseNotificationWorker_Sync_Update",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
    }
}