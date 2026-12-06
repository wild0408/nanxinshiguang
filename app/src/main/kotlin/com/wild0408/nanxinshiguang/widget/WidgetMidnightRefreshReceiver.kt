package com.wild0408.nanxinshiguang.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.wild0408.nanxinshiguang.core.common.AppLog
import androidx.core.content.getSystemService
import com.wild0408.nanxinshiguang.core.sync.WidgetDataSynchronizer
import com.wild0408.nanxinshiguang.service.notification.NotificationIds
import com.wild0408.nanxinshiguang.widget.bulletin.BulletinWidgetUpdateHelper
import com.wild0408.nanxinshiguang.widget.electricity.ElectricityWidgetUpdateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 桌面小组件跨日零点保活刷新接收器。
 *
 * 解决小米 / OPPO / vivo / 华为夜间睡眠待机冻结 WorkManager 导致次日清晨小组件停留在“昨天课表”的问题：
 * - 每天本地时间 00:00:05 触发一次轻量刷新，重建 Widget 当日缓存并刷新全部已添加的课表/电费/公告小组件；
 * - 执行完毕后自动续排下一天零点闹钟；桌面移除全部小组件后自动注销，零后台残留。
 */
class WidgetMidnightRefreshReceiver : BroadcastReceiver(), KoinComponent {

    private val widgetDataSynchronizer: WidgetDataSynchronizer by inject()

    companion object {
        private const val TAG = "WidgetMidnightRefresh"
        const val ACTION_MIDNIGHT_WIDGET_REFRESH =
            "com.wild0408.nanxinshiguang.ACTION_MIDNIGHT_WIDGET_REFRESH"

        /**
         * 计算下一次跨日刷新时间戳（次日 00:00:05，避免与 00:00:00 系统整点广播拥挤）。
         */
        internal fun computeNextMidnightTriggerMillis(
            now: LocalDateTime = LocalDateTime.now(),
            zoneId: ZoneId = ZoneId.systemDefault(),
        ): Long {
            val nextMidnight = LocalDateTime.of(now.toLocalDate().plusDays(1), LocalTime.of(0, 0, 5))
            return nextMidnight.atZone(zoneId).toInstant().toEpochMilli()
        }

        fun scheduleNextMidnight(context: Context) {
            val appContext = context.applicationContext
            if (!WorkManagerHelper.hasAnyActiveWidgets(appContext)) {
                cancelMidnight(appContext)
                return
            }
            val alarmManager = appContext.getSystemService<AlarmManager>() ?: return
            val triggerAt = computeNextMidnightTriggerMillis()
            val pi = buildPendingIntent(appContext, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                ?: return

            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
                AppLog.d(TAG, "已调度跨日小组件保活刷新闹钟: ${LocalDate.now().plusDays(1)} 00:00:05")
            }.onFailure {
                AppLog.w(TAG, "调度跨日小组件刷新闹钟失败", it)
            }
        }

        fun cancelMidnight(context: Context) {
            val appContext = context.applicationContext
            val alarmManager = appContext.getSystemService<AlarmManager>() ?: return
            val pi = buildPendingIntent(appContext, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?: return
            runCatching {
                alarmManager.cancel(pi)
                pi.cancel()
                AppLog.d(TAG, "已注销跨日小组件保活刷新闹钟")
            }
        }

        private fun buildPendingIntent(context: Context, flags: Int): PendingIntent? {
            val intent = Intent(context, WidgetMidnightRefreshReceiver::class.java).apply {
                action = ACTION_MIDNIGHT_WIDGET_REFRESH
            }
            return PendingIntent.getBroadcast(
                context,
                NotificationIds.ALARM_WIDGET_MIDNIGHT,
                intent,
                flags,
            )
        }
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context?.applicationContext ?: return
        if (intent?.action != ACTION_MIDNIGHT_WIDGET_REFRESH) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(9_000L) {
                    if (WorkManagerHelper.hasAnyActiveWidgets(ctx)) {
                        widgetDataSynchronizer.syncNow()
                        updateAllWidgets(ctx, WidgetUpdateReason.DAY_CHANGED)
                        ElectricityWidgetUpdateHelper.updateWidgets(ctx)
                        BulletinWidgetUpdateHelper.updateWidgets(ctx, allowBackgroundFetch = false)
                        scheduleNextMidnight(ctx)
                    } else {
                        cancelMidnight(ctx)
                    }
                }
            } catch (e: Exception) {
                AppLog.e(TAG, "跨日小组件保活刷新执行异常", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
