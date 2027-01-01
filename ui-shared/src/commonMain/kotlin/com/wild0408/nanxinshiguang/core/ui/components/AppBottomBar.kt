package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.bottombar.BottomBar
import com.haooz.nexioui.bottombar.BottomBarDefaults
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.haooz.softglass.shape.ContinuousCapsule

private val BOTTOM_BAR_HEIGHT = BottomBarDefaults.Height
private const val TAB_WIDTH_FRACTION = BottomBarDefaults.TabWidthFraction
private val MAX_BOTTOM_PILL_WIDTH = 380.dp

@Composable
fun bottomFloatingPadding(): Dp {
    val navBarBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val trim = LocalPlatformUiHost.current.bottomBarBottomInsetTrim
    val adjustedInset = (navBarBottomInset - trim).coerceAtLeast(0.dp)
    val metrics = rememberAdaptiveWindowMetrics()
    val minPad = if (metrics.navigationMode == AdaptiveNavigationMode.COMPACT_BOTTOM_BAR || metrics.isCompactHeight) {
        10.dp
    } else {
        22.dp
    }
    return maxOf(adjustedInset + 2.dp, minPad)
}

@Composable
fun appBottomBarHeight(): Dp = BOTTOM_BAR_HEIGHT + bottomFloatingPadding()

/**
 * 悬浮居中液态玻璃底栏（直接调用 NexioUI 官方 BottomBar）。
 */
@Composable
fun AppBottomBar(
    items: List<BottomBarItem>,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    liquidGlassBackdrop: GlassBackdrop,
    badgeIndices: Set<Int> = emptySet(),
) {
    if (items.isEmpty()) return
    val bottomPadding = bottomFloatingPadding()
    val tabCount = items.size
    val latestOnTabSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding)
            .height(BOTTOM_BAR_HEIGHT),
    ) {
        val maxPillWidth = (maxWidth - 32.dp).coerceAtLeast(200.dp).coerceAtMost(MAX_BOTTOM_PILL_WIDTH)
        val pillWidth = (maxWidth * (TAB_WIDTH_FRACTION * tabCount)).coerceAtMost(maxPillWidth)
        val effectiveFraction = (pillWidth / maxWidth) / tabCount

        BottomBar(
            items = items,
            selectedIndex = selectedTab.coerceIn(0, tabCount - 1),
            onSelect = { latestOnTabSelected(it) },
            backdrop = liquidGlassBackdrop,
            modifier = Modifier.fillMaxWidth(),
            height = BOTTOM_BAR_HEIGHT,
            tabWidthFraction = effectiveFraction,
        )

        if (badgeIndices.isNotEmpty()) {
            val pillLeft = (maxWidth - pillWidth) / 2f
            val tabWidth = pillWidth / tabCount
            val ringColor = NexioTheme.colorScheme.surface.copy(alpha = 0.85f)
            badgeIndices.forEach { idx ->
                if (idx in 0 until tabCount) {
                    val centerX = pillLeft + tabWidth * (idx + 0.5f)
                    Box(
                        modifier = Modifier
                            .offset(x = centerX + 9.dp, y = 10.dp)
                            .size(8.dp)
                            .clip(ContinuousCapsule)
                            .background(Color(0xFFFF3B30))
                            .border(1.dp, ringColor, ContinuousCapsule),
                    )
                }
            }
        }
    }
}
