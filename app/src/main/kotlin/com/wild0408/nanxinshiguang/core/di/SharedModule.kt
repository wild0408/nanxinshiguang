package com.wild0408.nanxinshiguang.core.di

import android.content.Context
import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinPublicClient
import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
import com.wild0408.nanxinshiguang.feature.bus.data.createBusRepository
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityApi
import com.wild0408.nanxinshiguang.feature.electricity.data.createElectricityApi
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardApi
import com.wild0408.nanxinshiguang.feature.campuscard.data.createCampusCardApi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapClient
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressSmsReader
import com.wild0408.nanxinshiguang.feature.library.data.KtorLibraryClient
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniClient
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaApiClient
import com.wild0408.nanxinshiguang.feature.schedule.data.DailyQuoteApi
import com.wild0408.nanxinshiguang.feature.schedule.data.createDailyQuoteApi
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherApi
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutRepository
import com.wild0408.nanxinshiguang.feature.servicehub.data.createCampusWeatherApi
import com.wild0408.nanxinshiguang.core.network.AndroidBulletinHttpTransport
import com.wild0408.nanxinshiguang.core.network.AndroidCampusNetworkDetector
import com.wild0408.nanxinshiguang.core.network.AndroidLibraryHttpTransport
import com.wild0408.nanxinshiguang.core.network.CampusNetworkDetector
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.network.CampusVpnRuntimeBridge
import com.wild0408.nanxinshiguang.core.network.VpnAuthClient
import com.wild0408.nanxinshiguang.core.network.tunnel.KotlinVpnTunnel
import com.wild0408.nanxinshiguang.core.storage.SecureCrypto
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.feature.portal.data.createPortalSession
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummaryRepository
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsRepository
import com.wild0408.nanxinshiguang.feature.grade.data.DataStoreAcademicSummaryRepository
import com.wild0408.nanxinshiguang.feature.portal.data.DataStorePortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialTransfer
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateChecker
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateCoordinator
import com.wild0408.nanxinshiguang.feature.settings.data.UpdateDownloader
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import org.koin.core.annotation.Module
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

@Module
class SharedModule {

    @Single
    fun provideElectricityApi(): ElectricityApi = createElectricityApi()

    @Single
    fun provideCampusCardApi(): CampusCardApi = createCampusCardApi()

    /** 公交仓库全局单例：此前在页面内按需创建，导致每次进入页面都新建一个 HttpClient 且从不关闭。 */
    @Single
    fun provideBusRepository(): BusRepository = createBusRepository()

    /** 每日一言接口（自带超时与 JSON 反序列化） */
    @Single
    fun provideDailyQuoteApi(): DailyQuoteApi = createDailyQuoteApi()

    /** 南信大校园天气接口（Open-Meteo 校本部坐标，直连免密钥） */
    @Single
    fun provideCampusWeatherApi(): CampusWeatherApi = createCampusWeatherApi()

    /** 跨平台服务页 Bento 布局持久化仓库（来自 :shared） */
    @Single
    fun provideServiceLayoutRepository(
        @Named("FilesDir") filesDir: Path,
        dispatchers: AppDispatchers,
    ): ServiceLayoutRepository = ServiceLayoutRepository(
        filesDir = filesDir,
        dispatchers = dispatchers,
    )

    /** 跨平台校园天气与降水雷达仓库（来自 :shared） */
    @Single
    fun provideCampusWeatherRepository(
        api: CampusWeatherApi,
        @Named("FilesDir") filesDir: Path,
        dispatchers: AppDispatchers,
    ): CampusWeatherRepository = CampusWeatherRepository(
        api = api,
        filesDir = filesDir,
        dispatchers = dispatchers,
    )

    /** 跨平台快递取件码仓库（来自 :shared，Android 注入短信读取实现） */
    @Single
    fun provideExpressRepository(
        smsReader: ExpressSmsReader,
        @Named("FilesDir") filesDir: Path,
        dispatchers: AppDispatchers,
    ): ExpressRepository = ExpressRepository(
        smsReader = smsReader,
        filesDir = filesDir,
        dispatchers = dispatchers,
    )

    /** 7MA（七马校园出行）跨平台 HTTPS 客户端 */
    @Single
    fun provideSevenMaApiClient(): SevenMaApiClient = SevenMaApiClient()

    /** 南信大官方 2.5D 校园地图跨平台 HTTPS 客户端 */
    @Single
    fun provideCampusMapClient(): CampusMapClient = CampusMapClient()

    /** PocketUni（第二课堂）跨平台 HTTPS 客户端 */
    @Single
    fun providePocketUniClient(): PocketUniClient = PocketUniClient()

    @Single
    fun providePortalSession(
        repository: PortalCredentialRepository,
        campusNetworkDetector: CampusNetworkDetector,
        vpnRuntimeBridge: CampusVpnRuntimeBridge,
        @Named("FilesDir") filesDir: Path,
        secureCrypto: SecureCrypto,
    ): PortalSession = createPortalSession(
        repository = repository,
        campusVpnGatewayProvider = { vpnRuntimeBridge.gateway },
        campusNetworkDetectorProvider = { campusNetworkDetector },
        filesDir = filesDir,
        secureCrypto = secureCrypto,
    )

    @Single
    fun providePortalCredentialRepository(repository: DataStorePortalCredentialRepository): PortalCredentialRepository = repository

    @Single
    fun providePortalCredentialTransfer(secureCrypto: SecureCrypto): PortalCredentialTransfer =
        PortalCredentialTransfer(secureCrypto)

    @Single
    fun provideAcademicSummaryRepository(repository: DataStoreAcademicSummaryRepository): AcademicSummaryRepository = repository

    @Single
    fun provideFileSystem(): FileSystem = FileSystem.SYSTEM

    /** 校园网探测器：判定当前是否需要走校园 VPN。 */
    @Single
    fun provideCampusNetworkDetector(
        context: Context,
    ): CampusNetworkDetector {
        val detector = AndroidCampusNetworkDetector(context)
        // 监听网络变化：切换网络后立即失效缓存，避免沿用旧的「校内」判定。
        detector.startObserving()
        return detector
    }

    /**
     * 校园 VPN 网关：由纯 Kotlin 隧道实现驱动。
     *
     * 标记 `createdAtStart = true` 确保启动装配期即通过 [CampusVpnRuntimeBridge] 完成注册，
     * 保证 `PortalSession` 首次访问校内域时网关已就绪且无需任何全局服务定位器。
     */
    @Single(createdAtStart = true)
    fun provideCampusVpnGateway(
        authClient: VpnAuthClient,
        vpnRuntimeBridge: CampusVpnRuntimeBridge,
        repository: PortalCredentialRepository,
        detector: CampusNetworkDetector,
    ): CampusVpnGateway {
        val tunnel = KotlinVpnTunnel(authClient)
        val gateway = CampusVpnGateway(tunnel = tunnel)
        // 隧道保活判定死亡后，精确作废该引擎，让下次请求重建。
        tunnel.onTargetConnected = gateway::targetConnected
        tunnel.onTunnelDead = { engineId ->
            gateway.invalidate(engineId)
        }
        vpnRuntimeBridge.attachGateway(gateway, repository, detector, authClient)
        return gateway
    }

    /** 信息公告客户端：统一复用 :shared 的 BulletinPublicClient，注入 Android CampusRequest 隧道传输。 */
    @Single
    fun provideBulletinPublicClient(
        vpnGateway: CampusVpnGateway,
        campusNetworkDetector: CampusNetworkDetector,
    ): BulletinPublicClient = BulletinPublicClient(
        customTransport = AndroidBulletinHttpTransport(
            vpnGateway = vpnGateway,
            campusDetector = campusNetworkDetector,
        ),
    )

    /** 图书馆公开检索客户端：统一复用 :shared 的 KtorLibraryClient，注入 Android CampusRequest 隧道传输。 */
    @Single
    fun provideKtorLibraryClient(
        vpnGateway: CampusVpnGateway,
        campusNetworkDetector: CampusNetworkDetector,
    ): KtorLibraryClient = KtorLibraryClient(
        customTransport = AndroidLibraryHttpTransport(
            vpnGateway = vpnGateway,
            campusDetector = campusNetworkDetector,
        ),
    )

    /** VPN 凭据客户端：复用门户会话走控制器 CAS，换取隧道 token。 */
    @Single
    fun provideVpnAuthClient(
        session: PortalSession,
        repository: PortalCredentialRepository,
    ): VpnAuthClient = VpnAuthClient(
        session = session,
        repository = repository,
        cookieReader = { session.cookieSnapshot() },
    )

    @Single
    fun provideUpdateCoordinator(
        appSettingsRepository: AppSettingsRepository,
        updateChecker: UpdateChecker,
        updateDownloader: UpdateDownloader,
    ): UpdateCoordinator = UpdateCoordinator.create(
        appSettingsRepository = appSettingsRepository,
        updateChecker = updateChecker,
        updateDownloader = updateDownloader,
    )

    @Single
    @Named("FilesDir")
    fun provideFilesDir(appStorage: AppStorage): Path {
        return appStorage.filesDir
    }

    /**
     * 提供全局应用缓存目录路径
     */
    @Single
    @Named("CacheDir")
    fun provideCacheDir(appStorage: AppStorage): Path {
        return appStorage.cacheDir
    }
}
