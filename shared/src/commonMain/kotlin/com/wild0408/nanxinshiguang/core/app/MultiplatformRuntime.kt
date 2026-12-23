package com.wild0408.nanxinshiguang.core.app

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.storage.defaultPlatformCacheDir
import com.wild0408.nanxinshiguang.core.storage.defaultPlatformDataDir
import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
import com.wild0408.nanxinshiguang.feature.bus.data.createBusRepository
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapClient
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSmsReader
import com.wild0408.nanxinshiguang.feature.express.data.NoOpExpressSmsReader
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuoteApi
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformDailyQuoteRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.createDailyQuoteApi
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherApi
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.createCampusWeatherApi
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefsRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okio.Path

/**
 * 跨平台统一运行时容器（供 Desktop / iOS / HarmonyOS 共享装配真实持久化仓库与纯 Ktor 客户端）。
 */
class MultiplatformRuntime(
    val filesDir: Path = defaultPlatformDataDir(),
    val cacheDir: Path = defaultPlatformCacheDir(),
    val dispatchers: AppDispatchers = DefaultAppDispatchers,
    smsReader: ExpressSmsReader = NoOpExpressSmsReader,
) {
    val prefsRepository: MultiplatformAppPrefsRepository =
        MultiplatformAppPrefsRepository(filesDir = filesDir, dispatchers = dispatchers)

    val scheduleRepository: MultiplatformScheduleRepository =
        MultiplatformScheduleRepository(filesDir = filesDir, dispatchers = dispatchers)

    val serviceLayoutRepository: ServiceLayoutRepository =
        ServiceLayoutRepository(filesDir = filesDir, dispatchers = dispatchers)

    val weatherApi: CampusWeatherApi = createCampusWeatherApi()

    val weatherRepository: CampusWeatherRepository =
        CampusWeatherRepository(api = weatherApi, filesDir = filesDir, dispatchers = dispatchers)

    val expressRepository: ExpressRepository =
        ExpressRepository(smsReader = smsReader, filesDir = filesDir, dispatchers = dispatchers)

    val dailyQuoteApi: DailyQuoteApi = createDailyQuoteApi()

    val dailyQuoteRepository: MultiplatformDailyQuoteRepository =
        MultiplatformDailyQuoteRepository(api = dailyQuoteApi, filesDir = filesDir, dispatchers = dispatchers)

    val busRepository: BusRepository by lazy { createBusRepository() }

    val campusMapClient: CampusMapClient by lazy { CampusMapClient() }

    /** 启动并发预热本地持久化状态（设置、课表、Bento 布局、快递包裹、天气缓存）。 */
    suspend fun warmLoad() = coroutineScope {
        listOf(
            async { prefsRepository.ensureLoaded() },
            async { scheduleRepository.ensureLoaded() },
            async { serviceLayoutRepository.ensureLoaded() },
            async { expressRepository.ensureLoaded() },
            async { weatherRepository.ensureLoaded() },
        ).awaitAll()
    }
}
