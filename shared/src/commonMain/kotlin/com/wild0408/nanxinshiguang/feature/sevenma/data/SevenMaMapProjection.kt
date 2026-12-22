package com.wild0408.nanxinshiguang.feature.sevenma.data

import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection

/**
 * 7MA 附近车辆坐标 <-> 南信大官方高清校园地图（map.nuist.edu.cn 49152×49152 瓦片坐标系）投影桥接工具。
 */
object SevenMaMapProjection {

    fun isValidCoordinate(lng: Double, lat: Double): Boolean =
        lng in -180.0..180.0 && lat in -90.0..90.0 && (lng != 0.0 || lat != 0.0)

    /**
     * 将 7MA 使用的 GCJ-02 经纬度转换为高清校园地图像素坐标；超出校本部范围返回 null。
     */
    fun gcj02ToCampusMap(gcjLng: Double, gcjLat: Double): CampusMapPoint? {
        if (!isValidCoordinate(gcjLng, gcjLat)) return null
        val (wgsLng, wgsLat) = SevenMaSigner.gcj02ToWgs84(gcjLng, gcjLat)
        return CampusMapProjection.wgs84ToPixel(wgsLng, wgsLat)
    }

    /**
     * 将高清校园地图像素坐标反算为 7MA 使用的 GCJ-02 经纬度（用于拖动地图后搜索该区域车辆）。
     */
    fun campusMapToGcj02(x: Float, y: Float): Pair<Double, Double> {
        val (wgsLng, wgsLat) = CampusMapProjection.pixelToWgs84(x, y)
        return SevenMaSigner.wgs84ToGcj02(wgsLng, wgsLat)
    }
}
