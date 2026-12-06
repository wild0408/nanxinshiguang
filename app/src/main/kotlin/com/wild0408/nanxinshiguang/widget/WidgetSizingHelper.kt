package com.wild0408.nanxinshiguang.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.wild0408.nanxinshiguang.R
import kotlin.math.roundToInt

/**
 * 2×2 桌面小组件自适应正方形计算结果。
 *
 * @property verticalPaddingDp 需要加在 `widget_root` 顶部与底部的对称内边距（单位 dp）。
 * @property effectiveHeightDp 扣减垂直居中留白后的有效卡片高度（单位 dp），供课程条数估算使用。
 */
data class SquarePaddingSpec(
    val verticalPaddingDp: Float,
    val effectiveHeightDp: Int,
)

/**
 * 处理 2×2 桌面小组件在窄高网格（如 HyperOS / MIUI 4×6、4×7）中被拉成长方形的问题：
 * 当宿主分配的 2×2 单元格满足 `widthDp < heightDp <= widthDp * 1.55f` 时，
 * 为外层透明容器 `widget_root` 施加对称上下 padding，让 `inner_content_card` 居中渲染为 1:1 正方形；
 * 当用户主动拉长成 2×3 / 2×4（`heightDp > widthDp * 1.55f`）或单元格本身宽 >= 高时，显式清零 padding。
 */
object WidgetSizingHelper {

    private const val MAX_AUTO_SQUARE_ASPECT_RATIO = 1.55f
    private const val DEFAULT_HEIGHT_DP = 110

    fun computeSquarePaddingSpec(widthDp: Float, heightDp: Float): SquarePaddingSpec {
        if (widthDp > 0f && heightDp > widthDp && heightDp <= widthDp * MAX_AUTO_SQUARE_ASPECT_RATIO) {
            val padVerticalDp = (heightDp - widthDp) / 2f
            val effectiveHeightDp = minOf(widthDp, heightDp).roundToInt()
            return SquarePaddingSpec(
                verticalPaddingDp = padVerticalDp,
                effectiveHeightDp = effectiveHeightDp,
            )
        }
        val fallbackHeightDp = if (heightDp > 0f) heightDp.roundToInt() else DEFAULT_HEIGHT_DP
        return SquarePaddingSpec(
            verticalPaddingDp = 0f,
            effectiveHeightDp = fallbackHeightDp,
        )
    }

    fun resolvePortraitCellSizeDp(options: Bundle?): Pair<Float, Float> {
        if (options == null) return 0f to 0f

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes: ArrayList<SizeF>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            } else {
                @Suppress("DEPRECATION")
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
            val portraitSize = sizes
                ?.filter { it.width > 0f && it.height > 0f }
                ?.minByOrNull { it.width }
            if (portraitSize != null) {
                return portraitSize.width to portraitSize.height
            }
        }

        val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
        val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val portraitHeight = if (maxHeight > 0) maxHeight else minHeight
        return minWidth.toFloat() to portraitHeight.toFloat()
    }

    fun applySquarePadding(
        context: Context,
        rv: RemoteViews,
        spec: SquarePaddingSpec,
        rootViewId: Int = R.id.widget_root,
    ) {
        val padPx = if (spec.verticalPaddingDp > 0f) {
            (spec.verticalPaddingDp * context.resources.displayMetrics.density).roundToInt()
        } else {
            0
        }
        rv.setViewPadding(rootViewId, 0, padPx, 0, padPx)
    }

    fun applySquarePadding(
        context: Context,
        rv: RemoteViews,
        options: Bundle?,
        rootViewId: Int = R.id.widget_root,
    ): Int {
        val (widthDp, heightDp) = resolvePortraitCellSizeDp(options)
        val spec = computeSquarePaddingSpec(widthDp, heightDp)
        applySquarePadding(context, rv, spec, rootViewId)
        return spec.effectiveHeightDp
    }
}
