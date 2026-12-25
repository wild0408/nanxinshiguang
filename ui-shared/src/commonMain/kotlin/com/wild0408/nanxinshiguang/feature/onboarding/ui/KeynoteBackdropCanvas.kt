package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.material.NexioGlassStyle
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.BrightTone
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlassLive
import com.haooz.softglass.platform.isRenderEffectSupported
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin

private const val KEYNOTE_LIQUID_GLASS_KEY = "NanxinKeynoteSoftGlassLive"

/**
 * 苹果发布会风格一镜到底连续光域底座（纯 Canvas + 巨幅折射文字层）：
 *
 * 随连续进度 [sceneProgress] (`0f..4f`) 丝滑插值：
 * - `0.0`（序幕）：深空黑曜/陶瓷珠白影棚 + 斜向体积聚光棱镜光柱；
 * - `1.0`（时光）：破晓蔚蓝 × 晨光琥珀地平线光幕；
 * - `2.0`（万象）：翡翠青 × 霓虹紫空间环轨聚光；
 * - `3.0`（液态）：WWDC 级高对比度流体彩虹丝绸光带 + 巨幅锐利背景字 `LIQUID GLASS`，
 *   让前景可拖动 SoftGlass 透镜产生肉眼可见的真实折射与边缘弯曲；
 * - `4.0`（启程）：光谱向中央奇点优雅聚拢，迎接终章虹膜传送门。
 */
@Composable
internal fun KeynoteContinuousBackdrop(
    sceneProgress: Float,
    pointerParallax: Offset,
    openingSweep: Float,
    modifier: Modifier = Modifier,
) {
    val isDark = NexioTheme.isDark
    val studioBg = if (isDark) Color(0xFF05070E) else Color(0xFFF5F7FC)

    val infinite = rememberInfiniteTransition(label = "keynoteBackdropLoop")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "keynotePhase",
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "keynoteTwinkle",
    )

    // 随 sceneProgress (0..4) 连续插值的三原色光谱
    val colorA = sampleSpectrum(
        t = sceneProgress,
        c0 = Color(0xFF2B7FFF),
        c1 = Color(0xFF3482FF),
        c2 = Color(0xFF14C99A),
        c3 = Color(0xFF2563EB),
        c4 = Color(0xFF2B7FFF),
    )
    val colorB = sampleSpectrum(
        t = sceneProgress,
        c0 = Color(0xFF19C79B),
        c1 = Color(0xFFFF9F43),
        c2 = Color(0xFF7C6BFF),
        c3 = Color(0xFFEC4899),
        c4 = Color(0xFF19C79B),
    )
    val colorC = sampleSpectrum(
        t = sceneProgress,
        c0 = Color(0xFF7C6BFF),
        c1 = Color(0xFF38BDF8),
        c2 = Color(0xFF3B82F6),
        c3 = Color(0xFF10B981),
        c4 = Color(0xFF7C6BFF),
    )

    // 第 3 幕（液态折射实验室）专属的巨幅背景文字与高对比度光带权重
    val labWeight = (1f - (sceneProgress - 3f).absoluteValue * 1.35f).coerceIn(0f, 1f)
    // 第 2 幕（3D 空间环轨）专属透视环权重
    val orbitWeight = (1f - (sceneProgress - 2f).absoluteValue * 1.4f).coerceIn(0f, 1f)

    val ribbon1 = remember { Path() }
    val ribbon2 = remember { Path() }
    val ribbon3 = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(studioBg),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val minDim = minOf(w, h)
            val px = pointerParallax.x * minDim * 0.055f
            val py = pointerParallax.y * minDim * 0.055f
            val intensity = if (isDark) 1.0f else 0.80f

            // 1. 影棚体积光柱（随 sceneProgress 旋转角度与焦点，营造 Keynote 舞台打光感）
            val beamShift = (sceneProgress - 1.5f) * w * 0.12f
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        colorA.copy(alpha = (0.14f + labWeight * 0.14f) * intensity),
                        colorB.copy(alpha = (0.12f + labWeight * 0.16f) * intensity),
                        Color.Transparent,
                    ),
                    start = Offset(w * 0.15f + beamShift + px, 0f),
                    end = Offset(w * 0.85f - beamShift - px, h),
                ),
            )

            // 2. 三枚高饱和体积光核（随场景平滑漂移）
            val focalY = h * (0.40f + 0.04f * sin(sceneProgress * 1.2f))
            val orb1 = Offset(
                x = w * 0.30f + cos(phase.toDouble() + sceneProgress * 0.8).toFloat() * w * 0.16f + px,
                y = focalY - h * 0.10f + sin(phase.toDouble() * 0.8).toFloat() * h * 0.07f + py,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colorA.copy(alpha = (0.46f + labWeight * 0.24f) * intensity), Color.Transparent),
                    center = orb1,
                    radius = minDim * 0.68f,
                ),
                radius = minDim * 0.68f,
                center = orb1,
            )

            val orb2 = Offset(
                x = w * 0.72f - cos(phase.toDouble() * 0.9 + sceneProgress).toFloat() * w * 0.16f - px * 0.8f,
                y = focalY + h * 0.06f + sin(phase.toDouble() + 0.7).toFloat() * h * 0.08f + py * 0.7f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colorB.copy(alpha = (0.40f + labWeight * 0.26f) * intensity), Color.Transparent),
                    center = orb2,
                    radius = minDim * 0.64f,
                ),
                radius = minDim * 0.64f,
                center = orb2,
            )

            val orb3 = Offset(
                x = w * 0.50f + sin(phase.toDouble() * 0.7 + sceneProgress * 1.1).toFloat() * w * 0.18f + px * 0.5f,
                y = h * 0.66f + cos(phase.toDouble() * 0.6).toFloat() * h * 0.06f - py * 0.4f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colorC.copy(alpha = (0.34f + labWeight * 0.22f) * intensity), Color.Transparent),
                    center = orb3,
                    radius = minDim * 0.60f,
                ),
                radius = minDim * 0.60f,
                center = orb3,
            )

            // 3. 三重三维流体丝绸光带（在第 3 幕液态折射时亮度与对比度拉满）
            val ribbonBoost = 1f + labWeight * 0.85f
            val wave1 = sin(phase.toDouble()).toFloat() * h * 0.05f
            val wave2 = cos(phase.toDouble() * 1.15).toFloat() * h * 0.06f

            ribbon1.reset()
            ribbon1.moveTo(-w * 0.08f, h * 0.36f + wave1 + py * 0.5f)
            ribbon1.cubicTo(
                w * 0.28f, h * 0.16f - wave2,
                w * 0.70f, h * 0.54f + wave1,
                w * 1.08f, h * 0.30f - wave1 - py * 0.5f,
            )
            drawPath(
                path = ribbon1,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        colorA.copy(alpha = (0.34f * ribbonBoost * intensity).coerceAtMost(0.9f)),
                        colorB.copy(alpha = (0.38f * ribbonBoost * intensity).coerceAtMost(0.9f)),
                        Color.Transparent,
                    ),
                ),
                style = Stroke(width = minDim * (0.09f + labWeight * 0.05f), cap = StrokeCap.Round),
            )
            drawPath(
                path = ribbon1,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = (0.28f + labWeight * 0.34f) * (if (isDark) 1f else 0.8f)),
                        colorB.copy(alpha = (0.38f * ribbonBoost * intensity).coerceAtMost(0.95f)),
                        Color.Transparent,
                    ),
                ),
                style = Stroke(width = (2.2f + labWeight * 2.5f).dp.toPx(), cap = StrokeCap.Round),
            )

            ribbon2.reset()
            ribbon2.moveTo(-w * 0.08f, h * 0.56f - wave2 - py * 0.4f)
            ribbon2.cubicTo(
                w * 0.34f, h * 0.68f + wave1,
                w * 0.66f, h * 0.30f - wave2,
                w * 1.08f, h * 0.48f + wave2 + py * 0.4f,
            )
            drawPath(
                path = ribbon2,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        colorC.copy(alpha = (0.30f * ribbonBoost * intensity).coerceAtMost(0.88f)),
                        colorA.copy(alpha = (0.32f * ribbonBoost * intensity).coerceAtMost(0.88f)),
                        Color.Transparent,
                    ),
                ),
                style = Stroke(width = minDim * (0.07f + labWeight * 0.04f), cap = StrokeCap.Round),
            )

            if (labWeight > 0.02f) {
                // 第 3 幕专属高锐度正弦霓虹丝带 + 精密斜线刻度，让液态透镜折射效果达到肉眼震撼级
                val lineColor = (if (isDark) Color.White else Color(0xFF0F172A)).copy(alpha = 0.08f * labWeight)
                val step = 28.dp.toPx()
                var gx = -h * 0.5f
                while (gx < w + h * 0.5f) {
                    drawLine(
                        color = lineColor,
                        start = Offset(gx, h * 0.14f),
                        end = Offset(gx + h * 0.36f, h * 0.78f),
                        strokeWidth = 1.dp.toPx(),
                    )
                    gx += step
                }

                ribbon3.reset()
                for (i in 0..40) {
                    val f = i / 40f
                    val rx = f * w
                    val ry = h * 0.44f + sin(f * 2.5 * PI + phase).toFloat() * h * 0.14f
                    if (i == 0) ribbon3.moveTo(rx, ry) else ribbon3.lineTo(rx, ry)
                }
                drawPath(
                    path = ribbon3,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color(0xFF60A5FA).copy(alpha = 0.85f * labWeight),
                            Color(0xFFF472B6).copy(alpha = 0.88f * labWeight),
                            Color(0xFF34D399).copy(alpha = 0.85f * labWeight),
                            Color(0xFFFBBF24).copy(alpha = 0.82f * labWeight),
                        ),
                    ),
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // 4. 第 2 幕专属空间透视轨道环
            if (orbitWeight > 0.02f) {
                val cx = w * 0.5f + px * 0.4f
                val cy = h * 0.42f + py * 0.3f
                val ringColor = (if (isDark) Color.White else Color(0xFF0F172A)).copy(alpha = 0.08f * orbitWeight)
                drawOval(
                    color = ringColor,
                    topLeft = Offset(cx - minDim * 0.44f, cy - minDim * 0.16f),
                    size = androidx.compose.ui.geometry.Size(minDim * 0.88f, minDim * 0.32f),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                drawOval(
                    color = colorA.copy(alpha = 0.20f * orbitWeight),
                    topLeft = Offset(cx - minDim * 0.34f, cy - minDim * 0.12f),
                    size = androidx.compose.ui.geometry.Size(minDim * 0.68f, minDim * 0.24f),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }

            // 5. 开场斜向聚光扫光束
            if (openingSweep > 0.001f && openingSweep < 0.999f) {
                val sx = -w * 0.3f + w * 1.6f * openingSweep
                val swAlpha = sin(openingSweep * PI).toFloat() * (if (isDark) 0.26f else 0.40f)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = swAlpha), Color.Transparent),
                        start = Offset(sx - 140.dp.toPx(), 0f),
                        end = Offset(sx + 140.dp.toPx(), h),
                    ),
                )
            }

            // 6. 22 颗缓慢呼吸的光学微尘星点
            val moteColor = if (isDark) Color.White else colorA
            for (i in 0 until 22) {
                val seed = i * 1.6180339
                val mx = ((seed * 37.0) % 1.0).toFloat() * w
                val my = ((seed * 73.0) % 0.82).toFloat() * h +
                    sin(phase.toDouble() + i).toFloat() * 7.dp.toPx()
                val localAlpha = (0.12f + 0.30f * if (i % 2 == 0) twinkle else (1f - twinkle)) *
                    (if (isDark) 1f else 0.55f)
                drawCircle(
                    color = moteColor.copy(alpha = localAlpha),
                    radius = (1.0f + (i % 3) * 0.6f).dp.toPx(),
                    center = Offset(mx + px * 0.3f, my + py * 0.3f),
                )
            }
        }

        // 7. 第 3 幕专属巨幅锐利折射背景字（位于 layerBackdrop 内部，拖动液态透镜滑过文字时可清晰看到折射畸变！）
        if (labWeight > 0.01f) {
            Column(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = labWeight
                        translationY = -48.dp.toPx()
                        val s = 0.92f + 0.08f * labWeight
                        scaleX = s
                        scaleY = s
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy((-6).dp),
            ) {
                NexioText(
                    text = "LIQUID",
                    fontSize = 64.sp,
                    lineHeight = 68.sp,
                    fontWeight = FontWeight.Black,
                    color = (if (isDark) Color.White else Color(0xFF0F172A)).copy(alpha = if (isDark) 0.84f else 0.76f),
                )
                NexioText(
                    text = "GLASS",
                    fontSize = 64.sp,
                    lineHeight = 68.sp,
                    fontWeight = FontWeight.Black,
                    color = colorB.copy(alpha = if (isDark) 0.86f else 0.78f),
                )
            }
        }
    }
}

private fun sampleSpectrum(
    t: Float,
    c0: Color,
    c1: Color,
    c2: Color,
    c3: Color,
    c4: Color,
): Color {
    val clamped = t.coerceIn(0f, 4f)
    return when {
        clamped < 1f -> lerp(c0, c1, clamped)
        clamped < 2f -> lerp(c1, c2, clamped - 1f)
        clamped < 3f -> lerp(c2, c3, clamped - 2f)
        else -> lerp(c3, c4, clamped - 3f)
    }
}

/**
 * 精准贴合 G2 圆角矩形/胶囊 SDF 的真实 SoftGlass 液态玻璃修饰符。
 * 通过 `applySoftGlassLive(..., padding = padding, radiusPx = cornerRadius?.toPx())`
 * 彻底杜绝椭圆穿帮，同时在 `None` 档自动优雅回退为高对比度纯净底膜。
 */
@Composable
internal fun Modifier.keynoteLiquidGlass(
    backdrop: GlassBackdrop?,
    shape: Shape,
    cornerRadius: Dp? = null,
    tintColor: Color = Color.Unspecified,
    borderAlpha: Float = 0.42f,
    blurScale: Float = 1f,
): Modifier {
    val isDark = NexioTheme.isDark
    val glassOn = backdrop != null && isRenderEffectSupported() && NexioMaterial.glassEffectsEnabled()
    val resolvedTint = if (tintColor != Color.Unspecified) {
        tintColor
    } else if (isDark) {
        Color(0xFF141824).copy(alpha = if (glassOn) 0.18f else 0.88f)
    } else {
        Color.White.copy(alpha = if (glassOn) 0.28f else 0.92f)
    }
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) borderAlpha else (borderAlpha * 1.5f).coerceAtMost(0.92f)),
            NexioTheme.colorScheme.primary.copy(alpha = borderAlpha * 0.58f),
            Color.White.copy(alpha = if (isDark) borderAlpha * 0.30f else borderAlpha * 0.65f),
        ),
    )

    if (!glassOn || backdrop == null) {
        return this
            .clip(shape)
            .background(resolvedTint)
            .border(width = 1.dp, brush = rimBrush, shape = shape)
    }

    val glassBlur = (NexioMaterial.glassBlurDp() * blurScale).coerceAtLeast(4f)
    val style = NexioMaterial.chromeGlassStyle(
        base = NexioGlassStyle,
        isDark = isDark,
        fill = ThemeFill,
        tone = BrightTone,
    )
    val shapeBlock: () -> Shape = remember(shape) { { shape } }
    val effects: GlassEffectScope.() -> Unit = remember(glassBlur, style, cornerRadius) {
        {
            blur(glassBlur.dp.toPx())
            runtimeShaderEffect(
                key = KEYNOTE_LIQUID_GLASS_KEY,
                shaderString = SOFT_GLASS_LIVE_SHADER,
                uniformShaderName = "content",
            ) {
                applySoftGlassLive(
                    style = style,
                    panelWidth = size.width,
                    panelHeight = size.height,
                    padding = padding,
                    radiusPx = cornerRadius?.toPx(),
                )
            }
        }
    }
    val surfaceOverlay: DrawScope.() -> Unit = remember(resolvedTint) {
        { drawRect(resolvedTint) }
    }
    return this
        .drawBackdrop(
            backdrop = backdrop,
            shadow = null,
            shape = shapeBlock,
            effects = effects,
            onDrawSurface = surfaceOverlay,
        )
        .border(width = 1.dp, brush = rimBrush, shape = shape)
}
