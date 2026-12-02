package com.wild0408.nanxinshiguang.widget.bulletin

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.bulletin.BulletinItem
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object BulletinWidgetRenderer {

    const val ACTION_REFRESH_BULLETIN = "com.wild0408.nanxinshiguang.ACTION_REFRESH_BULLETIN_WIDGET"
    const val ACTION_TOGGLE_MODE = "com.wild0408.nanxinshiguang.ACTION_TOGGLE_BULLETIN_WIDGET_MODE"
    const val EXTRA_BULLETIN_SUBSCRIBED_TAB = "extra_bulletin_subscribed_tab"

    private const val REQ_CODE_OPEN_LIST_BASE = 300
    private const val REQ_CODE_ITEM_TEMPLATE_BASE = 340
    private const val REQ_CODE_TOGGLE_MODE_BASE = 380
    private const val REQ_CODE_REFRESH = 399

    fun render(
        context: Context,
        appWidgetId: Int,
        effectiveMode: BulletinWidgetMode,
        items: List<BulletinItem>,
        readIds: Set<String>,
        hasSubscriptionRules: Boolean,
        lastFetchMs: Long,
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_bulletin_native)
        val isSubscribedMode = effectiveMode == BulletinWidgetMode.SUBSCRIBED
        val idOffset = appWidgetId and 0x1F

        // 1. 顶部与空白区域点击 -> 打开信息公告列表页并定位对应 Tab
        val openListPendingIntent = createOpenListPendingIntent(
            context = context,
            requestCode = REQ_CODE_OPEN_LIST_BASE + idOffset,
            openSubscribedTab = isSubscribedMode,
        )
        rv.setOnClickPendingIntent(R.id.widget_root, openListPendingIntent)
        rv.setOnClickPendingIntent(R.id.header_bar, openListPendingIntent)
        rv.setOnClickPendingIntent(R.id.container_empty, openListPendingIntent)

        // 2. 模式胶囊点击 -> 桌面原地切换「已订阅 ↔ 全部」
        val toggleIntent = Intent(context, BulletinWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_MODE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val togglePendingIntent = PendingIntent.getBroadcast(
            context,
            REQ_CODE_TOGGLE_MODE_BASE + idOffset,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        rv.setOnClickPendingIntent(R.id.btn_mode_toggle, togglePendingIntent)

        // 3. 右上角无水波纹刷新按钮
        val refreshIntent = Intent(context, BulletinWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_BULLETIN
        }
        val refreshPendingIntent = PendingIntent.getBroadcast(
            context,
            REQ_CODE_REFRESH,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        rv.setOnClickPendingIntent(R.id.btn_refresh, refreshPendingIntent)

        // 4. 渲染模式胶囊样式
        if (isSubscribedMode) {
            rv.setInt(R.id.btn_mode_toggle, "setBackgroundResource", R.drawable.widget_pill_blue)
            rv.setViewVisibility(R.id.iv_mode_dot, View.VISIBLE)
            rv.setTextViewText(R.id.tv_mode_label, context.getString(R.string.widget_bulletin_mode_subscribed))
            WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_mode_label, R.color.widget_accent_blue)
        } else {
            rv.setInt(R.id.btn_mode_toggle, "setBackgroundResource", R.drawable.widget_pill_neutral)
            rv.setViewVisibility(R.id.iv_mode_dot, View.GONE)
            rv.setTextViewText(R.id.tv_mode_label, context.getString(R.string.widget_bulletin_mode_all))
            WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_mode_label, R.color.widget_text_secondary)
        }

        // 5. 顶部右侧状态文案：优先展示未读条数，全部已读时显示相对更新时间
        val unreadCount = items.count { it.id !in readIds }
        if (unreadCount > 0) {
            rv.setTextViewText(
                R.id.tv_header_meta,
                context.getString(R.string.widget_bulletin_unread_format, unreadCount),
            )
            WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_header_meta, R.color.widget_accent_blue)
        } else {
            rv.setTextViewText(R.id.tv_header_meta, formatRelativeTime(context, lastFetchMs))
            WidgetCourseHelper.setRemoteTextColorRes(context, rv, R.id.tv_header_meta, R.color.widget_text_hint)
        }

        // 6. 绑定原生可滚动 ListView 与单条直达详情的显式 Mutable PendingIntentTemplate
        val serviceIntent = Intent(context, BulletinRemoteViewsService::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
        }
        @Suppress("DEPRECATION")
        rv.setRemoteAdapter(R.id.lv_bulletins, serviceIntent)
        rv.setEmptyView(R.id.lv_bulletins, R.id.container_empty)

        val detailTemplateIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(
                BulletinNotificationScheduler.EXTRA_DESTINATION,
                BulletinNotificationScheduler.DESTINATION_BULLETIN_DETAIL,
            )
        }
        val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val detailTemplatePendingIntent = PendingIntent.getActivity(
            context,
            REQ_CODE_ITEM_TEMPLATE_BASE + idOffset,
            detailTemplateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
        )
        rv.setPendingIntentTemplate(R.id.lv_bulletins, detailTemplatePendingIntent)

        // 7. 列表与空态可见性
        if (items.isEmpty()) {
            rv.setViewVisibility(R.id.lv_bulletins, View.GONE)
            rv.setViewVisibility(R.id.container_empty, View.VISIBLE)
            val (emptyTitle, emptyMsg) = when {
                isSubscribedMode && !hasSubscriptionRules -> {
                    context.getString(R.string.widget_bulletin_empty_subscribed_title) to
                        context.getString(R.string.widget_bulletin_empty_subscribed_msg)
                }
                isSubscribedMode -> {
                    context.getString(R.string.widget_bulletin_empty_matched_title) to
                        context.getString(R.string.widget_bulletin_empty_matched_msg)
                }
                else -> {
                    context.getString(R.string.widget_bulletin_empty_cache_title) to
                        context.getString(R.string.widget_bulletin_empty_cache_msg)
                }
            }
            rv.setTextViewText(R.id.tv_empty_title, emptyTitle)
            rv.setTextViewText(R.id.tv_empty_msg, emptyMsg)
        } else {
            rv.setViewVisibility(R.id.lv_bulletins, View.VISIBLE)
            rv.setViewVisibility(R.id.container_empty, View.GONE)
        }

        return rv
    }

    private fun createOpenListPendingIntent(
        context: Context,
        requestCode: Int,
        openSubscribedTab: Boolean,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(
                BulletinNotificationScheduler.EXTRA_DESTINATION,
                BulletinNotificationScheduler.DESTINATION_BULLETIN,
            )
            putExtra(EXTRA_BULLETIN_SUBSCRIBED_TAB, openSubscribedTab)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun formatRelativeTime(context: Context, timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val diffSeconds = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSeconds < 60L -> context.getString(R.string.widget_electricity_updated_just_now)
            diffSeconds < 3600L -> "${diffSeconds / 60L}m前"
            diffSeconds < 86400L -> "${diffSeconds / 3600L}h前"
            else -> Instant.ofEpochMilli(timestampMs)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("MM-dd"))
        }
    }
}
