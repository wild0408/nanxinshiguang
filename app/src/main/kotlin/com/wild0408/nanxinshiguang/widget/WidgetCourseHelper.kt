package com.wild0408.nanxinshiguang.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/**
 * 桌面课表小组件公共工具：统一课程过滤/排序/正在上课判定、颜色适配与深链跳转。
 */
object WidgetCourseHelper {

    const val EXTRA_DESTINATION = "extra_destination"
    const val DESTINATION_TODAY_SCHEDULE = "today_schedule"
    const val DESTINATION_COURSE_SCHEDULE = "course_schedule"

    const val REQ_CODE_TINY = 201
    const val REQ_CODE_COMPACT = 202
    const val REQ_CODE_DOUBLE_DAYS = 203
    const val REQ_CODE_LIST_VERTICAL = 204
    const val REQ_CODE_LIST_ITEM_TEMPLATE = 205

    fun createCourseLaunchIntent(
        context: Context,
        destination: String = DESTINATION_TODAY_SCHEDULE,
    ): Intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_DESTINATION, destination)
    }

    fun createCourseLaunchPendingIntent(
        context: Context,
        requestCode: Int,
        destination: String = DESTINATION_TODAY_SCHEDULE,
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        createCourseLaunchIntent(context, destination),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun parseTimeOrNull(raw: String): LocalTime? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return try {
            LocalTime.parse(trimmed)
        } catch (_: Exception) {
            val parts = trimmed.split(":")
            if (parts.size >= 2) {
                val h = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                if (h != null && m != null && h in 0..23 && m in 0..59) {
                    LocalTime.of(h, m)
                } else {
                    null
                }
            } else {
                null
            }
        }
    }

    fun formatShortTime(raw: String): String {
        val parsed = parseTimeOrNull(raw)
        return if (parsed != null) {
            String.format("%02d:%02d", parsed.hour, parsed.minute)
        } else {
            raw.take(5)
        }
    }

    fun isCourseOngoing(course: WidgetCourseProto, now: LocalTime = LocalTime.now()): Boolean {
        val start = parseTimeOrNull(course.start_time) ?: return false
        val end = parseTimeOrNull(course.end_time) ?: return false
        return !now.isBefore(start) && now.isBefore(end)
    }

    fun remainingMinutes(course: WidgetCourseProto, now: LocalTime = LocalTime.now()): Long? {
        val end = parseTimeOrNull(course.end_time) ?: return null
        if (!now.isBefore(end)) return null
        return ChronoUnit.MINUTES.between(now, end).coerceAtLeast(1L)
    }

    fun filterTodayRemaining(
        allCourses: List<WidgetCourseProto>,
        todayStr: String,
        now: LocalTime,
    ): List<WidgetCourseProto> = allCourses
        .filter { course ->
            (course.date == todayStr || course.date.isBlank()) &&
                !course.is_skipped &&
                (parseTimeOrNull(course.end_time)?.isAfter(now) ?: true)
        }
        .sortedBy { parseTimeOrNull(it.start_time) ?: LocalTime.MAX }

    fun filterTomorrowCourses(
        allCourses: List<WidgetCourseProto>,
        tomorrowStr: String,
    ): List<WidgetCourseProto> = allCourses
        .filter { course ->
            course.date == tomorrowStr && !course.is_skipped
        }
        .sortedBy { parseTimeOrNull(it.start_time) ?: LocalTime.MAX }

    fun hasAnyTodayCourses(
        allCourses: List<WidgetCourseProto>,
        todayStr: String,
    ): Boolean = allCourses.any { course ->
        (course.date == todayStr || course.date.isBlank()) && !course.is_skipped
    }

    fun isNightMode(context: Context): Boolean {
        val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mode == Configuration.UI_MODE_NIGHT_YES
    }

    /**
     * 为课程指示条着色：
     * - 正在上课时统一采用 NexioUI 进行中绿，突出实时焦点；
     * - 非进行中课程采用课程专属亮/暗色对（API 31+ 动态响应系统日夜切换）。
     */
    fun applyCourseIndicatorColor(
        context: Context,
        rv: RemoteViews,
        viewId: Int,
        snapshot: WidgetSnapshot,
        course: WidgetCourseProto,
        isOngoing: Boolean,
    ) {
        if (isOngoing) {
            setRemoteImageTintRes(context, rv, viewId, R.color.widget_status_ok)
            return
        }
        val style = snapshot.style
        val colorInt = course.color_int
        if (style != null && colorInt >= 0 && colorInt < style.course_color_maps.size) {
            val pair = style.course_color_maps[colorInt]
            val lightColor = pair.light_color.toInt()
            val darkColor = pair.dark_color.toInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                rv.setColorInt(viewId, "setColorFilter", lightColor, darkColor)
            } else {
                rv.setInt(viewId, "setColorFilter", if (isNightMode(context)) darkColor else lightColor)
            }
        } else {
            setRemoteImageTintRes(context, rv, viewId, R.color.widget_accent_blue)
        }
    }

    fun setRemoteTextColorRes(
        context: Context,
        rv: RemoteViews,
        viewId: Int,
        @ColorRes colorRes: Int,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            rv.setColor(viewId, "setTextColor", colorRes)
        } else {
            rv.setTextColor(viewId, ContextCompat.getColor(context, colorRes))
        }
    }

    fun setRemoteImageTintRes(
        context: Context,
        rv: RemoteViews,
        viewId: Int,
        @ColorRes colorRes: Int,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            rv.setColor(viewId, "setColorFilter", colorRes)
        } else {
            rv.setInt(viewId, "setColorFilter", ContextCompat.getColor(context, colorRes))
        }
    }
}
