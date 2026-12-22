package com.wild0408.nanxinshiguang.widget.express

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
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel

object ExpressWidgetRenderer {

    const val ACTION_REFRESH_EXPRESS = "com.wild0408.nanxinshiguang.ACTION_REFRESH_EXPRESS_WIDGET"
    const val ACTION_MARK_PICKED_UP = "com.wild0408.nanxinshiguang.ACTION_MARK_EXPRESS_PICKED_UP"
    const val ACTION_ITEM_CLICK = "com.wild0408.nanxinshiguang.ACTION_EXPRESS_WIDGET_ITEM_CLICK"
    const val EXTRA_PARCEL_ID = "extra_express_parcel_id"
    const val EXTRA_ITEM_ACTION = "extra_express_item_action"
    const val ITEM_ACTION_PICK = "pick"
    const val ITEM_ACTION_OPEN = "open"
    const val DESTINATION_EXPRESS = "express_delivery"

    private const val REQ_CODE_OPEN_BASE = 63100
    private const val REQ_CODE_REFRESH = 63110
    private const val REQ_CODE_ITEM_TEMPLATE_BASE = 63120

    fun render(
        context: Context,
        appWidgetId: Int,
        pendingParcels: List<ExpressParcel>,
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_express)
        val idOffset = appWidgetId and 0x0F

        // 1. 顶栏标题/留白与空态点击 -> 直达快递取件页
        val openPi = createOpenExpressPendingIntent(context, REQ_CODE_OPEN_BASE + idOffset)
        rv.setOnClickPendingIntent(R.id.btn_express_open, openPi)
        rv.setOnClickPendingIntent(R.id.header_express_spacer, openPi)
        rv.setOnClickPendingIntent(R.id.container_express_empty, openPi)

        // 2. 右上角圆形刷新按钮
        rv.setOnClickPendingIntent(R.id.btn_express_refresh, createRefreshPendingIntent(context))

        // 3. 列表项点击模板（区分支「点内容打开页面」与「点已取一键核销」）
        val templateIntent = Intent(context, ExpressWidgetProvider::class.java).apply {
            action = ACTION_ITEM_CLICK
        }
        val mutableFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val templatePi = PendingIntent.getBroadcast(
            context,
            REQ_CODE_ITEM_TEMPLATE_BASE + idOffset,
            templateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or mutableFlag,
        )
        rv.setPendingIntentTemplate(R.id.lv_express_parcels, templatePi)

        // 4. 顶栏徽章与驿站统计 + 可滚动列表 / 空态切换
        if (pendingParcels.isEmpty()) {
            rv.setViewVisibility(R.id.pill_express_pending, View.GONE)
            rv.setViewVisibility(R.id.pill_express_clear, View.VISIBLE)
            rv.setViewVisibility(R.id.tv_express_station_meta, View.GONE)
            rv.setViewVisibility(R.id.lv_express_parcels, View.GONE)
            rv.setViewVisibility(R.id.container_express_empty, View.VISIBLE)
            return rv
        }

        val stationCount = pendingParcels.map { it.station.trim() }.filter { it.isNotEmpty() }.distinct().size
        rv.setViewVisibility(R.id.pill_express_pending, View.VISIBLE)
        rv.setViewVisibility(R.id.pill_express_clear, View.GONE)
        rv.setTextViewText(
            R.id.tv_express_pending_badge,
            context.getString(R.string.widget_express_pending_badge, pendingParcels.size),
        )
        if (stationCount > 0) {
            rv.setViewVisibility(R.id.tv_express_station_meta, View.VISIBLE)
            rv.setTextViewText(
                R.id.tv_express_station_meta,
                context.getString(R.string.widget_express_station_count, stationCount),
            )
        } else {
            rv.setViewVisibility(R.id.tv_express_station_meta, View.GONE)
        }

        rv.setViewVisibility(R.id.container_express_empty, View.GONE)
        rv.setViewVisibility(R.id.lv_express_parcels, View.VISIBLE)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val builder = RemoteViews.RemoteCollectionItems.Builder()
                .setHasStableIds(true)
                .setViewTypeCount(1)
            pendingParcels.forEachIndexed { index, parcel ->
                val stableId = (parcel.id.hashCode().toLong() shl 16) xor index.toLong()
                builder.addItem(stableId, buildItemRemoteView(context, parcel))
            }
            rv.setRemoteAdapter(R.id.lv_express_parcels, builder.build())
        } else {
            val serviceIntent = Intent(context, ExpressRemoteViewsService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = Uri.parse("nanxin://express_list/$appWidgetId/${System.currentTimeMillis()}")
            }
            @Suppress("DEPRECATION")
            rv.setRemoteAdapter(R.id.lv_express_parcels, serviceIntent)
        }

        return rv
    }

    /**
     * 单条待取包裹列表项渲染（API 31+ RemoteCollectionItems 与 API 26-30 RemoteViewsService 共用）。
     */
    fun buildItemRemoteView(context: Context, parcel: ExpressParcel): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_item_express_node)
        rv.setTextViewText(R.id.tv_item_express_code, parcel.pickupCode)

        val carrier = parcel.carrier.trim().takeIf { it.isNotBlank() && it != "快递包裹" }
        if (carrier != null) {
            rv.setViewVisibility(R.id.tv_item_express_carrier, View.VISIBLE)
            rv.setTextViewText(R.id.tv_item_express_carrier, carrier)
        } else {
            rv.setViewVisibility(R.id.tv_item_express_carrier, View.GONE)
        }
        rv.setTextViewText(R.id.tv_item_express_station, parcel.station)

        // 点击主体区 -> 打开快递取件页
        val openFillIn = Intent().apply {
            putExtra(EXTRA_ITEM_ACTION, ITEM_ACTION_OPEN)
            putExtra(EXTRA_PARCEL_ID, parcel.id)
        }
        rv.setOnClickFillInIntent(R.id.item_express_content, openFillIn)

        // 点击右侧绿色「已取」胶囊 -> 立即标记该包裹已取
        val pickFillIn = Intent().apply {
            putExtra(EXTRA_ITEM_ACTION, ITEM_ACTION_PICK)
            putExtra(EXTRA_PARCEL_ID, parcel.id)
        }
        rv.setOnClickFillInIntent(R.id.btn_item_express_pick, pickFillIn)
        return rv
    }

    private fun createOpenExpressPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("extra_destination", DESTINATION_EXPRESS)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createRefreshPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ExpressWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_EXPRESS
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_CODE_REFRESH,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
