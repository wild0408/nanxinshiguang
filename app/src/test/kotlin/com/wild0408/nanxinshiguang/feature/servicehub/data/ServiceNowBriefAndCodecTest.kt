package com.wild0408.nanxinshiguang.feature.servicehub.data

import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcelSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServiceNowBriefAndCodecTest {

    @Test
    fun preClassWithRainRecommendsCampusBusAndUmbrella() {
        val weather = CampusWeatherSnapshot(
            temperatureC = 14.0,
            apparentTempC = 12.0,
            humidityPercent = 82,
            windSpeedKmh = 10.0,
            weatherCode = 61,
            isDay = true,
            todayMaxC = 17.0,
            todayMinC = 10.0,
            todayPrecipProb = 70,
            hourly = listOf(
                HourlyWeatherPoint("2026-12-22T09:00", "09:00", 14.0, 61, precipProb = 65),
            ),
        )
        val brief = ServiceNowBriefEngine.compute(
            NowBriefInput(
                nowMinuteOfDay = 9 * 60 + 30,
                todayCourses = listOf(
                    NowCourseSlot("高等数学", "学科楼 201", 10 * 60, 11 * 60 + 35, "10:00", "11:35"),
                ),
                tomorrowCourses = emptyList(),
                weather = weather,
                pendingParcels = emptyList(),
                sevenMaRiding = false,
                sevenMaRidingCar = null,
                sevenMaUnpaidAmount = null,
                electricityBalance = 50.0,
            ),
        )

        assertEquals(NowBriefTone.RAIN_ALERT, brief.tone)
        assertEquals(NowActionTarget.CAMPUS_MAP_LOCATION, brief.primaryAction.target)
        assertEquals("学科楼 201", brief.primaryAction.locationQuery)
        assertEquals(NowActionTarget.BUS_MAP, brief.secondaryAction?.target)
    }

    @Test
    fun afterClassHighlightsPendingExpressParcels() {
        val parcel = ExpressParcel(
            id = "p1",
            pickupCode = "213-1-7599",
            station = "南信大气象谷驿站",
            carrier = "圆通快递",
            rawSms = "",
            receivedAtMillis = 1_760_000_000_000L,
            source = ExpressParcelSource.SMS,
        )
        val brief = ServiceNowBriefEngine.compute(
            NowBriefInput(
                nowMinuteOfDay = 18 * 60,
                todayCourses = listOf(
                    NowCourseSlot("大学物理", "尚贤楼 302", 8 * 60, 9 * 60 + 35, "08:00", "09:35"),
                ),
                tomorrowCourses = emptyList(),
                weather = null,
                pendingParcels = listOf(parcel),
                sevenMaRiding = false,
                sevenMaRidingCar = null,
                sevenMaUnpaidAmount = null,
                electricityBalance = 35.0,
            ),
        )

        assertEquals(NowBriefTone.EXPRESS, brief.tone)
        assertTrue(brief.headline.contains("213-1-7599"))
        assertEquals(NowActionTarget.EXPRESS_DELIVERY, brief.primaryAction.target)
        assertEquals("南信大气象谷驿站", brief.secondaryAction?.locationQuery)
    }

    @Test
    fun layoutCodecRoundTripsCustomSectionsAndAllPresets() {
        val customLayout = listOf(
            ServiceLayoutItem(ServiceCardType.WEATHER.name, ServiceCardType.WEATHER, ServiceCardSpan.FOUR_BY_TWO),
            ServiceLayoutItem(ServiceCardType.NOW_ACTION.name, ServiceCardType.NOW_ACTION, ServiceCardSpan.FOUR_BY_ONE),
            ServiceLayoutItem("sec_custom", ServiceCardType.SECTION_HEADER, ServiceCardSpan.FOUR_BY_ONE, customTitle = "每天必看"),
            ServiceLayoutItem("sec_acad", ServiceCardType.SECTION_HEADER, ServiceCardSpan.FOUR_BY_ONE, sectionPresetKey = ServiceSectionPresets.ACADEMIC),
            ServiceLayoutItem(ServiceCardType.EXPRESS.name, ServiceCardType.EXPRESS, ServiceCardSpan.TWO_BY_TWO),
        )
        val encoded = ServiceLayoutCodec.encode(customLayout)
        assertTrue(encoded.startsWith("NXSG1:"))

        val decoded = assertNotNull(ServiceLayoutCodec.decode(encoded))
        assertEquals(customLayout.size, decoded.size)
        assertEquals(ServiceCardType.WEATHER, decoded[0].type)
        assertEquals(ServiceCardSpan.FOUR_BY_TWO, decoded[0].span)
        assertEquals("每天必看", decoded[2].customTitle)
        assertEquals(ServiceSectionPresets.ACADEMIC, decoded[3].sectionPresetKey)
        assertEquals(ServiceCardSpan.TWO_BY_TWO, decoded[4].span)

        assertNull(ServiceLayoutCodec.decode("INVALID_CODE"))

        // 验证全部 4 套官方预设均可正常排布
        ServiceLayoutPreset.entries.forEach { preset ->
            val items = ServiceLayoutConfig.presetItems(preset)
            assertTrue(items.isNotEmpty())
            val placement = ServiceLayoutEngine.place(items, columns = 4)
            assertEquals(items.size, placement.items.size)
        }
    }

    @Test
    fun parsesRainViewerFramesCorrectly() {
        val raw = """
            {
              "host": "https://tilecache.rainviewer.com",
              "radar": {
                "past": [
                  {"time": 1700000000, "path": "/v2/radar/a"},
                  {"time": 1700000600, "path": "/v2/radar/b"}
                ],
                "nowcast": [
                  {"time": 1700001200, "path": "/v2/radar/c"}
                ]
              }
            }
        """.trimIndent()
        val dto = OpenMeteoCampusWeatherApi.json.decodeFromString<RainViewerMapsResponse>(raw)
        val snap = assertNotNull(dto.toRadarSnapshot(fetchedAtMillis = 123456L))
        assertEquals(3, snap.frames.size)
        assertEquals(false, snap.frames[0].isForecast)
        assertEquals(true, snap.frames[2].isForecast)
    }
}
