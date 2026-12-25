package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingExperienceMode
import com.wild0408.nanxinshiguang.feature.onboarding.OnboardingReleaseConfig
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.app_name
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

internal const val KEYNOTE_SCENE_COUNT = 5 // 0..4

private data class KeynoteCourseSample(
    val name: String,
    val room: String,
    val time: String,
    val accent: Color,
)

private val KeynoteCourses = listOf(
    KeynoteCourseSample("高等数学 A", "明德楼 N101", "08:00 - 09:40", Color(0xFF3482FF)),
    KeynoteCourseSample("大气物理基础", "气象楼 302", "10:10 - 11:50", Color(0xFF19C79B)),
    KeynoteCourseSample("数据结构与算法", "计信楼 S205", "13:45 - 15:25", Color(0xFFFF9F43)),
)

private data class KeynoteBentoCard(
    val badge: String,
    val metric: String,
    val title: String,
    val sub: String,
    val accent: Color,
)

private val KeynoteBentoCards = listOf(
    KeynoteBentoCard("一卡通", "¥ 128.60", "校园消费", "余额 · 充值 · 挂失", Color(0xFF3482FF)),
    KeynoteBentoCard("出行", "3 辆在途", "地图与 7MA", "校车轨迹 · 单车扫码", Color(0xFF19C79B)),
    KeynoteBentoCard("生活", "64.2 kWh", "电费与场馆", "宿舍电量 · 场馆预约", Color(0xFFFF9F43)),
    KeynoteBentoCard("教务", "GPA 4.18", "成绩与公告", "学分 · 附件直览", Color(0xFF8B6CFF)),
)

/**
 * 苹果发布会风格「一镜到底」连续物理形变主舞台（零切页、纯进度驱动 `t = 0f..4f`）。
 *
 * 所有主角元素在同一舞台上连续变形：
 * - `0.0` 序幕：128dp 液态徽标光学对焦破晓 + 旋转高光星轨；
 * - `0.0 → 1.0`：徽标向上拉伸形变为顶部「发光实况灵动岛」，后方扇形滑出悬浮液态课表雕塑；
 * - `1.0 → 2.0`：灵动岛收缩为「校园 VPN 自动隧道」光环，课表展成 4 张 3D 空间环轨 Bento 液态卡；
 * - `2.0 → 3.0`：4 张 Bento 卡螺旋向心融合成一颗 **可自由拖动的真实 SoftGlass 液态光学透镜**，
 *   滑过巨幅 `LIQUID GLASS` 与彩虹光带呈现实时折射，下方一键切换深浅色与四档材质；
 * - `3.0 → 4.0`：透镜凝聚回归 118dp 品牌徽标，完成首尾闭环并开启终章虹膜传送门。
 */
@Composable
internal fun KeynoteOneTakeStage(
    sceneProgress: Float,
    studioBackdrop: GlassBackdrop?,
    pointerParallax: Offset,
    mode: OnboardingExperienceMode,
    startScreen: SharedStartScreen,
    themeMode: SharedThemeMode,
    materialLevel: NexioMaterialLevel,
    isAlreadyBound: Boolean,
    userName: String?,
    courseCount: Int,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
    onThemeModeChanged: (SharedThemeMode) -> Unit,
    onMaterialLevelChanged: (NexioMaterialLevel) -> Unit,
    onLensDraggingChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = NexioTheme.isDark
    val primary = NexioTheme.colorScheme.primary
    val emerald = Color(0xFF19C79B)
    val violet = Color(0xFF7C6BFF)
    val appName = stringResource(Res.string.app_name)

    // 序幕开场光学对焦（Blur 18dp -> 0dp）与点击冲击波
    val focusProgress = remember { Animatable(0f) }
    val shockwave = remember { Animatable(1f) }
    var rippleToken by remember { mutableIntStateOf(0) }
    var rippleActive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(80L)
        focusProgress.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 155f))
        shockwave.snapTo(0f)
        shockwave.animateTo(1f, tween(1200, easing = CubicBezierEasing(0.14f, 0.88f, 0.22f, 1f)))
    }
    LaunchedEffect(rippleToken) {
        if (rippleToken > 0) {
            rippleActive = true
            shockwave.snapTo(0f)
            shockwave.animateTo(1f, tween(920, easing = CubicBezierEasing(0.14f, 0.86f, 0.22f, 1f)))
            rippleActive = false
        }
    }

    val infinite = rememberInfiniteTransition(label = "keynoteStageOrbit")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(15000, easing = LinearEasing), RepeatMode.Restart),
        label = "keynoteOrbitAngle",
    )
    val figure8Phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(7200, easing = LinearEasing), RepeatMode.Restart),
        label = "keynoteFigure8",
    )
    val livePulse by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "keynoteLivePulse",
    )
    val liveClassProgress = rememberSimulatedClassProgress()

    // 各幕权重（平滑钟形曲线，保证跨幕形变零突变）
    val w0 = (1f - sceneProgress.coerceIn(0f, 1f))
    val w1 = (1f - (sceneProgress - 1f).absoluteValue).coerceIn(0f, 1f)
    val w2 = (1f - (sceneProgress - 2f).absoluteValue).coerceIn(0f, 1f)
    val w3 = (1f - (sceneProgress - 3f).absoluteValue).coerceIn(0f, 1f)
    val w4 = ((sceneProgress - 3f).coerceIn(0f, 1f))
    val emblemHaloWeight = maxOf(w0, w4)

    // 第 2 幕：当前选中的 3D Bento 卡片索引
    var activeBentoIndex by remember { mutableIntStateOf(0) }

    // 第 3 幕：可拖动液态透镜状态
    val density = LocalDensity.current
    var lensDragged by remember { mutableStateOf(false) }
    var lensX by remember { mutableFloatStateOf(0f) }
    var lensY by remember { mutableFloatStateOf(0f) }

    val ringBaseColor = NexioTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.11f else 0.08f)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // =========================================================================
        // 层 1：中央旋转星轨与三色色散冲击波（在序幕 0 与终章 4 自动显现）
        // =========================================================================
        if (emblemHaloWeight > 0.01f) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = emblemHaloWeight },
            ) {
                val cx = size.width * 0.5f + pointerParallax.x * 16.dp.toPx()
                val cy = size.height * 0.5f - 58.dp.toPx() + pointerParallax.y * 12.dp.toPx()
                val minDim = minOf(size.width, size.height)
                val innerR = 96.dp.toPx()
                val outerR = 148.dp.toPx()

                drawCircle(color = ringBaseColor, radius = innerR, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
                drawCircle(color = ringBaseColor.copy(alpha = ringBaseColor.alpha * 0.6f), radius = outerR, center = Offset(cx, cy), style = Stroke(0.8.dp.toPx()))

                rotate(degrees = orbitAngle, pivot = Offset(cx, cy)) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.18f to primary.copy(alpha = 0.78f),
                            0.28f to Color.White.copy(alpha = if (isDark) 0.92f else 0.98f),
                            0.36f to Color.Transparent,
                            1.0f to Color.Transparent,
                            center = Offset(cx, cy),
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(cx - innerR, cy - innerR),
                        size = Size(innerR * 2f, innerR * 2f),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                rotate(degrees = -orbitAngle * 0.68f + 135f, pivot = Offset(cx, cy)) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0.0f to Color.Transparent,
                            0.14f to emerald.copy(alpha = 0.62f),
                            0.24f to violet.copy(alpha = 0.48f),
                            0.32f to Color.Transparent,
                            1.0f to Color.Transparent,
                            center = Offset(cx, cy),
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(cx - outerR, cy - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                val sw = shockwave.value
                if (sw > 0.001f && sw < 0.999f) {
                    val r = 64.dp.toPx() + minDim * 0.52f * sw
                    val fade = ((1f - sw) * (1f - sw)).coerceIn(0f, 1f)
                    drawCircle(primary.copy(alpha = fade * 0.75f), r, Offset(cx, cy), style = Stroke((3.dp.toPx() * (1f - sw * 0.5f)).coerceAtLeast(1f)))
                    drawCircle(emerald.copy(alpha = fade * 0.50f), (r - 9.dp.toPx()).coerceAtLeast(10f), Offset(cx, cy), style = Stroke(1.6.dp.toPx()))
                    drawCircle(violet.copy(alpha = fade * 0.38f), r + 10.dp.toPx(), Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
                }
            }
        }

        // =========================================================================
        // 层 2：主角 A — 连续物理形变核心（品牌徽标 ↔ 灵动实况岛 ↔ VPN 光环 ↔ 回归徽标）
        // =========================================================================
        val coreAlpha = (1f - w3 * 1.35f).coerceIn(0f, 1f)
        if (coreAlpha > 0.01f) {
            val morphW = when {
                sceneProgress <= 1f -> lerpFloat(128f, 344f, smoothStep(sceneProgress))
                sceneProgress <= 2f -> lerpFloat(344f, 232f, smoothStep(sceneProgress - 1f))
                sceneProgress <= 3f -> lerpFloat(232f, 118f, smoothStep(sceneProgress - 2f))
                else -> 118f
            }
            val morphH = when {
                sceneProgress <= 1f -> lerpFloat(128f, 70f, smoothStep(sceneProgress))
                sceneProgress <= 2f -> lerpFloat(70f, 40f, smoothStep(sceneProgress - 1f))
                sceneProgress <= 3f -> lerpFloat(40f, 118f, smoothStep(sceneProgress - 2f))
                else -> 118f
            }
            val morphY = when {
                sceneProgress <= 1f -> lerpFloat(-58f, -184f, smoothStep(sceneProgress))
                sceneProgress <= 2f -> lerpFloat(-184f, -196f, smoothStep(sceneProgress - 1f))
                sceneProgress <= 3f -> lerpFloat(-196f, -58f, smoothStep(sceneProgress - 2f))
                else -> -58f
            }
            val morphRadius = when {
                sceneProgress <= 1f -> lerpFloat(36f, 24f, smoothStep(sceneProgress))
                sceneProgress <= 2f -> lerpFloat(24f, 20f, smoothStep(sceneProgress - 1f))
                else -> 34f
            }

            val fp = focusProgress.value.coerceIn(0f, 1f)
            val openingBlur = if (sceneProgress < 0.25f) ((1f - fp) * 18f).dp else 0.dp
            val openingScale = if (sceneProgress < 0.25f) (1.32f - 0.32f * fp) else 1f
            val tapScale = if (rippleActive && emblemHaloWeight > 0.5f) 0.92f else 1f
            val coreShape = ContinuousRoundedRectangle(morphRadius.dp)

            Box(
                modifier = Modifier
                    .zIndex(6f)
                    .graphicsLayer {
                        translationX = pointerParallax.x * 10.dp.toPx() * emblemHaloWeight
                        translationY = morphY.dp.toPx() + pointerParallax.y * 8.dp.toPx() * emblemHaloWeight
                        scaleX = openingScale * tapScale * (0.85f + 0.15f * coreAlpha)
                        scaleY = openingScale * tapScale * (0.85f + 0.15f * coreAlpha)
                        alpha = coreAlpha * fp.coerceIn(0.15f, 1f)
                    }
                    .then(if (openingBlur > 0.3.dp) Modifier.blur(openingBlur) else Modifier)
                    .size(width = morphW.dp, height = morphH.dp)
                    .clip(coreShape)
                    .then(
                        if (w1 > 0.25f) {
                            Modifier
                                .background(Brush.linearGradient(listOf(Color(0xFF131722), Color(0xFF1C2338))))
                                .border(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.32f), primary.copy(alpha = 0.50f))),
                                    shape = coreShape,
                                )
                        } else if (w2 > 0.25f) {
                            Modifier.keynoteLiquidGlass(
                                backdrop = studioBackdrop,
                                shape = coreShape,
                                cornerRadius = morphRadius.dp,
                                borderAlpha = 0.52f,
                            )
                        } else {
                            Modifier.border(
                                width = 1.6.dp,
                                brush = Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (isDark) 0.60f else 0.95f),
                                        primary.copy(alpha = 0.68f),
                                        emerald.copy(alpha = 0.55f),
                                    ),
                                ),
                                shape = coreShape,
                            )
                        },
                    )
                    .then(
                        if (emblemHaloWeight > 0.5f) {
                            Modifier.pressSpringClickable(
                                pressedScale = 0.91f,
                                hapticOnClick = true,
                                onClick = { rippleToken++ },
                            )
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                // 形态 0 & 4：品牌徽标
                if (emblemHaloWeight > 0.05f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = emblemHaloWeight },
                    ) {
                        SharedOnboardingBrandEmblem(
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = morphRadius.dp,
                            borderColor = Color.Transparent,
                        )
                    }
                }

                // 形态 1：发光实况灵动岛
                if (w1 > 0.05f) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = w1 }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .graphicsLayer { alpha = livePulse }
                                        .clip(ContinuousCapsule)
                                        .background(emerald),
                                )
                                NexioText(
                                    text = "高等数学 A · 明德楼 N101",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            NexioText(
                                text = "剩 ${(45 * (1f - liveClassProgress)).toInt().coerceAtLeast(1)} 分",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF8CC5FF),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(ContinuousCapsule)
                                .background(Color.White.copy(alpha = 0.16f)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(liveClassProgress)
                                    .fillMaxHeight()
                                    .clip(ContinuousCapsule)
                                    .background(Brush.horizontalGradient(listOf(primary, emerald))),
                            )
                        }
                    }
                }

                // 形态 2：校园 VPN 自动隧道光环胶囊
                if (w2 > 0.05f) {
                    Row(
                        modifier = Modifier
                            .graphicsLayer { alpha = w2 }
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .graphicsLayer { alpha = livePulse }
                                .clip(ContinuousCapsule)
                                .background(emerald),
                        )
                        NexioText(
                            text = "校园 VPN 隧道 · 校外自动接通",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // =========================================================================
        // 层 3：主角 B — 悬浮液态课表雕塑（t ≈ 1.0 扇形展开，支持原地形态切换）
        // =========================================================================
        if (w1 > 0.01f) {
            val delta1 = sceneProgress - 1f // -1..+1
            val scheduleShape = remember { ContinuousRoundedRectangle(24.dp) }
            Column(
                modifier = Modifier
                    .zIndex(3f)
                    .widthIn(max = 390.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        alpha = w1
                        translationY = (-30f + delta1 * -60f).dp.toPx()
                        translationX = (-delta1 * 90f).dp.toPx()
                        val s = 0.84f + 0.16f * w1
                        scaleX = s
                        scaleY = s
                        rotationX = (1f - w1) * 14f
                        cameraDistance = 16f * density.density
                    }
                    .keynoteLiquidGlass(
                        backdrop = studioBackdrop,
                        shape = scheduleShape,
                        cornerRadius = 24.dp,
                        borderAlpha = 0.50f,
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = if (courseCount > 0) "已同步 $courseCount 门课程" else "默认启动主页",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Box(modifier = Modifier.width(136.dp)) {
                        NexioSegmentedControl(
                            options = listOf(
                                NexioSegmentedOption(label = "周课表"),
                                NexioSegmentedOption(label = "今日"),
                            ),
                            selectedIndex = if (startScreen == SharedStartScreen.COURSE_SCHEDULE) 0 else 1,
                            onSelect = { idx ->
                                onStartScreenChanged(
                                    if (idx == 0) SharedStartScreen.COURSE_SCHEDULE else SharedStartScreen.TODAY_SCHEDULE,
                                )
                            },
                            style = NexioSegmentedStyle.COMPACT,
                            trackColor = NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
                        )
                    }
                }

                AnimatedContent(
                    targetState = startScreen,
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.94f)) togetherWith
                            (fadeOut(tween(150)) + scaleOut(targetScale = 0.96f))
                    },
                    label = "keynoteScheduleMorph",
                ) { modeScreen ->
                    if (modeScreen == SharedStartScreen.TODAY_SCHEDULE) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            KeynoteCourses.forEach { c ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ContinuousRoundedRectangle(14.dp))
                                        .background(NexioTheme.colorScheme.surface.copy(alpha = if (isDark) 0.36f else 0.62f))
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.5.dp)
                                            .height(26.dp)
                                            .clip(ContinuousCapsule)
                                            .background(c.accent),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        NexioText(
                                            text = c.name,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexioTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        NexioText(
                                            text = "${c.time} · ${c.room}",
                                            fontSize = 11.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            listOf("一", "二", "三", "四", "五").forEachIndexed { dayIdx, label ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    NexioText(
                                        text = label,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (dayIdx == 0) primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    val c1 = KeynoteCourses[dayIdx % KeynoteCourses.size].accent
                                    val c2 = KeynoteCourses[(dayIdx + 1) % KeynoteCourses.size].accent
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .clip(ContinuousRoundedRectangle(10.dp))
                                            .background(
                                                if (dayIdx % 2 == 0) c1.copy(alpha = 0.30f)
                                                else NexioTheme.colorScheme.surface.copy(alpha = 0.24f),
                                            ),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .clip(ContinuousRoundedRectangle(10.dp))
                                            .background(
                                                if (dayIdx != 2) c2.copy(alpha = 0.26f)
                                                else NexioTheme.colorScheme.surface.copy(alpha = 0.24f),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 层 4：主角 C — 3D 空间环轨 Bento 液态卡组（t ≈ 2.0 展开，t → 3.0 螺旋向心融合）
        // =========================================================================
        if (w2 > 0.01f) {
            val collapseToLens = ((sceneProgress - 2f).coerceIn(0f, 1f))
            val enterFromSchedule = ((2f - sceneProgress).coerceIn(0f, 1f))
            Box(
                modifier = Modifier
                    .zIndex(4f)
                    .fillMaxWidth()
                    .height(260.dp)
                    .graphicsLayer {
                        translationY = (-36).dp.toPx()
                        alpha = w2
                    },
                contentAlignment = Alignment.Center,
            ) {
                KeynoteBentoCards.forEachIndexed { idx, card ->
                    val rel = ((idx - activeBentoIndex + KeynoteBentoCards.size + 1) % KeynoteBentoCards.size) - 1
                    val baseTx = when (rel) {
                        0 -> 0f
                        -1 -> -112f
                        1 -> 112f
                        else -> 0f
                    }
                    val baseTy = when (rel) {
                        0 -> 0f
                        -1, 1 -> 20f
                        else -> -22f
                    }
                    val baseRot = when (rel) {
                        0 -> 0f
                        -1 -> -10f
                        1 -> 10f
                        else -> 0f
                    }
                    val baseScale = when (rel) {
                        0 -> 1.06f
                        -1, 1 -> 0.84f
                        else -> 0.72f
                    }
                    val zOrder = when (rel) {
                        0 -> 4f
                        -1, 1 -> 2f
                        else -> 1f
                    }

                    val animTx by animateFloatAsState(baseTx, spring(dampingRatio = 0.74f, stiffness = 260f), label = "kTx$idx")
                    val animTy by animateFloatAsState(baseTy, spring(dampingRatio = 0.74f, stiffness = 260f), label = "kTy$idx")
                    val animRot by animateFloatAsState(baseRot, spring(dampingRatio = 0.74f, stiffness = 260f), label = "kRot$idx")
                    val animSc by animateFloatAsState(baseScale, spring(dampingRatio = 0.74f, stiffness = 260f), label = "kSc$idx")

                    // 进入时从下方扇形绽放；向第 3 幕推进时沿螺旋轨迹向中心收敛融合成液态透镜！
                    val spreadFactor = (1f - collapseToLens * 0.92f) * (1f - enterFromSchedule * 0.45f)
                    val spiralRot = animRot + collapseToLens * (idx * 24f - 36f)
                    val finalScale = animSc * (1f - collapseToLens * 0.42f) * (1f - enterFromSchedule * 0.18f)
                    val deckShape = remember { ContinuousRoundedRectangle(24.dp) }

                    Box(
                        modifier = Modifier
                            .zIndex(zOrder)
                            .size(width = 228.dp, height = 168.dp)
                            .graphicsLayer {
                                translationX = (animTx * spreadFactor + pointerParallax.x * 12f).dp.toPx()
                                translationY = (animTy * spreadFactor + enterFromSchedule * 40f).dp.toPx()
                                rotationZ = spiralRot
                                scaleX = finalScale
                                scaleY = finalScale
                                alpha = if (rel == 2) 0.55f else 1f
                            }
                            .keynoteLiquidGlass(
                                backdrop = studioBackdrop,
                                shape = deckShape,
                                cornerRadius = 24.dp,
                                tintColor = if (rel == 0) {
                                    card.accent.copy(alpha = if (isDark) 0.20f else 0.13f)
                                } else {
                                    Color.Unspecified
                                },
                                borderAlpha = if (rel == 0) 0.68f else 0.34f,
                            )
                            .pressSpringClickable(
                                pressedScale = 0.95f,
                                hapticOnClick = true,
                                onClick = { activeBentoIndex = idx },
                            )
                            .padding(18.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(ContinuousCapsule)
                                        .background(card.accent.copy(alpha = 0.22f))
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    NexioText(
                                        text = card.badge,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = card.accent,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(ContinuousCapsule)
                                        .background(card.accent),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                NexioText(
                                    text = card.metric,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = "${card.title} · ${card.sub}",
                                    fontSize = 11.5.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 层 5：主角 D — 可自由拖动的真实 SoftGlass 液态光学透镜（t ≈ 3.0 最高潮！）
        // =========================================================================
        if (w3 > 0.01f) {
            val idleX = if (!lensDragged) cos(figure8Phase.toDouble()).toFloat() * with(density) { 86.dp.toPx() } else lensX
            val idleY = if (!lensDragged) sin(figure8Phase.toDouble() * 2.0).toFloat() * with(density) { 34.dp.toPx() } else lensY
            val lensShape = remember { ContinuousCapsule }

            Box(
                modifier = Modifier
                    .zIndex(7f)
                    .offset { IntOffset((idleX * w3).roundToInt(), ((-48).dp.toPx() + idleY * w3).roundToInt()) }
                    .graphicsLayer {
                        alpha = w3
                        val s = 0.68f + 0.32f * w3
                        scaleX = s
                        scaleY = s
                    }
                    .size(width = 224.dp, height = 88.dp)
                    .keynoteLiquidGlass(
                        backdrop = studioBackdrop,
                        shape = lensShape,
                        cornerRadius = null,
                        tintColor = if (materialLevel == NexioMaterialLevel.None) {
                            NexioTheme.colorScheme.surface.copy(alpha = 0.94f)
                        } else {
                            Color.White.copy(alpha = if (isDark) 0.07f else 0.14f)
                        },
                        borderAlpha = 0.78f,
                        blurScale = 0.72f,
                    )
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = {
                                if (!lensDragged) {
                                    lensX = idleX
                                    lensY = idleY
                                    lensDragged = true
                                }
                                onLensDraggingChanged(true)
                            },
                            onDragEnd = { onLensDraggingChanged(false) },
                            onDragCancel = { onLensDraggingChanged(false) },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val maxX = with(density) { 160.dp.toPx() }
                                val maxY = with(density) { 110.dp.toPx() }
                                lensX = (lensX + dragAmount.x).coerceIn(-maxX, maxX)
                                lensY = (lensY + dragAmount.y).coerceIn(-maxY, maxY)
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NexioText(
                        text = "✦ ${materialLevel.name} Glass",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NexioText(
                        text = if (lensDragged) "正在实时光学折射" else "按住拖动，划过文字与光带",
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            // 极简悬浮材质与深浅色控制胶囊（不抢视觉主角）
            Row(
                modifier = Modifier
                    .zIndex(5f)
                    .align(Alignment.Center)
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        alpha = w3
                        translationY = 74.dp.toPx() + (1f - w3) * 24.dp.toPx()
                    },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(0.95f)) {
                    val themes = listOf(
                        SharedThemeMode.FOLLOW_SYSTEM to "自动",
                        SharedThemeMode.LIGHT to "浅色",
                        SharedThemeMode.DARK to "深色",
                    )
                    NexioSegmentedControl(
                        options = themes.map { NexioSegmentedOption(label = it.second) },
                        selectedIndex = themes.indexOfFirst { it.first == themeMode }.coerceAtLeast(0),
                        onSelect = { onThemeModeChanged(themes[it].first) },
                        style = NexioSegmentedStyle.COMPACT,
                        trackColor = NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                    )
                }
                Box(modifier = Modifier.weight(1.35f)) {
                    val levels = listOf(
                        NexioMaterialLevel.Liquid to "液态",
                        NexioMaterialLevel.Frosted to "磨砂",
                        NexioMaterialLevel.Soft to "柔雾",
                        NexioMaterialLevel.None to "纯净",
                    )
                    NexioSegmentedControl(
                        options = levels.map { NexioSegmentedOption(label = it.second) },
                        selectedIndex = levels.indexOfFirst { it.first == materialLevel }.coerceAtLeast(0),
                        onSelect = { onMaterialLevelChanged(levels[it].first) },
                        style = NexioSegmentedStyle.COMPACT,
                        trackColor = NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                    )
                }
            }
        }

        // =========================================================================
        // 层 6：巨幅苹果发布会风格标题（随 sceneProgress 连续上推交叉淡入）
        // =========================================================================
        val activeSceneIndex = sceneProgress.roundToInt().coerceIn(0, KEYNOTE_SCENE_COUNT - 1)
        val nearestDist = (sceneProgress - activeSceneIndex).absoluteValue
        val titleAlpha = (1f - nearestDist * 2.2f).coerceIn(0f, 1f)
        val titleOffsetY = (sceneProgress - activeSceneIndex) * -28f

        val (headline, subline) = when (activeSceneIndex) {
            0 -> if (mode == OnboardingExperienceMode.MAJOR_UPDATE) {
                "液态视界" to "${OnboardingReleaseConfig.releaseBadge} · 为你全面重构"
            } else {
                appName to "光影流转，一镜见校园"
            }
            1 -> "时光，随光而动" to "灵动实况与课表矩阵，一眼洞悉全天节奏"
            2 -> "校园万象，一触形变" to "轻触卡片 3D 聚焦 · 一卡通、校车与教务校外直连"
            3 -> "液态玻璃，真实折射" to "默认 Liquid 材质 · 拖动上方透镜感受光线弯曲"
            else -> when {
                mode == OnboardingExperienceMode.MAJOR_UPDATE && !userName.isNullOrBlank() ->
                    "欢迎回来，$userName" to "你的原有设置与课表均已完好保留"
                isAlreadyBound && !userName.isNullOrBlank() ->
                    "一切就绪，$userName" to "开启专属于你的南信拾光"
                else ->
                    "一切就绪，即刻启程" to "登录南信大统一门户，自动同步课表与校园服务"
            }
        }

        Column(
            modifier = Modifier
                .zIndex(5f)
                .align(Alignment.BottomCenter)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .padding(bottom = 136.dp)
                .graphicsLayer {
                    alpha = titleAlpha
                    translationY = titleOffsetY.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = headline,
                fontSize = if (activeSceneIndex == 0) 40.sp else 32.sp,
                lineHeight = if (activeSceneIndex == 0) 46.sp else 38.sp,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            NexioText(
                text = subline,
                style = NexioTheme.textStyles.body1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)

private fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
