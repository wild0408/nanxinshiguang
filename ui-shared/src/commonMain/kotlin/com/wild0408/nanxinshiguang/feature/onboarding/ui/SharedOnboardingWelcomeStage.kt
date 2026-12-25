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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingExperienceMode
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.app_name
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * 阶段 1 · 破晓光学聚焦 · 液态玻璃迎宾舞台（四端统一实现）。
 *
 * - 开场 1.2 秒电影级入场：斜向棱镜扫光 + 中央 112dp 品牌徽标光学对焦（Blur 18dp → 0dp）+ 同心色散冲击波；
 * - 3 块真正的 SoftGlass 液态玻璃微缩活体卡片悬浮环绕，实时折射后方极光丝绸光带；
 * - 响应指针/触控视差偏移，点击中央徽标释放三色色散冲击波与浮岛径向回弹；
 * - 宽屏自动居中约束于 520dp 黄金舞台。
 */
@Composable
internal fun SharedOnboardingWelcomeStage(
    mode: OnboardingExperienceMode,
    auroraBackdrop: GlassBackdrop?,
    pointerParallax: Offset,
    isAlreadyBound: Boolean,
    boundUserName: String?,
    onRequestLogin: () -> Unit,
    onContinueWithoutLogin: () -> Unit,
    onSkipDirectToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isMajorUpdate = mode == OnboardingExperienceMode.MAJOR_UPDATE
    var rippleToken by remember { mutableIntStateOf(0) }
    var rippleActive by remember { mutableStateOf(false) }

    val focusProgress = remember { Animatable(0f) }
    val openingSweep = remember { Animatable(0f) }
    val shockwave = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        launch {
            openingSweep.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1050, easing = CubicBezierEasing(0.22f, 0.85f, 0.30f, 1f)),
            )
        }
        launch {
            delay(100L)
            focusProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.74f, stiffness = 170f),
            )
        }
        launch {
            delay(360L)
            shockwave.snapTo(0f)
            shockwave.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1250, easing = CubicBezierEasing(0.14f, 0.88f, 0.22f, 1f)),
            )
        }
    }

    LaunchedEffect(rippleToken) {
        if (rippleToken > 0) {
            rippleActive = true
            shockwave.snapTo(0f)
            shockwave.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 980, easing = CubicBezierEasing(0.14f, 0.86f, 0.22f, 1f)),
            )
            rippleActive = false
        }
    }

    val infinite = rememberInfiniteTransition(label = "welcomeHeroOptical")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "welcomeOrbitAngle",
    )
    val ctaSheen by infinite.animateFloat(
        initialValue = -0.45f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, delayMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "welcomeCtaSheen",
    )
    val livePulse by infinite.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "welcomeLivePulse",
    )

    val islandSpread by animateFloatAsState(
        targetValue = if (rippleActive) 1.11f else 1f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 240f),
        label = "welcomeIslandSpread",
    )

    val isDark = NexioTheme.isDark
    val primary = NexioTheme.colorScheme.primary
    val emerald = Color(0xFF19C79B)
    val violet = Color(0xFF7C6BFF)
    val ringBase = NexioTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.10f else 0.07f)
    val emblemShape = remember { ContinuousRoundedRectangle(32.dp) }

    val badgeLabel = when (mode) {
        OnboardingExperienceMode.MAJOR_UPDATE -> OnboardingReleaseConfig.releaseBadge
        OnboardingExperienceMode.MANUAL_REPLAY -> "重温 · ${OnboardingReleaseConfig.releaseBadge}"
        OnboardingExperienceMode.FIRST_RUN -> "南信大校园数字伴侣 · Liquid Glass"
    }
    val highlights = OnboardingReleaseConfig.releaseHighlights
    val chip1Title = if (isMajorUpdate) "液态玻璃" else "今日课表"
    val chip1Sub = if (isMajorUpdate) highlights.getOrElse(0) { "光学折射重构" } else "3 节课 · 明德楼"
    val chip2Title = if (isMajorUpdate) "形变转场" else "实时实况"
    val chip2Sub = if (isMajorUpdate) highlights.getOrElse(1) { "Bento 卡片直达" } else "剩 28 分 · 高数 A"
    val chip3Label = if (isMajorUpdate) {
        highlights.getOrElse(2) { "四端统一 · 校园 VPN 自动隧道" }
    } else {
        "一卡通 · 场馆预约 · 电费 · 校园 VPN 隧道"
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // 1. 全屏开场棱镜扫光 + 中央星轨环 + 三色色散冲击波
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f + pointerParallax.x * 16.dp.toPx()
            val cy = size.height * 0.36f + pointerParallax.y * 12.dp.toPx()
            val minDim = minOf(size.width, size.height)

            // 开场斜向光学扫光束
            val sweep = openingSweep.value
            if (sweep > 0.001f && sweep < 0.999f) {
                val sx = -size.width * 0.3f + size.width * 1.6f * sweep
                val alpha = kotlin.math.sin(sweep * kotlin.math.PI).toFloat() * (if (isDark) 0.24f else 0.36f)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = alpha), Color.Transparent),
                        start = Offset(sx - 120.dp.toPx(), 0f),
                        end = Offset(sx + 120.dp.toPx(), size.height),
                    ),
                )
            }

            // 双层旋转星轨高光环
            val innerR = 86.dp.toPx()
            val outerR = 132.dp.toPx()
            drawCircle(color = ringBase, radius = innerR, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
            drawCircle(color = ringBase.copy(alpha = ringBase.alpha * 0.65f), radius = outerR, center = Offset(cx, cy), style = Stroke(0.8.dp.toPx()))

            rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.16f to primary.copy(alpha = 0.72f),
                        0.26f to Color.White.copy(alpha = if (isDark) 0.9f else 0.96f),
                        0.34f to Color.Transparent,
                        1.0f to Color.Transparent,
                        center = Offset(cx, cy),
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(cx - innerR, cy - innerR),
                    size = Size(innerR * 2f, innerR * 2f),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            rotate(degrees = -orbitAngle * 0.7f + 140f, pivot = Offset(cx, cy)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.12f to emerald.copy(alpha = 0.58f),
                        0.22f to violet.copy(alpha = 0.45f),
                        0.30f to Color.Transparent,
                        1.0f to Color.Transparent,
                        center = Offset(cx, cy),
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(cx - outerR, cy - outerR),
                    size = Size(outerR * 2f, outerR * 2f),
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // 三色色散冲击波（开屏释放 & 点击徽标触发）
            val sw = shockwave.value
            if (sw > 0.001f && sw < 0.999f) {
                val baseRadius = 56.dp.toPx() + minDim * 0.50f * sw
                val fade = ((1f - sw) * (1f - sw)).coerceIn(0f, 1f)
                drawCircle(
                    color = primary.copy(alpha = fade * 0.72f),
                    radius = baseRadius,
                    center = Offset(cx, cy),
                    style = Stroke(width = (3.dp.toPx() * (1f - sw * 0.5f)).coerceAtLeast(1f)),
                )
                drawCircle(
                    color = emerald.copy(alpha = fade * 0.48f),
                    radius = (baseRadius - 8.dp.toPx()).coerceAtLeast(10f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.6.dp.toPx()),
                )
                drawCircle(
                    color = violet.copy(alpha = fade * 0.36f),
                    radius = baseRadius + 9.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            }
        }

        // 2. 居中聚光前景舞台（宽屏约束 520dp）
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(0.45f))

            // 顶部液态玻璃版本徽章
            Row(
                modifier = Modifier
                    .onboardingStaggeredEntrance(delayMillis = 80, offsetY = 12.dp)
                    .onboardingLiquidGlass(
                        backdrop = auroraBackdrop,
                        shape = ContinuousCapsule,
                        borderAlpha = if (isMajorUpdate) 0.52f else 0.34f,
                    )
                    .padding(horizontal = 15.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.5.dp)
                        .graphicsLayer { alpha = livePulse }
                        .clip(ContinuousCapsule)
                        .background(if (isMajorUpdate) emerald else primary),
                )
                NexioText(
                    text = badgeLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.weight(0.38f))

            // 中央液态光学舞台：112dp 光学对焦徽标 + 3 块真实 SoftGlass 液态玻璃活体浮卡
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(282.dp),
                contentAlignment = Alignment.Center,
            ) {
                // 左上液态玻璃微缩卡
                LiquidGlassMiniCard(
                    backdrop = auroraBackdrop,
                    accent = primary,
                    title = chip1Title,
                    subtitle = chip1Sub,
                    pulseAlpha = livePulse,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 2.dp, y = 10.dp)
                        .onboardingStaggeredEntrance(delayMillis = 180, offsetY = 18.dp)
                        .onboardingGentleFloating(amplitude = 5.dp, durationMillis = 3300, initialDirection = 1f)
                        .graphicsLayer {
                            translationX = -(islandSpread - 1f) * 165f - pointerParallax.x * 14f
                            translationY = -(islandSpread - 1f) * 95f - pointerParallax.y * 10f
                            rotationZ = -2.5f + pointerParallax.x * 2f
                        },
                )

                // 右上液态玻璃实况卡
                LiquidGlassMiniCard(
                    backdrop = auroraBackdrop,
                    accent = emerald,
                    title = chip2Title,
                    subtitle = chip2Sub,
                    pulseAlpha = livePulse,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-2).dp, y = 38.dp)
                        .onboardingStaggeredEntrance(delayMillis = 260, offsetY = 18.dp)
                        .onboardingGentleFloating(amplitude = 5.5.dp, durationMillis = 3800, initialDirection = -1f)
                        .graphicsLayer {
                            translationX = (islandSpread - 1f) * 165f + pointerParallax.x * 16f
                            translationY = -(islandSpread - 1f) * 80f - pointerParallax.y * 12f
                            rotationZ = 2.2f - pointerParallax.x * 2f
                        },
                )

                // 下方液态玻璃服务光轨条
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-6).dp)
                        .onboardingStaggeredEntrance(delayMillis = 340, offsetY = 20.dp)
                        .onboardingGentleFloating(amplitude = 3.5.dp, durationMillis = 4200, initialDirection = 1f)
                        .graphicsLayer {
                            translationY = (islandSpread - 1f) * 135f + pointerParallax.y * 10f
                            translationX = pointerParallax.x * 8f
                        }
                        .onboardingLiquidGlass(
                            backdrop = auroraBackdrop,
                            shape = ContinuousCapsule,
                            borderAlpha = 0.44f,
                        )
                        .padding(horizontal = 15.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(ContinuousCapsule)
                            .background(violet),
                    )
                    NexioText(
                        text = chip3Label,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }

                // 中央主角：光学对焦（Blur 16dp → 0dp）+ 3D 视差悬浮品牌徽标
                val fp = focusProgress.value.coerceIn(0f, 1f)
                val blurRadius = ((1f - fp) * 16f).dp
                val emblemCurrentScale = (1.30f - 0.30f * fp) * (if (rippleActive) 0.92f else 1f)

                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .graphicsLayer {
                            scaleX = emblemCurrentScale
                            scaleY = emblemCurrentScale
                            alpha = fp.coerceIn(0.15f, 1f)
                            translationX = pointerParallax.x * 10f
                            translationY = pointerParallax.y * 10f
                        }
                        .then(if (blurRadius > 0.3.dp) Modifier.blur(blurRadius) else Modifier)
                        .clip(emblemShape)
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDark) 0.55f else 0.92f),
                                    primary.copy(alpha = 0.65f),
                                    emerald.copy(alpha = 0.55f),
                                ),
                            ),
                            shape = emblemShape,
                        )
                        .pressSpringClickable(
                            pressedScale = 0.90f,
                            hapticOnClick = true,
                            onClick = { rippleToken++ },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    SharedOnboardingBrandEmblem(
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 32.dp,
                        borderColor = Color.Transparent,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 电影感大标题与副标题
            val heroTitle = when {
                isMajorUpdate && !boundUserName.isNullOrBlank() -> "欢迎回来，$boundUserName"
                isMajorUpdate -> "${stringResource(Res.string.app_name)} · 液态视界"
                else -> stringResource(Res.string.app_name)
            }
            val heroSubtitle = when {
                isMajorUpdate -> OnboardingReleaseConfig.releaseSubtitle
                isAlreadyBound && !boundUserName.isNullOrBlank() ->
                    "欢迎回来，$boundUserName · 准备好沉浸于全新液态视界了吗"
                else -> "为南信大打造，以液态玻璃重塑课表与校园日常"
            }

            NexioText(
                text = heroTitle,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.onboardingStaggeredEntrance(delayMillis = 220, offsetY = 20.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            NexioText(
                text = heroSubtitle,
                style = NexioTheme.textStyles.body1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .onboardingStaggeredEntrance(delayMillis = 300, offsetY = 18.dp),
            )

            Spacer(modifier = Modifier.weight(1.05f))

            // 底部流辉主按钮 + 液态次要入口
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onboardingStaggeredEntrance(delayMillis = 380, offsetY = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val primaryButtonShape = remember { ContinuousRoundedRectangle(20.dp) }
                val primaryBtnText = when {
                    isMajorUpdate -> "探索本次焕新"
                    isAlreadyBound -> "开启液态视界"
                    else -> "登录统一门户"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(primaryButtonShape)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(primary, Color(0xFF2B9BFF)),
                            ),
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.35f),
                            shape = primaryButtonShape,
                        )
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
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sheenX = size.width * ctaSheen
                        val band = size.width * 0.34f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.28f),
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
                        color = Color.White,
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
private fun LiquidGlassMiniCard(
    backdrop: GlassBackdrop?,
    accent: Color,
    title: String,
    subtitle: String,
    pulseAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val shape = remember { ContinuousRoundedRectangle(18.dp) }
    Column(
        modifier = modifier
            .widthIn(min = 136.dp, max = 186.dp)
            .onboardingLiquidGlass(
                backdrop = backdrop,
                shape = shape,
                borderAlpha = 0.48f,
            )
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = pulseAlpha }
                    .clip(ContinuousCapsule)
                    .background(accent),
            )
            NexioText(
                text = title,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
            )
        }
        NexioText(
            text = subtitle,
            fontSize = 11.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(ContinuousCapsule)
                .background(accent.copy(alpha = 0.22f)),
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(3.dp)
                    .clip(ContinuousCapsule)
                    .background(accent),
            )
        }
    }
}
