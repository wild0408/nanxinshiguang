package com.wild0408.nanxinshiguang.widget.double_days

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import com.wild0408.nanxinshiguang.widget.WidgetCourseProto
import com.wild0408.nanxinshiguang.widget.WidgetSnapshot
import java.time.LocalDate
import java.time.LocalTime

object DoubleDaysNativeRenderer {

    fun render(
        context: Context,
        snapshot: WidgetSnapshot,
        maxItemsPerColumn: Int = 2,
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_double_days_native)
        resetWidgetState(rv)

        val pendingIntent = WidgetCourseHelper.createCourseLaunchPendingIntent(
            context = context,
            requestCode = WidgetCourseHelper.REQ_CODE_DOUBLE_DAYS,
            destination = WidgetCourseHelper.DESTINATION_COURSE_SCHEDULE,
        )
        rv.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

        val currentWeek = snapshot.current_week.takeIf { it > 0 }
        if (currentWeek == null) {
            rv.setViewVisibility(R.id.inner_content_card, View.GONE)
            rv.setViewVisibility(R.id.container_vacation, View.VISIBLE)
            rv.setTextViewText(R.id.tv_vacation_title, context.getString(R.string.title_vacation))
            rv.setTextViewText(R.id.tv_vacation_msg, context.getString(R.string.widget_vacation_expecting))
            return rv
        }

        val now = LocalTime.now()
        val today = LocalDate.now()
        val tomorrow = today.plusDays(1)
        val todayStr = today.toString()
        val tomorrowStr = tomorrow.toString()

        val hasAnyToday = WidgetCourseHelper.hasAnyTodayCourses(snapshot.courses, todayStr)
        val remainingToday = WidgetCourseHelper.filterTodayRemaining(snapshot.courses, todayStr, now)
        val effectiveTomorrow = WidgetCourseHelper.filterTomorrowCourses(snapshot.courses, tomorrowStr)

        renderColumn(
            context = context,
            rootRv = rv,
            containerId = R.id.container_today,
            dateId = R.id.tv_today_date,
            footerId = R.id.tv_today_footer,
            moreId = R.id.tv_today_more,
            emptyContainerId = R.id.empty_today_container,
            emptyTextId = R.id.empty_today,
            date = today,
            courses = remainingToday,
            emptyTip = if (hasAnyToday) {
                context.getString(R.string.widget_today_courses_finished)
            } else {
                context.getString(R.string.text_no_courses_today)
            },
            isToday = true,
            now = now,
            maxItems = maxItemsPerColumn,
            snapshot = snapshot,
        )

        renderColumn(
            context = context,
            rootRv = rv,
            containerId = R.id.container_tomorrow,
            dateId = R.id.tv_tomorrow_date,
            footerId = R.id.tv_tomorrow_footer,
            moreId = R.id.tv_tomorrow_more,
            emptyContainerId = R.id.empty_tomorrow_container,
            emptyTextId = R.id.empty_tomorrow,
            date = tomorrow,
            courses = effectiveTomorrow,
            emptyTip = context.getString(R.string.text_no_course),
            isToday = false,
            now = now,
            maxItems = maxItemsPerColumn,
            snapshot = snapshot,
        )

        return rv
    }

    private fun resetWidgetState(rv: RemoteViews) {
        rv.setViewVisibility(R.id.inner_content_card, View.VISIBLE)
        rv.setViewVisibility(R.id.container_vacation, View.GONE)
        rv.removeAllViews(R.id.container_today)
        rv.removeAllViews(R.id.container_tomorrow)
        rv.setViewVisibility(R.id.empty_today_container, View.GONE)
        rv.setViewVisibility(R.id.empty_tomorrow_container, View.GONE)
        rv.setViewVisibility(R.id.tv_today_more, View.GONE)
        rv.setViewVisibility(R.id.tv_tomorrow_more, View.GONE)
    }

    private fun renderColumn(
        context: Context,
        rootRv: RemoteViews,
        containerId: Int,
        dateId: Int,
        footerId: Int,
        moreId: Int,
        emptyContainerId: Int,
        emptyTextId: Int,
        date: LocalDate,
        courses: List<WidgetCourseProto>,
        emptyTip: String,
        isToday: Boolean,
        now: LocalTime,
        maxItems: Int,
        snapshot: WidgetSnapshot,
    ) {
        val prefix = if (isToday) {
            context.getString(R.string.widget_title_today)
        } else {
            context.getString(R.string.widget_title_tomorrow)
        }
        val weekDaysArray = context.resources.getStringArray(R.array.week_days_names)
        val dayOfWeekStr = weekDaysArray[date.dayOfWeek.value - 1]
        rootRv.setTextViewText(dateId, "$prefix · $dayOfWeekStr")

        if (courses.isEmpty()) {
            rootRv.setViewVisibility(containerId, View.GONE)
            rootRv.setViewVisibility(moreId, View.GONE)
            rootRv.setViewVisibility(emptyContainerId, View.VISIBLE)
            rootRv.setViewVisibility(footerId, View.GONE)
            rootRv.setTextViewText(emptyTextId, emptyTip)
            return
        }

        rootRv.setViewVisibility(containerId, View.VISIBLE)
        rootRv.setViewVisibility(emptyContainerId, View.GONE)
        rootRv.setViewVisibility(footerId, View.VISIBLE)

        val countRes = if (isToday) R.string.widget_course_short_remaining else R.string.widget_course_short_total
        rootRv.setTextViewText(footerId, context.getString(countRes, courses.size))

        val visibleCourses = courses.take(maxItems.coerceAtLeast(1))
        visibleCourses.forEachIndexed { index, course ->
            val itemRv = RemoteViews(context.packageName, R.layout.widget_item_course_common)
            val isOngoing = isToday && WidgetCourseHelper.isCourseOngoing(course, now)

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

            rootRv.addView(containerId, itemRv)
            if (index < visibleCourses.size - 1) {
                rootRv.addView(containerId, RemoteViews(context.packageName, R.layout.widget_divider_horizontal))
            }
        }

        val overflowCount = courses.size - visibleCourses.size
        if (overflowCount > 0) {
            rootRv.setTextViewText(moreId, context.getString(R.string.widget_course_more_format, overflowCount))
            rootRv.setViewVisibility(moreId, View.VISIBLE)
        } else {
            rootRv.setViewVisibility(moreId, View.GONE)
        }
    }
}
