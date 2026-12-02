package com.wild0408.nanxinshiguang.widget.bulletin

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.bulletin.BulletinItem
import com.wild0408.nanxinshiguang.data.bulletin.BulletinRepository
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private object BulletinServiceDeps : KoinComponent {
    val repository: BulletinRepository by inject()
}

/**
 * 为信息公告桌面小组件提供原生可滚动 ListView 数据源。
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
            Log.e("BulletinViewsFactory", "加载公告列表数据失败", e)
            items = emptyList()
        }
    }

    override fun onDestroy() {
        items = emptyList()
    }

    override fun getCount(): Int = items.size

    override fun getViewAt(position: Int): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_item_bulletin_node)
        val item = items.getOrNull(position) ?: return rv

        val isRead = item.id in readIds
        if (isRead) {
            rv.setViewVisibility(R.id.iv_unread_dot, View.GONE)
            rv.setTextViewText(R.id.tv_bulletin_title, item.title)
            WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_bulletin_title, R.color.widget_text_secondary)
        } else {
            rv.setViewVisibility(R.id.iv_unread_dot, View.VISIBLE)
            val boldTitle = SpannableString(item.title).apply {
                setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            rv.setTextViewText(R.id.tv_bulletin_title, boldTitle)
            WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_bulletin_title, R.color.widget_text_primary)
        }

        val cleanCategory = item.categoryLabel.trim().removePrefix("[").removeSuffix("]").trim()
        if (cleanCategory.isNotEmpty()) {
            rv.setViewVisibility(R.id.tv_bulletin_category, View.VISIBLE)
            rv.setTextViewText(R.id.tv_bulletin_category, cleanCategory)
        } else {
            rv.setViewVisibility(R.id.tv_bulletin_category, View.GONE)
        }

        rv.setTextViewText(R.id.tv_bulletin_publisher, item.publisher)
        rv.setTextViewText(R.id.tv_bulletin_date, formatShortDate(item.publishDate))

        val fillInIntent = Intent().apply {
            putExtra(
                BulletinNotificationScheduler.EXTRA_DESTINATION,
                BulletinNotificationScheduler.DESTINATION_BULLETIN_DETAIL,
            )
            putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_ID, item.id)
            putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_TITLE, item.title)
            putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_URL, item.url)
            putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_PUBLISHER, item.publisher)
            putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_DATE, item.publishDate)
            putExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_CATEGORY, cleanCategory)
        }
        rv.setOnClickFillInIntent(R.id.item_root, fillInIntent)

        return rv
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long =
        items.getOrNull(position)?.id?.hashCode()?.toLong() ?: position.toLong()

    override fun hasStableIds(): Boolean = true

    private fun formatShortDate(rawDate: String): String {
        val trimmed = rawDate.trim()
        // 典型格式 YYYY-MM-DD -> MM-DD
        return if (trimmed.length >= 10 && trimmed[4] == '-' && trimmed[7] == '-') {
            trimmed.substring(5, 10)
        } else {
            trimmed
        }
    }
}
