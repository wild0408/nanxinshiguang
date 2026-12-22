package com.wild0408.nanxinshiguang

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.activity.enableEdgeToEdge
import com.wild0408.nanxinshiguang.core.platform.AppLocaleManager
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyScheduleAutoSync
import com.wild0408.nanxinshiguang.core.platform.oem.ExternalFileImportBus
import com.wild0408.nanxinshiguang.core.platform.oem.IncomingFileKind
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.core.sync.RealtimeServiceRefreshCoordinator
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateCoordinator
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.NanxinApp
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.AndroidPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.widget.WidgetCourseHelper
import com.wild0408.nanxinshiguang.widget.bulletin.BulletinWidgetRenderer
import com.wild0408.nanxinshiguang.widget.electricity.ElectricityWidgetRenderer
import kotlinx.coroutines.flow.MutableStateFlow
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val targetDestinationFlow = MutableStateFlow<Destination?>(null)
    private val dailyScheduleAutoSync: DailyScheduleAutoSync by inject()
    private val updateCoordinator: UpdateCoordinator by inject()
    private val realtimeServiceRefreshCoordinator: RealtimeServiceRefreshCoordinator by inject()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        targetDestinationFlow.value = parseDestination(intent)

        setContent {
            val platformHost = remember(this) { AndroidPlatformUiHost(applicationContext) }
            CompositionLocalProvider(LocalPlatformUiHost provides platformHost) {
                NanxinApp(
                    targetDestinationFlow = targetDestinationFlow
                )
            }
        }

    }

    override fun onStart() {
        super.onStart()
        dailyScheduleAutoSync.triggerIfDue()
        lifecycleScope.launch(Dispatchers.IO) {
            realtimeServiceRefreshCoordinator.refreshOnAppStart()
        }
        updateCoordinator.triggerAutoCheckIfDue(BuildConfig.VERSION_NAME)
        com.wild0408.nanxinshiguang.service.CourseAlarmReceiver.reconcileActiveLiveNotification(this)
        com.wild0408.nanxinshiguang.widget.WidgetMidnightRefreshReceiver.scheduleNextMidnight(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseDestination(intent)?.let { dest ->
            targetDestinationFlow.value = dest
        }
    }

    private fun parseDestination(intent: Intent?): Destination? {
        val safeIntent = intent ?: return null
        val extra = safeIntent.getStringExtra("extra_destination")
            ?: safeIntent.getStringExtra(ElectricityWidgetRenderer.EXTRA_DESTINATION)
        if (extra == null) {
            return when (ExternalFileImportBus.handleIncomingIntent(this, safeIntent)) {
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
            com.wild0408.nanxinshiguang.widget.express.ExpressWidgetRenderer.DESTINATION_EXPRESS ->
                Destination.ExpressDelivery
            com.wild0408.nanxinshiguang.service.tile.SevenMaScanTileService.DESTINATION_SEVENMA ->
                Destination.SevenMa(autoOpenScan = false)
            com.wild0408.nanxinshiguang.service.tile.SevenMaScanTileService.DESTINATION_SEVENMA_SCAN ->
                Destination.SevenMa(autoOpenScan = true)
            com.wild0408.nanxinshiguang.service.tile.ClassDndTileService.DESTINATION_NOTIFICATION_SETTINGS ->
                Destination.NotificationSettings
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
