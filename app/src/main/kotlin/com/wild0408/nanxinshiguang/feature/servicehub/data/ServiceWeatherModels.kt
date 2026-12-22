package com.wild0408.nanxinshiguang.feature.servicehub.data

import kotlinx.serialization.Serializable

/**
 * WMO 气象代码归一化后的校园天气状况。
 */
enum class WeatherCondition {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY_DAY,
    PARTLY_CLOUDY_NIGHT,
    OVERCAST,
    FOG,
    DRIZZLE,
    RAIN,
    HEAVY_RAIN,
    SNOW,
    THUNDERSTORM,
    ;

    val isRainy: Boolean
        get() = this == DRIZZLE || this == RAIN || this == HEAVY_RAIN || this == THUNDERSTORM

    companion object {
        fun fromWmoCode(code: Int, isDay: Boolean = true): WeatherCondition = when (code) {
            0 -> if (isDay) CLEAR_DAY else CLEAR_NIGHT
            1, 2 -> if (isDay) PARTLY_CLOUDY_DAY else PARTLY_CLOUDY_NIGHT
            3 -> OVERCAST
            45, 48 -> FOG
            51, 53, 55, 56, 57 -> DRIZZLE
            61, 63, 66, 80, 81 -> RAIN
            65, 67, 82 -> HEAVY_RAIN
            71, 73, 75, 77, 85, 86 -> SNOW
            95, 96, 99 -> THUNDERSTORM
            else -> if (isDay) PARTLY_CLOUDY_DAY else PARTLY_CLOUDY_NIGHT
        }
    }
}

@Serializable
data class HourlyWeatherPoint(
    val timeIso: String,
    val hourLabel: String,
    val temperatureC: Double,
    val weatherCode: Int,
    val precipProb: Int = 0,
    val isDay: Boolean = true,
)

@Serializable
data class DailyWeatherForecast(
    val dateIso: String,
    val weatherCode: Int,
    val maxTempC: Double,
    val minTempC: Double,
    val precipProbMax: Int = 0,
    val sunriseIso: String = "",
    val sunsetIso: String = "",
    val uvIndexMax: Double = 0.0,
)

@Serializable
data class CampusWeatherSnapshot(
    val temperatureC: Double,
    val apparentTempC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val windDirectionDeg: Int = 0,
    val pressureHpa: Double = 0.0,
    val dewPointC: Double = 0.0,
    val weatherCode: Int,
    val isDay: Boolean,
    val todayMaxC: Double,
    val todayMinC: Double,
    val todayPrecipProb: Int = 0,
    val todaySunriseIso: String = "",
    val todaySunsetIso: String = "",
    val todayUvIndexMax: Double = 0.0,
    val hourly: List<HourlyWeatherPoint> = emptyList(),
    val daily: List<DailyWeatherForecast> = emptyList(),
    val fetchedAtMillis: Long = 0L,
) {
    val condition: WeatherCondition
        get() = WeatherCondition.fromWmoCode(weatherCode, isDay)
}

data class RainRadarFrame(
    val timeEpochSec: Long,
    val path: String,
    val isForecast: Boolean = false,
)

data class RainRadarSnapshot(
    val host: String,
    val frames: List<RainRadarFrame>,
    val fetchedAtMillis: Long,
)

data class CampusWeatherState(
    val snapshot: CampusWeatherSnapshot? = null,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val radarSnapshot: RainRadarSnapshot? = null,
    val radarLoading: Boolean = false,
)
