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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformTopSystemBarInset
import com.wild0408.nanxinshiguang.core.ui.utils.formatHourMinute
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherState
import com.wild0408.nanxinshiguang.feature.servicehub.data.WeatherCondition
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.action_close
import com.wild0408.nanxinshiguang.uishared.resources.service_day_today
import com.wild0408.nanxinshiguang.uishared.resources.service_day_tomorrow
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_campus_full
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_data_source_hint
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dow_fri
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dow_mon
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dow_sat
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dow_sun
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dow_thu
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dow_tue
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dow_wed
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_high_low_format
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_loading
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_metric_feels
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_metric_humidity
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_metric_rain
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_metric_wind
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_now
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_refresh_a11y
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_section_daily
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_section_hourly
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_section_pro
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_tap_refresh
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_tip_cold
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_tip_hot
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_tip_pleasant
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_tip_rain
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_tip_wind
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_title
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_updated_at
import kotlinx.coroutines.delay
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun ServiceWeatherDetailSheet(
    show: Boolean,
    weatherState: CampusWeatherState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onEnsureRadarLoaded: () -> Unit,
    onFetchRadarTileBytes: suspend (String) -> ByteArray?,
) {
    var hasWarmedUp by remember { mutableStateOf(false) }
    var sheetSettled by remember { mutableStateOf(false) }
    LaunchedEffect(show) {
        if (show) {
            sheetSettled = false
            delay(220L)
            sheetSettled = true
            hasWarmedUp = true
            onEnsureRadarLoaded()
        } else {
            sheetSettled = false
        }
    }

    val statusBarTop = rememberPlatformTopSystemBarInset()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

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
        title = stringResource(Res.string.service_weather_title),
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
                    contentDescription = stringResource(Res.string.action_close),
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
                    contentDescription = stringResource(Res.string.service_weather_refresh_a11y),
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
        val expanded = LocalBlurBottomSheetContentExpanded.current
        val snapshot = weatherState.snapshot
        val listState = rememberLazyListState()
        val idleClock = remember { mutableFloatStateOf(0f) }
        val detailClock = if (sheetSettled) {
            rememberWeatherAnimClock(label = "weatherDetailSheet")
        } else {
            idleClock
        }
        val showHeavyContent = hasWarmedUp || sheetSettled

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (expanded) Modifier.fillMaxHeight() else Modifier)
                .desktopWheelScrollAndBounce()
                .scrollEdge(listState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 68.dp,
                bottom = statusBarTop + navBarBottom + 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (snapshot == null) {
                item(key = "weather_loading_state") {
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
                                    stringResource(Res.string.service_weather_loading)
                                } else {
                                    weatherState.errorMessage ?: stringResource(Res.string.service_weather_tap_refresh)
                                },
                                fontSize = 13.5.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            } else {
                item(key = "weather_hero") {
                    WeatherDetailHeroCard(
                        snapshot = snapshot,
                        isRefreshing = weatherState.isRefreshing,
                        animClock = detailClock,
                        showAtmosphere = showHeavyContent,
                    )
                }

                item(key = "weather_radar") {
                    if (showHeavyContent) {
                        RainRadarMapCard(
                            radarSnapshot = weatherState.radarSnapshot,
                            isLoading = weatherState.radarLoading,
                            animClock = detailClock,
                            onFetchTileBytes = onFetchRadarTileBytes,
                            loadTiles = sheetSettled,
                        )
                    } else {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Spacer(modifier = Modifier.fillMaxWidth().height(216.dp))
                        }
                    }
                }

                if (snapshot.hourly.isNotEmpty()) {
                    item(key = "weather_hourly") {
                        if (!showHeavyContent) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Spacer(modifier = Modifier.fillMaxWidth().height(126.dp))
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SmallTitle(text = stringResource(Res.string.service_weather_section_hourly))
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
                                                    text = if (idx == 0) stringResource(Res.string.service_weather_now) else point.hourLabel,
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
                    }
                }

                if (snapshot.daily.isNotEmpty()) {
                    item(key = "weather_daily") {
                        val globalMin = snapshot.daily.minOf { it.minTempC }
                        val globalMax = snapshot.daily.maxOf { it.maxTempC }
                        val totalRange = (globalMax - globalMin).coerceAtLeast(1.0)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallTitle(text = stringResource(Res.string.service_weather_section_daily))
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
                }

                item(key = "weather_sun_arc") {
                    SunriseSunsetArcCard(snapshot = snapshot)
                }

                item(key = "weather_met_station") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallTitle(text = stringResource(Res.string.service_weather_section_pro))
                        CampusMetStationGrid(snapshot = snapshot)
                    }
                }

                item(key = "weather_data_source") {
                    NexioText(
                        text = stringResource(Res.string.service_weather_data_source_hint),
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeatherDetailHeroCard(
    snapshot: CampusWeatherSnapshot,
    isRefreshing: Boolean,
    animClock: State<Float>,
    showAtmosphere: Boolean = true,
) {
    val accent = weatherAccentColor(snapshot.condition)
    val condLabel = weatherConditionLabel(snapshot.condition)
    val updatedText = remember(snapshot.fetchedAtMillis, isRefreshing) {
        formatHourMinute(snapshot.fetchedAtMillis)
    }
    val tipText = when {
        snapshot.condition.isRainy || snapshot.todayPrecipProb >= 40 ->
            stringResource(Res.string.service_weather_tip_rain)
        snapshot.apparentTempC <= 5.0 ->
            stringResource(Res.string.service_weather_tip_cold)
        snapshot.windSpeedKmh >= 24.0 ->
            stringResource(Res.string.service_weather_tip_wind)
        snapshot.apparentTempC >= 30.0 ->
            stringResource(Res.string.service_weather_tip_hot)
        else ->
            stringResource(Res.string.service_weather_tip_pleasant)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (showAtmosphere) {
                WeatherAtmosphereBackdrop(
                    condition = snapshot.condition,
                    clockState = animClock,
                    intensity = 1.15f,
                    modifier = Modifier.matchParentSize(),
                )
            }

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
                            text = stringResource(Res.string.service_weather_campus_full),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = if (isRefreshing) {
                                stringResource(Res.string.service_weather_loading)
                            } else if (updatedText.isNotBlank()) {
                                stringResource(Res.string.service_weather_updated_at, updatedText)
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
                                Res.string.service_weather_high_low_format,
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
                        label = stringResource(Res.string.service_weather_metric_feels),
                        value = formatTemp(snapshot.apparentTempC),
                        modifier = Modifier.weight(1f),
                    )
                    WeatherMetricMiniBox(
                        label = stringResource(Res.string.service_weather_metric_humidity),
                        value = "${snapshot.humidityPercent}%",
                        modifier = Modifier.weight(1f),
                    )
                    WeatherMetricMiniBox(
                        label = stringResource(Res.string.service_weather_metric_wind),
                        value = "${snapshot.windSpeedKmh.roundToInt()} km/h",
                        modifier = Modifier.weight(1f),
                    )
                    WeatherMetricMiniBox(
                        label = stringResource(Res.string.service_weather_metric_rain),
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
    if (index == 0) return stringResource(Res.string.service_day_today)
    if (index == 1) return stringResource(Res.string.service_day_tomorrow)
    val parsed = runCatching { LocalDate.parse(dateIso.trim()) }.getOrNull() ?: return dateIso.takeLast(5)
    return when (parsed.dayOfWeek) {
        DayOfWeek.MONDAY -> stringResource(Res.string.service_weather_dow_mon)
        DayOfWeek.TUESDAY -> stringResource(Res.string.service_weather_dow_tue)
        DayOfWeek.WEDNESDAY -> stringResource(Res.string.service_weather_dow_wed)
        DayOfWeek.THURSDAY -> stringResource(Res.string.service_weather_dow_thu)
        DayOfWeek.FRIDAY -> stringResource(Res.string.service_weather_dow_fri)
        DayOfWeek.SATURDAY -> stringResource(Res.string.service_weather_dow_sat)
        DayOfWeek.SUNDAY -> stringResource(Res.string.service_weather_dow_sun)
    }
}
