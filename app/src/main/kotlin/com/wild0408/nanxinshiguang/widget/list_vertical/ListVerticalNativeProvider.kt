package com.wild0408.nanxinshiguang.widget.list_vertical

import android.appwidget.AppWidgetManager
import android.content.Context
import com.wild0408.nanxinshiguang.widget.BaseWidgetProvider
import com.wild0408.nanxinshiguang.widget.updateCourseWidgetType

/**
 * 垂直列表课表（4xN 可滚动）小组件接收器
 */
class ListVerticalNativeProvider : BaseWidgetProvider() {
    override suspend fun onWidgetUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateCourseWidgetType(context, ListVerticalNativeProvider::class.java, appWidgetIds)
    }
}
