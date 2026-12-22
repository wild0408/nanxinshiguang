package com.wild0408.nanxinshiguang.feature.campusmap.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapQueryMatcher
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.viewmodel.koinViewModel
import kotlin.math.roundToInt

/**
 * 纯 Compose 原生多级瓦片校园地图（校本部）：
 * 直连 map.nuist.edu.cn 官方 z=1..5 瓦片金字塔、415 处官方 POI 与步行路径规划。
 */
@Composable
fun CampusMapScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    initialQuery: String? = null,
    viewModel: CampusMapViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tileRevision by viewModel.tileRevision.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val camera = remember { CampusMapCameraState() }
    val latestUiState by rememberUpdatedState(uiState)
    var searchExpanded by remember { mutableStateOf(false) }
    var toolsSheetVisible by remember { mutableStateOf(false) }
    var returnToToolsAfterPoiDetail by remember { mutableStateOf(false) }
    var sheetExpanded by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val categoryResultsListState = rememberLazyListState()

    LaunchedEffect(uiState.selectedGroup) {
        categoryResultsListState.scrollToItem(0)
    }

    val activeSheetMode = when {
        uiState.selectedPoi != null -> MapSheetMode.POI_DETAIL
        toolsSheetVisible -> MapSheetMode.TOOLS
        else -> MapSheetMode.NONE
    }

    fun closePoiDetail() {
        viewModel.selectPoi(null)
        if (returnToToolsAfterPoiDetail) {
            returnToToolsAfterPoiDetail = false
            toolsSheetVisible = true
            sheetExpanded = false
        } else {
            sheetExpanded = false
        }
    }

    BackHandler(enabled = searchExpanded || activeSheetMode != MapSheetMode.NONE) {
        when {
            searchExpanded -> {
                keyboardController?.hide()
                viewModel.clearSearch()
                searchExpanded = false
            }
            activeSheetMode == MapSheetMode.POI_DETAIL -> closePoiDetail()
            activeSheetMode == MapSheetMode.TOOLS -> {
                if (sheetExpanded) {
                    sheetExpanded = false
                } else {
                    toolsSheetVisible = false
                }
            }
        }
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    fun flyTo(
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
            // 半屏面板展开时将目标点抬升至上半屏可视中心，避免被底部面板遮挡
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

    // 深链/外部查询定位：等待 POI 与视口尺寸均就绪后再自动匹配并飞向目标，未精确命中则展开搜索结果
    var handledInitialQuery by remember(initialQuery) { mutableStateOf(false) }
    LaunchedEffect(initialQuery, uiState.allPois, camera.viewportWidth) {
        val query = initialQuery?.trim().orEmpty()
        if (query.isEmpty() || handledInitialQuery || uiState.allPois.isEmpty() || camera.viewportWidth <= 0) {
            return@LaunchedEffect
        }
        handledInitialQuery = true
        val matched = CampusMapQueryMatcher.matchPoi(query, uiState.allPois)
        if (matched != null) {
            returnToToolsAfterPoiDetail = false
            toolsSheetVisible = false
            sheetExpanded = false
            searchExpanded = false
            viewModel.clearSearch()
            viewModel.setFollowingLocation(false)
            viewModel.selectPoi(matched)
            flyTo(matched.x, matched.y, 2.4f, centerInUpperHalf = true)
        } else {
            val fallbackQuery = CampusMapQueryMatcher.extractCampusBuildingQuery(query).ifBlank { query }
            viewModel.updateSearchQuery(fallbackQuery)
            searchExpanded = true
        }
    }

    // 仅当可见瓦片索引集合真正变化时才提交加载请求，绝不随手势每帧取消在途下载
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
                viewModel.requestTiles(tiles)
            }
        }
    }

    // 离开地图页兜底：任何离开路径（返回按钮、手势返回、切目的地）都不残留搜索态，
    // 否则 ViewModel 中持久化的 searchQuery 会让下次进入直接弹出结果浮层。
    DisposableEffect(Unit) {
        onDispose {
            keyboardController?.hide()
            viewModel.clearSearch()
            viewModel.stopBusOverlayPolling()
        }
    }

    // 罗盘方向传感器：实时更新高德同款指向光束（仅在 Canvas 绘制阶段读取，零重组）
    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotationSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (sensorManager == null || rotationSensor == null) {
            onDispose {}
        } else {
            val rotationMatrix = FloatArray(9)
            val remappedMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            var smoothedAzimuth: Float? = null
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                    SensorManager.getOrientation(rotationMatrix, orientation)
                    val pitchDeg = Math.toDegrees(orientation[1].toDouble())
                    // 手机接近竖直握持时切换坐标系，防止方位角翻转 180°
                    val activeMatrix = if (kotlin.math.abs(pitchDeg) > 62.0) {
                        SensorManager.remapCoordinateSystem(
                            rotationMatrix,
                            SensorManager.AXIS_X,
                            SensorManager.AXIS_Z,
                            remappedMatrix,
                        )
                        remappedMatrix
                    } else {
                        rotationMatrix
                    }
                    SensorManager.getOrientation(activeMatrix, orientation)
                    val rawDeg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).toFloat()
                    val prev = smoothedAzimuth
                    val next = if (prev == null) {
                        rawDeg
                    } else {
                        var delta = rawDeg - prev
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        (prev + delta * 0.18f + 360f) % 360f
                    }
                    smoothedAzimuth = next
                    camera.headingDeg = next
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    // 打开地图页面即自动后台持续实时定位（离开页面自动注销，绝不耗电）
    LaunchedEffect(hasLocationPermission) {
        if (!hasLocationPermission) return@LaunchedEffect

        // 先静默读取一次最近位置秒出蓝点
        readBestLastKnownLocation(context)?.let { cached ->
            val acc = if (cached.hasAccuracy()) cached.accuracy.roundToInt() else null
            viewModel.updateMyGpsLocation(
                lng = cached.longitude,
                lat = cached.latitude,
                accuracyMeters = acc,
                silent = true,
            ) { pt ->
                if (latestUiState.isFollowingLocation) {
                    flyTo(pt.x, pt.y, camera.ppp.coerceAtMost(2.8f))
                }
            }
        }

        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return@LaunchedEffect
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val acc = if (location.hasAccuracy()) location.accuracy.roundToInt() else null
                viewModel.updateMyGpsLocation(
                    lng = location.longitude,
                    lat = location.latitude,
                    accuracyMeters = acc,
                    silent = true,
                ) { pt ->
                    if (latestUiState.isFollowingLocation) {
                        flyTo(pt.x, pt.y, camera.ppp.coerceAtMost(2.8f))
                    }
                }
            }
        }
        try {
            if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                runCatching {
                    manager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        2_000L,
                        2f,
                        listener,
                        Looper.getMainLooper(),
                    )
                }
            }
            if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                runCatching {
                    manager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        3_000L,
                        2f,
                        listener,
                        Looper.getMainLooper(),
                    )
                }
            }
            awaitCancellation()
        } finally {
            runCatching { manager.removeUpdates(listener) }
        }
    }

    fun recenterAndFollow() {
        viewModel.setFollowingLocation(true)
        val existing = latestUiState.myLocation
        if (existing != null) {
            flyTo(existing.x, existing.y, camera.ppp.coerceAtMost(2.6f))
            return
        }
        scope.launch {
            val cached = readBestLastKnownLocation(context)
            if (cached != null) {
                val acc = if (cached.hasAccuracy()) cached.accuracy.roundToInt() else null
                viewModel.updateMyGpsLocation(cached.longitude, cached.latitude, acc) { pt ->
                    flyTo(pt.x, pt.y, 2.6f)
                }
            } else {
                viewModel.setLocating(true)
                val fresh = requestFreshLocation(context)
                if (fresh != null) {
                    val acc = if (fresh.hasAccuracy()) fresh.accuracy.roundToInt() else null
                    viewModel.updateMyGpsLocation(fresh.longitude, fresh.latitude, acc) { pt ->
                        flyTo(pt.x, pt.y, 2.6f)
                    }
                } else {
                    viewModel.setLocating(false)
                    viewModel.showToast("暂未获取到系统定位，请在室外或开启位置服务后重试")
                }
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results.values.any { it }
        if (granted) {
            hasLocationPermission = true
            recenterAndFollow()
        } else {
            viewModel.showToast("未授予定位权限")
        }
    }

    fun triggerLocateMe() {
        if (!hasLocationPermission) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
            return
        }
        recenterAndFollow()
    }

    LaunchedEffect(uiState.toastMessage) {
        uiState.toastMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    // 地图画布玻璃采样层：供返回/缩放/定位/更多按钮实时折射地图内容
    val mapGlassBackdrop = rememberLayerBackdrop()
    val mapRecordPredicate = remember(camera) {
        var lastCenterX = Float.NaN
        var lastCenterY = Float.NaN
        var lastPpp = Float.NaN
        var lastRev = -1
        {
            val changed = camera.centerX != lastCenterX ||
                camera.centerY != lastCenterY ||
                camera.ppp != lastPpp ||
                tileRevision != lastRev
            lastCenterX = camera.centerX
            lastCenterY = camera.centerY
            lastPpp = camera.ppp
            lastRev = tileRevision
            changed
        }
    }

    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val halfSheetHeight = screenHeightDp * 0.48f
    val fullSheetHeight = screenHeightDp * 0.86f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MapCanvasBackdrop),
    ) {
        // 1. 底层全屏纯 Compose 瓦片地图画布
        CampusMapTileCanvas(
            uiState = uiState,
            tileRevision = tileRevision,
            camera = camera,
            viewModel = viewModel,
            mapGlassBackdrop = mapGlassBackdrop,
            mapRecordPredicate = mapRecordPredicate,
            onFlyTo = { x, y, ppp, centerInUpperHalf ->
                flyTo(x, y, ppp, centerInUpperHalf)
            },
            onSelectPoi = { hit ->
                returnToToolsAfterPoiDetail = false
                toolsSheetVisible = false
                sheetExpanded = false
                viewModel.setFollowingLocation(false)
                viewModel.selectPoi(hit)
                flyTo(hit.x, hit.y, camera.ppp.coerceAtMost(2.8f), centerInUpperHalf = true)
            },
        )

        // 2. 顶部悬浮控制区：左侧返回 + 右侧弹性形变搜索胶囊 + 分类胶囊 + 搜索结果浮层
        CampusMapTopSearchOverlay(
            searchExpanded = searchExpanded,
            searchQuery = uiState.searchQuery,
            searchResults = uiState.searchResults,
            selectedGroup = uiState.selectedGroup,
            searchFocusRequester = searchFocusRequester,
            mapGlassBackdrop = mapGlassBackdrop,
            onBackClick = {
                // 顶部返回按钮绕过了 BackHandler，需在这里显式收起搜索并清空查询，
                // 否则 ViewModel 中残留的 searchQuery 会在重进地图页时恢复出结果浮层。
                if (searchExpanded) {
                    keyboardController?.hide()
                    viewModel.clearSearch()
                    searchExpanded = false
                }
                onBack()
            },
            onExpandSearch = { searchExpanded = true },
            onCollapseSearch = {
                viewModel.clearSearch()
                searchExpanded = false
            },
            onSearchQueryChange = viewModel::updateSearchQuery,
            onClearGroupFilter = { viewModel.selectGroup(CampusMapGroup.ALL) },
            onSelectSearchResult = { poi ->
                viewModel.clearSearch()
                searchExpanded = false
                returnToToolsAfterPoiDetail = false
                toolsSheetVisible = false
                sheetExpanded = false
                viewModel.setFollowingLocation(false)
                viewModel.selectPoi(poi)
                flyTo(poi.x, poi.y, 2.4f, centerInUpperHalf = true)
            },
        )

        // 2.5 轻量化校园地图多图层叠加胶囊（7MA 车辆 / 实时公交 / 待取快递驿站）
        if (!searchExpanded && activeSheetMode == MapSheetMode.NONE) {
            CampusMapLayerToggleRow(
                showSevenMa = uiState.showSevenMaLayer,
                sevenMaCount = uiState.sevenMaOverlayPins.size,
                showBus = uiState.showBusLayer,
                busOnlineCount = uiState.busOverlayPins.count { it.online },
                showExpress = uiState.showExpressLayer,
                expressCount = uiState.expressOverlayPins.sumOf { it.pendingCount },
                onToggleSevenMa = viewModel::toggleSevenMaLayer,
                onToggleBus = viewModel::toggleBusLayer,
                onToggleExpress = viewModel::toggleExpressLayer,
                modifier = Modifier.align(Alignment.TopStart),
            )
        }

        // 3. 底部步行路线 / 实时导航状态卡片（有底部面板展开时自动避让隐藏）
        if (activeSheetMode == MapSheetMode.NONE) {
            uiState.activeRoute?.let { route ->
                CampusMapRouteStatusCard(
                    route = route,
                    isNavigating = uiState.isNavigating,
                    effectiveRemainingMeters = uiState.effectiveRemainingMeters,
                    effectiveRemainingMinutes = uiState.effectiveRemainingMinutes,
                    nearbySevenMaMeters = uiState.routeNearbySevenMaMeters,
                    onOpenSevenMa = { onNavigate(Destination.SevenMa()) },
                    onToggleNavigation = {
                        if (uiState.isNavigating) {
                            viewModel.stopNavigation()
                        } else {
                            viewModel.startNavigation()
                            triggerLocateMe()
                        }
                    },
                    onClearRoute = viewModel::clearRoute,
                    modifier = Modifier.align(Alignment.BottomStart),
                )
            }
        }

        // 4. 选中地点的名称气泡（直接跟随地图红点，拖图时实时同步）
        CampusMapSelectedPoiBubble(
            selectedPoi = uiState.selectedPoi,
            sheetExpanded = sheetExpanded,
            camera = camera,
        )

        // 5. 右下角悬浮工具列（半屏面板展开时自动上移避让，全屏时淡出隐藏）
        CampusMapFloatingControls(
            activeSheetMode = activeSheetMode,
            sheetExpanded = sheetExpanded,
            halfSheetHeight = halfSheetHeight,
            isFollowingActive = uiState.isFollowingLocation && uiState.myLocation != null,
            mapGlassBackdrop = mapGlassBackdrop,
            onZoomIn = {
                flyTo(camera.centerX, camera.centerY, (camera.ppp * 0.55f).coerceAtLeast(MIN_PPP))
            },
            onZoomOut = {
                flyTo(camera.centerX, camera.centerY, (camera.ppp * 1.8f).coerceAtMost(MAX_PPP))
            },
            onLocateMe = { triggerLocateMe() },
            onOpenTools = {
                sheetExpanded = false
                toolsSheetVisible = true
            },
            modifier = Modifier.align(Alignment.BottomEnd),
        )

        // 6. 非模态可拖拽底部面板（无背景压暗、外部地图完全可拖动/缩放；支持半屏 ⇄ 全屏与连贯返回）
        MapNonModalSheetContainer(
            mode = activeSheetMode,
            expanded = sheetExpanded,
            halfHeight = halfSheetHeight,
            fullHeight = fullSheetHeight,
            showBackToTools = activeSheetMode == MapSheetMode.POI_DETAIL && returnToToolsAfterPoiDetail,
            onExpandedChange = { sheetExpanded = it },
            onHeaderCloseOrBack = {
                if (activeSheetMode == MapSheetMode.POI_DETAIL) {
                    closePoiDetail()
                } else {
                    toolsSheetVisible = false
                    sheetExpanded = false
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
                        onSelectGroup = { group -> viewModel.selectGroup(group) },
                        onFocusPoi = { poi ->
                            returnToToolsAfterPoiDetail = true
                            toolsSheetVisible = false
                            sheetExpanded = false
                            viewModel.setFollowingLocation(false)
                            viewModel.selectPoi(poi)
                            flyTo(poi.x, poi.y, 2.4f, centerInUpperHalf = true)
                        },
                        onRouteToPoi = { poi ->
                            returnToToolsAfterPoiDetail = false
                            toolsSheetVisible = false
                            sheetExpanded = false
                            viewModel.planWalkRouteTo(poi) { route ->
                                val mid = route.points[route.points.size / 2]
                                flyTo(mid.x, mid.y, camera.ppp.coerceAtLeast(4.5f).coerceAtMost(9.5f))
                            }
                        },
                        onTogglePoiMarkers = viewModel::setShowPoiMarkers,
                        onResetOverview = {
                            toolsSheetVisible = false
                            sheetExpanded = false
                            viewModel.setFollowingLocation(false)
                            flyTo(
                                CampusMapProjection.DEFAULT_CENTER_X,
                                CampusMapProjection.DEFAULT_CENTER_Y,
                                INITIAL_PPP,
                            )
                        },
                        onOpenBusMap = {
                            toolsSheetVisible = false
                            onNavigate(Destination.BusMap)
                        },
                        onOpenFreeClassroom = {
                            toolsSheetVisible = false
                            onNavigate(Destination.FreeClassroom)
                        },
                        onClearRoute = {
                            toolsSheetVisible = false
                            viewModel.clearRoute()
                        },
                    )
                }

                MapSheetMode.POI_DETAIL -> {
                    uiState.selectedPoi?.let { currentPoi ->
                        CampusPoiDetailContent(
                            poi = currentPoi,
                            photoFile = uiState.selectedPoiPhoto,
                            isRouting = uiState.isRouting,
                            onPlanRoute = { target ->
                                returnToToolsAfterPoiDetail = false
                                sheetExpanded = false
                                viewModel.planWalkRouteTo(target) { route ->
                                    val mid = route.points[route.points.size / 2]
                                    flyTo(mid.x, mid.y, camera.ppp.coerceAtLeast(4.5f).coerceAtMost(9.5f))
                                }
                            },
                            onSetAsStart = { poi ->
                                returnToToolsAfterPoiDetail = false
                                sheetExpanded = false
                                viewModel.setRouteStart(poi)
                            },
                            onOpenExternalNav = { poi -> openExternalMapSearch(context, poi.title) },
                            onOpenFreeClassroom = {
                                returnToToolsAfterPoiDetail = false
                                viewModel.selectPoi(null)
                                onNavigate(Destination.FreeClassroom)
                            },
                            onOpenPano = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                        )
                    }
                }

                MapSheetMode.NONE -> Unit
            }
        }
    }
}

@SuppressLint("MissingPermission")
private fun readBestLastKnownLocation(context: Context): Location? {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    return providers
        .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
        .maxByOrNull { it.elapsedRealtimeNanos }
}

@SuppressLint("MissingPermission")
private suspend fun requestFreshLocation(context: Context): Location? {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = buildList {
        if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            add(LocationManager.GPS_PROVIDER)
        }
        if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            add(LocationManager.NETWORK_PROVIDER)
        }
    }
    if (providers.isEmpty()) return null

    return withTimeoutOrNull(5_000L) {
        coroutineScope {
            val winner = CompletableDeferred<Location?>()
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    AppLog.d(
                        "CampusMapLoc",
                        "update provider=${location.provider} lat=${location.latitude} lng=${location.longitude} acc=${location.accuracy} amap=${location.extras?.getInt("amap", 0)}",
                    )
                    if (!winner.isCompleted) {
                        winner.complete(location)
                    }
                }
            }
            try {
                providers.forEach { provider ->
                    runCatching {
                        manager.requestLocationUpdates(
                            provider,
                            0L,
                            0f,
                            listener,
                            Looper.getMainLooper(),
                        )
                    }
                }
                winner.await()
            } finally {
                runCatching { manager.removeUpdates(listener) }
            }
        }
    }
}
