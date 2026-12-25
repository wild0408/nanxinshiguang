package com.wild0408.nanxinshiguang.service

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import com.wild0408.nanxinshiguang.core.common.AppLog
import androidx.core.content.getSystemService
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.settings.data.AutoControlMode
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.service.notification.CourseNotificationRenderer
import com.wild0408.nanxinshiguang.service.notification.CourseReminderPayload
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryGuard
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryStatus
import com.wild0408.nanxinshiguang.service.notification.NotificationIds
import com.wild0408.nanxinshiguang.widget.WidgetUpdateReason
import com.wild0408.nanxinshiguang.widget.updateAllWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * 课程闹钟、Live Update 分钟刷新、下课取消与上课自动模式切换广播接收器。
 */
class CourseAlarmReceiver : BroadcastReceiver(), KoinComponent {

    private val appSettingsRepository: AppSettingsRepository by inject()

    companion object {
        const val NOTIFICATION_CHANNEL_ID = NotificationChannels.COURSE_REMINDER
        const val REMINDER_NOTIFICATION_ID = NotificationIds.COURSE_ACTIVE

        const val EXTRA_COURSE_NAME = "course_name"
        const val EXTRA_COURSE_POSITION = "course_position"
        const val EXTRA_COURSE_TEACHER = "extra_course_teacher"
        const val EXTRA_COURSE_ID = "course_id"
        const val EXTRA_COURSE_START_TIME = "extra_course_start_time"
        const val EXTRA_COURSE_END_TIME = "extra_course_end_time"
        const val EXTRA_COURSE_START_EPOCH = "extra_course_start_epoch"
        const val EXTRA_COURSE_END_EPOCH = "extra_course_end_epoch"

        const val EXTRA_DND_ACTION = "extra_dnd_action"
        const val DND_ACTION_START = "dnd_action_start"
        const val DND_ACTION_END = "dnd_action_end"
        const val EXTRA_ALARM_SLOT_ID = "EXTRA_ALARM_SLOT_ID"

        const val ACTION_COURSE_REMIND = "com.wild0408.nanxinshiguang.ACTION_COURSE_REMIND"
        const val ACTION_DND_TOGGLE = "com.wild0408.nanxinshiguang.ACTION_DND_TOGGLE"
        const val ACTION_DISMISS_NOTIFICATION = "com.wild0408.nanxinshiguang.ACTION_DISMISS_NOTIFICATION"
        const val ACTION_REFRESH_LIVE_CHIP = "com.wild0408.nanxinshiguang.ACTION_REFRESH_LIVE_CHIP"
        const val ACTION_CANCEL_NOTIFICATION = "com.wild0408.nanxinshiguang.ACTION_CANCEL_NOTIFICATION"

        private const val TAG = "CourseAlarmReceiver"
        private const val REFRESH_INTERVAL_MS = 60_000L

        /** 内存中缓存当前正在展示的课程提醒载荷，便于回前台/亮屏时立刻校准进度条与倒计时 */
        @Volatile
        private var activeCoursePayload: CourseReminderPayload? = null

        /**
         * 若当前存在尚未下课的活跃课程实况通知，立即静默校准其剩余分钟与进度条并续排下次刷新。
         * 用于弥补国产 ROM 锁屏休眠对齐导致的 1~2 分钟显示滞后。
         */
        fun reconcileActiveLiveNotification(context: Context) {
            if (Build.VERSION.SDK_INT < 36) return
            val payload = activeCoursePayload ?: return
            if (payload.isCompatMode) return
            val appContext = context.applicationContext
            val nowMillis = System.currentTimeMillis()
            if (payload.endEpochMillis > 0L && nowMillis >= payload.endEpochMillis) {
                cancelActiveCourseNotification(appContext)
                return
            }
            val nm = appContext.getSystemService<NotificationManager>() ?: return
            val stillShowing = runCatching {
                nm.activeNotifications.any { it.id == NotificationIds.COURSE_ACTIVE }
            }.getOrDefault(false)
            if (!stillShowing) {
                activeCoursePayload = null
                cancelLifecycleAlarms(appContext)
                return
            }
            val status = NotificationDeliveryGuard.checkChannelDelivery(appContext, NotificationChannels.COURSE_REMINDER)
            if (status != NotificationDeliveryStatus.READY) return
            val notification = CourseNotificationRenderer.build(
                context = appContext,
                payload = payload,
                nowMillis = nowMillis,
                isSilentUpdate = true,
            )
            nm.notify(NotificationIds.COURSE_ACTIVE, notification)
        }

        fun toggleMode(context: Context, enableMode: Boolean, modeType: AutoControlMode) {
            val audioManager = context.getSystemService<AudioManager>()
            val notificationManager = context.getSystemService<NotificationManager>()
            if (audioManager == null || notificationManager == null) return
            if (!notificationManager.isNotificationPolicyAccessGranted) return
            when (modeType) {
                AutoControlMode.DND -> {
                    notificationManager.setInterruptionFilter(
                        if (enableMode) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                        else NotificationManager.INTERRUPTION_FILTER_ALL,
                    )
                }
                AutoControlMode.SILENT -> {
                    audioManager.ringerMode = if (enableMode) AudioManager.RINGER_MODE_SILENT
                    else AudioManager.RINGER_MODE_NORMAL
                }
            }
        }

        /**
         * 直接同步投递一条测试课程通知（不绕经 BroadcastReceiver，避免鸿蒙卓易通等容器延迟或丢弃广播），
         * 若复杂样式在容器内抛异常则自动降级为极简标准通知重发。
         */
        fun postTestNotificationNow(
            context: Context,
            payload: CourseReminderPayload,
        ): Result<Unit> {
            NotificationChannels.ensureCourseChannel(context)
            val status = NotificationDeliveryGuard.checkChannelDelivery(
                context,
                NotificationChannels.COURSE_REMINDER,
            )
            if (status != NotificationDeliveryStatus.READY) {
                return Result.failure(IllegalStateException("通知投递受限：$status"))
            }
            val nm = context.getSystemService<NotificationManager>()
                ?: return Result.failure(IllegalStateException("无法获取系统 NotificationManager"))

            val primary = runCatching {
                val notification = CourseNotificationRenderer.build(
                    context = context,
                    payload = payload,
                    nowMillis = System.currentTimeMillis(),
                    isSilentUpdate = false,
                )
                nm.notify(NotificationIds.COURSE_ACTIVE, notification)
            }
            if (primary.isSuccess) {
                activeCoursePayload = if (!payload.isCompatMode) payload else null
                return Result.success(Unit)
            }

            AppLog.w(TAG, "标准测试通知投递失败，降级极简模式重发: ${primary.exceptionOrNull()?.message}")
            return runCatching {
                val fallback = CourseNotificationRenderer.buildPlainFallback(context, payload)
                nm.notify(NotificationIds.COURSE_ACTIVE, fallback)
                activeCoursePayload = null
            }
        }

        /**
         * 取消当前活跃课程通知以及后续所有刷新/下课取消闹钟，确保关闭后不再复活。
         */
        fun cancelActiveCourseNotification(context: Context) {
            activeCoursePayload = null
            context.getSystemService<NotificationManager>()?.cancel(NotificationIds.COURSE_ACTIVE)
            cancelLifecycleAlarms(context)
        }

        private fun cancelLifecycleAlarms(context: Context) {
            val alarmManager = context.getSystemService<AlarmManager>() ?: return
            listOf(
                NotificationIds.ALARM_COURSE_REFRESH to ACTION_REFRESH_LIVE_CHIP,
                NotificationIds.ALARM_COURSE_CANCEL to ACTION_CANCEL_NOTIFICATION,
            ).forEach { (requestCode, action) ->
                val pi = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    Intent(context, CourseAlarmReceiver::class.java).apply { this.action = action },
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
                )
                pi?.let {
                    alarmManager.cancel(it)
                    it.cancel()
                }
            }
        }
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context ?: return
        val safeIntent = intent ?: return

        when (safeIntent.action) {
            ACTION_DISMISS_NOTIFICATION,
            ACTION_CANCEL_NOTIFICATION,
            -> {
                // 无论手动点关闭还是到点下课，均同时清除通知与后续刷新/取消闹钟
                val targetId = safeIntent.getIntExtra("target_notification_id", NotificationIds.COURSE_ACTIVE)
                ctx.getSystemService<NotificationManager>()?.cancel(targetId)
                if (targetId == NotificationIds.COURSE_ACTIVE || safeIntent.action == ACTION_CANCEL_NOTIFICATION) {
                    cancelActiveCourseNotification(ctx)
                }
                return
            }

            ACTION_REFRESH_LIVE_CHIP -> {
                handleLiveRefresh(ctx, safeIntent)
                return
            }
        }

        val slotId = safeIntent.getIntExtra(EXTRA_ALARM_SLOT_ID, -1)
        val dndAction = safeIntent.getStringExtra(EXTRA_DND_ACTION)

        val isDndEvent = safeIntent.action == ACTION_DND_TOGGLE || !dndAction.isNullOrEmpty()
        val isCourseSlot = slotId == NotificationIds.COURSE_ACTIVE ||
            slotId in NotificationIds.ALARM_COURSE_SLOT_START..NotificationIds.ALARM_COURSE_SLOT_END

        if (safeIntent.data != null || (!isDndEvent && !isCourseSlot)) {
            AppLog.d(TAG, "已拦截非法或旧版闹钟: action=${safeIntent.action}, slotId=$slotId")
            return
        }

        val pendingResult = goAsync()
        val wakeLock = runCatching {
            ctx.getSystemService<PowerManager>()?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "nanxinshiguang:CourseAlarmWakeLock",
            )?.apply {
                setReferenceCounted(false)
                acquire(15_000L)
            }
        }.getOrNull()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appSettings = appSettingsRepository.getAppSettingsOnce()
                if (isDndEvent && !dndAction.isNullOrEmpty()) {
                    when (dndAction) {
                        DND_ACTION_START -> toggleMode(ctx, true, appSettings.autoControlMode)
                        DND_ACTION_END -> {
                            toggleMode(ctx, false, appSettings.autoControlMode)
                            DndSchedulerWorker.enqueueWork(ctx)
                        }
                    }
                } else {
                    val courseId = safeIntent.getStringExtra(EXTRA_COURSE_ID)
                    if (!courseId.isNullOrEmpty()) {
                        val payload = extractPayload(ctx, safeIntent, appSettings.compatWearableSync)
                        val posted = postCourseNotification(ctx, payload, isSilentUpdate = false)
                        updateAllWidgets(ctx, WidgetUpdateReason.COURSE_CHANGED)

                        if (posted && !payload.isCompatMode && payload.endEpochMillis > System.currentTimeMillis()) {
                            scheduleEndCancelAlarm(ctx, payload.endEpochMillis)
                            if (Build.VERSION.SDK_INT >= 36) {
                                scheduleNextRefreshAlarm(ctx, payload, System.currentTimeMillis())
                            }
                        } else {
                            cancelLifecycleAlarms(ctx)
                        }
                    }
                }
            } catch (e: Exception) {
                AppLog.e(TAG, "onReceive 异常", e)
            } finally {
                runCatching {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                }
                pendingResult.finish()
            }
        }
    }

    private fun handleLiveRefresh(context: Context, intent: Intent) {
        val payload = extractPayload(context, intent, isCompatMode = false)
        val nowMillis = System.currentTimeMillis()
        if (payload.endEpochMillis > 0L && nowMillis >= payload.endEpochMillis) {
            cancelActiveCourseNotification(context)
            return
        }
        val posted = postCourseNotification(context, payload, isSilentUpdate = true)
        if (posted && Build.VERSION.SDK_INT >= 36) {
            scheduleNextRefreshAlarm(context, payload, nowMillis)
        } else {
            cancelLifecycleAlarms(context)
        }
    }

    private fun postCourseNotification(
        context: Context,
        payload: CourseReminderPayload,
        isSilentUpdate: Boolean,
    ): Boolean {
        NotificationChannels.ensureCourseChannel(context)
        val status = NotificationDeliveryGuard.checkChannelDelivery(context, NotificationChannels.COURSE_REMINDER)
        if (status != NotificationDeliveryStatus.READY) {
            AppLog.w(TAG, "跳过课程通知投递: status=$status, course=${payload.courseName}")
            return false
        }
        val nm = context.getSystemService<NotificationManager>() ?: return false
        val primary = runCatching {
            val notification = CourseNotificationRenderer.build(
                context = context,
                payload = payload,
                nowMillis = System.currentTimeMillis(),
                isSilentUpdate = isSilentUpdate,
            )
            nm.notify(NotificationIds.COURSE_ACTIVE, notification)
        }
        if (primary.isSuccess) {
            activeCoursePayload = if (!payload.isCompatMode) payload else null
            return true
        }
        AppLog.w(TAG, "课程通知投递异常，自动降级为极简标准通知重发: ${primary.exceptionOrNull()?.message}")
        return runCatching {
            val fallback = CourseNotificationRenderer.buildPlainFallback(context, payload)
            nm.notify(NotificationIds.COURSE_ACTIVE, fallback)
            activeCoursePayload = null
            true
        }.getOrElse { err ->
            AppLog.e(TAG, "极简兜底通知仍投递失败", err)
            false
        }
    }

    private fun extractPayload(
        context: Context,
        intent: Intent,
        isCompatMode: Boolean,
    ): CourseReminderPayload {
        val name = intent.getStringExtra(EXTRA_COURSE_NAME).takeUnless { it.isNullOrBlank() }
            ?: context.getString(R.string.notification_unknown_course)
        val position = intent.getStringExtra(EXTRA_COURSE_POSITION).takeUnless { it.isNullOrBlank() }
            ?: context.getString(R.string.notification_unknown_position)
        val teacher = intent.getStringExtra(EXTRA_COURSE_TEACHER).orEmpty()
        val startTime = intent.getStringExtra(EXTRA_COURSE_START_TIME).orEmpty()
        val endTime = intent.getStringExtra(EXTRA_COURSE_END_TIME).orEmpty()

        var startEpoch = intent.getLongExtra(EXTRA_COURSE_START_EPOCH, -1L)
        var endEpoch = intent.getLongExtra(EXTRA_COURSE_END_EPOCH, -1L)

        // 向后兼容旧版仅传 HH:mm 字符串的闹钟，并正确处理跨午夜
        if (startEpoch <= 0L || endEpoch <= 0L) {
            val resolved = resolveEpochFromStrings(startTime, endTime)
            if (startEpoch <= 0L) startEpoch = resolved.first
            if (endEpoch <= 0L) endEpoch = resolved.second
        }

        return CourseReminderPayload(
            courseName = name,
            position = position,
            teacher = teacher,
            startTime = startTime,
            endTime = endTime,
            startEpochMillis = startEpoch,
            endEpochMillis = endEpoch,
            isCompatMode = isCompatMode,
        )
    }

    private fun resolveEpochFromStrings(startTime: String, endTime: String): Pair<Long, Long> {
        return runCatching {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val startLocal = LocalDateTime.of(today, LocalTime.parse(startTime))
            var endLocal = LocalDateTime.of(today, LocalTime.parse(endTime))
            if (!endLocal.isAfter(startLocal)) {
                endLocal = endLocal.plusDays(1)
            }
            startLocal.atZone(zone).toInstant().toEpochMilli() to
                endLocal.atZone(zone).toInstant().toEpochMilli()
        }.getOrDefault(-1L to -1L)
    }

    private fun scheduleEndCancelAlarm(context: Context, endEpochMillis: Long) {
        val alarmManager = context.getSystemService<AlarmManager>() ?: return
        val cancelIntent = Intent(context, CourseAlarmReceiver::class.java).apply {
            action = ACTION_CANCEL_NOTIFICATION
        }
        val cancelPi = PendingIntent.getBroadcast(
            context,
            NotificationIds.ALARM_COURSE_CANCEL,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        scheduleAlarmSafely(alarmManager, endEpochMillis, cancelPi)
    }

    /**
     * 排程下一分钟的 Live Update 刷新：
     * - 从当前时刻起每分钟自排，开课前即可实时递减倒计时，开课瞬间精准切入 ProgressStyle，
     *   上课中持续更新剩余分钟与进度条，直到下课。
     */
    private fun scheduleNextRefreshAlarm(
        context: Context,
        payload: CourseReminderPayload,
        nowMillis: Long,
    ) {
        val alarmManager = context.getSystemService<AlarmManager>() ?: return
        if (payload.endEpochMillis <= nowMillis) {
            cancelLifecycleAlarms(context)
            return
        }

        val nextTick = computeNextRefreshEpoch(nowMillis, payload.startEpochMillis, payload.endEpochMillis)
        if (nextTick >= payload.endEpochMillis) return

        val refreshIntent = Intent(context, CourseAlarmReceiver::class.java).apply {
            action = ACTION_REFRESH_LIVE_CHIP
            putExtra(EXTRA_COURSE_NAME, payload.courseName)
            putExtra(EXTRA_COURSE_POSITION, payload.position)
            putExtra(EXTRA_COURSE_TEACHER, payload.teacher)
            putExtra(EXTRA_COURSE_START_TIME, payload.startTime)
            putExtra(EXTRA_COURSE_END_TIME, payload.endTime)
            putExtra(EXTRA_COURSE_START_EPOCH, payload.startEpochMillis)
            putExtra(EXTRA_COURSE_END_EPOCH, payload.endEpochMillis)
        }
        val refreshPi = PendingIntent.getBroadcast(
            context,
            NotificationIds.ALARM_COURSE_REFRESH,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        scheduleAlarmSafely(alarmManager, nextTick, refreshPi)
    }

    private fun computeNextRefreshEpoch(
        nowMillis: Long,
        startEpochMillis: Long,
        endEpochMillis: Long,
    ): Long {
        val oneMinuteLater = nowMillis + REFRESH_INTERVAL_MS
        // 如果距离开课不足 1 分钟，精准在开课瞬间触发一次刷新，立刻切入上课进度条
        return if (nowMillis < startEpochMillis && startEpochMillis < oneMinuteLater) {
            startEpochMillis + 1_000L
        } else {
            minOf(oneMinuteLater, endEpochMillis)
        }
    }

    private fun scheduleAlarmSafely(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        operation: PendingIntent,
    ) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
            }
        }.onFailure {
            AppLog.w(TAG, "调度课程通知生命周期闹钟失败", it)
        }
    }
}
