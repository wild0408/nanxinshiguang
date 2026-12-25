package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.app_name
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import com.haooz.softglass.shape.ContinuousCapsule

/**
 * 阶段 1 · 开屏破晓迎宾页（跨平台共享实现）。
 *
 * 移植 Android 端核心视觉体验：
 * - 中央 G2 连续曲率品牌徽标弹性落位，四周 3 枚校园微缩浮岛错峰浮现并轻微呼吸；
 * - 轻触徽标触发弹性回弹与浮岛涟漪脉冲；
 * - 底部优先提供「登录统一门户」主按钮与「暂不登录，先体验一下」次要入口（与 Android 端对齐）；
 * - 已绑定门户时主按钮变为「开启新版体验」，次要入口变为切换/重新绑定账号。
 */
@Composable
internal fun SharedOnboardingWelcomeStage(
    isAlreadyBound: Boolean,
    boundUserName: String?,
    onRequestLogin: () -> Unit,
    onContinueWithoutLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var emblemEntered by remember { mutableStateOf(false) }
    var rippleToken by remember { mutableIntStateOf(0) }
    var rippleActive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        emblemEntered = true
    }
    LaunchedEffect(rippleToken) {
        if (rippleToken > 0) {
            rippleActive = true
            delay(220L)
            rippleActive = false
        }
    }

    val emblemScale by animateFloatAsState(
        targetValue = if (!emblemEntered) 0.76f else if (rippleActive) 0.94f else 1f,
        animationSpec = SharedOnboardingMotion.HeroPopSpring,
        label = "sharedOnboardingEmblemScale",
    )
    val islandSpread by animateFloatAsState(
        targetValue = if (rippleActive) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 260f),
        label = "sharedOnboardingIslandSpread",
    )

    val primary = NexioTheme.colorScheme.primary
    val gridDotColor = NexioTheme.colorScheme.onSurface.copy(
        alpha = if (NexioTheme.isDark) 0.06f else 0.05f,
    )
    val emblemShape = remember { ContinuousRoundedRectangle(28.dp) }

    Box(modifier = modifier.fillMaxSize()) {
        // 极细腻的点阵参考刻度，提升光学空间层次，不使用廉价彩色渐变背景
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 28.dp.toPx()
            val radius = 1.1.dp.toPx()
            var y = step
            while (y < size.height * 0.68f) {
                var x = step
                while (x < size.width) {
                    drawCircle(color = gridDotColor, radius = radius, center = Offset(x, y))
                    x += step
                }
                y += step
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(1.1f))

            // 中央光学舞台：连续曲率徽标 + 3 枚活体校园浮岛
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
                contentAlignment = Alignment.Center,
            ) {
                // 左上浮岛：课表节次
                FloatingPreviewChip(
                    dotColor = primary,
                    label = "今日 · 3 节课",
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = 12.dp, y = 24.dp)
                        .onboardingStaggeredEntrance(delayMillis = 150, offsetY = 14.dp)
                        .onboardingGentleFloating(
                            amplitude = 4.dp,
                            durationMillis = 3200,
                            initialDirection = 1f,
                        )
                        .graphicsLayer {
                            translationX = -(islandSpread - 1f) * 140f
                            translationY = -(islandSpread - 1f) * 90f
                        },
                )

                // 右上浮岛：实况胶囊预览
                FloatingPreviewChip(
                    dotColor = Color(0xFF2E9E5B),
                    label = "实况 · 剩 28 分",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-10).dp, y = 44.dp)
                        .onboardingStaggeredEntrance(delayMillis = 230, offsetY = 14.dp)
                        .onboardingGentleFloating(
                            amplitude = 5.dp,
                            durationMillis = 3700,
                            initialDirection = -1f,
                        )
                        .graphicsLayer {
                            translationX = (islandSpread - 1f) * 140f
                            translationY = -(islandSpread - 1f) * 70f
                        },
                )

                // 下方浮岛：校园服务
                FloatingPreviewChip(
                    dotColor = primary.copy(alpha = 0.85f),
                    label = "一卡通 · 场馆 · 电费 · 自动隧道",
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = (-14).dp)
                        .onboardingStaggeredEntrance(delayMillis = 300, offsetY = 16.dp)
                        .onboardingGentleFloating(
                            amplitude = 3.5.dp,
                            durationMillis = 4100,
                            initialDirection = 1f,
                        )
                        .graphicsLayer {
                            translationY = (islandSpread - 1f) * 120f
                        },
                )

                // 中央主角：G2 连续曲率品牌徽标（点击触发涟漪回弹）
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .graphicsLayer {
                            scaleX = emblemScale
                            scaleY = emblemScale
                        }
                        .clip(emblemShape)
                        .pressSpringClickable(
                            pressedScale = 0.92f,
                            hapticOnClick = true,
                            onClick = { rippleToken++ },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    SharedOnboardingBrandEmblem(modifier = Modifier.fillMaxSize())
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // 品牌主标题与克制副标题
            NexioText(
                text = stringResource(Res.string.app_name),
                style = NexioTheme.textStyles.title1,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
                modifier = Modifier.onboardingStaggeredEntrance(delayMillis = 240, offsetY = 18.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            NexioText(
                text = if (isAlreadyBound && !boundUserName.isNullOrBlank()) {
                    "欢迎回来，$boundUserName · 准备好重温校园日常了吗"
                } else {
                    "为南信大打造，克制而流畅的课表与校园日常"
                },
                style = NexioTheme.textStyles.body1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .onboardingStaggeredEntrance(delayMillis = 310, offsetY = 16.dp),
            )

            Spacer(modifier = Modifier.weight(1.25f))

            // 底部操作区：优先登录统一门户（与 Android 端欢迎页一致）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onboardingStaggeredEntrance(delayMillis = 380, offsetY = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val primaryButtonShape = remember { ContinuousRoundedRectangle(18.dp) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(primaryButtonShape)
                        .background(NexioTheme.colorScheme.primary)
                        .pressSpringClickable(
                            pressedScale = 0.96f,
                            hapticOnClick = true,
                            onClick = {
                                if (isAlreadyBound) onContinueWithoutLogin() else onRequestLogin()
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = if (isAlreadyBound) "开启新版体验" else "登录统一门户",
                        style = NexioTheme.textStyles.button,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onPrimary,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(14.dp))
                        .pressSpringClickable(
                            pressedScale = 0.95f,
                            hapticOnClick = true,
                            onClick = {
                                if (isAlreadyBound) onRequestLogin() else onContinueWithoutLogin()
                            },
                        )
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = if (isAlreadyBound) "切换或重新绑定门户账号" else "暂不登录，先体验一下",
                        style = NexioTheme.textStyles.body2,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FloatingPreviewChip(
    dotColor: Color,
    label: String,
    modifier: Modifier = Modifier,
) {
    val shape = remember { ContinuousRoundedRectangle(16.dp) }
    Row(
        modifier = modifier
            .clip(shape)
            .background(NexioTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = 0.8.dp,
                color = NexioTheme.colorScheme.outline.copy(alpha = 0.16f),
                shape = shape,
            )
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(ContinuousCapsule)
                .background(dotColor),
        )
        NexioText(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}
