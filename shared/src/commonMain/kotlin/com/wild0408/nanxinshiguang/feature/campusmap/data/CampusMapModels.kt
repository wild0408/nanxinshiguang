package com.wild0408.nanxinshiguang.feature.campusmap.data

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 南京信息工程大学官方校园地图（https://map.nuist.edu.cn/）校本部常量与投影工具。
 * 瓦片采用 49152×49152 像素坐标系（原点在左下角 [0, 0]，瓦片原点在左上角 [0, 49152]），
 * 有效缩放层级 z = 1..5，瓦片尺寸 256×256 JPG。
 */
object CampusMapProjection {
    const val BASE_URL = "https://map.nuist.edu.cn/"
    const val MAP_SIZE = 49152f
    const val TILE_SIZE = 256
    const val MIN_ZOOM = 1
    const val MAX_ZOOM = 5

    // 校本部默认居中视角（与官方 map.nuist.edu.cn 初始中心一致）
    const val DEFAULT_CENTER_X = 24576f
    const val DEFAULT_CENTER_Y = 12500f

    // 校本部像素坐标到米的大致比例（用于步行距离与时间估算）
    private const val METERS_PER_PIXEL = 0.068f

    // 官网 map.nuist.edu.cn/langlat2xy 的 WGS-84 <-> 49152 像素坐标精确仿射参数（全校误差 < 0.5 px）
    private const val AFFINE_LNG0 = 118.712
    private const val AFFINE_LAT0 = 32.205
    private const val AFFINE_X0 = 23908.0
    private const val AFFINE_Y0 = 12640.5
    private const val AFFINE_AX = 691050.0
    private const val AFFINE_BX = 833928.571429
    private const val AFFINE_AY = -393850.0
    private const val AFFINE_BY = 440714.285714
    private const val AFFINE_DET = AFFINE_AX * AFFINE_BY - AFFINE_BX * AFFINE_AY

    /**
     * WGS-84 经纬度离线投影至南信大高清校园地图像素坐标（与官网 `langlat2xy` 误差 < 0.5 px）。
     * 超出校本部底图范围 `[0, MAP_SIZE]` 时返回 null。
     */
    fun wgs84ToPixel(lng: Double, lat: Double): CampusMapPoint? {
        if (lng !in -180.0..180.0 || lat !in -90.0..90.0 || (lng == 0.0 && lat == 0.0)) {
            return null
        }
        val dLng = lng - AFFINE_LNG0
        val dLat = lat - AFFINE_LAT0
        val x = (AFFINE_X0 + AFFINE_AX * dLng + AFFINE_BX * dLat).toFloat()
        val y = (AFFINE_Y0 + AFFINE_AY * dLng + AFFINE_BY * dLat).toFloat()
        if (x !in 0f..MAP_SIZE || y !in 0f..MAP_SIZE) {
            return null
        }
        return CampusMapPoint(x = x, y = y)
    }

    /**
     * 南信大高清校园地图像素坐标反算为 WGS-84 经纬度。
     */
    fun pixelToWgs84(x: Float, y: Float): Pair<Double, Double> {
        val dx = x.toDouble() - AFFINE_X0
        val dy = y.toDouble() - AFFINE_Y0
        val dLng = (AFFINE_BY * dx - AFFINE_BX * dy) / AFFINE_DET
        val dLat = (-AFFINE_AY * dx + AFFINE_AX * dy) / AFFINE_DET
        return (AFFINE_LNG0 + dLng) to (AFFINE_LAT0 + dLat)
    }

    fun resolutionForZoom(z: Int): Float {
        val clamped = z.coerceIn(MIN_ZOOM, MAX_ZOOM)
        return 16f / (1 shl (clamped - 1))
    }

    fun tileSpanForZoom(z: Int): Float = TILE_SIZE * resolutionForZoom(z)

    fun tileCountForZoom(z: Int): Int = (MAP_SIZE / tileSpanForZoom(z)).roundToInt()

    fun tileUrl(coord: TileCoord): String =
        "${BASE_URL}mapdata/m/${coord.z}/${coord.x}_${coord.y}.jpg"

    fun pixelToTile(x: Float, y: Float, z: Int): TileCoord {
        val clampedZ = z.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val span = tileSpanForZoom(clampedZ)
        val maxIdx = tileCountForZoom(clampedZ) - 1
        val tx = floor(x / span).toInt().coerceIn(0, maxIdx)
        val ty = floor((MAP_SIZE - y) / span).toInt().coerceIn(0, maxIdx)
        return TileCoord(clampedZ, tx, ty)
    }

    /**
     * 返回瓦片在地图像素坐标系下的 [leftX, rightX, topY, bottomY]（注意 Y 轴向上增大）。
     */
    fun tileBoundsPixel(coord: TileCoord): TileBounds {
        val span = tileSpanForZoom(coord.z)
        val left = coord.x * span
        val top = MAP_SIZE - coord.y * span
        return TileBounds(
            left = left,
            right = left + span,
            top = top,
            bottom = top - span,
        )
    }

    fun estimateWalkDistanceMeters(points: List<CampusMapPoint>): Int {
        if (points.size < 2) return 0
        var pxDist = 0.0
        for (i in 1 until points.size) {
            pxDist += hypot(
                (points[i].x - points[i - 1].x).toDouble(),
                (points[i].y - points[i - 1].y).toDouble(),
            )
        }
        return (pxDist * METERS_PER_PIXEL).roundToInt().coerceAtLeast(10)
    }

    fun estimateDistanceMeters(a: CampusMapPoint, b: CampusMapPoint): Int =
        (hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()) * METERS_PER_PIXEL).roundToInt()

    /**
     * 将手机罗盘方位角（0°=正北、90°=正东，顺时针）转换为本 2.5D 校园地图在屏幕上的角度
     * （Compose drawArc 坐标系：0° 为屏幕正右，-90° 为屏幕正上，顺时针增大）。
     * 与官网 map.nuist.edu.cn 一致：MAP_NORTH_OFFSET_DEG = 315°（即地图正上方为西北 315°）。
     */
    fun compassAzimuthToScreenAngleDeg(azimuthDeg: Float): Float {
        return (azimuthDeg - 315f) - 90f
    }

    /**
     * 根据当前位置计算路线最近节点索引与剩余步行距离（米）。
     */
    fun computeRouteProgress(
        points: List<CampusMapPoint>,
        currentPos: CampusMapPoint,
    ): Pair<Int, Int> {
        if (points.size < 2) return 0 to 0
        var bestIdx = 0
        var bestDistSq = Float.MAX_VALUE
        points.forEachIndexed { idx, pt ->
            val dx = pt.x - currentPos.x
            val dy = pt.y - currentPos.y
            val d2 = dx * dx + dy * dy
            if (d2 < bestDistSq) {
                bestDistSq = d2
                bestIdx = idx
            }
        }
        var remainPx = hypot(
            (points[bestIdx].x - currentPos.x).toDouble(),
            (points[bestIdx].y - currentPos.y).toDouble(),
        )
        for (i in bestIdx until points.lastIndex) {
            remainPx += hypot(
                (points[i + 1].x - points[i].x).toDouble(),
                (points[i + 1].y - points[i].y).toDouble(),
            )
        }
        return bestIdx to (remainPx * METERS_PER_PIXEL).roundToInt().coerceAtLeast(0)
    }

    /**
     * GCJ-02（火星坐标系）转 WGS-84（标准 GPS 坐标系）。
     * 用于校准国内 ROM（如小米 amap=1 网络定位）直接输出 GCJ-02 时传入官网 WGS-84 接口的偏移。
     */
    fun gcj02ToWgs84(lng: Double, lat: Double): Pair<Double, Double> {
        if (lng < 72.004 || lng > 137.8347 || lat < 0.8293 || lat > 55.8271) {
            return lng to lat
        }
        val a = 6378245.0
        val ee = 0.00669342162296594323
        var dLat = transformLat(lng - 105.0, lat - 35.0)
        var dLng = transformLng(lng - 105.0, lat - 35.0)
        val radLat = lat / 180.0 * PI
        var magic = sin(radLat)
        magic = 1.0 - ee * magic * magic
        val sqrtMagic = sqrt(magic)
        dLat = (dLat * 180.0) / ((a * (1.0 - ee)) / (magic * sqrtMagic) * PI)
        dLng = (dLng * 180.0) / (a / sqrtMagic * cos(radLat) * PI)
        return (lng - dLng) to (lat - dLat)
    }

    private fun transformLat(x: Double, y: Double): Double {
        var ret = -100.0 + 2.0 * x + 3.0 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(y * PI) + 40.0 * sin(y / 3.0 * PI)) * 2.0 / 3.0
        ret += (160.0 * sin(y / 12.0 * PI) + 320.0 * sin(y * PI / 30.0)) * 2.0 / 3.0
        return ret
    }

    private fun transformLng(x: Double, y: Double): Double {
        var ret = 300.0 + x + 2.0 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * sqrt(abs(x))
        ret += (20.0 * sin(6.0 * x * PI) + 20.0 * sin(2.0 * x * PI)) * 2.0 / 3.0
        ret += (20.0 * sin(x * PI) + 40.0 * sin(x / 3.0 * PI)) * 2.0 / 3.0
        ret += (150.0 * sin(x / 12.0 * PI) + 300.0 * sin(x / 30.0 * PI)) * 2.0 / 3.0
        return ret
    }
}

data class TileCoord(
    val z: Int,
    val x: Int,
    val y: Int,
) {
    val cacheKey: String get() = "${z}_${x}_${y}"
}

data class TileBounds(
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
)

@Serializable
data class CampusMapPoint(
    val x: Float,
    val y: Float,
)

enum class CampusMapGroup(
    val id: String,
    val label: String,
    val categoryCodes: Set<String>,
) {
    ALL("all", "全部", emptySet()),
    BUILDING("building", "楼宇场馆", setOf("002001", "002002", "002004")),
    DINING("dining", "餐饮商铺", setOf("010001", "010002")),
    DORM("dorm", "宿舍公寓", setOf("002003", "002005")),
    COLLEGE("college", "学院机构", setOf("003001", "001001", "001003", "001004")),
    SPORTS("sports", "运动场馆", setOf("010016")),
    GATE_TRAFFIC("traffic", "校门交通", setOf("010007", "010013", "010006")),
    SERVICE("service", "生活服务", setOf("010008", "010011", "010012", "010017")),
    SCENIC("scenic", "校园景观", setOf("002006", "011005"));

    fun matches(categoryCode: String): Boolean =
        this == ALL || categoryCode in categoryCodes

    companion object {
        fun labelForCode(code: String): String =
            entries.firstOrNull { it != ALL && code in it.categoryCodes }?.label ?: "校园地点"
    }
}

@Serializable
data class CampusPoi(
    val id: Long,
    val title: String,
    val x: Float,
    val y: Float,
    val category: String,
    val brief: String = "",
    val address: String = "",
    val img: String = "",
    val thumbImg: String = "",
    val pano: String = "",
) {
    val groupLabel: String
        get() = CampusMapGroup.labelForCode(category)

    val thumbUrl: String?
        get() = thumbImg.trim().takeIf { it.isNotEmpty() }?.let {
            if (it.startsWith("http")) it else "${CampusMapProjection.BASE_URL}photos/mini/$it"
        }

    val fullImageUrl: String?
        get() = img.trim().takeIf { it.isNotEmpty() }?.let {
            if (it.startsWith("http")) it else "${CampusMapProjection.BASE_URL}photos/$it"
        }

    val panoUrl: String?
        get() = pano.trim().takeIf { it.isNotEmpty() }?.let {
            if (it.startsWith("http")) it else "${CampusMapProjection.BASE_URL}${it.removePrefix("/")}"
        }

    val isTeachingBuilding: Boolean
        get() = category in setOf("002002", "002004") &&
            (title.contains("楼") || title.contains("馆"))
}

data class CampusWalkRoute(
    val fromLabel: String,
    val toPoi: CampusPoi,
    val points: List<CampusMapPoint>,
    val distanceMeters: Int,
) {
    val estimatedMinutes: Int
        get() = (distanceMeters / 75.0).roundToInt().coerceAtLeast(1)
}
