package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 跨平台共享品牌徽标（替代 Android 端 `packageManager` 读取的启动图标）。
 *
 * 外层沿用 G2 连续曲率容器与细描边，内层以主题主色绘制「朝阳跃出地平线」的
 * 纯 Compose 矢量图形，无需依赖 Android-only mipmap 资源，深浅主题自动适配。
 */
@Composable
internal fun SharedOnboardingBrandEmblem(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    innerCornerRadius: Dp = cornerRadius * 0.68f,
    borderColor: Color = NexioTheme.colorScheme.outline.copy(alpha = 0.25f),
) {
    val outerShape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    val innerShape = remember(innerCornerRadius) { ContinuousRoundedRectangle(innerCornerRadius) }
    val primary = NexioTheme.colorScheme.primary

    Box(
        modifier = modifier
            .clip(outerShape)
            .background(NexioTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = outerShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize(0.72f)
                .clip(innerShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            primary,
                            primary.copy(alpha = 0.72f),
                        ),
                    ),
                ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val side = minOf(size.width, size.height)
                val white = Color.White
                val sunCenter = Offset(size.width * 0.5f, size.height * 0.57f)

                // 左上角克制高光，提升玻璃徽标的通透层次
                drawCircle(
                    color = white.copy(alpha = 0.14f),
                    radius = side * 0.34f,
                    center = Offset(size.width * 0.12f, size.height * 0.06f),
                )

                // 朝阳本体
                drawCircle(
                    color = white.copy(alpha = 0.96f),
                    radius = side * 0.155f,
                    center = sunCenter,
                )

                // 地平线
                drawLine(
                    color = white.copy(alpha = 0.92f),
                    start = Offset(size.width * 0.18f, size.height * 0.72f),
                    end = Offset(size.width * 0.82f, size.height * 0.72f),
                    strokeWidth = side * 0.07f,
                    cap = StrokeCap.Round,
                )

                // 三道向上微光
                listOf(-150f, -90f, -30f).forEach { angleDeg ->
                    val rad = angleDeg * PI / 180.0
                    val dx = cos(rad).toFloat()
                    val dy = sin(rad).toFloat()
                    drawLine(
                        color = white.copy(alpha = 0.72f),
                        start = Offset(
                            sunCenter.x + dx * side * 0.235f,
                            sunCenter.y + dy * side * 0.235f,
                        ),
                        end = Offset(
                            sunCenter.x + dx * side * 0.33f,
                            sunCenter.y + dy * side * 0.33f,
                        ),
                        strokeWidth = side * 0.055f,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
