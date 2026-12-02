package com.wild0408.nanxinshiguang.widget.tiny

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import com.wild0408.nanxinshiguang.widget.WidgetSnapshot
import java.time.LocalDate
import java.time.LocalTime

object TinyNativeRenderer {

    fun render(context: Context, snapshot: WidgetSnapshot): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_tiny_native)
        resetWidgetState(rv)

        val pendingIntent = WidgetCourseHelper.createCourseLaunchPendingIntent(
            context = context,
            requestCode = WidgetCourseHelper.REQ_CODE_TINY,
            destination = WidgetCourseHelper.DESTINATION_TODAY_SCHEDULE,
        )
        rv.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

        val currentWeek = snapshot.current_week.takeIf { it > 0 }
        if (currentWeek == null) {
            showStatus(
                rv = rv,
                title = context.getString(R.string.title_vacation),
                message = context.getString(R.string.widget_vacation_expecting),
            )
            return rv
        }

        val now = LocalTime.now()
        val today = LocalDate.now()
        val todayStr = today.toString()
        val tomorrowStr = today.plusDays(1).toString()

        val todayRemaining = WidgetCourseHelper.filterTodayRemaining(snapshot.courses, todayStr, now)
        val tomorrowCourses = WidgetCourseHelper.filterTomorrowCourses(snapshot.courses, tomorrowStr)

        when {
            todayRemaining.isNotEmpty() -> {
                val nextCourse = todayRemaining.first()
                val isOngoing = WidgetCourseHelper.isCourseOngoing(nextCourse, now)

                rv.setViewVisibility(R.id.container_info, View.VISIBLE)
                rv.setViewVisibility(R.id.container_status, View.GONE)

                rv.setTextViewText(R.id.tv_course_name, nextCourse.name)
                if (nextCourse.position.isNotBlank()) {
                    rv.setViewVisibility(R.id.tv_course_position, View.VISIBLE)
                    rv.setTextViewText(R.id.tv_course_position, nextCourse.position)
                } else {
                    rv.setViewVisibility(R.id.tv_course_position, View.GONE)
                }

                if (isOngoing) {
                    val leftMin = WidgetCourseHelper.remainingMinutes(nextCourse, now)
                    val timeLabel = if (leftMin != null) {
                        context.getString(R.string.widget_course_ongoing_remaining, leftMin.toInt())
                    } else {
                        context.getString(R.string.widget_course_ongoing)
                    }
                    rv.setViewVisibility(R.id.iv_ongoing_dot, View.VISIBLE)
                    rv.setTextViewText(R.id.tv_course_time, timeLabel)
                    WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_course_time, R.color.widget_status_ok)

                    rv.setInt(R.id.tv_remaining_badge, "setBackgroundResource", R.drawable.widget_status_pill_normal)
                    WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_remaining_badge, R.color.widget_status_ok)
                } else {
                    val timeLabel = "${WidgetCourseHelper.formatShortTime(nextCourse.start_time)} - ${WidgetCourseHelper.formatShortTime(nextCourse.end_time)}"
                    rv.setViewVisibility(R.id.iv_ongoing_dot, View.GONE)
                    rv.setTextViewText(R.id.tv_course_time, timeLabel)
                    WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_course_time, R.color.widget_text_secondary)

                    rv.setInt(R.id.tv_remaining_badge, "setBackgroundResource", R.drawable.widget_pill_blue)
                    WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_remaining_badge, R.color.widget_accent_blue)
                }

                rv.setTextViewText(
                    R.id.tv_remaining_badge,
                    context.getString(R.string.widget_course_short_remaining, todayRemaining.size),
                )
                WidgetCourseHelper.applyCourseIndicatorColor(
                    context = context,
                    rv = rv,
                    viewId = R.id.course_indicator,
                    snapshot = snapshot,
                    course = nextCourse,
                    isOngoing = isOngoing,
                )
            }

            tomorrowCourses.isNotEmpty() -> {
                val firstTomorrow = tomorrowCourses.first()
                rv.setViewVisibility(R.id.container_info, View.VISIBLE)
                rv.setViewVisibility(R.id.container_status, View.GONE)
                rv.setViewVisibility(R.id.iv_ongoing_dot, View.GONE)

                val timeLabel = "${context.getString(R.string.widget_title_tomorrow)} ${WidgetCourseHelper.formatShortTime(firstTomorrow.start_time)}"
                rv.setTextViewText(R.id.tv_course_time, timeLabel)
                WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_course_time, R.color.widget_text_secondary)
                rv.setTextViewText(R.id.tv_course_name, firstTomorrow.name)
                if (firstTomorrow.position.isNotBlank()) {
                    rv.setViewVisibility(R.id.tv_course_position, View.VISIBLE)
                    rv.setTextViewText(R.id.tv_course_position, firstTomorrow.position)
                } else {
                    rv.setViewVisibility(R.id.tv_course_position, View.GONE)
                }

                rv.setInt(R.id.tv_remaining_badge, "setBackgroundResource", R.drawable.widget_pill_neutral)
                WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_remaining_badge, R.color.widget_text_secondary)
                rv.setTextViewText(
                    R.id.tv_remaining_badge,
                    context.getString(R.string.widget_course_short_total, tomorrowCourses.size),
                )
                WidgetCourseHelper.applyCourseIndicatorColor(
                    context = context,
                    rv = rv,
                    viewId = R.id.course_indicator,
                    snapshot = snapshot,
                    course = firstTomorrow,
                    isOngoing = false,
                )
            }

            else -> {
                val hasToday = WidgetCourseHelper.hasAnyTodayCourses(snapshot.courses, todayStr)
                val title = if (hasToday) {
                    context.getString(R.string.widget_today_courses_finished)
                } else {
                    context.getString(R.string.text_no_courses_today)
                }
                showStatus(rv, title = title, message = null)
            }
        }

        return rv
    }

    private fun resetWidgetState(rv: RemoteViews) {
        rv.setViewVisibility(R.id.container_info, View.GONE)
        rv.setViewVisibility(R.id.container_status, View.GONE)
        rv.setViewVisibility(R.id.iv_ongoing_dot, View.GONE)
    }

    private fun showStatus(rv: RemoteViews, title: String, message: String? = null) {
        rv.setViewVisibility(R.id.container_status, View.VISIBLE)
        rv.setTextViewText(R.id.tv_status_title, title)
        if (!message.isNullOrBlank()) {
            rv.setTextViewText(R.id.tv_status_msg, message)
            rv.setViewVisibility(R.id.tv_status_msg, View.VISIBLE)
        } else {
            rv.setViewVisibility(R.id.tv_status_msg, View.GONE)
        }
    }
}
