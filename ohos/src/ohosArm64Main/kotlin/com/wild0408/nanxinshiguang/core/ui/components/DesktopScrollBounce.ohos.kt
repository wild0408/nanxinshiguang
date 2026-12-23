package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haooz.nexioui.topappbar.SharedScrollBehavior

/**
 * 鸿蒙原生（ohosArm64）实现：与 Android 端同理，触屏滚动与越界弹性回弹已由 NexioUI
 * `overScrollVertical()` 原生驱动，此处直接透传 [this]，无需额外的桌面滚轮逻辑。
 */
@Composable
actual fun Modifier.desktopWheelScrollAndBounce(
    scrollBehavior: SharedScrollBehavior?,
    onBounceOffsetChanged: ((Float) -> Unit)?,
): Modifier = this
