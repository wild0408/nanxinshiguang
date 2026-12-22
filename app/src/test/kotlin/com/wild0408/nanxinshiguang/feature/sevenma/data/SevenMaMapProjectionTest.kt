package com.wild0408.nanxinshiguang.feature.sevenma.data

import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SevenMaMapProjectionTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `wgs84ToPixel matches official map nuist langlat2xy within 1 pixel`() {
        // 实测 map.nuist.edu.cn/langlat2xy 的校本部多点真值
        val samples = listOf(
            Triple(118.702, 32.198, 11160f to 13494f),
            Triple(118.722, 32.198, 24981f to 5617f),
            Triple(118.702, 32.212, 22835f to 19664f),
            Triple(118.722, 32.212, 36656f to 11787f),
            Triple(118.711836, 32.206093, 24706f to 13187f),
            Triple(118.708353, 32.203770, 20362f to 13535f),
            Triple(118.718964, 32.208398, 31554f to 11395f),
            Triple(118.711087, 32.204076, 22507f to 12593f),
        )
        for ((lng, lat, expected) in samples) {
            val pt = CampusMapProjection.wgs84ToPixel(lng, lat)
            assertNotNull("Expected point inside campus for ($lng, $lat)", pt)
            assertEquals("x mismatch for ($lng, $lat)", expected.first, pt!!.x, 1.0f)
            assertEquals("y mismatch for ($lng, $lat)", expected.second, pt.y, 1.0f)

            val (roundLng, roundLat) = CampusMapProjection.pixelToWgs84(pt.x, pt.y)
            assertEquals(lng, roundLng, 1e-6)
            assertEquals(lat, roundLat, 1e-6)
        }
    }

    @Test
    fun `gcj02ToCampusMap and campusMapToGcj02 round trip accurately inside NUIST`() {
        val (gcjLng, gcjLat) = SevenMaSigner.wgs84ToGcj02(118.711836, 32.206093)
        val pt = SevenMaMapProjection.gcj02ToCampusMap(gcjLng, gcjLat)
        assertNotNull(pt)
        assertEquals(24706f, pt!!.x, 15f)
        assertEquals(13187f, pt.y, 15f)

        val (backLng, backLat) = SevenMaMapProjection.campusMapToGcj02(pt.x, pt.y)
        assertEquals(gcjLng, backLng, 1e-4)
        assertEquals(gcjLat, backLat, 1e-4)
    }

    @Test
    fun `isValidCoordinate and out-of-campus coordinates are rejected safely`() {
        assertFalse(SevenMaMapProjection.isValidCoordinate(0.0, 0.0))
        assertFalse(SevenMaMapProjection.isValidCoordinate(181.0, 32.0))
        assertFalse(SevenMaMapProjection.isValidCoordinate(118.7, -91.0))
        assertTrue(SevenMaMapProjection.isValidCoordinate(118.713566, 32.204628))

        assertNull(SevenMaMapProjection.gcj02ToCampusMap(0.0, 0.0))
        assertNull(CampusMapProjection.wgs84ToPixel(116.397, 39.908)) // Beijing outside NUIST bounds
    }

    @Test
    fun `parseSurroundingCars keeps invalid zero coords unshifted and supports fallback keys`() {
        val payload = json.parseToJsonElement(
            """
            {
              "cars": [
                {
                  "car_id": 101,
                  "car_number": "7001234",
                  "lng": 118.7082,
                  "lat": 32.2065,
                  "car_model_id": 2,
                  "electric": "82",
                  "remainMileage": "24.5"
                },
                {
                  "id": 102,
                  "number": "7009999",
                  "longitude": 0,
                  "latitude": 0,
                  "car_type": 1
                }
              ]
            }
            """.trimIndent(),
        )
        val cars = SevenMaResponseParser.parseSurroundingCars(
            data = payload,
            convertWgs84ToGcj02 = true,
        )
        assertEquals(2, cars.size)

        val first = cars[0]
        assertEquals(101L, first.id)
        assertEquals("7001234", first.number)
        assertEquals(2, first.carmodelId)
        assertEquals("82", first.electricity)
        assertEquals("24.5", first.mileage)
        assertTrue(abs(first.longitude - 118.7082) > 0.001)
        assertTrue(abs(first.latitude - 32.2065) > 0.0005)

        val broken = cars[1]
        assertEquals(0.0, broken.longitude, 0.0)
        assertEquals(0.0, broken.latitude, 0.0)
        assertEquals(1, broken.carmodelId)
    }

    @Test
    fun `batteryPercentOrNull and isLowBatteryEbike filter low battery ebikes safely`() {
        val lowEbike = SevenMaSurroundingCar(id = 1, carmodelId = 2, electricity = "18%")
        val okEbike = SevenMaSurroundingCar(id = 2, carmodelId = 2, electricity = "30")
        val unknownEbike = SevenMaSurroundingCar(id = 3, carmodelId = 2, electricity = "")
        val bicycle = SevenMaSurroundingCar(id = 4, carmodelId = 1, electricity = "5")

        assertEquals(18, lowEbike.batteryPercentOrNull())
        assertTrue(lowEbike.isLowBatteryEbike())

        assertEquals(30, okEbike.batteryPercentOrNull())
        assertFalse(okEbike.isLowBatteryEbike())

        assertNull(unknownEbike.batteryPercentOrNull())
        assertFalse(unknownEbike.isLowBatteryEbike())

        assertFalse(bicycle.isLowBatteryEbike())
    }
}
