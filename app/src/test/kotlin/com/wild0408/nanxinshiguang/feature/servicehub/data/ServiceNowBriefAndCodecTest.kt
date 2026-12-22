package com.wild0408.nanxinshiguang.feature.servicehub.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ServiceNowBriefAndCodecTest {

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
