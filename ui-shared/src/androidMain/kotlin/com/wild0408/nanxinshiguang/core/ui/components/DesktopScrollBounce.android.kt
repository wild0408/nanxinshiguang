package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haooz.nexioui.topappbar.SharedScrollBehavior

@Composable
actual fun Modifier.desktopWheelScrollAndBounce(
    scrollBehavior: SharedScrollBehavior?,
    onBounceOffsetChanged: ((Float) -> Unit)?,
): Modifier = this
