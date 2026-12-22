package com.wild0408.nanxinshiguang.core.ui.platform

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? {
    if (bytes.isEmpty()) return null
    return runCatching {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

@Composable
actual fun rememberPlatformWindowMetrics(): PlatformWindowMetrics {
    val config = LocalConfiguration.current
    val context = LocalContext.current
    val isMultiWindow = context.findActivity()?.isInMultiWindowMode == true
    return PlatformWindowMetrics(
        widthDp = config.screenWidthDp,
        heightDp = config.screenHeightDp,
        isInMultiWindowMode = isMultiWindow,
    )
}

@Composable
actual fun rememberPlatformTopSystemBarInset(): Dp =
    WindowInsets.statusBars
        .union(WindowInsets.captionBar)
        .asPaddingValues()
        .calculateTopPadding()

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
