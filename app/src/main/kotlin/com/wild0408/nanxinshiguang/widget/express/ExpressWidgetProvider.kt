package com.wild0408.nanxinshiguang.widget.express

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.wild0408.nanxinshiguang.MainActivity
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.widget.BaseWidgetProvider

class ExpressWidgetProvider : BaseWidgetProvider() {

    override suspend fun onWidgetUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        ExpressWidgetUpdateHelper.updateWidgets(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appContext = context.applicationContext
        when (intent.action) {
            ExpressWidgetRenderer.ACTION_REFRESH_EXPRESS -> {
                Toast.makeText(
                    appContext,
                    appContext.getString(R.string.widget_express_syncing_toast),
                    Toast.LENGTH_SHORT,
                ).show()
                runAsyncBroadcast(timeoutMs = 12_000L) {
                    ExpressWidgetUpdateHelper.syncAndUpdateWidgets(appContext)
                }
            }

            ExpressWidgetRenderer.ACTION_MARK_PICKED_UP -> {
                val parcelId = intent.getStringExtra(ExpressWidgetRenderer.EXTRA_PARCEL_ID)
                if (!parcelId.isNullOrBlank()) {
                    handleMarkPickedUp(appContext, parcelId)
                }
            }

            ExpressWidgetRenderer.ACTION_ITEM_CLICK -> {
                val itemAction = intent.getStringExtra(ExpressWidgetRenderer.EXTRA_ITEM_ACTION)
                val parcelId = intent.getStringExtra(ExpressWidgetRenderer.EXTRA_PARCEL_ID)
                if (itemAction == ExpressWidgetRenderer.ITEM_ACTION_PICK && !parcelId.isNullOrBlank()) {
                    handleMarkPickedUp(appContext, parcelId)
                } else {
                    val launch = Intent(appContext, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra("extra_destination", ExpressWidgetRenderer.DESTINATION_EXPRESS)
                    }
                    runCatching { appContext.startActivity(launch) }
                }
            }
        }
    }

    private fun handleMarkPickedUp(appContext: Context, parcelId: String) {
        Toast.makeText(
            appContext,
            appContext.getString(R.string.express_marked_picked_up_toast),
            Toast.LENGTH_SHORT,
        ).show()
        runAsyncBroadcast(timeoutMs = 8_000L) {
            ExpressWidgetUpdateHelper.markPickedUpAndUpdate(appContext, parcelId)
        }
    }
}
