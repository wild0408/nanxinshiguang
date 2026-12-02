package com.wild0408.nanxinshiguang.widget.compact

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import com.wild0408.nanxinshiguang.widget.WidgetCourseProto
import com.wild0408.nanxinshiguang.widget.WidgetSnapshot
import java.time.LocalDate
import java.time.LocalTime

object CompactNativeRenderer {

    fun render(
        context: Context,
        snapshot: WidgetSnapshot,
        maxItems: Int = 2,
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_today_compact_native)
        resetWidgetState(rv)

        val pendingIntent = WidgetCourseHelper.createCourseLaunchPendingIntent(
            context = context,
            requestCode = WidgetCourseHelper.REQ_CODE_COMPACT,
            destination = WidgetCourseHelper.DESTINATION_TODAY_SCHEDULE,
        )
        rv.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

        val now = LocalTime.now()
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val currentWeek = snapshot.current_week.takeIf { it > 0 }

        val weekDaysArray = context.resources.getStringArray(R.array.week_days_names)
        val dayOfWeekStr = weekDaysArray[today.dayOfWeek.value - 1]
        rv.setTextViewText(R.id.tv_header_title, dayOfWeekStr)

        if (currentWeek != null) {
            rv.setViewVisibility(R.id.tv_current_week, View.VISIBLE)
            rv.setTextViewText(
                R.id.tv_current_week,
                context.getString(R.string.status_current_week_format, currentWeek),
            )
        } else {
            rv.setViewVisibility(R.id.tv_current_week, View.GONE)
        }

        if (currentWeek == null) {
            showStatus(
                rv = rv,
                title = context.getString(R.string.title_vacation),
                msg = context.getString(R.string.widget_vacation_expecting),
                isFullCover = true,
            )
            return rv
        }

        val todayStr = today.toString()
        val tomorrowStr = tomorrow.toString()

        val todayRemaining = WidgetCourseHelper.filterTodayRemaining(snapshot.courses, todayStr, now)
        val tomorrowCourses = WidgetCourseHelper.filterTomorrowCourses(snapshot.courses, tomorrowStr)

        when {
            todayRemaining.isNotEmpty() -> {
                renderCourseContent(
                    context = context,
                    rv = rv,
                    courses = todayRemaining,
                    snapshot = snapshot,
                    now = now,
                    isTomorrow = false,
                    maxItems = maxItems,
                )
            }
            tomorrowCourses.isNotEmpty() -> {
                rv.setTextViewText(R.id.tv_header_title, context.getString(R.string.widget_tomorrow_course_preview))
                renderCourseContent(
                    context = context,
                    rv = rv,
                    courses = tomorrowCourses,
                    snapshot = snapshot,
                    now = now,
                    isTomorrow = true,
                    maxItems = maxItems,
                )
            }
            else -> {
                val hasToday = WidgetCourseHelper.hasAnyTodayCourses(snapshot.courses, todayStr)
                val tip = if (!hasToday) {
                    context.getString(R.string.text_no_courses_today)
                } else {
                    context.getString(R.string.widget_today_courses_finished)
                }
                showStatus(rv = rv, title = tip, msg = null, isFullCover = false)
            }
        }

        return rv
    }

    private fun resetWidgetState(rv: RemoteViews) {
        rv.setViewVisibility(R.id.container_full_status, View.GONE)
        rv.setViewVisibility(R.id.inner_content_card, View.VISIBLE)
        rv.setViewVisibility(R.id.container_courses, View.GONE)
        rv.setViewVisibility(R.id.container_status, View.GONE)
        rv.setViewVisibility(R.id.tv_footer, View.GONE)
        rv.setViewVisibility(R.id.tv_more_hint, View.GONE)
        rv.removeAllViews(R.id.container_courses)
    }

    private fun renderCourseContent(
        context: Context,
        rv: RemoteViews,
        courses: List<WidgetCourseProto>,
        snapshot: WidgetSnapshot,
        now: LocalTime,
        isTomorrow: Boolean,
        maxItems: Int,
    ) {
        rv.setViewVisibility(R.id.container_courses, View.VISIBLE)
        rv.setViewVisibility(R.id.container_status, View.GONE)
        rv.setViewVisibility(R.id.tv_footer, View.VISIBLE)

        val footerRes = if (isTomorrow) R.string.widget_course_short_total else R.string.widget_course_short_remaining
        rv.setTextViewText(R.id.tv_footer, context.getString(footerRes, courses.size))

        val visibleCourses = courses.take(maxItems.coerceAtLeast(1))
        visibleCourses.forEachIndexed { index, course ->
            val itemRv = RemoteViews(context.packageName, R.layout.widget_item_course_common)
            val isOngoing = !isTomorrow && WidgetCourseHelper.isCourseOngoing(course, now)

            itemRv.setTextViewText(R.id.tv_course_name, course.name)
            itemRv.setTextViewText(
                R.id.tv_course_time,
                "${WidgetCourseHelper.formatShortTime(course.start_time)}-${WidgetCourseHelper.formatShortTime(course.end_time)}",
            )
            itemRv.setTextViewText(R.id.tv_course_position, course.position)
            itemRv.setViewVisibility(R.id.tv_ongoing_badge, if (isOngoing) View.VISIBLE else View.GONE)

            WidgetCourseHelper.applyCourseIndicatorColor(
                context = context,
                rv = itemRv,
                viewId = R.id.course_indicator,
                snapshot = snapshot,
                course = course,
                isOngoing = isOngoing,
            )

            rv.addView(R.id.container_courses, itemRv)
            if (index < visibleCourses.size - 1) {
                rv.addView(R.id.container_courses, RemoteViews(context.packageName, R.layout.widget_divider_horizontal))
            }
        }

        val overflowCount = courses.size - visibleCourses.size
        if (overflowCount > 0) {
            rv.setTextViewText(R.id.tv_more_hint, context.getString(R.string.widget_course_more_format, overflowCount))
            rv.setViewVisibility(R.id.tv_more_hint, View.VISIBLE)
        } else {
            rv.setViewVisibility(R.id.tv_more_hint, View.GONE)
        }
    }

    private fun showStatus(
        rv: RemoteViews,
        title: String,
        msg: String?,
        isFullCover: Boolean,
    ) {
        if (isFullCover) {
            rv.setViewVisibility(R.id.inner_content_card, View.GONE)
            rv.setViewVisibility(R.id.container_full_status, View.VISIBLE)
            rv.setTextViewText(R.id.tv_full_status_title, title)
            if (!msg.isNullOrBlank()) {
                rv.setTextViewText(R.id.tv_full_status_msg, msg)
                rv.setViewVisibility(R.id.tv_full_status_msg, View.VISIBLE)
            } else {
                rv.setViewVisibility(R.id.tv_full_status_msg, View.GONE)
            }
        } else {
            rv.setViewVisibility(R.id.inner_content_card, View.VISIBLE)
            rv.setViewVisibility(R.id.container_courses, View.GONE)
            rv.setViewVisibility(R.id.tv_footer, View.GONE)
            rv.setViewVisibility(R.id.tv_more_hint, View.GONE)
            rv.setViewVisibility(R.id.container_status, View.VISIBLE)
            rv.setViewVisibility(R.id.container_full_status, View.GONE)
            rv.setTextViewText(R.id.tv_status_title, title)
            if (!msg.isNullOrBlank()) {
                rv.setTextViewText(R.id.tv_status_msg, msg)
                rv.setViewVisibility(R.id.tv_status_msg, View.VISIBLE)
            } else {
                rv.setViewVisibility(R.id.tv_status_msg, View.GONE)
            }
        }
    }
}
