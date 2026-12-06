// WorkManagerHelper.kt
package com.wild0408.nanxinshiguang.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.wild0408.nanxinshiguang.core.common.AppLog
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.wild0408.nanxinshiguang.widget.bulletin.BulletinWidgetProvider
import com.wild0408.nanxinshiguang.widget.compact.CompactNativeProvider
import com.wild0408.nanxinshiguang.widget.double_days.DoubleDaysNativeProvider
import com.wild0408.nanxinshiguang.widget.electricity.ElectricityWidgetProvider
import com.wild0408.nanxinshiguang.widget.list_vertical.ListVerticalNativeProvider
import com.wild0408.nanxinshiguang.widget.tiny.TinyNativeProvider
import java.util.concurrent.TimeUnit

/**
 * 负责调度和取消小组件相关定期任务的通用帮助类。
 */
object WorkManagerHelper {

    private const val UI_UPDATE_WORK_NAME = "WidgetUiUpdateWorker_Periodic"
    private const val FULL_DATA_SYNC_WORK_NAME = "FullDataSyncWorker_Periodic"

    private val allWidgetProviders: List<Class<*>> = listOf(
        TinyNativeProvider::class.java,
        CompactNativeProvider::class.java,
        DoubleDaysNativeProvider::class.java,
        ListVerticalNativeProvider::class.java,
        ElectricityWidgetProvider.Compact::class.java,
        ElectricityWidgetProvider.Detailed::class.java,
        BulletinWidgetProvider::class.java,
    )

    /**
     * 检查桌面上是否仍存在任意一种（课表或电费）小组件实例。
     */
    fun hasAnyActiveWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return allWidgetProviders.any { providerClass ->
            manager.getAppWidgetIds(ComponentName(context, providerClass)).isNotEmpty()
        }
    }

    fun schedulePeriodicWork(context: Context) {
        AppLog.d("WidgetWorkManager", "正在调度小组件定期任务...")

        // 调度小组件UI更新任务 (每15分钟)
        val uiUpdateWorkRequest = PeriodicWorkRequestBuilder<WidgetUiUpdateWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UI_UPDATE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            uiUpdateWorkRequest
        )

        // 调度完整数据同步任务 (每天一次)
        val fullDataSyncWorkRequest = PeriodicWorkRequestBuilder<FullDataSyncWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            FULL_DATA_SYNC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            fullDataSyncWorkRequest
        )
    }

    fun cancelAllWork(context: Context) {
        AppLog.d("WidgetWorkManager", "正在取消所有小组件定期任务...")
        WorkManager.getInstance(context).cancelUniqueWork(UI_UPDATE_WORK_NAME)
        WorkManager.getInstance(context).cancelUniqueWork(FULL_DATA_SYNC_WORK_NAME)
    }
}
