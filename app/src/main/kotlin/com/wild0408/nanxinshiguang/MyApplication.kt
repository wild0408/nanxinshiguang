package com.wild0408.nanxinshiguang

import android.app.Application
import androidx.work.Configuration
import androidx.work.DelegatingWorkerFactory
import com.wild0408.nanxinshiguang.core.di.DataStoreModule
import com.wild0408.nanxinshiguang.core.di.DatabaseModule
import com.wild0408.nanxinshiguang.core.di.SharedModule
import com.wild0408.nanxinshiguang.core.host.AndroidHostBootstrap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.androidx.workmanager.factory.KoinWorkerFactory
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.KoinApplication
import org.koin.core.annotation.Module
import org.koin.plugin.module.dsl.startKoin

@Module(
    includes = [
        SharedModule::class,
        DatabaseModule::class,
        DataStoreModule::class,
    ],
)
@ComponentScan("com.wild0408.nanxinshiguang")
class AppModule

@KoinApplication(modules = [AppModule::class])
class ScheduleAppConfig

/**
 * Android KMP 宿主应用入口：
 * 仅负责 Koin 依赖图装配、WorkManager 工厂挂载及委派 [AndroidHostBootstrap] 完成平台桥接初始化。
 */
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
        AndroidHostBootstrap.installPlatformBridges(this)

        startKoin<ScheduleAppConfig> {
            androidLogger()
            androidContext(this@MyApplication)
        }

        AndroidHostBootstrap.startHostServices(this, appScope)
    }
}
