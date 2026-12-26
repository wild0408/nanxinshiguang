package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.feature.bus.data.busErrorMessage
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapContent
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapController
import com.wild0408.nanxinshiguang.feature.campusmap.data.*
import com.wild0408.nanxinshiguang.feature.campusmap.ui.*
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun LiveBusMap(
    runtime: MultiplatformRuntime,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tileRevision by remember { mutableIntStateOf(0) }
    val controller = remember(runtime, scope) {
        BusMapController(
            scope = scope,
            fetchSnapshot = runtime.busRepository::fetchSnapshot,
            formatError = ::busErrorMessage,
        )
    }
    val mapState by controller.uiState.collectAsState()

    fun requestTiles(coords: List<TileCoord>) {
        requestSharedMapTiles(coords, runtime, scope) { tileRevision++ }
    }

    LaunchedEffect(controller) {
        val overview = buildList {
            for (tx in 2..9) for (ty in 7..11) add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
        }
        requestTiles(overview)
    }

    DisposableEffect(controller) {
        controller.startPolling()
        onDispose { controller.stopPolling() }
    }

    BusMapContent(
        mapState = mapState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> SharedCampusMapTileMemory.peek(coord) },
        onRequestTiles = ::requestTiles,
        onRefresh = controller::refresh,
        onBack = onBack,
    )
}

@Composable
fun LiveCampusMap(
    runtime: MultiplatformRuntime,
    initialQuery: String,
    onOpenBus: () -> Unit,
    onOpenClassroom: () -> Unit,
    onOpenSevenMa: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tileRevision by remember { mutableIntStateOf(0) }
    val mapClient = runtime.campusMapClient
    val mapCache = runtime.campusMapCache
    val host = LocalPlatformUiHost.current
    val cameraController = remember { CampusMapUiController() }
    val mapController = remember(runtime, scope, initialQuery) {
        CampusMapController(
            scope = scope,
            initialQuery = initialQuery,
            dataSource = object : CampusMapControllerDataSource {
                override val expressState: StateFlow<ExpressState> = runtime.expressRepository.state
                override suspend fun loadCachedPois(): List<CampusPoi> = mapCache.loadCachedPois()
                override suspend fun refreshPois(): List<CampusPoi> = mapCache.loadPois()
                override suspend fun downloadPoiPhotoBytes(url: String): ByteArray? =
                    mapClient.photoBytes(url, runtime.filesDir)

                override suspend fun fetchWalkRoute(
                    start: CampusMapPoint,
                    startLabel: String,
                    target: CampusPoi,
                ): CampusWalkRoute? = mapClient.fetchWalkRoute(start, startLabel, target)

                override suspend fun fetchBusSnapshot() = runtime.busRepository.fetchSnapshot()

                override suspend fun isSevenMaLoggedIn(): Boolean =
                    runtime.sevenSession.auth.value is SevenMaAuthState.LoggedIn

                override suspend fun fetchNearbySevenMa(gcjLng: Double, gcjLat: Double) =
                    runtime.sevenSession.nearby(gcjLng, gcjLat)

                override suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint? =
                    CampusMapProjection.wgs84ToPixel(lng, lat)
            },
        )
    }
    val uiState by mapController.uiState.collectAsState()

    fun beginLocationUpdates(showUnsupportedToast: Boolean) {
        val started = host.startLocationUpdates(
            onLocation = { lng, lat, acc ->
                mapController.updateMyGpsLocation(lng, lat, acc, silent = true) { pt ->
                    if (mapController.uiState.value.isFollowingLocation) {
                        cameraController.flyTo(scope, pt.x, pt.y, cameraController.camera.ppp.coerceAtMost(2.8f))
                    }
                }
            },
            onError = { message ->
                mapController.setLocating(false)
                mapController.showToast(message)
            },
        )
        if (!started) {
            mapController.setLocating(false)
            if (showUnsupportedToast) ToastManager.show("当前设备未启用定位")
        }
    }

    fun requestTiles(coords: List<TileCoord>) {
        requestSharedMapTiles(coords, runtime, scope) { tileRevision++ }
    }

    LaunchedEffect(mapController) {
        val overview = buildList {
            for (tx in 2..9) for (ty in 7..11) add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
        }
        requestTiles(overview)
        mapController.start()
    }

    DisposableEffect(host, mapController) {
        onDispose {
            host.stopLocationUpdates()
            mapController.stopBusOverlayPolling()
        }
    }

    CampusMapContent(
        uiState = uiState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> SharedCampusMapTileMemory.peek(coord) },
        actions = CampusMapActions(
            onRequestTiles = ::requestTiles,
            onSelectPoi = mapController::selectPoi,
            onUpdateSearchQuery = mapController::updateSearchQuery,
            onClearSearch = mapController::clearSearch,
            onSelectGroup = mapController::selectGroup,
            onSetFollowingLocation = mapController::setFollowingLocation,
            onSetShowPoiMarkers = mapController::setShowPoiMarkers,
            onToggleBusLayer = mapController::toggleBusLayer,
            onToggleSevenMaLayer = mapController::toggleSevenMaLayer,
            onToggleExpressLayer = mapController::toggleExpressLayer,
            onSetRouteStart = mapController::setRouteStart,
            onPlanWalkRouteTo = mapController::planWalkRouteTo,
            onPlanWalkRouteToMapPoint = mapController::planWalkRouteToMapPoint,
            onStartNavigation = {
                if (uiState.activeRoute != null) {
                    mapController.startNavigation()
                    beginLocationUpdates(showUnsupportedToast = false)
                }
            },
            onStopNavigation = mapController::stopNavigation,
            onClearRoute = mapController::clearRoute,
            onOpenPano = { if (it.startsWith("https://") || it.startsWith("http://")) host.openUrl(it) },
            onLocateMe = {
                val me = uiState.myLocation
                if (me != null) {
                    mapController.setFollowingLocation(true)
                    cameraController.flyTo(scope, me.x, me.y, cameraController.camera.ppp.coerceAtMost(2.6f))
                } else {
                    mapController.setLocating(true)
                    beginLocationUpdates(showUnsupportedToast = true)
                    scope.launch {
                        delay(8_000L)
                        if (mapController.uiState.value.isLocating) {
                            mapController.setLocating(false)
                            mapController.showToast("暂未获取到系统定位，请在室外或开启位置服务后重试")
                        }
                    }
                }
            },
            onConsumeToast = mapController::consumeToast,
            onOpenBusMap = onOpenBus,
            onOpenFreeClassroom = onOpenClassroom,
            onOpenSevenMa = onOpenSevenMa,
            onOpenExternalNav = { poi -> host.openUrl(mapClient.externalSearchUrl(poi)) },
        ),
        onBack = onBack,
        controller = cameraController,
    )
}
