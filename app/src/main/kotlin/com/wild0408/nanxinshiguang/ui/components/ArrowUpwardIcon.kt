package com.wild0408.nanxinshiguang.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 向上箭头图标。
 *
 * NexioIcons 缺少「向上箭头」：`ExpandLess` 是 V 形折叠箭头，
 * `ChevronBackward` 是左向箭头，而 `IconButton` 不接受图标旋转参数。
 * 这里按 24x24 视窗自绘描边箭头，线宽 2f 与官方图标一致；
 * 颜色用黑色占位，实际渲染由 `IconButton` 按主题 tint 覆盖。
 */
internal val ArrowUpwardIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ArrowUpward",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ) {
            moveTo(12f, 19f)
            lineTo(12f, 5f)
            moveTo(5f, 12f)
            lineTo(12f, 5f)
            lineTo(19f, 12f)
        }
    }.build()
}
