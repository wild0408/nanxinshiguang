package com.wild0408.nanxinshiguang.widget.bulletin

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.View
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object BulletinWidgetRenderer {

    const val ACTION_REFRESH_BULLETIN = "com.wild0408.nanxinshiguang.ACTION_REFRESH_BULLETIN_WIDGET"
    const val ACTION_TOGGLE_MODE = "com.wild0408.nanxinshiguang.ACTION_TOGGLE_BULLETIN_WIDGET_MODE"
    const val EXTRA_TARGET_MODE = "extra_bulletin_target_mode"
    const val EXTRA_BULLETIN_SUBSCRIBED_TAB = "extra_bulletin_subscribed_tab"

    private const val REQ_CODE_OPEN_LIST_BASE = 300
    private const val REQ_CODE_ITEM_TEMPLATE_BASE = 340
    private const val REQ_CODE_TOGGLE_TO_ALL_BASE = 360
    private const val REQ_CODE_TOGGLE_TO_SUB_BASE = 380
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
        val idOffset = appWidgetId and 0x0F

        // 1. 打开列表区与空态区域点击 -> 打开信息公告列表页并定位对应 Tab（避免与按钮形成嵌套点击）
        val openListPendingIntent = createOpenListPendingIntent(
            context = context,
            requestCode = REQ_CODE_OPEN_LIST_BASE + idOffset,
            openSubscribedTab = isSubscribedMode,
        )
        rv.setOnClickPendingIntent(R.id.btn_open_list, openListPendingIntent)
        rv.setOnClickPendingIntent(R.id.header_spacer, openListPendingIntent)
        rv.setOnClickPendingIntent(R.id.container_empty, openListPendingIntent)

        // 2. 静态双胶囊分别绑定显式目标模式，杜绝连点翻转与动态换背景不生效问题
        rv.setOnClickPendingIntent(
            R.id.btn_mode_subscribed,
            createSwitchModePendingIntent(
                context = context,
                appWidgetId = appWidgetId,
                targetMode = BulletinWidgetMode.ALL,
                requestCode = REQ_CODE_TOGGLE_TO_ALL_BASE + idOffset,
            ),
        )
        rv.setOnClickPendingIntent(
            R.id.btn_mode_all,
            createSwitchModePendingIntent(
                context = context,
                appWidgetId = appWidgetId,
                targetMode = BulletinWidgetMode.SUBSCRIBED,
                requestCode = REQ_CODE_TOGGLE_TO_SUB_BASE + idOffset,
            ),
        )
        rv.setViewVisibility(R.id.btn_mode_subscribed, if (isSubscribedMode) View.VISIBLE else View.GONE)
        rv.setViewVisibility(R.id.btn_mode_all, if (isSubscribedMode) View.GONE else View.VISIBLE)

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

        // 4. 顶部右侧状态文案：优先展示未读条数，全部已读时显示相对更新时间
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

        // 5. 单条直达详情的显式 Mutable PendingIntentTemplate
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

        // 6. 列表与空态渲染：API 31+ 使用现代内联 RemoteCollectionItems 原子更新，杜绝跨进程列表滞后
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

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val builder = RemoteViews.RemoteCollectionItems.Builder()
                    .setHasStableIds(true)
                    .setViewTypeCount(1)
                items.forEachIndexed { index, item ->
                    val stableId = (item.id.hashCode().toLong() shl 16) xor index.toLong()
                    builder.addItem(stableId, buildItemRemoteView(context, item, isRead = item.id in readIds))
                }
                rv.setRemoteAdapter(R.id.lv_bulletins, builder.build())
            } else {
                val serviceIntent = Intent(context, BulletinRemoteViewsService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = Uri.parse(
                        "nanxin://bulletin_list/$appWidgetId/${effectiveMode.raw}/${System.currentTimeMillis()}",
                    )
                }
                @Suppress("DEPRECATION")
                rv.setRemoteAdapter(R.id.lv_bulletins, serviceIntent)
            }
        }

        return rv
    }

    /**
     * 单条公告列表项渲染（同时供 API 31+ RemoteCollectionItems 与 API 26-30 RemoteViewsService 复用）。
     */
    fun buildItemRemoteView(
        context: Context,
        item: BulletinItem,
        isRead: Boolean,
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_item_bulletin_node)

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

    private fun createSwitchModePendingIntent(
        context: Context,
        appWidgetId: Int,
        targetMode: BulletinWidgetMode,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, BulletinWidgetProvider::class.java).apply {
            action = ACTION_TOGGLE_MODE
            data = Uri.parse("nanxin://bulletin_mode/$appWidgetId/${targetMode.raw}")
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(EXTRA_TARGET_MODE, targetMode.raw)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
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

    private fun formatShortDate(rawDate: String): String {
        val trimmed = rawDate.trim()
        return if (trimmed.length >= 10 && trimmed[4] == '-' && trimmed[7] == '-') {
            trimmed.substring(5, 10)
        } else {
            trimmed
        }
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
