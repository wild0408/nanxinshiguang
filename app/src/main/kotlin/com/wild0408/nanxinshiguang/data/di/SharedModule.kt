package com.wild0408.nanxinshiguang.data.di

import okio.FileSystem
import okio.Path
import okio.SYSTEM
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import com.wild0408.nanxinshiguang.data.portal.PortalSession
import com.wild0408.nanxinshiguang.data.portal.createPortalSession
import com.wild0408.nanxinshiguang.data.repository.PortalCredentialRepository
import com.wild0408.nanxinshiguang.data.repository.DataStorePortalCredentialRepository
import com.wild0408.nanxinshiguang.data.repository.AcademicSummaryRepository
import com.wild0408.nanxinshiguang.data.repository.DataStoreAcademicSummaryRepository

@Module(includes = [
    DatabaseModule::class,
    DataStoreModule::class
])
@ComponentScan("com.wild0408.nanxinshiguang")
class SharedModule {

    @Single
    fun provideElectricityApi(): com.wild0408.nanxinshiguang.data.api.electricity.ElectricityApi =
        com.wild0408.nanxinshiguang.data.api.electricity.createElectricityApi()

    /** 公交仓库全局单例：此前在页面内按需创建，导致每次进入页面都新建一个 HttpClient 且从不关闭。 */
    @Single
    fun provideBusRepository(): com.wild0408.nanxinshiguang.data.api.bus.BusRepository =
        com.wild0408.nanxinshiguang.data.api.bus.createBusRepository()

    /** 每日一言接口（自带超时与 JSON 反序列化） */
    @Single
    fun provideDailyQuoteApi(): com.wild0408.nanxinshiguang.data.api.quote.DailyQuoteApi =
        com.wild0408.nanxinshiguang.data.api.quote.createDailyQuoteApi()

    @Single
    fun providePortalSession(
        repository: PortalCredentialRepository,
    ): PortalSession {
        // 用延迟提供者注入网关与探测器：VpnAuthClient 依赖 PortalSession，
        // 若这里直接依赖 CampusVpnGateway 会形成循环。首次真正发请求时才解析。
        val lazyGateway: () -> com.wild0408.nanxinshiguang.data.network.CampusVpnGateway = {
            org.koin.core.context.GlobalContext.get()
                .get<com.wild0408.nanxinshiguang.data.network.CampusVpnGateway>()
        }
        val lazyDetector: () -> com.wild0408.nanxinshiguang.data.network.CampusNetworkDetector = {
            org.koin.core.context.GlobalContext.get()
                .get<com.wild0408.nanxinshiguang.data.network.CampusNetworkDetector>()
        }
        return createPortalSession(
            repository = repository,
            campusVpnGatewayProvider = lazyGateway,
            campusNetworkDetectorProvider = lazyDetector,
        )
    }

    @Single
    fun providePortalCredentialRepository(repository: DataStorePortalCredentialRepository): PortalCredentialRepository = repository

    @Single
    fun provideAcademicSummaryRepository(repository: DataStoreAcademicSummaryRepository): AcademicSummaryRepository = repository

    @Single
    fun provideFileSystem(): FileSystem = FileSystem.SYSTEM

    /** 校园网探测器：判定当前是否需要走校园 VPN。 */
    @Single
    fun provideCampusNetworkDetector(
        context: android.content.Context,
    ): com.wild0408.nanxinshiguang.data.network.CampusNetworkDetector {
        val detector = com.wild0408.nanxinshiguang.data.network.AndroidCampusNetworkDetector(context)
        // 监听网络变化：切换网络后立即失效缓存，避免沿用旧的「校内」判定。
        detector.startObserving()
        return detector
    }

    /** 校园 VPN 网关：由纯 Kotlin 隧道实现驱动。 */
    @Single
    fun provideCampusVpnGateway(
        authClient: com.wild0408.nanxinshiguang.data.network.VpnAuthClient,
    ): com.wild0408.nanxinshiguang.data.network.CampusVpnGateway {
        val tunnel = com.wild0408.nanxinshiguang.data.network.tunnel.KotlinVpnTunnel(authClient)
        val gateway = com.wild0408.nanxinshiguang.data.network.CampusVpnGateway(tunnel = tunnel)
        // 隧道保活判定死亡后，精确作废该引擎，让下次请求重建。
        tunnel.onTunnelDead = { engineId ->
            gateway.invalidate(engineId)
        }
        return gateway
    }

    @Single
    fun provideCampusHttpClient(
        gateway: com.wild0408.nanxinshiguang.data.network.CampusVpnGateway,
        detector: com.wild0408.nanxinshiguang.data.network.CampusNetworkDetector,
    ): com.wild0408.nanxinshiguang.data.network.CampusHttpClient =
        com.wild0408.nanxinshiguang.data.network.CampusHttpClient(gateway, detector)

    /** VPN 凭据客户端：复用门户会话走控制器 CAS，换取隧道 token。 */
    @Single
    fun provideVpnAuthClient(
        session: PortalSession,
        repository: PortalCredentialRepository,
    ): com.wild0408.nanxinshiguang.data.network.VpnAuthClient {
        val client = com.wild0408.nanxinshiguang.data.network.VpnAuthClient(
            session = session,
            repository = repository,
            cookieReader = { session.cookieSnapshot() },
        )
        // 图书馆客户端是无状态 object，通过提供者函数获得网关（校外检索需要隧道）。
        com.wild0408.nanxinshiguang.data.portal.LibraryPublicClient.vpnGatewayProvider = {
            org.koin.core.context.GlobalContext.get()
                .get<com.wild0408.nanxinshiguang.data.network.CampusVpnGateway>()
        }
        com.wild0408.nanxinshiguang.data.portal.LibraryPublicClient.campusDetectorProvider = {
            org.koin.core.context.GlobalContext.get()
                .get<com.wild0408.nanxinshiguang.data.network.CampusNetworkDetector>()
        }
        return client
    }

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
