package com.wild0408.nanxinshiguang.service.notification

import android.content.Context
import com.wild0408.nanxinshiguang.core.common.AppLog
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.core.sync.WidgetDataSynchronizer
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.service.CourseNotificationWorker
import com.wild0408.nanxinshiguang.service.DndSchedulerWorker
import org.koin.android.annotation.KoinWorker
import java.util.concurrent.TimeUnit

/**
 * 定时维护与重启恢复 Worker。
 *
 * 解决两个可靠性缺口：
 * 1. 课程提醒与 DND 闹钟每次只排未来 7 天，通过每日周期维护防止长期未打开 App 导致断档；
 * 2. 手机重启、升级覆盖、时区/时间变更、精确闹钟授权变更后，统一重建未来 7 天课程数据与全部闹钟。
 */
@KoinWorker
class ScheduleMaintenanceWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val widgetDataSynchronizer: WidgetDataSynchronizer,
    private val bulletinRepository: BulletinRepository,
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "ScheduleMaintenance"
        const val PERIODIC_WORK_NAME = "schedule_notification_daily_maintenance"
        const val IMMEDIATE_WORK_NAME = "schedule_notification_immediate_reschedule"

        /**
         * 确保每日一次的续排维护任务存在（采用 KEEP，不重置既有计时）。
         */
        fun ensurePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<ScheduleMaintenanceWorker>(
                24,
                TimeUnit.HOURS,
            ).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        /**
         * 立即执行一次全量同步与闹钟/公告恢复（用于开机、升级、改时间/时区等场景）。
         */
        fun enqueueImmediate(context: Context) {
            val request = OneTimeWorkRequestBuilder<ScheduleMaintenanceWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }

    override suspend fun doWork(): Result {
        return runCatching {
            NotificationChannels.ensureAll(applicationContext)
            // 先刷新未来 7 天课程缓存（Widget DB），再显式重排课程提醒与上课自动模式闹钟
            widgetDataSynchronizer.syncNow()

            val courseRequest = OneTimeWorkRequestBuilder<CourseNotificationWorker>().build()
            WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                "CourseNotificationWorker_Sync_Update",
                ExistingWorkPolicy.REPLACE,
                courseRequest,
            )
            DndSchedulerWorker.enqueueWork(applicationContext)

            // 冷启动后台维护前必须先加载本地公告订阅配置，避免默认值误取消周期巡检
            bulletinRepository.ensureLoaded()
            // 保持公告订阅定时任务与本地配置一致（KEEP 不重置已有倒计时）
            BulletinNotificationScheduler.syncSchedule(
                context = applicationContext,
                config = bulletinRepository.subscription.value,
                policy = ExistingPeriodicWorkPolicy.KEEP,
            )
            AppLog.i(TAG, "每日维护/重启恢复任务执行完成")
            Result.success()
        }.getOrElse { err ->
            AppLog.e(TAG, "调度维护任务执行失败", err)
            Result.retry()
        }
    }
}
