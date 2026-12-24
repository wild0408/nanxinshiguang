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

/**
 * 鸿蒙原生（ohosArm64）`PlatformUiHost.kt` 的 expect actual 实现：
 * - [decodeImageBitmap]：复用 Compose-OHOS / ovCompose 内置 Skiko（`org.jetbrains.skia.Image`），
 *   与桌面 / iOS 的 `skikoMain` 实现保持同一语义；
 * - [rememberPlatformWindowMetrics]：通过 Compose `LocalWindowInfo` + `LocalDensity` 计算窗口宽高；
 * - [rememberPlatformTopSystemBarInset]：读取 Compose `WindowInsets.statusBars` 顶部避让。
 *
 * 兼容性说明：
 * - 若所选 Compose-OHOS / ovCompose 发行版不提供 `org.jetbrains.skia`，可改为通过 N-API 委托
 *   ArkTS `@ohos.multimedia.image` 解码为 RGBA 字节后再构造 `ImageBitmap`；
 * - 若目标版本尚未向 Compose 上报 `WindowInsets`，[rememberPlatformTopSystemBarInset] 会安全退化为
 *   `0.dp`，此时由 ArkTS `EntryAbility.syncAvoidAreas` 写入 AppStorage 的 `ohosStatusBarTopPx`
 *   在宿主层兜底，或后续通过 `WindowInsets` 适配层注入真实避让高度。
 */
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
