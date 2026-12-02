package com.wild0408.nanxinshiguang.widget.bulletin

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.wild0408.nanxinshiguang.widget.BaseWidgetProvider

/**
 * 信息公告（4x2 / 4xN 可滚动）桌面小组件接收器
 */
class BulletinWidgetProvider : BaseWidgetProvider() {

    override suspend fun onWidgetUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        BulletinWidgetUpdateHelper.updateWidgets(
            context = context,
            allowBackgroundFetch = true,
            explicitIds = appWidgetIds,
        )
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val appContext = context.applicationContext
        appWidgetIds.forEach { id ->
            BulletinWidgetPrefs.removeWidget(appContext, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appContext = context.applicationContext
        when (intent.action) {
            BulletinWidgetRenderer.ACTION_REFRESH_BULLETIN -> {
                Toast.makeText(appContext, "正在刷新公告...", Toast.LENGTH_SHORT).show()
                runAsyncBroadcast(timeoutMs = 15_000L) {
                    BulletinWidgetUpdateHelper.forceRefresh(appContext)
                }
            }
            BulletinWidgetRenderer.ACTION_TOGGLE_MODE -> {
                val appWidgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID,
                )
                val targetRaw = intent.getStringExtra(BulletinWidgetRenderer.EXTRA_TARGET_MODE)
                val explicitTarget = targetRaw?.let { BulletinWidgetMode.fromRaw(it) }
                runAsyncBroadcast(timeoutMs = 10_000L) {
                    BulletinWidgetUpdateHelper.switchModeAndRefresh(appContext, appWidgetId, explicitTarget)
                }
            }
        }
    }
}
