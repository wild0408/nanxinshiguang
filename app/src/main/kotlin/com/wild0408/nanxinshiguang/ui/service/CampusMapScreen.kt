package com.wild0408.nanxinshiguang.ui.service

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
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.ExpandLess
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.iconbutton.IconButtonDefaults
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCanvasBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.campusmap.CampusMapGroup
import com.wild0408.nanxinshiguang.data.campusmap.CampusMapPoint
import com.wild0408.nanxinshiguang.data.campusmap.CampusMapProjection
import com.wild0408.nanxinshiguang.data.campusmap.CampusMapRepository
import com.wild0408.nanxinshiguang.data.campusmap.CampusPoi
import com.wild0408.nanxinshiguang.data.campusmap.TileCoord
import com.wild0408.nanxinshiguang.ui.components.ArrowUpwardIcon
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.viewmodel.service.CampusMapViewModel
import com.wild0408.nanxinshiguang.ui.viewmodel.service.NextCourseMapTarget
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.viewmodel.koinViewModel
import java.io.File
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val MIN_PPP = 0.85f
private const val MAX_PPP = 20f
private const val INITIAL_PPP = 8.0f

private val MapCanvasBackdrop = Color(0xFFE9EFE7)
private val RouteGreen = Color(0xFF2E9E5B)
private val LocationBlue = Color(0xFF2563EB)
private val PinRed = Color(0xFFE5484D)

private enum class MapSheetMode {
    NONE,
    TOOLS,
    POI_DETAIL,
}

/**
 * 独立地图相机状态：仅在 Canvas 绘制阶段与手势回调中读取，
 * 拖拽/缩放期间不会触发外层 Compose 重组，保证 120fps 满帧流畅度。
 */
@Stable
private class CampusMapCameraState {
    var centerX by mutableFloatStateOf(CampusMapProjection.DEFAULT_CENTER_X)
    var centerY by mutableFloatStateOf(CampusMapProjection.DEFAULT_CENTER_Y)
    var ppp by mutableFloatStateOf(INITIAL_PPP)
    var viewportWidth by mutableIntStateOf(0)
    var viewportHeight by mutableIntStateOf(0)
    var headingDeg by mutableStateOf<Float?>(null)

    fun mapToScreen(mx: Float, my: Float): Offset {
        val sx = viewportWidth * 0.5f + (mx - centerX) / ppp
        val sy = viewportHeight * 0.5f - (my - centerY) / ppp
        return Offset(sx, sy)
    }
    fun screenToMap(sx: Float, sy: Float): CampusMapPoint {
        val mx = centerX + (sx - viewportWidth * 0.5f) * ppp
        val my = centerY - (sy - viewportHeight * 0.5f) * ppp
        return CampusMapPoint(mx, my)
    }

    fun targetZoom(): Int {
        var chosen = CampusMapProjection.MIN_ZOOM
        for (z in CampusMapProjection.MIN_ZOOM..CampusMapProjection.MAX_ZOOM) {
            if (CampusMapProjection.resolutionForZoom(z) <= ppp * 1.15f) {
                chosen = z
                break
            }
            chosen = z
        }
        return chosen
    }

    fun computeVisibleTiles(z: Int): List<TileCoord> {
        if (viewportWidth <= 0 || viewportHeight <= 0) return emptyList()
        val halfW = viewportWidth * 0.5f * ppp
        val halfH = viewportHeight * 0.5f * ppp
        val minX = (centerX - halfW).coerceIn(0f, CampusMapProjection.MAP_SIZE - 1f)
        val maxX = (centerX + halfW).coerceIn(0f, CampusMapProjection.MAP_SIZE - 1f)
        val minY = (centerY - halfH).coerceIn(0f, CampusMapProjection.MAP_SIZE - 1f)
        val maxY = (centerY + halfH).coerceIn(0f, CampusMapProjection.MAP_SIZE - 1f)
        
        val span = CampusMapProjection.tileSpanForZoom(z)
        val maxIdx = CampusMapProjection.tileCountForZoom(z) - 1
        val startTx = floor(minX / span).toInt().coerceIn(0, maxIdx)
        val endTx = floor(maxX / span).toInt().coerceIn(0, maxIdx)
        val startTy = floor((CampusMapProjection.MAP_SIZE - maxY) / span).toInt().coerceIn(0, maxIdx)
        val endTy = floor((CampusMapProjection.MAP_SIZE - minY) / span).toInt().coerceIn(0, maxIdx)
        
        val centerTx = (centerX / span)
        val centerTy = ((CampusMapProjection.MAP_SIZE - centerY) / span)
        
        val tiles = ArrayList<TileCoord>((endTx - startTx + 1) * (endTy - startTy + 1))
        for (tx in startTx..endTx) {
            for (ty in startTy..endTy) {
                tiles.add(TileCoord(z, tx, ty))
            }
        }
        // 按距视口中心由近到远排序，优先清晰化用户注视区域
        tiles.sortBy { coord ->
            val dx = (coord.x + 0.5f) - centerTx
            val dy = (coord.y + 0.5f) - centerTy
            dx * dx + dy * dy
        }
        return tiles
    }
}

private data class CameraTileKey(
    val z: Int,
    val startTx: Int,
    val endTx: Int,
    val startTy: Int,
    val endTy: Int,
)

/**
 * 纯 Compose 原生多级瓦片校园地图（校本部）：
 * 直连 map.nuist.edu.cn 官方 z=1..5 瓦片金字塔、415 处官方 POI 与步行路径规划。
 */
@Composable
fun CampusMapScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CampusMapViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tileRevision by viewModel.tileRevision.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    
    val camera = remember { CampusMapCameraState() }
    val primaryColor = NexioTheme.colorScheme.primary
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
    
    val tapRadiusPx = with(density) { 26.dp.toPx() }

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
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MapCanvasBackdrop),
    ) {
        // 1. 底层全屏纯 Compose 瓦片地图画布（零重组 120fps 绘制 + 多级父瓦片精确裁剪占位）
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (NexioMaterial.isNone()) Modifier
                    else Modifier.layerBackdrop(
                        backdrop = mapGlassBackdrop,
                        mustRecord = mapRecordPredicate,
                    ),
                )
                .onSizeChanged { size ->
                    camera.viewportWidth = size.width
                    camera.viewportHeight = size.height
                }
                .pointerInput(camera) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        if (latestUiState.isFollowingLocation && (pan != Offset.Zero || zoom != 1f)) {
                            viewModel.setFollowingLocation(false)
                        }
                        val oldPpp = camera.ppp
                        val newPpp = (oldPpp / zoom).coerceIn(MIN_PPP, MAX_PPP)
                        val anchorMapX = camera.centerX + (centroid.x - camera.viewportWidth * 0.5f) * oldPpp
                        val anchorMapY = camera.centerY - (centroid.y - camera.viewportHeight * 0.5f) * oldPpp
                        
                        val nextCenterX = anchorMapX - (centroid.x + pan.x - camera.viewportWidth * 0.5f) * newPpp
                        val nextCenterY = anchorMapY + (centroid.y + pan.y - camera.viewportHeight * 0.5f) * newPpp
                        
                        camera.ppp = newPpp
                        camera.centerX = nextCenterX.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
                        camera.centerY = nextCenterY.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
                    }
                }
                .pointerInput(camera) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            val pt = camera.screenToMap(offset.x, offset.y)
                            flyTo(pt.x, pt.y, (camera.ppp * 0.52f).coerceAtLeast(MIN_PPP))
                        },
                        onLongPress = { offset ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val pt = camera.screenToMap(offset.x, offset.y)
                            viewModel.planWalkRouteToMapPoint(pt) { route ->
                                val mid = route.points[route.points.size / 2]
                                flyTo(mid.x, mid.y, camera.ppp.coerceAtLeast(4.5f).coerceAtMost(9.5f))
                            }
                        },
                        onTap = { offset ->
                            keyboardController?.hide()
                            val state = latestUiState
                            val visiblePois = if (state.showPoiMarkers) {
                                selectVisiblePois(
                                    filteredPois = state.filteredPois,
                                    selectedGroup = state.selectedGroup,
                                    selectedPoiId = state.selectedPoi?.id,
                                    camera = camera,
                                )
                            } else {
                                listOfNotNull(state.selectedPoi)
                            }
                            val hit = visiblePois.minByOrNull { poi ->
                                val pos = camera.mapToScreen(poi.x, poi.y)
                                hypot(pos.x - offset.x, pos.y - offset.y)
                            }?.takeIf { poi ->
                                val pos = camera.mapToScreen(poi.x, poi.y)
                                hypot(pos.x - offset.x, pos.y - offset.y) <= tapRadiusPx
                            }
                            if (hit != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                returnToToolsAfterPoiDetail = false
                                toolsSheetVisible = false
                                sheetExpanded = false
                                viewModel.setFollowingLocation(false)
                                viewModel.selectPoi(hit)
                                flyTo(hit.x, hit.y, camera.ppp.coerceAtMost(2.8f), centerInUpperHalf = true)
                            }
                        },
                    )
                },
        ) {
            // 读取 tileRevision，新瓦片落地后自动触发 Canvas 重绘
            @Suppress("UNUSED_VARIABLE")
            val rev = tileRevision
            
            val targetZ = camera.targetZoom()
            val tiles = camera.computeVisibleTiles(targetZ)
            val repo = viewModel.repository
            
            // 1a. 逐块绘制当前层瓦片；缺失时按 z-1 → z-2 → ... → z=1 精确裁剪父瓦片无缝占位
            tiles.forEach { coord ->
                drawTileWithParentFallback(
                    coord = coord,
                    camera = camera,
                    repository = repo,
                )
            }
            
            // 1b. 绘制官方步行导航路线（导航中自动灰化已走路段，高亮剩余路段）
            val state = latestUiState
            state.activeRoute?.let { route ->
                if (route.points.size >= 2) {
                    val splitIdx = if (state.isNavigating) {
                        state.routeProgressIndex.coerceIn(0, route.points.lastIndex)
                    } else {
                        0
                    }
                    
                    // 已走路段（柔和灰线）
                    if (splitIdx > 0) {
                        val walkedPath = Path()
                        for (idx in 0..splitIdx) {
                            val p = camera.mapToScreen(route.points[idx].x, route.points[idx].y)
                            if (idx == 0) walkedPath.moveTo(p.x, p.y) else walkedPath.lineTo(p.x, p.y)
                        }
                        drawPath(
                            path = walkedPath,
                            color = Color(0xFF94A3B8).copy(alpha = 0.72f),
                            style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }
                    
                    // 剩余路段（白边 + 鲜绿主线）
                    val remainPath = Path()
                    for (idx in splitIdx..route.points.lastIndex) {
                        val p = camera.mapToScreen(route.points[idx].x, route.points[idx].y)
                        if (idx == splitIdx) remainPath.moveTo(p.x, p.y) else remainPath.lineTo(p.x, p.y)
                    }
                    drawPath(
                        path = remainPath,
                        color = Color.White.copy(alpha = 0.92f),
                        style = Stroke(width = 16f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    drawPath(
                        path = remainPath,
                        color = RouteGreen,
                        style = Stroke(width = 10f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    val startScreen = camera.mapToScreen(route.points.first().x, route.points.first().y)
                    val endScreen = camera.mapToScreen(route.points.last().x, route.points.last().y)
                    drawCircle(Color.White, radius = 14f, center = startScreen)
                    drawCircle(RouteGreen, radius = 9f, center = startScreen)
                    drawCircle(Color.White, radius = 16f, center = endScreen)
                    drawCircle(PinRed, radius = 11f, center = endScreen)
                }
            }
            
            // 1c. 绘制当前视口 POI 标注圆点（受「显示地图地点圆点」开关控制）
            val visiblePois = if (state.showPoiMarkers) {
                selectVisiblePois(
                    filteredPois = state.filteredPois,
                    selectedGroup = state.selectedGroup,
                    selectedPoiId = state.selectedPoi?.id,
                    camera = camera,
                )
            } else {
                listOfNotNull(state.selectedPoi)
            }
            visiblePois.forEach { poi ->
                val pos = camera.mapToScreen(poi.x, poi.y)
                val isSelected = poi.id == state.selectedPoi?.id
                val pinColor = if (isSelected) PinRed else primaryColor
                val outerR = if (isSelected) 17f else 11f
                val innerR = if (isSelected) 11f else 7f
                drawCircle(Color.White, radius = outerR, center = pos)
                drawCircle(pinColor, radius = innerR, center = pos)
            }
            
            // 1d. 绘制水滴形前向箭头定位标 + 高德同款朝向光束
            state.myLocation?.let { me ->
                val pos = camera.mapToScreen(me.x, me.y)
                val screenAngle = camera.headingDeg?.let {
                    CampusMapProjection.compassAzimuthToScreenAngleDeg(it)
                }
                drawLocationTeardropMarker(
                    center = pos,
                    screenAngleDeg = screenAngle,
                )
            }
        }

        // 2. 顶部悬浮控制区：左侧返回 + 右侧单容器弹性形变搜索胶囊 + 分类胶囊 + 搜索结果浮层
        LaunchedEffect(searchExpanded) {
            if (searchExpanded) {
                runCatching { searchFocusRequester.requestFocus() }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                IconButton(
                    onClick = {
                        // 顶部返回按钮绕过了 BackHandler，需在这里显式收起搜索并清空查询，
                        // 否则 ViewModel 中残留的 searchQuery 会在重进地图页时恢复出结果浮层。
                        if (searchExpanded) {
                            keyboardController?.hide()
                            viewModel.clearSearch()
                            searchExpanded = false
                        }
                        onBack()
                    },
                    backdrop = mapGlassBackdrop,
                    icon = NexioIcons.ChevronBackward,
                    contentDescription = "返回",
                    backdropAlpha = 1f,
                    shadowAlpha = 1f,
                    performHapticFeedback = false,
                )
                
                BoxWithConstraints(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    val pillWidth by animateDpAsState(
                        targetValue = if (searchExpanded) maxWidth else 44.dp,
                        animationSpec = spring(
                            dampingRatio = 0.86f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "search_pill_width",
                    )
                    val inputAlpha by animateFloatAsState(
                        targetValue = if (searchExpanded) 1f else 0f,
                        animationSpec = tween(durationMillis = if (searchExpanded) 200 else 120),
                        label = "search_input_alpha",
                    )

                    // 官方 SearchBar 同款玻璃参数：胶囊形状 + 模糊 + 软玻璃着色
                    val searchPillShape = remember { ContinuousCapsule() }
                    val searchGlassBlur = NexioMaterial.glassBlurDp()
                    val searchGlassEffectsOn = NexioMaterial.glassEffectsEnabled()
                    val searchGlassStyle = NexioMaterial.chromeGlassStyle(
                        isDark = NexioTheme.isDark,
                        fill = ThemeFill,
                    )
                    val searchPillEffects: GlassEffectScope.() -> Unit = remember(
                        searchGlassBlur,
                        searchGlassEffectsOn,
                        searchGlassStyle,
                    ) {
                        {
                            if (searchGlassEffectsOn) {
                                blur(searchGlassBlur.dp.toPx())
                                runtimeShaderEffect(
                                    key = "CampusMapSearchPill",
                                    shaderString = SOFT_GLASS_LIVE_SHADER,
                                    uniformShaderName = "content",
                                ) {
                                    applySoftGlass(
                                        style = searchGlassStyle,
                                        width = size.width,
                                        height = size.height,
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .width(pillWidth)
                            .height(44.dp)
                            .clip(searchPillShape)
                            .then(
                                if (NexioMaterial.isNone()) {
                                    Modifier.background(NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f))
                                } else {
                                    Modifier
                                        .drawBackdrop(
                                            backdrop = mapGlassBackdrop,
                                            shadow = null,
                                            shape = { searchPillShape },
                                            effects = searchPillEffects,
                                            layerBlock = { alpha = 1f },
                                            onDrawSurface = {},
                                        )
                                        .background(NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.10f))
                                },
                            )
                            .border(
                                width = 0.5.dp,
                                color = NexioTheme.colorScheme.outline.copy(alpha = 0.16f),
                                shape = searchPillShape,
                            )
                            .then(
                                if (!searchExpanded) {
                                    Modifier.clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        searchExpanded = true
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = if (searchExpanded) 14.dp else 0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = if (searchExpanded) Arrangement.Start else Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.search_24px),
                            contentDescription = "搜索校园地点",
                            tint = if (searchExpanded) {
                                NexioTheme.colorScheme.onSurfaceVariantSummary
                            } else {
                                NexioTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        if (pillWidth > 96.dp) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .alpha(inputAlpha),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (uiState.searchQuery.isEmpty()) {
                                    NexioText(
                                        text = "搜索校园地点",
                                        fontSize = 14.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                    )
                                }
                                BasicTextField(
                                    value = uiState.searchQuery,
                                    onValueChange = viewModel::updateSearchQuery,
                                    singleLine = true,
                                    textStyle = NexioTheme.textStyles.body1.copy(
                                        fontSize = 14.sp,
                                        color = NexioTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(primaryColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .alpha(inputAlpha)
                                    .clickable {
                                        keyboardController?.hide()
                                        viewModel.clearSearch()
                                        searchExpanded = false
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = NexioIcons.Close,
                                    contentDescription = "收起搜索",
                                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
            
            // 若当前在「探索与工具」中激活了分类筛选，顶部仅浮一枚极轻提示胶囊（支持一键取消）
            AnimatedVisibility(
                visible = !searchExpanded && uiState.selectedGroup != CampusMapGroup.ALL,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(120)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(primaryColor.copy(alpha = 0.92f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectGroup(CampusMapGroup.ALL)
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        NexioText(
                            text = "筛选：${uiState.selectedGroup.label}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onPrimary,
                        )
                        Icon(
                            imageVector = NexioIcons.Close,
                            contentDescription = "取消筛选",
                            tint = NexioTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
            
            // 搜索联想结果卡片
            AnimatedVisibility(
                visible = uiState.searchQuery.isNotBlank(),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val results = uiState.searchResults
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                ) {
                    if (results.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = "未找到匹配的校本部地点",
                                fontSize = 13.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(results, key = { it.id }) { poi ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            keyboardController?.hide()
                                            viewModel.clearSearch()
                                            searchExpanded = false
                                            returnToToolsAfterPoiDetail = false
                                            toolsSheetVisible = false
                                            sheetExpanded = false
                                            viewModel.setFollowingLocation(false)
                                            viewModel.selectPoi(poi)
                                            flyTo(poi.x, poi.y, 2.4f, centerInUpperHalf = true)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        NexioText(
                                            text = poi.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = NexioTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val sub = listOfNotNull(
                                            poi.groupLabel,
                                            poi.address.takeIf { it.isNotBlank() },
                                        ).joinToString(" · ")
                                        NexioText(
                                            text = sub,
                                            fontSize = 12.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    NexioText(
                                        text = "定位",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primaryColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        
        // 3. 底部步行路线 / 实时导航状态卡片（有底部面板展开时自动避让隐藏）
        if (activeSheetMode == MapSheetMode.NONE) {
            uiState.activeRoute?.let { route ->
            Card(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 16.dp, bottom = 20.dp, end = 78.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (uiState.isNavigating) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(RouteGreen),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            NexioText(
                                text = if (uiState.isNavigating) {
                                    "导航中 → ${route.toPoi.title}"
                                } else {
                                    "${route.fromLabel} → ${route.toPoi.title}"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val remainMeters = uiState.effectiveRemainingMeters
                            val remainMin = uiState.effectiveRemainingMinutes
                            NexioText(
                                text = if (uiState.isNavigating) {
                                    "剩余约 $remainMeters 米 · 步行约 $remainMin 分钟"
                                } else {
                                    "校内步行约 ${route.estimatedMinutes} 分钟 · ${route.distanceMeters} 米"
                                },
                                fontSize = 12.sp,
                                color = RouteGreen,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (uiState.isNavigating) NexioTheme.colorScheme.secondaryContainer
                                    else primaryColor,
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    if (uiState.isNavigating) {
                                        viewModel.stopNavigation()
                                    } else {
                                        viewModel.startNavigation()
                                        triggerLocateMe()
                                    }
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = if (uiState.isNavigating) "暂停导航" else "开始实时导航",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (uiState.isNavigating) {
                                    NexioTheme.colorScheme.onSurface
                                } else {
                                    NexioTheme.colorScheme.onPrimary
                                },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(NexioTheme.colorScheme.secondaryContainer)
                                .clickable { viewModel.clearRoute() }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = "结束",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
        }
        
        // 4. 选中地点的名称气泡（直接跟随地图红点，拖图时实时同步）
        uiState.selectedPoi?.let { selPoi ->
            if (!sheetExpanded) {
                val pos = camera.mapToScreen(selPoi.x, selPoi.y)
                if (pos.x in -100f..(camera.viewportWidth + 100f) &&
                    pos.y in 80f..(camera.viewportHeight - 80f)
                ) {
                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (pos.x - 90.dp.toPx()).roundToInt(),
                                    y = (pos.y - 46.dp.toPx()).roundToInt(),
                                )
                            }
                            .width(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .shadow(6.dp, RoundedCornerShape(999.dp))
                                .clip(RoundedCornerShape(999.dp))
                                .background(NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f))
                                .border(
                                    width = 0.75.dp,
                                    color = PinRed.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(999.dp),
                                )
                                .padding(horizontal = 11.dp, vertical = 5.dp),
                        ) {
                            NexioText(
                                text = selPoi.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        
        // 5. 右下角悬浮工具列（半屏面板展开时自动上移避让，全屏时淡出隐藏）
        val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
        val halfSheetHeight = screenHeightDp * 0.48f
        val fullSheetHeight = screenHeightDp * 0.86f
        val toolBottomOffset by animateDpAsState(
            targetValue = when {
                activeSheetMode == MapSheetMode.NONE -> 20.dp
                !sheetExpanded -> halfSheetHeight - 44.dp
                else -> 20.dp
            },
            animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
            label = "tool_bottom_offset",
        )
        
        val moreToolsAlpha by animateFloatAsState(
            targetValue = if (activeSheetMode == MapSheetMode.NONE) 1f else 0f,
            animationSpec = tween(durationMillis = 180),
            label = "more_tools_alpha",
        )
        val moreToolsScale by animateFloatAsState(
            targetValue = if (activeSheetMode == MapSheetMode.NONE) 1f else 0.82f,
            animationSpec = tween(durationMillis = 180),
            label = "more_tools_scale",
        )

        AnimatedVisibility(
            visible = !sheetExpanded,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 14.dp, bottom = toolBottomOffset),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(120)),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MapToolPill(
                    icon = ImageVector.vectorResource(R.drawable.add_24px),
                    contentDescription = "放大地图",
                    backdrop = mapGlassBackdrop,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    flyTo(camera.centerX, camera.centerY, (camera.ppp * 0.55f).coerceAtLeast(MIN_PPP))
                }
                MapToolPill(
                    icon = ImageVector.vectorResource(R.drawable.remove_24px),
                    contentDescription = "缩小地图",
                    backdrop = mapGlassBackdrop,
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    flyTo(camera.centerX, camera.centerY, (camera.ppp * 1.8f).coerceAtMost(MAX_PPP))
                }
                val isFollowingActive = uiState.isFollowingLocation && uiState.myLocation != null
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        triggerLocateMe()
                    },
                    backdrop = mapGlassBackdrop,
                    icon = ImageVector.vectorResource(R.drawable.my_location_24px),
                    contentDescription = "回正到我的位置并跟随",
                    backdropAlpha = 1f,
                    shadowAlpha = 1f,
                    // 震动已在 onClick 中手动触发，关掉官方内置震动避免连震两下。
                    performHapticFeedback = false,
                    iconTint = if (isFollowingActive) LocationBlue else NexioTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        sheetExpanded = false
                        toolsSheetVisible = true
                    },
                    backdrop = mapGlassBackdrop,
                    icon = ImageVector.vectorResource(R.drawable.more_vert_24px),
                    contentDescription = "更多地图功能",
                    enabled = activeSheetMode == MapSheetMode.NONE,
                    backdropAlpha = 1f,
                    shadowAlpha = 1f,
                    performHapticFeedback = false,
                    modifier = Modifier.graphicsLayer {
                        alpha = moreToolsAlpha
                        scaleX = moreToolsScale
                        scaleY = moreToolsScale
                    },
                )
            }
        }
        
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

@Composable
private fun MapNonModalSheetContainer(
    mode: MapSheetMode,
    expanded: Boolean,
    halfHeight: Dp,
    fullHeight: Dp,
    showBackToTools: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onHeaderCloseOrBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (MapSheetMode) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    var dragDeltaPx by remember(mode, expanded) { mutableFloatStateOf(0f) }
    
    val baseHeight = if (expanded) fullHeight else halfHeight
    val liveTargetHeight = (baseHeight - with(density) { dragDeltaPx.toDp() })
        .coerceIn(180.dp, fullHeight + 24.dp)
    
    val animatedHeight by animateDpAsState(
        targetValue = if (dragDeltaPx != 0f) liveTargetHeight else baseHeight,
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "map_sheet_height",
    )
    
    val sheetShape = remember {
        ContinuousRoundedRectangle(
            topStart = 36.dp,
            topEnd = 36.dp,
            bottomStart = 0.dp,
            bottomEnd = 0.dp,
        )
    }

    // 与官方 BlurBottomSheet 一致的底色口径：
    // 莫奈取色用 surfaceContainer；非莫奈暗色 #1E1E1E / 亮色 #F2F2F2。
    val isDarkSheet = NexioTheme.isDark
    val sheetBgColor = if (NexioTheme.isDynamicColor) {
        NexioTheme.colorScheme.surfaceContainer
    } else if (isDarkSheet) {
        Color(0xFF1E1E1E)
    } else {
        Color(0xFFF2F2F2)
    }
    // 官方 rim highlight 参数：暗色 top 0.28 / bottom 0.09；亮色 top 1.0 / bottom 0.55；
    // 光向 (0,-1)，即顶部受光、底部仅在下缘收一条细高光。
    val rimTopAlpha = if (isDarkSheet) 0.28f else 1f
    val rimBottomAlpha = if (isDarkSheet) 0.09f else 0.55f
    val rimEdge = 2.2.dp

    // 内容采样层：录制时先铺弹窗底色，保证内部玻璃组件的底边与外壳颜色连续（官方同款做法）。
    val sheetContentBackdrop = rememberLayerBackdrop(
        onDraw = remember(sheetBgColor) {
            {
                drawRect(sheetBgColor)
                drawContent()
            }
        },
    )
    // 进入动画早期挂载采样层（官方 80ms 延迟），避免首帧未录制就采样导致空白/崩溃。
    val sheetVisible = mode != MapSheetMode.NONE
    var sheetBackdropMounted by remember { mutableStateOf(false) }
    LaunchedEffect(sheetVisible, isDarkSheet) {
        if (sheetVisible && !NexioMaterial.isNone()) {
            delay(80)
            sheetBackdropMounted = true
        } else {
            sheetBackdropMounted = false
        }
    }
    // 未挂载时的纯色占位层：让标题栏玻璃按钮有合法的采样源。
    val placeholderOnDraw: DrawScope.() -> Unit = remember(sheetBgColor) {
        {
            drawRect(
                color = sheetBgColor,
                topLeft = Offset(-size.width, -size.height),
                size = Size(size.width * 3f, size.height * 3f),
            )
        }
    }
    val sheetPlaceholderBackdrop = rememberCanvasBackdrop(placeholderOnDraw)
    val headerBackdrop = if (sheetBackdropMounted) sheetContentBackdrop else sheetPlaceholderBackdrop

    AnimatedVisibility(
        visible = mode != MapSheetMode.NONE,
        modifier = modifier,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        ) + fadeIn(tween(160)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(200),
        ) + fadeOut(tween(140)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedHeight)
                .shadow(elevation = 16.dp, shape = sheetShape)
                .clip(sheetShape)
                .background(sheetBgColor)
                .then(
                    Modifier.drawWithContent {
                        drawContent()
                        // 顶部受光带：自上而下淡出的白色高光
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = rimTopAlpha),
                                    Color.White.copy(alpha = rimTopAlpha * 0.55f),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = 36.dp.toPx(),
                            ),
                        )
                        // 底缘细高光
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = rimBottomAlpha),
                                ),
                                startY = size.height - rimEdge.toPx() * 3f,
                                endY = size.height,
                            ),
                        )
                        // 左右与下沿的 2.2dp 描边
                        drawRect(
                            color = Color.White.copy(
                                alpha = if (isDarkSheet) 0.06f else 0.35f,
                            ),
                            style = Stroke(width = rimEdge.toPx()),
                        )
                    },
                ),
        ) {
            // 采样录制层：只包内容。标题栏与渐隐层必须是它的兄弟节点，
            // 否则标题栏按钮会采样到自身所在图层，形成渲染节点自环（RenderThread SIGSEGV）。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (NexioMaterial.isNone() || !sheetBackdropMounted) Modifier
                        else Modifier.layerBackdrop(sheetContentBackdrop),
                    ),
            ) {
                AnimatedContent(
                    targetState = mode,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "map_sheet_content",
                ) { targetMode ->
                    content(targetMode)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .align(Alignment.TopCenter)
                    .zIndex(1f)
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to sheetBgColor,
                                0.2f to sheetBgColor.copy(alpha = 0.95f),
                                0.5f to sheetBgColor.copy(alpha = 0.8f),
                                0.8f to sheetBgColor.copy(alpha = 0.45f),
                                1.0f to sheetBgColor.copy(alpha = 0f),
                            ),
                        ),
                    ),
            )
            // 顶部拖拽手柄 + 标题栏（支持上下拖动手势在半屏/全屏/收起间切换）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .pointerInput(mode, expanded) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                val threshold = 90f
                                when {
                                    dragDeltaPx < -threshold && !expanded -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onExpandedChange(true)
                                    }
                                    dragDeltaPx > threshold && expanded -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onExpandedChange(false)
                                    }
                                    dragDeltaPx > threshold * 1.15f && !expanded -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onHeaderCloseOrBack()
                                    }
                                }
                                dragDeltaPx = 0f
                            },
                            onDragCancel = { dragDeltaPx = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                dragDeltaPx += dragAmount
                            },
                        )
                    }
                    .padding(top = 10.dp, bottom = 8.dp, start = 16.dp, end = 16.dp)
                    .zIndex(2f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(NexioTheme.colorScheme.outline.copy(alpha = 0.32f)),
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onHeaderCloseOrBack()
                        },
                        backdrop = headerBackdrop,
                        icon = if (showBackToTools) NexioIcons.ChevronBackward else NexioIcons.Close,
                        contentDescription = if (showBackToTools) "返回探索与工具" else "关闭",
                        backdropAlpha = 1f,
                        shadowAlpha = 1f,
                        performHapticFeedback = false,
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = when (mode) {
                                MapSheetMode.TOOLS -> "探索与工具"
                                MapSheetMode.POI_DETAIL -> "地点详情"
                                MapSheetMode.NONE -> ""
                            },
                            style = NexioTheme.textStyles.title4,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                    // 右侧快速展开/半屏切换按钮（同款玻璃材质）
                    // 官方 IconButton 不支持图标旋转，故把内置图标尺寸置 0，
                    // 再叠一枚随展开态平滑旋转 180° 的箭头；玻璃底与按压高光仍走官方实现。
                    val expandIconRotation by animateFloatAsState(
                        targetValue = if (expanded) 180f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.72f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        label = "map_sheet_expand_icon_rotation",
                    )
                    Box(contentAlignment = Alignment.Center) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onExpandedChange(!expanded)
                            },
                            backdrop = headerBackdrop,
                            icon = ArrowUpwardIcon,
                            iconSize = 0.dp,
                            contentDescription = if (expanded) "收至半屏" else "展开全屏",
                            backdropAlpha = 1f,
                            shadowAlpha = 1f,
                            performHapticFeedback = false,
                        )
                        Icon(
                            imageVector = ArrowUpwardIcon,
                            contentDescription = null,
                            modifier = Modifier
                                .size(IconButtonDefaults.IconSize)
                                .graphicsLayer { rotationZ = expandIconRotation },
                            tint = if (NexioTheme.isDark) {
                                Color.White.copy(alpha = 0.85f)
                            } else {
                                Color.Black.copy(alpha = 0.85f)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CampusMapToolsContent(
    selectedGroup: CampusMapGroup,
    categoryResults: List<Pair<CampusPoi, Int?>>,
    categoryResultsListState: LazyListState,
    nextCourseTarget: NextCourseMapTarget?,
    myLocation: CampusMapPoint?,
    showPoiMarkers: Boolean,
    hasActiveRoute: Boolean,
    onSelectGroup: (CampusMapGroup) -> Unit,
    onFocusPoi: (CampusPoi) -> Unit,
    onRouteToPoi: (CampusPoi) -> Unit,
    onTogglePoiMarkers: (Boolean) -> Unit,
    onResetOverview: () -> Unit,
    onOpenBusMap: () -> Unit,
    onOpenFreeClassroom: () -> Unit,
    onClearRoute: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val haptic = LocalHapticFeedback.current
    val primary = NexioTheme.colorScheme.primary
    val scrollState = rememberScrollState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical()
            .verticalScroll(scrollState)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 84.dp,
                bottom = navBarBottom + 48.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
            
            // 1. 今日下节课一键导航卡片（当天有待上课程且匹配到教学楼时自动出现）
            nextCourseTarget?.let { target ->
                val distText = myLocation?.let { me ->
                    val meters = CampusMapProjection.estimateDistanceMeters(
                        me,
                        CampusMapPoint(target.matchedPoi.x, target.matchedPoi.y),
                    )
                    " · 约 $meters 米"
                }.orEmpty()
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onFocusPoi(target.matchedPoi) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            NexioText(
                                text = "下节课 · ${target.courseName}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            NexioText(
                                text = "${target.startTime} · ${target.rawPosition}$distText",
                                fontSize = 12.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(primary)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onRouteToPoi(target.matchedPoi)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            NexioText(
                                text = "去这里",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
            
            // 2. 快捷工具一行按钮
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetSecondaryButton(
                    label = "全貌复位",
                    modifier = Modifier.weight(1f),
                    onClick = onResetOverview,
                )
                SheetSecondaryButton(
                    label = "实时校车",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenBusMap,
                )
                SheetSecondaryButton(
                    label = "空教室",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenFreeClassroom,
                )
                if (hasActiveRoute) {
                    SheetSecondaryButton(
                        label = "清路线",
                        modifier = Modifier.weight(1f),
                        onClick = onClearRoute,
                    )
                }
            }
            
            // 3. 地点分类筛选 + 弹窗内直接展示筛选结果卡片（按距离由近到远排序）
            SmallTitle(text = "地点分类筛选")
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(CampusMapGroup.entries, key = { it.id }) { group ->
                    val selected = selectedGroup == group
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (selected) primary
                                else NexioTheme.colorScheme.secondaryContainer,
                            )
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectGroup(group)
                            }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                    ) {
                        NexioText(
                            text = group.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) {
                                NexioTheme.colorScheme.onPrimary
                            } else {
                                NexioTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
            
            if (selectedGroup == CampusMapGroup.ALL) {
                NexioText(
                    text = "选择上方分类，即可在此按距离由近到远查看校内地点卡片",
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(2f),
                ) {
                    LazyColumn(
                        state = categoryResultsListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        userScrollEnabled = true,
                    ) {
                        items(
                            items = categoryResults,
                            key = { it.first.id },
                        ) { result ->
                            val poi = result.first
                            val distMeters = result.second
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // 独立的地点详情点击区，列表末尾也保持完整的实际命中边界。
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            onFocusPoi(poi)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    NexioText(
                                        text = poi.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = NexioTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val meta = listOfNotNull(
                                        distMeters?.let { "距你约 $it 米" },
                                        poi.address.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ").ifBlank { poi.groupLabel }
                                    NexioText(
                                        text = meta,
                                        fontSize = 12.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(primary.copy(alpha = 0.12f))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            onRouteToPoi(poi)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                ) {
                                    NexioText(
                                        text = "去这里",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = primary,
                                    )
                                }
                            }
                            if (poi.id != categoryResults.lastOrNull()?.first?.id) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .height(0.5.dp)
                                        .background(NexioTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                )
                            }
                        }
                    }
                }
            }
            
            // 4. 地图显示设置
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        NexioText(
                            text = "显示地图地点圆点",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = "关闭后可纯净浏览 2.5D 校园地图，长按任意点仍可导航",
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = showPoiMarkers,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onTogglePoiMarkers(it)
                        },
                    )
                }
            }
        }
}

/**
 * 绘制高德同款水滴形前向箭头定位标：
 * - 外层淡蓝朝向光束扇形；
 * - 放大版水滴外白边 + 亮蓝主体（尖端指向正前方）+ 内置白色前向箭头。
 */
private fun DrawScope.drawLocationTeardropMarker(
    center: Offset,
    screenAngleDeg: Float?,
) {
    if (screenAngleDeg != null) {
        val coneRadius = 128f
        val sweep = 60f
        drawArc(
            brush = Brush.radialGradient(
                colors = listOf(
                    LocationBlue.copy(alpha = 0.42f),
                    LocationBlue.copy(alpha = 0.14f),
                    Color.Transparent,
                ),
                center = center,
                radius = coneRadius,
            ),
            startAngle = screenAngleDeg - sweep * 0.5f,
            sweepAngle = sweep,
            useCenter = true,
            topLeft = Offset(center.x - coneRadius, center.y - coneRadius),
            size = Size(coneRadius * 2f, coneRadius * 2f),
        )
    }

    // 柔光外圈
    drawCircle(LocationBlue.copy(alpha = 0.18f), radius = 34f, center = center)
    
    // 旋转使水滴尖端朝向 screenAngleDeg（默认向上绘制即 -90°，故旋转 screenAngleDeg + 90f）
    val rotDeg = (screenAngleDeg ?: -90f) + 90f
    rotate(degrees = rotDeg, pivot = center) {
        val outerR = 22f
        val outerTip = 37f
        val outerDrop = Path().apply {
            moveTo(center.x, center.y - outerTip)
            cubicTo(
                center.x + outerR * 0.65f, center.y - outerR * 0.95f,
                center.x + outerR, center.y - outerR * 0.3f,
                center.x + outerR, center.y,
            )
            cubicTo(
                center.x + outerR, center.y + outerR,
                center.x - outerR, center.y + outerR,
                center.x - outerR, center.y,
            )
            cubicTo(
                center.x - outerR, center.y - outerR * 0.3f,
                center.x - outerR * 0.65f, center.y - outerR * 0.95f,
                center.x, center.y - outerTip,
            )
            close()
        }
        drawPath(path = outerDrop, color = Color.White)
        
        val innerR = 17f
        val innerTip = 30f
        val innerDrop = Path().apply {
            moveTo(center.x, center.y - innerTip)
            cubicTo(
                center.x + innerR * 0.65f, center.y - innerR * 0.92f,
                center.x + innerR, center.y - innerR * 0.28f,
                center.x + innerR, center.y,
            )
            cubicTo(
                center.x + innerR, center.y + innerR,
                center.x - innerR, center.y + innerR,
                center.x - innerR, center.y,
            )
            cubicTo(
                center.x - innerR, center.y - innerR * 0.28f,
                center.x - innerR * 0.65f, center.y - innerR * 0.92f,
                center.x, center.y - innerTip,
            )
            close()
        }
        drawPath(path = innerDrop, color = LocationBlue)
        
        // 中心白色方向箭头
        val arrow = Path().apply {
            moveTo(center.x, center.y - 11f)
            lineTo(center.x + 8f, center.y + 7f)
            lineTo(center.x, center.y + 3f)
            lineTo(center.x - 8f, center.y + 7f)
            close()
        }
        drawPath(path = arrow, color = Color.White)
    }
}

/**
 * 绘制目标瓦片；若当前清晰度瓦片尚未落地，则沿 z-1 -> z-2 -> ... -> 1 逐级查找已缓存的父瓦片，
 * 并精确裁剪对应的子区域绘制到目标矩形，确保缩放全程零闪烁、零黑块。
 */
private fun DrawScope.drawTileWithParentFallback(
    coord: TileCoord,
    camera: CampusMapCameraState,
    repository: CampusMapRepository,
) {
    val bounds = CampusMapProjection.tileBoundsPixel(coord)
    val tl = camera.mapToScreen(bounds.left, bounds.top)
    val br = camera.mapToScreen(bounds.right, bounds.bottom)
    val dstOffset = IntOffset(floor(tl.x).toInt(), floor(tl.y).toInt())
    val dstSize = IntSize(
        (ceil(br.x) - floor(tl.x)).toInt().coerceAtLeast(1),
        (ceil(br.y) - floor(tl.y)).toInt().coerceAtLeast(1),
    )

    val exact = repository.peekTileImage(coord)
    if (exact != null) {
        drawImage(
            image = exact,
            dstOffset = dstOffset,
            dstSize = dstSize,
        )
        return
    }

    // 逐级向上找最清晰的已缓存父瓦片裁剪占位
    var shift = 1
    var pz = coord.z - 1
    while (pz >= CampusMapProjection.MIN_ZOOM) {
        val factor = 1 shl shift
        val ptx = coord.x shr shift
        val pty = coord.y shr shift
        val parentImg = repository.peekTileImage(TileCoord(pz, ptx, pty))
        if (parentImg != null) {
            val subW = (parentImg.width / factor).coerceAtLeast(1)
            val subH = (parentImg.height / factor).coerceAtLeast(1)
            val localX = coord.x - (ptx shl shift)
            val localY = coord.y - (pty shl shift)
            val srcX = (localX * subW).coerceIn(0, parentImg.width - 1)
            val srcY = (localY * subH).coerceIn(0, parentImg.height - 1)
            val clampedW = subW.coerceAtMost(parentImg.width - srcX)
            val clampedH = subH.coerceAtMost(parentImg.height - srcY)
            drawImage(
                image = parentImg,
                srcOffset = IntOffset(srcX, srcY),
                srcSize = IntSize(clampedW, clampedH),
                dstOffset = dstOffset,
                dstSize = dstSize,
            )
            return
        }
        shift++
        pz--
    }
}

private fun selectVisiblePois(
    filteredPois: List<CampusPoi>,
    selectedGroup: CampusMapGroup,
    selectedPoiId: Long?,
    camera: CampusMapCameraState,
): List<CampusPoi> {
    if (camera.viewportWidth <= 0 || camera.viewportHeight <= 0) return emptyList()
    val halfW = camera.viewportWidth * 0.55f * camera.ppp
    val halfH = camera.viewportHeight * 0.55f * camera.ppp
    val inViewport = filteredPois.filter { poi ->
        poi.x in (camera.centerX - halfW)..(camera.centerX + halfW) &&
            poi.y in (camera.centerY - halfH)..(camera.centerY + halfH)
    }
    val maxPins = when {
        selectedGroup != CampusMapGroup.ALL -> 60
        camera.ppp <= 2.5f -> 45
        camera.ppp <= 5.5f -> 24
        else -> 12
    }
    val prioritized = if (selectedGroup == CampusMapGroup.ALL) {
        inViewport.sortedByDescending { poi ->
            when {
                poi.id == selectedPoiId -> 100
                poi.category in setOf("002002", "002004", "002001") -> 50
                poi.category == "010007" -> 40
                poi.thumbImg.isNotEmpty() -> 30
                else -> 10
            }
        }
    } else {
        inViewport
    }
    return prioritized.take(maxPins)
}

@Composable
private fun MapToolPill(
    icon: ImageVector,
    contentDescription: String,
    backdrop: com.haooz.softglass.backdrop.GlassBackdrop,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        backdrop = backdrop,
        icon = icon,
        contentDescription = contentDescription,
        backdropAlpha = 1f,
        shadowAlpha = 1f,
        // onClick 内已手动触发震动，关掉官方内置震动避免连震两下。
        performHapticFeedback = false,
    )
}

@Composable
private fun CampusPoiDetailContent(
    poi: CampusPoi,
    photoFile: File?,
    isRouting: Boolean,
    onPlanRoute: (CampusPoi) -> Unit,
    onSetAsStart: (CampusPoi) -> Unit,
    onOpenExternalNav: (CampusPoi) -> Unit,
    onOpenFreeClassroom: () -> Unit,
    onOpenPano: (String) -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val primary = NexioTheme.colorScheme.primary
    val currentPoi = poi
    val scrollState = rememberScrollState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical()
            .verticalScroll(scrollState)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = 84.dp,
                bottom = navBarBottom + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {

            if (photoFile != null) {
                AsyncImage(
                    model = photoFile,
                    contentDescription = currentPoi.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(ContinuousRoundedRectangle(16.dp))
                        .background(NexioTheme.colorScheme.secondaryContainer),
                )
            }
            
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NexioText(
                            text = currentPoi.title,
                            style = NexioTheme.textStyles.title3,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .clip(ContinuousRoundedRectangle(6.dp))
                                .background(primary.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            NexioText(
                                text = currentPoi.groupLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = primary,
                            )
                        }
                    }
                    if (currentPoi.address.isNotBlank()) {
                        NexioText(
                            text = "位置：${currentPoi.address}",
                            fontSize = 13.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (currentPoi.brief.isNotBlank()) {
                        NexioText(
                            text = currentPoi.brief,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            
            NexioTextButton(
                text = if (isRouting) "正在规划校内步行路线..." else "到这里去（校内步行路线）",
                onClick = { onPlanRoute(currentPoi) },
                enabled = !isRouting,
                modifier = Modifier.fillMaxWidth(),
            )
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SheetSecondaryButton(
                    label = "设为起点",
                    modifier = Modifier.weight(1f),
                    onClick = { onSetAsStart(currentPoi) },
                )
                SheetSecondaryButton(
                    label = "外部地图导航",
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenExternalNav(currentPoi) },
                )
            }
            
            if (currentPoi.isTeachingBuilding || currentPoi.panoUrl != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (currentPoi.isTeachingBuilding) {
                        SheetSecondaryButton(
                            label = "查空教室",
                            modifier = Modifier.weight(1f),
                            onClick = onOpenFreeClassroom,
                        )
                    }
                    currentPoi.panoUrl?.let { pano ->
                        SheetSecondaryButton(
                            label = "360° 全景",
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenPano(pano) },
                        )
                    }
                }
            }
        }
}

@Composable
private fun SheetSecondaryButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(NexioTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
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
                    Log.d(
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

private fun openExternalMapSearch(context: Context, title: String) {
    val uri = Uri.parse("geo:32.2063,118.7176?q=${Uri.encode("南京信息工程大学 $title")}")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }.onFailure {
        Toast.makeText(context, "未找到可用的地图导航应用", Toast.LENGTH_SHORT).show()
    }
}
