package com.wild0408.nanxinshiguang.widget.compact

import android.appwidget.AppWidgetManager
import android.content.Context
import com.wild0408.nanxinshiguang.widget.BaseWidgetProvider
import com.wild0408.nanxinshiguang.widget.updateCourseWidgetType

/**
 * 今日课程（紧凑版 2x2）原生小组件接收器
 */
class CompactNativeProvider : BaseWidgetProvider() {
    override suspend fun onWidgetUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateCourseWidgetType(context, CompactNativeProvider::class.java, appWidgetIds)
    }
}
