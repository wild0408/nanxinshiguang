package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

private val SIDEBAR_WIDTH = 88.dp
private val SIDEBAR_CORNER = 28.dp
private val SIDEBAR_ITEM_HEIGHT = 64.dp
private val SIDEBAR_VERTICAL_PADDING = 8.dp
private val SIDEBAR_MARGIN = 12.dp

/** 宽屏（折叠屏展开态 / 平板 / 宽窗口）使用左侧导航栏。 */
@Composable
fun adaptiveNavUsesSidebar(): Boolean = rememberAdaptiveWindowMetrics().isExpandedWidth

/** 当前导航形态下的内容底部避让。宽屏侧栏模式不再为底部胶囊预留大块空白。 */
@Composable
fun adaptiveNavBottomReserve(): Dp {
    val target = if (adaptiveNavUsesSidebar()) {
        bottomFloatingPadding() + 12.dp
    } else {
        appBottomBarHeight() + 24.dp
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
    val target = if (adaptiveNavUsesSidebar()) SIDEBAR_WIDTH + SIDEBAR_MARGIN * 2 else 0.dp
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
 * 自适应主 Tab 导航：
 * - 窄屏：保持原有悬浮液态玻璃底栏；
 * - 宽屏（>=600dp）：平滑滑向左侧并过渡为纵向侧栏；
 * - 尺寸变化（折叠屏展开/合拢、平板横竖屏、桌面窗口缩放）时使用弹簧进度连续过渡。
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
    val useSidebar = adaptiveNavUsesSidebar()
    val progress by animateFloatAsState(
        targetValue = if (useSidebar) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.88f,
            stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = 0.001f,
        ),
        label = "adaptiveNavigationMorph",
    )
    val safePadding = WindowInsets.safeDrawing.asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    val safeStart = safePadding.calculateStartPadding(layoutDirection)
    val safeTop = safePadding.calculateTopPadding()
    val safeBottom = safePadding.calculateBottomPadding()
    val bottomPadding = bottomFloatingPadding()
    val sidebarHeight = SIDEBAR_ITEM_HEIGHT * items.size + SIDEBAR_VERTICAL_PADDING * 2

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val pillCenterX = maxWidth / 2f
        val pillCenterY = maxHeight - bottomPadding - BottomBarDefaults.Height / 2f

        val sidebarLeft = safeStart + SIDEBAR_MARGIN
        val centeredSidebarTop = (maxHeight - sidebarHeight) / 2f
        val minSidebarTop = safeTop + SIDEBAR_MARGIN
        val maxSidebarTop = (maxHeight - sidebarHeight - safeBottom - SIDEBAR_MARGIN)
            .coerceAtLeast(minSidebarTop)
        val sidebarTop = centeredSidebarTop.coerceIn(minSidebarTop, maxSidebarTop)
        val sidebarCenterX = sidebarLeft + SIDEBAR_WIDTH / 2f
        val sidebarCenterY = sidebarTop + sidebarHeight / 2f

        val pillDx = sidebarCenterX - pillCenterX
        val pillDy = sidebarCenterY - pillCenterY
        val entrance = entranceProgress().coerceIn(0f, 1f)
        val entranceAlpha = (entrance * 1.4f).coerceIn(0f, 1f)
        val entranceScale = 0.88f + 0.12f * entrance

        if (!useSidebar || progress < 0.999f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = (1f - progress) * entranceAlpha
                        translationX = pillDx.toPx() * progress
                        translationY = pillDy.toPx() * progress + 64.dp.toPx() * (1f - entrance)
                        val s = entranceScale * (1f - 0.06f * progress)
                        scaleX = s
                        scaleY = s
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

        if (useSidebar || progress > 0.001f) {
            Box(
                modifier = Modifier
                    .offset(x = sidebarLeft, y = sidebarTop)
                    .size(SIDEBAR_WIDTH, sidebarHeight)
                    .graphicsLayer {
                        alpha = progress * entranceAlpha
                        translationX = -20.dp.toPx() * (1f - progress)
                        val s = (0.90f + 0.10f * progress) * entranceScale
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
) {
    val shape = remember { ContinuousRoundedRectangle(SIDEBAR_CORNER) }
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
    val glassEffects: GlassEffectScope.() -> Unit = remember(glassBlur, glassEffectsOn, glassStyle) {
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
                        radiusPx = SIDEBAR_CORNER.toPx(),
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = SIDEBAR_VERTICAL_PADDING),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items.forEachIndexed { index, item ->
                AdaptiveSidebarItem(
                    item = item,
                    selected = index == selectedTab,
                    showBadge = index in badgeIndices,
                    onClick = { onTabSelected(index) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val tint by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.primary
        } else {
            NexioTheme.colorScheme.onSurfaceVariantSummary
        },
        label = "adaptiveSidebarItemTint",
    )
    val indicatorColor by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.primary.copy(alpha = 0.13f) else Color.Transparent,
        label = "adaptiveSidebarItemIndicator",
    )
    val indicatorShape = remember { ContinuousRoundedRectangle(18.dp) }
    val contentDescriptionText = item.contentDescription?.takeIf { it.isNotBlank() } ?: item.label

    Box(
        modifier = modifier
            .semantics {
                this.selected = selected
                contentDescription = contentDescriptionText
            }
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
                .size(width = 72.dp, height = 52.dp)
                .clip(indicatorShape)
                .background(indicatorColor),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NexioIcon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(BottomBarDefaults.IconSize),
                )
                NexioText(
                    text = item.label,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (showBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-5).dp, y = 4.dp)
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
