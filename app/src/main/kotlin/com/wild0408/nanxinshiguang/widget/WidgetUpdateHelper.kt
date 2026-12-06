package com.wild0408.nanxinshiguang.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.os.Build
import com.wild0408.nanxinshiguang.core.common.AppLog
import androidx.datastore.core.DataStore
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleGridStyle
import com.wild0408.nanxinshiguang.data.model.schedule_style.ScheduleGridStyleProto
import com.wild0408.nanxinshiguang.feature.schedule.data.toProto
import com.wild0408.nanxinshiguang.widget.compact.CompactNativeProvider
import com.wild0408.nanxinshiguang.widget.compact.CompactNativeRenderer
import com.wild0408.nanxinshiguang.widget.double_days.DoubleDaysNativeProvider
import com.wild0408.nanxinshiguang.widget.double_days.DoubleDaysNativeRenderer
import com.wild0408.nanxinshiguang.widget.list_vertical.ListVerticalNativeProvider
import com.wild0408.nanxinshiguang.widget.list_vertical.ListVerticalNativeRenderer
import com.wild0408.nanxinshiguang.widget.tiny.TinyNativeProvider
import com.wild0408.nanxinshiguang.widget.tiny.TinyNativeRenderer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
 * 小组件刷新来源，用于统一调度、日志和厂商问题定位。
 */
enum class WidgetUpdateReason {
    COURSE_CHANGED,
    DAY_CHANGED,
    TIMEZONE_CHANGED,
    BOOT_COMPLETED,
    MANUAL,
    PERIODIC,
    RESIZE,
}

private val widgetRefreshMutex = Mutex()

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
suspend fun updateAllWidgets(
    context: Context,
    reason: WidgetUpdateReason = WidgetUpdateReason.MANUAL,
) {
    widgetRefreshMutex.withLock {
        try {
            val snapshot = buildWidgetSnapshot()
            val appWidgetManager = AppWidgetManager.getInstance(context)

            updateSingleType(context, appWidgetManager, TinyNativeProvider::class.java, snapshot)
            updateSingleType(context, appWidgetManager, CompactNativeProvider::class.java, snapshot)
            updateSingleType(context, appWidgetManager, DoubleDaysNativeProvider::class.java, snapshot)
            updateSingleType(context, appWidgetManager, ListVerticalNativeProvider::class.java, snapshot)
            updateGeneratedWidgetPreviews(context, appWidgetManager, snapshot)
            AppLog.d(TAG, "已完成全部课表小组件刷新，原因: $reason")
        } catch (e: Exception) {
            AppLog.e(TAG, "课表小组件统一更新异常，原因: $reason", e)
        }
    }
}

/**
 * Android 15+（API 35+）向系统小组件选择器推送真实课表动态预览，
 * 让 HyperOS / ColorOS / OriginOS / AOSP 添加卡片列表直接展示用户当前真实课表。
 */
private fun updateGeneratedWidgetPreviews(
    context: Context,
    appWidgetManager: AppWidgetManager,
    snapshot: WidgetSnapshot,
) {
    if (Build.VERSION.SDK_INT < 35) return
    runCatching {
        appWidgetManager.setWidgetPreview(
            ComponentName(context, TinyNativeProvider::class.java),
            AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
            TinyNativeRenderer.render(context, snapshot),
        )
        appWidgetManager.setWidgetPreview(
            ComponentName(context, CompactNativeProvider::class.java),
            AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
            CompactNativeRenderer.render(context, snapshot, 3),
        )
        appWidgetManager.setWidgetPreview(
            ComponentName(context, DoubleDaysNativeProvider::class.java),
            AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN,
            DoubleDaysNativeRenderer.render(context, snapshot, 3),
        )
    }.onFailure {
        AppLog.d(TAG, "更新系统动态小组件预览跳过: ${it.message}")
    }
}

/**
 * 仅刷新指定类型的课表小组件（用于单组件 onUpdate / onAppWidgetOptionsChanged）。
 */
suspend fun updateCourseWidgetType(
    context: Context,
    providerClass: Class<*>,
    explicitIds: IntArray? = null,
    reason: WidgetUpdateReason = WidgetUpdateReason.MANUAL,
) {
    try {
        val snapshot = buildWidgetSnapshot()
        val appWidgetManager = AppWidgetManager.getInstance(context)
        updateSingleType(context, appWidgetManager, providerClass, snapshot, explicitIds)
        AppLog.d(TAG, "已刷新 ${providerClass.simpleName}，原因: $reason")
    } catch (e: Exception) {
        AppLog.e(TAG, "刷新 ${providerClass.simpleName} 异常，原因: $reason", e)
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
                    val options = appWidgetManager.getAppWidgetOptions(widgetId)
                    val (widthDp, heightDp) = WidgetSizingHelper.resolvePortraitCellSizeDp(options)
                    val spec = WidgetSizingHelper.computeSquarePaddingSpec(widthDp, heightDp)
                    val rv = CompactNativeRenderer.render(context, snapshot, computeMaxCourseItems(spec.effectiveHeightDp))
                    WidgetSizingHelper.applySquarePadding(context, rv, spec)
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
        AppLog.d(TAG, "成功刷新 ${providerClass.simpleName} (${ids.size} 个实例)")
    } catch (e: Exception) {
        AppLog.e(TAG, "${providerClass.simpleName} 渲染失败", e)
    }
}

private fun computeMaxCourseItems(minHeightDp: Int): Int = when {
    minHeightDp < 155 -> 2
    minHeightDp < 215 -> 3
    minHeightDp < 275 -> 4
    else -> 6
}
