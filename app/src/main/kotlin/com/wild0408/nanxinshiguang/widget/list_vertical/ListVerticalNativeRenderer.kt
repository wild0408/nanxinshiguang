package com.wild0408.nanxinshiguang.widget.list_vertical

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import com.wild0408.nanxinshiguang.widget.WidgetCourseProto
import com.wild0408.nanxinshiguang.widget.WidgetSnapshot
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object ListVerticalNativeRenderer {

    fun render(
        context: Context,
        snapshot: WidgetSnapshot,
        appWidgetId: Int,
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_list_vertical_native)
        resetWidgetState(rv)

        val headerPendingIntent = WidgetCourseHelper.createCourseLaunchPendingIntent(
            context = context,
            requestCode = WidgetCourseHelper.REQ_CODE_LIST_VERTICAL,
            destination = WidgetCourseHelper.DESTINATION_TODAY_SCHEDULE,
        )
        rv.setOnClickPendingIntent(R.id.header_bar, headerPendingIntent)
        rv.setOnClickPendingIntent(R.id.container_status, headerPendingIntent)
        rv.setOnClickPendingIntent(R.id.container_full_status, headerPendingIntent)

        val templateIntent = WidgetCourseHelper.createCourseLaunchIntent(
            context = context,
            destination = WidgetCourseHelper.DESTINATION_TODAY_SCHEDULE,
        )
        val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val templatePendingIntent = PendingIntent.getActivity(
            context,
            WidgetCourseHelper.REQ_CODE_LIST_ITEM_TEMPLATE,
            templateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
        )
        rv.setPendingIntentTemplate(R.id.lv_courses, templatePendingIntent)

        val currentWeek = snapshot.current_week.takeIf { it > 0 }
        if (currentWeek == null) {
            showFullStatus(
                rv = rv,
                title = context.getString(R.string.title_vacation),
                msg = context.getString(R.string.widget_vacation_expecting),
            )
            return rv
        }

        val now = LocalTime.now()
        val today = LocalDate.now()
        val todayStr = today.toString()
        val tomorrowStr = today.plusDays(1).toString()

        val todayRemaining = WidgetCourseHelper.filterTodayRemaining(snapshot.courses, todayStr, now)
        val tomorrowCourses = WidgetCourseHelper.filterTomorrowCourses(snapshot.courses, tomorrowStr)

        val weekDaysArray = context.resources.getStringArray(R.array.week_days_names)
        val dayOfWeekStr = weekDaysArray[today.dayOfWeek.value - 1]
        val dateLabel = today.format(DateTimeFormatter.ofPattern("M月d日"))

        rv.setViewVisibility(R.id.tv_current_week, View.VISIBLE)
        rv.setTextViewText(
            R.id.tv_current_week,
            context.getString(R.string.status_current_week_format, currentWeek),
        )

        when {
            todayRemaining.isNotEmpty() -> {
                rv.setTextViewText(R.id.tv_header_title, "$dayOfWeekStr · $dateLabel")
                rv.setTextViewText(
                    R.id.tv_header_count_summary,
                    context.getString(R.string.widget_course_remaining_count, todayRemaining.size),
                )
                bindCourseList(context, rv, appWidgetId, snapshot, todayRemaining, isTomorrowMode = false, now = now)
            }
            tomorrowCourses.isNotEmpty() -> {
                rv.setTextViewText(R.id.tv_header_title, context.getString(R.string.widget_tomorrow_course_preview))
                rv.setTextViewText(
                    R.id.tv_header_count_summary,
                    context.getString(R.string.widget_course_total_count, tomorrowCourses.size),
                )
                bindCourseList(context, rv, appWidgetId, snapshot, tomorrowCourses, isTomorrowMode = true, now = now)
            }
            else -> {
                val hasToday = WidgetCourseHelper.hasAnyTodayCourses(snapshot.courses, todayStr)
                val tip = if (!hasToday) {
                    context.getString(R.string.text_no_courses_today)
                } else {
                    context.getString(R.string.widget_today_courses_finished)
                }
                rv.setTextViewText(R.id.tv_header_title, "$dayOfWeekStr · $dateLabel")
                rv.setTextViewText(R.id.tv_header_count_summary, "")
                rv.setViewVisibility(R.id.lv_courses, View.GONE)
                rv.setViewVisibility(R.id.container_status, View.VISIBLE)
                rv.setTextViewText(R.id.tv_status_title, tip)
                rv.setViewVisibility(R.id.tv_status_msg, View.GONE)
            }
        }

        return rv
    }

    private fun bindCourseList(
        context: Context,
        rv: RemoteViews,
        appWidgetId: Int,
        snapshot: WidgetSnapshot,
        courses: List<WidgetCourseProto>,
        isTomorrowMode: Boolean,
        now: LocalTime,
    ) {
        rv.setViewVisibility(R.id.lv_courses, View.VISIBLE)
        rv.setViewVisibility(R.id.container_status, View.GONE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val builder = RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(true)
                .setViewTypeCount(1)
            courses.forEachIndexed { index, course ->
                val stableId = (course.id.hashCode().toLong() shl 16) xor index.toLong()
                builder.addItem(
                    stableId,
                    buildCourseItemRemoteView(context, snapshot, course, isTomorrowMode, now),
                )
            }
            rv.setRemoteAdapter(R.id.lv_courses, builder.build())
        } else {
            val serviceIntent = Intent(context, ListVerticalRemoteViewsService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse("nanxin://course_list/$appWidgetId/${System.currentTimeMillis()}")
            }
            @Suppress("DEPRECATION")
            rv.setRemoteAdapter(R.id.lv_courses, serviceIntent)
        }
    }

    fun buildCourseItemRemoteView(
        context: Context,
        snapshot: WidgetSnapshot,
        course: WidgetCourseProto,
        isTomorrowMode: Boolean,
        now: LocalTime,
    ): RemoteViews {
        val itemRv = RemoteViews(context.packageName, R.layout.widget_item_course_list_node)
        val isOngoing = !isTomorrowMode && WidgetCourseHelper.isCourseOngoing(course, now)

        itemRv.setTextViewText(R.id.tv_course_start_time, WidgetCourseHelper.formatShortTime(course.start_time))
        itemRv.setTextViewText(R.id.tv_course_end_time, WidgetCourseHelper.formatShortTime(course.end_time))
        itemRv.setTextViewText(R.id.tv_course_name, course.name)
        itemRv.setViewVisibility(R.id.tv_ongoing_badge, if (isOngoing) View.VISIBLE else View.GONE)

        val metaParts = buildList {
            if (course.position.isNotBlank()) add(course.position)
            if (course.teacher.isNotBlank()) add(course.teacher)
        }
        if (metaParts.isNotEmpty()) {
            itemRv.setViewVisibility(R.id.tv_course_meta, View.VISIBLE)
            itemRv.setTextViewText(R.id.tv_course_meta, metaParts.joinToString(" · "))
        } else {
            itemRv.setViewVisibility(R.id.tv_course_meta, View.GONE)
        }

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

    private fun resetWidgetState(rv: RemoteViews) {
        rv.setViewVisibility(R.id.container_full_status, View.GONE)
        rv.setViewVisibility(R.id.inner_content_card, View.VISIBLE)
        rv.setViewVisibility(R.id.lv_courses, View.GONE)
        rv.setViewVisibility(R.id.container_status, View.GONE)
    }

    private fun showFullStatus(rv: RemoteViews, title: String, msg: String) {
        rv.setViewVisibility(R.id.inner_content_card, View.GONE)
        rv.setViewVisibility(R.id.container_full_status, View.VISIBLE)
        rv.setTextViewText(R.id.tv_full_status_title, title)
        rv.setTextViewText(R.id.tv_full_status_msg, msg)
    }
}
