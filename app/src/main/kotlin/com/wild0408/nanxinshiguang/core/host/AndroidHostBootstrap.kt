package com.wild0408.nanxinshiguang.core.host

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import com.wild0408.nanxinshiguang.BuildConfig
import com.wild0408.nanxinshiguang.core.common.AppLogAndroidBridge
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.core.platform.AndroidDeviceProfileBridge
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.core.sync.AppStartupPreloader
import com.wild0408.nanxinshiguang.core.ui.components.AndroidToastBridge
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateApkInstaller
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRepository
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.service.ExpressNotificationListenerService
import com.wild0408.nanxinshiguang.service.SevenMaRideNotificationHelper
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.ScheduleMaintenanceWorker
import com.wild0408.nanxinshiguang.widget.express.ExpressWidgetUpdateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get

/**
 * Android KMP 宿主启动协调器：
 * 集中收敛所有 Android 专属平台桥接（日志、设备档案、Toast、ROM 识别、通知渠道、WorkManager、微件与实况通知），
 * 使 [com.wild0408.nanxinshiguang.MyApplication] 保持精简、与 iOS / Desktop / 鸿蒙宿主入口职责对称。
 */
internal object AndroidHostBootstrap {

    /** Koin 容器启动前必须就绪的轻量同步桥接。 */
    fun installPlatformBridges(application: Application) {
        AppLogAndroidBridge.install()
        AndroidDeviceProfileBridge.install()
        AndroidToastBridge.install(application)
        AppStrings.init(application)
        RomDetector.init(application)
        NotificationChannels.ensureAll(application)
    }

    /** Koin 容器就绪后挂载 Android 后台调度、桌面微件同步、骑行实况通知与首帧预热。 */
    fun startHostServices(
        application: Application,
        appScope: CoroutineScope,
    ) {
        // 后台恢复周期维护与公告订阅任务，避免主线程同步读 JSON 拖慢冷启动
        appScope.launch {
            UpdateApkInstaller.cleanupStaleApks(application, BuildConfig.VERSION_NAME)
            ScheduleMaintenanceWorker.ensurePeriodic(application)
            val bulletinRepo = application.get<BulletinRepository>()
            bulletinRepo.ensureLoaded()
            BulletinNotificationScheduler.syncSchedule(
                context = application,
                config = bulletinRepo.subscription.value,
                policy = ExistingPeriodicWorkPolicy.KEEP,
            )
        }

        // 快递数据变化自动刷新桌面微件（涵盖短信同步、通知栏监听、手动操作与驿站批量已取）
        ExpressNotificationListenerService.onExpressDataChangedCallback = { ctx ->
            appScope.launch {
                ExpressWidgetUpdateHelper.updateWidgets(ctx)
            }
        }
        appScope.launch {
            val expressRepo = application.get<ExpressRepository>()
            expressRepo.state.drop(1).collect {
                ExpressWidgetUpdateHelper.updateWidgets(application)
            }
        }

        // 7MA 骑行状态自动同步通知栏常驻实况卡片（骑行中常驻，还车后自动清除）
        appScope.launch {
            val sevenMaRepo = application.get<SevenMaRepository>()
            sevenMaRepo.overviewState.collect { overview ->
                SevenMaRideNotificationHelper.syncFromOverview(application, overview)
            }
        }

        // 在首帧绘制前并发预热设置、课表、作息与壁纸，消除冷启动空白闪烁
        application.get<AppStartupPreloader>().startPreload()
    }
}
