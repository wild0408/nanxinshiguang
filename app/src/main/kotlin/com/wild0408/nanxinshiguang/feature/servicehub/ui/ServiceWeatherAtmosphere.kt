package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import com.wild0408.nanxinshiguang.feature.servicehub.data.WeatherCondition
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 统一的天气动效相位时钟（0f..1f 匀速循环），仅在 Canvas 绘制阶段读取，零重组开销。
 */
@Composable
internal fun rememberWeatherAnimClock(
    enabled: Boolean = true,
    durationMillis: Int = 12_000,
    label: String = "weatherClock",
): State<Float> {
    val staticClock = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableFloatStateOf(0.18f)
    }
    if (!enabled) return staticClock
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "${label}_phase",
    )
}

/**
 * 实时氛围天幕背景（纯 Canvas 绘制阶段读取 clockState，0 重组）：
 * - 晴昼：右上角柔和金色光晕呼吸 + 缓慢旋转微光束
 * - 晴夜：深邃靛蓝夜空 + 错峰闪烁星点 + 周期性划过流星
 * - 多云/阴：多层半透明云带视差缓缓飘动
 * - 雾：水平柔雾带轻缓起伏
 * - 雨/雷阵雨：斜向分层雨丝持续飘落（雷阵雨叠加周期性柔光闪电脉冲）
 * - 雪：轻盈雪花沿正弦曲线缓缓飘落
 */
@Composable
internal fun WeatherAtmosphereBackdrop(
    condition: WeatherCondition,
    clockState: State<Float>,
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
) {
    val accent = weatherAccentColor(condition)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val t = clockState.value // 0..1
        val tau = (2.0 * PI).toFloat()

        // 1. 柔和氛围渐层底色
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    accent.copy(alpha = 0.14f * intensity),
                    accent.copy(alpha = 0.03f * intensity),
                ),
                start = Offset(w * 0.9f, 0f),
                end = Offset(0f, h),
            ),
        )

        when (condition) {
            WeatherCondition.CLEAR_DAY -> {
                val breathe = 0.5f + 0.5f * sin(t * tau * 2f)
                val sunCenter = Offset(w * 0.88f, h * 0.18f)
                val maxR = (w.coerceAtLeast(h) * 0.58f) * (0.92f + 0.10f * breathe)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            WeatherSunAmber.copy(alpha = (0.20f + 0.08f * breathe) * intensity),
                            WeatherSunAmber.copy(alpha = 0.05f * intensity),
                            Color.Transparent,
                        ),
                        center = sunCenter,
                        radius = maxR,
                    ),
                    radius = maxR,
                    center = sunCenter,
                )
                // 缓慢旋转的柔和光线
                rotate(degrees = t * 90f, pivot = sunCenter) {
                    val beamR = maxR * 0.85f
                    for (i in 0 until 6) {
                        val a = i * (PI / 3.0)
                        drawLine(
                            color = WeatherSunAmber.copy(alpha = (0.07f + 0.03f * breathe) * intensity),
                            start = Offset(
                                sunCenter.x + cos(a).toFloat() * (beamR * 0.25f),
                                sunCenter.y + sin(a).toFloat() * (beamR * 0.25f),
                            ),
                            end = Offset(
                                sunCenter.x + cos(a).toFloat() * beamR,
                                sunCenter.y + sin(a).toFloat() * beamR,
                            ),
                            strokeWidth = (h * 0.06f).coerceIn(3f, 10f),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            WeatherCondition.CLEAR_NIGHT,
            WeatherCondition.PARTLY_CLOUDY_NIGHT,
            -> {
                val moonCenter = Offset(w * 0.86f, h * 0.20f)
                val glowR = w.coerceAtLeast(h) * 0.52f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            WeatherNightIndigo.copy(alpha = 0.20f * intensity),
                            Color.Transparent,
                        ),
                        center = moonCenter,
                        radius = glowR,
                    ),
                    radius = glowR,
                    center = moonCenter,
                )
                // 闪烁星点
                for (i in 0 until 9) {
                    val fx = ((i * 37 + 13) % 88 + 6) / 100f
                    val fy = ((i * 53 + 11) % 72 + 10) / 100f
                    val twinkle = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * tau * (2 + (i % 3)) + i * 1.3f))
                    val r = (1.6f + (i % 3) * 0.7f) * (0.85f + 0.25f * twinkle)
                    drawCircle(
                        color = Color(0xFFFFE082).copy(alpha = 0.42f * twinkle * intensity),
                        radius = r,
                        center = Offset(w * fx, h * fy),
                    )
                }
                // 每周期末尾划过一道轻盈流星
                if (t in 0.72f..0.82f) {
                    val p = (t - 0.72f) / 0.10f
                    val fade = sin(p * PI.toFloat())
                    val headX = w * (0.78f - 0.36f * p)
                    val headY = h * (0.12f + 0.38f * p)
                    val tailX = headX + w * 0.11f
                    val tailY = headY - h * 0.12f
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.55f * fade * intensity),
                                Color.Transparent,
                            ),
                            start = Offset(headX, headY),
                            end = Offset(tailX, tailY),
                        ),
                        start = Offset(headX, headY),
                        end = Offset(tailX, tailY),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round,
                    )
                }
                if (condition == WeatherCondition.PARTLY_CLOUDY_NIGHT) {
                    drawDriftingClouds(w, h, t, WeatherNightIndigo.copy(alpha = 0.11f * intensity))
                }
            }

            WeatherCondition.PARTLY_CLOUDY_DAY -> {
                val breathe = 0.5f + 0.5f * sin(t * tau * 2f)
                val sunCenter = Offset(w * 0.85f, h * 0.22f)
                val r = w.coerceAtLeast(h) * 0.46f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            WeatherSunAmber.copy(alpha = (0.18f + 0.05f * breathe) * intensity),
                            Color.Transparent,
                        ),
                        center = sunCenter,
                        radius = r,
                    ),
                    radius = r,
                    center = sunCenter,
                )
                drawDriftingClouds(w, h, t, Color(0xFFA0B4C8).copy(alpha = 0.15f * intensity))
            }

            WeatherCondition.OVERCAST -> {
                drawDriftingClouds(w, h, t, WeatherCloudSlate.copy(alpha = 0.14f * intensity))
            }

            WeatherCondition.FOG -> {
                for (i in 0 until 3) {
                    val sway = sin(t * tau + i * 1.9f) * w * 0.08f
                    val bandY = h * (0.28f + i * 0.24f)
                    val bandH = (h * 0.14f).coerceIn(8f, 22f)
                    drawRoundRect(
                        color = WeatherCloudSlate.copy(alpha = (0.10f - i * 0.02f) * intensity),
                        topLeft = Offset(w * 0.08f + sway, bandY),
                        size = Size(w * 0.72f, bandH),
                        cornerRadius = CornerRadius(bandH * 0.5f, bandH * 0.5f),
                    )
                }
            }

            WeatherCondition.DRIZZLE,
            WeatherCondition.RAIN,
            WeatherCondition.HEAVY_RAIN,
            WeatherCondition.THUNDERSTORM,
            -> {
                val count = when (condition) {
                    WeatherCondition.DRIZZLE -> 10
                    WeatherCondition.RAIN -> 16
                    else -> 22
                }
                val speedMul = if (condition == WeatherCondition.DRIZZLE) 4f else 6f
                val dropLen = when (condition) {
                    WeatherCondition.DRIZZLE -> h * 0.11f
                    WeatherCondition.RAIN -> h * 0.16f
                    else -> h * 0.21f
                }.coerceIn(8f, 26f)
                val slant = dropLen * 0.22f
                val dropColor = if (condition == WeatherCondition.THUNDERSTORM) {
                    WeatherThunderViolet.copy(alpha = 0.22f * intensity)
                } else {
                    WeatherRainBlue.copy(alpha = 0.22f * intensity)
                }
                for (i in 0 until count) {
                    val seedX = ((i * 47 + 19) % 100) / 100f
                    val seedY = ((i * 61 + 7) % 100) / 100f
                    val layerSpeed = speedMul + (i % 3) * 1.2f
                    val progress = (seedY + t * layerSpeed) % 1f
                    val y = progress * (h + dropLen * 2f) - dropLen
                    val x = seedX * (w + slant * 2f) - progress * slant * 2f
                    drawLine(
                        color = dropColor,
                        start = Offset(x, y),
                        end = Offset(x - slant, y + dropLen),
                        strokeWidth = if (condition == WeatherCondition.HEAVY_RAIN) 2.2f else 1.7f,
                        cap = StrokeCap.Round,
                    )
                }
                if (condition == WeatherCondition.THUNDERSTORM) {
                    // 周期性双闪柔光雷电
                    val flash = when {
                        t in 0.20f..0.225f -> sin(((t - 0.20f) / 0.025f) * PI.toFloat())
                        t in 0.24f..0.27f -> sin(((t - 0.24f) / 0.03f) * PI.toFloat()) * 0.75f
                        else -> 0f
                    }
                    if (flash > 0.01f) {
                        drawRect(color = Color.White.copy(alpha = 0.18f * flash * intensity))
                    }
                }
            }

            WeatherCondition.SNOW -> {
                for (i in 0 until 16) {
                    val seedX = ((i * 43 + 11) % 100) / 100f
                    val seedY = ((i * 71 + 23) % 100) / 100f
                    val speed = 1.6f + (i % 3) * 0.6f
                    val progress = (seedY + t * speed) % 1f
                    val sway = sin(t * tau * 2f + i * 1.1f) * (w * 0.035f)
                    val x = seedX * w + sway
                    val y = progress * (h + 16f) - 8f
                    val radius = 2.0f + (i % 3) * 1.1f
                    drawCircle(
                        color = WeatherSnowCyan.copy(alpha = (0.28f + (i % 2) * 0.14f) * intensity),
                        radius = radius,
                        center = Offset(x, y),
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDriftingClouds(
    w: Float,
    h: Float,
    t: Float,
    color: Color,
) {
    for (i in 0 until 2) {
        val cloudW = w * (0.42f + i * 0.12f)
        val cloudH = (h * (0.22f + i * 0.05f)).coerceIn(14f, 34f)
        val span = w + cloudW * 1.4f
        val x = ((t * (1f + i * 0.5f) + i * 0.45f) % 1f) * span - cloudW * 1.1f
        val y = h * (0.14f + i * 0.36f)
        drawRoundRect(
            color = color,
            topLeft = Offset(x, y + cloudH * 0.35f),
            size = Size(cloudW, cloudH * 0.65f),
            cornerRadius = CornerRadius(cloudH * 0.35f, cloudH * 0.35f),
        )
        drawCircle(
            color = color,
            radius = cloudH * 0.48f,
            center = Offset(x + cloudW * 0.36f, y + cloudH * 0.42f),
        )
        drawCircle(
            color = color,
            radius = cloudH * 0.38f,
            center = Offset(x + cloudW * 0.66f, y + cloudH * 0.48f),
        )
    }
}

/**
 * 纯 Compose 矢量动态天气图标：传入 [clockState] 时自动激活太阳慢转、浮云轻晃、雨滴下落、雪花飘动与闪电闪烁；
 * 未传 [clockState] 时渲染静态图标（适合逐小时密集小图标），零重组开销。
 */
@Composable
internal fun WeatherGlyph(
    condition: WeatherCondition,
    size: Dp,
    modifier: Modifier = Modifier,
    clockState: State<Float>? = null,
) {
    val cloudLight = Color(0xFFB5C5D8)
    val cloudDark = Color(0xFF7D90A8)
    val sunColor = WeatherSunAmber
    val moonColor = WeatherNightIndigo
    val rainColor = WeatherRainBlue
    val snowColor = WeatherSnowCyan
    val cachedMoonPath = androidx.compose.runtime.remember { Path() }
    val cachedMoonKey = androidx.compose.runtime.remember { FloatArray(3) { Float.NaN } }
    val cachedBoltPath = androidx.compose.runtime.remember { Path() }
    val cachedBoltKey = androidx.compose.runtime.remember { FloatArray(2) { Float.NaN } }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val t = clockState?.value ?: 0f
        val tau = (2.0 * PI).toFloat()
        val animated = clockState != null

        fun drawSun(center: Offset, radius: Float, rays: Boolean) {
            val pulse = if (animated) 1f + 0.08f * sin(t * tau * 3f) else 1f
            drawCircle(color = sunColor.copy(alpha = 0.22f), radius = radius * 1.38f * pulse, center = center)
            drawCircle(color = sunColor, radius = radius, center = center)
            if (rays) {
                val stroke = (w * 0.085f).coerceAtLeast(1.4f)
                val rotDeg = if (animated) t * 360f else 0f
                rotate(degrees = rotDeg, pivot = center) {
                    for (i in 0 until 8) {
                        val angle = i * (PI / 4.0)
                        val startR = radius * 1.24f
                        val endR = radius * 1.62f
                        drawLine(
                            color = sunColor,
                            start = Offset(
                                center.x + cos(angle).toFloat() * startR,
                                center.y + sin(angle).toFloat() * startR,
                            ),
                            end = Offset(
                                center.x + cos(angle).toFloat() * endR,
                                center.y + sin(angle).toFloat() * endR,
                            ),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }
        }

        fun drawMoon(center: Offset, radius: Float) {
            val swayDeg = if (animated) sin(t * tau * 2f) * 5f else 0f
            drawCircle(color = moonColor.copy(alpha = 0.18f), radius = radius * 1.32f, center = center)
            if (cachedMoonKey[0] != center.x || cachedMoonKey[1] != center.y || cachedMoonKey[2] != radius) {
                cachedMoonKey[0] = center.x
                cachedMoonKey[1] = center.y
                cachedMoonKey[2] = radius
                val base = Path().apply {
                    addOval(
                        Rect(
                            left = center.x - radius,
                            top = center.y - radius,
                            right = center.x + radius,
                            bottom = center.y + radius,
                        ),
                    )
                }
                val cut = Path().apply {
                    addOval(
                        Rect(
                            left = center.x - radius * 0.35f,
                            top = center.y - radius * 1.15f,
                            right = center.x + radius * 1.25f,
                            bottom = center.y + radius * 0.65f,
                        ),
                    )
                }
                cachedMoonPath.reset()
                cachedMoonPath.op(base, cut, PathOperation.Difference)
            }
            rotate(degrees = swayDeg, pivot = center) {
                drawPath(path = cachedMoonPath, color = moonColor)
            }
        }

        fun drawCloud(topY: Float, scale: Float, tint: Color, bobOffset: Float = 0f) {
            val baseW = w * 0.72f * scale
            val baseH = h * 0.28f * scale
            val left = (w - baseW) * 0.5f
            val y = topY + bobOffset
            drawRoundRect(
                color = tint,
                topLeft = Offset(left, y + baseH * 0.45f),
                size = Size(baseW, baseH),
                cornerRadius = CornerRadius(baseH * 0.5f, baseH * 0.5f),
            )
            drawCircle(
                color = tint,
                radius = baseH * 0.72f,
                center = Offset(left + baseW * 0.36f, y + baseH * 0.55f),
            )
            drawCircle(
                color = tint,
                radius = baseH * 0.56f,
                center = Offset(left + baseW * 0.68f, y + baseH * 0.65f),
            )
        }

        val cloudBob = if (animated) sin(t * tau * 2f) * (h * 0.032f) else 0f

        when (condition) {
            WeatherCondition.CLEAR_DAY -> {
                drawSun(Offset(w * 0.5f, h * 0.5f), w * 0.25f, rays = true)
            }
            WeatherCondition.CLEAR_NIGHT -> {
                drawMoon(Offset(w * 0.52f, h * 0.52f), w * 0.30f)
                val starAlpha = if (animated) 0.45f + 0.55f * (0.5f + 0.5f * sin(t * tau * 4f)) else 1f
                drawCircle(
                    color = sunColor.copy(alpha = starAlpha),
                    radius = w * 0.055f,
                    center = Offset(w * 0.76f, h * 0.26f),
                )
            }
            WeatherCondition.PARTLY_CLOUDY_DAY -> {
                drawSun(Offset(w * 0.64f, h * 0.36f), w * 0.20f, rays = false)
                drawCloud(topY = h * 0.40f, scale = 0.96f, tint = cloudLight, bobOffset = cloudBob)
            }
            WeatherCondition.PARTLY_CLOUDY_NIGHT -> {
                drawMoon(Offset(w * 0.66f, h * 0.35f), w * 0.20f)
                drawCloud(topY = h * 0.40f, scale = 0.96f, tint = cloudLight, bobOffset = cloudBob)
            }
            WeatherCondition.OVERCAST -> {
                drawCloud(
                    topY = h * 0.24f,
                    scale = 0.78f,
                    tint = cloudDark.copy(alpha = 0.65f),
                    bobOffset = -cloudBob * 0.6f,
                )
                drawCloud(topY = h * 0.40f, scale = 1.0f, tint = cloudLight, bobOffset = cloudBob)
            }
            WeatherCondition.FOG -> {
                drawCloud(topY = h * 0.24f, scale = 0.92f, tint = cloudLight, bobOffset = cloudBob)
                val stroke = (h * 0.08f).coerceAtLeast(1.6f)
                val mistSway = if (animated) sin(t * tau * 2f) * (w * 0.05f) else 0f
                drawLine(
                    color = cloudDark.copy(alpha = 0.7f),
                    start = Offset(w * 0.18f + mistSway, h * 0.72f),
                    end = Offset(w * 0.82f + mistSway, h * 0.72f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = cloudDark.copy(alpha = 0.45f),
                    start = Offset(w * 0.28f - mistSway, h * 0.86f),
                    end = Offset(w * 0.72f - mistSway, h * 0.86f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            WeatherCondition.DRIZZLE,
            WeatherCondition.RAIN,
            WeatherCondition.HEAVY_RAIN,
            -> {
                drawCloud(topY = h * 0.18f, scale = 0.95f, tint = cloudDark, bobOffset = cloudBob * 0.5f)
                val drops = if (condition == WeatherCondition.DRIZZLE) 2 else 3
                val stroke = (w * 0.085f).coerceAtLeast(1.6f)
                val xs = if (drops == 2) listOf(0.38f, 0.62f) else listOf(0.30f, 0.50f, 0.70f)
                val dropLen = if (condition == WeatherCondition.HEAVY_RAIN) h * 0.22f else h * 0.17f
                xs.forEachIndexed { i, xFrac ->
                    val phase = if (animated) (t * 7f + i * 0.33f) % 1f else 0.25f
                    val yStart = h * 0.60f + phase * (h * 0.20f)
                    val dropAlpha = if (animated) sin(phase * PI.toFloat()).coerceIn(0.25f, 1f) else 1f
                    drawLine(
                        color = rainColor.copy(alpha = dropAlpha),
                        start = Offset(w * xFrac, yStart),
                        end = Offset(w * xFrac - w * 0.05f, yStart + dropLen),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeatherCondition.SNOW -> {
                drawCloud(topY = h * 0.18f, scale = 0.95f, tint = cloudLight, bobOffset = cloudBob * 0.5f)
                val r = (w * 0.068f).coerceAtLeast(1.8f)
                val xs = listOf(0.30f, 0.50f, 0.70f)
                xs.forEachIndexed { i, xFrac ->
                    val phase = if (animated) (t * 4f + i * 0.34f) % 1f else 0.35f
                    val sway = if (animated) sin(phase * tau) * (w * 0.04f) else 0f
                    val y = h * 0.64f + phase * (h * 0.24f)
                    val alpha = if (animated) sin(phase * PI.toFloat()).coerceIn(0.25f, 1f) else 1f
                    drawCircle(
                        color = snowColor.copy(alpha = alpha),
                        radius = r,
                        center = Offset(w * xFrac + sway, y),
                    )
                }
            }
            WeatherCondition.THUNDERSTORM -> {
                drawCloud(topY = h * 0.16f, scale = 0.95f, tint = cloudDark, bobOffset = cloudBob * 0.5f)
                val boltAlpha = if (animated) {
                    val pulse = (t * 3f) % 1f
                    if (pulse < 0.18f) 1f else 0.62f
                } else {
                    1f
                }
                if (cachedBoltKey[0] != w || cachedBoltKey[1] != h) {
                    cachedBoltKey[0] = w
                    cachedBoltKey[1] = h
                    cachedBoltPath.reset()
                    cachedBoltPath.moveTo(w * 0.54f, h * 0.56f)
                    cachedBoltPath.lineTo(w * 0.40f, h * 0.74f)
                    cachedBoltPath.lineTo(w * 0.52f, h * 0.74f)
                    cachedBoltPath.lineTo(w * 0.44f, h * 0.94f)
                    cachedBoltPath.lineTo(w * 0.64f, h * 0.70f)
                    cachedBoltPath.lineTo(w * 0.52f, h * 0.70f)
                    cachedBoltPath.close()
                }
                drawPath(path = cachedBoltPath, color = sunColor.copy(alpha = boltAlpha))
            }
        }
    }
}
