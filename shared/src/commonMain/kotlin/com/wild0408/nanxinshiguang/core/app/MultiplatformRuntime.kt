package com.wild0408.nanxinshiguang.core.app

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import com.wild0408.nanxinshiguang.core.storage.FileSecureVault
import com.wild0408.nanxinshiguang.core.storage.SecureVault
import com.wild0408.nanxinshiguang.core.storage.defaultPlatformCacheDir
import com.wild0408.nanxinshiguang.core.storage.defaultPlatformDataDir
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnEngine
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnHttpRoute
import com.wild0408.nanxinshiguang.core.vpn.isSharedVpnPlatformEnabled
import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
import com.wild0408.nanxinshiguang.feature.bus.data.createBusRepository
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinPublicClient
import com.wild0408.nanxinshiguang.feature.bulletin.data.SharedBulletinRepository
import com.wild0408.nanxinshiguang.feature.library.data.KtorLibraryClient
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardApi
import com.wild0408.nanxinshiguang.feature.campuscard.data.createCampusCardApi
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityApi
import com.wild0408.nanxinshiguang.feature.electricity.data.createElectricityApi
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniClient
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaApiClient
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapClient
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapCache
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSmsReader
import com.wild0408.nanxinshiguang.feature.express.data.NoOpExpressSmsReader
import com.wild0408.nanxinshiguang.feature.portal.data.FilePortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalNativeBinder
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCastgcStore
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialTransfer
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuoteApi
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformDailyQuoteRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleRepository
import com.wild0408.nanxinshiguang.feature.schedule.data.createDailyQuoteApi
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherApi
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.createCampusWeatherApi
import com.wild0408.nanxinshiguang.feature.settings.data.MultiplatformAppPrefsRepository
import com.wild0408.nanxinshiguang.feature.settings.data.SharedWebDavBackupService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okio.Path

/**
 * 跨平台统一运行时容器（供 Desktop / iOS / HarmonyOS 共享装配真实持久化仓库、加密门户认证与纯 Ktor 客户端）。
 */
class MultiplatformRuntime(
    val filesDir: Path = defaultPlatformDataDir(),
    val cacheDir: Path = defaultPlatformCacheDir(),
    val dispatchers: AppDispatchers = DefaultAppDispatchers,
    smsReader: ExpressSmsReader = NoOpExpressSmsReader,
    val secureVault: SecureVault = FileSecureVault(filesDir = filesDir),
) {
    val prefsRepository: MultiplatformAppPrefsRepository =
        MultiplatformAppPrefsRepository(filesDir = filesDir, dispatchers = dispatchers)

    val scheduleRepository: MultiplatformScheduleRepository =
        MultiplatformScheduleRepository(filesDir = filesDir, dispatchers = dispatchers)

    val webDavBackupService: SharedWebDavBackupService =
        SharedWebDavBackupService(
            filesDir = filesDir,
            cacheDir = cacheDir,
            secureVault = secureVault,
            scheduleRepository = scheduleRepository,
            dispatchers = dispatchers,
        )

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

    val portalCredentialRepository: PortalCredentialRepository =
        FilePortalCredentialRepository(
            filesDir = filesDir,
            secureVault = secureVault,
            dispatchers = dispatchers,
        )

    val portalCredentialTransfer: PortalCredentialTransfer = PortalCredentialTransfer()

    val portalCastgcStore: PortalCastgcStore =
        PortalCastgcStore(filesDir = filesDir, secureVault = secureVault)

    val portalSession: KtorPortalSession by lazy {
        KtorPortalSession(
            repository = portalCredentialRepository,
            filesDir = filesDir,
            secureVault = secureVault,
            castgcStore = portalCastgcStore,
            dispatchers = dispatchers,
            vpnRoute = createVpnRoute(
                connectTimeoutMs = 15_000L,
                requestTimeoutMs = 25_000L,
                socketTimeoutMs = 25_000L,
                followRedirects = false,
            ),
        )
    }

    /**
     * 共享端校园 VPN 运行时（当前 iOS 启用；JVM/桌面保持直连）。
     * 注意：通过 lambda 延迟引用 [portalSession]，避免与门户会话的 VPN 路由形成构造期循环依赖。
     */
    val campusVpnEngine: CampusVpnEngine? by lazy {
        if (!isSharedVpnPlatformEnabled) {
            null
        } else {
            CampusVpnEngine(
                portalSessionProvider = { portalSession },
                repository = portalCredentialRepository,
            )
        }
    }

    private fun createVpnRoute(
        connectTimeoutMs: Long,
        requestTimeoutMs: Long,
        socketTimeoutMs: Long,
        followRedirects: Boolean,
    ): CampusVpnHttpRoute = CampusVpnHttpRoute(
        engineProvider = { campusVpnEngine },
        tunnelClientFactory = { proxyPort ->
            HttpClientFactory.createTunneledClient(
                proxyPort = proxyPort,
                connectTimeoutMs = connectTimeoutMs,
                requestTimeoutMs = requestTimeoutMs,
                socketTimeoutMs = socketTimeoutMs,
                followRedirects = followRedirects,
            )
        },
    )

    val busRepository: BusRepository by lazy { createBusRepository() }

    val campusMapClient: CampusMapClient by lazy { CampusMapClient() }
    val campusMapCache: CampusMapCache by lazy {
        CampusMapCache(
            client = campusMapClient,
            filesDir = filesDir,
            cacheDir = cacheDir,
        )
    }

    /** 公开校园公告客户端，桌面端和其他 KMP 宿主共用。 */
    val bulletinClient: BulletinPublicClient by lazy {
        BulletinPublicClient(
            vpnRoute = createVpnRoute(
                connectTimeoutMs = 10_000L,
                requestTimeoutMs = 15_000L,
                socketTimeoutMs = 15_000L,
                followRedirects = true,
            ),
        )
    }
    val bulletinRepository: SharedBulletinRepository by lazy {
        SharedBulletinRepository(
            client = bulletinClient,
            filesDir = filesDir,
            cacheDir = cacheDir,
            dispatchers = dispatchers,
        )
    }
    val libraryClient: KtorLibraryClient by lazy {
        KtorLibraryClient(
            vpnRoute = createVpnRoute(
                connectTimeoutMs = 10_000L,
                requestTimeoutMs = 15_000L,
                socketTimeoutMs = 15_000L,
                followRedirects = true,
            ),
        )
    }
    val pocketUniClient: PocketUniClient by lazy { PocketUniClient() }
    val sevenMaClient: SevenMaApiClient by lazy { SevenMaApiClient() }
    val pocketSession by lazy {
        com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniSession(pocketUniClient, filesDir, secureVault)
    }
    val sevenSession by lazy {
        com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSession(sevenMaClient, filesDir, secureVault)
    }
    val electricityApi: ElectricityApi by lazy { createElectricityApi() }
    val campusCardApi: CampusCardApi by lazy { createCampusCardApi() }

    /** 创建单次统一门户原生登录绑定会话（使用完毕后由调用方 `close()` 释放）。 */
    fun createPortalNativeBinder(): KtorPortalNativeBinder =
        KtorPortalNativeBinder(
            filesDir = filesDir,
            secureVault = secureVault,
            dispatchers = dispatchers,
        )

    /**
     * 启动并发预热本地持久化状态（设置、课表、Bento 布局、快递包裹、天气缓存、统一门户加密凭据）。
     *
     * 各项预热互不阻塞且单项失败不影响其余项；VPN 自动连接由共享根入口监听门户绑定状态后立即触发，
     * 不等待天气等可能触发网络请求的预热完成。
     */
    suspend fun warmLoad() = coroutineScope {
        listOf(
            async { preload("prefs") { prefsRepository.ensureLoaded() } },
            async { preload("schedule") { scheduleRepository.ensureLoaded() } },
            async { preload("service_layout") { serviceLayoutRepository.ensureLoaded() } },
            async { preload("express") { expressRepository.ensureLoaded() } },
            async { preload("weather") { weatherRepository.ensureLoaded() } },
            async { preload("portal_credentials") { portalCredentialRepository.load() } },
            async { preload("bulletin_state") { bulletinRepository.ensureLoaded() } },
            async { preload("pocket_uni") { pocketSession.load() } },
            async { preload("seven_ma") { sevenSession.load() } },
        ).awaitAll()
    }

    private suspend fun preload(name: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AppLog.w(TAG, "preload $name failed: ${e::class.simpleName}: ${e.message}")
        }
    }

    private companion object {
        const val TAG = "MultiplatformRuntime"
    }
}
