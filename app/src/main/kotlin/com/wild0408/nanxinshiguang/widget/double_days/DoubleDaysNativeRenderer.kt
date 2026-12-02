package com.wild0408.nanxinshiguang.widget.double_days

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import com.wild0408.nanxinshiguang.widget.WidgetCourseProto
import com.wild0408.nanxinshiguang.widget.WidgetSnapshot
import java.time.LocalDate
import java.time.LocalTime

object DoubleDaysNativeRenderer {

    private const val REQ_CODE_ITEM_TEMPLATE = 213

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
        rv.setOnClickPendingIntent(R.id.header_today, pendingIntent)
        rv.setOnClickPendingIntent(R.id.header_tomorrow, pendingIntent)
        rv.setOnClickPendingIntent(R.id.empty_today_container, pendingIntent)
        rv.setOnClickPendingIntent(R.id.empty_tomorrow_container, pendingIntent)
        rv.setOnClickPendingIntent(R.id.container_vacation, pendingIntent)

        // 为左右两个可滚动 ListView 绑定点击模板（避免外层 widget_root 拦截滑动手势）
        val templateIntent = WidgetCourseHelper.createCourseLaunchIntent(
            context = context,
            destination = WidgetCourseHelper.DESTINATION_COURSE_SCHEDULE,
        )
        val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val templatePendingIntent = PendingIntent.getActivity(
            context,
            REQ_CODE_ITEM_TEMPLATE,
            templateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
        )
        rv.setPendingIntentTemplate(R.id.lv_today, templatePendingIntent)
        rv.setPendingIntentTemplate(R.id.lv_tomorrow, templatePendingIntent)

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
            listViewId = R.id.lv_today,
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
            listViewId = R.id.lv_tomorrow,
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
        rv.setViewVisibility(R.id.lv_today, View.GONE)
        rv.setViewVisibility(R.id.lv_tomorrow, View.GONE)
        rv.setViewVisibility(R.id.container_today, View.GONE)
        rv.setViewVisibility(R.id.container_tomorrow, View.GONE)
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
        listViewId: Int,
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
            rootRv.setViewVisibility(listViewId, View.GONE)
            rootRv.setViewVisibility(containerId, View.GONE)
            rootRv.setViewVisibility(moreId, View.GONE)
            rootRv.setViewVisibility(emptyContainerId, View.VISIBLE)
            rootRv.setViewVisibility(footerId, View.GONE)
            rootRv.setTextViewText(emptyTextId, emptyTip)
            return
        }

        rootRv.setViewVisibility(emptyContainerId, View.GONE)
        rootRv.setViewVisibility(footerId, View.VISIBLE)

        val countRes = if (isToday) R.string.widget_course_short_remaining else R.string.widget_course_short_total
        rootRv.setTextViewText(footerId, context.getString(countRes, courses.size))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // API 31+：使用内联 RemoteCollectionItems 展示全部课程，左右两栏独立上下滚动
            rootRv.setViewVisibility(listViewId, View.VISIBLE)
            rootRv.setViewVisibility(containerId, View.GONE)
            rootRv.setViewVisibility(moreId, View.GONE)

            val builder = RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(true)
                .setViewTypeCount(1)
            courses.forEachIndexed { index, course ->
                val stableId = (course.id.hashCode().toLong() shl 16) xor index.toLong()
                builder.addItem(
                    stableId,
                    buildCourseItem(context, course, snapshot, isToday && WidgetCourseHelper.isCourseOngoing(course, now)),
                )
            }
            rootRv.setRemoteAdapter(listViewId, builder.build())
        } else {
            // API 26-30 回退：静态 LinearLayout + 溢出提示
            rootRv.setViewVisibility(listViewId, View.GONE)
            rootRv.setViewVisibility(containerId, View.VISIBLE)

            val visibleCourses = courses.take(maxItems.coerceAtLeast(1))
            visibleCourses.forEachIndexed { index, course ->
                val itemRv = buildCourseItem(
                    context,
                    course,
                    snapshot,
                    isToday && WidgetCourseHelper.isCourseOngoing(course, now),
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

    private fun buildCourseItem(
        context: Context,
        course: WidgetCourseProto,
        snapshot: WidgetSnapshot,
        isOngoing: Boolean,
    ): RemoteViews {
        val itemRv = RemoteViews(context.packageName, R.layout.widget_item_course_common)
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
        itemRv.setOnClickFillInIntent(R.id.item_root, Intent())
        return itemRv
    }
}
