package com.wild0408.nanxinshiguang.widget.tiny

import android.appwidget.AppWidgetManager
import android.content.Context
import com.wild0408.nanxinshiguang.widget.BaseWidgetProvider
import com.wild0408.nanxinshiguang.widget.updateCourseWidgetType

class TinyNativeProvider : BaseWidgetProvider() {
    override suspend fun onWidgetUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        updateCourseWidgetType(context, TinyNativeProvider::class.java, appWidgetIds)
    }
}
