package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import kotlinx.coroutines.*
import androidx.compose.ui.graphics.ImageBitmap
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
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
    busRepo: BusRepository,
    mapClient: CampusMapClient,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val tileCache = remember { mutableMapOf<String, ImageBitmap>() }
    val missingTiles = remember { mutableSetOf<String>() }
    var tileRevision by remember { mutableIntStateOf(0) }
    var mapState by remember { mutableStateOf(BusMapUiState(loading = true)) }

    fun requestTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            val key = coord.cacheKey
            if (tileCache.containsKey(key) || key in missingTiles) return@forEach
            scope.launch {
                val bytes = request { mapClient.fetchTileBytes(coord) }.getOrNull()
                if (bytes == null) {
                    missingTiles.add(key)
                } else {
                    decodeImageBitmap(bytes)?.let { img ->
                        tileCache[key] = img
                        tileRevision++
                    }
                }
            }
        }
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
        peekTileImage = { coord -> tileCache[coord.cacheKey] },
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
    val tileCache = remember { mutableMapOf<String, ImageBitmap>() }
    val missingTiles = remember { mutableSetOf<String>() }
    var tileRevision by remember { mutableIntStateOf(0) }
    val mapClient = runtime.campusMapClient
    val host = LocalPlatformUiHost.current
    val express by runtime.expressRepository.state.collectAsState()
    var uiState by remember { mutableStateOf(CampusMapUiState(isLoadingPois = true, searchQuery = initialQuery)) }

    fun requestTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            val key = coord.cacheKey
            if (tileCache.containsKey(key) || key in missingTiles) return@forEach
            scope.launch {
                val bytes = request { mapClient.fetchTileBytes(coord) }.getOrNull()
                if (bytes == null) {
                    missingTiles.add(key)
                } else {
                    decodeImageBitmap(bytes)?.let { img ->
                        tileCache[key] = img
                        tileRevision++
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val overview = buildList {
            for (tx in 2..9) for (ty in 7..11) add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
        }
        requestTiles(overview)
        val result = request { mapClient.fetchMainCampusPois() }
        val pois = result.getOrDefault(emptyList())
        val selected = initialQuery.takeIf { it.isNotBlank() }?.let { CampusMapQueryMatcher.matchPoi(it, pois) }
        uiState = uiState.copy(allPois = pois, isLoadingPois = false, selectedPoi = selected,
            toastMessage = if (result.isFailure) "校园地点加载失败" else null)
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
                    CampusOverlayBusPin(v.id, v.online, point.x, point.y)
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
        peekTileImage = { coord -> tileCache[coord.cacheKey] },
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
            onStartNavigation = { ToastManager.show("当前设备没有定位，请按地图路线步行") },
            onClearRoute = { uiState = uiState.copy(activeRoute = null, remainingDistanceMeters = null) },
            onOpenPano = { if (it.startsWith("https://") || it.startsWith("http://")) host.openUrl(it) },
            onLocateMe = { ToastManager.show("当前设备未启用定位") },
            onConsumeToast = { uiState = uiState.copy(toastMessage = null) },
            onOpenBusMap = onOpenBus,
            onOpenFreeClassroom = onOpenClassroom,
            onOpenSevenMa = onOpenSevenMa,
            onOpenExternalNav = { poi -> host.openUrl(mapClient.externalSearchUrl(poi)) },
        ),
        onBack = onBack,
    )
}
