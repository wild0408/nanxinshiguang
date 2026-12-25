package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingExperienceMode
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.app_name
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * 阶段 1 · 破晓星轨光学迎宾舞台（四端统一实现）。
 *
 * 视觉编排：
 * - 底层体积极光光场（3 枚呼吸极光团沿李萨如轨道缓慢游走，暗色呈深空星云、浅色呈晨光折射）；
 * - 精密光学星轨环 + 旋转扫光高光弧环绕中央 G2 连续曲率品牌徽标；
 * - 轻触徽标触发同心光学冲击波（Shockwave）、弹性回弹与四周浮岛径向涟漪；
 * - 自动适配「首次安装 / 重大版本焕新 / 手动重播」三种模式，重大更新时老用户自动呈现版本徽章与亮点浮岛。
 */
@Composable
internal fun SharedOnboardingWelcomeStage(
    mode: OnboardingExperienceMode,
    isAlreadyBound: Boolean,
    boundUserName: String?,
    onRequestLogin: () -> Unit,
    onContinueWithoutLogin: () -> Unit,
    onSkipDirectToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMajorUpdate = mode == OnboardingExperienceMode.MAJOR_UPDATE
    var emblemEntered by remember { mutableStateOf(false) }
    var rippleToken by remember { mutableIntStateOf(0) }
    var rippleActive by remember { mutableStateOf(false) }
    val shockwave = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        emblemEntered = true
        delay(280L)
        shockwave.snapTo(0f)
        shockwave.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1200, easing = CubicBezierEasing(0.16f, 0.88f, 0.24f, 1f)),
        )
    }
    LaunchedEffect(rippleToken) {
        if (rippleToken > 0) {
            rippleActive = true
            shockwave.snapTo(0f)
            shockwave.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 920, easing = CubicBezierEasing(0.14f, 0.86f, 0.22f, 1f)),
            )
            rippleActive = false
        }
    }

    val infinite = rememberInfiniteTransition(label = "welcomeOpticalField")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "welcomeOrbitAngle",
    )
    val breathPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "welcomeBreathPhase",
    )
    val ctaSheen by infinite.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, delayMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "welcomeCtaSheen",
    )
    val livePulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "welcomeLivePulse",
    )

    val emblemScale by animateFloatAsState(
        targetValue = if (!emblemEntered) 0.72f else if (rippleActive) 0.93f else 1f,
        animationSpec = SharedOnboardingMotion.HeroPopSpring,
        label = "sharedOnboardingEmblemScale",
    )
    val islandSpread by animateFloatAsState(
        targetValue = if (rippleActive) 1.09f else 1f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 250f),
        label = "sharedOnboardingIslandSpread",
    )

    val isDark = NexioTheme.isDark
    val primary = NexioTheme.colorScheme.primary
    val secondaryGlow = if (isDark) Color(0xFF2ED58A) else Color(0xFF1EB980)
    val tertiaryGlow = if (isDark) Color(0xFF8B7CFF) else Color(0xFF6C63FF)
    val gridDotColor = NexioTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.065f else 0.045f)
    val orbitRingColor = NexioTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.08f else 0.06f)
    val emblemShape = remember { ContinuousRoundedRectangle(30.dp) }

    val badgeLabel = when (mode) {
        OnboardingExperienceMode.MAJOR_UPDATE -> OnboardingReleaseConfig.releaseBadge
        OnboardingExperienceMode.MANUAL_REPLAY -> "重温 · ${OnboardingReleaseConfig.releaseBadge}"
        OnboardingExperienceMode.FIRST_RUN -> "南信大校园数字伴侣"
    }
    val highlights = OnboardingReleaseConfig.releaseHighlights
    val chip1Label = if (isMajorUpdate) highlights.getOrElse(0) { "液态玻璃 · 光学重构" } else "今日 · 3 节课"
    val chip2Label = if (isMajorUpdate) highlights.getOrElse(1) { "Bento 卡片 · 形变转场" } else "实况 · 剩 28 分"
    val chip3Label = if (isMajorUpdate) highlights.getOrElse(2) { "四端统一 · 校园 VPN 隧道" } else "一卡通 · 场馆 · 电费 · 自动隧道"

    Box(modifier = modifier.fillMaxSize()) {
        // 1. 体积极光 + 精密光学刻度 + 冲击波纹背景画布（纯绘制层，120Hz 零重组）
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.34f
            val minDim = minOf(size.width, size.height)

            // 极光三原色漫射团（李萨如缓慢漂移）
            val alphaScale = if (isDark) 1f else 0.62f
            val drift1 = Offset(
                x = cx + cos(breathPhase.toDouble()).toFloat() * minDim * 0.14f,
                y = cy - minDim * 0.06f + sin(breathPhase.toDouble() * 0.8).toFloat() * minDim * 0.07f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.28f * alphaScale), Color.Transparent),
                    center = drift1,
                    radius = minDim * 0.56f,
                ),
                radius = minDim * 0.56f,
                center = drift1,
            )

            val drift2 = Offset(
                x = cx - cos(breathPhase.toDouble() * 0.9 + 1.2).toFloat() * minDim * 0.18f,
                y = cy + minDim * 0.08f + sin(breathPhase.toDouble()).toFloat() * minDim * 0.06f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryGlow.copy(alpha = 0.20f * alphaScale), Color.Transparent),
                    center = drift2,
                    radius = minDim * 0.48f,
                ),
                radius = minDim * 0.48f,
                center = drift2,
            )

            val drift3 = Offset(
                x = cx + sin(breathPhase.toDouble() * 0.7 + 2.4).toFloat() * minDim * 0.15f,
                y = cy - minDim * 0.12f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(tertiaryGlow.copy(alpha = 0.16f * alphaScale), Color.Transparent),
                    center = drift3,
                    radius = minDim * 0.42f,
                ),
                radius = minDim * 0.42f,
                center = drift3,
            )

            // 精密点阵刻度
            val step = 30.dp.toPx()
            val dotR = 1.05.dp.toPx()
            var y = step
            while (y < size.height * 0.66f) {
                var x = step
                while (x < size.width) {
                    val dist = kotlin.math.hypot((x - cx).toDouble(), (y - cy).toDouble()).toFloat()
                    val fade = (1f - (dist / (minDim * 0.75f))).coerceIn(0.15f, 1f)
                    drawCircle(
                        color = gridDotColor.copy(alpha = gridDotColor.alpha * fade),
                        radius = dotR,
                        center = Offset(x, y),
                    )
                    x += step
                }
                y += step
            }

            // 双层同心光学星轨环 + 旋转扫光弧
            val innerOrbit = 82.dp.toPx()
            val outerOrbit = 122.dp.toPx()
            drawCircle(
                color = orbitRingColor,
                radius = innerOrbit,
                center = Offset(cx, cy),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = orbitRingColor.copy(alpha = orbitRingColor.alpha * 0.65f),
                radius = outerOrbit,
                center = Offset(cx, cy),
                style = Stroke(width = 0.8.dp.toPx()),
            )
            rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.18f to primary.copy(alpha = 0.55f),
                        0.28f to Color.White.copy(alpha = if (isDark) 0.75f else 0.9f),
                        0.36f to Color.Transparent,
                        1.0f to Color.Transparent,
                        center = Offset(cx, cy),
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(cx - innerOrbit, cy - innerOrbit),
                    size = androidx.compose.ui.geometry.Size(innerOrbit * 2f, innerOrbit * 2f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            rotate(degrees = -orbitAngle * 0.65f + 120f, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.12f to secondaryGlow.copy(alpha = 0.42f),
                        0.22f to Color.Transparent,
                        1.0f to Color.Transparent,
                        center = Offset(cx, cy),
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(cx - outerOrbit, cy - outerOrbit),
                    size = androidx.compose.ui.geometry.Size(outerOrbit * 2f, outerOrbit * 2f),
                    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // 交互冲击波纹（开屏初现 & 点击徽标触发）
            val sw = shockwave.value
            if (sw > 0.001f && sw < 0.999f) {
                val swRadius = 52.dp.toPx() + minDim * 0.46f * sw
                val swAlpha = ((1f - sw) * (1f - sw) * 0.65f).coerceIn(0f, 1f)
                drawCircle(
                    color = primary.copy(alpha = swAlpha),
                    radius = swRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = (2.6.dp.toPx() * (1f - sw * 0.5f)).coerceAtLeast(0.8.dp.toPx())),
                )
                val swInner = (sw - 0.14f).coerceAtLeast(0f)
                if (swInner > 0.001f) {
                    drawCircle(
                        color = secondaryGlow.copy(alpha = ((1f - swInner) * (1f - swInner) * 0.42f).coerceIn(0f, 1f)),
                        radius = 48.dp.toPx() + minDim * 0.36f * swInner,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.3.dp.toPx()),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(0.55f))

            // 顶部版本 / 焕新光晕胶囊
            Row(
                modifier = Modifier
                    .onboardingStaggeredEntrance(delayMillis = 60, offsetY = 10.dp)
                    .clip(ContinuousCapsule)
                    .background(
                        if (isMajorUpdate) primary.copy(alpha = if (isDark) 0.22f else 0.12f)
                        else NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.82f),
                    )
                    .border(
                        width = 0.75.dp,
                        color = if (isMajorUpdate) primary.copy(alpha = 0.42f)
                        else NexioTheme.colorScheme.outline.copy(alpha = 0.22f),
                        shape = ContinuousCapsule,
                    )
                    .padding(horizontal = 13.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer { alpha = livePulse }
                        .clip(ContinuousCapsule)
                        .background(if (isMajorUpdate) secondaryGlow else primary),
                )
                NexioText(
                    text = badgeLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isMajorUpdate) primary else NexioTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.weight(0.45f))

            // 中央光学舞台：旋转高光边框品牌徽标 + 3 枚悬浮玻璃浮岛
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(256.dp),
                contentAlignment = Alignment.Center,
            ) {
                FloatingPreviewChip(
                    dotColor = primary,
                    label = chip1Label,
                    pulseAlpha = livePulse,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 8.dp, y = 20.dp)
                        .onboardingStaggeredEntrance(delayMillis = 150, offsetY = 14.dp)
                        .onboardingGentleFloating(
                            amplitude = 4.5.dp,
                            durationMillis = 3200,
                            initialDirection = 1f,
                        )
                        .graphicsLayer {
                            translationX = -(islandSpread - 1f) * 150f
                            translationY = -(islandSpread - 1f) * 95f
                        },
                )

                FloatingPreviewChip(
                    dotColor = secondaryGlow,
                    label = chip2Label,
                    pulseAlpha = livePulse,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-6).dp, y = 42.dp)
                        .onboardingStaggeredEntrance(delayMillis = 230, offsetY = 14.dp)
                        .onboardingGentleFloating(
                            amplitude = 5.dp,
                            durationMillis = 3700,
                            initialDirection = -1f,
                        )
                        .graphicsLayer {
                            translationX = (islandSpread - 1f) * 150f
                            translationY = -(islandSpread - 1f) * 75f
                        },
                )

                FloatingPreviewChip(
                    dotColor = tertiaryGlow,
                    label = chip3Label,
                    pulseAlpha = 1f,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-10).dp)
                        .onboardingStaggeredEntrance(delayMillis = 300, offsetY = 16.dp)
                        .onboardingGentleFloating(
                            amplitude = 3.5.dp,
                            durationMillis = 4100,
                            initialDirection = 1f,
                        )
                        .graphicsLayer {
                            translationY = (islandSpread - 1f) * 130f
                        },
                )

                // 中央主角：3D 悬浮感 G2 品牌徽标（可点击触发冲击波）
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .graphicsLayer {
                            scaleX = emblemScale
                            scaleY = emblemScale
                        }
                        .clip(emblemShape)
                        .border(
                            width = 1.25.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDark) 0.42f else 0.85f),
                                    primary.copy(alpha = 0.45f),
                                    secondaryGlow.copy(alpha = 0.35f),
                                ),
                            ),
                            shape = emblemShape,
                        )
                        .pressSpringClickable(
                            pressedScale = 0.91f,
                            hapticOnClick = true,
                            onClick = { rippleToken++ },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    SharedOnboardingBrandEmblem(
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 30.dp,
                        borderColor = Color.Transparent,
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 品牌主标题与副标题
            val heroTitle = when {
                isMajorUpdate && !boundUserName.isNullOrBlank() -> "欢迎回来，$boundUserName"
                isMajorUpdate -> "${stringResource(Res.string.app_name)} · 焕新而来"
                else -> stringResource(Res.string.app_name)
            }
            val heroSubtitle = when {
                isMajorUpdate -> OnboardingReleaseConfig.releaseSubtitle
                isAlreadyBound && !boundUserName.isNullOrBlank() ->
                    "欢迎回来，$boundUserName · 准备好重温校园日常了吗"
                else -> "为南信大打造，克制而流畅的课表与校园日常"
            }

            NexioText(
                text = heroTitle,
                style = NexioTheme.textStyles.title1,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.onboardingStaggeredEntrance(delayMillis = 240, offsetY = 18.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            NexioText(
                text = heroSubtitle,
                style = NexioTheme.textStyles.body1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .onboardingStaggeredEntrance(delayMillis = 310, offsetY = 16.dp),
            )

            Spacer(modifier = Modifier.weight(1.1f))

            // 底部操作区：带扫光流辉的主按钮 + 极轻次要入口
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onboardingStaggeredEntrance(delayMillis = 380, offsetY = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val primaryButtonShape = remember { ContinuousRoundedRectangle(18.dp) }
                val primaryBtnText = when {
                    isMajorUpdate -> "探索本次焕新"
                    isAlreadyBound -> "开启新版体验"
                    else -> "登录统一门户"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(primaryButtonShape)
                        .background(primary)
                        .pressSpringClickable(
                            pressedScale = 0.96f,
                            hapticOnClick = true,
                            onClick = {
                                if (isMajorUpdate || isAlreadyBound) {
                                    onContinueWithoutLogin()
                                } else {
                                    onRequestLogin()
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    // 细腻扫光高光带
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sheenX = size.width * ctaSheen
                        val band = size.width * 0.36f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.22f),
                                    Color.Transparent,
                                ),
                                start = Offset(sheenX - band, 0f),
                                end = Offset(sheenX + band, size.height),
                            ),
                        )
                    }
                    NexioText(
                        text = primaryBtnText,
                        style = NexioTheme.textStyles.button,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onPrimary,
                    )
                }

                val secondaryText = when {
                    isMajorUpdate -> "直接进入主页"
                    isAlreadyBound -> "切换或重新绑定账号"
                    else -> "暂不登录，先体验一下"
                }
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(14.dp))
                        .pressSpringClickable(
                            pressedScale = 0.94f,
                            hapticOnClick = true,
                            onClick = {
                                when {
                                    isMajorUpdate -> onSkipDirectToHome()
                                    isAlreadyBound -> onRequestLogin()
                                    else -> onContinueWithoutLogin()
                                }
                            },
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = secondaryText,
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

@Composable
private fun FloatingPreviewChip(
    dotColor: Color,
    label: String,
    pulseAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val isDark = NexioTheme.isDark
    val bgColor = NexioTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.78f else 0.88f)
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        NexioTheme.colorScheme.outline.copy(alpha = 0.20f)
    }
    Row(
        modifier = modifier
            .clip(ContinuousCapsule)
            .background(bgColor)
            .border(width = 0.75.dp, color = borderColor, shape = ContinuousCapsule)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .graphicsLayer { alpha = pulseAlpha }
                .clip(ContinuousCapsule)
                .background(dotColor),
        )
        NexioText(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}
