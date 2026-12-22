package com.wild0408.nanxinshiguang.widget.express

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private object ExpressWidgetDependencies : KoinComponent {
    val expressRepository: ExpressRepository by inject()
}

object ExpressWidgetUpdateHelper {

    private const val TAG = "ExpressWidgetUpdate"

    suspend fun updateWidgets(context: Context) {
        try {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, ExpressWidgetProvider::class.java)
            val ids = appWidgetManager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val repo = ExpressWidgetDependencies.expressRepository
            repo.ensureLoaded()
            val pending = repo.state.value.pendingParcels
            ids.forEach { widgetId ->
                val views = ExpressWidgetRenderer.render(context, widgetId, pending)
                appWidgetManager.updateAppWidget(widgetId, views)
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    @Suppress("DEPRECATION")
                    appWidgetManager.notifyAppWidgetViewDataChanged(widgetId, R.id.lv_express_parcels)
                }
            }
        } catch (e: Exception) {
            AppLog.w(TAG, "刷新快递微件失败: ${e.message}", e)
        }
    }

    suspend fun syncAndUpdateWidgets(context: Context) {
        try {
            val repo = ExpressWidgetDependencies.expressRepository
            repo.ensureLoaded()
            if (repo.hasSmsPermission()) {
                repo.syncFromSms()
            }
            updateWidgets(context)
        } catch (e: Exception) {
            AppLog.w(TAG, "同步并刷新快递微件失败: ${e.message}", e)
        }
    }

    suspend fun markPickedUpAndUpdate(context: Context, parcelId: String) {
        try {
            val repo = ExpressWidgetDependencies.expressRepository
            repo.markParcelPickedUp(parcelId)
            updateWidgets(context)
        } catch (e: Exception) {
            AppLog.w(TAG, "微件标记快递已取失败: ${e.message}", e)
        }
    }
}
