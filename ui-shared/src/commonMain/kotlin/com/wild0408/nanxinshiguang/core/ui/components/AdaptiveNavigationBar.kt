package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.bottombar.BottomBarDefaults
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle

private val SIDEBAR_WIDTH = 84.dp
private val COMPACT_SIDEBAR_WIDTH = 64.dp
private val SIDEBAR_CORNER = 28.dp
private val COMPACT_SIDEBAR_CORNER = 22.dp
private val SIDEBAR_ITEM_HEIGHT = 62.dp
private val COMPACT_SIDEBAR_ITEM_HEIGHT = 48.dp
private val SIDEBAR_VERTICAL_PADDING = 8.dp
private val SIDEBAR_MARGIN = 12.dp
private val COMPACT_SIDEBAR_MARGIN = 10.dp

/** 横屏大屏 / 手机横屏使用左侧导航栏；竖屏（含平板竖屏、折叠屏竖屏）保留居中悬浮底栏。 */
@Composable
fun adaptiveNavUsesSidebar(): Boolean = rememberAdaptiveWindowMetrics().usesSidebar

/** 当前导航形态下的内容底部避让。侧栏模式不再为底部胶囊预留大块空白。 */
@Composable
fun adaptiveNavBottomReserve(): Dp {
    val metrics = rememberAdaptiveWindowMetrics()
    val target = if (metrics.usesSidebar) {
        bottomFloatingPadding() + if (metrics.isCompactHeight) 6.dp else 12.dp
    } else {
        appBottomBarHeight() + if (metrics.isCompactHeight) 14.dp else 24.dp
    }
    val reserve by animateDpAsState(
        targetValue = target,
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = 0.5.dp,
        ),
        label = "adaptiveNavBottomReserve",
    )
    return reserve.coerceAtLeast(0.dp)
}

/** 当前导航形态下的内容左侧避让（在安全区横向 padding 之内）。 */
@Composable
fun adaptiveNavContentStartReserve(): Dp {
    val metrics = rememberAdaptiveWindowMetrics()
    val target = when (metrics.navigationMode) {
        AdaptiveNavigationMode.COMPACT_RAIL -> COMPACT_SIDEBAR_WIDTH + COMPACT_SIDEBAR_MARGIN * 2
        AdaptiveNavigationMode.FLOATING_RAIL -> SIDEBAR_WIDTH + SIDEBAR_MARGIN * 2
        else -> 0.dp
    }
    val reserve by animateDpAsState(
        targetValue = target,
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = 0.5.dp,
        ),
        label = "adaptiveNavStartReserve",
    )
    return reserve.coerceAtLeast(0.dp)
}

/**
 * 自适应主 Tab 导航（区分横竖屏与大屏形态）：
 * - 手机竖屏 / 折叠屏竖屏 / 平板竖屏 / 自由小窗：居中限宽液态玻璃悬浮底栏；
 * - 手机横屏（宽而矮）：左侧紧凑图标导航栏（Compact Rail），释放纵向空间；
 * - 平板横屏 / 桌面宽窗：左侧标准液态玻璃导航栏（Floating Rail），带连续弹簧滑动指示胶囊；
 * - 形态切换采用分阶段交错退入场动效，避免底栏与侧栏半透明重叠重影。
 */
@Composable
fun AdaptiveNavigationBar(
    items: List<BottomBarItem>,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    liquidGlassBackdrop: GlassBackdrop,
    badgeIndices: Set<Int> = emptySet(),
    entranceProgress: () -> Float = { 1f },
) {
    if (items.isEmpty()) return
    val metrics = rememberAdaptiveWindowMetrics()
    val useSidebar = metrics.usesSidebar
    val isCompactRail = metrics.navigationMode == AdaptiveNavigationMode.COMPACT_RAIL
    val progress by animateFloatAsState(
        targetValue = if (useSidebar) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = 0.001f,
        ),
        label = "adaptiveNavigationMorph",
    )
    val railWidth by animateDpAsState(
        targetValue = if (isCompactRail) COMPACT_SIDEBAR_WIDTH else SIDEBAR_WIDTH,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
        label = "adaptiveRailWidth",
    )
    val railItemHeight by animateDpAsState(
        targetValue = if (isCompactRail) COMPACT_SIDEBAR_ITEM_HEIGHT else SIDEBAR_ITEM_HEIGHT,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
        label = "adaptiveRailItemHeight",
    )
    val railMargin = if (isCompactRail) COMPACT_SIDEBAR_MARGIN else SIDEBAR_MARGIN
    val railCorner = if (isCompactRail) COMPACT_SIDEBAR_CORNER else SIDEBAR_CORNER

    val safePadding = WindowInsets.safeDrawing.asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    val safeStart = safePadding.calculateStartPadding(layoutDirection)
    val safeTop = safePadding.calculateTopPadding()
    val safeBottom = safePadding.calculateBottomPadding()
    val sidebarHeight = railItemHeight * items.size + SIDEBAR_VERTICAL_PADDING * 2

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val sidebarLeft = safeStart + railMargin
        val centeredSidebarTop = (maxHeight - sidebarHeight) / 2f
        val minSidebarTop = safeTop + railMargin
        val maxSidebarTop = (maxHeight - sidebarHeight - safeBottom - railMargin)
            .coerceAtLeast(minSidebarTop)
        val sidebarTop = centeredSidebarTop.coerceIn(minSidebarTop, maxSidebarTop)

        val entrance = entranceProgress().coerceIn(0f, 1f)
        val entranceAlpha = (entrance * 1.4f).coerceIn(0f, 1f)
        val entranceScale = 0.88f + 0.12f * entrance

        // 分阶段交错透明度：底栏在前 45% 快速下沉退场，侧栏在 35%..100% 弹性滑入，避免两块玻璃重叠重影
        val bottomPhase = ((1f - progress) / 0.45f).coerceIn(0f, 1f)
        val railPhase = ((progress - 0.35f) / 0.65f).coerceIn(0f, 1f)

        if (!useSidebar || bottomPhase > 0.001f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = bottomPhase * entranceAlpha
                        translationY = 20.dp.toPx() * (1f - bottomPhase) + 64.dp.toPx() * (1f - entrance)
                        val s = entranceScale * (0.94f + 0.06f * bottomPhase)
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    },
            ) {
                AppBottomBar(
                    items = items,
                    selectedTab = selectedTab,
                    onTabSelected = onTabSelected,
                    liquidGlassBackdrop = liquidGlassBackdrop,
                    badgeIndices = badgeIndices,
                )
            }
        }

        if (useSidebar || railPhase > 0.001f) {
            Box(
                modifier = Modifier
                    .offset(x = sidebarLeft, y = sidebarTop)
                    .size(railWidth, sidebarHeight)
                    .graphicsLayer {
                        alpha = railPhase * entranceAlpha
                        translationX = -24.dp.toPx() * (1f - railPhase)
                        val s = (0.92f + 0.08f * railPhase) * entranceScale
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    },
            ) {
                AdaptiveSidebarSurface(
                    items = items,
                    selectedTab = selectedTab,
                    onTabSelected = onTabSelected,
                    liquidGlassBackdrop = liquidGlassBackdrop,
                    badgeIndices = badgeIndices,
                    compact = isCompactRail,
                    itemHeight = railItemHeight,
                    cornerRadius = railCorner,
                )
            }
        }
    }
}

@Composable
private fun AdaptiveSidebarSurface(
    items: List<BottomBarItem>,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    liquidGlassBackdrop: GlassBackdrop,
    badgeIndices: Set<Int>,
    compact: Boolean,
    itemHeight: Dp,
    cornerRadius: Dp,
) {
    val shape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }
    val shapeBlock: () -> Shape = remember(shape) { { shape } }
    val layerBlock: GraphicsLayerScope.() -> Unit = remember { { alpha = 1f } }
    val noSurface: DrawScope.() -> Unit = remember { {} }
    val isDark = NexioTheme.isDark
    val glassBlur = NexioMaterial.glassBlurDp()
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled()
    val glassStyle = NexioMaterial.chromeGlassStyle(
        isDark = isDark,
        fill = ThemeFill,
    )
    val glassEffects: GlassEffectScope.() -> Unit = remember(glassBlur, glassEffectsOn, glassStyle, cornerRadius) {
        {
            if (glassEffectsOn) {
                blur(glassBlur.dp.toPx())
                runtimeShaderEffect(
                    key = "AdaptiveNavigationSidebar",
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    applySoftGlass(
                        style = glassStyle,
                        width = size.width,
                        height = size.height,
                        radiusPx = cornerRadius.toPx(),
                    )
                }
            }
        }
    }
    val borderBrush = remember(isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.22f else 0.78f),
                Color.White.copy(alpha = if (isDark) 0.06f else 0.22f),
            ),
        )
    }

    val safeSelected = selectedTab.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val indicatorWidth = if (compact) 48.dp else 68.dp
    val indicatorHeight = if (compact) 40.dp else 52.dp
    val indicatorShape = remember(compact) { ContinuousRoundedRectangle(if (compact) 15.dp else 18.dp) }
    val indicatorOffsetY by animateDpAsState(
        targetValue = SIDEBAR_VERTICAL_PADDING + itemHeight * safeSelected + (itemHeight - indicatorHeight) / 2f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 420f,
            visibilityThreshold = 0.5.dp,
        ),
        label = "adaptiveSidebarIndicatorY",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .shadow(
                elevation = if (isDark) 18.dp else 14.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.50f else 0.14f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.20f),
            )
            .clip(shape)
            .then(
                if (NexioMaterial.isNone()) {
                    Modifier
                        .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f))
                        .border(
                            width = 0.6.dp,
                            color = NexioTheme.colorScheme.outline.copy(alpha = 0.18f),
                            shape = shape,
                        )
                } else {
                    Modifier
                        .drawBackdrop(
                            backdrop = liquidGlassBackdrop,
                            shadow = null,
                            shape = shapeBlock,
                            effects = glassEffects,
                            layerBlock = layerBlock,
                            onDrawSurface = noSurface,
                        )
                        .background(
                            NexioTheme.colorScheme.surfaceContainer.copy(
                                alpha = if (isDark) 0.34f else 0.42f,
                            ),
                        )
                        .border(
                            width = 0.75.dp,
                            brush = borderBrush,
                            shape = shape,
                        )
                },
            ),
    ) {
        // 连续弹簧滑动的选中胶囊指示器，与底栏液态指示块动效语言一致
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = indicatorOffsetY)
                .size(width = indicatorWidth, height = indicatorHeight)
                .clip(indicatorShape)
                .background(NexioTheme.colorScheme.primary.copy(alpha = if (isDark) 0.18f else 0.13f)),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = SIDEBAR_VERTICAL_PADDING),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items.forEachIndexed { index, item ->
                AdaptiveSidebarItem(
                    item = item,
                    selected = index == safeSelected,
                    showBadge = index in badgeIndices,
                    compact = compact,
                    onClick = { onTabSelected(index) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                )
            }
        }
    }
}

@Composable
private fun AdaptiveSidebarItem(
    item: BottomBarItem,
    selected: Boolean,
    showBadge: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "adaptiveSidebarItemScale",
    )
    val tint by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.primary
        } else {
            NexioTheme.colorScheme.onSurfaceVariantSummary
        },
        label = "adaptiveSidebarItemTint",
    )
    val hoverBg by animateColorAsState(
        targetValue = if (hovered && !selected) {
            NexioTheme.colorScheme.onSurface.copy(alpha = 0.06f)
        } else {
            Color.Transparent
        },
        label = "adaptiveSidebarItemHover",
    )
    val hoverShape = remember(compact) { ContinuousRoundedRectangle(if (compact) 15.dp else 18.dp) }
    val contentDescriptionText = item.contentDescription?.takeIf { it.isNotBlank() } ?: item.label

    Box(
        modifier = modifier
            .semantics {
                this.selected = selected
                contentDescription = contentDescriptionText
            }
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = if (compact) 48.dp else 68.dp, height = if (compact) 40.dp else 52.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(hoverShape)
                .background(hoverBg),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 3.dp),
            ) {
                NexioIcon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(if (compact) 22.dp else BottomBarDefaults.IconSize),
                )
                if (!compact) {
                    NexioText(
                        text = item.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (showBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = if (compact) (-6).dp else (-5).dp, y = if (compact) 5.dp else 4.dp)
                        .size(8.dp)
                        .clip(ContinuousCapsule)
                        .background(Color(0xFFFF3B30))
                        .border(
                            width = 1.dp,
                            color = NexioTheme.colorScheme.surface.copy(alpha = 0.85f),
                            shape = ContinuousCapsule,
                        ),
                )
            }
        }
    }
}
