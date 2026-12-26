package com.wild0408.nanxinshiguang.feature.campusmap.ui

import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.feature.bus.data.BusSnapshot
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapQueryMatcher
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusWalkRoute
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaMapProjection
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

interface CampusMapControllerDataSource {
    val expressState: StateFlow<ExpressState>
    suspend fun ensureExpressLoaded() {}
    suspend fun loadCachedPois(): List<CampusPoi>
    suspend fun refreshPois(): List<CampusPoi>
    suspend fun downloadPoiPhotoBytes(url: String): ByteArray?
    suspend fun fetchWalkRoute(start: CampusMapPoint, startLabel: String, target: CampusPoi): CampusWalkRoute?
    suspend fun fetchBusSnapshot(): BusSnapshot
    suspend fun isSevenMaLoggedIn(): Boolean
    suspend fun fetchNearbySevenMa(gcjLng: Double, gcjLat: Double): SevenMaResult<List<SevenMaSurroundingCar>>
    suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint?
    suspend fun resolveNextCourseTarget(pois: List<CampusPoi>): NextCourseMapTarget? = null
}

/**
 * 校园地图跨平台共享状态控制器（统一 Android `CampusMapViewModel` 与 KMP `LiveCampusMap`）：
 * - POI 缓存秒开 + 后台刷新 + 初始关键词自动匹配；
 * - 快递驿站 / 公交轮询 / 7MA 单车图层叠加；
 * - 步行路线规划（自动起点回退 + 超过 500m 附近 7MA 推荐）与 GPS 实时导航进度。
 */
class CampusMapController(
    private val scope: CoroutineScope,
    private val dataSource: CampusMapControllerDataSource,
    private val initialQuery: String = "",
) {
    private val _uiState = MutableStateFlow(CampusMapUiState(searchQuery = initialQuery))
    val uiState: StateFlow<CampusMapUiState> = _uiState.asStateFlow()

    private var busOverlayJob: Job? = null
    private var photoJob: Job? = null

    fun start() {
        loadCachedPoisThenRefresh()
        observeExpressOverlay()
    }

    private fun observeExpressOverlay() {
        scope.launch {
            safeCall { dataSource.ensureExpressLoaded() }
            dataSource.expressState.collect { state ->
                rebuildExpressOverlayPins(state.pendingParcels.groupBy { it.station }, _uiState.value.allPois)
            }
        }
    }

    private fun rebuildExpressOverlayPins(
        grouped: Map<String, List<ExpressParcel>>,
        pois: List<CampusPoi>,
    ) {
        if (pois.isEmpty() || grouped.isEmpty()) {
            _uiState.update { it.copy(expressOverlayPins = emptyList()) }
            return
        }
        val pins = grouped.mapNotNull { (station, items) ->
            val matched = CampusMapQueryMatcher.matchPoi(station, pois) ?: return@mapNotNull null
            CampusOverlayExpressPin(
                station = station,
                pendingCount = items.size,
                x = matched.x,
                y = matched.y,
                matchedPoi = matched,
            )
        }
        _uiState.update { it.copy(expressOverlayPins = pins) }
    }

    fun toggleBusLayer() {
        val next = !_uiState.value.showBusLayer
        _uiState.update { it.copy(showBusLayer = next) }
        if (next) {
            startBusOverlayPolling()
        } else {
            stopBusOverlayPolling()
            _uiState.update { it.copy(busOverlayPins = emptyList()) }
        }
    }

    fun stopBusOverlayPolling() {
        busOverlayJob?.cancel()
        busOverlayJob = null
    }

    private fun startBusOverlayPolling() {
        busOverlayJob?.cancel()
        busOverlayJob = scope.launch {
            while (isActive) {
                safeCall { dataSource.fetchBusSnapshot() }
                    .onSuccess { snapshot ->
                        val pins = snapshot.vehicles.mapNotNull { v ->
                            val (wgsLng, wgsLat) = CampusMapProjection.gcj02ToWgs84(v.longitude, v.latitude)
                            val pt = CampusMapProjection.wgs84ToPixel(wgsLng, wgsLat) ?: return@mapNotNull null
                            CampusOverlayBusPin(id = v.id, online = v.online, x = pt.x, y = pt.y, heading = v.heading)
                        }
                        _uiState.update { it.copy(busOverlayPins = pins) }
                    }
                delay(BUS_OVERLAY_POLL_MS)
            }
        }
    }

    fun toggleSevenMaLayer() {
        val next = !_uiState.value.showSevenMaLayer
        if (!next) {
            _uiState.update { it.copy(showSevenMaLayer = false, sevenMaOverlayPins = emptyList()) }
            return
        }
        scope.launch {
            if (!dataSource.isSevenMaLoggedIn()) {
                _uiState.update { it.copy(toastMessage = "请先在 7MA 页面登录账号后查看校园车辆图层") }
                return@launch
            }
            _uiState.update { it.copy(showSevenMaLayer = true) }
            refreshSevenMaOverlayAt(_uiState.value.myLocation)
        }
    }

    private fun refreshSevenMaOverlayAt(origin: CampusMapPoint?) {
        scope.launch {
            val anchor = origin ?: CampusMapPoint(
                CampusMapProjection.DEFAULT_CENTER_X,
                CampusMapProjection.DEFAULT_CENTER_Y,
            )
            val (gcjLng, gcjLat) = SevenMaMapProjection.campusMapToGcj02(anchor.x, anchor.y)
            when (val res = safeCall { dataSource.fetchNearbySevenMa(gcjLng, gcjLat) }.getOrNull()) {
                is SevenMaResult.Success -> {
                    val pins = res.data.mapNotNull { car ->
                        val pt = SevenMaMapProjection.gcj02ToCampusMap(car.longitude, car.latitude)
                            ?: return@mapNotNull null
                        CampusOverlaySevenMaPin(
                            id = car.id,
                            number = car.number,
                            isEbike = car.carmodelId >= 2,
                            x = pt.x,
                            y = pt.y,
                        )
                    }
                    _uiState.update { it.copy(sevenMaOverlayPins = pins) }
                }
                else -> Unit
            }
        }
    }

    fun toggleExpressLayer() {
        _uiState.update { it.copy(showExpressLayer = !it.showExpressLayer) }
    }

    private fun loadCachedPoisThenRefresh() {
        scope.launch {
            val cached = safeCall { dataSource.loadCachedPois() }.getOrDefault(emptyList())
            if (cached.isNotEmpty()) {
                applyPois(cached)
            }
            refreshPois()
        }
    }

    fun refreshPois() {
        scope.launch {
            if (_uiState.value.allPois.isEmpty()) {
                _uiState.update { it.copy(isLoadingPois = true) }
            }
            safeCall { dataSource.refreshPois() }
                .onSuccess { pois ->
                    if (pois.isNotEmpty()) {
                        applyPois(pois)
                    } else {
                        _uiState.update { it.copy(isLoadingPois = false) }
                    }
                }
                .onFailure {
                    _uiState.update { state ->
                        state.copy(
                            isLoadingPois = false,
                            toastMessage = if (state.allPois.isEmpty()) "校园地点加载失败" else state.toastMessage,
                        )
                    }
                }
        }
    }

    private fun applyPois(pois: List<CampusPoi>) {
        val currentSelected = _uiState.value.selectedPoi
        val initialMatched = if (currentSelected == null && initialQuery.isNotBlank()) {
            CampusMapQueryMatcher.matchPoi(initialQuery, pois)
        } else {
            currentSelected
        }
        _uiState.update {
            it.copy(
                allPois = pois,
                isLoadingPois = false,
                selectedPoi = initialMatched,
            )
        }
        if (currentSelected == null && initialMatched != null) {
            loadPoiPhoto(initialMatched)
        }
        refreshNextCourseTarget(pois)
        rebuildExpressOverlayPins(
            dataSource.expressState.value.pendingParcels.groupBy { it.station },
            pois,
        )
    }

    private fun refreshNextCourseTarget(pois: List<CampusPoi>) {
        scope.launch {
            safeCall { dataSource.resolveNextCourseTarget(pois) }
                .onSuccess { target ->
                    if (target != null) {
                        _uiState.update { it.copy(nextCourseTarget = target) }
                    }
                }
        }
    }

    fun setShowPoiMarkers(show: Boolean) {
        _uiState.update { it.copy(showPoiMarkers = show) }
    }

    fun selectGroup(group: CampusMapGroup) {
        _uiState.update { it.copy(selectedGroup = group) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun clearSearch() {
        _uiState.update { it.copy(searchQuery = "") }
    }

    fun selectPoi(poi: CampusPoi?) {
        photoJob?.cancel()
        _uiState.update { it.copy(selectedPoi = poi, selectedPoiPhotoBytes = null) }
        if (poi != null) loadPoiPhoto(poi)
    }

    private fun loadPoiPhoto(targetPoi: CampusPoi) {
        val photoUrl = targetPoi.fullImageUrl ?: targetPoi.thumbUrl ?: return
        photoJob?.cancel()
        photoJob = scope.launch {
            safeCall { dataSource.downloadPoiPhotoBytes(photoUrl) }
                .onSuccess { bytes ->
                    if (bytes != null && _uiState.value.selectedPoi?.id == targetPoi.id) {
                        _uiState.update { it.copy(selectedPoiPhotoBytes = bytes) }
                    }
                }
        }
    }

    fun setRouteStart(poi: CampusPoi) {
        _uiState.update {
            it.copy(
                routeStartPoint = CampusMapPoint(poi.x, poi.y),
                routeStartLabel = poi.title,
                selectedPoi = null,
                toastMessage = "已将「${poi.title}」设为步行起点，请选择目的地",
            )
        }
    }

    fun planWalkRouteTo(target: CampusPoi, onRouteReady: (CampusWalkRoute) -> Unit = {}) {
        val state = _uiState.value
        val start = state.routeStartPoint
            ?: state.myLocation
            ?: CampusMapPoint(CampusMapProjection.DEFAULT_CENTER_X, CampusMapProjection.DEFAULT_CENTER_Y)
        val startLabel = when {
            state.routeStartPoint != null -> state.routeStartLabel ?: "已选起点"
            state.myLocation != null -> "当前位置"
            else -> "校本部中心"
        }

        scope.launch {
            _uiState.update { it.copy(isRouting = true) }
            safeCall { dataSource.fetchWalkRoute(start, startLabel, target) }
                .onSuccess { route ->
                    if (route != null) {
                        _uiState.update {
                            it.copy(
                                isRouting = false,
                                activeRoute = route,
                                isNavigating = false,
                                routeProgressIndex = 0,
                                remainingDistanceMeters = route.distanceMeters,
                                selectedPoi = null,
                                routeNearbySevenMaMeters = null,
                            )
                        }
                        if (route.distanceMeters >= 500) {
                            probeNearbySevenMaForLongRoute(start)
                        }
                        onRouteReady(route)
                    } else {
                        _uiState.update {
                            it.copy(isRouting = false, toastMessage = "未找到两点之间的校内步行路线")
                        }
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(isRouting = false, toastMessage = "路线规划请求失败，请检查网络")
                    }
                }
        }
    }

    fun planWalkRouteToMapPoint(
        point: CampusMapPoint,
        onRouteReady: (CampusWalkRoute) -> Unit = {},
    ) {
        val customPoi = CampusPoi(
            id = -currentTimeMillis(),
            title = "地图选点",
            x = point.x,
            y = point.y,
            category = "",
        )
        planWalkRouteTo(customPoi, onRouteReady)
    }

    fun startNavigation() {
        if (_uiState.value.activeRoute == null) return
        _uiState.update {
            it.copy(
                isNavigating = true,
                isFollowingLocation = true,
                toastMessage = "已开始实时步行导航",
            )
        }
    }

    fun stopNavigation() {
        _uiState.update { it.copy(isNavigating = false) }
    }

    fun setFollowingLocation(following: Boolean) {
        if (_uiState.value.isFollowingLocation != following) {
            _uiState.update { it.copy(isFollowingLocation = following) }
        }
    }

    fun clearRoute() {
        _uiState.update {
            it.copy(
                activeRoute = null,
                isNavigating = false,
                routeProgressIndex = 0,
                remainingDistanceMeters = null,
                routeStartPoint = null,
                routeStartLabel = null,
                routeNearbySevenMaMeters = null,
            )
        }
    }

    private fun probeNearbySevenMaForLongRoute(start: CampusMapPoint) {
        scope.launch {
            if (!dataSource.isSevenMaLoggedIn()) return@launch
            val (gcjLng, gcjLat) = SevenMaMapProjection.campusMapToGcj02(start.x, start.y)
            val res = safeCall { dataSource.fetchNearbySevenMa(gcjLng, gcjLat) }.getOrNull()
            if (res is SevenMaResult.Success) {
                val nearestMeters = res.data
                    .filterNot { it.isLowBatteryEbike() }
                    .mapNotNull { car ->
                        val pt = SevenMaMapProjection.gcj02ToCampusMap(car.longitude, car.latitude)
                            ?: return@mapNotNull null
                        CampusMapProjection.estimateDistanceMeters(start, pt)
                    }
                    .minOrNull()
                if (nearestMeters != null && nearestMeters <= 350) {
                    _uiState.update { it.copy(routeNearbySevenMaMeters = nearestMeters) }
                }
            }
        }
    }

    fun updateMyGpsLocation(
        lng: Double,
        lat: Double,
        accuracyMeters: Int? = null,
        silent: Boolean = false,
        onLocated: (CampusMapPoint) -> Unit = {},
    ) {
        scope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLocating = true) }
            }
            safeCall { dataSource.convertGpsToPixel(lng, lat) }
                .onSuccess { pt ->
                    if (pt != null) {
                        val currentRoute = _uiState.value.activeRoute
                        val navigating = _uiState.value.isNavigating
                        var progressIdx = _uiState.value.routeProgressIndex
                        var remainMeters = _uiState.value.remainingDistanceMeters
                        var arrived = false
                        if (navigating && currentRoute != null) {
                            val (idx, rem) = CampusMapProjection.computeRouteProgress(currentRoute.points, pt)
                            progressIdx = idx
                            remainMeters = rem
                            if (rem <= 25) arrived = true
                        }
                        val accSuffix = accuracyMeters?.takeIf { it > 0 }?.let { "（精度约 ±${it}米）" }.orEmpty()
                        _uiState.update {
                            it.copy(
                                isLocating = false,
                                myLocation = pt,
                                routeProgressIndex = progressIdx,
                                remainingDistanceMeters = remainMeters,
                                isNavigating = if (arrived) false else it.isNavigating,
                                toastMessage = when {
                                    arrived -> "已到达目的地「${currentRoute?.toPoi?.title.orEmpty()}」"
                                    silent -> it.toastMessage
                                    else -> "已定位到当前位置$accSuffix"
                                },
                            )
                        }
                        onLocated(pt)
                    } else if (!silent) {
                        _uiState.update {
                            it.copy(
                                isLocating = false,
                                toastMessage = "当前位置不在南信大校本部范围内",
                            )
                        }
                    }
                }
                .onFailure {
                    if (!silent) {
                        _uiState.update {
                            it.copy(isLocating = false, toastMessage = "坐标转换失败，请稍后重试")
                        }
                    }
                }
        }
    }

    fun setLocating(active: Boolean) {
        _uiState.update { it.copy(isLocating = active) }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private suspend inline fun <T> safeCall(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    private companion object {
        const val BUS_OVERLAY_POLL_MS = 6_000L
    }
}
