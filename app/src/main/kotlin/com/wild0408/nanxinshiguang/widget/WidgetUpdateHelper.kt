package com.wild0408.nanxinshiguang.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.datastore.core.DataStore
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.ScheduleGridStyle
import com.wild0408.nanxinshiguang.data.model.schedule_style.ScheduleGridStyleProto
import com.wild0408.nanxinshiguang.data.model.toProto
import com.wild0408.nanxinshiguang.data.repository.WidgetRepository
import com.wild0408.nanxinshiguang.widget.compact.CompactNativeProvider
import com.wild0408.nanxinshiguang.widget.compact.CompactNativeRenderer
import com.wild0408.nanxinshiguang.widget.double_days.DoubleDaysNativeProvider
import com.wild0408.nanxinshiguang.widget.double_days.DoubleDaysNativeRenderer
import com.wild0408.nanxinshiguang.widget.list_vertical.ListVerticalNativeProvider
import com.wild0408.nanxinshiguang.widget.list_vertical.ListVerticalNativeRenderer
import com.wild0408.nanxinshiguang.widget.tiny.TinyNativeProvider
import com.wild0408.nanxinshiguang.widget.tiny.TinyNativeRenderer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.LocalDate
import kotlin.time.Duration.Companion.seconds

private object WidgetDependencyContainer : KoinComponent {
    val repository: WidgetRepository by inject()
    val styleDataStore: DataStore<ScheduleGridStyleProto> by inject()
}

private const val TAG = "WidgetUpdateHelper"

/**
 * 构建当前课程小组件数据快照（同时供 4 个课表小组件与 ListVerticalRemoteViewsService 复用）。
 */
suspend fun buildWidgetSnapshot(): WidgetSnapshot {
    val repository = WidgetDependencyContainer.repository
    val styleDataStore = WidgetDependencyContainer.styleDataStore

    val today = LocalDate.now()
    val tomorrow = today.plusDays(1)

    val dbCourses = withTimeoutOrNull(3.seconds) {
        repository.getWidgetCoursesByDateRange(today.toString(), tomorrow.toString()).first()
    } ?: emptyList()

    val currentWeek = withTimeoutOrNull(2.seconds) {
        repository.getCurrentWeekFlow().first()
    } ?: 0

    val currentStyle = withTimeoutOrNull(2.seconds) {
        styleDataStore.data.first()
    }

    val finalStyle = if (currentStyle == null || currentStyle.course_color_maps.isEmpty()) {
        ScheduleGridStyle.DEFAULT.toProto()
    } else {
        currentStyle
    }

    val courseProtoList = dbCourses.map { course ->
        WidgetCourseProto(
            id = course.id,
            name = course.name,
            teacher = course.teacher,
            position = course.position,
            start_time = course.startTime,
            end_time = course.endTime,
            color_int = course.colorInt,
            is_skipped = course.isSkipped,
            date = course.date,
        )
    }

    return WidgetSnapshot(
        current_week = currentWeek,
        style = finalStyle,
        courses = courseProtoList,
    )
}

/**
 * 刷新全部已添加到桌面的课表小组件（移除旧版 300ms 人为串行延迟）。
 */
suspend fun updateAllWidgets(context: Context) {
    try {
        val snapshot = buildWidgetSnapshot()
        val appWidgetManager = AppWidgetManager.getInstance(context)

        updateSingleType(context, appWidgetManager, TinyNativeProvider::class.java, snapshot)
        updateSingleType(context, appWidgetManager, CompactNativeProvider::class.java, snapshot)
        updateSingleType(context, appWidgetManager, DoubleDaysNativeProvider::class.java, snapshot)
        updateSingleType(context, appWidgetManager, ListVerticalNativeProvider::class.java, snapshot)
    } catch (e: Exception) {
        Log.e(TAG, "课表小组件统一更新异常", e)
    }
}

/**
 * 仅刷新指定类型的课表小组件（用于单组件 onUpdate / onAppWidgetOptionsChanged）。
 */
suspend fun updateCourseWidgetType(
    context: Context,
    providerClass: Class<*>,
    explicitIds: IntArray? = null,
) {
    try {
        val snapshot = buildWidgetSnapshot()
        val appWidgetManager = AppWidgetManager.getInstance(context)
        updateSingleType(context, appWidgetManager, providerClass, snapshot, explicitIds)
    } catch (e: Exception) {
        Log.e(TAG, "刷新 ${providerClass.simpleName} 异常", e)
    }
}

private fun updateSingleType(
    context: Context,
    appWidgetManager: AppWidgetManager,
    providerClass: Class<*>,
    snapshot: WidgetSnapshot,
    explicitIds: IntArray? = null,
) {
    val componentName = ComponentName(context, providerClass)
    val ids = explicitIds?.takeIf { it.isNotEmpty() } ?: appWidgetManager.getAppWidgetIds(componentName)
    if (ids.isEmpty()) return

    try {
        when (providerClass) {
            TinyNativeProvider::class.java -> {
                val rv = TinyNativeRenderer.render(context, snapshot)
                appWidgetManager.updateAppWidget(ids, rv)
            }
            CompactNativeProvider::class.java -> {
                ids.forEach { widgetId ->
                    val minHeight = appWidgetManager.getAppWidgetOptions(widgetId)
                        .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                    val rv = CompactNativeRenderer.render(context, snapshot, computeMaxCourseItems(minHeight))
                    appWidgetManager.updateAppWidget(widgetId, rv)
                }
            }
            DoubleDaysNativeProvider::class.java -> {
                ids.forEach { widgetId ->
                    val minHeight = appWidgetManager.getAppWidgetOptions(widgetId)
                        .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                    val rv = DoubleDaysNativeRenderer.render(context, snapshot, computeMaxCourseItems(minHeight))
                    appWidgetManager.updateAppWidget(widgetId, rv)
                }
            }
            ListVerticalNativeProvider::class.java -> {
                ids.forEach { widgetId ->
                    val rv = ListVerticalNativeRenderer.render(context, snapshot, widgetId)
                    appWidgetManager.updateAppWidget(widgetId, rv)
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    @Suppress("DEPRECATION")
                    appWidgetManager.notifyAppWidgetViewDataChanged(ids, R.id.lv_courses)
                }
            }
        }
        Log.d(TAG, "成功刷新 ${providerClass.simpleName} (${ids.size} 个实例)")
    } catch (e: Exception) {
        Log.e(TAG, "${providerClass.simpleName} 渲染失败", e)
    }
}

private fun computeMaxCourseItems(minHeightDp: Int): Int = when {
    minHeightDp < 155 -> 2
    minHeightDp < 215 -> 3
    minHeightDp < 275 -> 4
    else -> 6
}
