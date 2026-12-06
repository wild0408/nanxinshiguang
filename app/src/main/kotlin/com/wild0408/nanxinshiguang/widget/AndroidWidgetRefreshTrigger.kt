package com.wild0408.nanxinshiguang.widget

import android.content.Context
import com.wild0408.nanxinshiguang.core.common.AppCoroutineScope
import com.wild0408.nanxinshiguang.core.common.ScheduleWidgetRefreshReason
import com.wild0408.nanxinshiguang.core.common.WidgetRefreshTrigger
import com.wild0408.nanxinshiguang.widget.bulletin.BulletinWidgetPrefs
import com.wild0408.nanxinshiguang.widget.bulletin.BulletinWidgetUpdateHelper
import com.wild0408.nanxinshiguang.widget.electricity.ElectricityWidgetUpdateHelper
import kotlinx.coroutines.launch
import org.koin.core.annotation.Single

/**
 * Android 桌面小组件刷新触发实现，将 `core.common.WidgetRefreshTrigger` 委托给各具体小组件更新器。
 */
@Single
class AndroidWidgetRefreshTrigger(
    private val context: Context,
    private val appCoroutineScope: AppCoroutineScope,
) : WidgetRefreshTrigger {

    override suspend fun refreshScheduleWidgets(reason: ScheduleWidgetRefreshReason) {
        updateAllWidgets(context, reason.toWidgetUpdateReason())
    }

    override fun notifyElectricityUpdated() {
        appCoroutineScope.launch {
            runCatching { ElectricityWidgetUpdateHelper.updateWidgets(context) }
        }
    }

    override fun notifyBulletinUpdated() {
        appCoroutineScope.launch {
            runCatching {
                BulletinWidgetUpdateHelper.updateWidgets(context, allowBackgroundFetch = false)
            }
        }
    }

    override fun recordBulletinLastFetchMs(timestampMs: Long) {
        runCatching { BulletinWidgetPrefs.setLastFetchMs(context, timestampMs) }
    }

    private fun ScheduleWidgetRefreshReason.toWidgetUpdateReason(): WidgetUpdateReason = when (this) {
        ScheduleWidgetRefreshReason.COURSE_CHANGED -> WidgetUpdateReason.COURSE_CHANGED
        ScheduleWidgetRefreshReason.DAY_CHANGED -> WidgetUpdateReason.DAY_CHANGED
        ScheduleWidgetRefreshReason.TIMEZONE_CHANGED -> WidgetUpdateReason.TIMEZONE_CHANGED
        ScheduleWidgetRefreshReason.BOOT_COMPLETED -> WidgetUpdateReason.BOOT_COMPLETED
        ScheduleWidgetRefreshReason.MANUAL -> WidgetUpdateReason.MANUAL
        ScheduleWidgetRefreshReason.PERIODIC -> WidgetUpdateReason.PERIODIC
        ScheduleWidgetRefreshReason.RESIZE -> WidgetUpdateReason.RESIZE
    }
}
