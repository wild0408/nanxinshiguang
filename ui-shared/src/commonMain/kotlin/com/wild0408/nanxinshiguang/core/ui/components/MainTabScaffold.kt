package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overscroll.LocalOverScrollState
import com.haooz.nexioui.overscroll.OverScrollState
import com.haooz.nexioui.progressiveblurtopbar.ProgressiveBlurTopBar
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.CollapsibleTopAppBar
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.haooz.nexioui.topappbar.rememberSharedScrollBehavior
import com.haooz.nexioui.topbarmaterial.LocalTopBarMaterial
import com.haooz.nexioui.topbarmaterial.TopBarMaterialThreshold
import com.haooz.nexioui.topbarmaterial.rememberTopBarMaterialState
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop

/**
 * 一级 Tab 页面统一脚手架：
 * - 将内容层录入主壳传入的 [contentBackdrop]，由主壳合成 `mainContentBackdrop` 供悬浮底栏采样；
 * - 顶栏与按钮直接采样 [contentBackdrop]，避免与底栏形成采样循环；
 * - `Modifier.background(surfaceColor)` 位于 `Modifier.layerBackdrop(...)` 之后，保证纯色底 coverage 恒为 1。
 */
@Composable
fun MainTabScaffold(
    title: String,
    contentBackdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    collapsedOnly: Boolean = false,
    showLargeTitle: Boolean? = null,
    backdropRecordKey: Any? = null,
    extraMustRecord: (() -> Boolean)? = null,
    startAction: (@Composable (backdropAlpha: Float, shadowAlpha: Float, backdrop: GlassBackdrop) -> Unit)? = null,
    endAction: (@Composable (backdropAlpha: Float, shadowAlpha: Float, backdrop: GlassBackdrop) -> Unit)? = null,
    content: @Composable (
        contentPadding: PaddingValues,
        scrollBehavior: SharedScrollBehavior,
        topBarHeight: Dp,
    ) -> Unit,
) {
    val windowMetrics = rememberAdaptiveWindowMetrics()
    val effectiveCollapsedOnly = collapsedOnly || windowMetrics.preferCollapsedTopBar
    val scrollBehavior = rememberSharedScrollBehavior()
    LaunchedEffect(scrollBehavior, effectiveCollapsedOnly) {
        if (effectiveCollapsedOnly) {
            scrollBehavior.state.heightOffset = scrollBehavior.state.heightOffsetLimit
        } else {
            scrollBehavior.state.heightOffset = 0f
        }
    }

    val surfaceColor = NexioTheme.colorScheme.surface
    val isDark = NexioTheme.isDark
    val statusBarTop = rememberTopSystemBarInset()
    val noTopStatusBar = statusBarTop <= 0.dp
    val backdropSyncKey = remember(isDark, surfaceColor, windowMetrics.widthDp, windowMetrics.heightDp, noTopStatusBar) {
        listOf(isDark, surfaceColor, windowMetrics.widthDp, windowMetrics.heightDp, noTopStatusBar)
    }
    val effectiveRecordKey = remember(backdropRecordKey, backdropSyncKey) {
        backdropRecordKey to backdropSyncKey
    }
    val pageOverScroll = remember { OverScrollState() }
    var desktopBounceOffset by remember { mutableFloatStateOf(0f) }
    val bottomBarReserve = adaptiveNavBottomReserve()
    val navStartReserve = adaptiveNavContentStartReserve()
    // CollapsibleTopAppBar.contentPadding 上报的是不含状态栏高度的栏体高度，
    // 因此总顶部避让必须叠加 statusBarTop。
    var measuredBarHeight by remember { mutableStateOf(if (effectiveCollapsedOnly || windowMetrics.isExpandedWidth) 52.dp else 108.dp) }
    val totalTopInset = statusBarTop + measuredBarHeight

    CompositionLocalProvider(LocalOverScrollState provides pageOverScroll) {
        val materialThresholdPx = with(LocalDensity.current) { TopBarMaterialThreshold.toPx() }
        val material = rememberTopBarMaterialState {
            scrollBehavior.edge.isUnderEdge(materialThresholdPx) ||
                -pageOverScroll.offset > materialThresholdPx ||
                -desktopBounceOffset > materialThresholdPx ||
                (!effectiveCollapsedOnly && -scrollBehavior.state.heightOffset > materialThresholdPx)
        }
        CompositionLocalProvider(LocalTopBarMaterial provides material) {
            Box(
                modifier = modifier.fillMaxSize(),
            ) {
                val scrollMustRecord = rememberScrollRecordPredicate(
                    scrollBehavior = scrollBehavior,
                    overScrollState = pageOverScroll,
                    extraOffset = desktopBounceOffset,
                )
                val combinedMustRecord = remember(scrollMustRecord, extraMustRecord) {
                    if (extraMustRecord == null) {
                        scrollMustRecord
                    } else {
                        {
                            // 同时调用两个谓词以保持各自的 last 状态同步，避免短路漏记
                            val a = scrollMustRecord()
                            val b = extraMustRecord()
                            a || b
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                            } else {
                                Modifier.layerBackdrop(
                                    backdrop = contentBackdrop,
                                    recordKey = effectiveRecordKey,
                                    mustRecord = combinedMustRecord,
                                )
                            },
                        )
                        .background(surfaceColor),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(start = navStartReserve)
                            .desktopWheelScrollAndBounce(
                                scrollBehavior = scrollBehavior,
                                onBounceOffsetChanged = { desktopBounceOffset = it },
                            ),
                    ) {
                        content(
                            PaddingValues(
                                top = totalTopInset,
                                bottom = bottomBarReserve,
                            ),
                            scrollBehavior,
                            totalTopInset,
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    ProgressiveBlurTopBar(
                        backdrop = contentBackdrop,
                        tintColor = surfaceColor,
                        noTopStatusBar = noTopStatusBar,
                        resampleKey = backdropSyncKey.hashCode(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                        ) {
                            CollapsibleTopAppBar(
                                title = title,
                                largeTitle = title,
                                showLargeTitle = showLargeTitle ?: if (effectiveCollapsedOnly) false else null,
                                showSmallTitle = if (effectiveCollapsedOnly) true else null,
                                scrollBehavior = scrollBehavior,
                                materialState = material,
                                contentPadding = { h -> measuredBarHeight = h },
                                startAction = startAction?.let { action ->
                                    { backdropAlpha, shadowAlpha ->
                                        action(backdropAlpha, shadowAlpha, contentBackdrop)
                                    }
                                },
                                endAction = endAction?.let { action ->
                                    { backdropAlpha, shadowAlpha ->
                                        action(backdropAlpha, shadowAlpha, contentBackdrop)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
