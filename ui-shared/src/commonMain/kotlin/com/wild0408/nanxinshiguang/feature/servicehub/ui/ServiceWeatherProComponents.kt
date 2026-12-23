package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.core.ui.utils.formatHourMinute
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.data.NUIST_WEATHER_LAT
import com.wild0408.nanxinshiguang.feature.servicehub.data.NUIST_WEATHER_LNG
import com.wild0408.nanxinshiguang.feature.servicehub.data.RainRadarSnapshot
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_daylight_format
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dir_e
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dir_n
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dir_ne
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dir_nw
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dir_s
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dir_se
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dir_sw
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_dir_w
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_pressure_high
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_pressure_low
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_pressure_normal
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_pro_dew_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_pro_dew_point
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_pro_pressure
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_pro_pressure_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_pro_uv
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_pro_wind_dir
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_radar_heavy
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_radar_light
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_radar_live
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_radar_loading
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_radar_pause
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_radar_play
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_radar_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_radar_title
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_sun_arc_title
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_sunrise_format
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_sunset_format
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_uv_high
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_uv_low
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_uv_moderate
import com.wild0408.nanxinshiguang.uishared.resources.service_weather_uv_very_high
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan
import kotlin.time.Clock

private const val RADAR_ZOOM = 7

@Composable
fun RainRadarMapCard(
    radarSnapshot: RainRadarSnapshot?,
    isLoading: Boolean,
    animClock: State<Float>,
    onFetchTileBytes: suspend (String) -> ByteArray?,
    modifier: Modifier = Modifier,
    loadTiles: Boolean = true,
) {
    val mercator = remember { latLngToTileFloat(NUIST_WEATHER_LAT, NUIST_WEATHER_LNG, RADAR_ZOOM) }
    val centerTileX = floor(mercator.first).toInt()
    val centerTileY = floor(mercator.second).toInt()
    val startTileX = if (mercator.first - centerTileX < 0.5) centerTileX - 1 else centerTileX
    val tileCoords = remember(startTileX, centerTileY) {
        listOf(startTileX to centerTileY, (startTileX + 1) to centerTileY)
    }
    val pinFracX = ((mercator.first - startTileX) / 2.0).toFloat().coerceIn(0.08f, 0.92f)
    val pinFracY = (mercator.second - centerTileY).toFloat().coerceIn(0.12f, 0.88f)

    val baseBitmaps = remember { mutableStateMapOf<Pair<Int, Int>, ImageBitmap>() }
    val radarBitmaps = remember { mutableStateMapOf<String, ImageBitmap>() }

    LaunchedEffect(tileCoords, loadTiles) {
        if (!loadTiles) return@LaunchedEffect
        tileCoords.forEach { (tx, ty) ->
            if (baseBitmaps[tx to ty] == null) {
                launch {
                    val url = "https://webrd02.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&x=$tx&y=$ty&z=$RADAR_ZOOM"
                    val bytes = onFetchTileBytes(url) ?: return@launch
                    val bmp = withContext(Dispatchers.Default) { decodeImageBitmap(bytes) }
                    if (bmp != null) baseBitmaps[tx to ty] = bmp
                }
            }
        }
    }

    val frames = radarSnapshot?.frames.orEmpty()
    var isPlaying by remember { mutableStateOf(true) }
    var frameIndex by remember(frames.size) { mutableIntStateOf((frames.size - 1).coerceAtLeast(0)) }

    LaunchedEffect(radarSnapshot, loadTiles) {
        if (!loadTiles) return@LaunchedEffect
        val snap = radarSnapshot ?: return@LaunchedEffect
        snap.frames.forEach { frame ->
            tileCoords.forEach { (tx, ty) ->
                val key = "${frame.path}_${tx}_$ty"
                if (radarBitmaps[key] == null) {
                    launch {
                        val url = "${snap.host}${frame.path}/256/$RADAR_ZOOM/$tx/$ty/2/1_1.png"
                        val bytes = onFetchTileBytes(url) ?: return@launch
                        val bmp = withContext(Dispatchers.Default) { decodeImageBitmap(bytes) }
                        if (bmp != null) radarBitmaps[key] = bmp
                    }
                }
            }
        }
    }

    LaunchedEffect(isPlaying, frames.size, loadTiles) {
        if (!loadTiles || !isPlaying || frames.size <= 1) return@LaunchedEffect
        while (isPlaying) {
            delay(if (frameIndex == frames.lastIndex) 1_100L else 580L)
            frameIndex = (frameIndex + 1) % frames.size
        }
    }

    val activeFrame = frames.getOrNull(frameIndex)
    val frameTimeLabel = remember(activeFrame) {
        if (activeFrame == null) {
            ""
        } else {
            val hm = formatHourMinute(activeFrame.timeEpochSec * 1000L)
            if (activeFrame.isForecast) "$hm 预测" else hm
        }
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    NexioText(
                        text = stringResource(Res.string.service_weather_radar_title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NexioText(
                        text = stringResource(Res.string.service_weather_radar_subtitle),
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (frameTimeLabel.isNotBlank()) {
                    StatusPill(
                        text = if (frameIndex == frames.lastIndex && activeFrame?.isForecast == false) {
                            "$frameTimeLabel · ${stringResource(Res.string.service_weather_radar_live)}"
                        } else {
                            frameTimeLabel
                        },
                        color = WeatherRainBlue,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(166.dp)
                    .clip(ContinuousRoundedRectangle(13.dp))
                    .background(NexioTheme.colorScheme.surfaceContainerHigh),
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    tileCoords.forEach { coord ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize(),
                        ) {
                            baseBitmaps[coord]?.let { base ->
                                Image(
                                    bitmap = base,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            if (activeFrame != null) {
                                val rKey = "${activeFrame.path}_${coord.first}_${coord.second}"
                                radarBitmaps[rKey]?.let { overlay ->
                                    Image(
                                        bitmap = overlay,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        alpha = 0.78f,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val px = size.width * pinFracX
                    val py = size.height * pinFracY
                    val pulse = (animClock.value * 4f) % 1f
                    drawCircle(
                        color = WeatherRainBlue.copy(alpha = (1f - pulse) * 0.45f),
                        radius = 8.dp.toPx() + pulse * 14.dp.toPx(),
                        center = Offset(px, py),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 5.5.dp.toPx(),
                        center = Offset(px, py),
                    )
                    drawCircle(
                        color = WeatherRainBlue,
                        radius = 3.5.dp.toPx(),
                        center = Offset(px, py),
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.Black.copy(alpha = 0.48f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.service_weather_radar_light),
                        fontSize = 9.5.sp,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF4FC3F7),
                                        Color(0xFF1E88E5),
                                        Color(0xFFFFB300),
                                        Color(0xFFE53935),
                                    ),
                                ),
                            ),
                    )
                    NexioText(
                        text = stringResource(Res.string.service_weather_radar_heavy),
                        fontSize = 9.5.sp,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }

                if (isLoading && frames.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        NexioText(
                            text = stringResource(Res.string.service_weather_radar_loading),
                            fontSize = 11.5.sp,
                            color = Color.White,
                        )
                    }
                }
            }

            if (frames.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(WeatherRainBlue.copy(alpha = 0.14f))
                            .clickable { isPlaying = !isPlaying }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        NexioText(
                            text = if (isPlaying) {
                                stringResource(Res.string.service_weather_radar_pause)
                            } else {
                                stringResource(Res.string.service_weather_radar_play)
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WeatherRainBlue,
                        )
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        frames.forEachIndexed { idx, _ ->
                            val active = idx == frameIndex
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(if (active) 6.dp else 4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (active) WeatherRainBlue
                                        else NexioTheme.colorScheme.secondaryContainer,
                                    )
                                    .clickable {
                                        isPlaying = false
                                        frameIndex = idx
                                    },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SunriseSunsetArcCard(
    snapshot: CampusWeatherSnapshot,
    modifier: Modifier = Modifier,
) {
    val sunriseHm = snapshot.todaySunriseIso.substringAfter('T', "").take(5)
    val sunsetHm = snapshot.todaySunsetIso.substringAfter('T', "").take(5)
    if (sunriseHm.isBlank() || sunsetHm.isBlank()) return

    val sunriseMin = parseSimpleHm(sunriseHm) ?: return
    val sunsetMin = parseSimpleHm(sunsetHm) ?: return
    if (sunsetMin <= sunriseMin) return

    val nowDt = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    }
    val nowMin = nowDt.hour * 60 + nowDt.minute
    val daylightMin = sunsetMin - sunriseMin
    val progress = ((nowMin - sunriseMin).toFloat() / daylightMin.toFloat()).coerceIn(0f, 1f)
    val isDaytime = nowMin in sunriseMin..sunsetMin

    val horizonColor = NexioTheme.colorScheme.outline.copy(alpha = 0.28f)
    val trackColor = NexioTheme.colorScheme.secondaryContainer

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                NexioText(
                    text = stringResource(Res.string.service_weather_sun_arc_title),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = stringResource(
                        Res.string.service_weather_daylight_format,
                        daylightMin / 60,
                        daylightMin % 60,
                    ),
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
            ) {
                val padX = 22.dp.toPx()
                val arcW = (size.width - padX * 2f).coerceAtLeast(10f)
                val baseY = size.height - 10.dp.toPx()
                val arcH = size.height - 20.dp.toPx()

                drawLine(
                    color = horizonColor,
                    start = Offset(padX * 0.5f, baseY),
                    end = Offset(size.width - padX * 0.5f, baseY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )

                drawArc(
                    color = trackColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(padX, baseY - arcH),
                    size = Size(arcW, arcH * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )

                if (progress > 0.005f) {
                    drawArc(
                        brush = Brush.horizontalGradient(
                            listOf(WeatherSunAmber.copy(alpha = 0.6f), WeatherSunAmber),
                        ),
                        startAngle = 180f,
                        sweepAngle = 180f * progress,
                        useCenter = false,
                        topLeft = Offset(padX, baseY - arcH),
                        size = Size(arcW, arcH * 2f),
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                val angleRad = PI * (1.0 - progress)
                val sunX = padX + arcW * 0.5f + (arcW * 0.5f) * cos(angleRad).toFloat()
                val sunY = baseY - arcH * sin(angleRad).toFloat()
                val dotColor = if (isDaytime) WeatherSunAmber else WeatherNightIndigo
                drawCircle(
                    color = dotColor.copy(alpha = 0.24f),
                    radius = 10.dp.toPx(),
                    center = Offset(sunX, sunY),
                )
                drawCircle(
                    color = dotColor,
                    radius = 5.dp.toPx(),
                    center = Offset(sunX, sunY),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                NexioText(
                    text = stringResource(Res.string.service_weather_sunrise_format, sunriseHm),
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                NexioText(
                    text = stringResource(Res.string.service_weather_sunset_format, sunsetHm),
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
fun CampusMetStationGrid(
    snapshot: CampusWeatherSnapshot,
    modifier: Modifier = Modifier,
) {
    val windDirLabel = windDirectionLabel(snapshot.windDirectionDeg)
    val pressureLabel = when {
        snapshot.pressureHpa <= 0.0 -> "--"
        else -> "${snapshot.pressureHpa.roundToInt()} hPa"
    }
    val pressureStatus = when {
        snapshot.pressureHpa <= 0.0 -> ""
        snapshot.pressureHpa >= 1020.0 -> stringResource(Res.string.service_weather_pressure_high)
        snapshot.pressureHpa <= 1005.0 -> stringResource(Res.string.service_weather_pressure_low)
        else -> stringResource(Res.string.service_weather_pressure_normal)
    }
    val uvVal = snapshot.todayUvIndexMax
    val uvLevel = when {
        uvVal < 3.0 -> stringResource(Res.string.service_weather_uv_low)
        uvVal < 6.0 -> stringResource(Res.string.service_weather_uv_moderate)
        uvVal < 8.0 -> stringResource(Res.string.service_weather_uv_high)
        else -> stringResource(Res.string.service_weather_uv_very_high)
    }
    val uvColor = when {
        uvVal < 3.0 -> BentoBoundGreen
        uvVal < 6.0 -> WeatherSunAmber
        uvVal < 8.0 -> BentoBookingOrange
        else -> BentoAlertRed
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetMetricTile(
                label = stringResource(Res.string.service_weather_pro_pressure),
                value = pressureLabel,
                detail = pressureStatus.ifBlank { stringResource(Res.string.service_weather_pro_pressure_desc) },
                accent = BentoAcademicIndigo,
                modifier = Modifier.weight(1f),
            )
            MetMetricTile(
                label = stringResource(Res.string.service_weather_pro_dew_point),
                value = formatTemp(snapshot.dewPointC),
                detail = stringResource(Res.string.service_weather_pro_dew_desc, snapshot.humidityPercent),
                accent = WeatherSnowCyan,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Card(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = stringResource(Res.string.service_weather_pro_wind_dir),
                            fontSize = 11.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = windDirLabel,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = "${snapshot.windSpeedKmh.roundToInt()} km/h · ${snapshot.windDirectionDeg}°",
                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    WindCompassDial(
                        windDirectionDeg = snapshot.windDirectionDeg,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }

            Card(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = stringResource(Res.string.service_weather_pro_uv),
                            fontSize = 11.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        StatusPill(text = uvLevel, color = uvColor)
                    }
                    NexioText(
                        text = formatDecimal(uvVal, 1),
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(uvColor.copy(alpha = 0.16f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((uvVal / 11.0).toFloat().coerceIn(0.08f, 1f))
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(uvColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetMetricTile(
    label: String,
    value: String,
    detail: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            NexioText(
                text = label,
                fontSize = 11.5.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = value,
                style = TextStyle(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = accent,
                maxLines = 1,
            )
            NexioText(
                text = detail,
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 11.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WindCompassDial(
    windDirectionDeg: Int,
    modifier: Modifier = Modifier,
) {
    val ringColor = NexioTheme.colorScheme.outline.copy(alpha = 0.25f)
    val arrowColor = WeatherRainBlue
    Canvas(modifier = modifier) {
        val c = Offset(size.width * 0.5f, size.height * 0.5f)
        val r = size.minDimension * 0.45f
        drawCircle(
            color = ringColor,
            radius = r,
            center = c,
            style = Stroke(width = 1.5.dp.toPx()),
        )
        rotate(degrees = windDirectionDeg.toFloat(), pivot = c) {
            val arrow = Path().apply {
                moveTo(c.x, c.y - r * 0.68f)
                lineTo(c.x - r * 0.26f, c.y + r * 0.32f)
                lineTo(c.x, c.y + r * 0.14f)
                lineTo(c.x + r * 0.26f, c.y + r * 0.32f)
                close()
            }
            drawPath(arrow, color = arrowColor)
        }
    }
}

@Composable
private fun windDirectionLabel(deg: Int): String {
    val idx = (((deg % 360) + 360) % 360 + 22) / 45 % 8
    return when (idx) {
        0 -> stringResource(Res.string.service_weather_dir_n)
        1 -> stringResource(Res.string.service_weather_dir_ne)
        2 -> stringResource(Res.string.service_weather_dir_e)
        3 -> stringResource(Res.string.service_weather_dir_se)
        4 -> stringResource(Res.string.service_weather_dir_s)
        5 -> stringResource(Res.string.service_weather_dir_sw)
        6 -> stringResource(Res.string.service_weather_dir_w)
        else -> stringResource(Res.string.service_weather_dir_nw)
    }
}

private fun latLngToTileFloat(lat: Double, lng: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val x = (lng + 180.0) / 360.0 * n
    val latRad = lat * (PI / 180.0)
    val y = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    return x to y
}

private fun parseSimpleHm(hm: String): Int? {
    val parts = hm.split(":")
    if (parts.size < 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    return h * 60 + m
}
