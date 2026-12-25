package com.wild0408.nanxinshiguang.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.wild0408.nanxinshiguang.core.common.AppLog
import androidx.core.content.getSystemService
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import com.wild0408.nanxinshiguang.service.notification.BulletinNotificationRenderer
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryStatus
import com.wild0408.nanxinshiguang.service.notification.NotificationIds
import com.wild0408.nanxinshiguang.service.notification.ScheduleRescheduleReceiver
import org.koin.android.annotation.KoinWorker
import java.util.concurrent.TimeUnit

object BulletinNotificationScheduler {
    const val WORK_NAME = "bulletin_subscription_check"
    const val IMMEDIATE_WORK_NAME = "bulletin_subscription_immediate_check"
    const val CHANNEL_ID = NotificationChannels.BULLETIN_SUBSCRIPTION
    const val ACTION_BULLETIN_WAKEUP = "com.wild0408.nanxinshiguang.ACTION_BULLETIN_WAKEUP"

    const val EXTRA_DESTINATION = "extra_destination"
    const val DESTINATION_BULLETIN = "bulletin"
    const val DESTINATION_BULLETIN_DETAIL = "bulletin_detail"
    const val EXTRA_BULLETIN_URL = "extra_bulletin_url"
    const val EXTRA_BULLETIN_TITLE = "extra_bulletin_title"
    const val EXTRA_BULLETIN_PUBLISHER = "extra_bulletin_publisher"
    const val EXTRA_BULLETIN_DATE = "extra_bulletin_date"
    const val EXTRA_BULLETIN_CATEGORY = "extra_bulletin_category"
    const val EXTRA_BULLETIN_ID = "extra_bulletin_id"

    /**
     * 同步后台公告巡检任务。
     *
     * @param policy 冷启动恢复时应传 [ExistingPeriodicWorkPolicy.KEEP] 避免重置既有计时；
     *               用户修改频率或开关时使用 [ExistingPeriodicWorkPolicy.UPDATE]。
     */
    fun syncSchedule(
        context: Context,
        config: BulletinSubscriptionConfig,
        policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.UPDATE,
    ) {
        val workManager = WorkManager.getInstance(context)
        if (!config.notifyEnabled || !config.hasRules) {
            workManager.cancelUniqueWork(WORK_NAME)
            cancelWakeupAlarm(context)
            return
        }
        val intervalMinutes = config.checkIntervalMinutes.coerceAtLeast(30).toLong()
        val request = PeriodicWorkRequestBuilder<BulletinSubscriptionWorker>(
            intervalMinutes,
            TimeUnit.MINUTES,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            policy,
            request,
        )
        scheduleWakeupAlarm(context, intervalMinutes)
    }

    /**
     * 为公告订阅额外排程一次 AlarmManager 唤醒兜底，防止 ColorOS 等国产 ROM
     * 在应用未打开时冻结 WorkManager/JobScheduler 导致周期巡检长期不执行。
     */
    fun scheduleWakeupAlarm(context: Context, intervalMinutes: Long) {
        val alarmManager = context.getSystemService<AlarmManager>() ?: return
        val triggerAtMillis = System.currentTimeMillis() + intervalMinutes.coerceAtLeast(30L) * 60_000L
        val pi = PendingIntent.getBroadcast(
            context,
            NotificationIds.ALARM_BULLETIN_WAKEUP,
            Intent(context, ScheduleRescheduleReceiver::class.java).apply {
                action = ACTION_BULLETIN_WAKEUP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        }
    }

    fun cancelWakeupAlarm(context: Context) {
        val alarmManager = context.getSystemService<AlarmManager>() ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            NotificationIds.ALARM_BULLETIN_WAKEUP,
            Intent(context, ScheduleRescheduleReceiver::class.java).apply {
                action = ACTION_BULLETIN_WAKEUP
            },
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        pi?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    /**
     * 立即执行一次公告订阅巡检（供用户在订阅页手动验证）。
     */
    fun enqueueImmediateCheck(context: Context) {
        val request = OneTimeWorkRequestBuilder<BulletinSubscriptionWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}

/**
 * 信息公告订阅后台定时巡检 Worker。
 */
@KoinWorker
class BulletinSubscriptionWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val repository: BulletinRepository,
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "BulletinSubWorker"
    }

    override suspend fun doWork(): Result {
        // 后台冷启动唤醒时必须先从磁盘恢复订阅配置，否则 subscription.value 为空默认值会被直接跳过
        repository.ensureLoaded()
        val config = repository.subscription.value
        if (!config.notifyEnabled || !config.hasRules) {
            AppLog.d(TAG, "跳过公告巡检: notifyEnabled=${config.notifyEnabled}, hasRules=${config.hasRules}")
            BulletinNotificationScheduler.cancelWakeupAlarm(applicationContext)
            return Result.success()
        }
        // 续排下次 AlarmManager 唤醒兜底
        BulletinNotificationScheduler.scheduleWakeupAlarm(
            applicationContext,
            config.checkIntervalMinutes.coerceAtLeast(30).toLong(),
        )

        return runCatching {
            val report = repository.fetchSubscribedFeedWithReport()
            if (report.fetchedCategoryIds.isEmpty() && report.failedCategoryIds.isNotEmpty()) {
                AppLog.w(TAG, "公告巡检全部拉取失败（可能校外且隧道不可用）: failed=${report.failedCategoryIds}")
                // 避免在离线/校外长时间无意义高频重试，交由下个周期继续巡检
                return@runCatching if (runAttemptCount < 2) Result.retry() else Result.success()
            }

            val baselineAbsorbedIds = repository.consumePendingBaselines(
                matchedItems = report.items,
                fetchedCategoryIds = report.fetchedCategoryIds,
            )
            val alreadyNotified = repository.getNotifiedIds()
            val alreadyRead = repository.readIds.value

            val freshItems = report.items.filter { item ->
                item.id !in baselineAbsorbedIds &&
                    item.id !in alreadyNotified &&
                    item.id !in alreadyRead
            }

            if (freshItems.isEmpty()) {
                AppLog.i(
                    TAG,
                    "公告巡检完成，无新公告: matched=${report.items.size}, baselineAbsorbed=${baselineAbsorbedIds.size}, failed=${report.failedCategoryIds.size}",
                )
                return@runCatching Result.success()
            }

            val deliveryStatus = BulletinNotificationRenderer.showNewBulletins(
                context = applicationContext,
                newItems = freshItems,
            )
            if (deliveryStatus == NotificationDeliveryStatus.READY) {
                repository.recordNotifiedIds(freshItems.map { it.id })
                AppLog.i(TAG, "公告提醒投递成功: delivered=${freshItems.size}, failedCats=${report.failedCategoryIds}")
            } else {
                AppLog.w(TAG, "公告提醒未投递，保留待推送状态: status=$deliveryStatus, pending=${freshItems.size}")
            }
            Result.success()
        }.getOrElse { err ->
            AppLog.e(TAG, "公告巡检异常: attempt=$runAttemptCount", err)
            if (runAttemptCount < 2) Result.retry() else Result.success()
        }
    }
}
