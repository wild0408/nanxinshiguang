package com.wild0408.nanxinshiguang.widget.list_vertical

import android.content.Context
import android.content.Intent
import com.wild0408.nanxinshiguang.core.common.AppLog
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import com.wild0408.nanxinshiguang.widget.WidgetCourseProto
import com.wild0408.nanxinshiguang.widget.WidgetSnapshot
import com.wild0408.nanxinshiguang.widget.buildWidgetSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalTime

/**
 * 为 4xN 垂直列表课表小组件提供原生可滚动 ListView 数据源。
 */
class ListVerticalRemoteViewsService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        ListVerticalViewsFactory(applicationContext)
}

private class ListVerticalViewsFactory(
    private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

    private var snapshot: WidgetSnapshot = WidgetSnapshot()
    private var courses: List<WidgetCourseProto> = emptyList()
    private var isTomorrowMode: Boolean = false

    override fun onCreate() {
        // 首次数据加载在 onDataSetChanged 中统一执行
    }

    override fun onDataSetChanged() {
        try {
            val loaded = runBlocking(Dispatchers.IO) {
                buildWidgetSnapshot()
            }
            snapshot = loaded
            if (loaded.current_week <= 0) {
                courses = emptyList()
                isTomorrowMode = false
                return
            }

            val now = LocalTime.now()
            val today = LocalDate.now()
            val todayRemaining = WidgetCourseHelper.filterTodayRemaining(loaded.courses, today.toString(), now)
            if (todayRemaining.isNotEmpty()) {
                courses = todayRemaining
                isTomorrowMode = false
            } else {
                val tomorrowCourses = WidgetCourseHelper.filterTomorrowCourses(
                    loaded.courses,
                    today.plusDays(1).toString(),
                )
                courses = tomorrowCourses
                isTomorrowMode = tomorrowCourses.isNotEmpty()
            }
        } catch (e: Exception) {
            AppLog.e("ListVerticalFactory", "加载课表列表数据失败", e)
            courses = emptyList()
        }
    }

    override fun onDestroy() {
        courses = emptyList()
    }

    override fun getCount(): Int = courses.size

    override fun getViewAt(position: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_item_course_list_node)
        val course = courses.getOrNull(position) ?: return rv

        val now = LocalTime.now()
        val isOngoing = !isTomorrowMode && WidgetCourseHelper.isCourseOngoing(course, now)

        rv.setTextViewText(R.id.tv_course_start_time, WidgetCourseHelper.formatShortTime(course.start_time))
        rv.setTextViewText(R.id.tv_course_end_time, WidgetCourseHelper.formatShortTime(course.end_time))
        rv.setTextViewText(R.id.tv_course_name, course.name)
        rv.setViewVisibility(R.id.tv_ongoing_badge, if (isOngoing) View.VISIBLE else View.GONE)

        val metaParts = buildList {
            if (course.position.isNotBlank()) add(course.position)
            if (course.teacher.isNotBlank()) add(course.teacher)
        }
        if (metaParts.isNotEmpty()) {
            rv.setViewVisibility(R.id.tv_course_meta, View.VISIBLE)
            rv.setTextViewText(R.id.tv_course_meta, metaParts.joinToString(" · "))
        } else {
            rv.setViewVisibility(R.id.tv_course_meta, View.GONE)
        }

        WidgetCourseHelper.applyCourseIndicatorColor(
            context = context,
            rv = rv,
            viewId = R.id.course_indicator,
            snapshot = snapshot,
            course = course,
            isOngoing = isOngoing,
        )

        rv.setOnClickFillInIntent(R.id.item_root, Intent())
        return rv
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        courses.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}
