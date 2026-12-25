package com.wild0408.nanxinshiguang.feature.campusmap.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusWalkRoute
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord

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
    val heading: Double = 0.0,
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
    val selectedPoiPhotoBytes: ByteArray? = null,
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

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CampusMapUiState) return false
        return allPois == other.allPois &&
            isLoadingPois == other.isLoadingPois &&
            selectedGroup == other.selectedGroup &&
            searchQuery == other.searchQuery &&
            selectedPoi == other.selectedPoi &&
            selectedPoiPhotoBytes.contentEquals(other.selectedPoiPhotoBytes) &&
            routeStartPoint == other.routeStartPoint &&
            routeStartLabel == other.routeStartLabel &&
            activeRoute == other.activeRoute &&
            isRouting == other.isRouting &&
            isNavigating == other.isNavigating &&
            isFollowingLocation == other.isFollowingLocation &&
            routeProgressIndex == other.routeProgressIndex &&
            remainingDistanceMeters == other.remainingDistanceMeters &&
            myLocation == other.myLocation &&
            isLocating == other.isLocating &&
            showPoiMarkers == other.showPoiMarkers &&
            showBusLayer == other.showBusLayer &&
            busOverlayPins == other.busOverlayPins &&
            showSevenMaLayer == other.showSevenMaLayer &&
            sevenMaOverlayPins == other.sevenMaOverlayPins &&
            showExpressLayer == other.showExpressLayer &&
            expressOverlayPins == other.expressOverlayPins &&
            routeNearbySevenMaMeters == other.routeNearbySevenMaMeters &&
            nextCourseTarget == other.nextCourseTarget &&
            toastMessage == other.toastMessage
    }

    override fun hashCode(): Int {
        var result = allPois.hashCode()
        result = 31 * result + selectedGroup.hashCode()
        result = 31 * result + searchQuery.hashCode()
        result = 31 * result + (selectedPoi?.hashCode() ?: 0)
        result = 31 * result + (selectedPoiPhotoBytes?.contentHashCode() ?: 0)
        result = 31 * result + (activeRoute?.hashCode() ?: 0)
        result = 31 * result + isNavigating.hashCode()
        result = 31 * result + isFollowingLocation.hashCode()
        result = 31 * result + (myLocation?.hashCode() ?: 0)
        result = 31 * result + showPoiMarkers.hashCode()
        result = 31 * result + showBusLayer.hashCode()
        result = 31 * result + busOverlayPins.hashCode()
        result = 31 * result + showSevenMaLayer.hashCode()
        result = 31 * result + sevenMaOverlayPins.hashCode()
        result = 31 * result + showExpressLayer.hashCode()
        result = 31 * result + expressOverlayPins.hashCode()
        result = 31 * result + (toastMessage?.hashCode() ?: 0)
        return result
    }
}

@Immutable
data class CampusMapActions(
    val onRequestTiles: (List<TileCoord>) -> Unit = {},
    val onSelectPoi: (CampusPoi?) -> Unit = {},
    val onUpdateSearchQuery: (String) -> Unit = {},
    val onClearSearch: () -> Unit = {},
    val onSelectGroup: (CampusMapGroup) -> Unit = {},
    val onSetFollowingLocation: (Boolean) -> Unit = {},
    val onSetShowPoiMarkers: (Boolean) -> Unit = {},
    val onToggleSevenMaLayer: () -> Unit = {},
    val onToggleBusLayer: () -> Unit = {},
    val onToggleExpressLayer: () -> Unit = {},
    val onStopBusOverlayPolling: () -> Unit = {},
    val onPlanWalkRouteTo: (CampusPoi, onSuccess: (CampusWalkRoute) -> Unit) -> Unit = { _, _ -> },
    val onPlanWalkRouteToMapPoint: (CampusMapPoint, onSuccess: (CampusWalkRoute) -> Unit) -> Unit = { _, _ -> },
    val onSetRouteStart: (CampusPoi) -> Unit = {},
    val onStartNavigation: () -> Unit = {},
    val onStopNavigation: () -> Unit = {},
    val onClearRoute: () -> Unit = {},
    val onLocateMe: () -> Unit = {},
    val onConsumeToast: () -> Unit = {},
    val onOpenBusMap: () -> Unit = {},
    val onOpenFreeClassroom: () -> Unit = {},
    val onOpenSevenMa: () -> Unit = {},
    val onOpenExternalNav: (CampusPoi) -> Unit = {},
    val onOpenPano: (String) -> Unit = {},
)

private fun compactQuery(raw: String): String =
    raw.replace("园", "").replace("栋", "").replace("楼", "").replace(" ", "")
