package com.wild0408.nanxinshiguang.core.ui.platform

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? {
    if (bytes.isEmpty()) return null
    return runCatching {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

@Composable
actual fun rememberPlatformWindowMetrics(): PlatformWindowMetrics {
    val config = LocalConfiguration.current
    return PlatformWindowMetrics(
        widthDp = config.screenWidthDp,
        heightDp = config.screenHeightDp,
    )
}
