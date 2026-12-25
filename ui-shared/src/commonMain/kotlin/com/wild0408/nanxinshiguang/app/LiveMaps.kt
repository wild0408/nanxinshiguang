package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import kotlinx.coroutines.*
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.bus.data.busErrorMessage
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapContent
import com.wild0408.nanxinshiguang.feature.bus.ui.BusMapUiState
import com.wild0408.nanxinshiguang.feature.campusmap.data.*
import com.wild0408.nanxinshiguang.feature.campusmap.ui.*
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaMapProjection
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResult
import com.wild0408.nanxinshiguang.core.app.MultiplatformRuntime
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost

@Composable
fun LiveBusMap(
    runtime: MultiplatformRuntime,
    onBack: () -> Unit,
) {
    val busRepo = runtime.busRepository
    val scope = rememberCoroutineScope()
    var tileRevision by remember { mutableIntStateOf(0) }
    var mapState by remember { mutableStateOf(BusMapUiState(loading = true)) }

    fun requestTiles(coords: List<TileCoord>) {
        requestSharedMapTiles(coords, runtime, scope) { tileRevision++ }
    }

    suspend fun refreshBus() {
        mapState = mapState.copy(loading = true)
        request { busRepo.fetchSnapshot() }
            .onSuccess { snap -> mapState = BusMapUiState(snapshot = snap, loading = false) }
            .onFailure { err -> mapState = mapState.copy(loading = false, error = busErrorMessage(err)) }
    }

    LaunchedEffect(Unit) {
        val overview = buildList {
            for (tx in 2..9) for (ty in 7..11) add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
        }
        requestTiles(overview)
        while (isActive) {
            refreshBus()
            delay(5_000L)
        }
    }

    BusMapContent(
        mapState = mapState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> SharedCampusMapTileMemory.peek(coord) },
        onRequestTiles = ::requestTiles,
        onRefresh = { scope.launch { refreshBus() } },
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
    val express by runtime.expressRepository.state.collectAsState()
    val controller = remember { CampusMapUiController() }
    var uiState by remember { mutableStateOf(CampusMapUiState(isLoadingPois = true, searchQuery = initialQuery)) }

    fun applyGpsLocation(
        lng: Double,
        lat: Double,
        accuracyMeters: Int?,
        silent: Boolean,
    ) {
        val pt = CampusMapProjection.wgs84ToPixel(lng, lat)
        if (pt != null) {
            val current = uiState
            val route = current.activeRoute
            var progressIdx = current.routeProgressIndex
            var remain = current.remainingDistanceMeters
            var arrived = false
            if (current.isNavigating && route != null) {
                val (idx, rem) = CampusMapProjection.computeRouteProgress(route.points, pt)
                progressIdx = idx
                remain = rem
                if (rem <= 25) arrived = true
            }
            val accSuffix = accuracyMeters?.takeIf { it > 0 }?.let { "（精度约 ±${it}米）" }.orEmpty()
            uiState = current.copy(
                isLocating = false,
                myLocation = pt,
                routeProgressIndex = progressIdx,
                remainingDistanceMeters = remain,
                isNavigating = if (arrived) false else current.isNavigating,
                toastMessage = when {
                    arrived -> "已到达目的地「${route?.toPoi?.title.orEmpty()}」"
                    silent -> current.toastMessage
                    else -> "已定位到当前位置$accSuffix"
                },
            )
            if (uiState.isFollowingLocation) {
                controller.flyTo(scope, pt.x, pt.y, controller.camera.ppp.coerceAtMost(2.8f))
            }
        } else if (!silent) {
            uiState = uiState.copy(isLocating = false, toastMessage = "当前位置不在南信大校本部范围内")
        }
    }

    fun beginLocationUpdates(showUnsupportedToast: Boolean) {
        val started = host.startLocationUpdates(
            onLocation = { lng, lat, acc -> applyGpsLocation(lng, lat, acc, silent = true) },
            onError = { message -> uiState = uiState.copy(isLocating = false, toastMessage = message) },
        )
        if (!started) {
            uiState = uiState.copy(isLocating = false)
            if (showUnsupportedToast) ToastManager.show("当前设备未启用定位")
        }
    }

    DisposableEffect(host) {
        onDispose { host.stopLocationUpdates() }
    }

    fun requestTiles(coords: List<TileCoord>) {
        requestSharedMapTiles(coords, runtime, scope) { tileRevision++ }
    }

    fun applyPois(pois: List<CampusPoi>, toastMessage: String? = null) {
        if (pois.isEmpty()) return
        val selected = uiState.selectedPoi
            ?: initialQuery.takeIf { it.isNotBlank() }?.let { CampusMapQueryMatcher.matchPoi(it, pois) }
        uiState = uiState.copy(
            allPois = pois,
            isLoadingPois = false,
            selectedPoi = selected,
            toastMessage = toastMessage,
        )
    }

    LaunchedEffect(Unit) {
        val overview = buildList {
            for (tx in 2..9) for (ty in 7..11) add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
        }
        requestTiles(overview)
        val cachedPois = runCatching { mapCache.loadCachedPois() }.getOrDefault(emptyList())
        if (cachedPois.isNotEmpty()) applyPois(cachedPois)
        runCatching { mapCache.loadPois() }
            .onSuccess { pois -> applyPois(pois) }
            .onFailure {
                if (cachedPois.isEmpty()) {
                    uiState = uiState.copy(isLoadingPois = false, toastMessage = "校园地点加载失败")
                }
            }
    }

    LaunchedEffect(uiState.selectedPoi) {
        val url = uiState.selectedPoi?.fullImageUrl ?: return@LaunchedEffect
        val bytes = request { mapClient.photoBytes(url, runtime.filesDir) }.getOrNull()
        if (uiState.selectedPoi?.fullImageUrl == url) uiState = uiState.copy(selectedPoiPhotoBytes = bytes)
    }
    LaunchedEffect(express, uiState.allPois) {
        val pins = express.pendingParcels.groupBy { it.station }.mapNotNull { (name, parcels) ->
            val poi = CampusMapQueryMatcher.matchPoi(name, uiState.allPois) ?: return@mapNotNull null
            CampusOverlayExpressPin(name, parcels.size, poi.x, poi.y, poi)
        }
        uiState = uiState.copy(expressOverlayPins = pins)
    }
    LaunchedEffect(uiState.showBusLayer) {
        while (uiState.showBusLayer) {
            request { runtime.busRepository.fetchSnapshot() }.onSuccess { snapshot ->
                val pins = snapshot.vehicles.mapNotNull { v ->
                    val (lng, lat) = CampusMapProjection.gcj02ToWgs84(v.longitude, v.latitude)
                    val point = CampusMapProjection.wgs84ToPixel(lng, lat) ?: return@mapNotNull null
                    CampusOverlayBusPin(v.id, v.online, point.x, point.y, v.heading)
                }
                uiState = uiState.copy(busOverlayPins = pins)
            }.onFailure { uiState = uiState.copy(showBusLayer = false, toastMessage = "公交位置加载失败") }
            delay(5000)
        }
    }
    LaunchedEffect(uiState.showSevenMaLayer) {
        if (!uiState.showSevenMaLayer) return@LaunchedEffect
        val (lng, lat) = SevenMaMapProjection.campusMapToGcj02(CampusMapProjection.DEFAULT_CENTER_X, CampusMapProjection.DEFAULT_CENTER_Y)
        val result = request { runtime.sevenSession.nearby(lng, lat) }.getOrNull()
        if (result is SevenMaResult.Success) {
            val pins = result.data.mapNotNull { car ->
                val point = SevenMaMapProjection.gcj02ToCampusMap(car.longitude, car.latitude) ?: return@mapNotNull null
                CampusOverlaySevenMaPin(car.id, car.number, car.carmodelId >= 2, point.x, point.y)
            }
            uiState = uiState.copy(sevenMaOverlayPins = pins)
        } else uiState = uiState.copy(showSevenMaLayer = false, toastMessage = "无法查询车辆，请检查 7MA 登录状态和网络")
    }

    fun plan(to: CampusPoi, show: (CampusWalkRoute) -> Unit) {
        val start = uiState.routeStartPoint
        if (start == null) {
            ToastManager.show("请先在地图上选择一个地点作为起点")
            return
        }
        if (uiState.isRouting) return
        uiState = uiState.copy(isRouting = true)
        scope.launch {
            val route = request { mapClient.fetchWalkRoute(start, uiState.routeStartLabel.orEmpty(), to) }.getOrNull()
            uiState = uiState.copy(isRouting = false, activeRoute = route, remainingDistanceMeters = route?.distanceMeters)
            if (route == null) ToastManager.show("未能获取步行路线") else show(route)
        }
    }

    CampusMapContent(
        uiState = uiState,
        tileRevision = tileRevision,
        peekTileImage = { coord -> SharedCampusMapTileMemory.peek(coord) },
        actions = CampusMapActions(
            onRequestTiles = ::requestTiles,
            onSelectPoi = { poi -> uiState = uiState.copy(selectedPoi = poi, selectedPoiPhotoBytes = null) },
            onUpdateSearchQuery = { q -> uiState = uiState.copy(searchQuery = q) },
            onClearSearch = { uiState = uiState.copy(searchQuery = "") },
            onSelectGroup = { g -> uiState = uiState.copy(selectedGroup = g) },
            onSetFollowingLocation = { f -> uiState = uiState.copy(isFollowingLocation = f) },
            onSetShowPoiMarkers = { s -> uiState = uiState.copy(showPoiMarkers = s) },
            onToggleBusLayer = { uiState = uiState.copy(showBusLayer = !uiState.showBusLayer) },
            onToggleSevenMaLayer = { uiState = uiState.copy(showSevenMaLayer = !uiState.showSevenMaLayer) },
            onToggleExpressLayer = { uiState = uiState.copy(showExpressLayer = !uiState.showExpressLayer) },
            onSetRouteStart = { uiState = uiState.copy(routeStartPoint = CampusMapPoint(it.x, it.y),
                routeStartLabel = it.title, activeRoute = null, toastMessage = "已设置起点 ${it.title}") },
            onPlanWalkRouteTo = ::plan,
            onPlanWalkRouteToMapPoint = { point, show -> plan(CampusPoi(-1, "地图选点", point.x, point.y, ""), show) },
            onStartNavigation = {
                if (uiState.activeRoute != null) {
                    uiState = uiState.copy(
                        isNavigating = true,
                        isFollowingLocation = true,
                        toastMessage = "已开始实时步行导航",
                    )
                    beginLocationUpdates(showUnsupportedToast = false)
                }
            },
            onStopNavigation = { uiState = uiState.copy(isNavigating = false) },
            onClearRoute = {
                uiState = uiState.copy(
                    activeRoute = null,
                    isNavigating = false,
                    routeProgressIndex = 0,
                    remainingDistanceMeters = null,
                    routeStartPoint = null,
                    routeStartLabel = null,
                    routeNearbySevenMaMeters = null,
                )
            },
            onOpenPano = { if (it.startsWith("https://") || it.startsWith("http://")) host.openUrl(it) },
            onLocateMe = {
                val me = uiState.myLocation
                if (me != null) {
                    uiState = uiState.copy(isFollowingLocation = true)
                    controller.flyTo(scope, me.x, me.y, controller.camera.ppp.coerceAtMost(2.6f))
                } else {
                    uiState = uiState.copy(isLocating = true)
                    beginLocationUpdates(showUnsupportedToast = true)
                    scope.launch {
                        delay(8_000L)
                        if (uiState.isLocating) {
                            uiState = uiState.copy(
                                isLocating = false,
                                toastMessage = "暂未获取到系统定位，请在室外或开启位置服务后重试",
                            )
                        }
                    }
                }
            },
            onConsumeToast = { uiState = uiState.copy(toastMessage = null) },
            onOpenBusMap = onOpenBus,
            onOpenFreeClassroom = onOpenClassroom,
            onOpenSevenMa = onOpenSevenMa,
            onOpenExternalNav = { poi -> host.openUrl(mapClient.externalSearchUrl(poi)) },
        ),
        onBack = onBack,
        controller = controller,
    )
}
