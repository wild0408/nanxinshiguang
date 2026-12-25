package com.wild0408.nanxinshiguang.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.wild0408.nanxinshiguang.core.common.AppLog
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.platform.oem.RomType
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.widget.WidgetRepository
import com.wild0408.nanxinshiguang.service.notification.NotificationIds
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.koin.android.annotation.KoinWorker

/**
 * 课程提醒同步服务
 *
 */
@KoinWorker
class CourseNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters,
    private val appSettingsRepository: AppSettingsRepository,
    private val widgetRepository: WidgetRepository
) : CoroutineWorker(appContext, workerParams) {

    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    companion object {
        private const val TAG = "CourseNotificationWorker"
        private const val WIDGET_SYNC_DAYS = 7L

        private const val ALARM_SLOT_START_ID = NotificationIds.ALARM_COURSE_SLOT_START
        private const val ALARM_SLOT_COUNT = NotificationIds.ALARM_COURSE_SLOT_COUNT
    }

    override suspend fun doWork(): Result {
        return try {
            val appSettings = appSettingsRepository.getAppSettings().first()

            // 论开关状态，先清空 50010 - 50110 范围内的所有旧闹钟槽位
            cancelAllAlarms()

            // 如果开关没开，清理完直接结束
            if (!appSettings.reminderEnabled) return Result.success()

            val remindBeforeMinutes = appSettings.remindBeforeMinutes
            val now = LocalDateTime.now()
            val startDate = now.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
            val endDate = now.toLocalDate().plusDays(WIDGET_SYNC_DAYS).format(DateTimeFormatter.ISO_LOCAL_DATE)

            // 获取未来课程
            val coursesToRemind = widgetRepository.getWidgetCoursesByDateRange(startDate, endDate).first()
                .filter { !it.isSkipped }

            val zoneId = ZoneId.systemDefault()

            val forceAlarmClockOnRom = RomDetector.current().type == RomType.COLOR_OS

            // 按顺序为未来课程（含启用时的考试日程）分配槽位并设置闹钟
            coursesToRemind.take(ALARM_SLOT_COUNT).forEachIndexed { index, course ->
                val courseDate = runCatching { LocalDate.parse(course.date) }.getOrNull() ?: return@forEachIndexed
                val parsedStart = runCatching { LocalTime.parse(course.startTime) }.getOrNull() ?: return@forEachIndexed
                val parsedEnd = runCatching { LocalTime.parse(course.endTime) }.getOrNull() ?: return@forEachIndexed
                val startDT = LocalDateTime.of(courseDate, parsedStart)
                var endDT = LocalDateTime.of(courseDate, parsedEnd)
                if (!endDT.isAfter(startDT)) {
                    endDT = endDT.plusDays(1)
                }
                val remindTime = startDT.minusMinutes(remindBeforeMinutes.toLong())

                if (remindTime.isAfter(now)) {
                    setAlarmInternal(
                        requestCode = ALARM_SLOT_START_ID + index,
                        courseId = course.id,
                        triggerTime = remindTime.atZone(zoneId).toInstant().toEpochMilli(),
                        name = course.name,
                        position = course.position,
                        teacher = course.teacher,
                        startTime = course.startTime,
                        endTime = course.endTime,
                        startEpochMillis = startDT.atZone(zoneId).toInstant().toEpochMilli(),
                        endEpochMillis = endDT.atZone(zoneId).toInstant().toEpochMilli(),
                        useAlarmClock = appSettings.highPriorityAlarmEnabled || forceAlarmClockOnRom,
                    )
                }
            }

            Result.success()
        } catch (e: Exception) {
            AppLog.e(TAG, "同步课程提醒失败", e)
            Result.failure()
        }
    }

    private fun setAlarmInternal(
        requestCode: Int,
        courseId: String,
        triggerTime: Long,
        name: String,
        position: String,
        teacher: String,
        startTime: String,
        endTime: String,
        startEpochMillis: Long,
        endEpochMillis: Long,
        useAlarmClock: Boolean,
    ) {
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (!canExact) {
            AppLog.w(TAG, "未授予精确闹钟权限（如鸿蒙卓易通容器），降级为 setAndAllowWhileIdle 调度")
        }

        val intent = Intent(applicationContext, CourseAlarmReceiver::class.java).apply {
            this.action = CourseAlarmReceiver.ACTION_COURSE_REMIND
            putExtra(CourseAlarmReceiver.EXTRA_ALARM_SLOT_ID, requestCode)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_ID, courseId)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_NAME, name)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_POSITION, position)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_TEACHER, teacher)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_START_TIME, startTime)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_END_TIME, endTime)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_START_EPOCH, startEpochMillis)
            putExtra(CourseAlarmReceiver.EXTRA_COURSE_END_EPOCH, endEpochMillis)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            applicationContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        runCatching {
            when {
                !canExact -> {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                }
                useAlarmClock -> {
                    val showIntent = PendingIntent.getActivity(
                        applicationContext,
                        requestCode,
                        Intent(applicationContext, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    alarmManager.setAlarmClock(
                        AlarmManager.AlarmClockInfo(triggerTime, showIntent),
                        pendingIntent,
                    )
                }
                else -> {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
                }
            }
        }.onFailure { err ->
            AppLog.w(TAG, "调度课程闹钟失败，尝试非精确兜底: ${err.message}")
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent)
            }
        }
    }

    /**
     * 清理 50010 - 50110 范围内的所有槽位，确保无残留
     */
    private fun cancelAllAlarms() {
        for (i in 0 until ALARM_SLOT_COUNT) {
            val requestCode = ALARM_SLOT_START_ID + i
            val intent = Intent(applicationContext, CourseAlarmReceiver::class.java).apply {
                this.action = "com.wild0408.nanxinshiguang.ACTION_COURSE_REMIND"
            }

            val pendingIntent = PendingIntent.getBroadcast(
                applicationContext,
                requestCode,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )

            pendingIntent?.let {
                alarmManager.cancel(it)
                it.cancel()
            }
        }
        AppLog.d(TAG, "已清理课程提醒所有历史槽位 (50010-50110)")
    }
}