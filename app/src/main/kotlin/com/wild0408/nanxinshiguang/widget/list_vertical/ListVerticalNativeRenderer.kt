package com.wild0408.nanxinshiguang.widget.list_vertical

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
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
        rv.setOnClickPendingIntent(R.id.widget_root, headerPendingIntent)
        rv.setOnClickPendingIntent(R.id.header_bar, headerPendingIntent)

        // 为 ListView 每一行提供统一的跳转模板（Mutable/Immutable 注意：FillInIntent 无敏感变更使用 IMMUTABLE 即可打开今日课表）
        val templateIntent = WidgetCourseHelper.createCourseLaunchIntent(
            context = context,
            destination = WidgetCourseHelper.DESTINATION_TODAY_SCHEDULE,
        )
        val templatePendingIntent = PendingIntent.getActivity(
            context,
            WidgetCourseHelper.REQ_CODE_LIST_ITEM_TEMPLATE,
            templateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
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

        // 绑定原生可滚动 ListView 适配器
        val serviceIntent = Intent(context, ListVerticalRemoteViewsService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        @Suppress("DEPRECATION")
        rv.setRemoteAdapter(R.id.lv_courses, serviceIntent)
        rv.setEmptyView(R.id.lv_courses, R.id.container_status)

        when {
            todayRemaining.isNotEmpty() -> {
                rv.setTextViewText(R.id.tv_header_title, "$dayOfWeekStr · $dateLabel")
                rv.setTextViewText(
                    R.id.tv_header_count_summary,
                    context.getString(R.string.widget_course_remaining_count, todayRemaining.size),
                )
                rv.setViewVisibility(R.id.lv_courses, View.VISIBLE)
                rv.setViewVisibility(R.id.container_status, View.GONE)
            }
            tomorrowCourses.isNotEmpty() -> {
                rv.setTextViewText(R.id.tv_header_title, context.getString(R.string.widget_tomorrow_course_preview))
                rv.setTextViewText(
                    R.id.tv_header_count_summary,
                    context.getString(R.string.widget_course_total_count, tomorrowCourses.size),
                )
                rv.setViewVisibility(R.id.lv_courses, View.VISIBLE)
                rv.setViewVisibility(R.id.container_status, View.GONE)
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
