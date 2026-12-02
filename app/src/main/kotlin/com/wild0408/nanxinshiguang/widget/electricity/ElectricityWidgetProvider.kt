package com.wild0408.nanxinshiguang.widget.electricity

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.wild0408.nanxinshiguang.widget.BaseWidgetProvider

abstract class ElectricityWidgetProvider : BaseWidgetProvider() {

    override suspend fun onWidgetUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        ElectricityWidgetUpdateHelper.updateWidgets(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ElectricityWidgetRenderer.ACTION_REFRESH_ELECTRICITY) {
            val appContext = context.applicationContext
            Toast.makeText(appContext, "正在更新电费数据...", Toast.LENGTH_SHORT).show()
            runAsyncBroadcast(timeoutMs = 15_000L) {
                ElectricityWidgetUpdateHelper.forceRefreshElectricity(appContext)
            }
        }
    }

    /** 精简版 2x2 AppWidgetReceiver */
    class Compact : ElectricityWidgetProvider()

    /** 详细版 4x2 AppWidgetReceiver */
    class Detailed : ElectricityWidgetProvider()
}
