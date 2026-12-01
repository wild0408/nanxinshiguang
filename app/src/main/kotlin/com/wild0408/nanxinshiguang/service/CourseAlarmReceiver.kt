package com.wild0408.nanxinshiguang.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import androidx.core.content.getSystemService
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.AutoControlMode
import com.wild0408.nanxinshiguang.widget.updateAllWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.wild0408.nanxinshiguang.data.repository.AppSettingsRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * 课程闹钟与模式切换广播接收器。
 */
class CourseAlarmReceiver : BroadcastReceiver(), KoinComponent {

    private val appSettingsRepository: AppSettingsRepository by inject()

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "course_notification_channel"
        const val EXTRA_COURSE_NAME = "course_name"
        const val EXTRA_COURSE_POSITION = "course_position"
        const val EXTRA_COURSE_TEACHER = "extra_course_teacher"
        const val EXTRA_COURSE_ID = "course_id"

        const val EXTRA_DND_ACTION = "extra_dnd_action"
        const val DND_ACTION_START = "dnd_action_start"
        const val DND_ACTION_END = "dnd_action_end"

        const val EXTRA_ALARM_SLOT_ID = "EXTRA_ALARM_SLOT_ID"
        const val EXTRA_COURSE_START_TIME = "extra_course_start_time"
        const val EXTRA_COURSE_END_TIME = "extra_course_end_time"

        /** 上课提醒通知的固定通知 id（下课后据此取消） */
        const val REMINDER_NOTIFICATION_ID = 50001
        // 覆盖 50001 (DND) 到 50110 (Course Reminders)
        private const val SLOT_START = 50001
        private const val SLOT_END = 50110

        const val ACTION_DISMISS_NOTIFICATION = "com.wild0408.nanxinshiguang.ACTION_DISMISS_NOTIFICATION"
        const val ACTION_REFRESH_LIVE_CHIP = "com.wild0408.nanxinshiguang.ACTION_REFRESH_LIVE_CHIP"
        const val ACTION_CANCEL_NOTIFICATION = "com.wild0408.nanxinshiguang.ACTION_CANCEL_NOTIFICATION"

        private const val ALARM_IDS_PREFS = "alarm_ids_prefs"
        private const val KEY_ACTIVE_ALARM_IDS = "active_alarm_ids"
        private const val TAG = "CourseAlarmReceiver"
        private const val CANCEL_REQUEST_CODE = 59001
        private const val REFRESH_REQUEST_CODE = 59002

        /** NexioUI 主题主色（NexioLightColorScheme.primary = 0xFF3482FF） */
        private const val NEXIO_PRIMARY_COLOR = 0xFF3482FF.toInt()

        fun toggleMode(context: Context, enableMode: Boolean, modeType: AutoControlMode) {
            val audioManager = context.getSystemService<AudioManager>()
            val notificationManager = context.getSystemService<NotificationManager>()
            if (audioManager == null || notificationManager == null) return
            if (!notificationManager.isNotificationPolicyAccessGranted) return
            when (modeType) {
                AutoControlMode.DND -> {
                    notificationManager.setInterruptionFilter(
                        if (enableMode) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                        else NotificationManager.INTERRUPTION_FILTER_ALL
                    )
                }
                AutoControlMode.SILENT -> {
                    audioManager.ringerMode = if (enableMode) AudioManager.RINGER_MODE_SILENT
                    else AudioManager.RINGER_MODE_NORMAL
                }
            }
        }
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        context?.let { ctx ->
            if (intent?.action == ACTION_DISMISS_NOTIFICATION) {
                val notifyId = intent.getIntExtra("target_notification_id", -1)
                if (notifyId != -1) {
                    val nm = ctx.getSystemService<NotificationManager>()
                    nm?.cancel(notifyId)
                }
                return
            }

            // chip 分钟级刷新：原地覆写同一通知，不重弹
            if (intent?.action == ACTION_REFRESH_LIVE_CHIP) {
                val startTime = intent.getStringExtra(EXTRA_COURSE_START_TIME)
                    ?.takeIf { it.isNotBlank() } ?: "08:00"
                val endTime = intent.getStringExtra(EXTRA_COURSE_END_TIME)
                    ?.takeIf { it.isNotBlank() } ?: "08:45"
                val name = intent.getStringExtra(EXTRA_COURSE_NAME)
                    ?.takeIf { it.isNotBlank() } ?: ctx.getString(R.string.item_course_reminder)
                val nm = ctx.getSystemService<NotificationManager>()
                if (nm != null) {
                    val chip = buildLiveChipText(ctx, startTime, endTime)
                    val refreshed = NotificationCompat.Builder(ctx, NOTIFICATION_CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_notification)
                        .setContentTitle(name)
                        .setContentText(ctx.getString(R.string.notification_time_range, startTime, endTime))
                        .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
                        .setColor(NEXIO_PRIMARY_COLOR)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setOngoing(true)
                        .setOnlyAlertOnce(true)
                        .setShortCriticalText(chip)
                    nm.notify(REMINDER_NOTIFICATION_ID, refreshed.build())
                }
                return
            }

            // 下课：取消常驻通知，避免最长 72 小时的残留
            if (intent?.action == ACTION_CANCEL_NOTIFICATION) {
                ctx.getSystemService<NotificationManager>()?.cancel(REMINDER_NOTIFICATION_ID)
                return
            }

            val slotId = intent?.getIntExtra(EXTRA_ALARM_SLOT_ID, -1) ?: -1
            val dndAction = intent?.getStringExtra(EXTRA_DND_ACTION)

            if (intent?.data != null || (slotId !in SLOT_START..SLOT_END && dndAction.isNullOrEmpty())) {
                Log.d(TAG, "已拦截非法或旧版闹钟。")
                return
            }

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val appSettings = appSettingsRepository.getAppSettingsOnce()
                    val modeToUse = appSettings.autoControlMode
                    val isCompatMode = appSettings.compatWearableSync

                    if (!dndAction.isNullOrEmpty()) {
                        when (dndAction) {
                            DND_ACTION_START -> toggleMode(ctx, true, modeToUse)
                            DND_ACTION_END -> {
                                toggleMode(ctx, false, modeToUse)
                                DndSchedulerWorker.enqueueWork(ctx)
                            }
                        }
                    } else {
                        val courseName = intent?.getStringExtra(EXTRA_COURSE_NAME).takeUnless { it.isNullOrEmpty() }
                            ?: ctx.getString(R.string.notification_unknown_course)

                        val position = intent?.getStringExtra(EXTRA_COURSE_POSITION).takeUnless { it.isNullOrEmpty() }
                            ?: ctx.getString(R.string.notification_unknown_position)
                        val teacher = intent?.getStringExtra(EXTRA_COURSE_TEACHER) ?: ""
                        val startTime = intent?.getStringExtra(EXTRA_COURSE_START_TIME).orEmpty()
                        val endTime = intent?.getStringExtra(EXTRA_COURSE_END_TIME).orEmpty()
                        val courseIdString = intent?.getStringExtra(EXTRA_COURSE_ID)

                        if (!courseIdString.isNullOrEmpty()) {
                            showNotification(
                                ctx, slotId, courseName, position, teacher, isCompatMode,
                                startTime, endTime
                            )
                            removeAlarmIdFromPrefs(ctx, courseIdString)
                            updateAllWidgets(ctx)

                            // 下课时刻取消通知；上课期间每分钟刷新 chip
                            if (!isCompatMode && startTime.isNotBlank() && endTime.isNotBlank()) {
                                scheduleChipRefresh(ctx, courseName, startTime, endTime)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "onReceive 异常", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private fun showNotification(
        context: Context,
        notificationId: Int,
        name: String,
        position: String,
        teacher: String,
        isCompatMode: Boolean,
        startTime: String,
        endTime: String
    ) {
        val nm = context.getSystemService<NotificationManager>() ?: return

        val closeActionText = context.getString(R.string.action_close)

        val timeRange = if (startTime.isNotBlank() && endTime.isNotBlank()) {
            context.getString(R.string.notification_time_range, startTime, endTime)
        } else {
            startTime
        }

        if (nm.getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                context.getString(R.string.item_course_reminder),
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }

        val dismissIntent = Intent(context, CourseAlarmReceiver::class.java).apply {
            action = ACTION_DISMISS_NOTIFICATION
            putExtra("target_notification_id", notificationId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                identifier = notificationId.toString()
            }
        }
        val dismissPI = PendingIntent.getBroadcast(
            context, notificationId, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            // 保留标题/正文，作为自绘布局失效时的系统兜底
            .setContentTitle(name)
            .setContentText(timeRange)
            .setTicker(name)
            // 强调色统一为 NexioUI 主题主色（NexioLightColorScheme.primary）
            .setColor(NEXIO_PRIMARY_COLOR)
            .setColorized(false)

            // 非兼容模式应用
            .setOngoing(!isCompatMode)
            .setAutoCancel(isCompatMode)

            // Live Update 语义（promote ongoing 要求）
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setShowWhen(true)
            .addAction(0, closeActionText, dismissPI)
            .setContentIntent(
                PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )

        // 兜底：即使刷新/取消任务被系统杀掉，通知也会在课程结束后自然消失
        val endMillis = runCatching {
            val endLocal = java.time.LocalDateTime.of(
                java.time.LocalDate.now(),
                java.time.LocalTime.parse(endTime)
            )
            val delta = java.time.Duration.between(java.time.LocalDateTime.now(), endLocal).toMillis()
            // 留 30 秒余量，避免刚好下课瞬间还在
            (delta + 30_000L).coerceAtLeast(60_000L)
        }.getOrNull()
        if (endMillis != null && !isCompatMode) {
            builder.setTimeoutAfter(endMillis)
        }

        // 官方规则：Live Update（promoted ongoing）必须使用系统模板且禁止自定义内容视图，
        // 因此二者只能取其一：Android 16+ 走 Live Update 系统模板，其余版本用 NexioUI 自绘。
        val useLiveUpdate = Build.VERSION.SDK_INT >= 36 && !isCompatMode
        if (useLiveUpdate) {
            builder.setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(name)
                    .bigText(buildExpandedText(context, position, teacher))
            )
            builder.setRequestPromotedOngoing(true)
            builder.setShortCriticalText(buildLiveChipText(context, startTime, endTime))
        } else {
            applyCustomViews(
                context = context,
                builder = builder,
                name = name,
                position = position,
                teacher = teacher,
                timeRange = timeRange
            )
        }

        nm.notify(notificationId, builder.build())
    }

    /**
     * 生成 Live Update 胶囊文案（控制在 7 个中文字内，避免系统截断）。
     *
     * - 开课前 15 分钟内：`12 分钟后`
     * - 上课中：`上课中 剩 28 分`
     * - 其他：`08:00 上课`
     */
    private fun buildLiveChipText(context: Context, startTime: String, endTime: String): String {
        return runCatching {
            val now = java.time.LocalTime.now()
            val start = java.time.LocalTime.parse(startTime)
            val end = java.time.LocalTime.parse(endTime)

            when {
                now.isBefore(start) -> {
                    val minutes = java.time.Duration.between(now, start).toMinutes()
                    if (minutes <= 15) {
                        // chip 空间有限，用最短表达：`12 分后`
                        context.getString(R.string.notification_chip_starts_in, minutes)
                    } else {
                        // 超过 15 分钟只显示开课时刻，避免占位过长
                        startTime
                    }
                }
                now.isBefore(end) -> {
                    val remain = java.time.Duration.between(now, end).toMinutes()
                    context.getString(R.string.notification_chip_in_class, remain.toInt())
                }
                else -> startTime
            }
        }.getOrDefault(
            context.getString(R.string.notification_chip_at_time, startTime)
        )
    }

    /**
     * 上课期间每分钟刷新 chip 文案，并在下课时刻取消通知。
     *
     * 用 `AlarmManager.setExactAndAllowWhileIdle` 逐分钟自排，避免 WorkManager
     * 最小 15 分钟周期限制；每分钟刷新完成后自行排下一分钟，直到下课。
     */
    private fun scheduleChipRefresh(
        context: Context,
        courseName: String,
        startTime: String,
        endTime: String
    ) {
        runCatching {
            val alarmManager = context.getSystemService<android.app.AlarmManager>() ?: return
            val zone = java.time.ZoneId.systemDefault()
            val today = java.time.LocalDate.now()
            val start = java.time.LocalDateTime.of(today, java.time.LocalTime.parse(startTime))
            val end = java.time.LocalDateTime.of(today, java.time.LocalTime.parse(endTime))

            // 1) 下课取消
            val cancelIntent = Intent(context, CourseAlarmReceiver::class.java).apply {
                action = ACTION_CANCEL_NOTIFICATION
            }
            val cancelPi = PendingIntent.getBroadcast(
                context, CANCEL_REQUEST_CODE, cancelIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val endMillis = end.atZone(zone).toInstant().toEpochMilli()
            if (endMillis > System.currentTimeMillis()) {
                alarmManager.setExactAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP, endMillis, cancelPi
                )
            }

            // 2) 每分钟刷新 chip（从当前或开课时刻开始）
            val refreshFrom = maxOf(start, java.time.LocalDateTime.now())
            val nextRefresh = refreshFrom.plusMinutes(1)
            if (nextRefresh.isBefore(end)) {
                val refreshIntent = Intent(context, CourseAlarmReceiver::class.java).apply {
                    action = ACTION_REFRESH_LIVE_CHIP
                    putExtra(EXTRA_COURSE_NAME, courseName)
                    putExtra(EXTRA_COURSE_START_TIME, startTime)
                    putExtra(EXTRA_COURSE_END_TIME, endTime)
                }
                val refreshPi = PendingIntent.getBroadcast(
                    context, REFRESH_REQUEST_CODE, refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager.setExactAndAllowWhileIdle(
                    android.app.AlarmManager.RTC_WAKEUP,
                    nextRefresh.atZone(zone).toInstant().toEpochMilli(),
                    refreshPi
                )
            }
        }.onFailure { Log.w(TAG, "排程 chip 刷新失败", it) }
    }

    /** 展开态纯文本（Live Update 系统模板使用） */
    private fun buildExpandedText(context: Context, position: String, teacher: String): String =
        buildString {
            append(context.getString(R.string.course_position_prefix, position))
            if (teacher.isNotBlank()) {
                append('\n').append(context.getString(R.string.course_teacher_prefix, teacher))
            }
        }

    /**
     * 用 RemoteViews 自绘 NexioUI 风格的折叠态与展开态。
     *
     * 不设置 `DecoratedCustomViewStyle`，由我们完全接管内容区；
     * 系统仍负责通知外框、圆角与背景，我们只控制内部排版与配色。
     * 任一环节失败都静默降级到 builder 上的系统模板字段。
     */
    private fun applyCustomViews(
        context: Context,
        builder: NotificationCompat.Builder,
        name: String,
        position: String,
        teacher: String,
        timeRange: String
    ) {
        runCatching {
            val collapsed = RemoteViews(context.packageName, R.layout.notification_course_collapsed).apply {
                setTextViewText(R.id.notification_title, name)
                setTextViewText(R.id.notification_time, timeRange)
            }
            val expanded = RemoteViews(context.packageName, R.layout.notification_course_expanded).apply {
                setTextViewText(R.id.notification_title, name)
                setTextViewText(R.id.notification_time, timeRange)
                setTextViewText(
                    R.id.notification_position,
                    context.getString(R.string.course_position_prefix, position)
                )
                if (teacher.isBlank()) {
                    setViewVisibility(R.id.notification_teacher, android.view.View.GONE)
                } else {
                    setViewVisibility(R.id.notification_teacher, android.view.View.VISIBLE)
                    setTextViewText(
                        R.id.notification_teacher,
                        context.getString(R.string.course_teacher_prefix, teacher)
                    )
                }
            }
            builder.setCustomContentView(collapsed)
            builder.setCustomBigContentView(expanded)
        }.onFailure {
            Log.e(TAG, "自绘通知布局失败，降级到系统模板", it)
            android.widget.Toast.makeText(
                context,
                "自绘布局失败：${it.javaClass.simpleName}: ${it.message}",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun removeAlarmIdFromPrefs(context: Context, courseId: String) {
        val sp = context.getSharedPreferences(ALARM_IDS_PREFS, Context.MODE_PRIVATE)
        val currentIds = sp.getStringSet(KEY_ACTIVE_ALARM_IDS, null)?.toMutableSet()
        if (currentIds != null) {
            currentIds.remove(courseId)
            sp.edit { putStringSet(KEY_ACTIVE_ALARM_IDS, currentIds) }
        }
    }
}