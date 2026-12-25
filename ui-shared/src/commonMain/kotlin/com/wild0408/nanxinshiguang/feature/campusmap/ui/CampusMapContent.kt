package com.wild0408.nanxinshiguang.feature.campusmap.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.melt.GlassMeltConfig
import com.haooz.softglass.melt.GlassMeltGroup
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberAdaptiveWindowMetrics
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapQueryMatcher
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 校园地图交互控制器：由宿主（Android GPS/指南针/BackHandler 或 Desktop 预览台）与共享视图共同持有。
 */
@Stable
class CampusMapUiController {
    val camera: CampusMapCameraState = CampusMapCameraState()
    var searchExpanded by mutableStateOf(false)
    var toolsSheetVisible by mutableStateOf(false)
    var returnToToolsAfterPoiDetail by mutableStateOf(false)
    var sheetExpanded by mutableStateOf(false)

    fun flyTo(
        scope: CoroutineScope,
        targetX: Float,
        targetY: Float,
        targetPpp: Float = camera.ppp.coerceAtMost(3.2f),
        centerInUpperHalf: Boolean = false,
    ) {
        scope.launch {
            val anim = Animatable(0f)
            val startX = camera.centerX
            val startY = camera.centerY
            val startPpp = camera.ppp
            val clampedPpp = targetPpp.coerceIn(MIN_PPP, MAX_PPP)
            val verticalShift = if (centerInUpperHalf && camera.viewportHeight > 0) {
                camera.viewportHeight * 0.21f * clampedPpp
            } else {
                0f
            }
            val clampedX = targetX.coerceIn(2000f, CampusMapProjection.MAP_SIZE - 2000f)
            val clampedY = (targetY - verticalShift).coerceIn(2000f, CampusMapProjection.MAP_SIZE - 2000f)
            anim.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing)) {
                val t = value
                camera.centerX = startX + (clampedX - startX) * t
                camera.centerY = startY + (clampedY - startY) * t
                camera.ppp = startPpp + (clampedPpp - startPpp) * t
            }
        }
    }

    fun closePoiDetail(onClearSelectedPoi: () -> Unit) {
        onClearSelectedPoi()
        if (returnToToolsAfterPoiDetail) {
            returnToToolsAfterPoiDetail = false
            toolsSheetVisible = true
            sheetExpanded = false
        } else {
            sheetExpanded = false
        }
    }
}

@Composable
fun CampusMapContent(
    uiState: CampusMapUiState,
    tileRevision: Int,
    peekTileImage: (TileCoord) -> ImageBitmap?,
    actions: CampusMapActions,
    onBack: () -> Unit,
    initialQuery: String? = null,
    controller: CampusMapUiController = remember { CampusMapUiController() },
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val camera = controller.camera
    val searchFocusRequester = remember { FocusRequester() }
    val categoryResultsListState = rememberLazyListState()

    LaunchedEffect(uiState.selectedGroup) {
        categoryResultsListState.scrollToItem(0)
    }

    val activeSheetMode = when {
        uiState.selectedPoi != null -> MapSheetMode.POI_DETAIL
        controller.toolsSheetVisible -> MapSheetMode.TOOLS
        else -> MapSheetMode.NONE
    }

    var handledInitialQuery by remember(initialQuery) { mutableStateOf(false) }
    LaunchedEffect(initialQuery, uiState.allPois, camera.viewportWidth) {
        val query = initialQuery?.trim().orEmpty()
        if (query.isEmpty() || handledInitialQuery || uiState.allPois.isEmpty() || camera.viewportWidth <= 0) {
            return@LaunchedEffect
        }
        handledInitialQuery = true
        val matched = CampusMapQueryMatcher.matchPoi(query, uiState.allPois)
        if (matched != null) {
            controller.returnToToolsAfterPoiDetail = false
            controller.toolsSheetVisible = false
            controller.sheetExpanded = false
            controller.searchExpanded = false
            actions.onClearSearch()
            actions.onSetFollowingLocation(false)
            actions.onSelectPoi(matched)
            controller.flyTo(scope, matched.x, matched.y, 2.4f, centerInUpperHalf = true)
        } else {
            val fallbackQuery = CampusMapQueryMatcher.extractCampusBuildingQuery(query).ifBlank { query }
            actions.onUpdateSearchQuery(fallbackQuery)
            controller.searchExpanded = true
        }
    }

    LaunchedEffect(camera) {
        var lastKey: CameraTileKey? = null
        snapshotFlow {
            if (camera.viewportWidth <= 0 || camera.viewportHeight <= 0) {
                null
            } else {
                val z = camera.targetZoom()
                val tiles = camera.computeVisibleTiles(z)
                if (tiles.isEmpty()) {
                    null
                } else {
                    val key = CameraTileKey(
                        z = z,
                        startTx = tiles.minOf { it.x },
                        endTx = tiles.maxOf { it.x },
                        startTy = tiles.minOf { it.y },
                        endTy = tiles.maxOf { it.y },
                    )
                    key to tiles
                }
            }
        }.collect { pair ->
            if (pair == null) return@collect
            val (key, tiles) = pair
            if (key != lastKey) {
                lastKey = key
                actions.onRequestTiles(tiles)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            keyboardController?.hide()
            actions.onClearSearch()
            actions.onStopBusOverlayPolling()
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            ToastManager.show(msg)
            actions.onConsumeToast()
        }
    }

    val mapGlassBackdrop = rememberLayerBackdrop()
    val windowMetrics = rememberAdaptiveWindowMetrics()
    val mapRecordPredicate = remember(camera) {
        var lastCenterX = Float.NaN
        var lastCenterY = Float.NaN
        var lastPpp = Float.NaN
        var lastRev = -1
        var lastW = -1
        var lastH = -1
        {
            val changed = camera.centerX != lastCenterX ||
                camera.centerY != lastCenterY ||
                camera.ppp != lastPpp ||
                tileRevision != lastRev ||
                camera.viewportWidth != lastW ||
                camera.viewportHeight != lastH
            lastCenterX = camera.centerX
            lastCenterY = camera.centerY
            lastPpp = camera.ppp
            lastRev = tileRevision
            lastW = camera.viewportWidth
            lastH = camera.viewportHeight
            changed
        }
    }

    val screenHeightDp = windowMetrics.heightDp.dp
    val halfSheetHeight = screenHeightDp * 0.48f
    val fullSheetHeight = screenHeightDp * 0.86f

    GlassMeltGroup(
        modifier = Modifier.fillMaxSize(),
        config = GlassMeltConfig(enabled = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MapCanvasBackdrop),
        ) {
        CampusMapTileCanvas(
            uiState = uiState,
            tileRevision = tileRevision,
            camera = camera,
            peekTileImage = peekTileImage,
            mapGlassBackdrop = mapGlassBackdrop,
            mapRecordPredicate = mapRecordPredicate,
            onSetFollowingLocation = actions.onSetFollowingLocation,
            onPlanWalkRouteToMapPoint = actions.onPlanWalkRouteToMapPoint,
            onFlyTo = { x, y, ppp, centerInUpperHalf ->
                controller.flyTo(scope, x, y, ppp, centerInUpperHalf)
            },
            onSelectPoi = { hit ->
                controller.returnToToolsAfterPoiDetail = false
                controller.toolsSheetVisible = false
                controller.sheetExpanded = false
                actions.onSetFollowingLocation(false)
                actions.onSelectPoi(hit)
                controller.flyTo(scope, hit.x, hit.y, camera.ppp.coerceAtMost(2.8f), centerInUpperHalf = true)
            },
        )

        CampusMapTopSearchOverlay(
            searchExpanded = controller.searchExpanded,
            searchQuery = uiState.searchQuery,
            searchResults = uiState.searchResults,
            selectedGroup = uiState.selectedGroup,
            searchFocusRequester = searchFocusRequester,
            mapGlassBackdrop = mapGlassBackdrop,
            onBackClick = {
                if (controller.searchExpanded) {
                    keyboardController?.hide()
                    actions.onClearSearch()
                    controller.searchExpanded = false
                }
                onBack()
            },
            onExpandSearch = { controller.searchExpanded = true },
            onCollapseSearch = {
                actions.onClearSearch()
                controller.searchExpanded = false
            },
            onSearchQueryChange = actions.onUpdateSearchQuery,
            onClearGroupFilter = { actions.onSelectGroup(CampusMapGroup.ALL) },
            onSelectSearchResult = { poi ->
                actions.onClearSearch()
                controller.searchExpanded = false
                controller.returnToToolsAfterPoiDetail = false
                controller.toolsSheetVisible = false
                controller.sheetExpanded = false
                actions.onSetFollowingLocation(false)
                actions.onSelectPoi(poi)
                controller.flyTo(scope, poi.x, poi.y, 2.4f, centerInUpperHalf = true)
            },
        )

        if (!controller.searchExpanded && activeSheetMode == MapSheetMode.NONE) {
            CampusMapLayerToggleRow(
                showSevenMa = uiState.showSevenMaLayer,
                sevenMaCount = uiState.sevenMaOverlayPins.size,
                showBus = uiState.showBusLayer,
                busOnlineCount = uiState.busOverlayPins.count { it.online },
                showExpress = uiState.showExpressLayer,
                expressCount = uiState.expressOverlayPins.sumOf { it.pendingCount },
                onToggleSevenMa = actions.onToggleSevenMaLayer,
                onToggleBus = actions.onToggleBusLayer,
                onToggleExpress = actions.onToggleExpressLayer,
                modifier = Modifier.align(Alignment.TopStart),
            )
        }

        if (activeSheetMode == MapSheetMode.NONE) {
            uiState.activeRoute?.let { route ->
                CampusMapRouteStatusCard(
                    route = route,
                    isNavigating = uiState.isNavigating,
                    effectiveRemainingMeters = uiState.effectiveRemainingMeters,
                    effectiveRemainingMinutes = uiState.effectiveRemainingMinutes,
                    nearbySevenMaMeters = uiState.routeNearbySevenMaMeters,
                    onOpenSevenMa = actions.onOpenSevenMa,
                    onToggleNavigation = {
                        if (uiState.isNavigating) {
                            actions.onStopNavigation()
                        } else {
                            actions.onStartNavigation()
                            actions.onLocateMe()
                        }
                    },
                    onClearRoute = actions.onClearRoute,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
        }

        CampusMapSelectedPoiBubble(
            selectedPoi = uiState.selectedPoi,
            sheetExpanded = controller.sheetExpanded,
            camera = camera,
        )

        CampusMapFloatingControls(
            activeSheetMode = activeSheetMode,
            sheetExpanded = controller.sheetExpanded,
            halfSheetHeight = halfSheetHeight,
            isFollowingActive = uiState.isFollowingLocation && uiState.myLocation != null,
            mapGlassBackdrop = mapGlassBackdrop,
            onZoomIn = {
                controller.flyTo(scope, camera.centerX, camera.centerY, (camera.ppp * 0.55f).coerceAtLeast(MIN_PPP))
            },
            onZoomOut = {
                controller.flyTo(scope, camera.centerX, camera.centerY, (camera.ppp * 1.8f).coerceAtMost(MAX_PPP))
            },
            onLocateMe = actions.onLocateMe,
            onOpenTools = {
                controller.sheetExpanded = false
                controller.toolsSheetVisible = true
            },
            modifier = Modifier.align(Alignment.BottomEnd),
        )

        MapNonModalSheetContainer(
            mode = activeSheetMode,
            expanded = controller.sheetExpanded,
            halfHeight = halfSheetHeight,
            fullHeight = fullSheetHeight,
            showBackToTools = activeSheetMode == MapSheetMode.POI_DETAIL && controller.returnToToolsAfterPoiDetail,
            onExpandedChange = { controller.sheetExpanded = it },
            onHeaderCloseOrBack = {
                if (activeSheetMode == MapSheetMode.POI_DETAIL) {
                    controller.closePoiDetail { actions.onSelectPoi(null) }
                } else {
                    controller.toolsSheetVisible = false
                    controller.sheetExpanded = false
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) { currentMode ->
            when (currentMode) {
                MapSheetMode.TOOLS -> {
                    CampusMapToolsContent(
                        selectedGroup = uiState.selectedGroup,
                        categoryResults = uiState.categorySheetResults,
                        categoryResultsListState = categoryResultsListState,
                        nextCourseTarget = uiState.nextCourseTarget,
                        myLocation = uiState.myLocation,
                        showPoiMarkers = uiState.showPoiMarkers,
                        hasActiveRoute = uiState.activeRoute != null,
                        onSelectGroup = actions.onSelectGroup,
                        onFocusPoi = { poi ->
                            controller.returnToToolsAfterPoiDetail = true
                            controller.toolsSheetVisible = false
                            controller.sheetExpanded = false
                            actions.onSetFollowingLocation(false)
                            actions.onSelectPoi(poi)
                            controller.flyTo(scope, poi.x, poi.y, 2.4f, centerInUpperHalf = true)
                        },
                        onRouteToPoi = { poi ->
                            controller.returnToToolsAfterPoiDetail = false
                            controller.toolsSheetVisible = false
                            controller.sheetExpanded = false
                            actions.onPlanWalkRouteTo(poi) { route ->
                                val mid = route.points[route.points.size / 2]
                                controller.flyTo(scope, mid.x, mid.y, camera.ppp.coerceAtLeast(4.5f).coerceAtMost(9.5f))
                            }
                        },
                        onTogglePoiMarkers = actions.onSetShowPoiMarkers,
                        onResetOverview = {
                            controller.toolsSheetVisible = false
                            controller.sheetExpanded = false
                            actions.onSetFollowingLocation(false)
                            controller.flyTo(
                                scope,
                                CampusMapProjection.DEFAULT_CENTER_X,
                                CampusMapProjection.DEFAULT_CENTER_Y,
                                INITIAL_PPP,
                            )
                        },
                        onOpenBusMap = {
                            controller.toolsSheetVisible = false
                            actions.onOpenBusMap()
                        },
                        onOpenFreeClassroom = {
                            controller.toolsSheetVisible = false
                            actions.onOpenFreeClassroom()
                        },
                        onClearRoute = {
                            controller.toolsSheetVisible = false
                            actions.onClearRoute()
                        },
                    )
                }

                MapSheetMode.POI_DETAIL -> {
                    uiState.selectedPoi?.let { currentPoi ->
                        CampusPoiDetailContent(
                            poi = currentPoi,
                            photoBytes = uiState.selectedPoiPhotoBytes,
                            isRouting = uiState.isRouting,
                            onPlanRoute = { target ->
                                controller.returnToToolsAfterPoiDetail = false
                                controller.sheetExpanded = false
                                actions.onPlanWalkRouteTo(target) { route ->
                                    val mid = route.points[route.points.size / 2]
                                    controller.flyTo(scope, mid.x, mid.y, camera.ppp.coerceAtLeast(4.5f).coerceAtMost(9.5f))
                                }
                            },
                            onSetAsStart = { poi ->
                                controller.returnToToolsAfterPoiDetail = false
                                controller.sheetExpanded = false
                                actions.onSetRouteStart(poi)
                            },
                            onOpenExternalNav = actions.onOpenExternalNav,
                            onOpenFreeClassroom = {
                                controller.returnToToolsAfterPoiDetail = false
                                actions.onSelectPoi(null)
                                actions.onOpenFreeClassroom()
                            },
                            onOpenPano = actions.onOpenPano,
                        )
                    }
                }

                MapSheetMode.NONE -> Unit
            }
        }
        }
    }
}
