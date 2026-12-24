package com.wild0408.nanxinshiguang.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import com.haooz.nexioui.bottombar.BottomBarItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.GridView
import com.haooz.nexioui.icon.extended.Home
import com.haooz.nexioui.icon.extended.ListView
import com.haooz.nexioui.icon.extended.Settings
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaydialog.NexioPopupHost
import com.haooz.nexioui.scaffold.Scaffold
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberCombinedBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveNavigationBar
import com.wild0408.nanxinshiguang.core.ui.components.HorizontalPageSwitch
import com.wild0408.nanxinshiguang.core.ui.components.rememberPageSwitchState
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.nav_course_schedule
import com.wild0408.nanxinshiguang.uishared.resources.nav_service
import com.wild0408.nanxinshiguang.uishared.resources.nav_settings
import com.wild0408.nanxinshiguang.uishared.resources.nav_today_schedule
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Shared layout and page lifetime. Hosts own navigation and tab-specific state. */
@Composable
fun MainTabScaffold(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    hasUpdateBadge: Boolean = false,
    bottomBarEntranceProgress: () -> Float = { 1f },
    pageKey: (Int) -> Any = { it },
    content: @Composable (Int, LayerBackdrop) -> Unit,
) {
    val navItems = listOf(
        BottomBarItem(icon = NexioIcons.ListView, label = stringResource(Res.string.nav_today_schedule)),
        BottomBarItem(icon = NexioIcons.Home, label = stringResource(Res.string.nav_course_schedule)),
        BottomBarItem(icon = NexioIcons.GridView, label = stringResource(Res.string.nav_service)),
        BottomBarItem(icon = NexioIcons.Settings, label = stringResource(Res.string.nav_settings)),
    )

    val pageSwitchState = rememberPageSwitchState(initialPage = selectedTab, pageCount = navItems.size)
    LaunchedEffect(selectedTab) {
        // A cancelled switch can be between pages even when its rounded index matches.
        if (pageSwitchState.visual != selectedTab.toFloat()) pageSwitchState.animateTo(selectedTab)
    }

    val surfaceColor = NexioTheme.colorScheme.surface
    val surfaceBackdrop = rememberLayerBackdrop()
    val todayBackdrop = rememberLayerBackdrop()
    val scheduleBackdrop = rememberLayerBackdrop()
    val serviceBackdrop = rememberLayerBackdrop()
    val settingsBackdrop = rememberLayerBackdrop()
    val bottomBarSampleBackdrop = rememberLayerBackdrop()

    // 严格遵循《NexioUI 开发指南与踩坑规范》分层采样防循环：
    // surfaceBackdrop + 4 Tab 内容层 -> mainContentBackdrop（供底栏采样）
    // mainContentBackdrop + bottomBarSampleBackdrop -> overlayGlassBackdrop（供弹层连续采样）
    val mainContentBackdrop = rememberCombinedBackdrop(
        surfaceBackdrop,
        todayBackdrop,
        scheduleBackdrop,
        serviceBackdrop,
        settingsBackdrop,
    )
    val overlayGlassBackdrop = rememberCombinedBackdrop(mainContentBackdrop, bottomBarSampleBackdrop)

    CompositionLocalProvider(
        LocalOverlayDialogBackdrop provides if (NexioMaterial.isNone()) null else overlayGlassBackdrop,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = surfaceColor,
            popupHost = { NexioPopupHost() },
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                // 不透明纯色垫底层（background 在 layerBackdrop 之后，保证 coverage 恒为 1）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                            } else {
                                Modifier.layerBackdrop(
                                    backdrop = surfaceBackdrop,
                                    recordKey = surfaceColor.value.toLong(),
                                )
                            },
                        )
                        .background(surfaceColor),
                )

                // 冷启动只组合当前页；在首屏稳定后分批预热相邻页面，避免启动后一次性触发四个 Tab 的组合与布局。
                var tabBeyondCount by remember { mutableIntStateOf(0) }
                LaunchedEffect(Unit) {
                    delay(700L)
                    tabBeyondCount = 2
                    delay(900L)
                    tabBeyondCount = 3
                    delay(1200L)
                    tabBeyondCount = navItems.size
                }

                HorizontalPageSwitch(
                    state = pageSwitchState,
                    pageCount = navItems.size,
                    beyondPageCount = tabBeyondCount,
                    pageKey = pageKey,
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    val backdrop = when (pageIndex) {
                        0 -> todayBackdrop
                        1 -> scheduleBackdrop
                        2 -> serviceBackdrop
                        else -> settingsBackdrop
                    }
                    content(pageIndex, backdrop)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(2f)
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                            } else {
                                Modifier.layerBackdrop(
                                    backdrop = bottomBarSampleBackdrop,
                                    recordKey = Triple(selectedTab, hasUpdateBadge, surfaceColor.value),
                                )
                            },
                        ),
                ) {
                    AdaptiveNavigationBar(
                        items = navItems,
                        selectedTab = selectedTab,
                        onTabSelected = onTabSelected,
                        liquidGlassBackdrop = mainContentBackdrop,
                        badgeIndices = if (hasUpdateBadge) setOf(3) else emptySet(),
                        entranceProgress = bottomBarEntranceProgress,
                    )
                }
            }
        }
    }
}
