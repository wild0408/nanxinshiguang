package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * 跨平台内嵌网页渲染视图（用于公告正文 `BulletinBlock.EmbeddedPage`）：
 * - Android：`AndroidView(WebView)`
 * - iOS：`UIKitView(WKWebView)`
 * - Desktop / HarmonyOS：返回 `false`，由上层展示统一跳转卡片。
 */
@Composable
expect fun PlatformEmbeddedWebView(
    url: String,
    modifier: Modifier = Modifier,
): Boolean
