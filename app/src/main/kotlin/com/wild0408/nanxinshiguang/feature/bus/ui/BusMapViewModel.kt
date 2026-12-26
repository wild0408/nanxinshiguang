package com.wild0408.nanxinshiguang.feature.bus.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.bus.data.BusRepository
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapRepository
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import java.util.concurrent.atomic.AtomicInteger

@KoinViewModel
class BusMapViewModel(
    private val repository: BusRepository,
    private val campusMapRepository: CampusMapRepository? = null,
) : ViewModel() {

    private val controller = BusMapController(
        scope = viewModelScope,
        fetchSnapshot = repository::fetchSnapshot,
    )

    val uiState: StateFlow<BusMapUiState> = controller.uiState

    private val tileRevisionCounter = AtomicInteger(0)
    private val _tileRevision = MutableStateFlow(0)
    val tileRevision: StateFlow<Int> = _tileRevision.asStateFlow()

    init {
        prewarmOverviewTiles()
    }

    private fun prewarmOverviewTiles() {
        if (campusMapRepository == null) return
        val overviewCoords = buildList {
            for (tx in 2..9) {
                for (ty in 7..11) {
                    add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
                }
            }
        }
        requestTiles(overviewCoords)
    }

    fun peekTileBitmap(coord: TileCoord): Bitmap? = campusMapRepository?.peekTileBitmap(coord)

    fun requestTiles(coords: List<TileCoord>) {
        val tileRepo = campusMapRepository ?: return
        coords.forEach { coord ->
            if (tileRepo.peekTileBitmap(coord) != null ||
                tileRepo.isTileKnownMissing(coord)
            ) {
                return@forEach
            }
            viewModelScope.launch {
                val bmp = tileRepo.loadTileBitmap(coord)
                if (bmp != null) {
                    _tileRevision.value = tileRevisionCounter.incrementAndGet()
                }
            }
        }
    }

    fun startPolling() = controller.startPolling()

    fun stopPolling() = controller.stopPolling()

    fun refresh() = controller.refresh()

    internal suspend fun refreshNow() = controller.refreshNow()
}
