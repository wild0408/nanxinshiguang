package com.wild0408.nanxinshiguang.feature.sevenma.ui

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaMapProjection
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot

private val NearbyMapBackdropLight = Color(0xFFE9EFE7)
private val NearbyMapBackdropDark = Color(0xFF1A2029)
private val NearbyUserBlue = Color(0xFF2563EB)

private const val NEARBY_MIN_PPP = 1.0f
private const val NEARBY_MAX_PPP = 14.0f
private const val NEARBY_DEFAULT_PPP = 3.6f
private const val NEARBY_FOCUS_PPP = 2.2f

@Stable
internal class SevenMaNearbyMapCamera(
    initialX: Float = CampusMapProjection.DEFAULT_CENTER_X,
    initialY: Float = CampusMapProjection.DEFAULT_CENTER_Y,
    initialPpp: Float = NEARBY_DEFAULT_PPP,
) {
    var centerX by mutableFloatStateOf(initialX)
    var centerY by mutableFloatStateOf(initialY)
    var ppp by mutableFloatStateOf(initialPpp)
    var viewportWidthPx by mutableIntStateOf(0)
    var viewportHeightPx by mutableIntStateOf(0)

    fun moveToPixel(x: Float, y: Float, targetPpp: Float = ppp) {
        centerX = x.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
        centerY = y.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
        ppp = targetPpp.coerceIn(NEARBY_MIN_PPP, NEARBY_MAX_PPP)
    }

    fun moveToGcj02(lng: Double, lat: Double, targetPpp: Float = ppp) {
        val pt = SevenMaMapProjection.gcj02ToCampusMap(lng, lat) ?: return
        moveToPixel(pt.x, pt.y, targetPpp)
    }

    fun focusCarGcj02(lng: Double, lat: Double) {
        moveToGcj02(lng, lat, ppp.coerceAtMost(NEARBY_FOCUS_PPP))
    }

    fun resetToGcj02(lng: Double, lat: Double) {
        moveToGcj02(lng, lat, NEARBY_DEFAULT_PPP)
    }

    fun zoomIn() {
        ppp = (ppp * 0.65f).coerceIn(NEARBY_MIN_PPP, NEARBY_MAX_PPP)
    }

    fun zoomOut() {
        ppp = (ppp / 0.65f).coerceIn(NEARBY_MIN_PPP, NEARBY_MAX_PPP)
    }

    fun mapToScreen(mx: Float, my: Float): Offset {
        val sx = viewportWidthPx * 0.5f + (mx - centerX) / ppp
        val sy = viewportHeightPx * 0.5f - (my - centerY) / ppp
        return Offset(sx, sy)
    }

    fun screenToMap(sx: Float, sy: Float): CampusMapPoint {
        val mx = centerX + (sx - viewportWidthPx * 0.5f) * ppp
        val my = centerY - (sy - viewportHeightPx * 0.5f) * ppp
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
        if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return emptyList()
        val halfW = viewportWidthPx * 0.5f * ppp
        val halfH = viewportHeightPx * 0.5f * ppp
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

        val centerTx = centerX / span
        val centerTy = (CampusMapProjection.MAP_SIZE - centerY) / span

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

private data class NearbyTileViewportKey(
    val z: Int,
    val startTx: Int,
    val endTx: Int,
    val startTy: Int,
    val endTy: Int,
)

private data class ProjectedCarPin(
    val car: SevenMaSurroundingCar,
    val point: CampusMapPoint,
)

@Composable
internal fun SevenMaNearbyMapSection(
    cars: List<SevenMaSurroundingCar>,
    selectedCarId: Long?,
    userLng: Double,
    userLat: Double,
    searchOriginLng: Double,
    searchOriginLat: Double,
    isLoading: Boolean,
    tileRevision: Int,
    camera: SevenMaNearbyMapCamera,
    peekTileBitmap: (TileCoord) -> Bitmap?,
    onRequestTiles: (List<TileCoord>) -> Unit,
    onSelectCarPin: (SevenMaSurroundingCar?) -> Unit,
    onSearchArea: (Double, Double) -> Unit,
    onRecenterUser: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = NexioTheme.isDark
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val tapHitRadiusPx = with(density) { 24.dp.toPx() }
    val overviewImageCache = remember { ConcurrentHashMap<String, ImageBitmap>() }
    val detailImageCache = remember { object : LruCache<String, ImageBitmap>(160) {} }

    val projectedCars = remember(cars) {
        cars.mapNotNull { car ->
            val pt = SevenMaMapProjection.gcj02ToCampusMap(car.longitude, car.latitude) ?: return@mapNotNull null
            ProjectedCarPin(car = car, point = pt)
        }
    }
    val userMapPoint = remember(userLng, userLat) {
        SevenMaMapProjection.gcj02ToCampusMap(userLng, userLat)
    }

    val latestProjectedCars by rememberUpdatedState(projectedCars)
    val latestOnSelectCarPin by rememberUpdatedState(onSelectCarPin)
    val latestOnRequestTiles by rememberUpdatedState(onRequestTiles)

    fun peekImage(coord: TileCoord): ImageBitmap? {
        val key = coord.cacheKey
        val cached = if (coord.z == CampusMapProjection.MIN_ZOOM) {
            overviewImageCache[key]
        } else {
            detailImageCache.get(key)
        }
        if (cached != null) return cached
        val bmp = peekTileBitmap(coord) ?: return null
        val image = bmp.asImageBitmap()
        if (coord.z == CampusMapProjection.MIN_ZOOM) {
            overviewImageCache[key] = image
        } else {
            detailImageCache.put(key, image)
        }
        return image
    }

    // 仅当可见瓦片索引集合真正变化时才提交加载，与校园高清地图一致
    LaunchedEffect(camera) {
        var lastKey: NearbyTileViewportKey? = null
        snapshotFlow {
            if (camera.viewportWidthPx <= 0 || camera.viewportHeightPx <= 0) {
                null
            } else {
                val z = camera.targetZoom()
                val tiles = camera.computeVisibleTiles(z)
                if (tiles.isEmpty()) {
                    null
                } else {
                    val key = NearbyTileViewportKey(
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
                latestOnRequestTiles(tiles)
            }
        }
    }

    val pannedMetersFromOrigin = remember(
        camera.centerX,
        camera.centerY,
        searchOriginLng,
        searchOriginLat,
    ) {
        val (centerLng, centerLat) = SevenMaMapProjection.campusMapToGcj02(camera.centerX, camera.centerY)
        haversineMetersOrNull(searchOriginLat, searchOriginLng, centerLat, centerLng) ?: 0
    }
    val showSearchThisArea = !isLoading && pannedMetersFromOrigin >= 120

    val ebikeCount = remember(projectedCars) { projectedCars.count { isSevenMaEbike(it.car.carmodelId, "") } }
    val bikeCount = projectedCars.size - ebikeCount

    val mapShape = remember { ContinuousRoundedRectangle(16.dp) }
    val overlayBg = NexioTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.88f else 0.92f)
    val overlayBorder = NexioTheme.colorScheme.outline.copy(alpha = 0.18f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(310.dp)
            .clip(mapShape)
            .border(0.5.dp, overlayBorder, mapShape)
            .background(if (isDark) NearbyMapBackdropDark else NearbyMapBackdropLight),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    camera.viewportWidthPx = size.width
                    camera.viewportHeightPx = size.height
                }
                .pointerInput(camera) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val oldPpp = camera.ppp
                        val newPpp = (oldPpp / zoom).coerceIn(NEARBY_MIN_PPP, NEARBY_MAX_PPP)
                        val anchorMapX = camera.centerX + (centroid.x - camera.viewportWidthPx * 0.5f) * oldPpp
                        val anchorMapY = camera.centerY - (centroid.y - camera.viewportHeightPx * 0.5f) * oldPpp

                        val nextCenterX = anchorMapX - (centroid.x + pan.x - camera.viewportWidthPx * 0.5f) * newPpp
                        val nextCenterY = anchorMapY + (centroid.y + pan.y - camera.viewportHeightPx * 0.5f) * newPpp

                        camera.ppp = newPpp
                        camera.centerX = nextCenterX.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
                        camera.centerY = nextCenterY.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
                    }
                }
                .pointerInput(camera) {
                    detectTapGestures(
                        onDoubleTap = { tap ->
                            val pt = camera.screenToMap(tap.x, tap.y)
                            camera.moveToPixel(pt.x, pt.y, (camera.ppp * 0.55f).coerceAtLeast(NEARBY_MIN_PPP))
                        },
                        onTap = { tap ->
                            var bestCar: SevenMaSurroundingCar? = null
                            var bestDist = tapHitRadiusPx
                            for (pin in latestProjectedCars) {
                                val pos = camera.mapToScreen(pin.point.x, pin.point.y)
                                val d = hypot((tap.x - pos.x).toDouble(), (tap.y - pos.y).toDouble()).toFloat()
                                if (d <= bestDist) {
                                    bestDist = d
                                    bestCar = pin.car
                                }
                            }
                            if (bestCar != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            }
                            latestOnSelectCarPin(bestCar)
                        },
                    )
                },
        ) {
            @Suppress("UNUSED_VARIABLE")
            val rev = tileRevision

            val targetZ = camera.targetZoom()
            val tiles = camera.computeVisibleTiles(targetZ)

            // 1. 复用南信大官方 z=1..5 高清 2.5D 校园底图（含多级父瓦片无缝兜底）
            tiles.forEach { coord ->
                drawCampusTileWithParentFallback(
                    coord = coord,
                    camera = camera,
                    peekImage = ::peekImage,
                )
            }

            if (isDark) {
                drawRect(color = Color.Black.copy(alpha = 0.14f))
            }

            // 2. 用户当前位置蓝点（与校园地图 WGS-84 -> 像素完全对齐）
            if (userMapPoint != null) {
                val uPos = camera.mapToScreen(userMapPoint.x, userMapPoint.y)
                drawCircle(
                    color = NearbyUserBlue.copy(alpha = 0.22f),
                    radius = 18.dp.toPx(),
                    center = uPos,
                )
                drawCircle(
                    color = Color.White,
                    radius = 7.5.dp.toPx(),
                    center = uPos,
                )
                drawCircle(
                    color = NearbyUserBlue,
                    radius = 5.2.dp.toPx(),
                    center = uPos,
                )
            }

            // 3. 附近 7MA 车辆标记（先画未选中，再画选中置顶高亮）
            var selectedPinToDraw: ProjectedCarPin? = null
            for (pin in projectedCars) {
                if (pin.car.id == selectedCarId) {
                    selectedPinToDraw = pin
                    continue
                }
                val pos = camera.mapToScreen(pin.point.x, pin.point.y)
                if (pos.x < -40f || pos.x > size.width + 40f || pos.y < -40f || pos.y > size.height + 40f) {
                    continue
                }
                drawVehiclePin(
                    center = pos,
                    color = if (isSevenMaEbike(pin.car.carmodelId, "")) SevenMaBlue else SevenMaGreen,
                    selected = false,
                )
            }
            selectedPinToDraw?.let { pin ->
                val pos = camera.mapToScreen(pin.point.x, pin.point.y)
                drawVehiclePin(
                    center = pos,
                    color = if (isSevenMaEbike(pin.car.carmodelId, "")) SevenMaBlue else SevenMaGreen,
                    selected = true,
                )
            }
        }

        // 左上角图例与车辆计数胶囊
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(overlayBg)
                .border(0.5.dp, overlayBorder, RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    size = 12.dp,
                    strokeWidth = 2.dp,
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = NexioTheme.colorScheme.primary,
                        backgroundColor = NexioTheme.colorScheme.primary.copy(alpha = 0.2f),
                    ),
                )
            }
            MapLegendDot(color = SevenMaBlue, text = stringResource(R.string.sevenma_nearby_map_legend_ebike, ebikeCount))
            MapLegendDot(color = SevenMaGreen, text = stringResource(R.string.sevenma_nearby_map_legend_bike, bikeCount))
        }

        // 右上角缩放与定位按钮组
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MapControlButton(
                background = overlayBg,
                border = overlayBorder,
                onClick = { camera.zoomIn() },
            ) {
                NexioText(
                    text = "+",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }
            MapControlButton(
                background = overlayBg,
                border = overlayBorder,
                onClick = { camera.zoomOut() },
            ) {
                NexioText(
                    text = "−",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }
            MapControlButton(
                background = overlayBg,
                border = overlayBorder,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRecenterUser()
                },
            ) {
                NexioIcon(
                    imageVector = ImageVector.vectorResource(R.drawable.location_on_24px),
                    contentDescription = stringResource(R.string.sevenma_nearby_recenter_a11y),
                    tint = NearbyUserBlue,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        // 拖动地图偏离原搜索中心超过 120 米后浮现「搜索此区域车辆」按钮
        AnimatedVisibility(
            visible = showSearchThisArea,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        ) {
            Row(
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .background(NexioTheme.colorScheme.primary)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        val (targetLng, targetLat) = SevenMaMapProjection.campusMapToGcj02(
                            camera.centerX,
                            camera.centerY,
                        )
                        onSearchArea(targetLng, targetLat)
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                NexioIcon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_refresh),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
                NexioText(
                    text = stringResource(R.string.sevenma_nearby_search_area),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
        }
    }
}

private fun DrawScope.drawCampusTileWithParentFallback(
    coord: TileCoord,
    camera: SevenMaNearbyMapCamera,
    peekImage: (TileCoord) -> ImageBitmap?,
) {
    val bounds = CampusMapProjection.tileBoundsPixel(coord)
    val tl = camera.mapToScreen(bounds.left, bounds.top)
    val br = camera.mapToScreen(bounds.right, bounds.bottom)
    val dstOffset = IntOffset(floor(tl.x).toInt(), floor(tl.y).toInt())
    val dstSize = IntSize(
        (ceil(br.x) - floor(tl.x)).toInt().coerceAtLeast(1),
        (ceil(br.y) - floor(tl.y)).toInt().coerceAtLeast(1),
    )

    val exact = peekImage(coord)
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
        val parentImg = peekImage(TileCoord(pz, ptx, pty))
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

private fun DrawScope.drawVehiclePin(
    center: Offset,
    color: Color,
    selected: Boolean,
) {
    if (selected) {
        drawCircle(
            color = color.copy(alpha = 0.24f),
            radius = 20.dp.toPx(),
            center = center,
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.20f),
            radius = 12.5.dp.toPx(),
            center = center + Offset(0f, 2.dp.toPx()),
        )
        drawCircle(
            color = Color.White,
            radius = 12.dp.toPx(),
            center = center,
        )
        drawCircle(
            color = color,
            radius = 9.2.dp.toPx(),
            center = center,
        )
        drawCircle(
            color = Color.White,
            radius = 3.2.dp.toPx(),
            center = center,
        )
    } else {
        drawCircle(
            color = Color.Black.copy(alpha = 0.16f),
            radius = 8.dp.toPx(),
            center = center + Offset(0f, 1.5.dp.toPx()),
        )
        drawCircle(
            color = Color.White,
            radius = 7.6.dp.toPx(),
            center = center,
        )
        drawCircle(
            color = color,
            radius = 5.6.dp.toPx(),
            center = center,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.75f),
            radius = 5.6.dp.toPx(),
            center = center,
            style = Stroke(width = 0.7.dp.toPx()),
        )
    }
}

@Composable
private fun MapLegendDot(
    color: Color,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        NexioText(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun MapControlButton(
    background: Color,
    border: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .shadow(2.dp, CircleShape)
            .clip(CircleShape)
            .background(background)
            .border(0.5.dp, border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
internal fun SevenMaLowBatteryFilterRow(
    enabled: Boolean,
    lowBatteryCount: Int,
    onToggle: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val accent = if (enabled) SevenMaAmber else NexioTheme.colorScheme.onSurfaceVariantSummary
    val bg = if (enabled) {
        SevenMaAmber.copy(alpha = 0.14f)
    } else {
        NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(bg)
                .border(
                    width = 0.5.dp,
                    color = if (enabled) SevenMaAmber.copy(alpha = 0.4f) else NexioTheme.colorScheme.outline.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                )
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle()
                }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (enabled) SevenMaAmber else NexioTheme.colorScheme.outline.copy(alpha = 0.45f)),
            )
            NexioText(
                text = stringResource(R.string.sevenma_nearby_filter_low_battery),
                fontSize = 12.sp,
                fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Medium,
                color = accent,
            )
        }
        if (lowBatteryCount > 0) {
            NexioText(
                text = stringResource(
                    if (enabled) R.string.sevenma_nearby_low_battery_hidden_hint
                    else R.string.sevenma_nearby_low_battery_found_hint,
                    lowBatteryCount,
                ),
                style = NexioTheme.textStyles.footnote2,
                color = if (enabled) SevenMaAmber else NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
