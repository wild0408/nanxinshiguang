package com.wild0408.nanxinshiguang

import android.app.Application
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory
import androidx.work.ExistingPeriodicWorkPolicy
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRepository
import com.wild0408.nanxinshiguang.core.di.DatabaseModule
import com.wild0408.nanxinshiguang.core.di.DataStoreModule
import com.wild0408.nanxinshiguang.core.di.SharedModule
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.service.ExpressNotificationListenerService
import com.wild0408.nanxinshiguang.service.SevenMaRideNotificationHelper
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.ScheduleMaintenanceWorker
import com.wild0408.nanxinshiguang.core.sync.AppStartupPreloader
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateApkInstaller
import com.wild0408.nanxinshiguang.widget.express.ExpressWidgetUpdateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.androidx.workmanager.factory.KoinWorkerFactory
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.KoinApplication
import org.koin.core.annotation.Module
import org.koin.plugin.module.dsl.startKoin

@Module(includes = [
    SharedModule::class,
    DatabaseModule::class,
    DataStoreModule::class
])
@ComponentScan("com.wild0408.nanxinshiguang")
class AppModule

@KoinApplication(modules = [AppModule::class])
class ScheduleAppConfig

class MyApplication : Application(), Configuration.Provider {

    private val appScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    /**
     * 唯一的 WorkManager 配置源：直接挂载 KoinWorkerFactory，
     * 消除原先空壳 Configuration.Provider 与 workManagerFactory() 之间的初始化竞态。
     */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(
                DelegatingWorkerFactory().apply {
                    addFactory(KoinWorkerFactory())
                },
            )
            .build()

    override fun onCreate() {
        super.onCreate()
        com.wild0408.nanxinshiguang.core.common.AppLogAndroidBridge.install()
        com.wild0408.nanxinshiguang.core.platform.AndroidDeviceProfileBridge.install()
        com.wild0408.nanxinshiguang.core.ui.components.AndroidToastBridge.install(this)
        AppStrings.init(this)
        com.wild0408.nanxinshiguang.core.platform.oem.RomDetector.init(this)
        NotificationChannels.ensureAll(this)

        startKoin<ScheduleAppConfig> {
            androidLogger()
            androidContext(this@MyApplication)
        }

        // 在后台协程恢复周期维护与公告订阅任务，避免主线程同步读 bulletin_state_v1.json 拖慢冷启动
        appScope.launch {
            UpdateApkInstaller.cleanupStaleApks(this@MyApplication, BuildConfig.VERSION_NAME)
            ScheduleMaintenanceWorker.ensurePeriodic(this@MyApplication)
            val bulletinRepo = get<BulletinRepository>()
            bulletinRepo.ensureLoaded()
            val bulletinConfig = bulletinRepo.subscription.value
            BulletinNotificationScheduler.syncSchedule(
                context = this@MyApplication,
                config = bulletinConfig,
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
            val expressRepo = get<ExpressRepository>()
            expressRepo.state.drop(1).collect {
                ExpressWidgetUpdateHelper.updateWidgets(this@MyApplication)
            }
        }

        // 7MA 骑行状态自动同步通知栏常驻实况卡片（骑行中常驻，还车后自动清除）
        appScope.launch {
            val sevenMaRepo = get<SevenMaRepository>()
            sevenMaRepo.overviewState.collect { overview ->
                SevenMaRideNotificationHelper.syncFromOverview(this@MyApplication, overview)
            }
        }

        // 在首帧绘制前并发预热设置、课表、作息与壁纸，消除冷启动空白闪烁
        get<AppStartupPreloader>().startPreload()
    }
}
