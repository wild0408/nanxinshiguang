package com.wild0408.nanxinshiguang.feature.campusmap.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusMapParserTest {

    @Test
    fun projection_computesExactZoomResolutionsAndTileCoords() {
        assertEquals(16f, CampusMapProjection.resolutionForZoom(1), 0.001f)
        assertEquals(8f, CampusMapProjection.resolutionForZoom(2), 0.001f)
        assertEquals(1f, CampusMapProjection.resolutionForZoom(5), 0.001f)

        assertEquals(12, CampusMapProjection.tileCountForZoom(1))
        assertEquals(24, CampusMapProjection.tileCountForZoom(2))

        val tile = CampusMapProjection.pixelToTile(24576f, 12287f, 1)
        assertEquals(TileCoord(1, 6, 9), tile)
        assertEquals("https://map.nuist.edu.cn/mapdata/m/1/6_9.jpg", CampusMapProjection.tileUrl(tile))

        val bounds = CampusMapProjection.tileBoundsPixel(tile)
        assertEquals(24576f, bounds.left, 0.01f)
        assertEquals(28672f, bounds.right, 0.01f)
        assertEquals(12288f, bounds.top, 0.01f)
        assertEquals(8192f, bounds.bottom, 0.01f)
    }

    @Test
    fun parseMainCampusPois_filtersCampus1AndCleansFields() {
        val raw = """
            {
              "state": true,
              "data": [
                {"id": 10245, "title": "揽江楼", "lng": "13858", "lat": "14266", "category": "002002", "brief": "<p>本部主楼&nbsp;介绍</p>", "address": "本部校区", "img": "a.jpg", "thumbimg": "a_mini.jpg", "pano": "qj/nxd298/index.html", "xiaoqu": "1"},
                {"id": 20001, "title": "金牛湖教学楼", "lng": "10000", "lat": "10000", "category": "002002", "xiaoqu": "2"}
              ]
            }
        """.trimIndent()

        val pois = CampusMapParser.parseMainCampusPois(raw)
        assertEquals(1, pois.size)
        val poi = pois.first()
        assertEquals(10245L, poi.id)
        assertEquals("揽江楼", poi.title)
        assertEquals("本部主楼 介绍", poi.brief)
        assertEquals("https://map.nuist.edu.cn/photos/mini/a_mini.jpg", poi.thumbUrl)
        assertEquals("https://map.nuist.edu.cn/qj/nxd298/index.html", poi.panoUrl)
        assertTrue(poi.isTeachingBuilding)
    }

    @Test
    fun parseWalkRoute_parsesPipeSeparatedCoordinates() {
        val target = CampusPoi(id = 1, title = "揽江楼", x = 13858f, y = 14266f, category = "002002")
        val route = CampusMapParser.parseWalkRoute(
            rawText = "21258,20000,13858|12126,13000,14266",
            fromLabel = "当前位置",
            toPoi = target,
        )
        assertNotNull(route)
        assertEquals(3, route!!.points.size)
        assertEquals(21258f, route.points[0].x, 0.01f)
        assertEquals(14266f, route.points[2].y, 0.01f)
        assertTrue(route.distanceMeters > 100)
    }

    @Test
    fun parseLngLatToPixel_rejectsOutOfCampusBounds() {
        val inside = CampusMapParser.parseLngLatToPixel("""{"x": 21258, "y": 12126}""")
        assertNotNull(inside)
        assertEquals(21258f, inside!!.x, 0.01f)

        val outside = CampusMapParser.parseLngLatToPixel("""{"x": -500, "y": 99999}""")
        assertNull(outside)
    }
}
