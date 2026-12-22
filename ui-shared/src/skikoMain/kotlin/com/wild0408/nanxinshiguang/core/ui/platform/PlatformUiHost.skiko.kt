package com.wild0408.nanxinshiguang.core.ui.platform

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import org.jetbrains.skia.Image

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? {
    if (bytes.isEmpty()) return null
    return runCatching {
        Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull()
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun rememberPlatformWindowMetrics(): PlatformWindowMetrics {
    val container = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    return PlatformWindowMetrics(
        widthDp = (container.width / density).toInt(),
        heightDp = (container.height / density).toInt(),
        isInMultiWindowMode = false,
    )
}

@Composable
actual fun rememberPlatformTopSystemBarInset(): Dp =
    WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
