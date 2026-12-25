package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingExperienceMode
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 终章启幕过场动画（跨平台共享实现）：
 * 「四核归心 · 徽标重现与双环光学涟漪 · G2 透明传送门扩幕」。
 *
 * 全程纯 `Canvas` + `graphicsLayer` 驱动，120Hz 零逐帧重组：
 * 1. `0..240ms`：4 枚象征「课表 / 实况 / 服务 / 质感」的克制光核沿螺旋弧线向中心汇聚；
 * 2. `210..620ms`：G2 连续曲率品牌徽标破光弹性重现 + 两圈主题色纤细光学涟漪荡开 + 问候语淡入；
 * 3. `620..1040ms`：徽标轻蓄力回缩后化作 `BlendMode.Clear` 真透明 G2 视窗径向撑满全屏，
 *    在视窗展开瞬间回调 [onTriggerHomeArrival]（宿主可预挂载首页），完成后回调 [onFinaleComplete]。
 *
 * 说明：透明传送门依赖宿主把 [SharedOnboardingHost] 置于共享根全屏 `Box` 最上层，
 * 收尾幕布铺满后宿主会隐藏自身舞台层，`BlendMode.Clear` 即可直接透出底层共享根页面。
 */
@Composable
internal fun SharedOnboardingFinaleOverlay(
    userName: String?,
    courseCount: Int,
    onCurtainOpaque: () -> Unit,
    onFinaleComplete: () -> Unit,
    modifier: Modifier = Modifier,
    mode: OnboardingExperienceMode = OnboardingExperienceMode.FIRST_RUN,
    onTriggerHomeArrival: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current

    val backdropAlpha = remember { Animatable(0f) }
    val converge = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(0.28f) }
    val emblemAlpha = remember { Animatable(0f) }
    val primaryRipple = remember { Animatable(0f) }
    val secondaryRipple = remember { Animatable(0f) }
    val greetingAlpha = remember { Animatable(0f) }
    val portalExpand = remember { Animatable(0f) }

    // 复用 Path 避免 120Hz 绘制期频繁分配对象
    val wavePath1 = remember { Path() }
    val wavePath2 = remember { Path() }
    val glintArcPath = remember { Path() }

    LaunchedEffect(Unit) {
        // 0ms：柔和铺开纯净实底幕布，4 枚光核如星轨般从容旋入中心（460ms）
        launch {
            backdropAlpha.animateTo(1f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
            onCurtainOpaque()
        }
        launch {
            converge.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 460,
                    easing = CubicBezierEasing(0.42f, 0f, 0.18f, 1f),
                ),
            )
        }

        // 380ms：光核柔合瞬间，徽标如丝绸般浮现 + 双层有机液态曲线涟漪错峰缓缓舒展（1150ms）
        delay(380L)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        launch {
            emblemAlpha.animateTo(1f, tween(durationMillis = 240, easing = FastOutSlowInEasing))
        }
        launch {
            emblemScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 190f),
            )
        }
        launch {
            primaryRipple.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 1150,
                    easing = CubicBezierEasing(0.14f, 0.88f, 0.24f, 1.0f),
                ),
            )
        }
        launch {
            delay(230L)
            secondaryRipple.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 1080,
                    easing = CubicBezierEasing(0.16f, 0.86f, 0.26f, 1.0f),
                ),
            )
        }
        launch {
            delay(110L)
            greetingAlpha.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
        }

        // 1200ms：让两道有机液态曲线从容荡开大部分弧度后，问候轻隐、徽标温柔蓄力回缩（150ms）
        delay(820L)
        launch {
            greetingAlpha.animateTo(0f, tween(durationMillis = 230, easing = FastOutSlowInEasing))
        }
        emblemScale.animateTo(
            targetValue = 0.90f,
            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        )

        // 1160ms：G2 透明传送门丝滑扩幕（560ms），视线慢镜头般优雅穿越至底层主页
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        launch {
            emblemScale.animateTo(
                targetValue = 1.36f,
                animationSpec = tween(durationMillis = 320, easing = CubicBezierEasing(0.22f, 0f, 0.25f, 1f)),
            )
        }
        launch {
            emblemAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            )
        }
        launch {
            delay(110L)
            onTriggerHomeArrival()
        }
        portalExpand.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 560,
                easing = CubicBezierEasing(0.22f, 0.92f, 0.28f, 1.0f),
            ),
        )

        onFinaleComplete()
    }

    val surfaceColor = NexioTheme.colorScheme.surface
    val primary = NexioTheme.colorScheme.primary
    val orbColors = listOf(
        primary,
        Color(0xFF2E9E5B),
        primary.copy(alpha = 0.68f),
        NexioTheme.colorScheme.onSurface.copy(alpha = 0.35f),
    )

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // 1. 离屏合成层：绘制纯净幕布 + BlendMode.Clear 真透明 G2 传送门视窗 + 四核光轨 + 双环光学涟漪
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // 必须开启 Offscreen，BlendMode.Clear 才能真正挖透至底层满血主页
                    compositingStrategy = CompositingStrategy.Offscreen
                },
        ) {
            val bgAlpha = backdropAlpha.value
            val portal = portalExpand.value
            val centerX = size.width * 0.5f
            val centerY = size.height * 0.46f

            // 绘制可被透明传送门挖开的纯净底幕
            if (bgAlpha > 0.001f) {
                drawRect(
                    color = surfaceColor.copy(alpha = bgAlpha * (1f - portal * 0.2f).coerceIn(0f, 1f)),
                )
            }

            // 拍 1：4 枚光核沿螺旋弧线向心汇聚（对应课表 / 实况 / 服务 / 质感）
            val c = converge.value
            if (c > 0.001f && c < 0.99f) {
                val maxOrbit = minOf(size.width, size.height) * 0.40f
                val orbAlpha = (1f - ((c - 0.80f) / 0.20f).coerceIn(0f, 1f)) * bgAlpha
                val currentRadius = maxOrbit * (1f - c)
                val spinAngle = c * (PI * 0.92)

                orbColors.forEachIndexed { idx, color ->
                    val baseAngle = idx * (PI / 2.0) + PI / 4.0 + spinAngle
                    val ox = centerX + (cos(baseAngle) * currentRadius).toFloat()
                    val oy = centerY + (sin(baseAngle) * currentRadius).toFloat()
                    val orbSize = (6.5.dp.toPx() * (1f - c * 0.32f)).coerceAtLeast(3.dp.toPx())

                    // 3 颗递减柔光微尾，星轨感更连贯丝滑
                    for (t in 1..3) {
                        val trailAngle = baseAngle - t * 0.13
                        val trailDist = currentRadius + t * 13.dp.toPx() * (1f - c * 0.55f)
                        val tx = centerX + (cos(trailAngle) * trailDist).toFloat()
                        val ty = centerY + (sin(trailAngle) * trailDist).toFloat()
                        drawCircle(
                            color = color.copy(alpha = orbAlpha * (0.36f / t)),
                            radius = orbSize * (1f - t * 0.20f),
                            center = Offset(tx, ty),
                        )
                    }
                    drawCircle(
                        color = color.copy(alpha = orbAlpha),
                        radius = orbSize,
                        center = Offset(ox, oy),
                    )
                }
            }

            // 拍 2：双层有机液态谐波曲线涟漪（平滑贝塞尔闭合波纹 + 反向旋流 + 游走高光流弧）
            val r1Prog = primaryRipple.value
            val r2Prog = secondaryRipple.value
            val baseR = 46.dp.toPx()
            val maxR = minOf(size.width, size.height) * 0.49f

            if (r1Prog > 0.001f && r1Prog < 0.999f) {
                val radius1 = baseR + (maxR - baseR) * r1Prog
                // 波幅随扩散先舒展后渐归平静，宛如液面柔波
                val waveEnvelope = sin(r1Prog * PI).toFloat()
                val amp1 = 6.5.dp.toPx() * waveEnvelope
                val phase1 = r1Prog * (PI * 1.15)
                val alpha1 = ((1f - r1Prog) * (1f - r1Prog) * 0.62f).coerceIn(0f, 1f)

                buildOrganicWavePath(
                    path = wavePath1,
                    cx = centerX,
                    cy = centerY,
                    baseRadius = radius1,
                    primaryAmp = amp1,
                    secondaryAmp = amp1 * 0.45f,
                    phase = phase1,
                )
                drawPath(
                    path = wavePath1,
                    color = primary.copy(alpha = alpha1),
                    style = Stroke(
                        width = (2.1.dp.toPx() * (1f - r1Prog * 0.45f)).coerceAtLeast(0.9.dp.toPx()),
                        cap = StrokeCap.Round,
                    ),
                )

                // 沿主波纹外缘缓慢游走的一段纤细高光流弧，增添光学灵动感
                buildOrganicGlintArcPath(
                    path = glintArcPath,
                    cx = centerX,
                    cy = centerY,
                    baseRadius = radius1,
                    primaryAmp = amp1,
                    secondaryAmp = amp1 * 0.45f,
                    phase = phase1,
                    startAngle = -PI * 0.35 + r1Prog * (PI * 0.85),
                    sweepAngle = PI * 0.48,
                )
                drawPath(
                    path = glintArcPath,
                    color = Color.White.copy(alpha = alpha1 * 0.85f),
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        cap = StrokeCap.Round,
                    ),
                )
            }

            if (r2Prog > 0.001f && r2Prog < 0.999f) {
                val radius2 = baseR + (maxR * 0.84f - baseR) * r2Prog
                val waveEnvelope2 = sin(r2Prog * PI).toFloat()
                val amp2 = 5.2.dp.toPx() * waveEnvelope2
                // 次波纹反向缓慢旋流，与主曲线形成交错柔波层次
                val phase2 = -r2Prog * (PI * 0.95) + PI * 0.4
                val alpha2 = ((1f - r2Prog) * (1f - r2Prog) * 0.40f).coerceIn(0f, 1f)

                buildOrganicWavePath(
                    path = wavePath2,
                    cx = centerX,
                    cy = centerY,
                    baseRadius = radius2,
                    primaryAmp = amp2,
                    secondaryAmp = amp2 * 0.42f,
                    phase = phase2,
                )
                drawPath(
                    path = wavePath2,
                    color = primary.copy(alpha = alpha2),
                    style = Stroke(
                        width = (1.5.dp.toPx() * (1f - r2Prog * 0.35f)).coerceAtLeast(0.8.dp.toPx()),
                        cap = StrokeCap.Round,
                    ),
                )
            }

            // 拍 3：G2 连续圆角透明视窗从徽标中心径向撑满屏幕，直露底层首页
            if (portal > 0.001f) {
                val startBox = 88.dp.toPx()
                val diag = hypot(size.width.toDouble(), size.height.toDouble()).toFloat() * 1.12f
                val w = startBox + (diag - startBox) * portal
                val h = startBox + (diag - startBox) * portal
                val corner = (28.dp.toPx() + 180.dp.toPx() * portal).coerceAtMost(w * 0.42f)
                val topLeft = Offset(centerX - w * 0.5f, centerY - h * 0.5f)
                val rectSize = Size(w, h)

                // 挖出真透明传送门
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = topLeft,
                    size = rectSize,
                    cornerRadius = CornerRadius(corner, corner),
                    blendMode = BlendMode.Clear,
                )

                // 传送门双层棱镜虹膜光边（主色 + 青绿/紫微错位色散光环，随扩张至屏幕外自然淡隐）
                val edgeAlpha = ((1f - portal) * 0.85f).coerceIn(0f, 1f)
                if (edgeAlpha > 0.01f) {
                    val strokeW = (3.0.dp.toPx() * (1f - portal * 0.45f)).coerceAtLeast(1.1f)
                    drawRoundRect(
                        color = primary.copy(alpha = edgeAlpha),
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = strokeW),
                    )
                    val offsetPx = 4.dp.toPx() * (1f - portal * 0.5f)
                    drawRoundRect(
                        color = Color(0xFF19C79B).copy(alpha = edgeAlpha * 0.52f),
                        topLeft = Offset(topLeft.x - offsetPx, topLeft.y - offsetPx),
                        size = Size(rectSize.width + offsetPx * 2f, rectSize.height + offsetPx * 2f),
                        cornerRadius = CornerRadius(corner + offsetPx, corner + offsetPx),
                        style = Stroke(width = (strokeW * 0.65f).coerceAtLeast(0.8f)),
                    )
                    drawRoundRect(
                        color = Color(0xFF7C6BFF).copy(alpha = edgeAlpha * 0.40f),
                        topLeft = Offset(topLeft.x + offsetPx, topLeft.y + offsetPx),
                        size = Size(
                            (rectSize.width - offsetPx * 2f).coerceAtLeast(1f),
                            (rectSize.height - offsetPx * 2f).coerceAtLeast(1f),
                        ),
                        cornerRadius = CornerRadius((corner - offsetPx).coerceAtLeast(0f), (corner - offsetPx).coerceAtLeast(0f)),
                        style = Stroke(width = (strokeW * 0.55f).coerceAtLeast(0.8f)),
                    )
                }
            }
        }

        // 2. 中央品牌徽标重现 + 温情定锚文案（与开屏第 1 幕同源，完成首尾闭环）
        Column(
            modifier = Modifier
                .graphicsLayer {
                    // 视觉中心对齐 Canvas 的 centerY = 0.46f
                    translationY = -28.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .graphicsLayer {
                        val s = emblemScale.value
                        scaleX = s
                        scaleY = s
                        alpha = emblemAlpha.value
                    },
            ) {
                SharedOnboardingBrandEmblem(
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 28.dp,
                    borderColor = primary.copy(alpha = 0.30f),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Column(
                modifier = Modifier.graphicsLayer {
                    val ga = greetingAlpha.value
                    alpha = ga
                    translationY = 12.dp.toPx() * (1f - ga)
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val headline = when {
                    mode == OnboardingExperienceMode.MAJOR_UPDATE && !userName.isNullOrBlank() ->
                        "焕新就绪，$userName"
                    mode == OnboardingExperienceMode.MAJOR_UPDATE ->
                        "全新视界已就绪"
                    !userName.isNullOrBlank() ->
                        "一切就绪，$userName"
                    else ->
                        "一切就绪，开启拾光"
                }
                val subline = when {
                    mode == OnboardingExperienceMode.MAJOR_UPDATE ->
                        OnboardingReleaseConfig.releaseBadge
                    courseCount > 0 ->
                        "已为你载入 $courseCount 门课程与校园服务"
                    else -> null
                }
                NexioText(
                    text = headline,
                    style = NexioTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                if (!subline.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    NexioText(
                        text = subline,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

/**
 * 构建平滑的有机液态闭合谐波曲线：通过 3 瓣 + 5 瓣谐波微幅扰动与中点二次贝塞尔拟合，
 * 在 120Hz 下呈现丝绸般流动的水波涟漪而非生硬正圆。
 */
private fun buildOrganicWavePath(
    path: Path,
    cx: Float,
    cy: Float,
    baseRadius: Float,
    primaryAmp: Float,
    secondaryAmp: Float,
    phase: Double,
    samples: Int = 48,
) {
    path.reset()
    val xs = FloatArray(samples)
    val ys = FloatArray(samples)
    for (i in 0 until samples) {
        val theta = (i.toDouble() / samples) * (2.0 * PI)
        val r = baseRadius +
            primaryAmp * sin(3.0 * theta + phase).toFloat() +
            secondaryAmp * cos(5.0 * theta - 1.35 * phase).toFloat()
        xs[i] = cx + (cos(theta) * r).toFloat()
        ys[i] = cy + (sin(theta) * r).toFloat()
    }
    val startMidX = (xs[samples - 1] + xs[0]) * 0.5f
    val startMidY = (ys[samples - 1] + ys[0]) * 0.5f
    path.moveTo(startMidX, startMidY)
    for (i in 0 until samples) {
        val next = (i + 1) % samples
        val midX = (xs[i] + xs[next]) * 0.5f
        val midY = (ys[i] + ys[next]) * 0.5f
        path.quadraticTo(xs[i], ys[i], midX, midY)
    }
    path.close()
}

/**
 * 构建贴合在主波纹曲线上的局部高光流弧。
 */
private fun buildOrganicGlintArcPath(
    path: Path,
    cx: Float,
    cy: Float,
    baseRadius: Float,
    primaryAmp: Float,
    secondaryAmp: Float,
    phase: Double,
    startAngle: Double,
    sweepAngle: Double,
    segments: Int = 20,
) {
    path.reset()
    for (i in 0..segments) {
        val t = i.toDouble() / segments
        val theta = startAngle + sweepAngle * t
        val r = baseRadius +
            primaryAmp * sin(3.0 * theta + phase).toFloat() +
            secondaryAmp * cos(5.0 * theta - 1.35 * phase).toFloat()
        val x = cx + (cos(theta) * r).toFloat()
        val y = cy + (sin(theta) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
}
