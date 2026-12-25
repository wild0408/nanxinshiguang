package com.wild0408.nanxinshiguang.service.notification

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.widget.WidgetMidnightRefreshReceiver

/**
 * 系统事件恢复接收器：
 * 监听设备重启、应用覆盖安装、系统时间/时区修改、精确闹钟权限变化，
 * 立即排队重算未来 7 天课程提醒、自动勿扰闹钟并恢复公告订阅定时任务。
 */
class ScheduleRescheduleReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "ScheduleRescheduleRcvr"
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context ?: return
        val action = intent?.action ?: return
        if (action == BulletinNotificationScheduler.ACTION_BULLETIN_WAKEUP) {
            AppLog.i(TAG, "收到公告订阅定时唤醒闹钟，立即排队执行巡检")
            NotificationChannels.ensureAll(ctx)
            BulletinNotificationScheduler.enqueueImmediateCheck(ctx)
            return
        }
        val isSupported = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        if (!isSupported) return

        AppLog.i(TAG, "收到系统调度恢复事件: $action")
        NotificationChannels.ensureAll(ctx)
        ScheduleMaintenanceWorker.ensurePeriodic(ctx)
        ScheduleMaintenanceWorker.enqueueImmediate(ctx)
        WidgetMidnightRefreshReceiver.scheduleNextMidnight(ctx)
    }
}
