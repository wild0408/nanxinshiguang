package com.wild0408.nanxinshiguang.core.host

import android.content.Context
import android.content.Intent
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.platform.oem.ExternalFileImportBus
import com.wild0408.nanxinshiguang.core.platform.oem.IncomingFileKind
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.service.tile.ClassDndTileService
import com.wild0408.nanxinshiguang.service.tile.SevenMaScanTileService
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import com.wild0408.nanxinshiguang.widget.bulletin.BulletinWidgetRenderer
import com.wild0408.nanxinshiguang.widget.electricity.ElectricityWidgetRenderer
import com.wild0408.nanxinshiguang.widget.express.ExpressWidgetRenderer

/**
 * Android 宿主 Intent / 桌面微件 / 快捷方式 / 控制中心磁贴 / 外部文件导入的统一深链解析器。
 */
internal object AndroidDeepLinkParser {

    fun parse(context: Context, intent: Intent?): Destination? {
        val safeIntent = intent ?: return null
        val extra = safeIntent.getStringExtra("extra_destination")
            ?: safeIntent.getStringExtra(ElectricityWidgetRenderer.EXTRA_DESTINATION)
        if (extra == null) {
            return when (ExternalFileImportBus.handleIncomingIntent(context, safeIntent)) {
                IncomingFileKind.SCHEDULE_JSON -> Destination.CourseTableConversion
                IncomingFileKind.PORTAL_CREDENTIAL -> Destination.PortalAccount
                IncomingFileKind.UNKNOWN -> {
                    ToastManager.show("暂不支持该文件格式，请选择南信拾光课表 JSON 或门户密钥文件")
                    null
                }
                null -> null
            }
        }
        return when (extra) {
            WidgetCourseHelper.DESTINATION_TODAY_SCHEDULE -> Destination.TodaySchedule
            WidgetCourseHelper.DESTINATION_COURSE_SCHEDULE -> Destination.CourseSchedule
            ElectricityWidgetRenderer.DESTINATION_ELECTRICITY -> Destination.ElectricityCenter
            "campus_card" -> Destination.CampusCard
            "portal_qr_scan" -> Destination.PortalQrScan
            ExpressWidgetRenderer.DESTINATION_EXPRESS -> Destination.ExpressDelivery
            SevenMaScanTileService.DESTINATION_SEVENMA -> Destination.SevenMa(autoOpenScan = false)
            SevenMaScanTileService.DESTINATION_SEVENMA_SCAN -> Destination.SevenMa(autoOpenScan = true)
            ClassDndTileService.DESTINATION_NOTIFICATION_SETTINGS -> Destination.NotificationSettings
            BulletinNotificationScheduler.DESTINATION_BULLETIN -> {
                val openSubscribed = safeIntent.getBooleanExtra(
                    BulletinWidgetRenderer.EXTRA_BULLETIN_SUBSCRIBED_TAB,
                    true,
                )
                Destination.Bulletin(initialSubscribedTab = openSubscribed)
            }
            BulletinNotificationScheduler.DESTINATION_BULLETIN_DETAIL -> {
                val url = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_URL)
                    ?: return Destination.Bulletin(true)
                val title = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_TITLE).orEmpty()
                val id = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_ID)
                    ?: url.hashCode().toString()
                Destination.BulletinDetail(
                    id = id,
                    title = title,
                    url = url,
                    publisher = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_PUBLISHER).orEmpty(),
                    publishDate = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_DATE).orEmpty(),
                    categoryLabel = safeIntent.getStringExtra(BulletinNotificationScheduler.EXTRA_BULLETIN_CATEGORY).orEmpty(),
                )
            }
            else -> null
        }
    }
}
