package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overscroll.LocalOverScrollState
import com.haooz.nexioui.overscroll.OverScrollState
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.LocalTopBarMaterial
import com.haooz.nexioui.topbarmaterial.TopBarMaterialThreshold
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.a11y_back
import org.jetbrains.compose.resources.stringResource

/**
 * 统一二级页脚手架（严格遵循《NexioUI 开发指南与踩坑规范》第四章）：
 * - `Modifier.background(surfaceColor)` 位于 `Modifier.layerBackdrop(...)` 之后，保证纯色底采样 coverage 恒为 1；
 * - 在 `LocalOverScrollState` 内部创建 `rememberTopBarMaterialState`，同时观察 `minOf(contentOffset, heightOffset)`；
 * - 返回按钮使用官方 `IconButton(NexioIcons.ChevronBackward)`；
 * - `NexioMaterial.isNone()` 时短路 `layerBackdrop` 且 `LocalOverlayDialogBackdrop` 为 null。
 */
@Composable
fun DocumentPageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    collapsedOnly: Boolean = false,
    endAction: (@Composable (backdropAlpha: Float, shadowAlpha: Float, backdrop: GlassBackdrop) -> Unit)? = null,
    floatingActionButton: (@Composable (GlassBackdrop) -> Unit)? = null,
    fabAlignment: Alignment = Alignment.BottomEnd,
    fabPadding: PaddingValues = PaddingValues(end = 24.dp, bottom = 88.dp),
    underlayBlur: Dp = 0.dp,
    overlayContent: (@Composable (GlassBackdrop) -> Unit)? = null,
    content: @Composable (
        paddingValues: PaddingValues,
        scrollBehavior: SharedScrollBehavior,
        liquidGlassBackdrop: GlassBackdrop,
    ) -> Unit,
) {
    val windowMetrics = rememberAdaptiveWindowMetrics()
    val effectiveCollapsedOnly = collapsedOnly || windowMetrics.preferCollapsedTopBar
    val scrollBehavior = rememberSharedScrollBehavior()
    var wasCollapsedOnly by remember { mutableStateOf(effectiveCollapsedOnly) }
    LaunchedEffect(scrollBehavior, effectiveCollapsedOnly) {
        if (effectiveCollapsedOnly) {
            scrollBehavior.state.heightOffset = scrollBehavior.state.heightOffsetLimit
        } else if (wasCollapsedOnly) {
            // 仅在从折叠模式切回展开模式时复位；首次进入/状态恢复时保留已恢复的 heightOffset，
            // 避免顶栏标题被强制展开而列表仍停留在旧的滚动位置。
            scrollBehavior.state.heightOffset = 0f
        }
        wasCollapsedOnly = effectiveCollapsedOnly
    }

    val surfaceColor = NexioTheme.colorScheme.surface
    val isDark = NexioTheme.isDark
    val statusBarTop = rememberTopSystemBarInset()
    val noTopStatusBar = statusBarTop <= 0.dp
    val backdropSyncKey = remember(isDark, surfaceColor, windowMetrics.widthDp, windowMetrics.heightDp, noTopStatusBar) {
        listOf(isDark, surfaceColor, windowMetrics.widthDp, windowMetrics.heightDp, noTopStatusBar)
    }
    val pageOverScroll = remember { OverScrollState() }
    var desktopBounceOffset by remember { mutableFloatStateOf(0f) }
    val liquidGlassBackdrop = rememberLayerBackdrop()
    var measuredBarHeight by remember { mutableStateOf(if (effectiveCollapsedOnly || windowMetrics.isExpandedWidth) 52.dp else 108.dp) }
    val totalTopInset = statusBarTop + measuredBarHeight

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        topBar = {},
    ) { paddingValues ->
        CompositionLocalProvider(LocalOverScrollState provides pageOverScroll) {
            val materialThresholdPx = with(LocalDensity.current) { TopBarMaterialThreshold.toPx() }
            val material = rememberTopBarMaterialState {
                scrollBehavior.edge.isUnderEdge(materialThresholdPx) ||
                    -pageOverScroll.offset > materialThresholdPx ||
                    -desktopBounceOffset > materialThresholdPx ||
                    (!effectiveCollapsedOnly && -scrollBehavior.state.heightOffset > materialThresholdPx)
            }
            CompositionLocalProvider(
                LocalTopBarMaterial provides material,
                LocalOverlayDialogBackdrop provides if (NexioMaterial.isNone()) null else liquidGlassBackdrop,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // 内容与顶栏在聚焦时一起柔和退焦；浮层在其后绘制且保持清晰。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (underlayBlur > 0.dp) Modifier.blur(underlayBlur) else Modifier),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (NexioMaterial.isNone()) {
                                        Modifier
                                    } else {
                                        Modifier.layerBackdrop(
                                            backdrop = liquidGlassBackdrop,
                                            recordKey = backdropSyncKey,
                                            mustRecord = rememberScrollRecordPredicate(
                                                scrollBehavior = scrollBehavior,
                                                overScrollState = pageOverScroll,
                                                extraOffset = desktopBounceOffset,
                                            ),
                                        )
                                    },
                                )
                                .background(surfaceColor),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .desktopWheelScrollAndBounce(
                                        scrollBehavior = scrollBehavior,
                                        onBounceOffsetChanged = { desktopBounceOffset = it },
                                    ),
                            ) {
                                AdaptiveContentContainer(metrics = windowMetrics) {
                                    content(
                                        PaddingValues(
                                            top = totalTopInset,
                                            bottom = paddingValues.calculateBottomPadding(),
                                        ),
                                        scrollBehavior,
                                        liquidGlassBackdrop,
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.fillMaxWidth()) {
                            ProgressiveBlurTopBar(
                                backdrop = liquidGlassBackdrop,
                                tintColor = surfaceColor,
                                noTopStatusBar = noTopStatusBar,
                                resampleKey = backdropSyncKey.hashCode(),
                            ) {
                                CollapsibleTopAppBar(
                                    title = title,
                                    largeTitle = title,
                                    showLargeTitle = if (effectiveCollapsedOnly) false else null,
                                    showSmallTitle = if (effectiveCollapsedOnly) true else null,
                                    scrollBehavior = scrollBehavior,
                                    materialState = material,
                                    contentPadding = { h -> measuredBarHeight = h },
                                    startAction = { backdropAlpha, shadowAlpha ->
                                        IconButton(
                                            onClick = onBack,
                                            backdrop = liquidGlassBackdrop,
                                            icon = NexioIcons.ChevronBackward,
                                            contentDescription = stringResource(Res.string.a11y_back),
                                            performHapticFeedback = false,
                                            iconSize = 25.dp,
                                            iconOffset = DpOffset(x = (-2).dp, y = 0.dp),
                                            backdropAlpha = backdropAlpha,
                                            shadowAlpha = shadowAlpha,
                                        )
                                    },
                                    endAction = endAction?.let { action ->
                                        { backdropAlpha, shadowAlpha ->
                                            action(backdropAlpha, shadowAlpha, liquidGlassBackdrop)
                                        }
                                    },
                                )
                            }
                        }

                        // 原有悬浮按钮仍绘制在内容和顶栏之上，并自动避让底部导航栏/手势条。
                        floatingActionButton?.let { fab ->
                            Box(
                                modifier = Modifier
                                    .align(fabAlignment)
                                    .navigationBarsPadding()
                                    .padding(fabPadding),
                            ) {
                                fab(liquidGlassBackdrop)
                            }
                        }
                    }

                    overlayContent?.invoke(liquidGlassBackdrop)
                }
            }
        }
    }
}

/** 首帧必录（Float.NaN 初始化），标题折叠、列表滚动、越界回弹、主题切换或窗口尺寸变化时触发重录。 */
@Composable
fun rememberScrollRecordPredicate(
    scrollBehavior: SharedScrollBehavior,
    overScrollState: OverScrollState,
    extraOffset: Float = 0f,
): () -> Boolean {
    val windowMetrics = rememberAdaptiveWindowMetrics()
    val currentHeightOffset = rememberUpdatedState(scrollBehavior.state.heightOffset)
    val currentScrolledPx = rememberUpdatedState(scrollBehavior.edge.scrolledPx)
    val currentEdgeOverScroll = rememberUpdatedState(scrollBehavior.edge.overScrollPx)
    val currentOverScroll = rememberUpdatedState(overScrollState.offset)
    val currentExtraOffset = rememberUpdatedState(extraOffset)
    val currentIsDark = rememberUpdatedState(NexioTheme.isDark)
    val currentSurface = rememberUpdatedState(NexioTheme.colorScheme.surface)
    val currentWidthDp = rememberUpdatedState(windowMetrics.widthDp)
    val currentHeightDp = rememberUpdatedState(windowMetrics.heightDp)
    return remember(scrollBehavior, overScrollState) {
        var lastHeight = Float.NaN
        var lastScrolledPx = Float.NaN
        var lastEdgeOverScroll = Float.NaN
        var lastOverScroll = Float.NaN
        var lastExtraOffset = Float.NaN
        var lastIsDark: Boolean? = null
        var lastSurface = Color.Unspecified
        var lastWidthDp = -1
        var lastHeightDp = -1
        {
            val h = currentHeightOffset.value
            val sp = currentScrolledPx.value
            val eo = currentEdgeOverScroll.value
            val o = currentOverScroll.value
            val ex = currentExtraOffset.value
            val dark = currentIsDark.value
            val surface = currentSurface.value
            val w = currentWidthDp.value
            val vh = currentHeightDp.value
            (
                h != lastHeight ||
                    sp != lastScrolledPx ||
                    eo != lastEdgeOverScroll ||
                    o != lastOverScroll ||
                    ex != lastExtraOffset ||
                    dark != lastIsDark ||
                    surface != lastSurface ||
                    w != lastWidthDp ||
                    vh != lastHeightDp
                ).also {
                lastHeight = h
                lastScrolledPx = sp
                lastEdgeOverScroll = eo
                lastOverScroll = o
                lastExtraOffset = ex
                lastIsDark = dark
                lastSurface = surface
                lastWidthDp = w
                lastHeightDp = vh
            }
        }
    }
}
