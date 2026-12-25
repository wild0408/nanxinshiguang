package com.wild0408.nanxinshiguang.feature.campusmap.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusWalkRoute
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

const val MIN_PPP = 0.85f
const val MAX_PPP = 20f
const val INITIAL_PPP = 8.0f

internal val MapCanvasBackdrop = Color(0xFFE9EFE7)
internal val RouteGreen = Color(0xFF2E9E5B)
internal val LocationBlue = Color(0xFF2563EB)
internal val PinRed = Color(0xFFE5484D)

/**
 * 独立地图相机状态：仅在 Canvas 绘制阶段与手势回调中读取，
 * 拖拽/缩放期间不会触发外层 Compose 重组，保证 120fps 满帧流畅度。
 */
@Stable
class CampusMapCameraState {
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
        tiles.sortBy { coord ->
            val dx = (coord.x + 0.5f) - centerTx
            val dy = (coord.y + 0.5f) - centerTy
            dx * dx + dy * dy
        }
        return tiles
    }
}

internal data class CameraTileKey(
    val z: Int,
    val startTx: Int,
    val endTx: Int,
    val startTy: Int,
    val endTy: Int,
)

@Composable
internal fun CampusMapTileCanvas(
    uiState: CampusMapUiState,
    tileRevision: Int,
    camera: CampusMapCameraState,
    peekTileImage: (TileCoord) -> ImageBitmap?,
    mapGlassBackdrop: LayerBackdrop,
    mapRecordPredicate: () -> Boolean,
    onSetFollowingLocation: (Boolean) -> Unit,
    onPlanWalkRouteToMapPoint: (CampusMapPoint, (CampusWalkRoute) -> Unit) -> Unit,
    onFlyTo: (Float, Float, Float, Boolean) -> Unit,
    onSelectPoi: (CampusPoi) -> Unit,
) {
    val primaryColor = NexioTheme.colorScheme.primary
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val tapRadiusPx = with(density) { 26.dp.toPx() }
    val latestUiState by rememberUpdatedState(uiState)
    val latestOnFlyTo by rememberUpdatedState(onFlyTo)
    val latestOnSelectPoi by rememberUpdatedState(onSelectPoi)
    val latestOnSetFollowing by rememberUpdatedState(onSetFollowingLocation)
    val latestOnPlanRoute by rememberUpdatedState(onPlanWalkRouteToMapPoint)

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
                        latestOnSetFollowing(false)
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
                        latestOnFlyTo(pt.x, pt.y, (camera.ppp * 0.52f).coerceAtLeast(MIN_PPP), false)
                    },
                    onLongPress = { offset ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val pt = camera.screenToMap(offset.x, offset.y)
                        latestOnPlanRoute(pt) { route ->
                            val mid = route.points[route.points.size / 2]
                            latestOnFlyTo(mid.x, mid.y, camera.ppp.coerceAtLeast(4.5f).coerceAtMost(9.5f), false)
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
                            latestOnSelectPoi(hit)
                        }
                    },
                )
            },
    ) {
        @Suppress("UNUSED_VARIABLE")
        val rev = tileRevision

        val targetZ = camera.targetZoom()
        val tiles = camera.computeVisibleTiles(targetZ)

        tiles.forEach { coord ->
            drawTileWithParentFallback(
                coord = coord,
                camera = camera,
                peekTileImage = peekTileImage,
            )
        }

        val state = latestUiState
        state.activeRoute?.let { route ->
            if (route.points.size >= 2) {
                val splitIdx = if (state.isNavigating) {
                    state.routeProgressIndex.coerceIn(0, route.points.lastIndex)
                } else {
                    0
                }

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

        if (state.showExpressLayer && state.expressOverlayPins.isNotEmpty()) {
            state.expressOverlayPins.forEach { pin ->
                val pos = camera.mapToScreen(pin.x, pin.y)
                drawCircle(Color(0xFFCF7A1E).copy(alpha = 0.22f), radius = 20f, center = pos)
                drawCircle(Color.White, radius = 13f, center = pos)
                drawCircle(Color(0xFFCF7A1E), radius = 9.5f, center = pos)
            }
        }
        if (state.showSevenMaLayer && state.sevenMaOverlayPins.isNotEmpty()) {
            state.sevenMaOverlayPins.forEach { car ->
                val pos = camera.mapToScreen(car.x, car.y)
                val carColor = if (car.isEbike) Color(0xFF2B8AE2) else Color(0xFF2E9E5B)
                drawCircle(Color.White, radius = 9.5f, center = pos)
                drawCircle(carColor, radius = 6.8f, center = pos)
            }
        }
        if (state.showBusLayer && state.busOverlayPins.isNotEmpty()) {
            state.busOverlayPins.forEach { bus ->
                val pos = camera.mapToScreen(bus.x, bus.y)
                val busColor = if (bus.online) Color(0xFF7B5CE6) else Color(0xFF94A3B8)
                val screenAngleDeg = CampusMapProjection.compassAzimuthToScreenAngleDeg(bus.heading.toFloat())
                val rad = screenAngleDeg * PI / 180.0
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val perpX = -sinA
                val perpY = cosA
                if (bus.online) {
                    drawCircle(busColor.copy(alpha = 0.24f), radius = 22f, center = pos)
                }
                val tip = Offset(pos.x + cosA * 22f, pos.y + sinA * 22f)
                val left = Offset(pos.x + cosA * 10f + perpX * 8f, pos.y + sinA * 10f + perpY * 8f)
                val right = Offset(pos.x + cosA * 10f - perpX * 8f, pos.y + sinA * 10f - perpY * 8f)
                val arrow = Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(left.x, left.y)
                    lineTo(right.x, right.y)
                    close()
                }
                drawPath(arrow, color = busColor)
                drawCircle(Color.White, radius = 13f, center = pos)
                drawCircle(busColor, radius = 9.5f, center = pos)
            }
        }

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
}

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

    drawCircle(LocationBlue.copy(alpha = 0.18f), radius = 34f, center = center)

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

private fun DrawScope.drawTileWithParentFallback(
    coord: TileCoord,
    camera: CampusMapCameraState,
    peekTileImage: (TileCoord) -> ImageBitmap?,
) {
    val bounds = CampusMapProjection.tileBoundsPixel(coord)
    val tl = camera.mapToScreen(bounds.left, bounds.top)
    val br = camera.mapToScreen(bounds.right, bounds.bottom)
    val dstOffset = IntOffset(floor(tl.x).toInt(), floor(tl.y).toInt())
    val dstSize = IntSize(
        (ceil(br.x) - floor(tl.x)).toInt().coerceAtLeast(1),
        (ceil(br.y) - floor(tl.y)).toInt().coerceAtLeast(1),
    )

    val exact = peekTileImage(coord)
    if (exact != null) {
        drawImage(
            image = exact,
            dstOffset = dstOffset,
            dstSize = dstSize,
        )
        return
    }

    var shift = 1
    var pz = coord.z - 1
    while (pz >= CampusMapProjection.MIN_ZOOM) {
        val factor = 1 shl shift
        val ptx = coord.x shr shift
        val pty = coord.y shr shift
        val parentImg = peekTileImage(TileCoord(pz, ptx, pty))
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
