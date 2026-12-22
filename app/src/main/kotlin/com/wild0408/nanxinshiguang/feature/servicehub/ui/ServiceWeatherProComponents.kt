package com.wild0408.nanxinshiguang.feature.servicehub.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.servicehub.data.CampusWeatherSnapshot
import com.wild0408.nanxinshiguang.feature.servicehub.data.NUIST_WEATHER_LAT
import com.wild0408.nanxinshiguang.feature.servicehub.data.NUIST_WEATHER_LNG
import com.wild0408.nanxinshiguang.feature.servicehub.data.RainRadarSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private const val RADAR_ZOOM = 7

/**
 * 南京 / 南信大实时降水雷达云图动画卡（Amap 矢量底图 + RainViewer 免费雷达瓦片）。
 */
@Composable
internal fun RainRadarMapCard(
    radarSnapshot: RainRadarSnapshot?,
    isLoading: Boolean,
    animClock: State<Float>,
    onFetchTileBytes: suspend (String) -> ByteArray?,
    modifier: Modifier = Modifier,
) {
    // 计算南信大在 z=7 下的精确 Web Mercator 浮点瓦片坐标，取 2×1（宽景）覆盖南京江北及周边约 220km 范围
    val mercator = remember { latLngToTileFloat(NUIST_WEATHER_LAT, NUIST_WEATHER_LNG, RADAR_ZOOM) }
    val centerTileX = floor(mercator.first).toInt()
    val centerTileY = floor(mercator.second).toInt()
    // 2×1 宽幅瓦片网格（左 tileX-1 或 tileX，保证南信大尽量居中偏右/偏左不贴边）
    val startTileX = if (mercator.first - centerTileX < 0.5) centerTileX - 1 else centerTileX
    val tileCoords = remember(startTileX, centerTileY) {
        listOf(startTileX to centerTileY, (startTileX + 1) to centerTileY)
    }
    val pinFracX = ((mercator.first - startTileX) / 2.0).toFloat().coerceIn(0.08f, 0.92f)
    val pinFracY = (mercator.second - centerTileY).toFloat().coerceIn(0.12f, 0.88f)

    val baseBitmaps = remember { mutableStateMapOf<Pair<Int, Int>, ImageBitmap>() }
    val radarBitmaps = remember { mutableStateMapOf<String, ImageBitmap>() }

    // 异步加载底图瓦片
    LaunchedEffect(tileCoords) {
        tileCoords.forEach { (tx, ty) ->
            if (baseBitmaps[tx to ty] == null) {
                launch {
                    val url = "https://webrd02.is.autonavi.com/appmaptile?lang=zh_cn&size=1&scale=1&style=8&x=$tx&y=$ty&z=$RADAR_ZOOM"
                    val bytes = onFetchTileBytes(url) ?: return@launch
                    val bmp = withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }
                    if (bmp != null) baseBitmaps[tx to ty] = bmp
                }
            }
        }
    }

    val frames = radarSnapshot?.frames.orEmpty()
    var isPlaying by remember { mutableStateOf(true) }
    var frameIndex by remember(frames.size) { mutableIntStateOf((frames.size - 1).coerceAtLeast(0)) }

    // 预加载全部雷达帧瓦片
    LaunchedEffect(radarSnapshot) {
        val snap = radarSnapshot ?: return@LaunchedEffect
        snap.frames.forEach { frame ->
            tileCoords.forEach { (tx, ty) ->
                val key = "${frame.path}_${tx}_$ty"
                if (radarBitmaps[key] == null) {
                    launch {
                        val url = "${snap.host}${frame.path}/256/$RADAR_ZOOM/$tx/$ty/2/1_1.png"
                        val bytes = onFetchTileBytes(url) ?: return@launch
                        val bmp = withContext(Dispatchers.Default) {
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }
                        if (bmp != null) radarBitmaps[key] = bmp
                    }
                }
            }
        }
    }

    // 雷达帧自动循环播放（最新帧停顿稍长，便于看清当前降雨云团）
    LaunchedEffect(isPlaying, frames.size) {
        if (!isPlaying || frames.size <= 1) return@LaunchedEffect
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
            val hm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(activeFrame.timeEpochSec * 1000L))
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
                        text = stringResource(R.string.service_weather_radar_title),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NexioText(
                        text = stringResource(R.string.service_weather_radar_subtitle),
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (frameTimeLabel.isNotBlank()) {
                    StatusPill(
                        text = if (frameIndex == frames.lastIndex && activeFrame?.isForecast == false) {
                            "$frameTimeLabel · ${stringResource(R.string.service_weather_radar_live)}"
                        } else {
                            frameTimeLabel
                        },
                        color = WeatherRainBlue,
                    )
                }
            }

            // 雷达瓦片画布（2:1 宽幅视角）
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

                // 南信大位置脉冲光环（纯 Canvas 绘制阶段动画）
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

                // 右下角降雨强度图例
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
                        text = stringResource(R.string.service_weather_radar_light),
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
                        text = stringResource(R.string.service_weather_radar_heavy),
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
                            text = stringResource(R.string.service_weather_radar_loading),
                            fontSize = 11.5.sp,
                            color = Color.White,
                        )
                    }
                }
            }

            // 播放控制与帧进度条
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
                                stringResource(R.string.service_weather_radar_pause)
                            } else {
                                stringResource(R.string.service_weather_radar_play)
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

/**
 * 日出日落动态太阳弧线卡（按当前时刻动态定位太阳在天穹中的实时进度）。
 */
@Composable
internal fun SunriseSunsetArcCard(
    snapshot: CampusWeatherSnapshot,
    modifier: Modifier = Modifier,
) {
    val sunriseHm = snapshot.todaySunriseIso.substringAfter('T', "").take(5)
    val sunsetHm = snapshot.todaySunsetIso.substringAfter('T', "").take(5)
    if (sunriseHm.isBlank() || sunsetHm.isBlank()) return

    val sunriseMin = parseSimpleHm(sunriseHm) ?: return
    val sunsetMin = parseSimpleHm(sunsetHm) ?: return
    if (sunsetMin <= sunriseMin) return

    val nowCal = remember { Calendar.getInstance() }
    val nowMin = nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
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
                    text = stringResource(R.string.service_weather_sun_arc_title),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = stringResource(
                        R.string.service_weather_daylight_format,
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

                // 地平线虚线
                drawLine(
                    color = horizonColor,
                    start = Offset(padX * 0.5f, baseY),
                    end = Offset(size.width - padX * 0.5f, baseY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )

                // 全天半圆轨道
                drawArc(
                    color = trackColor,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(padX, baseY - arcH),
                    size = Size(arcW, arcH * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )

                // 已走过日照弧线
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

                // 实时太阳位置点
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
                    text = stringResource(R.string.service_weather_sunrise_format, sunriseHm),
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                NexioText(
                    text = stringResource(R.string.service_weather_sunset_format, sunsetHm),
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

/**
 * 南信大「气象观测站」专业气象 2×2 面板：气压、露点温度、带罗盘箭头的风向风速、今日 UV 强度。
 */
@Composable
internal fun CampusMetStationGrid(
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
        snapshot.pressureHpa >= 1020.0 -> stringResource(R.string.service_weather_pressure_high)
        snapshot.pressureHpa <= 1005.0 -> stringResource(R.string.service_weather_pressure_low)
        else -> stringResource(R.string.service_weather_pressure_normal)
    }
    val uvVal = snapshot.todayUvIndexMax
    val uvLevel = when {
        uvVal < 3.0 -> stringResource(R.string.service_weather_uv_low)
        uvVal < 6.0 -> stringResource(R.string.service_weather_uv_moderate)
        uvVal < 8.0 -> stringResource(R.string.service_weather_uv_high)
        else -> stringResource(R.string.service_weather_uv_very_high)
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
            // 气压
            MetMetricTile(
                label = stringResource(R.string.service_weather_pro_pressure),
                value = pressureLabel,
                detail = pressureStatus.ifBlank { stringResource(R.string.service_weather_pro_pressure_desc) },
                accent = BentoAcademicIndigo,
                modifier = Modifier.weight(1f),
            )
            // 露点温度
            MetMetricTile(
                label = stringResource(R.string.service_weather_pro_dew_point),
                value = formatTemp(snapshot.dewPointC),
                detail = stringResource(R.string.service_weather_pro_dew_desc, snapshot.humidityPercent),
                accent = WeatherSnowCyan,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 风向罗盘 + 风速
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
                            text = stringResource(R.string.service_weather_pro_wind_dir),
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

            // 紫外线 UV 指数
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
                            text = stringResource(R.string.service_weather_pro_uv),
                            fontSize = 11.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        StatusPill(text = uvLevel, color = uvColor)
                    }
                    NexioText(
                        text = String.format(Locale.US, "%.1f", uvVal),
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
        0 -> stringResource(R.string.service_weather_dir_n)
        1 -> stringResource(R.string.service_weather_dir_ne)
        2 -> stringResource(R.string.service_weather_dir_e)
        3 -> stringResource(R.string.service_weather_dir_se)
        4 -> stringResource(R.string.service_weather_dir_s)
        5 -> stringResource(R.string.service_weather_dir_sw)
        6 -> stringResource(R.string.service_weather_dir_w)
        else -> stringResource(R.string.service_weather_dir_nw)
    }
}

private fun latLngToTileFloat(lat: Double, lng: Double, zoom: Int): Pair<Double, Double> {
    val n = 2.0.pow(zoom)
    val x = (lng + 180.0) / 360.0 * n
    val latRad = Math.toRadians(lat)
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
