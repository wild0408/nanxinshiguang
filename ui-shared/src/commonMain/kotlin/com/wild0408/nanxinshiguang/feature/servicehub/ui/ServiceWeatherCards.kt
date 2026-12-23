package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.WeatherCondition
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_campus_short
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_cond_clear
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_cond_cloudy
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_cond_drizzle
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_cond_fog
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_cond_heavy_rain
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_cond_overcast
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_cond_rain
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_cond_snow
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_cond_thunder
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_feels_and_humidity
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_feels_compact
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_high_low_compact
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_high_low_format
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_humidity_compact
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_loading
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_now
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_rain_compact
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_strip_detail
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_tap_detail
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_tap_refresh
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_title
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_wind_compact
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

val WeatherSunAmber = Color(0xFFF09A20)
val WeatherNightIndigo = Color(0xFF5C6BC0)
val WeatherRainBlue = Color(0xFF2B8AE2)
val WeatherSnowCyan = Color(0xFF3DA7C7)
val WeatherCloudSlate = Color(0xFF6B7C93)
val WeatherThunderViolet = Color(0xFF7B5CE6)

fun weatherAccentColor(condition: WeatherCondition): Color = when (condition) {
    WeatherCondition.CLEAR_DAY,
    WeatherCondition.PARTLY_CLOUDY_DAY,
    -> WeatherSunAmber
    WeatherCondition.CLEAR_NIGHT,
    WeatherCondition.PARTLY_CLOUDY_NIGHT,
    -> WeatherNightIndigo
    WeatherCondition.DRIZZLE,
    WeatherCondition.RAIN,
    WeatherCondition.HEAVY_RAIN,
    -> WeatherRainBlue
    WeatherCondition.SNOW -> WeatherSnowCyan
    WeatherCondition.THUNDERSTORM -> WeatherThunderViolet
    WeatherCondition.OVERCAST,
    WeatherCondition.FOG,
    -> WeatherCloudSlate
}

@Composable
fun weatherConditionLabel(condition: WeatherCondition): String = when (condition) {
    WeatherCondition.CLEAR_DAY,
    WeatherCondition.CLEAR_NIGHT,
    -> stringResource(Res.string.service_weather_cond_clear)
    WeatherCondition.PARTLY_CLOUDY_DAY,
    WeatherCondition.PARTLY_CLOUDY_NIGHT,
    -> stringResource(Res.string.service_weather_cond_cloudy)
    WeatherCondition.OVERCAST -> stringResource(Res.string.service_weather_cond_overcast)
    WeatherCondition.FOG -> stringResource(Res.string.service_weather_cond_fog)
    WeatherCondition.DRIZZLE -> stringResource(Res.string.service_weather_cond_drizzle)
    WeatherCondition.RAIN -> stringResource(Res.string.service_weather_cond_rain)
    WeatherCondition.HEAVY_RAIN -> stringResource(Res.string.service_weather_cond_heavy_rain)
    WeatherCondition.SNOW -> stringResource(Res.string.service_weather_cond_snow)
    WeatherCondition.THUNDERSTORM -> stringResource(Res.string.service_weather_cond_thunder)
}

fun formatTemp(tempC: Double): String = "${tempC.roundToInt()}°"

@Composable
fun AnimatedTemperatureText(
    tempC: Double,
    fontSize: TextUnit,
    color: Color = NexioTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    val rounded = tempC.roundToInt()
    AnimatedContent(
        targetState = rounded,
        transitionSpec = {
            val rising = targetState >= initialState
            val enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { if (rising) it / 2 else -it / 2 },
            ) + fadeIn(tween(220))
            val exit = slideOutVertically(
                animationSpec = tween(160),
                targetOffsetY = { if (rising) -it / 2 else it / 2 },
            ) + fadeOut(tween(140))
            enter togetherWith exit
        },
        label = "tempTicker",
        modifier = modifier,
    ) { value ->
        NexioText(
            text = "${value}°",
            style = TextStyle(
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
fun WeatherBentoCard(
    span: ServiceCardSpan,
    weatherState: CampusWeatherState,
    animate: Boolean = true,
) {
    val snapshot = weatherState.snapshot
    val condition = snapshot?.condition ?: WeatherCondition.CLEAR_DAY
    val accent = weatherAccentColor(condition)
    val animClock = rememberWeatherAnimClock(enabled = animate, label = "bentoWeatherCard")

    Card(
        modifier = Modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {},
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            WeatherAtmosphereBackdrop(
                condition = condition,
                clockState = animClock,
                modifier = Modifier.fillMaxSize(),
            )

            if (snapshot == null) {
                WeatherLoadingOrEmptyContent(
                    span = span,
                    isRefreshing = weatherState.isRefreshing,
                    animClock = animClock,
                )
            } else {
                when (span) {
                    ServiceCardSpan.ONE_BY_ONE -> WeatherOneByOne(snapshot = snapshot, accent = accent, animClock = animClock)
                    ServiceCardSpan.TWO_BY_ONE -> WeatherTwoByOne(snapshot = snapshot, accent = accent, animClock = animClock)
                    ServiceCardSpan.TWO_BY_TWO -> WeatherTwoByTwo(snapshot = snapshot, accent = accent, animClock = animClock)
                    ServiceCardSpan.FOUR_BY_ONE -> WeatherFourByOne(snapshot = snapshot, accent = accent, animClock = animClock)
                    ServiceCardSpan.FOUR_BY_TWO,
                    ServiceCardSpan.FOUR_BY_THREE,
                    -> WeatherFourByTwo(snapshot = snapshot, accent = accent, animClock = animClock)
                }
            }
        }
    }
}

@Composable
private fun WeatherLoadingOrEmptyContent(
    span: ServiceCardSpan,
    isRefreshing: Boolean,
    animClock: State<Float>,
) {
    val label = if (isRefreshing) {
        stringResource(Res.string.service_weather_loading)
    } else {
        stringResource(Res.string.service_weather_tap_refresh)
    }
    if (span == ServiceCardSpan.ONE_BY_ONE) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            WeatherGlyph(condition = WeatherCondition.CLEAR_DAY, size = 24.dp, clockState = animClock)
            Spacer(modifier = Modifier.height(4.dp))
            NexioText(
                text = "--°",
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WeatherGlyph(condition = WeatherCondition.CLEAR_DAY, size = 28.dp, clockState = animClock)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                NexioText(
                    text = stringResource(Res.string.service_weather_title),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = label,
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WeatherOneByOne(
    snapshot: CampusWeatherSnapshot,
    accent: Color,
    animClock: State<Float>,
) {
    val condLabel = weatherConditionLabel(snapshot.condition)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 5.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        WeatherGlyph(condition = snapshot.condition, size = 24.dp, clockState = animClock)
        AnimatedTemperatureText(tempC = snapshot.temperatureC, fontSize = 17.sp)
        NexioText(
            text = condLabel,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = accent,
            maxLines = 1,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WeatherTwoByOne(
    snapshot: CampusWeatherSnapshot,
    accent: Color,
    animClock: State<Float>,
) {
    val condLabel = weatherConditionLabel(snapshot.condition)
    val rangeText = "${formatTemp(snapshot.todayMinC)}~${formatTemp(snapshot.todayMaxC)}"
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                WeatherGlyph(condition = snapshot.condition, size = 22.dp, clockState = animClock)
                NexioText(
                    text = stringResource(Res.string.service_weather_campus_short),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            AnimatedTemperatureText(tempC = snapshot.temperatureC, fontSize = 18.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = "$condLabel · $rangeText",
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 11.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (snapshot.todayPrecipProb >= 20) {
                Spacer(modifier = Modifier.width(4.dp))
                StatusPill(
                    text = stringResource(Res.string.service_weather_rain_compact, snapshot.todayPrecipProb),
                    color = WeatherRainBlue,
                )
            } else {
                Spacer(modifier = Modifier.width(4.dp))
                NexioText(
                    text = stringResource(Res.string.service_weather_feels_compact, formatTemp(snapshot.apparentTempC)),
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 10.5.sp,
                    color = accent,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun WeatherTwoByTwo(
    snapshot: CampusWeatherSnapshot,
    accent: Color,
    animClock: State<Float>,
) {
    val condLabel = weatherConditionLabel(snapshot.condition)
    val panelShape = remember { ContinuousRoundedRectangle(11.dp) }
    val panelBg = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                NexioText(
                    text = stringResource(Res.string.service_weather_campus_short),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                NexioText(
                    text = condLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                    maxLines = 1,
                )
            }
            WeatherGlyph(condition = snapshot.condition, size = 32.dp, clockState = animClock)
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            AnimatedTemperatureText(tempC = snapshot.temperatureC, fontSize = 32.sp)
            NexioText(
                text = stringResource(
                    Res.string.service_weather_high_low_format,
                    formatTemp(snapshot.todayMaxC),
                    formatTemp(snapshot.todayMinC),
                ),
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 11.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(panelShape)
                .background(panelBg)
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = stringResource(Res.string.service_weather_feels_compact, formatTemp(snapshot.apparentTempC)),
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 10.5.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
            NexioText(
                text = if (snapshot.todayPrecipProb >= 20) {
                    stringResource(Res.string.service_weather_rain_compact, snapshot.todayPrecipProb)
                } else {
                    stringResource(Res.string.service_weather_humidity_compact, snapshot.humidityPercent)
                },
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (snapshot.todayPrecipProb >= 20) WeatherRainBlue else NexioTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WeatherFourByOne(
    snapshot: CampusWeatherSnapshot,
    accent: Color,
    animClock: State<Float>,
) {
    val iconShape = remember { ContinuousRoundedRectangle(11.dp) }
    val condLabel = weatherConditionLabel(snapshot.condition)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(iconShape)
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            WeatherGlyph(condition = snapshot.condition, size = 28.dp, clockState = animClock)
        }

        AnimatedTemperatureText(tempC = snapshot.temperatureC, fontSize = 26.sp)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NexioText(
                    text = stringResource(Res.string.service_weather_campus_short),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                NexioText(
                    text = "· $condLabel",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NexioText(
                text = stringResource(
                    Res.string.service_weather_strip_detail,
                    formatTemp(snapshot.todayMaxC),
                    formatTemp(snapshot.todayMinC),
                    formatTemp(snapshot.apparentTempC),
                ),
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 11.5.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val pillText = if (snapshot.todayPrecipProb >= 20) {
            stringResource(Res.string.service_weather_rain_compact, snapshot.todayPrecipProb)
        } else {
            stringResource(Res.string.service_weather_humidity_compact, snapshot.humidityPercent)
        }
        StatusPill(
            text = pillText,
            color = if (snapshot.todayPrecipProb >= 20) WeatherRainBlue else accent,
        )
    }
}

@Composable
private fun WeatherFourByTwo(
    snapshot: CampusWeatherSnapshot,
    accent: Color,
    animClock: State<Float>,
) {
    val condLabel = weatherConditionLabel(snapshot.condition)
    val stripShape = remember { ContinuousRoundedRectangle(12.dp) }
    val stripBg = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f)
    val hourlySlice = remember(snapshot.hourly) { snapshot.hourly.take(5) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                WeatherGlyph(condition = snapshot.condition, size = 34.dp, clockState = animClock)
                AnimatedTemperatureText(tempC = snapshot.temperatureC, fontSize = 28.sp)
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    NexioText(
                        text = "${stringResource(Res.string.service_weather_campus_short)} · $condLabel",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    NexioText(
                        text = stringResource(
                            Res.string.service_weather_feels_and_humidity,
                            formatTemp(snapshot.apparentTempC),
                            snapshot.humidityPercent,
                        ),
                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                NexioText(
                    text = stringResource(
                        Res.string.service_weather_high_low_compact,
                        formatTemp(snapshot.todayMaxC),
                        formatTemp(snapshot.todayMinC),
                    ),
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                if (snapshot.todayPrecipProb >= 15) {
                    StatusPill(
                        text = stringResource(Res.string.service_weather_rain_compact, snapshot.todayPrecipProb),
                        color = WeatherRainBlue,
                    )
                } else {
                    NexioText(
                        text = stringResource(Res.string.service_weather_wind_compact, snapshot.windSpeedKmh.roundToInt()),
                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                        fontSize = 10.5.sp,
                        color = accent,
                        maxLines = 1,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(stripShape)
                .background(stripBg)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hourlySlice.isEmpty()) {
                NexioText(
                    text = stringResource(Res.string.service_weather_tap_detail),
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                hourlySlice.forEachIndexed { idx, point ->
                    val hourCond = WeatherCondition.fromWmoCode(point.weatherCode, point.isDay)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        NexioText(
                            text = if (idx == 0) stringResource(Res.string.service_weather_now) else point.hourLabel,
                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                            fontSize = 10.5.sp,
                            fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (idx == 0) accent else NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                        )
                        WeatherGlyph(
                            condition = hourCond,
                            size = 18.dp,
                            clockState = if (idx == 0) animClock else null,
                        )
                        NexioText(
                            text = formatTemp(point.temperatureC),
                            style = TextStyle(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
