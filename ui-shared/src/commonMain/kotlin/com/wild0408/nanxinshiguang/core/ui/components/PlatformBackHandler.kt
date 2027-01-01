package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.runtime.Composable
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * 跨平台统一返回事件拦截（基于 `androidx.navigationevent.compose.NavigationBackHandler`），
 * 替代已弃用的 `BackHandler`，原生支持 Android 14+ 预测性返回手势与多端导航事件分发。
 */
@Composable
fun PlatformBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit,
) {
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = enabled,
        onBackCompleted = onBack,
    )
}
