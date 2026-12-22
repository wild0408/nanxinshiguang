package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.WeatherCondition
import kotlinx.coroutines.delay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun ServiceWeatherDetailSheet(
    show: Boolean,
    weatherState: CampusWeatherState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onEnsureRadarLoaded: () -> Unit,
    onFetchRadarTileBytes: suspend (String) -> ByteArray?,
) {
    LaunchedEffect(show) {
        if (show) {
            onEnsureRadarLoaded()
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // 刷新按钮连续旋转动效（仅在刷新中运行，在 graphicsLayer 读取零重组）
    val idleSpin = remember { mutableFloatStateOf(0f) }
    val refreshSpinState: State<Float> = if (show && weatherState.isRefreshing) {
        val spinTransition = rememberInfiniteTransition(label = "weatherRefreshSpin")
        spinTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "weatherRefreshAngle",
        )
    } else {
        idleSpin
    }

    BlurBottomSheet(
        show = show,
        title = stringResource(R.string.service_weather_title),
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = stringResource(R.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
        endAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onRefresh,
                    backdrop = backdrop,
                    icon = NexioIcons.Refresh,
                    contentDescription = stringResource(R.string.service_weather_refresh_a11y),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier
                        .padding(end = 16.dp)
                        .graphicsLayer {
                            rotationZ = refreshSpinState.value
                        },
                )
            }
        },
    ) {
        if (!show) return@BlurBottomSheet
        val expanded = LocalBlurBottomSheetContentExpanded.current
        val snapshot = weatherState.snapshot
        val detailClock = rememberWeatherAnimClock(label = "weatherDetailSheet")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (expanded) Modifier.fillMaxHeight() else Modifier)
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))

            if (snapshot == null) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WeatherGlyph(
                            condition = WeatherCondition.CLEAR_DAY,
                            size = 44.dp,
                            clockState = detailClock,
                        )
                        NexioText(
                            text = if (weatherState.isRefreshing) {
                                stringResource(R.string.service_weather_loading)
                            } else {
                                weatherState.errorMessage ?: stringResource(R.string.service_weather_tap_refresh)
                            },
                            fontSize = 13.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            } else {
                WeatherDetailHeroCard(
                    snapshot = snapshot,
                    isRefreshing = weatherState.isRefreshing,
                    animClock = detailClock,
                )

                // 南京 / 南信大实时降水雷达云图动画
                RainRadarMapCard(
                    radarSnapshot = weatherState.radarSnapshot,
                    isLoading = weatherState.radarLoading,
                    animClock = detailClock,
                    onFetchTileBytes = onFetchRadarTileBytes,
                )

                if (snapshot.hourly.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallTitle(text = stringResource(R.string.service_weather_section_hourly))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(snapshot.hourly) { idx, point ->
                                    val cond = WeatherCondition.fromWmoCode(point.weatherCode, point.isDay)
                                    val accent = weatherAccentColor(cond)
                                    Column(
                                        modifier = Modifier.width(50.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        NexioText(
                                            text = if (idx == 0) stringResource(R.string.service_weather_now) else point.hourLabel,
                                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                            fontSize = 11.5.sp,
                                            fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (idx == 0) accent else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        WeatherGlyph(
                                            condition = cond,
                                            size = 24.dp,
                                            clockState = if (idx == 0) detailClock else null,
                                        )
                                        NexioText(
                                            text = formatTemp(point.temperatureC),
                                            style = TextStyle(
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = TabularNumberFontFeature,
                                            ),
                                            color = NexioTheme.colorScheme.onSurface,
                                        )
                                        NexioText(
                                            text = if (point.precipProb >= 15) "${point.precipProb}%" else " ",
                                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                            fontSize = 10.sp,
                                            color = WeatherRainBlue,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (snapshot.daily.isNotEmpty()) {
                    val globalMin = snapshot.daily.minOf { it.minTempC }
                    val globalMax = snapshot.daily.maxOf { it.maxTempC }
                    val totalRange = (globalMax - globalMin).coerceAtLeast(1.0)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallTitle(text = stringResource(R.string.service_weather_section_daily))
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                snapshot.daily.forEachIndexed { idx, day ->
                                    val cond = WeatherCondition.fromWmoCode(day.weatherCode, true)
                                    val startFrac = ((day.minTempC - globalMin) / totalRange).toFloat().coerceIn(0f, 0.9f)
                                    val endFrac = ((day.maxTempC - globalMin) / totalRange).toFloat().coerceIn(startFrac + 0.1f, 1f)
                                    val dayLabel = formatForecastDayLabel(idx, day.dateIso)

                                    // 错峰弹性展开温度区间条
                                    val barReveal = remember(day.dateIso) { Animatable(0f) }
                                    LaunchedEffect(day.dateIso) {
                                        delay(idx * 65L)
                                        barReveal.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(dampingRatio = 0.78f, stiffness = 280f),
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        NexioText(
                                            text = dayLabel,
                                            fontSize = 13.5.sp,
                                            fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Medium,
                                            color = NexioTheme.colorScheme.onSurface,
                                            modifier = Modifier.width(54.dp),
                                        )
                                        WeatherGlyph(
                                            condition = cond,
                                            size = 22.dp,
                                            clockState = if (idx == 0) detailClock else null,
                                        )
                                        NexioText(
                                            text = weatherConditionLabel(cond),
                                            fontSize = 12.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.width(46.dp),
                                        )
                                        NexioText(
                                            text = formatTemp(day.minTempC),
                                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                            fontSize = 12.5.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            modifier = Modifier.width(30.dp),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(NexioTheme.colorScheme.secondaryContainer),
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                                                if (startFrac > 0.001f) {
                                                    Spacer(modifier = Modifier.weight(startFrac))
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .weight((endFrac - startFrac).coerceAtLeast(0.08f))
                                                        .fillMaxHeight()
                                                        .graphicsLayer {
                                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                                            scaleX = barReveal.value
                                                        }
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(
                                                            Brush.horizontalGradient(
                                                                listOf(WeatherRainBlue, WeatherSunAmber),
                                                            ),
                                                        ),
                                                )
                                                if (1f - endFrac > 0.001f) {
                                                    Spacer(modifier = Modifier.weight(1f - endFrac))
                                                }
                                            }
                                        }
                                        NexioText(
                                            text = formatTemp(day.maxTempC),
                                            style = TextStyle(
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = TabularNumberFontFeature,
                                            ),
                                            color = NexioTheme.colorScheme.onSurface,
                                            modifier = Modifier.width(30.dp),
                                        )
                                    }
                                    if (idx < snapshot.daily.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(0.5.dp)
                                                .background(NexioTheme.colorScheme.outline.copy(alpha = 0.16f)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 日出日落动态太阳弧线 + 南信大气象观测站专业面板
                SunriseSunsetArcCard(snapshot = snapshot)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallTitle(text = stringResource(R.string.service_weather_section_pro))
                    CampusMetStationGrid(snapshot = snapshot)
                }

                NexioText(
                    text = stringResource(R.string.service_weather_data_source_hint),
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun WeatherDetailHeroCard(
    snapshot: CampusWeatherSnapshot,
    isRefreshing: Boolean,
    animClock: State<Float>,
) {
    val accent = weatherAccentColor(snapshot.condition)
    val condLabel = weatherConditionLabel(snapshot.condition)
    val updatedText = remember(snapshot.fetchedAtMillis, isRefreshing) {
        if (snapshot.fetchedAtMillis <= 0L) ""
        else SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(snapshot.fetchedAtMillis))
    }
    val tipText = when {
        snapshot.condition.isRainy || snapshot.todayPrecipProb >= 40 ->
            stringResource(R.string.service_weather_tip_rain)
        snapshot.apparentTempC <= 5.0 ->
            stringResource(R.string.service_weather_tip_cold)
        snapshot.windSpeedKmh >= 24.0 ->
            stringResource(R.string.service_weather_tip_wind)
        snapshot.apparentTempC >= 30.0 ->
            stringResource(R.string.service_weather_tip_hot)
        else ->
            stringResource(R.string.service_weather_tip_pleasant)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            WeatherAtmosphereBackdrop(
                condition = snapshot.condition,
                clockState = animClock,
                intensity = 1.15f,
                modifier = Modifier.matchParentSize(),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = stringResource(R.string.service_weather_campus_full),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = if (isRefreshing) {
                                stringResource(R.string.service_weather_loading)
                            } else if (updatedText.isNotBlank()) {
                                stringResource(R.string.service_weather_updated_at, updatedText)
                            } else {
                                condLabel
                            },
                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                            fontSize = 11.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    WeatherGlyph(
                        condition = snapshot.condition,
                        size = 48.dp,
                        clockState = animClock,
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnimatedTemperatureText(tempC = snapshot.temperatureC, fontSize = 44.sp)
                    Column(
                        modifier = Modifier.padding(bottom = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        NexioText(
                            text = condLabel,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                        )
                        NexioText(
                            text = stringResource(
                                R.string.service_weather_high_low_format,
                                formatTemp(snapshot.todayMaxC),
                                formatTemp(snapshot.todayMinC),
                            ),
                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WeatherMetricMiniBox(
                        label = stringResource(R.string.service_weather_metric_feels),
                        value = formatTemp(snapshot.apparentTempC),
                        modifier = Modifier.weight(1f),
                    )
                    WeatherMetricMiniBox(
                        label = stringResource(R.string.service_weather_metric_humidity),
                        value = "${snapshot.humidityPercent}%",
                        modifier = Modifier.weight(1f),
                    )
                    WeatherMetricMiniBox(
                        label = stringResource(R.string.service_weather_metric_wind),
                        value = "${snapshot.windSpeedKmh.roundToInt()} km/h",
                        modifier = Modifier.weight(1f),
                    )
                    WeatherMetricMiniBox(
                        label = stringResource(R.string.service_weather_metric_rain),
                        value = "${snapshot.todayPrecipProb}%",
                        modifier = Modifier.weight(1f),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ContinuousRoundedRectangle(11.dp))
                        .background(accent.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    NexioText(
                        text = tipText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherMetricMiniBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(ContinuousRoundedRectangle(11.dp))
            .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = label,
            fontSize = 10.5.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
        NexioText(
            text = value,
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = NexioTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun formatForecastDayLabel(index: Int, dateIso: String): String {
    if (index == 0) return stringResource(R.string.service_day_today)
    if (index == 1) return stringResource(R.string.service_day_tomorrow)
    val parsed = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull() ?: return dateIso.takeLast(5)
    return when (parsed.dayOfWeek) {
        DayOfWeek.MONDAY -> stringResource(R.string.service_weather_dow_mon)
        DayOfWeek.TUESDAY -> stringResource(R.string.service_weather_dow_tue)
        DayOfWeek.WEDNESDAY -> stringResource(R.string.service_weather_dow_wed)
        DayOfWeek.THURSDAY -> stringResource(R.string.service_weather_dow_thu)
        DayOfWeek.FRIDAY -> stringResource(R.string.service_weather_dow_fri)
        DayOfWeek.SATURDAY -> stringResource(R.string.service_weather_dow_sat)
        DayOfWeek.SUNDAY -> stringResource(R.string.service_weather_dow_sun)
    }
}
