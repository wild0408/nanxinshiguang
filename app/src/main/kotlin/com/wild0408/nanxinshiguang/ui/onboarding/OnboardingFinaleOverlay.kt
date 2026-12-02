package com.wild0408.nanxinshiguang.ui.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * 终章启幕过场动画：「四核归心 · 徽标重现与双环光学涟漪 · G2 透明传送门扩幕」。
 *
 * 全程纯 `Canvas` + `graphicsLayer` 驱动，120Hz 零逐帧重组：
 * 1. `0..240ms`：4 枚象征「课表 / 实况 / 服务 / 质感」的克制光核沿螺旋弧线向中心汇聚；
 * 2. `210..620ms`：G2 连续曲率 App 徽标破光弹性重现 + 两圈 `#3482FF` 纤细光学折射环荡开 + 问候语淡入；
 * 3. `620..1040ms`：徽标轻蓄力回缩后化作 `BlendMode.Clear` 真透明 G2 视窗径向撑满全屏，
 *    在视窗展开瞬间回调 [onTriggerHomeArrival] 接力首页三段式立体进场，完成后回调 [onFinaleComplete]。
 */
@Composable
fun OnboardingFinaleOverlay(
    userName: String?,
    courseCount: Int,
    onCurtainOpaque: () -> Unit,
    onTriggerHomeArrival: () -> Unit,
    onFinaleComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val backdropAlpha = remember { Animatable(0f) }
    val converge = remember { Animatable(0f) }
    val emblemScale = remember { Animatable(0.28f) }
    val emblemAlpha = remember { Animatable(0f) }
    val pulseRing = remember { Animatable(0f) }
    val greetingAlpha = remember { Animatable(0f) }
    val portalExpand = remember { Animatable(0f) }

    val appIconBitmap = remember(context) {
        runCatching {
            context.packageManager.getApplicationIcon(context.packageName)
                .toBitmap(width = 256, height = 256)
                .asImageBitmap()
        }.getOrNull()
    }

    LaunchedEffect(Unit) {
        // 0ms：迅速建立纯净实底幕布并启动 4 枚光核向心螺旋汇聚
        launch {
            backdropAlpha.animateTo(1f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
            onCurtainOpaque()
        }
        launch {
            converge.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 270,
                    easing = CubicBezierEasing(0.32f, 0f, 0.22f, 1f),
                ),
            )
        }

        // 210ms：光核汇合，徽标破光重现 + 双环光学涟漪 + 温情问候淡入
        delay(210L)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        launch {
            emblemAlpha.animateTo(1f, tween(durationMillis = 150))
        }
        launch {
            emblemScale.animateTo(
                targetValue = 1.0f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 290f),
            )
        }
        launch {
            pulseRing.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            )
        }
        launch {
            delay(70L)
            greetingAlpha.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        }

        // 620ms：短暂呼吸停顿后，徽标轻微蓄力回缩（85ms）
        delay(410L)
        launch {
            greetingAlpha.animateTo(0f, tween(durationMillis = 130))
        }
        emblemScale.animateTo(
            targetValue = 0.88f,
            animationSpec = tween(durationMillis = 85, easing = FastOutSlowInEasing),
        )

        // 705ms：G2 透明传送门径向撑开，徽标顺势放大柔化淡出，穿门进入主页
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        launch {
            emblemScale.animateTo(
                targetValue = 1.42f,
                animationSpec = tween(durationMillis = 220, easing = CubicBezierEasing(0.2f, 0f, 0.2f, 1f)),
            )
        }
        launch {
            emblemAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 170, easing = FastOutSlowInEasing),
            )
        }
        launch {
            delay(45L)
            onTriggerHomeArrival()
        }
        portalExpand.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 360,
                easing = CubicBezierEasing(0.20f, 1.0f, 0.36f, 1.0f),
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
                val maxOrbit = minOf(size.width, size.height) * 0.38f
                val orbAlpha = (1f - ((c - 0.78f) / 0.22f).coerceIn(0f, 1f)) * bgAlpha
                val currentRadius = maxOrbit * (1f - c)
                val spinAngle = c * (PI * 0.72)

                orbColors.forEachIndexed { idx, color ->
                    val baseAngle = idx * (PI / 2.0) + PI / 4.0 + spinAngle
                    val ox = centerX + (cos(baseAngle) * currentRadius).toFloat()
                    val oy = centerY + (sin(baseAngle) * currentRadius).toFloat()
                    val orbSize = (6.5.dp.toPx() * (1f - c * 0.35f)).coerceAtLeast(3.dp.toPx())

                    // 极淡柔和拖尾点（2 颗）
                    for (t in 1..2) {
                        val trailAngle = baseAngle - t * 0.14
                        val trailDist = currentRadius + t * 14.dp.toPx() * (1f - c * 0.6f)
                        val tx = centerX + (cos(trailAngle) * trailDist).toFloat()
                        val ty = centerY + (sin(trailAngle) * trailDist).toFloat()
                        drawCircle(
                            color = color.copy(alpha = orbAlpha * (0.34f / t)),
                            radius = orbSize * (1f - t * 0.25f),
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

            // 拍 2：两圈纤细锋利的 #3482FF 液态光学折射环
            val ringP = pulseRing.value
            if (ringP > 0.001f && ringP < 0.999f) {
                val baseR = 46.dp.toPx()
                val maxR = minOf(size.width, size.height) * 0.48f

                // 主光学环
                val r1 = baseR + (maxR - baseR) * ringP
                val a1 = ((1f - ringP) * (1f - ringP) * 0.55f).coerceIn(0f, 1f)
                drawCircle(
                    color = primary.copy(alpha = a1),
                    radius = r1,
                    center = Offset(centerX, centerY),
                    style = Stroke(width = (2.2.dp.toPx() * (1f - ringP * 0.5f)).coerceAtLeast(0.8.dp.toPx())),
                )

                // 次光学环（略滞后，形成液态波纹层次）
                val ring2 = ((ringP - 0.16f) / 0.84f).coerceIn(0f, 1f)
                if (ring2 > 0.001f) {
                    val r2 = baseR + (maxR * 0.78f - baseR) * ring2
                    val a2 = ((1f - ring2) * (1f - ring2) * 0.34f).coerceIn(0f, 1f)
                    drawCircle(
                        color = primary.copy(alpha = a2),
                        radius = r2,
                        center = Offset(centerX, centerY),
                        style = Stroke(width = 1.2.dp.toPx()),
                    )
                }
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

                // 传送门扩张光边（随扩张至屏幕外自然淡隐）
                val edgeAlpha = ((1f - portal) * 0.72f).coerceIn(0f, 1f)
                if (edgeAlpha > 0.01f) {
                    drawRoundRect(
                        color = primary.copy(alpha = edgeAlpha),
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = (2.6.dp.toPx() * (1f - portal * 0.5f)).coerceAtLeast(1f)),
                    )
                }
            }
        }

        // 2. 中央 G2 徽标重现 + 温情定锚文案（与开屏第 1 幕完全同源，完成首尾闭环）
        Column(
            modifier = Modifier
                .graphicsLayer {
                    // 视觉中心对齐 Canvas 的 centerY = 0.46f
                    translationY = -28.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val emblemShape = ContinuousRoundedRectangle(28.dp)
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .graphicsLayer {
                        val s = emblemScale.value
                        scaleX = s
                        scaleY = s
                        alpha = emblemAlpha.value
                    }
                    .clip(emblemShape)
                    .background(NexioTheme.colorScheme.surfaceContainerHigh)
                    .border(
                        width = 1.dp,
                        color = primary.copy(alpha = 0.30f),
                        shape = emblemShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (appIconBitmap != null) {
                    Image(
                        bitmap = appIconBitmap,
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Image(
                        painter = painterResource(R.mipmap.ic_launcher),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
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
                NexioText(
                    text = if (!userName.isNullOrBlank()) "一切就绪，$userName" else "一切就绪，开启拾光",
                    style = NexioTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                if (courseCount > 0) {
                    Spacer(modifier = Modifier.height(5.dp))
                    NexioText(
                        text = "已为你载入 $courseCount 门课程与校园服务",
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}
