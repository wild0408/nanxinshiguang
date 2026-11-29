package com.wild0408.nanxinshiguang.ui.portal

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.PortalPasskeyBundle
import com.wild0408.nanxinshiguang.data.portal.NativeLoginOutcome
import com.wild0408.nanxinshiguang.data.portal.PortalNativeBinder
import com.wild0408.nanxinshiguang.data.portal.PortalProfileResult
import com.wild0408.nanxinshiguang.data.portal.PortalSession
import com.wild0408.nanxinshiguang.data.repository.PortalCredentialRepository
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioPasswordTextField
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import org.koin.compose.koinInject

private const val PORTAL_HOST = "authserver.nuist.edu.cn"
private const val PORTAL_URL = "https://$PORTAL_HOST/authserver/login"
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

private enum class BindMode {
    Native,
    NativeRecheck,
    WebView,
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun PortalBindScreen(
    onBack: () -> Unit,
    onCompleted: () -> Unit,
) {
    val repository: PortalCredentialRepository = koinInject()
    val portalSession: PortalSession = koinInject()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val nativeBinder = remember { PortalNativeBinder() }
    var bindMode by remember { mutableStateOf(BindMode.Native) }

    // 原生登录表单状态
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf("") }
    var needCaptcha by remember { mutableStateOf(true) }
    var captchaBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isPreparing by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }
    var nativeStatus by remember { mutableStateOf<String?>("正在连接南信大统一身份认证…") }
    var nativeError by remember { mutableStateOf<String?>(null) }

    // 原生二次身份验证状态（复用内存中的密码，仅让用户输入 4 位图形动态码）
    var recheckCaptcha by remember { mutableStateOf("") }
    var recheckCaptchaBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isSubmittingRecheck by remember { mutableStateOf(false) }
    var recheckStatus by remember { mutableStateOf<String?>("正在加载二次验证图形动态码…") }
    var recheckError by remember { mutableStateOf<String?>(null) }

    // WebView 状态（用于 NativeRecheck 底层桥接或 WebView 手动兜底）
    var webStartUrl by remember { mutableStateOf(PORTAL_URL) }
    var webNotice by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf(PortalStatus.WaitingPage) }
    var error by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    fun prepareNativeForm() {
        scope.launch {
            isPreparing = true
            nativeError = null
            nativeStatus = "正在连接统一身份认证并获取验证码…"
            val result = nativeBinder.prepare(username)
            isPreparing = false
            result.onSuccess { init ->
                needCaptcha = init.needCaptcha
                captchaBytes = init.captchaImageBytes
                nativeStatus = null
            }.onFailure { err ->
                nativeStatus = null
                nativeError = err.message ?: "无法初始化原生登录，可点击下方切换网页登录"
            }
        }
    }

    fun refreshCaptchaImage() {
        scope.launch {
            val bytes = nativeBinder.refreshCaptcha()
            if (bytes != null && bytes.isNotEmpty()) {
                captchaBytes = bytes
                needCaptcha = true
                captcha = ""
            } else {
                prepareNativeForm()
            }
        }
    }

    fun openNativeRecheck(targetUrl: String) {
        recheckCaptcha = ""
        recheckCaptchaBytes = null
        isSubmittingRecheck = false
        recheckError = null
        recheckStatus = "登录成功，正在获取二次验证图形动态码…"
        webStartUrl = targetUrl
        webNotice = null
        error = null
        status = PortalStatus.Navigating
        bindMode = BindMode.NativeRecheck
    }

    fun openWebViewFallback(targetUrl: String, notice: String?, clearCookies: Boolean) {
        if (clearCookies) {
            android.webkit.CookieManager.getInstance().removeAllCookies(null)
        }
        password = ""
        webStartUrl = targetUrl
        webNotice = notice
        error = null
        status = PortalStatus.Navigating
        bindMode = BindMode.WebView
    }

    fun loadPortal(clearCookies: Boolean = false) {
        if (clearCookies) {
            android.webkit.CookieManager.getInstance().removeAllCookies(null)
        }
        error = null
        status = PortalStatus.Navigating
        webView?.loadUrl(webStartUrl)
    }

    LaunchedEffect(Unit) {
        prepareNativeForm()
    }

    BackHandler {
        when {
            bindMode == BindMode.WebView && webView?.canGoBack() == true -> webView?.goBack()
            bindMode == BindMode.WebView || bindMode == BindMode.NativeRecheck -> {
                password = ""
                bindMode = BindMode.Native
                prepareNativeForm()
            }
            else -> onBack()
        }
    }

    DocumentPageScaffold(
        title = stringResource(R.string.portal_bind_title),
        onBack = {
            password = ""
            onBack()
        },
        collapsedOnly = true,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = {
                    when (bindMode) {
                        BindMode.Native -> prepareNativeForm()
                        BindMode.NativeRecheck -> {
                            recheckError = null
                            recheckStatus = "正在刷新图形动态码…"
                            webView?.evaluateJavascript("window.__nuistRefreshRecheckCaptcha && window.__nuistRefreshRecheckCaptcha();", null)
                        }
                        BindMode.WebView -> loadPortal(clearCookies = error == null)
                    }
                },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = stringResource(R.string.portal_retry),
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, _, _ ->
        if (bindMode == BindMode.Native) {
            val captchaBitmap = remember(captchaBytes) {
                captchaBytes?.let { bytes ->
                    runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .imePadding(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "native_login_form") {
                    SmallTitle(text = "统一身份认证")
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TextField(
                                value = username,
                                onValueChange = { username = it },
                                label = "学号 / 工号",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            NexioPasswordTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = "统一身份认证密码",
                                enabled = !isSubmitting,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            if (needCaptcha || captchaBitmap != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextField(
                                        value = captcha,
                                        onValueChange = { captcha = it },
                                        label = "图形验证码",
                                        useLabelAsPlaceholder = true,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(116.dp)
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(NexioTheme.colorScheme.surfaceContainerHigh)
                                            .clickable(enabled = !isPreparing && !isSubmitting) {
                                                refreshCaptchaImage()
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (captchaBitmap != null) {
                                            Image(
                                                bitmap = captchaBitmap,
                                                contentDescription = "点击刷新图形验证码",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(4.dp),
                                            )
                                        } else {
                                            NexioText(
                                                text = if (isPreparing) "加载中…" else "点击刷新",
                                                style = NexioTheme.textStyles.footnote1,
                                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }
                                    }
                                }
                            }

                            if (!nativeError.isNullOrBlank()) {
                                NexioText(
                                    text = nativeError.orEmpty(),
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.error,
                                )
                            } else if (!nativeStatus.isNullOrBlank()) {
                                NexioText(
                                    text = nativeStatus.orEmpty(),
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }

                            NexioTextButton(
                                text = if (isSubmitting) "正在登录并绑定…" else "登录并绑定",
                                onClick = {
                                    scope.launch {
                                        isSubmitting = true
                                        nativeError = null
                                        nativeStatus = "正在验证账号并注册本机通行密钥…"
                                        val outcome = nativeBinder.loginAndRegisterPasskey(
                                            username = username,
                                            password = password,
                                            captcha = captcha,
                                        )
                                        isSubmitting = false
                                        when (outcome) {
                                            is NativeLoginOutcome.BoundNative -> {
                                                password = ""
                                                nativeStatus = "通行密钥注册成功，正在同步身份信息…"
                                                repository.save(outcome.bundle)
                                                val profileResult = portalSession.fetchUserProfile(force = true)
                                                if (profileResult is PortalProfileResult.Success) {
                                                    repository.saveProfile(profileResult.profile)
                                                }
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                onCompleted()
                                            }
                                            is NativeLoginOutcome.NeedsWebRecheck -> {
                                                openNativeRecheck(targetUrl = outcome.targetUrl)
                                            }
                                            is NativeLoginOutcome.FallbackToWebView -> {
                                                openWebViewFallback(
                                                    targetUrl = outcome.targetUrl,
                                                    notice = outcome.message,
                                                    clearCookies = false,
                                                )
                                            }
                                            is NativeLoginOutcome.Failed -> {
                                                nativeStatus = null
                                                nativeError = outcome.message
                                                captcha = ""
                                                if (outcome.captchaImageBytes != null && outcome.captchaImageBytes.isNotEmpty()) {
                                                    captchaBytes = outcome.captchaImageBytes
                                                    needCaptcha = true
                                                }
                                            }
                                        }
                                    }
                                },
                                enabled = !isPreparing && !isSubmitting &&
                                    username.isNotBlank() && password.isNotBlank() &&
                                    (!needCaptcha || captcha.isNotBlank()),
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            NexioTextButton(
                                text = "改用网页 / 微信扫码登录",
                                onClick = {
                                    openWebViewFallback(
                                        targetUrl = PORTAL_URL,
                                        notice = null,
                                        clearCookies = true,
                                    )
                                },
                                enabled = !isSubmitting,
                                primary = false,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                item(key = "native_login_note") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            NexioText(
                                text = "安全说明",
                                style = NexioTheme.textStyles.body2,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = "密码仅在本地加密后直连南信大统一身份认证，不会保存或上传至第三方。登录成功后将为本机注册 Passkey 通行密钥，后续免密访问教务与校园服务。",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        } else {
            // NativeRecheck 与 WebView 共用同一个 WebView 实例：
            // NativeRecheck 模式下由不透明原生界面覆盖在上方，用户只需输入图形动态码；
            // 一键切到网页手动完成时无缝显露当前已打开的页面，无需重新加载。
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = paddingValues.calculateTopPadding()),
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
                    val bannerText = error ?: webNotice ?: if (
                        status == PortalStatus.Navigating ||
                        status == PortalStatus.WaitingPage ||
                        status == PortalStatus.Verifying ||
                        status == PortalStatus.Registering
                    ) {
                        stringResource(status.labelRes)
                    } else {
                        null
                    }
                    if (bannerText != null) {
                        NexioText(
                            text = bannerText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            style = NexioTheme.textStyles.footnote1,
                            color = if (error == null) NexioTheme.colorScheme.onSurfaceVariantSummary else NexioTheme.colorScheme.error,
                        )
                    }
                    AndroidView(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .imePadding(),
                        factory = {
                            WebView(context).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.userAgentString = DESKTOP_USER_AGENT
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.layoutAlgorithm = android.webkit.WebSettings.LayoutAlgorithm.NORMAL
                                settings.javaScriptCanOpenWindowsAutomatically = true
                                settings.setSupportMultipleWindows(true)
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                android.webkit.CookieManager.getInstance().setAcceptCookie(true)
                                addJavascriptInterface(PortalPasskeyBridge { raw ->
                                    scope.launch {
                                        handlePortalMessage(
                                            raw = raw,
                                            repository = repository,
                                            portalSession = portalSession,
                                            onCompleted = {
                                                password = ""
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                onCompleted()
                                            },
                                            onRecheckCaptcha = { dataUrl ->
                                                decodeDataUrlBytes(dataUrl)?.let { bytes ->
                                                    recheckCaptchaBytes = bytes
                                                    recheckStatus = null
                                                    isSubmittingRecheck = false
                                                }
                                            },
                                            onRecheckError = { msg, freshDataUrl ->
                                                isSubmittingRecheck = false
                                                recheckStatus = null
                                                recheckError = msg
                                                recheckCaptcha = ""
                                                freshDataUrl?.let(::decodeDataUrlBytes)?.let { bytes ->
                                                    recheckCaptchaBytes = bytes
                                                }
                                            },
                                        ) { nextStatus, nextError ->
                                            status = nextStatus
                                            error = nextError
                                            if (nextStatus == PortalStatus.Registering) {
                                                password = ""
                                                recheckError = null
                                                recheckStatus = "身份验证通过，正在注册本机通行密钥…"
                                            }
                                            if (nextError != null && bindMode == BindMode.NativeRecheck) {
                                                isSubmittingRecheck = false
                                                recheckError = nextError
                                            }
                                        }
                                    }
                                }, "NuistPasskey")
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress / 100f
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
                                        status = PortalStatus.WaitingPage
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        view?.evaluateJavascript(PORTAL_DESKTOP_VIEWPORT_FIX_SCRIPT, null)
                                        view?.evaluateJavascript(PORTAL_MODAL_LAYOUT_FIX_SCRIPT, null)
                                        if (url?.contains("personCenter", ignoreCase = true) == true) {
                                            status = PortalStatus.Navigating
                                            val script = runCatching {
                                                context.assets.open("portal_passkey.js").bufferedReader().use { it.readText() }
                                                    .replace("__DEVICE_NAME__", "\"拾光(Android)\"")
                                            }.getOrNull()
                                            if (script == null) {
                                                error = "绑定脚本加载失败"
                                            } else {
                                                view?.evaluateJavascript(script, null)
                                            }
                                        }
                                    }

                                    override fun onReceivedError(view: WebView?, request: WebResourceRequest?, webError: android.webkit.WebResourceError?) {
                                        if (request?.isForMainFrame == true) {
                                            error = webError?.description?.toString() ?: "门户页面加载失败"
                                        }
                                    }

                                    override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: android.net.http.SslError?) {
                                        handler?.cancel()
                                    }
                                }
                                webView = this
                                loadUrl(webStartUrl)
                            }
                        },
                        update = { webView = it },
                    )
                }

                if (bindMode == BindMode.NativeRecheck) {
                    val recheckBitmap = remember(recheckCaptchaBytes) {
                        recheckCaptchaBytes?.let { bytes ->
                            runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(NexioTheme.colorScheme.background)
                            .overScrollVertical()
                            .imePadding(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = paddingValues.calculateTopPadding() + 8.dp,
                            bottom = paddingValues.calculateBottomPadding() + 24.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "native_recheck_card") {
                            SmallTitle(text = "二次身份验证")
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    NexioText(
                                        text = "账号登录成功！注册本机通行密钥前，学校要求输入一次图形动态码确认（已自动复用你的登录密码，无需重复填写）。",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TextField(
                                            value = recheckCaptcha,
                                            onValueChange = { recheckCaptcha = it },
                                            label = "图形动态码",
                                            useLabelAsPlaceholder = true,
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(116.dp)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(NexioTheme.colorScheme.surfaceContainerHigh)
                                                .clickable(enabled = !isSubmittingRecheck) {
                                                    recheckError = null
                                                    recheckStatus = "正在刷新图形动态码…"
                                                    webView?.evaluateJavascript(
                                                        "window.__nuistRefreshRecheckCaptcha && window.__nuistRefreshRecheckCaptcha();",
                                                        null,
                                                    )
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (recheckBitmap != null) {
                                                Image(
                                                    bitmap = recheckBitmap,
                                                    contentDescription = "点击刷新图形动态码",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(4.dp),
                                                )
                                            } else {
                                                NexioText(
                                                    text = "加载中…",
                                                    style = NexioTheme.textStyles.footnote1,
                                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                                )
                                            }
                                        }
                                    }

                                    if (!recheckError.isNullOrBlank()) {
                                        NexioText(
                                            text = recheckError.orEmpty(),
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.error,
                                        )
                                    } else if (!recheckStatus.isNullOrBlank()) {
                                        NexioText(
                                            text = recheckStatus.orEmpty(),
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }

                                    NexioTextButton(
                                        text = if (isSubmittingRecheck) "正在验证并绑定…" else "验证并完成绑定",
                                        onClick = {
                                            isSubmittingRecheck = true
                                            recheckError = null
                                            recheckStatus = "正在提交二次验证…"
                                            val js = "window.__nuistSubmitRecheck && window.__nuistSubmitRecheck(" +
                                                "${JSONObject.quote(password)}, ${JSONObject.quote(recheckCaptcha.trim())});"
                                            webView?.evaluateJavascript(js, null)
                                        },
                                        enabled = !isSubmittingRecheck && recheckBitmap != null && recheckCaptcha.isNotBlank(),
                                        primary = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    NexioTextButton(
                                        text = "切到网页手动完成",
                                        onClick = {
                                            password = ""
                                            webNotice = "请在下方弹窗中完成身份验证，通过后将自动注册本机密钥"
                                            bindMode = BindMode.WebView
                                        },
                                        enabled = !isSubmittingRecheck,
                                        primary = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            password = ""
            webView?.apply {
                removeJavascriptInterface("NuistPasskey")
                stopLoading()
                webViewClient = WebViewClient()
                destroy()
            }
            webView = null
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

private enum class PortalStatus(@StringRes val labelRes: Int) {
    Navigating(R.string.portal_status_navigating),
    WaitingPage(R.string.portal_status_waiting_page),
    Verifying(R.string.portal_status_verifying),
    Registering(R.string.portal_status_registering),
    Success(R.string.portal_bind_success),
}

private suspend fun handlePortalMessage(
    raw: String,
    repository: PortalCredentialRepository,
    portalSession: PortalSession,
    onCompleted: () -> Unit,
    onRecheckCaptcha: (String) -> Unit,
    onRecheckError: (String, String?) -> Unit,
    update: (PortalStatus, String?) -> Unit,
) {
    val root = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull()
        ?: return update(PortalStatus.WaitingPage, "绑定页面消息格式异常，请重试")
    when (root["type"]?.jsonPrimitive?.content) {
        "log" -> {
            val msg = root["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (msg.isNotBlank()) android.util.Log.d("PortalPasskey", msg)
        }
        "recheck_captcha" -> {
            val dataUrl = root["imageDataUrl"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (dataUrl.isNotBlank()) onRecheckCaptcha(dataUrl)
        }
        "recheck_error" -> {
            val msg = root["message"]?.jsonPrimitive?.contentOrNull ?: "二次验证未通过，请重试"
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
                repository.save(bundle)
                val profileMessage = when (val result = portalSession.fetchUserProfile(force = true)) {
                    is PortalProfileResult.Success -> {
                        repository.saveProfile(result.profile)
                        null
                    }
                    is PortalProfileResult.NotLoggedIn -> "绑定成功，但暂时无法读取门户身份信息"
                    is PortalProfileResult.NetworkError -> "绑定成功，但网络暂时不可用，身份信息未保存"
                    is PortalProfileResult.Error -> "绑定成功，但身份信息读取失败"
                }
                update(PortalStatus.Success, profileMessage)
                onCompleted()
            }
        }
    }
}
