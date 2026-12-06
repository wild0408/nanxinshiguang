package com.wild0408.nanxinshiguang.core.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 窗口自适应形态分类（折叠屏展开态、平板横竖屏、国产 ROM 自由小窗/迷你窗、直板机）。
 */
enum class AdaptiveWindowTier {
    /** 自由小窗 / 迷你窗 / 分屏紧凑窗口 */
    FREEFORM_COMPACT,

    /** 标准直板手机 */
    PHONE,

    /** 折叠屏展开态 / 中等宽度窗口（600dp..839dp） */
    MEDIUM_EXPANDED,

    /** 平板 / 大屏宽窗口（>= 840dp） */
    LARGE_TABLET,
}

@Immutable
data class AdaptiveWindowMetrics(
    val widthDp: Int,
    val heightDp: Int,
    val tier: AdaptiveWindowTier,
    val isInMultiWindowMode: Boolean = false,
) {
    /** 自由小窗/分屏或极矮窗口下自动折叠大标题顶栏，腾出垂直浏览空间 */
    val preferCollapsedTopBar: Boolean
        get() = tier == AdaptiveWindowTier.FREEFORM_COMPACT || isInMultiWindowMode || heightDp < 640

    /** 是否为宽屏（折叠屏展开 / 平板），适合限制文档单栏最大宽度或启用多列网格 */
    val isExpandedWidth: Boolean
        get() = tier == AdaptiveWindowTier.MEDIUM_EXPANDED || tier == AdaptiveWindowTier.LARGE_TABLET

    /** 文档/设置/表单类页面的居中可读最大宽度 */
    val contentMaxWidth: Dp
        get() = when (tier) {
            AdaptiveWindowTier.LARGE_TABLET -> 760.dp
            AdaptiveWindowTier.MEDIUM_EXPANDED -> 640.dp
            else -> Dp.Unspecified
        }
}

internal fun classifyAdaptiveWindow(
    widthDp: Int,
    heightDp: Int,
    isInMultiWindowMode: Boolean = false,
): AdaptiveWindowMetrics {
    val tier = when {
        // HyperOS / ColorOS / OriginOS 自由小窗常保持 384dp 虚拟宽、600dp 左右高并置位 multiWindow
        (isInMultiWindowMode && widthDp < 600) || widthDp < 340 || heightDp < 480 ->
            AdaptiveWindowTier.FREEFORM_COMPACT
        widthDp >= 840 -> AdaptiveWindowTier.LARGE_TABLET
        widthDp >= 600 -> AdaptiveWindowTier.MEDIUM_EXPANDED
        else -> AdaptiveWindowTier.PHONE
    }
    return AdaptiveWindowMetrics(
        widthDp = widthDp,
        heightDp = heightDp,
        tier = tier,
        isInMultiWindowMode = isInMultiWindowMode,
    )
}

@Composable
fun rememberAdaptiveWindowMetrics(): AdaptiveWindowMetrics {
    val config = LocalConfiguration.current
    val context = LocalContext.current
    val isMultiWindow = context.findActivity()?.isInMultiWindowMode == true
    return remember(config.screenWidthDp, config.screenHeightDp, isMultiWindow) {
        classifyAdaptiveWindow(
            widthDp = config.screenWidthDp,
            heightDp = config.screenHeightDp,
            isInMultiWindowMode = isMultiWindow,
        )
    }
}

/**
 * 统一的顶部系统栏避让高度：
 * 全屏模式下取 `statusBars`；自由小窗模式下 `statusBars` 为 0 而系统在顶部绘制小窗标题栏（`captionBar`），
 * 取二者并集可确保全屏与自由小窗下自定义居中标题与内容区始终与 `CollapsibleTopAppBar` 对齐。
 */
@Composable
fun rememberTopSystemBarInset(): Dp {
    return WindowInsets.statusBars
        .union(WindowInsets.captionBar)
        .asPaddingValues()
        .calculateTopPadding()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * 宽屏居中容器：在直板机和自由小窗上无约束铺满；在折叠屏展开态和平板上居中约束最大宽度，
 * 避免设置页、公告页、卡片列表在宽屏上被过度拉长。
 */
@Composable
fun AdaptiveContentContainer(
    modifier: Modifier = Modifier,
    metrics: AdaptiveWindowMetrics = rememberAdaptiveWindowMetrics(),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val maxW = metrics.contentMaxWidth
        Box(
            modifier = if (maxW != Dp.Unspecified) {
                Modifier
                    .fillMaxSize()
                    .widthIn(max = maxW)
            } else {
                Modifier.fillMaxSize()
            },
            content = content,
        )
    }
}
