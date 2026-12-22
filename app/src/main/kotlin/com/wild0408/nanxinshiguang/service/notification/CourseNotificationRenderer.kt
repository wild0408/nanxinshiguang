package com.wild0408.nanxinshiguang.service.notification

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.service.CourseAlarmReceiver
import kotlin.math.ceil

/**
 * 课程提醒渲染所需的完整不可变数据载荷。
 *
 * 首弹通知与后续每分钟静默刷新均共享同一份载荷与构建器，
 * 避免刷新时丢失地点、老师、按钮、点击跳转或 Promoted Ongoing 属性。
 */
data class CourseReminderPayload(
    val courseName: String,
    val position: String,
    val teacher: String,
    val startTime: String,
    val endTime: String,
    val startEpochMillis: Long,
    val endEpochMillis: Long,
    val isCompatMode: Boolean,
)

/**
 * 课程提醒阶段（纯函数计算，便于单元测试）。
 */
internal enum class CoursePhase {
    PRE_CLASS,
    IN_CLASS,
    ENDED,
}

/**
 * 课程提醒通知统一渲染器。
 *
 * - Android 16+（SDK >= 36）且非穿戴兼容模式：走原生 Live Update（Promoted Ongoing）+
 *   上课中 `NotificationCompat.ProgressStyle` 进度条，严禁附加自定义 RemoteViews。
 * - Android 15 及以下 或 穿戴兼容模式：走原生 `BigTextStyle` + NexioUI 主色强调。
 */
object CourseNotificationRenderer {

    private const val PROGRESS_MAX = 100
    private const val EXAM_TITLE_PREFIX = "[考]"

    fun build(
        context: Context,
        payload: CourseReminderPayload,
        nowMillis: Long = System.currentTimeMillis(),
        isSilentUpdate: Boolean = false,
        isContainerEnvironment: Boolean = RomDetector.current().isContainerEnvironment,
    ): Notification {
        val timeRange = formatTimeRange(context, payload.startTime, payload.endTime)
        val phase = computePhase(nowMillis, payload.startEpochMillis, payload.endEpochMillis)
        // 鸿蒙卓易通等安卓兼容容器会拦截 FLAG_ONGOING_EVENT / CATEGORY_STOPWATCH / 实况样式，
        // 自动降级为标准可滑除高优先级提醒通知，确保正常弹出横幅。
        val effectiveCompat = payload.isCompatMode || isContainerEnvironment

        val dismissIntent = Intent(context, CourseAlarmReceiver::class.java).apply {
            action = CourseAlarmReceiver.ACTION_DISMISS_NOTIFICATION
            putExtra("target_notification_id", NotificationIds.COURSE_ACTIVE)
        }
        val dismissPi = PendingIntent.getBroadcast(
            context,
            NotificationIds.PI_COURSE_DISMISS,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            NotificationIds.PI_COURSE_CONTENT,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val isExam = payload.courseName.startsWith(EXAM_TITLE_PREFIX)
        val summaryLine = buildSummaryLine(timeRange, payload.position, payload.teacher)

        val builder = NotificationCompat.Builder(context, NotificationChannels.COURSE_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(payload.courseName)
            .setContentText(summaryLine)
            .setTicker(payload.courseName)
            .setColor(NotificationChannels.NEXIO_PRIMARY_COLOR)
            .setColorized(false)
            .setOngoing(!effectiveCompat)
            .setAutoCancel(effectiveCompat)
            .setOnlyAlertOnce(isSilentUpdate)
            .setCategory(
                if (effectiveCompat) NotificationCompat.CATEGORY_REMINDER
                else NotificationCompat.CATEGORY_STOPWATCH,
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setShowWhen(true)
            .setContentIntent(contentPi)

        if (!isSilentUpdate) {
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        }
        if (!effectiveCompat) {
            builder.addAction(R.drawable.ic_notification, context.getString(R.string.action_close), dismissPi)
        }

        // 兜底自动消失：即使后台刷新/取消闹钟被系统杀掉，也能在下课后自然清除
        if (!effectiveCompat && payload.endEpochMillis > 0L) {
            val timeoutMs = computeTimeoutMillis(nowMillis, payload.endEpochMillis)
            builder.setTimeoutAfter(timeoutMs)
        }

        val useLiveUpdate = Build.VERSION.SDK_INT >= 36 && !effectiveCompat
        if (useLiveUpdate) {
            builder.setRequestPromotedOngoing(true)
            val chipText = buildLiveChipText(
                context = context,
                startTime = payload.startTime,
                startEpochMillis = payload.startEpochMillis,
                endEpochMillis = payload.endEpochMillis,
                nowMillis = nowMillis,
            )
            builder.setShortCriticalText(chipText)

            if (phase == CoursePhase.IN_CLASS && payload.endEpochMillis > payload.startEpochMillis) {
                val progress = computeProgressPercent(nowMillis, payload.startEpochMillis, payload.endEpochMillis)
                val progressStyle = NotificationCompat.ProgressStyle()
                    .setStyledByProgress(true)
                    .setProgress(progress)
                    .addProgressSegment(
                        NotificationCompat.ProgressStyle.Segment(PROGRESS_MAX)
                            .setColor(NotificationChannels.NEXIO_PRIMARY_COLOR),
                    )
                builder.setStyle(progressStyle)
            } else {
                builder.setStyle(
                    NotificationCompat.BigTextStyle()
                        .setBigContentTitle(payload.courseName)
                        .bigText(buildExpandedText(context, timeRange, payload.position, payload.teacher, isExam)),
                )
            }
        } else {
            builder.setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(payload.courseName)
                    .bigText(buildExpandedText(context, timeRange, payload.position, payload.teacher, isExam)),
            )
            if (!effectiveCompat) {
                val legacyChipText = buildLiveChipText(
                    context = context,
                    startTime = payload.startTime,
                    startEpochMillis = payload.startEpochMillis,
                    endEpochMillis = payload.endEpochMillis,
                    nowMillis = nowMillis,
                )
                val progress = if (phase == CoursePhase.IN_CLASS) {
                    computeProgressPercent(nowMillis, payload.startEpochMillis, payload.endEpochMillis)
                } else {
                    0
                }
                com.wild0408.nanxinshiguang.core.platform.oem.OemLiveNotificationDecorator.decorateLegacyOemLiveIfSupported(
                    context = context,
                    builder = builder,
                    payload = payload,
                    phase = phase,
                    chipText = legacyChipText,
                    progressPercent = progress,
                )
            }
        }

        return builder.build()
    }

    /**
     * 极简标准通知兜底构建器（无 Ongoing、无动作按钮、无自定义样式），
     * 当兼容容器对复杂样式或扩展字段抛异常时确保通知仍能发出。
     */
    fun buildPlainFallback(
        context: Context,
        payload: CourseReminderPayload,
    ): Notification {
        val timeRange = formatTimeRange(context, payload.startTime, payload.endTime)
        val summaryLine = buildSummaryLine(timeRange, payload.position, payload.teacher)
        val contentIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            NotificationIds.PI_COURSE_CONTENT,
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, NotificationChannels.COURSE_REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(payload.courseName)
            .setContentText(summaryLine)
            .setAutoCancel(true)
            .setOngoing(false)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentPi)
            .build()
    }

    internal fun computePhase(
        nowMillis: Long,
        startEpochMillis: Long,
        endEpochMillis: Long,
    ): CoursePhase = when {
        startEpochMillis <= 0L || endEpochMillis <= 0L -> CoursePhase.PRE_CLASS
        nowMillis < startEpochMillis -> CoursePhase.PRE_CLASS
        nowMillis < endEpochMillis -> CoursePhase.IN_CLASS
        else -> CoursePhase.ENDED
    }

    internal fun computeProgressPercent(
        nowMillis: Long,
        startEpochMillis: Long,
        endEpochMillis: Long,
    ): Int {
        val total = endEpochMillis - startEpochMillis
        if (total <= 0L) return 0
        val elapsed = (nowMillis - startEpochMillis).coerceIn(0L, total)
        return ((elapsed * PROGRESS_MAX) / total).toInt().coerceIn(0, PROGRESS_MAX)
    }

    internal fun computeTimeoutMillis(nowMillis: Long, endEpochMillis: Long): Long {
        val remaining = endEpochMillis - nowMillis
        // 留 30 秒余量，最小 60 秒防止立即消失
        return (remaining + 30_000L).coerceAtLeast(60_000L)
    }

    /**
     * 生成状态栏 Live Update 胶囊文案（严格控制在 7 字符以内，96dp 胶囊不截断）。
     */
    internal fun buildLiveChipText(
        context: Context,
        startTime: String,
        startEpochMillis: Long,
        endEpochMillis: Long,
        nowMillis: Long,
    ): String {
        val phase = computePhase(nowMillis, startEpochMillis, endEpochMillis)
        return when (phase) {
            CoursePhase.PRE_CLASS -> {
                if (startEpochMillis <= 0L) {
                    return startTime.ifBlank { context.getString(R.string.notification_live_status_preparing) }
                }
                val remainMin = ceil((startEpochMillis - nowMillis).coerceAtLeast(1L) / 60_000.0).toInt()
                if (remainMin in 1..15) {
                    context.getString(R.string.notification_chip_starts_in, remainMin)
                } else {
                    startTime.ifBlank { context.getString(R.string.notification_live_status_preparing) }
                }
            }
            CoursePhase.IN_CLASS -> {
                val remainMin = ceil((endEpochMillis - nowMillis).coerceAtLeast(1L) / 60_000.0).toInt().coerceAtLeast(1)
                context.getString(R.string.notification_chip_in_class, remainMin)
            }
            CoursePhase.ENDED -> {
                startTime.ifBlank { context.getString(R.string.notification_title_course_alert) }
            }
        }
    }

    private fun formatTimeRange(context: Context, startTime: String, endTime: String): String {
        return if (startTime.isNotBlank() && endTime.isNotBlank()) {
            context.getString(R.string.notification_time_range, startTime, endTime)
        } else {
            startTime
        }
    }

    private fun buildSummaryLine(timeRange: String, position: String, teacher: String): String {
        return buildList {
            if (timeRange.isNotBlank()) add(timeRange)
            if (position.isNotBlank()) add(position)
            if (teacher.isNotBlank()) add(teacher)
        }.joinToString(" · ")
    }

    private fun buildExpandedText(
        context: Context,
        timeRange: String,
        position: String,
        teacher: String,
        isExam: Boolean = false,
    ): String = buildList {
        if (timeRange.isNotBlank()) add(timeRange)
        if (position.isNotBlank()) add(context.getString(R.string.course_position_prefix, position))
        if (teacher.isNotBlank()) {
            add(if (isExam) teacher else context.getString(R.string.course_teacher_prefix, teacher))
        }
    }.joinToString("\n")
}
