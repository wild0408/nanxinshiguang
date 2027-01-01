package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformTopSystemBarInset
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformWindowMetrics

/**
 * 窗口自适应形态分类（折叠屏展开态、平板横竖屏、国产 ROM 自由小窗/迷你窗、直板机横竖屏）。
 */
enum class AdaptiveWindowTier {
    /** 自由小窗 / 迷你窗 / 分屏紧凑窗口 */
    FREEFORM_COMPACT,

    /** 标准直板手机（含手机横屏） */
    PHONE,

    /** 折叠屏展开态 / 中等宽度窗口（600dp..839dp 且高度充足） */
    MEDIUM_EXPANDED,

    /** 平板 / 大屏宽窗口（>= 840dp 且高度充足） */
    LARGE_TABLET,
}

/**
 * 主导航形态（结合横竖屏与窗口宽高自动切换）。
 */
enum class AdaptiveNavigationMode {
    /** 标准悬浮液态玻璃底栏（手机竖屏、折叠屏/平板竖屏） */
    BOTTOM_BAR,

    /** 紧凑悬浮底栏（自由小窗、极窄窗） */
    COMPACT_BOTTOM_BAR,

    /** 紧凑左侧栏（手机横屏等宽而矮场景：仅图标 + 徽章，彻底释放纵向空间） */
    COMPACT_RAIL,

    /** 标准悬浮液态玻璃侧栏（平板横屏 / 桌面宽窗：图标 + 文字 + 滑动胶囊指示器） */
    FLOATING_RAIL,
}

@Immutable
data class AdaptiveWindowMetrics(
    val widthDp: Int,
    val heightDp: Int,
    val tier: AdaptiveWindowTier,
    val isInMultiWindowMode: Boolean = false,
    val isLandscape: Boolean = widthDp > heightDp,
    val navigationMode: AdaptiveNavigationMode = AdaptiveNavigationMode.BOTTOM_BAR,
) {
    /** 是否为矮屏（手机横屏、上下分屏或小窗） */
    val isCompactHeight: Boolean
        get() = heightDp < 500

    /** 自由小窗/分屏或极矮窗口下自动折叠大标题顶栏，腾出垂直浏览空间 */
    val preferCollapsedTopBar: Boolean
        get() = tier == AdaptiveWindowTier.FREEFORM_COMPACT || isInMultiWindowMode || heightDp < 640

    /** 是否为宽屏（折叠屏展开 / 平板），适合限制文档单栏最大宽度或启用多列网格 */
    val isExpandedWidth: Boolean
        get() = tier == AdaptiveWindowTier.MEDIUM_EXPANDED || tier == AdaptiveWindowTier.LARGE_TABLET

    /** 当前导航形态是否使用左侧栏（区分横竖屏：平板竖屏/折叠屏竖屏保留居中底栏，横屏大屏/手机横屏使用侧栏） */
    val usesSidebar: Boolean
        get() = navigationMode == AdaptiveNavigationMode.COMPACT_RAIL ||
            navigationMode == AdaptiveNavigationMode.FLOATING_RAIL

    /** 文档/设置/表单类页面的居中可读最大宽度 */
    val contentMaxWidth: Dp
        get() = when (tier) {
            AdaptiveWindowTier.LARGE_TABLET -> 760.dp
            AdaptiveWindowTier.MEDIUM_EXPANDED -> 660.dp
            else -> Dp.Unspecified
        }
}

fun classifyAdaptiveWindow(
    widthDp: Int,
    heightDp: Int,
    isInMultiWindowMode: Boolean = false,
): AdaptiveWindowMetrics {
    val isLandscape = widthDp > heightDp
    val isCompactHeight = heightDp < 500
    val tier = when {
        // HyperOS / ColorOS / OriginOS 自由小窗常保持 384dp 虚拟宽、600dp 左右高并置位 multiWindow
        (isInMultiWindowMode && widthDp < 600) || widthDp < 340 ->
            AdaptiveWindowTier.FREEFORM_COMPACT
        // 直板手机横屏（宽而矮，如 840x390dp）归类为 PHONE，不再误判为平板
        isLandscape && isCompactHeight -> AdaptiveWindowTier.PHONE
        isCompactHeight -> AdaptiveWindowTier.FREEFORM_COMPACT
        widthDp >= 840 -> AdaptiveWindowTier.LARGE_TABLET
        widthDp >= 600 -> AdaptiveWindowTier.MEDIUM_EXPANDED
        else -> AdaptiveWindowTier.PHONE
    }
    val navigationMode = when {
        tier == AdaptiveWindowTier.FREEFORM_COMPACT -> AdaptiveNavigationMode.COMPACT_BOTTOM_BAR
        isLandscape && isCompactHeight && widthDp >= 540 -> AdaptiveNavigationMode.COMPACT_RAIL
        isLandscape && widthDp >= 720 && !isCompactHeight -> AdaptiveNavigationMode.FLOATING_RAIL
        else -> AdaptiveNavigationMode.BOTTOM_BAR
    }
    return AdaptiveWindowMetrics(
        widthDp = widthDp,
        heightDp = heightDp,
        tier = tier,
        isInMultiWindowMode = isInMultiWindowMode,
        isLandscape = isLandscape,
        navigationMode = navigationMode,
    )
}

@Composable
fun rememberAdaptiveWindowMetrics(): AdaptiveWindowMetrics {
    val platform = rememberPlatformWindowMetrics()
    return remember(platform.widthDp, platform.heightDp, platform.isInMultiWindowMode) {
        classifyAdaptiveWindow(
            widthDp = platform.widthDp,
            heightDp = platform.heightDp,
            isInMultiWindowMode = platform.isInMultiWindowMode,
        )
    }
}

/**
 * 统一的顶部系统栏避让高度：
 * Android 侧取 `statusBars ∪ captionBar`（兼顾全屏与自由小窗）；桌面/iOS 侧由平台 `actual` 提供。
 */
@Composable
fun rememberTopSystemBarInset(): Dp = rememberPlatformTopSystemBarInset()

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
