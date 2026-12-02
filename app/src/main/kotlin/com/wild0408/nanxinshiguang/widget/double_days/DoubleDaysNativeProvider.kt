package com.wild0408.nanxinshiguang.widget.double_days

import android.appwidget.AppWidgetManager
import android.content.Context
import com.wild0408.nanxinshiguang.widget.BaseWidgetProvider
import com.wild0408.nanxinshiguang.widget.updateCourseWidgetType

/**
 * 今明双日课程（4x2）原生小组件接收器
 */
class DoubleDaysNativeProvider : BaseWidgetProvider() {
    override suspend fun onWidgetUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateCourseWidgetType(context, DoubleDaysNativeProvider::class.java, appWidgetIds)
    }
}
