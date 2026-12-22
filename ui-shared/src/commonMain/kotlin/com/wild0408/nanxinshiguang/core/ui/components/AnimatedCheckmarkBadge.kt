package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * 动态绘制的绿色圆环 + 顺滑路径描边「√」动效。
 */
@Composable
fun AnimatedCheckmarkBadge(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val circleScale = remember { Animatable(0.55f) }
    val checkProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        circleScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    LaunchedEffect(Unit) {
        delay(120)
        checkProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        )
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            scaleX = circleScale.value
            scaleY = circleScale.value
        },
    ) {
        val radius = size.minDimension / 2f
        drawCircle(
            color = color.copy(alpha = 0.14f),
            radius = radius,
        )
        drawCircle(
            color = color,
            radius = radius - 2.dp.toPx(),
            style = Stroke(width = 3.dp.toPx()),
        )

        val fullPath = Path().apply {
            moveTo(size.width * 0.28f, size.height * 0.52f)
            lineTo(size.width * 0.44f, size.height * 0.67f)
            lineTo(size.width * 0.73f, size.height * 0.36f)
        }
        val measure = PathMeasure().apply { setPath(fullPath, false) }
        val drawn = Path()
        measure.getSegment(0f, measure.length * checkProgress.value, drawn, true)
        drawPath(
            path = drawn,
            color = color,
            style = Stroke(
                width = 4.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}
