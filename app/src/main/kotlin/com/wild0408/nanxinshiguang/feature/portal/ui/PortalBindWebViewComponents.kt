package com.wild0408.nanxinshiguang.feature.portal.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.portal.data.PortalPasskeyBundle
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject

internal const val PORTAL_HOST = "authserver.nuist.edu.cn"
internal const val PORTAL_URL = "https://$PORTAL_HOST/authserver/login"
internal const val PERSON_CENTER_SECURITY_URL = "https://$PORTAL_HOST/personalInfo/personCenter/index.html#/accountsecurity"
private const val DESKTOP_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"

private const val PORTAL_DESKTOP_VIEWPORT_FIX_SCRIPT = """
(function() {
  try {
    var metas = document.getElementsByTagName('meta');
    for (var i = metas.length - 1; i >= 0; i--) {
      if (metas[i].getAttribute('name') === 'viewport') {
        metas[i].parentNode.removeChild(metas[i]);
      }
    }
    var meta = document.createElement('meta');
    meta.name = 'viewport';
    meta.content = 'width=1280, initial-scale=0.28, minimum-scale=0.1, maximum-scale=5.0, user-scalable=yes';
    document.head.appendChild(meta);
    window.dispatchEvent(new Event('resize'));
  } catch (e) {
    console.error('portal viewport fix failed', e);
  }
})();
"""

private const val PORTAL_MODAL_LAYOUT_FIX_SCRIPT = """
(function() {
  try {
    var styleId = '__shiguang_portal_modal_layout_fix__';
    var style = document.getElementById(styleId);
    if (!style) {
      style = document.createElement('style');
      style.id = styleId;
      style.textContent =
        '.ivu-modal-wrap:not(.ivu-modal-hidden) {' +
        'top:16px !important;' +
        'bottom:auto !important;' +
        'left:50% !important;' +
        'height:auto !important;' +
        'max-height:none !important;' +
        'transform:translateX(-50%) !important;' +
        'overflow:auto !important;' +
        '}';
      (document.head || document.documentElement).appendChild(style);
    }
  } catch (e) {
    console.error('portal modal layout fix failed', e);
  }
})();
"""

internal enum class PortalStatus(@StringRes val labelRes: Int) {
    Navigating(R.string.portal_status_navigating),
    WaitingPage(R.string.portal_status_waiting_page),
    Verifying(R.string.portal_status_verifying),
    Registering(R.string.portal_status_registering),
    Success(R.string.portal_bind_success),
}

internal fun WebView.destroyPasskeyWebView() {
    removeJavascriptInterface("NuistPasskey")
    stopLoading()
    webViewClient = WebViewClient()
    destroy()
}

internal fun WebView.refreshRecheckCaptchaJs() {
    evaluateJavascript(
        "window.__nuistRefreshRecheckCaptcha && window.__nuistRefreshRecheckCaptcha();",
        null,
    )
}

internal fun WebView.submitRecheckJs(password: String, captcha: String) {
    val js = "window.__nuistSubmitRecheck && window.__nuistSubmitRecheck(" +
        "${JSONObject.quote(password)}, ${JSONObject.quote(captcha.trim())});"
    evaluateJavascript(js, null)
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
internal fun PortalPasskeyWebView(
    stage: PortalBindStage,
    webStartUrl: String,
    modifier: Modifier,
    savePasskeyBundle: suspend (PortalPasskeyBundle) -> String?,
    onWebViewChanged: (WebView) -> Unit,
    onProgressChanged: (Float) -> Unit,
    onStatusChanged: (PortalStatus) -> Unit,
    onCompleted: () -> Unit,
    onRecheckCaptchaCaptured: (ByteArray) -> Unit,
    onRecheckError: (String, ByteArray?) -> Unit,
    onBridgeStatusUpdate: (PortalStatus, String?) -> Unit,
    onScriptLoadError: (String) -> Unit,
    onMainFrameError: (String) -> Unit,
    onAutoRevealWebFallback: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val currentStage by rememberUpdatedState(stage)
    val currentSavePasskeyBundle by rememberUpdatedState(savePasskeyBundle)
    val currentOnWebViewChanged by rememberUpdatedState(onWebViewChanged)
    val currentOnProgressChanged by rememberUpdatedState(onProgressChanged)
    val currentOnStatusChanged by rememberUpdatedState(onStatusChanged)
    val currentOnCompleted by rememberUpdatedState(onCompleted)
    val currentOnRecheckCaptchaCaptured by rememberUpdatedState(onRecheckCaptchaCaptured)
    val currentOnRecheckError by rememberUpdatedState(onRecheckError)
    val currentOnBridgeStatusUpdate by rememberUpdatedState(onBridgeStatusUpdate)
    val currentOnScriptLoadError by rememberUpdatedState(onScriptLoadError)
    val currentOnMainFrameError by rememberUpdatedState(onMainFrameError)
    val currentOnAutoRevealWebFallback by rememberUpdatedState(onAutoRevealWebFallback)

    AndroidView(
        modifier = modifier,
        factory = {
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                setBackgroundColor(
                    if (currentStage == PortalBindStage.WebFallback) {
                        android.graphics.Color.WHITE
                    } else {
                        android.graphics.Color.TRANSPARENT
                    },
                )
                visibility = if (currentStage == PortalBindStage.WebFallback) View.VISIBLE else View.INVISIBLE
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                settings.userAgentString = DESKTOP_USER_AGENT
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
                settings.javaScriptCanOpenWindowsAutomatically = true
                settings.setSupportMultipleWindows(true)
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                CookieManager.getInstance().setAcceptCookie(true)
                addJavascriptInterface(PortalPasskeyBridge { raw ->
                    scope.launch {
                        handlePortalMessage(
                            raw = raw,
                            savePasskeyBundle = { bundle -> currentSavePasskeyBundle(bundle) },
                            onCompleted = { currentOnCompleted() },
                            onRecheckCaptcha = { dataUrl ->
                                AppLog.d("PortalBindScreen", "recheck captcha captured len=${dataUrl.length}")
                                decodeDataUrlBytes(dataUrl)?.let { bytes ->
                                    currentOnRecheckCaptchaCaptured(bytes)
                                }
                            },
                            onRecheckError = { msg, freshDataUrl ->
                                currentOnRecheckError(msg, freshDataUrl?.let(::decodeDataUrlBytes))
                            },
                            update = { nextStatus, nextError ->
                                currentOnBridgeStatusUpdate(nextStatus, nextError)
                            },
                        )
                    }
                }, "NuistPasskey")
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        currentOnProgressChanged(newProgress / 100f)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url ?: return false
                        if (url.scheme == "http" && url.host == PORTAL_HOST) {
                            view?.loadUrl(url.buildUpon().scheme("https").build().toString())
                            return true
                        }
                        return false
                    }

                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        AppLog.d("PortalBindScreen", "web started=${url?.substringBefore('?')}")
                        currentOnStatusChanged(PortalStatus.WaitingPage)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        AppLog.d("PortalBindScreen", "web finished=${url?.substringBefore('?')}")
                        if (url?.contains("personCenter", ignoreCase = true) == true) {
                            view?.evaluateJavascript(PORTAL_DESKTOP_VIEWPORT_FIX_SCRIPT, null)
                            view?.evaluateJavascript(PORTAL_MODAL_LAYOUT_FIX_SCRIPT, null)
                            currentOnStatusChanged(PortalStatus.Navigating)
                            val script = runCatching {
                                context.assets.open("portal_passkey.js").bufferedReader().use { it.readText() }
                                    .replace("__DEVICE_NAME__", "\"拾光(Android)\"")
                            }.getOrNull()
                            if (script == null) {
                                currentOnScriptLoadError("绑定脚本加载失败")
                            } else {
                                view?.evaluateJavascript(script, null)
                            }
                        } else if (currentStage == PortalBindStage.Recheck &&
                            (url?.contains("/authserver/login", ignoreCase = true) == true ||
                                url?.contains("/authserver/reAuthCheck/", ignoreCase = true) == true)
                        ) {
                            // 会话未进入个人中心时自动显露网页，避免用户干等动态码
                            currentOnAutoRevealWebFallback()
                        }
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?,
                    ) {
                        if (request?.isForMainFrame == true) {
                            val msg = error?.description?.toString() ?: "页面加载失败"
                            currentOnMainFrameError(msg)
                        }
                    }

                    override fun onReceivedSslError(
                        view: WebView?,
                        handler: SslErrorHandler?,
                        error: android.net.http.SslError?,
                    ) {
                        handler?.cancel()
                    }
                }
                currentOnWebViewChanged(this)
                loadUrl(webStartUrl)
            }
        },
        update = { view ->
            currentOnWebViewChanged(view)
            val isWebVisible = stage == PortalBindStage.WebFallback
            val expectedVisibility = if (isWebVisible) View.VISIBLE else View.INVISIBLE
            if (view.visibility != expectedVisibility) {
                view.setBackgroundColor(
                    if (isWebVisible) android.graphics.Color.WHITE else android.graphics.Color.TRANSPARENT,
                )
                view.visibility = expectedVisibility
                view.requestLayout()
                view.invalidate()
            }
        },
    )
}

@Composable
internal fun PortalWebFallbackOverlay(
    progress: Float,
    webError: String?,
    topPadding: Dp,
) {
    // 底层 WebView 已在此时置 VISIBLE，此处只叠加顶部细进度条与错误提示，不遮挡下方网页交互
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topPadding),
    ) {
        if (progress < 1f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(NexioTheme.colorScheme.surfaceContainerHigh),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(2.dp)
                        .background(NexioTheme.colorScheme.primary),
                )
            }
        }
        if (!webError.isNullOrBlank()) {
            NexioText(
                text = webError,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NexioTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.error,
            )
        }
    }
}

private fun decodeDataUrlBytes(dataUrl: String): ByteArray? {
    val base64Part = dataUrl.substringAfter("base64,", missingDelimiterValue = "")
    if (base64Part.isBlank()) return null
    return runCatching { Base64.decode(base64Part, Base64.DEFAULT) }.getOrNull()
}

private class PortalPasskeyBridge(private val onMessage: (String) -> Unit) {
    @JavascriptInterface
    fun postMessage(message: String) = onMessage(message)
}

private suspend fun handlePortalMessage(
    raw: String,
    savePasskeyBundle: suspend (PortalPasskeyBundle) -> String?,
    onCompleted: () -> Unit,
    onRecheckCaptcha: (String) -> Unit,
    onRecheckError: (String, String?) -> Unit,
    update: (PortalStatus, String?) -> Unit,
) {
    val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
        ?: return update(PortalStatus.WaitingPage, "页面消息格式异常，请重试")
    when (root["type"]?.jsonPrimitive?.content) {
        "log" -> {
            val msg = root["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (msg.isNotBlank()) AppLog.d("PortalPasskey", msg)
        }
        "recheck_captcha" -> {
            val dataUrl = root["imageDataUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (dataUrl.isNotBlank()) onRecheckCaptcha(dataUrl)
        }
        "recheck_error" -> {
            val msg = root["message"]?.jsonPrimitive?.contentOrNull ?: "验证未通过，请重试"
            val dataUrl = root["imageDataUrl"]?.jsonPrimitive?.contentOrNull
            onRecheckError(msg, dataUrl)
        }
        "status" -> when (root["stage"]?.jsonPrimitive?.content) {
            "navigating" -> update(PortalStatus.Navigating, null)
            "waiting_page" -> update(PortalStatus.WaitingPage, null)
            "verifying" -> update(PortalStatus.Verifying, null)
            "registering" -> update(PortalStatus.Registering, null)
        }
        "error" -> update(PortalStatus.WaitingPage, root["message"]?.jsonPrimitive?.content ?: "绑定失败")
        "success" -> {
            val bundleJson = root["bundle"]?.jsonObject ?: return update(PortalStatus.WaitingPage, "注册结果格式异常")
            val bundle = PortalPasskeyBundle(
                rpId = bundleJson["rpId"]?.jsonPrimitive?.content.orEmpty(),
                credentialId = bundleJson["credentialId"]?.jsonPrimitive?.content.orEmpty(),
                privateKeyPkcs8Pem = bundleJson["privateKeyPkcs8Pem"]?.jsonPrimitive?.content.orEmpty(),
                userId = bundleJson["userId"]?.jsonPrimitive?.content.orEmpty(),
                anonBiometricsId = bundleJson["anonbiometricsd"]?.jsonPrimitive?.content.orEmpty(),
                deviceName = bundleJson["deviceName"]?.jsonPrimitive?.content ?: "拾光(Android)",
                createdAt = bundleJson["createdAt"]?.jsonPrimitive?.content?.toLongOrNull()
                    ?: kotlin.time.Clock.System.now().toEpochMilliseconds(),
            )
            if (bundle.rpId.isBlank() || bundle.credentialId.isBlank() || bundle.privateKeyPkcs8Pem.isBlank() || bundle.userId.isBlank()) {
                update(PortalStatus.WaitingPage, "注册结果缺少必要凭据")
            } else {
                val profileMessage = savePasskeyBundle(bundle)
                update(PortalStatus.Success, profileMessage)
                onCompleted()
            }
        }
    }
}
