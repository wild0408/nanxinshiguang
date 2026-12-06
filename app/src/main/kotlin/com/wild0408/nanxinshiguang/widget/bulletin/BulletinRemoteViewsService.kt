package com.wild0408.nanxinshiguang.widget.bulletin

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import com.wild0408.nanxinshiguang.core.common.AppLog
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private object BulletinServiceDeps : KoinComponent {
    val repository: BulletinRepository by inject()
}

/**
 * 为 API 26-30 信息公告桌面小组件提供可滚动 ListView 数据源（API 31+ 已由 RemoteCollectionItems 原子承载）。
 */
class BulletinRemoteViewsService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        return BulletinViewsFactory(applicationContext, appWidgetId)
    }
}

private class BulletinViewsFactory(
    private val context: Context,
    private val appWidgetId: Int,
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<BulletinItem> = emptyList()
    private var readIds: Set<String> = emptySet()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        try {
            val repository = BulletinServiceDeps.repository
            val hasRules = repository.subscription.value.hasRules
            val mode = BulletinWidgetPrefs.resolveEffectiveMode(context, appWidgetId, hasRules)
            items = BulletinWidgetUpdateHelper.loadCachedItemsForMode(repository, mode)
            readIds = repository.readIds.value
        } catch (e: Exception) {
            AppLog.e("BulletinViewsFactory", "加载公告列表数据失败", e)
            items = emptyList()
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = items.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_item_bulletin_node)
        return BulletinWidgetRenderer.buildItemRemoteView(
            context = context,
            item = item,
            isRead = item.id in readIds,
        )
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        items.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}
