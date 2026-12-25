package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.WebKit.WKWebView

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun PlatformEmbeddedWebView(
    url: String,
    modifier: Modifier,
): Boolean {
    val nsUrl = NSURL.URLWithString(url) ?: return false
    UIKitView(
        modifier = modifier,
        factory = {
            WKWebView().apply {
                loadRequest(NSURLRequest.requestWithURL(nsUrl))
            }
        },
        update = { webView ->
            if (webView.URL?.absoluteString != url) {
                NSURL.URLWithString(url)?.let { target ->
                    webView.loadRequest(NSURLRequest.requestWithURL(target))
                }
            }
        },
    )
    return true
}
