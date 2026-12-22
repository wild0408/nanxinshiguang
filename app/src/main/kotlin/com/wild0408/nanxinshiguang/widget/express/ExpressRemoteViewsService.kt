package com.wild0408.nanxinshiguang.widget.express

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private object ExpressRemoteServiceDeps : KoinComponent {
    val repository: ExpressRepository by inject()
}

/**
 * 为 API 26-30 快递取件码桌面小组件提供可滚动 ListView 数据源（API 31+ 由 RemoteCollectionItems 原子承载）。
 */
class ExpressRemoteViewsService : RemoteViewsService() {

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        ExpressViewsFactory(applicationContext)
}

private class ExpressViewsFactory(
    private val context: Context,
) : RemoteViewsService.RemoteViewsFactory {

    private var items: List<ExpressParcel> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        try {
            items = ExpressRemoteServiceDeps.repository.state.value.pendingParcels
        } catch (e: Exception) {
            AppLog.w("ExpressViewsFactory", "加载快递小组件列表失败: ${e.message}", e)
            items = emptyList()
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val parcel = items.getOrNull(position)
            ?: return RemoteViews(context.packageName, R.layout.widget_item_express_node)
        return ExpressWidgetRenderer.buildItemRemoteView(context, parcel)
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        items.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true
}
