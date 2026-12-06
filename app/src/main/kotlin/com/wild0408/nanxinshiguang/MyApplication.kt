package com.wild0408.nanxinshiguang

import android.app.Application
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory
import androidx.work.ExistingPeriodicWorkPolicy
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.core.di.DatabaseModule
import com.wild0408.nanxinshiguang.core.di.DataStoreModule
import com.wild0408.nanxinshiguang.core.di.SharedModule
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.ScheduleMaintenanceWorker
import com.wild0408.nanxinshiguang.core.sync.AppStartupPreloader
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateApkInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
        AppStrings.init(this)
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

        // 在首帧绘制前并发预热设置、课表、作息与壁纸，消除冷启动空白闪烁
        get<AppStartupPreloader>().startPreload()
    }
}
