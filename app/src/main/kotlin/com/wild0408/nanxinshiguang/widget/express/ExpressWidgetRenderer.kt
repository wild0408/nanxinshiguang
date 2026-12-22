package com.wild0408.nanxinshiguang.widget.express

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel

object ExpressWidgetRenderer {

    const val ACTION_REFRESH_EXPRESS = "com.wild0408.nanxinshiguang.ACTION_REFRESH_EXPRESS_WIDGET"
    const val ACTION_MARK_PICKED_UP = "com.wild0408.nanxinshiguang.ACTION_MARK_EXPRESS_PICKED_UP"
    const val EXTRA_PARCEL_ID = "extra_express_parcel_id"
    const val DESTINATION_EXPRESS = "express_delivery"

    private data class RowIds(
        val containerId: Int,
        val codeId: Int,
        val stationId: Int,
        val pickBtnId: Int,
        val requestCode: Int,
    )

    private val ROWS = listOf(
        RowIds(R.id.row_express_1, R.id.tv_code_1, R.id.tv_station_1, R.id.btn_pick_1, 63101),
        RowIds(R.id.row_express_2, R.id.tv_code_2, R.id.tv_station_2, R.id.btn_pick_2, 63102),
        RowIds(R.id.row_express_3, R.id.tv_code_3, R.id.tv_station_3, R.id.btn_pick_3, 63103),
    )

    fun render(context: Context, pendingParcels: List<ExpressParcel>): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_express)

        rv.setOnClickPendingIntent(
            R.id.widget_express_root,
            createOpenExpressPendingIntent(context),
        )
        rv.setOnClickPendingIntent(
            R.id.btn_express_refresh,
            createRefreshPendingIntent(context),
        )

        if (pendingParcels.isEmpty()) {
            rv.setTextViewText(
                R.id.tv_express_pending_badge,
                context.getString(R.string.widget_express_zero_badge),
            )
            rv.setViewVisibility(R.id.container_express_list, View.GONE)
            rv.setViewVisibility(R.id.container_express_empty, View.VISIBLE)
            return rv
        }

        rv.setTextViewText(
            R.id.tv_express_pending_badge,
            context.getString(R.string.widget_express_pending_badge, pendingParcels.size),
        )
        rv.setViewVisibility(R.id.container_express_empty, View.GONE)
        rv.setViewVisibility(R.id.container_express_list, View.VISIBLE)

        ROWS.forEachIndexed { idx, row ->
            val parcel = pendingParcels.getOrNull(idx)
            if (parcel == null) {
                rv.setViewVisibility(row.containerId, View.GONE)
            } else {
                rv.setViewVisibility(row.containerId, View.VISIBLE)
                rv.setTextViewText(row.codeId, parcel.pickupCode)
                rv.setTextViewText(row.stationId, parcel.station)
                rv.setOnClickPendingIntent(
                    row.pickBtnId,
                    createMarkPickedPendingIntent(context, parcel.id, row.requestCode),
                )
            }
        }
        return rv
    }

    private fun createOpenExpressPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("extra_destination", DESTINATION_EXPRESS)
        }
        return PendingIntent.getActivity(
            context,
            63100,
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
            63110,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createMarkPickedPendingIntent(
        context: Context,
        parcelId: String,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, ExpressWidgetProvider::class.java).apply {
            action = ACTION_MARK_PICKED_UP
            putExtra(EXTRA_PARCEL_ID, parcelId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
