package com.wild0408.nanxinshiguang.feature.bus.ui

import com.wild0408.nanxinshiguang.uishared.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.wild0408.nanxinshiguang.uishared.resources.bus_map_title
import org.jetbrains.compose.resources.painterResource
import com.wild0408.nanxinshiguang.uishared.resources.bus_station
import com.wild0408.nanxinshiguang.uishared.resources.bus_vehicle

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.haooz.nexioui.text.NexioText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.feature.bus.data.BusVehicle
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlin.time.Instant
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

/** 校园公交站点（GCJ-02 固定坐标，实时投影至南信大 2.5D 高清校园地图）。 */
data class BusStation(val name: String, val longitude: Double, val latitude: Double)

val busStations: List<BusStation> = listOf(
    BusStation("行政楼南", 118.724220, 32.203514), BusStation("行政楼北", 118.724214, 32.206448),
    BusStation("气象楼站", 118.722460, 32.204662), BusStation("文德楼站", 118.720797, 32.204471),
    BusStation("明德楼站", 118.718598, 32.204233), BusStation("中苑老食堂", 118.716371, 32.202204),
    BusStation("图书馆站", 118.713603, 32.201820), BusStation("逸夫楼站", 118.711286, 32.201121),
    BusStation("滨江楼站", 118.708732, 32.199900), BusStation("滨江食堂", 118.706329, 32.203364),
)

/**
 * 地图配色。由外层界面传入当前主题色，
 * 地图本体只使用这里给出的颜色，不直接依赖外部主题。
 */
@Immutable
data class BusMapPalette(
    val mapBackground: Color,
    val stationBackground: Color,
    val stationTint: Color,
    val vehicleOnlineBackground: Color,
    val vehicleOnlineTint: Color,
    val vehicleOfflineBackground: Color,
    val vehicleOfflineTint: Color,
    val labelBackground: Color,
    val labelText: Color,
)

private const val BUS_DEFAULT_CENTER_X = 23200f
private const val BUS_DEFAULT_CENTER_Y = 12600f
private const val BUS_INITIAL_PPP = 10.5f
private const val BUS_MIN_PPP = 1.0f
private const val BUS_MAX_PPP = 18.0f

/**
 * 校园公交 2.5D 高清地图相机状态：复用南信大官方 z=1..5 瓦片坐标系。
 */
@Stable
class BusMapViewportState {
    var centerX by mutableFloatStateOf(BUS_DEFAULT_CENTER_X)
    var centerY by mutableFloatStateOf(BUS_DEFAULT_CENTER_Y)
    var ppp by mutableFloatStateOf(BUS_INITIAL_PPP)
    var viewportWidthPx by mutableIntStateOf(0)
    var viewportHeightPx by mutableIntStateOf(0)

    val canZoomIn: Boolean get() = ppp > BUS_MIN_PPP + 0.05f
    val canZoomOut: Boolean get() = ppp < BUS_MAX_PPP - 0.05f
    val canReset: Boolean
        get() = abs(ppp - BUS_INITIAL_PPP) > 0.1f ||
            abs(centerX - BUS_DEFAULT_CENTER_X) > 20f ||
            abs(centerY - BUS_DEFAULT_CENTER_Y) > 20f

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

    fun onTransform(centroid: Offset, pan: Offset, zoom: Float) {
        val oldPpp = ppp
        val newPpp = (oldPpp / zoom).coerceIn(BUS_MIN_PPP, BUS_MAX_PPP)
        val anchorMapX = centerX + (centroid.x - viewportWidthPx * 0.5f) * oldPpp
        val anchorMapY = centerY - (centroid.y - viewportHeightPx * 0.5f) * oldPpp

        val nextCenterX = anchorMapX - (centroid.x + pan.x - viewportWidthPx * 0.5f) * newPpp
        val nextCenterY = anchorMapY + (centroid.y + pan.y - viewportHeightPx * 0.5f) * newPpp

        ppp = newPpp
        centerX = nextCenterX.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
        centerY = nextCenterY.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
    }

    fun zoomIn() {
        ppp = (ppp * 0.65f).coerceIn(BUS_MIN_PPP, BUS_MAX_PPP)
    }

    fun zoomOut() {
        ppp = (ppp / 0.65f).coerceIn(BUS_MIN_PPP, BUS_MAX_PPP)
    }

    fun reset() {
        centerX = BUS_DEFAULT_CENTER_X
        centerY = BUS_DEFAULT_CENTER_Y
        ppp = BUS_INITIAL_PPP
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

private data class BusTileViewportKey(
    val z: Int,
    val startTx: Int,
    val endTx: Int,
    val startTy: Int,
    val endTy: Int,
)

@Composable
fun rememberBusMapViewportState(): BusMapViewportState = remember { BusMapViewportState() }

/**
 * 将公交接口/站点使用的 GCJ-02 坐标投影到南信大高清 2.5D 校园地图像素坐标。
 */
internal fun busGcj02ToCampusMap(gcjLng: Double, gcjLat: Double): CampusMapPoint? {
    if (gcjLng !in -180.0..180.0 || gcjLat !in -90.0..90.0 || (gcjLng == 0.0 && gcjLat == 0.0)) {
        return null
    }
    val (wgsLng, wgsLat) = CampusMapProjection.gcj02ToWgs84(gcjLng, gcjLat)
    return CampusMapProjection.wgs84ToPixel(wgsLng, wgsLat)
}

/**
 * 校园公交高清 2.5D 地图本体：复用南信大官方 z=1..5 瓦片底图、站点与实时车辆标记。
 */
@Composable
fun BusMapViewport(
    state: BusMapViewportState,
    vehicles: List<BusVehicle>,
    palette: BusMapPalette,
    labelTextStyle: TextStyle,
    tileRevision: Int,
    peekTileImage: (TileCoord) -> ImageBitmap?,
    onRequestTiles: (List<TileCoord>) -> Unit,
    onVehicleClick: (BusVehicle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = NexioTheme.isDark
    val stationPainter = painterResource(Res.drawable.bus_station)
    val vehiclePainter = painterResource(Res.drawable.bus_vehicle)
    val mapDescription = stringResource(Res.string.bus_map_title)

    val overviewImageCache = remember { mutableMapOf<String, ImageBitmap>() }
    val detailImageCache = remember { LinkedHashMap<String, ImageBitmap>(180) }
    val latestOnRequestTiles by rememberUpdatedState(onRequestTiles)

    fun peekImage(coord: TileCoord): ImageBitmap? {
        val key = coord.cacheKey
        if (coord.z == CampusMapProjection.MIN_ZOOM) {
            overviewImageCache[key]?.let { return it }
            val image = peekTileImage(coord) ?: return null
            overviewImageCache[key] = image
            return image
        }
        detailImageCache.remove(key)?.let { existing ->
            detailImageCache[key] = existing
            return existing
        }
        val image = peekTileImage(coord) ?: return null
        if (detailImageCache.size >= 180) {
            val eldest = detailImageCache.keys.firstOrNull()
            if (eldest != null) detailImageCache.remove(eldest)
        }
        detailImageCache[key] = image
        return image
    }

    LaunchedEffect(state) {
        var lastKey: BusTileViewportKey? = null
        snapshotFlow {
            if (state.viewportWidthPx <= 0 || state.viewportHeightPx <= 0) {
                null
            } else {
                val z = state.targetZoom()
                val tiles = state.computeVisibleTiles(z)
                if (tiles.isEmpty()) {
                    null
                } else {
                    BusTileViewportKey(
                        z = z,
                        startTx = tiles.minOf { it.x },
                        endTx = tiles.maxOf { it.x },
                        startTy = tiles.minOf { it.y },
                        endTy = tiles.maxOf { it.y },
                    ) to tiles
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

    val projectedStations = remember {
        busStations.mapNotNull { st ->
            val pt = busGcj02ToCampusMap(st.longitude, st.latitude) ?: return@mapNotNull null
            st to pt
        }
    }

    Box(
        modifier = modifier
            .semantics { contentDescription = mapDescription }
            .clipToBounds()
            .background(if (isDark) Color(0xFF1A2029) else Color(0xFFE9EFE7))
            .onSizeChanged { size ->
                state.viewportWidthPx = size.width
                state.viewportHeightPx = size.height
            }
            .pointerInput(state) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    state.onTransform(centroid, pan, zoom)
                }
            }
            .pointerInput(state) {
                detectTapGestures(
                    onDoubleTap = { tap ->
                        val pt = state.screenToMap(tap.x, tap.y)
                        state.centerX = pt.x.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
                        state.centerY = pt.y.coerceIn(1000f, CampusMapProjection.MAP_SIZE - 1000f)
                        state.zoomIn()
                    },
                )
            },
    ) {
        // 1. 南信大官方 2.5D 高清瓦片底图
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE")
            val rev = tileRevision
            val targetZ = state.targetZoom()
            val tiles = state.computeVisibleTiles(targetZ)
            tiles.forEach { coord ->
                drawBusCampusTile(coord, state, ::peekImage)
            }
            if (isDark) {
                drawRect(color = Color.Black.copy(alpha = 0.14f))
            }
        }

        // 2. 校内公交站点标记
        if (state.viewportWidthPx > 0 && state.viewportHeightPx > 0) {
            projectedStations.forEach { (station, pt) ->
                val screen = state.mapToScreen(pt.x, pt.y)
                if (screen.x < -120f || screen.x > state.viewportWidthPx + 120f ||
                    screen.y < -80f || screen.y > state.viewportHeightPx + 80f
                ) {
                    return@forEach
                }
                BusHdMapMarker(
                    screenPos = screen,
                    markerSize = 22.dp,
                    iconSize = 14.dp,
                    background = palette.stationBackground,
                    tint = palette.stationTint,
                    painter = stationPainter,
                    label = if (state.ppp <= 13.5f) station.name else null,
                    labelTextStyle = labelTextStyle,
                    labelBackground = palette.labelBackground,
                    labelTextColor = palette.labelText,
                    contentDescription = station.name,
                    onClick = null,
                )
            }

            // 3. 实时校园公交车辆标记（离线先绘、在线置顶）
            val orderedVehicles = remember(vehicles) {
                vehicles.sortedBy { if (it.online) 1 else 0 }
            }
            orderedVehicles.forEach { vehicle ->
                val pt = busGcj02ToCampusMap(vehicle.longitude, vehicle.latitude) ?: return@forEach
                val screen = state.mapToScreen(pt.x, pt.y)
                if (screen.x < -120f || screen.x > state.viewportWidthPx + 120f ||
                    screen.y < -80f || screen.y > state.viewportHeightPx + 80f
                ) {
                    return@forEach
                }
                BusHdMapMarker(
                    screenPos = screen,
                    markerSize = if (vehicle.online) 32.dp else 26.dp,
                    iconSize = if (vehicle.online) 20.dp else 16.dp,
                    background = if (vehicle.online) palette.vehicleOnlineBackground else palette.vehicleOfflineBackground,
                    tint = if (vehicle.online) palette.vehicleOnlineTint else palette.vehicleOfflineTint,
                    painter = vehiclePainter,
                    label = if (vehicle.online) vehicle.id else null,
                    labelTextStyle = labelTextStyle,
                    labelBackground = if (vehicle.online) palette.vehicleOnlineBackground else palette.labelBackground,
                    labelTextColor = if (vehicle.online) palette.vehicleOnlineTint else palette.labelText,
                    contentDescription = vehicle.id,
                    headingDegrees = vehicle.heading,
                    showHeadingCone = vehicle.online,
                    onClick = { onVehicleClick(vehicle) },
                )
            }
        }
    }
}

private fun DrawScope.drawBusCampusTile(
    coord: TileCoord,
    state: BusMapViewportState,
    peekImage: (TileCoord) -> ImageBitmap?,
) {
    val bounds = CampusMapProjection.tileBoundsPixel(coord)
    val tl = state.mapToScreen(bounds.left, bounds.top)
    val br = state.mapToScreen(bounds.right, bounds.bottom)
    val dstOffset = IntOffset(floor(tl.x).toInt(), floor(tl.y).toInt())
    val dstSize = IntSize(
        (ceil(br.x) - floor(tl.x)).toInt().coerceAtLeast(1),
        (ceil(br.y) - floor(tl.y)).toInt().coerceAtLeast(1),
    )

    val exact = peekImage(coord)
    if (exact != null) {
        drawImage(image = exact, dstOffset = dstOffset, dstSize = dstSize)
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

@Composable
private fun BusHdMapMarker(
    screenPos: Offset,
    markerSize: Dp,
    iconSize: Dp,
    background: Color,
    tint: Color,
    painter: Painter,
    label: String?,
    labelTextStyle: TextStyle,
    labelBackground: Color,
    labelTextColor: Color,
    contentDescription: String,
    headingDegrees: Double? = null,
    showHeadingCone: Boolean = false,
    onClick: (() -> Unit)?,
) {
    val density = LocalDensity.current
    Row(
        modifier = Modifier
            .offset {
                val radius = with(density) { (markerSize / 2).toPx() }
                IntOffset(
                    (screenPos.x - radius).roundToInt(),
                    (screenPos.y - radius).roundToInt(),
                )
            }
            .then(
                if (onClick == null) Modifier
                else Modifier.pointerInput(contentDescription) { detectTapGestures { onClick() } },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(markerSize)
                .drawBehind {
                    if (headingDegrees != null && headingDegrees.isFinite()) {
                        val screenAngleDeg = CampusMapProjection.compassAzimuthToScreenAngleDeg(headingDegrees.toFloat())
                        val rad = screenAngleDeg * PI / 180.0
                        val cosA = cos(rad).toFloat()
                        val sinA = sin(rad).toFloat()
                        val perpX = -sinA
                        val perpY = cosA
                        val markerRadius = size.minDimension * 0.5f

                        // 在线车辆额外绘制柔和行驶方向扇形光束，一眼看清行进方向
                        if (showHeadingCone) {
                            val coneRadius = markerRadius + 22.dp.toPx()
                            val sweep = 52f
                            drawArc(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        background.copy(alpha = 0.42f),
                                        background.copy(alpha = 0.14f),
                                        Color.Transparent,
                                    ),
                                    center = center,
                                    radius = coneRadius,
                                ),
                                startAngle = screenAngleDeg - sweep * 0.5f,
                                sweepAngle = sweep,
                                useCenter = true,
                                topLeft = Offset(center.x - coneRadius, center.y - coneRadius),
                                size = androidx.compose.ui.geometry.Size(coneRadius * 2f, coneRadius * 2f),
                            )
                        }

                        // 外圈实体方向三角箭头（带白边），保持车标正向易读同时清晰指示朝向
                        val tipDist = markerRadius + 8.5.dp.toPx()
                        val baseDist = markerRadius - 1.dp.toPx()
                        val halfBase = 5.5.dp.toPx()
                        val tip = Offset(center.x + cosA * tipDist, center.y + sinA * tipDist)
                        val left = Offset(
                            center.x + cosA * baseDist + perpX * halfBase,
                            center.y + sinA * baseDist + perpY * halfBase,
                        )
                        val right = Offset(
                            center.x + cosA * baseDist - perpX * halfBase,
                            center.y + sinA * baseDist - perpY * halfBase,
                        )
                        val arrowPath = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(left.x, left.y)
                            lineTo(right.x, right.y)
                            close()
                        }
                        drawPath(arrowPath, color = background)
                        drawPath(
                            arrowPath,
                            color = Color.White.copy(alpha = 0.92f),
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                    }
                }
                .shadow(3.dp, ContinuousCapsule)
                .clip(ContinuousCapsule)
                .background(background)
                .border(1.5.dp, Color.White.copy(alpha = 0.9f), ContinuousCapsule),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painter,
                contentDescription = contentDescription,
                modifier = Modifier.size(iconSize),
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(tint),
            )
        }
        if (label != null) {
            NexioText(
                text = label,
                style = labelTextStyle,
                color = labelTextColor,
                modifier = Modifier
                    .padding(start = 4.dp)
                    .shadow(2.dp, ContinuousRoundedRectangle(6.dp))
                    .background(labelBackground, ContinuousRoundedRectangle(6.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                maxLines = 1,
            )
        }
    }
}

/** 将 GPS 航向角（0°=正北，顺时针）格式化为中文八方位描述。 */
fun formatBusHeadingDirection(degrees: Double): String {
    val normalized = ((degrees % 360.0) + 360.0) % 360.0
    val labels = arrayOf("正北", "东北", "正东", "东南", "正南", "西南", "正西", "西北")
    val index = ((normalized + 22.5) / 45.0).toInt() % 8
    return labels[index]
}

/** 速度保留一位小数，整数值不显示多余的 .0。 */
fun formatBusNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else ((value * 10).roundToInt() / 10.0).toString()

/** 车辆数据时间格式化为 HH:mm:ss。 */
fun formatBusTime(millis: Long): String {
    val time = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}:${time.second.toString().padStart(2, '0')}"
}
