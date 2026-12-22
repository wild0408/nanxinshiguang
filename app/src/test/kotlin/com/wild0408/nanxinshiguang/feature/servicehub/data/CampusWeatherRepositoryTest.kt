package com.wild0408.nanxinshiguang.feature.servicehub.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CampusWeatherRepositoryTest {

    private class FakeWeatherApi(
        var snapshotToReturn: CampusWeatherSnapshot?,
    ) : CampusWeatherApi {
        var fetchCalls = 0
        override suspend fun fetchNuistWeather(): CampusWeatherSnapshot? {
            fetchCalls++
            return snapshotToReturn
        }
    }

    @Test
    fun parsesOpenMeteoJsonAndMapsWmoCodes() {
        val rawJson = """
            {
              "current": {
                "time": "2026-12-22T20:00",
                "temperature_2m": 3.1,
                "apparent_temperature": 0.4,
                "relative_humidity_2m": 69,
                "weather_code": 0,
                "wind_speed_10m": 2.3,
                "is_day": 0
              },
              "hourly": {
                "time": ["2026-12-22T19:00", "2026-12-22T20:00", "2026-12-22T21:00"],
                "temperature_2m": [4.0, 3.1, 2.2],
                "weather_code": [0, 0, 61],
                "precipitation_probability": [0, 5, 40],
                "is_day": [0, 0, 0]
              },
              "daily": {
                "time": ["2026-12-22", "2026-12-23"],
                "weather_code": [3, 61],
                "temperature_2m_max": [8.7, 10.0],
                "temperature_2m_min": [-1.4, 1.3],
                "precipitation_probability_max": [10, 65]
              }
            }
        """.trimIndent()

        val dto = OpenMeteoCampusWeatherApi.json.decodeFromString<OpenMeteoForecastResponse>(rawJson)
        val snap = assertNotNull(dto.toCampusWeatherSnapshot(fetchedAtMillis = 1_760_000_000_000L))

        assertEquals(3.1, snap.temperatureC, 0.01)
        assertEquals(0.4, snap.apparentTempC, 0.01)
        assertEquals(69, snap.humidityPercent)
        assertEquals(WeatherCondition.CLEAR_NIGHT, snap.condition)
        assertEquals(8.7, snap.todayMaxC, 0.01)
        assertEquals(-1.4, snap.todayMinC, 0.01)
        assertEquals(2, snap.hourly.size)
        assertEquals("20:00", snap.hourly[0].hourLabel)
        assertEquals(40, snap.hourly[1].precipProb)
        assertEquals(2, snap.daily.size)
        assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmoCode(61, true))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmoCode(95, true))
        assertEquals(WeatherCondition.SNOW, WeatherCondition.fromWmoCode(73, false))
    }

    @Test
    fun repositoryCachesToDiskAndRespectsTtl() = runBlocking {
        val tempDir = Files.createTempDirectory("campus_weather_repo_test").toFile()
        try {
            val dispatchers = object : AppDispatchers {
                override val io = Dispatchers.Unconfined
                override val default = Dispatchers.Unconfined
                override val main = Dispatchers.Unconfined
            }
            var now = 1_760_000_000_000L
            val initialSnap = CampusWeatherSnapshot(
                temperatureC = 14.5,
                apparentTempC = 13.0,
                humidityPercent = 58,
                windSpeedKmh = 9.0,
                windDirectionDeg = 90,
                pressureHpa = 1020.0,
                dewPointC = 5.0,
                weatherCode = 1,
                isDay = true,
                todayMaxC = 18.0,
                todayMinC = 9.0,
                todaySunriseIso = "2026-12-22T07:01",
                todaySunsetIso = "2026-12-22T17:04",
                todayUvIndexMax = 3.2,
                fetchedAtMillis = now,
            )
            val api = FakeWeatherApi(initialSnap)
            val repo = CampusWeatherRepository(api, tempDir.toOkioPath(), dispatchers).apply {
                clockMillis = { now }
            }

            // 首次加载无缓存 -> 触发拉取并落盘
            repo.ensureLoaded()
            assertEquals(1, api.fetchCalls)
            assertEquals(14.5, repo.state.value.snapshot?.temperatureC)

            // 新实例在 TTL 内读取磁盘缓存 -> 不重复请求网络
            val reloaded = CampusWeatherRepository(api, tempDir.toOkioPath(), dispatchers).apply {
                clockMillis = { now + 5 * 60 * 1000L }
            }
            reloaded.ensureLoaded()
            assertEquals(1, api.fetchCalls)
            assertEquals(14.5, reloaded.state.value.snapshot?.temperatureC)

            // 超过 TTL 后自动刷新
            now += WEATHER_CACHE_TTL_MS + 1_000L
            api.snapshotToReturn = initialSnap.copy(temperatureC = 16.0, fetchedAtMillis = now)
            reloaded.clockMillis = { now }
            reloaded.ensureLoaded()
            assertEquals(2, api.fetchCalls)
            assertEquals(16.0, reloaded.state.value.snapshot?.temperatureC)
            assertTrue(reloaded.state.value.errorMessage == null)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
