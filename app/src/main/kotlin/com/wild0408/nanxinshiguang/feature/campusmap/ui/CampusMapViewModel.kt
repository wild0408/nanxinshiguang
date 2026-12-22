package com.wild0408.nanxinshiguang.feature.campusmap.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapQueryMatcher
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapRepository
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusWalkRoute
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaMapProjection
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRepository
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResult
import com.wild0408.nanxinshiguang.widget.WidgetRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@Immutable
data class NextCourseMapTarget(
    val courseName: String,
    val rawPosition: String,
    val startTime: String,
    val matchedPoi: CampusPoi,
)

@Immutable
data class CampusOverlayBusPin(
    val id: String,
    val online: Boolean,
    val x: Float,
    val y: Float,
)

@Immutable
data class CampusOverlaySevenMaPin(
    val id: Long,
    val number: String,
    val isEbike: Boolean,
    val x: Float,
    val y: Float,
)

@Immutable
data class CampusOverlayExpressPin(
    val station: String,
    val pendingCount: Int,
    val x: Float,
    val y: Float,
    val matchedPoi: CampusPoi,
)

@Immutable
data class CampusMapUiState(
    val allPois: List<CampusPoi> = emptyList(),
    val isLoadingPois: Boolean = false,
    val selectedGroup: CampusMapGroup = CampusMapGroup.ALL,
    val searchQuery: String = "",
    val selectedPoi: CampusPoi? = null,
    val selectedPoiPhoto: File? = null,
    val routeStartPoint: CampusMapPoint? = null,
    val routeStartLabel: String? = null,
    val activeRoute: CampusWalkRoute? = null,
    val isRouting: Boolean = false,
    val isNavigating: Boolean = false,
    val isFollowingLocation: Boolean = false,
    val routeProgressIndex: Int = 0,
    val remainingDistanceMeters: Int? = null,
    val myLocation: CampusMapPoint? = null,
    val isLocating: Boolean = false,
    val showPoiMarkers: Boolean = true,
    val showBusLayer: Boolean = false,
    val busOverlayPins: List<CampusOverlayBusPin> = emptyList(),
    val showSevenMaLayer: Boolean = false,
    val sevenMaOverlayPins: List<CampusOverlaySevenMaPin> = emptyList(),
    val showExpressLayer: Boolean = true,
    val expressOverlayPins: List<CampusOverlayExpressPin> = emptyList(),
    val routeNearbySevenMaMeters: Int? = null,
    val nextCourseTarget: NextCourseMapTarget? = null,
    val toastMessage: String? = null,
) {
    val searchResults: List<CampusPoi>
        get() {
            val q = searchQuery.trim()
            if (q.isEmpty()) return emptyList()
            val compactQ = compactQuery(q)
            return allPois
                .filter { poi ->
                    poi.title.contains(q, ignoreCase = true) ||
                        poi.address.contains(q, ignoreCase = true) ||
                        poi.groupLabel.contains(q, ignoreCase = true) ||
                        (compactQ.length >= 2 && compactQuery(poi.title).contains(compactQ, ignoreCase = true))
                }
                .sortedByDescending {
                    when {
                        it.title.startsWith(q, ignoreCase = true) -> 3
                        it.title.contains(q, ignoreCase = true) -> 2
                        else -> 1
                    }
                }
                .take(20)
        }

    val effectiveRemainingMeters: Int
        get() = remainingDistanceMeters ?: activeRoute?.distanceMeters ?: 0

    val effectiveRemainingMinutes: Int
        get() = ((effectiveRemainingMeters / 75.0).toInt()).coerceAtLeast(1)

    val filteredPois: List<CampusPoi>
        get() = if (selectedGroup == CampusMapGroup.ALL) {
            allPois
        } else {
            allPois.filter { selectedGroup.matches(it.category) }
        }

    val categorySheetResults: List<Pair<CampusPoi, Int?>>
        get() {
            if (selectedGroup == CampusMapGroup.ALL) return emptyList()
            val list = filteredPois
            val me = myLocation
            return if (me != null) {
                list.map { poi ->
                    poi to CampusMapProjection.estimateDistanceMeters(me, CampusMapPoint(poi.x, poi.y))
                }.sortedBy { it.second }.take(40)
            } else {
                list.map { it to null }.take(40)
            }
        }
}

private fun compactQuery(raw: String): String =
    raw.replace("园", "").replace("栋", "").replace("楼", "").replace(" ", "")

@KoinViewModel
class CampusMapViewModel(
    private val repository: CampusMapRepository,
    private val widgetRepository: WidgetRepository,
    private val busRepository: BusRepository,
    private val sevenMaRepository: SevenMaRepository,
    private val expressRepository: ExpressRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CampusMapUiState())
    val uiState: StateFlow<CampusMapUiState> = _uiState.asStateFlow()

    private val _tileRevision = MutableStateFlow(0)
    val tileRevision: StateFlow<Int> = _tileRevision.asStateFlow()
    private val tileRevisionCounter = AtomicInteger(0)

    // UI 层 ImageBitmap 缓存：Canvas 120fps 绘制帧直接命中，零对象分配
    private val overviewImageCache = ConcurrentHashMap<String, ImageBitmap>()
    private val detailImageCache = object : LruCache<String, ImageBitmap>(220) {}

    private var busOverlayJob: Job? = null

    init {
        loadCachedPoisThenRefresh()
        prewarmOverviewTiles()
        observeExpressOverlay()
    }

    private fun observeExpressOverlay() {
        viewModelScope.launch {
            expressRepository.ensureLoaded()
            expressRepository.state.collect { state ->
                rebuildExpressOverlayPins(state.pendingParcels.groupBy { it.station }, _uiState.value.allPois)
            }
        }
    }

    private fun rebuildExpressOverlayPins(
        grouped: Map<String, List<com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel>>,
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
        busOverlayJob = viewModelScope.launch {
            while (isActive) {
                runCatching { busRepository.fetchSnapshot() }
                    .onSuccess { snapshot ->
                        val pins = snapshot.vehicles.mapNotNull { v ->
                            val (wgsLng, wgsLat) = CampusMapProjection.gcj02ToWgs84(v.longitude, v.latitude)
                            val pt = CampusMapProjection.wgs84ToPixel(wgsLng, wgsLat) ?: return@mapNotNull null
                            CampusOverlayBusPin(id = v.id, online = v.online, x = pt.x, y = pt.y)
                        }
                        _uiState.update { it.copy(busOverlayPins = pins) }
                    }
                delay(6_000L)
            }
        }
    }

    fun toggleSevenMaLayer() {
        val next = !_uiState.value.showSevenMaLayer
        if (!next) {
            _uiState.update { it.copy(showSevenMaLayer = false, sevenMaOverlayPins = emptyList()) }
            return
        }
        viewModelScope.launch {
            sevenMaRepository.ensureLoaded()
            if (sevenMaRepository.authState.value !is SevenMaAuthState.LoggedIn) {
                _uiState.update { it.copy(toastMessage = "请先在 7MA 页面登录账号后查看校园车辆图层") }
                return@launch
            }
            _uiState.update { it.copy(showSevenMaLayer = true) }
            refreshSevenMaOverlayAt(_uiState.value.myLocation)
        }
    }

    private fun refreshSevenMaOverlayAt(origin: CampusMapPoint?) {
        viewModelScope.launch {
            val anchor = origin ?: CampusMapPoint(
                CampusMapProjection.DEFAULT_CENTER_X,
                CampusMapProjection.DEFAULT_CENTER_Y,
            )
            val (gcjLng, gcjLat) = SevenMaMapProjection.campusMapToGcj02(anchor.x, anchor.y)
            when (val res = sevenMaRepository.getSurroundingCars(gcjLng, gcjLat)) {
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
        viewModelScope.launch {
            val cached = repository.loadCachedPois()
            if (cached.isNotEmpty()) {
                _uiState.update { state ->
                    if (state.allPois.isEmpty()) state.copy(allPois = cached) else state
                }
                refreshNextCourseTarget()
                rebuildExpressOverlayPins(
                    expressRepository.state.value.pendingParcels.groupBy { it.station },
                    _uiState.value.allPois,
                )
            }
            refreshPois()
        }
    }

    fun setShowPoiMarkers(show: Boolean) {
        _uiState.update { it.copy(showPoiMarkers = show) }
    }

    private fun refreshNextCourseTarget() {
        viewModelScope.launch {
            runCatching {
                val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
                val nowTime = LocalTime.now()
                val courses = widgetRepository.getWidgetCoursesByDateRange(today, today).first()
                    .filter { !it.isSkipped && it.position.isNotBlank() }
                    .sortedBy { it.startTime }
                val upcoming = courses.firstOrNull { course ->
                    val end = runCatching { LocalTime.parse(course.endTime) }.getOrNull()
                    end == null || end.isAfter(nowTime)
                } ?: return@runCatching null

                val pois = _uiState.value.allPois
                val matched = matchCourseBuildingPoi(upcoming.position, pois) ?: return@runCatching null
                NextCourseMapTarget(
                    courseName = upcoming.name,
                    rawPosition = upcoming.position,
                    startTime = upcoming.startTime,
                    matchedPoi = matched,
                )
            }.onSuccess { target ->
                _uiState.update { it.copy(nextCourseTarget = target) }
            }
        }
    }

    private fun matchCourseBuildingPoi(position: String, pois: List<CampusPoi>): CampusPoi? {
        if (pois.isEmpty()) return null
        val cleanPos = position.trim()
        if (cleanPos.isEmpty()) return null
        // 1. 直接匹配包含 POI 全名的教学楼/场馆（优先标题更长的精确匹配）
        pois.filter { it.title.length >= 2 && cleanPos.contains(it.title, ignoreCase = true) }
            .maxByOrNull { it.title.length }
            ?.let { return it }
        // 2. 去掉教室门牌号（如「明德楼N201」->「明德」）进行前缀匹配
        val buildingHint = cleanPos.replace(Regex("""[A-Za-z0-9\-－—()\s室层楼馆]+$"""), "").trim()
        if (buildingHint.length >= 2) {
            pois.firstOrNull { it.title.contains(buildingHint, ignoreCase = true) }?.let { return it }
        }
        return null
    }

    /**
     * 启动即在后台预热校本部 z=1 全景常驻瓦片，确保任意缩放都不会露出空白或黑块。
     */
    private fun prewarmOverviewTiles() {
        val overviewCoords = buildList {
            for (tx in 2..9) {
                for (ty in 7..11) {
                    add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
                }
            }
        }
        requestTiles(overviewCoords)
    }

    /**
     * 非阻塞读取 UI 侧 ImageBitmap 缓存（若数据层已有 Bitmap 则就地转换并缓存，保障 120fps 绘制零分配）。
     */
    fun peekTileImage(coord: TileCoord): ImageBitmap? {
        val key = coord.cacheKey
        val cached = if (coord.z == CampusMapProjection.MIN_ZOOM) {
            overviewImageCache[key]
        } else {
            detailImageCache.get(key)
        }
        if (cached != null) return cached
        val bitmap = repository.peekTileBitmap(coord) ?: return null
        return cacheImageBitmap(coord, bitmap)
    }

    private fun cacheImageBitmap(coord: TileCoord, bitmap: Bitmap): ImageBitmap {
        val key = coord.cacheKey
        val image = bitmap.asImageBitmap()
        if (coord.z == CampusMapProjection.MIN_ZOOM) {
            overviewImageCache[key] = image
        } else {
            detailImageCache.put(key, image)
        }
        return image
    }

    /**
     * 在 viewModelScope 中长生命周期拉取瓦片，绝不随手势每帧取消在途下载。
     */
    fun requestTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            if (peekTileImage(coord) != null || repository.isTileKnownMissing(coord)) {
                return@forEach
            }
            viewModelScope.launch {
                val bitmap = repository.loadTileBitmap(coord)
                if (bitmap != null) {
                    cacheImageBitmap(coord, bitmap)
                    _tileRevision.value = tileRevisionCounter.incrementAndGet()
                }
            }
        }
    }

    fun refreshPois() {
        viewModelScope.launch {
            if (_uiState.value.allPois.isEmpty()) {
                _uiState.update { it.copy(isLoadingPois = true) }
            }
            runCatching { repository.refreshPois() }
                .onSuccess { pois ->
                    _uiState.update {
                        it.copy(
                            allPois = if (pois.isNotEmpty()) pois else it.allPois,
                            isLoadingPois = false,
                        )
                    }
                    refreshNextCourseTarget()
                    rebuildExpressOverlayPins(
                        expressRepository.state.value.pendingParcels.groupBy { it.station },
                        _uiState.value.allPois,
                    )
                }
                .onFailure {
                    _uiState.update { it.copy(isLoadingPois = false) }
                }
        }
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
        _uiState.update { it.copy(selectedPoi = poi, selectedPoiPhoto = null) }
        val targetPoi = poi ?: return
        val photoUrl = targetPoi.fullImageUrl ?: targetPoi.thumbUrl ?: return
        viewModelScope.launch {
            runCatching { repository.downloadPhoto(photoUrl) }
                .onSuccess { file ->
                    if (_uiState.value.selectedPoi?.id == targetPoi.id) {
                        _uiState.update { it.copy(selectedPoiPhoto = file) }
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

        viewModelScope.launch {
            _uiState.update { it.copy(isRouting = true) }
            runCatching { repository.fetchWalkRoute(start, startLabel, target) }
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
            id = -System.currentTimeMillis(),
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
        viewModelScope.launch {
            sevenMaRepository.ensureLoaded()
            if (sevenMaRepository.authState.value !is SevenMaAuthState.LoggedIn) return@launch
            val (gcjLng, gcjLat) = SevenMaMapProjection.campusMapToGcj02(start.x, start.y)
            val res = sevenMaRepository.getSurroundingCars(gcjLng, gcjLat)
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

    override fun onCleared() {
        stopBusOverlayPolling()
        super.onCleared()
    }

    fun updateMyGpsLocation(
        lng: Double,
        lat: Double,
        accuracyMeters: Int? = null,
        silent: Boolean = false,
        onLocated: (CampusMapPoint) -> Unit,
    ) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLocating = true) }
            }
            runCatching { repository.convertGpsToPixel(lng, lat) }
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
}
