package com.wild0408.nanxinshiguang.feature.servicehub.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.min

/** 南京信息工程大学（校本部 / 盘城）坐标 */
internal const val NUIST_WEATHER_LAT = 32.205
internal const val NUIST_WEATHER_LNG = 118.712

@Serializable
internal data class OpenMeteoCurrentDto(
    val time: String = "",
    @SerialName("temperature_2m") val temperatureC: Double? = null,
    @SerialName("apparent_temperature") val apparentTempC: Double? = null,
    @SerialName("relative_humidity_2m") val humidityPercent: Int? = null,
    @SerialName("weather_code") val weatherCode: Int? = null,
    @SerialName("wind_speed_10m") val windSpeedKmh: Double? = null,
    @SerialName("wind_direction_10m") val windDirectionDeg: Int? = null,
    @SerialName("pressure_msl") val pressureHpa: Double? = null,
    @SerialName("dew_point_2m") val dewPointC: Double? = null,
    @SerialName("is_day") val isDay: Int? = null,
)

@Serializable
internal data class OpenMeteoHourlyDto(
    val time: List<String> = emptyList(),
    @SerialName("temperature_2m") val temperatureC: List<Double> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
    @SerialName("precipitation_probability") val precipProb: List<Int?> = emptyList(),
    @SerialName("is_day") val isDay: List<Int?> = emptyList(),
)

@Serializable
internal data class OpenMeteoDailyDto(
    val time: List<String> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList(),
    @SerialName("temperature_2m_max") val maxTempC: List<Double> = emptyList(),
    @SerialName("temperature_2m_min") val minTempC: List<Double> = emptyList(),
    @SerialName("precipitation_probability_max") val precipProbMax: List<Int?> = emptyList(),
    val sunrise: List<String> = emptyList(),
    val sunset: List<String> = emptyList(),
    @SerialName("uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
)

@Serializable
internal data class OpenMeteoForecastResponse(
    val current: OpenMeteoCurrentDto? = null,
    val hourly: OpenMeteoHourlyDto? = null,
    val daily: OpenMeteoDailyDto? = null,
)

@Serializable
internal data class RainViewerFrameDto(
    val time: Long = 0L,
    val path: String = "",
)

@Serializable
internal data class RainViewerRadarDto(
    val past: List<RainViewerFrameDto> = emptyList(),
    val nowcast: List<RainViewerFrameDto> = emptyList(),
)

@Serializable
internal data class RainViewerMapsResponse(
    val host: String = "https://tilecache.rainviewer.com",
    val radar: RainViewerRadarDto? = null,
)

internal fun OpenMeteoForecastResponse.toCampusWeatherSnapshot(
    fetchedAtMillis: Long,
): CampusWeatherSnapshot? {
    val cur = current ?: return null
    val curTemp = cur.temperatureC ?: return null

    val dailyList = buildList {
        val d = daily
        if (d != null) {
            val count = min(
                min(d.time.size, d.weatherCode.size),
                min(d.maxTempC.size, d.minTempC.size),
            )
            for (i in 0 until count) {
                add(
                    DailyWeatherForecast(
                        dateIso = d.time[i],
                        weatherCode = d.weatherCode[i],
                        maxTempC = d.maxTempC[i],
                        minTempC = d.minTempC[i],
                        precipProbMax = (d.precipProbMax.getOrNull(i) ?: 0).coerceIn(0, 100),
                        sunriseIso = d.sunrise.getOrNull(i).orEmpty(),
                        sunsetIso = d.sunset.getOrNull(i).orEmpty(),
                        uvIndexMax = (d.uvIndexMax.getOrNull(i) ?: 0.0).coerceAtLeast(0.0),
                    ),
                )
            }
        }
    }

    val curTimePrefix = cur.time.take(13) // YYYY-MM-DDTHH
    val hourlyList = buildList {
        val h = hourly
        if (h != null) {
            val count = min(min(h.time.size, h.temperatureC.size), h.weatherCode.size)
            val startIdx = if (curTimePrefix.length == 13) {
                h.time.indexOfFirst { it.take(13) >= curTimePrefix }.coerceAtLeast(0)
            } else {
                0
            }
            val endIdx = min(count, startIdx + 12)
            for (i in startIdx until endIdx) {
                val rawTime = h.time[i]
                val hourPart = rawTime.substringAfter('T', rawTime).take(5)
                add(
                    HourlyWeatherPoint(
                        timeIso = rawTime,
                        hourLabel = hourPart,
                        temperatureC = h.temperatureC[i],
                        weatherCode = h.weatherCode[i],
                        precipProb = (h.precipProb.getOrNull(i) ?: 0).coerceIn(0, 100),
                        isDay = (h.isDay.getOrNull(i) ?: 1) != 0,
                    ),
                )
            }
        }
    }

    val todayDaily = dailyList.firstOrNull()
    val todayMax = todayDaily?.maxTempC ?: hourlyList.maxOfOrNull { it.temperatureC } ?: curTemp
    val todayMin = todayDaily?.minTempC ?: hourlyList.minOfOrNull { it.temperatureC } ?: curTemp
    val todayPrecip = todayDaily?.precipProbMax ?: hourlyList.take(6).maxOfOrNull { it.precipProb } ?: 0

    return CampusWeatherSnapshot(
        temperatureC = curTemp,
        apparentTempC = cur.apparentTempC ?: curTemp,
        humidityPercent = (cur.humidityPercent ?: 0).coerceIn(0, 100),
        windSpeedKmh = (cur.windSpeedKmh ?: 0.0).coerceAtLeast(0.0),
        windDirectionDeg = ((cur.windDirectionDeg ?: 0) % 360 + 360) % 360,
        pressureHpa = (cur.pressureHpa ?: 0.0).coerceAtLeast(0.0),
        dewPointC = cur.dewPointC ?: curTemp,
        weatherCode = cur.weatherCode ?: 0,
        isDay = (cur.isDay ?: 1) != 0,
        todayMaxC = todayMax,
        todayMinC = todayMin,
        todayPrecipProb = todayPrecip,
        todaySunriseIso = todayDaily?.sunriseIso.orEmpty(),
        todaySunsetIso = todayDaily?.sunsetIso.orEmpty(),
        todayUvIndexMax = todayDaily?.uvIndexMax ?: 0.0,
        hourly = hourlyList,
        daily = dailyList,
        fetchedAtMillis = fetchedAtMillis,
    )
}

internal fun RainViewerMapsResponse.toRadarSnapshot(fetchedAtMillis: Long): RainRadarSnapshot? {
    val r = radar ?: return null
    val pastFrames = r.past
        .filter { it.path.isNotBlank() && it.time > 0L }
        .takeLast(6)
        .map { RainRadarFrame(timeEpochSec = it.time, path = it.path, isForecast = false) }
    val forecastFrames = r.nowcast
        .filter { it.path.isNotBlank() && it.time > 0L }
        .take(3)
        .map { RainRadarFrame(timeEpochSec = it.time, path = it.path, isForecast = true) }
    val all = pastFrames + forecastFrames
    if (all.isEmpty()) return null
    return RainRadarSnapshot(
        host = host.trimEnd('/'),
        frames = all,
        fetchedAtMillis = fetchedAtMillis,
    )
}

interface CampusWeatherApi {
    suspend fun fetchNuistWeather(): CampusWeatherSnapshot?
    suspend fun fetchRainRadar(): RainRadarSnapshot? = null
    suspend fun fetchTileBytes(url: String): ByteArray? = null
}

class OpenMeteoCampusWeatherApi(
    private val client: HttpClient,
) : CampusWeatherApi {

    override suspend fun fetchNuistWeather(): CampusWeatherSnapshot? {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$NUIST_WEATHER_LAT&longitude=$NUIST_WEATHER_LNG" +
            "&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m,wind_direction_10m,pressure_msl,dew_point_2m,is_day" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset,uv_index_max" +
            "&timezone=Asia%2FShanghai&forecast_days=4"
        val response: OpenMeteoForecastResponse = client.get(url).body()
        return response.toCampusWeatherSnapshot(fetchedAtMillis = System.currentTimeMillis())
    }

    override suspend fun fetchRainRadar(): RainRadarSnapshot? {
        val response: RainViewerMapsResponse = client.get("https://api.rainviewer.com/public/weather-maps.json").body()
        return response.toRadarSnapshot(fetchedAtMillis = System.currentTimeMillis())
    }

    override suspend fun fetchTileBytes(url: String): ByteArray? {
        val resp = client.get(url)
        return if (resp.status.isSuccess()) resp.readRawBytes() else null
    }

    companion object {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    }
}

fun createCampusWeatherApi(): CampusWeatherApi = OpenMeteoCampusWeatherApi(
    HttpClientFactory.createDirectClient(
        connectTimeoutMs = 10_000L,
        requestTimeoutMs = 15_000L,
        socketTimeoutMs = 15_000L,
        installJson = true,
        json = OpenMeteoCampusWeatherApi.json,
    ),
)
