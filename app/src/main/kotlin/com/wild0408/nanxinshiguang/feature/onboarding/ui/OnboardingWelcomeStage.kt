package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.text.NexioText
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import kotlinx.coroutines.delay
import com.haooz.softglass.shape.ContinuousCapsule

/**
 * 阶段 1 · 开屏破晓迎宾页。
 *
 * 开屏保持视觉纯净，不直接弹出输入表单：
 * - 中央 G2 连续曲率徽标弹性落位，四周 3 枚校园微缩浮岛错峰浮现并轻微呼吸；
 * - 轻触徽标触发弹性回弹与浮岛涟漪脉冲；
 * - 底部提供「登录统一门户」按钮，由用户主动点击后以原生 BlurBottomSheet 弹出登录流。
 */
@Composable
fun OnboardingWelcomeStage(
    isAlreadyBound: Boolean,
    boundUserName: String?,
    onRequestLogin: () -> Unit,
    onContinueWithoutLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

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
        animationSpec = OnboardingMotion.HeroPopSpring,
        label = "emblemScale",
    )
    val islandSpread by animateFloatAsState(
        targetValue = if (rippleActive) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 260f),
        label = "islandSpread",
    )

    val appIconBitmap = remember(context) {
        runCatching {
            context.packageManager.getApplicationIcon(context.packageName)
                .toBitmap(width = 256, height = 256)
                .asImageBitmap()
        }.getOrNull()
    }

    val primary = NexioTheme.colorScheme.primary
    val gridDotColor = NexioTheme.colorScheme.onSurface.copy(alpha = if (NexioTheme.isDark) 0.06f else 0.05f)

    Box(modifier = modifier.fillMaxSize()) {
        // 极细腻的点阵参考刻度，提升光学空间层次，严禁廉价彩色渐变背景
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

            // 中央光学舞台：G2 徽标 + 3 枚活体校园浮岛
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
                        .staggeredEntrance(delayMillis = 150, offsetY = 14.dp)
                        .gentleFloating(amplitude = 4.dp, durationMillis = 3200, initialDirection = 1f)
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
                        .staggeredEntrance(delayMillis = 230, offsetY = 14.dp)
                        .gentleFloating(amplitude = 5.dp, durationMillis = 3700, initialDirection = -1f)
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
                        .staggeredEntrance(delayMillis = 300, offsetY = 16.dp)
                        .gentleFloating(amplitude = 3.5.dp, durationMillis = 4100, initialDirection = 1f)
                        .graphicsLayer {
                            translationY = (islandSpread - 1f) * 120f
                        },
                )

                // 中央主角：G2 连续曲率应用徽标
                val emblemShape = ContinuousRoundedRectangle(28.dp)
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .graphicsLayer {
                            scaleX = emblemScale
                            scaleY = emblemScale
                        }
                        .clip(emblemShape)
                        .background(NexioTheme.colorScheme.surfaceContainerHigh)
                        .border(
                            width = 1.dp,
                            color = NexioTheme.colorScheme.outline.copy(alpha = 0.25f),
                            shape = emblemShape,
                        )
                        .pressSpringClickable(
                            pressedScale = 0.92f,
                            hapticOnClick = true,
                            onClick = { rippleToken++ },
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
            }

            Spacer(modifier = Modifier.height(22.dp))

            // 品牌主标题与克制副标题
            NexioText(
                text = stringResource(R.string.app_name),
                style = NexioTheme.textStyles.title1,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
                modifier = Modifier.staggeredEntrance(delayMillis = 240, offsetY = 18.dp),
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
                    .staggeredEntrance(delayMillis = 310, offsetY = 16.dp),
            )

            Spacer(modifier = Modifier.weight(1.25f))

            // 底部登录操作区（点击后再弹出统一门户登录 Sheet）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .staggeredEntrance(delayMillis = 380, offsetY = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val primaryButtonShape = ContinuousRoundedRectangle(18.dp)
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
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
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
    val shape = ContinuousRoundedRectangle(16.dp)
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
