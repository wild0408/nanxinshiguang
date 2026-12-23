package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haooz.nexioui.topappbar.SharedScrollBehavior

/**
 * 桌面端滚轮/触控板越界弹性回弹与短内容页折叠滚动支持：
 * - Android 端原生已由触摸拖拽 + NexioUI `overScrollVertical()` 驱动，直接透传无开销；
 * - Skiko/桌面端补齐 `MouseWheelScrollingLogic` 在触顶、触底或短内容页丢弃滚轮事件时的
 *   大标题折叠/展开联动与 NexioUI `OverscrollMath` 弹性阻尼回弹。
 */
@Composable
expect fun Modifier.desktopWheelScrollAndBounce(
    scrollBehavior: SharedScrollBehavior? = null,
    onBounceOffsetChanged: ((Float) -> Unit)? = null,
): Modifier
