package com.wild0408.nanxinshiguang.feature.campusmap.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapRepository
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusWalkRoute
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.express.data.ExpressRepository
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRepository
import com.wild0408.nanxinshiguang.widget.WidgetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

@KoinViewModel
class CampusMapViewModel(
    private val repository: CampusMapRepository,
    private val widgetRepository: WidgetRepository,
    private val busRepository: BusRepository,
    private val sevenMaRepository: SevenMaRepository,
    private val expressRepository: ExpressRepository,
) : ViewModel() {

    private val controller = CampusMapController(
        scope = viewModelScope,
        dataSource = object : CampusMapControllerDataSource {
            override val expressState: StateFlow<ExpressState> = expressRepository.state
            override suspend fun ensureExpressLoaded() = expressRepository.ensureLoaded()
            override suspend fun loadCachedPois(): List<CampusPoi> = repository.loadCachedPois()
            override suspend fun refreshPois(): List<CampusPoi> = repository.refreshPois()
            override suspend fun downloadPoiPhotoBytes(url: String): ByteArray? =
                repository.downloadPhoto(url)?.readBytes()

            override suspend fun fetchWalkRoute(
                start: CampusMapPoint,
                startLabel: String,
                target: CampusPoi,
            ): CampusWalkRoute? = repository.fetchWalkRoute(start, startLabel, target)

            override suspend fun fetchBusSnapshot() = busRepository.fetchSnapshot()

            override suspend fun isSevenMaLoggedIn(): Boolean {
                sevenMaRepository.ensureLoaded()
                return sevenMaRepository.authState.value is SevenMaAuthState.LoggedIn
            }

            override suspend fun fetchNearbySevenMa(gcjLng: Double, gcjLat: Double) =
                sevenMaRepository.getSurroundingCars(gcjLng, gcjLat)

            override suspend fun convertGpsToPixel(lng: Double, lat: Double): CampusMapPoint? =
                repository.convertGpsToPixel(lng, lat)

            override suspend fun resolveNextCourseTarget(pois: List<CampusPoi>): NextCourseMapTarget? =
                resolveAndroidNextCourseTarget(pois)
        },
    )

    val uiState: StateFlow<CampusMapUiState> = controller.uiState

    private val _tileRevision = MutableStateFlow(0)
    val tileRevision: StateFlow<Int> = _tileRevision.asStateFlow()
    private val tileRevisionCounter = AtomicInteger(0)

    // UI 层 ImageBitmap 缓存：Canvas 120fps 绘制帧直接命中，零对象分配
    private val overviewImageCache = ConcurrentHashMap<String, ImageBitmap>()
    private val detailImageCache = object : LruCache<String, ImageBitmap>(220) {}

    init {
        controller.start()
        prewarmOverviewTiles()
    }

    private suspend fun resolveAndroidNextCourseTarget(pois: List<CampusPoi>): NextCourseMapTarget? {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
        val nowTime = LocalTime.now()
        val courses = widgetRepository.getWidgetCoursesByDateRange(today, today).first()
            .filter { !it.isSkipped && it.position.isNotBlank() }
            .sortedBy { it.startTime }
        val upcoming = courses.firstOrNull { course ->
            val end = runCatching { LocalTime.parse(course.endTime) }.getOrNull()
            end == null || end.isAfter(nowTime)
        } ?: return null
        val matched = matchCourseBuildingPoi(upcoming.position, pois) ?: return null
        return NextCourseMapTarget(
            courseName = upcoming.name,
            rawPosition = upcoming.position,
            startTime = upcoming.startTime,
            matchedPoi = matched,
        )
    }

    private fun matchCourseBuildingPoi(position: String, pois: List<CampusPoi>): CampusPoi? {
        if (pois.isEmpty()) return null
        val cleanPos = position.trim()
        if (cleanPos.isEmpty()) return null
        pois.filter { it.title.length >= 2 && cleanPos.contains(it.title, ignoreCase = true) }
            .maxByOrNull { it.title.length }
            ?.let { return it }
        val buildingHint = cleanPos.replace(Regex("""[A-Za-z0-9\-－—()\s室层楼馆]+$"""), "").trim()
        if (buildingHint.length >= 2) {
            pois.firstOrNull { it.title.contains(buildingHint, ignoreCase = true) }?.let { return it }
        }
        return null
    }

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

    fun toggleBusLayer() = controller.toggleBusLayer()
    fun stopBusOverlayPolling() = controller.stopBusOverlayPolling()
    fun toggleSevenMaLayer() = controller.toggleSevenMaLayer()
    fun toggleExpressLayer() = controller.toggleExpressLayer()
    fun setShowPoiMarkers(show: Boolean) = controller.setShowPoiMarkers(show)
    fun refreshPois() = controller.refreshPois()
    fun selectGroup(group: CampusMapGroup) = controller.selectGroup(group)
    fun updateSearchQuery(query: String) = controller.updateSearchQuery(query)
    fun clearSearch() = controller.clearSearch()
    fun selectPoi(poi: CampusPoi?) = controller.selectPoi(poi)
    fun setRouteStart(poi: CampusPoi) = controller.setRouteStart(poi)
    fun planWalkRouteTo(target: CampusPoi, onRouteReady: (CampusWalkRoute) -> Unit = {}) =
        controller.planWalkRouteTo(target, onRouteReady)

    fun planWalkRouteToMapPoint(point: CampusMapPoint, onRouteReady: (CampusWalkRoute) -> Unit = {}) =
        controller.planWalkRouteToMapPoint(point, onRouteReady)

    fun startNavigation() = controller.startNavigation()
    fun stopNavigation() = controller.stopNavigation()
    fun setFollowingLocation(following: Boolean) = controller.setFollowingLocation(following)
    fun clearRoute() = controller.clearRoute()

    fun updateMyGpsLocation(
        lng: Double,
        lat: Double,
        accuracyMeters: Int? = null,
        silent: Boolean = false,
        onLocated: (CampusMapPoint) -> Unit,
    ) = controller.updateMyGpsLocation(lng, lat, accuracyMeters, silent, onLocated)

    fun setLocating(active: Boolean) = controller.setLocating(active)
    fun showToast(message: String) = controller.showToast(message)
    fun consumeToast() = controller.consumeToast()

    override fun onCleared() {
        controller.stopBusOverlayPolling()
        super.onCleared()
    }
}
