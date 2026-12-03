package com.wild0408.nanxinshiguang.ui.portal

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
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
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.PortalPasskeyBundle
import com.wild0408.nanxinshiguang.data.portal.NativeLoginOutcome
import com.wild0408.nanxinshiguang.data.portal.NativeMultiFactorCodeSent
import com.wild0408.nanxinshiguang.data.portal.NativeMultiFactorSubmitResult
import com.wild0408.nanxinshiguang.data.portal.NativeRecheckSubmitResult
import com.wild0408.nanxinshiguang.data.portal.PortalNativeBinder
import com.wild0408.nanxinshiguang.data.portal.PortalProfileResult
import com.wild0408.nanxinshiguang.data.portal.PortalSession
import com.wild0408.nanxinshiguang.data.repository.PortalCredentialRepository
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioPasswordTextField
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.json.JSONObject
import org.koin.compose.koinInject

private const val PORTAL_HOST = "authserver.nuist.edu.cn"
private const val PORTAL_URL = "https://$PORTAL_HOST/authserver/login"
private const val PERSON_CENTER_SECURITY_URL = "https://$PORTAL_HOST/personalInfo/personCenter/index.html#/accountsecurity"
private const val DESKTOP_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/128.0.0.0 Safari/537.36"
private val BindSuccessGreen = Color(0xFF2E9E5B)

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

private enum class PortalBindStage(val order: Int, val sheetTitle: String) {
    Login(0, "绑定统一门户"),
    MultiFactor(1, "短信验证"),
    Recheck(2, "安全验证"),
    WebFallback(3, "网页登录"),
    Success(4, "绑定成功"),
}

enum class PortalBindPresentation {
    Page,
    Sheet,
}

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun PortalBindScreen(
    onBack: () -> Unit,
    onCompleted: () -> Unit,
    presentation: PortalBindPresentation = PortalBindPresentation.Page,
    show: Boolean = true,
) {
    val repository: PortalCredentialRepository = koinInject()
    val portalSession: PortalSession = koinInject()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val nativeBinder = remember { PortalNativeBinder() }
    var stage by remember { mutableStateOf(PortalBindStage.Login) }
    var webFallbackReturnStage by remember { mutableStateOf(PortalBindStage.Login) }

    // 原生登录表单状态
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var pendingRecheckPassword by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf("") }
    var needCaptcha by remember { mutableStateOf(true) }
    var captchaBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isPreparing by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }
    var nativeStatus by remember { mutableStateOf<String?>(null) }
    var nativeError by remember { mutableStateOf<String?>(null) }

    // 短信多因素状态
    var mfaCode by remember { mutableStateOf("") }
    var mfaMaskedMobile by remember { mutableStateOf("") }
    var mfaCountdown by remember { mutableIntStateOf(0) }
    var mfaSending by remember { mutableStateOf(false) }
    var mfaVerifying by remember { mutableStateOf(false) }
    var mfaError by remember { mutableStateOf<String?>(null) }
    var mfaStatus by remember { mutableStateOf<String?>(null) }
    var mfaTrustDevice by remember { mutableStateOf(true) }

    // 二次图形动态码状态（自动复用内存中的登录密码；isNativeRecheck=true 时全程零 WebView）
    var isNativeRecheck by remember { mutableStateOf(false) }
    var recheckCaptcha by remember { mutableStateOf("") }
    var recheckCaptchaBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isSubmittingRecheck by remember { mutableStateOf(false) }
    var recheckStatus by remember { mutableStateOf<String?>(null) }
    var recheckError by remember { mutableStateOf<String?>(null) }

    // WebView 底层桥接与网页兜底状态
    var webStartUrl by remember { mutableStateOf(PORTAL_URL) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf(PortalStatus.WaitingPage) }
    var webError by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }

    fun destroyWebView() {
        webView?.apply {
            removeJavascriptInterface("NuistPasskey")
            stopLoading()
            webViewClient = WebViewClient()
            destroy()
        }
        webView = null
    }

    fun clearSecrets() {
        password = ""
        pendingRecheckPassword = ""
    }

    fun resetSessionState() {
        clearSecrets()
        destroyWebView()
        stage = PortalBindStage.Login
        webFallbackReturnStage = PortalBindStage.Login
        captcha = ""
        captchaBytes = null
        needCaptcha = true
        isPreparing = true
        isSubmitting = false
        nativeStatus = null
        nativeError = null
        mfaCode = ""
        mfaMaskedMobile = ""
        mfaCountdown = 0
        mfaSending = false
        mfaVerifying = false
        mfaError = null
        mfaStatus = null
        isNativeRecheck = false
        recheckCaptcha = ""
        recheckCaptchaBytes = null
        isSubmittingRecheck = false
        recheckStatus = null
        recheckError = null
        webStartUrl = PORTAL_URL
        progress = 0f
        status = PortalStatus.WaitingPage
        webError = null
    }

    fun dismissFlow() {
        clearSecrets()
        onBack()
    }

    fun prepareNativeForm() {
        scope.launch {
            isPreparing = true
            nativeError = null
            nativeStatus = null
            val result = nativeBinder.prepare(username)
            isPreparing = false
            result.onSuccess { init ->
                needCaptcha = init.needCaptcha
                captchaBytes = init.captchaImageBytes
                nativeStatus = null
            }.onFailure { err ->
                nativeStatus = null
                nativeError = err.message ?: "初始化失败，可改用网页登录"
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

    fun enterMultiFactor() {
        stage = PortalBindStage.MultiFactor
        mfaCode = ""
        mfaError = null
        mfaStatus = "正在发送验证码…"
        scope.launch {
            mfaSending = true
            val result = runCatching { nativeBinder.sendMultiFactorCode() }
            mfaSending = false
            result.onSuccess { sent: NativeMultiFactorCodeSent ->
                mfaMaskedMobile = sent.maskedMobile
                mfaCountdown = sent.cooldownSeconds.coerceIn(1, 300)
                mfaStatus = null
            }.onFailure { err ->
                mfaStatus = null
                mfaError = err.message ?: "发送失败，请重试"
            }
        }
    }

    fun resendMultiFactorCode() {
        if (mfaCountdown > 0 || mfaSending) return
        mfaCode = ""
        mfaError = null
        enterMultiFactor()
    }

    fun openPureNativeRecheck(initialCaptchaBytes: ByteArray) {
        destroyWebView()
        isNativeRecheck = true
        recheckCaptcha = ""
        recheckCaptchaBytes = initialCaptchaBytes
        isSubmittingRecheck = false
        recheckError = null
        recheckStatus = null
        webStartUrl = PERSON_CENTER_SECURITY_URL
        stage = PortalBindStage.Recheck
    }

    fun openWebRecheck(targetUrl: String) {
        isNativeRecheck = false
        recheckCaptcha = ""
        recheckCaptchaBytes = null
        isSubmittingRecheck = false
        recheckError = null
        recheckStatus = "正在加载动态码…"
        webStartUrl = targetUrl
        webError = null
        progress = 0f
        status = PortalStatus.Navigating
        stage = PortalBindStage.Recheck
    }

    fun refreshRecheckCaptchaImage() {
        recheckError = null
        recheckStatus = "正在刷新…"
        if (isNativeRecheck) {
            scope.launch {
                val bytes = nativeBinder.refreshRecheckCaptcha()
                recheckStatus = null
                if (bytes != null && bytes.isNotEmpty()) {
                    recheckCaptchaBytes = bytes
                    recheckCaptcha = ""
                } else {
                    recheckError = "图形动态码刷新失败，请重试"
                }
            }
        } else {
            webView?.evaluateJavascript(
                "window.__nuistRefreshRecheckCaptcha && window.__nuistRefreshRecheckCaptcha();",
                null,
            )
        }
    }

    fun openWebViewFallback(
        targetUrl: String,
        clearCookies: Boolean,
        returnTo: PortalBindStage = PortalBindStage.Login,
    ) {
        if (clearCookies) {
            CookieManager.getInstance().removeAllCookies(null)
            destroyWebView()
        }
        password = ""
        webFallbackReturnStage = returnTo
        webStartUrl = targetUrl
        webError = null
        status = PortalStatus.Navigating
        stage = PortalBindStage.WebFallback
        if (!clearCookies && webView != null && webView?.url != targetUrl) {
            webView?.loadUrl(targetUrl)
        }
    }

    fun enterSuccess() {
        clearSecrets()
        destroyWebView()
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        stage = PortalBindStage.Success
    }

    fun loadPortal(clearCookies: Boolean = false) {
        if (clearCookies) {
            CookieManager.getInstance().removeAllCookies(null)
        }
        webError = null
        status = PortalStatus.Navigating
        webView?.loadUrl(webStartUrl)
    }

    fun handleBackAction() {
        when (stage) {
            PortalBindStage.Success -> Unit
            PortalBindStage.WebFallback -> {
                if (webView?.canGoBack() == true) {
                    webView?.goBack()
                } else if (webFallbackReturnStage == PortalBindStage.Recheck) {
                    stage = PortalBindStage.Recheck
                } else {
                    destroyWebView()
                    clearSecrets()
                    stage = PortalBindStage.Login
                    prepareNativeForm()
                }
            }
            PortalBindStage.Recheck -> {
                destroyWebView()
                clearSecrets()
                stage = PortalBindStage.Login
                prepareNativeForm()
            }
            PortalBindStage.MultiFactor -> {
                clearSecrets()
                mfaCode = ""
                mfaError = null
                mfaStatus = null
                stage = PortalBindStage.Login
                prepareNativeForm()
            }
            PortalBindStage.Login -> dismissFlow()
        }
    }

    fun handleRefreshAction() {
        when (stage) {
            PortalBindStage.Login -> prepareNativeForm()
            PortalBindStage.Recheck -> refreshRecheckCaptchaImage()
            PortalBindStage.WebFallback -> loadPortal(clearCookies = webError == null)
            PortalBindStage.MultiFactor, PortalBindStage.Success -> Unit
        }
    }

    fun completeNativeBind(bundle: PortalPasskeyBundle) {
        clearSecrets()
        scope.launch {
            repository.save(bundle)
            enterSuccess()
            // 在成功动效播放期间并行同步账号资料，避免阻塞绿色对勾出场
            val profileResult = runCatching { portalSession.fetchUserProfile(force = true) }.getOrNull()
            if (profileResult is PortalProfileResult.Success) {
                repository.saveProfile(profileResult.profile)
            }
        }
    }

    fun finishWithOutcome(outcome: NativeLoginOutcome) {
        when (outcome) {
            is NativeLoginOutcome.BoundNative -> completeNativeBind(outcome.bundle)
            is NativeLoginOutcome.NeedsNativeRecheck -> {
                if (password.isNotBlank()) {
                    pendingRecheckPassword = password
                    password = ""
                }
                openPureNativeRecheck(initialCaptchaBytes = outcome.captchaImageBytes)
            }
            is NativeLoginOutcome.NeedsWebRecheck -> {
                if (password.isNotBlank()) {
                    pendingRecheckPassword = password
                    password = ""
                }
                openWebRecheck(targetUrl = outcome.targetUrl)
            }
            is NativeLoginOutcome.NeedsMultiFactor -> {
                if (password.isNotBlank()) {
                    pendingRecheckPassword = password
                    password = ""
                }
                nativeStatus = null
                enterMultiFactor()
            }
            is NativeLoginOutcome.FallbackToWebView -> {
                openWebViewFallback(
                    targetUrl = outcome.targetUrl,
                    clearCookies = false,
                    returnTo = PortalBindStage.Login,
                )
            }
            is NativeLoginOutcome.RetryNativeLogin -> {
                stage = PortalBindStage.Login
                if (password.isBlank() && pendingRecheckPassword.isNotBlank()) {
                    password = pendingRecheckPassword
                }
                nativeError = null
                nativeStatus = outcome.message
                captcha = ""
                needCaptcha = outcome.needCaptcha
                captchaBytes = outcome.captchaImageBytes
            }
            is NativeLoginOutcome.Failed -> {
                stage = PortalBindStage.Login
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

    // 打开时初始化并清空旧状态；Sheet 收起时立即清理内存密码与后台 WebView
    LaunchedEffect(presentation, show) {
        if (presentation == PortalBindPresentation.Page || show) {
            resetSessionState()
            prepareNativeForm()
        } else {
            resetSessionState()
        }
    }

    LaunchedEffect(mfaCountdown) {
        if (mfaCountdown > 0) {
            delay(1_000)
            mfaCountdown -= 1
        }
    }

    val keepWebViewAlive = (stage == PortalBindStage.Recheck && !isNativeRecheck) || stage == PortalBindStage.WebFallback
    DisposableEffect(keepWebViewAlive) {
        onDispose {
            if (!keepWebViewAlive) {
                destroyWebView()
            }
        }
    }

    BackHandler(enabled = presentation == PortalBindPresentation.Page || show) {
        handleBackAction()
    }

    val bindContent: @Composable (PaddingValues, Boolean) -> Unit = { paddingValues, sheetExpanded ->
        val isSheet = presentation == PortalBindPresentation.Sheet
        val containerModifier = when {
            !isSheet -> Modifier.fillMaxSize()
            sheetExpanded -> Modifier.fillMaxWidth().fillMaxHeight()
            stage == PortalBindStage.WebFallback -> Modifier.fillMaxWidth().height(580.dp)
            else -> Modifier.fillMaxWidth()
        }

        Box(modifier = containerModifier) {
            // 后台 WebView 与网页兜底共用同一个实例，置于 AnimatedContent 之外避免切阶段重建；
            // Recheck 阶段使用 View.INVISIBLE 保持真实视口尺寸（保障 DOM/canvas 截图）且零像素绘制不闪白。
            if (keepWebViewAlive) {
                val webTopPadding = if (stage == PortalBindStage.WebFallback) {
                    paddingValues.calculateTopPadding()
                } else {
                    0.dp
                }
                val webBottomPadding = if (stage == PortalBindStage.WebFallback) {
                    if (isSheet) WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    else paddingValues.calculateBottomPadding()
                } else {
                    0.dp
                }
                AndroidView(
                    modifier = if (stage == PortalBindStage.WebFallback) {
                        Modifier
                            .fillMaxWidth()
                            .then(if (!isSheet || sheetExpanded) Modifier.fillMaxHeight() else Modifier.height(580.dp))
                            .padding(top = webTopPadding, bottom = webBottomPadding)
                            .imePadding()
                    } else {
                        Modifier.matchParentSize()
                    },
                    factory = {
                        WebView(context).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setBackgroundColor(
                                if (stage == PortalBindStage.WebFallback) {
                                    android.graphics.Color.WHITE
                                } else {
                                    android.graphics.Color.TRANSPARENT
                                },
                            )
                            visibility = if (stage == PortalBindStage.WebFallback) View.VISIBLE else View.INVISIBLE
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
                                        repository = repository,
                                        portalSession = portalSession,
                                        onCompleted = { enterSuccess() },
                                        onRecheckCaptcha = { dataUrl ->
                                            Log.d("PortalBindScreen", "recheck captcha captured len=${dataUrl.length}")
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
                                        webError = nextError
                                        if (nextStatus == PortalStatus.Registering) {
                                            clearSecrets()
                                            recheckError = null
                                            recheckStatus = "正在注册通行密钥…"
                                        }
                                        if (nextError != null && stage == PortalBindStage.Recheck) {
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
                                    Log.d("PortalBindScreen", "web started=${url?.substringBefore('?')}")
                                    status = PortalStatus.WaitingPage
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    Log.d("PortalBindScreen", "web finished=${url?.substringBefore('?')}")
                                    if (url?.contains("personCenter", ignoreCase = true) == true) {
                                        view?.evaluateJavascript(PORTAL_DESKTOP_VIEWPORT_FIX_SCRIPT, null)
                                        view?.evaluateJavascript(PORTAL_MODAL_LAYOUT_FIX_SCRIPT, null)
                                        status = PortalStatus.Navigating
                                        val script = runCatching {
                                            context.assets.open("portal_passkey.js").bufferedReader().use { it.readText() }
                                                .replace("__DEVICE_NAME__", "\"拾光(Android)\"")
                                        }.getOrNull()
                                        if (script == null) {
                                            webError = "绑定脚本加载失败"
                                            if (stage == PortalBindStage.Recheck) {
                                                recheckError = "绑定脚本加载失败"
                                            }
                                        } else {
                                            view?.evaluateJavascript(script, null)
                                        }
                                    } else if (stage == PortalBindStage.Recheck &&
                                        (url?.contains("/authserver/login", ignoreCase = true) == true ||
                                            url?.contains("/authserver/reAuthCheck/", ignoreCase = true) == true)
                                    ) {
                                        // 会话未进入个人中心时自动显露网页，避免用户干等动态码
                                        stage = PortalBindStage.WebFallback
                                    }
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        val msg = error?.description?.toString() ?: "页面加载失败"
                                        webError = msg
                                        if (stage == PortalBindStage.Recheck) {
                                            recheckError = msg
                                            recheckStatus = null
                                        }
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
                            webView = this
                            loadUrl(webStartUrl)
                        }
                    },
                    update = { view ->
                        webView = view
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

            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    val forward = targetState.order >= initialState.order
                    if (targetState == PortalBindStage.Success) {
                        (fadeIn(tween(260)) + scaleIn(
                            initialScale = 0.90f,
                            animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
                        )) togetherWith (fadeOut(tween(180)) + scaleOut(
                            targetScale = 0.92f,
                            animationSpec = tween(180),
                        ))
                    } else {
                        val enterOffset: (Int) -> Int = { if (forward) (it * 0.32f).toInt() else -(it * 0.32f).toInt() }
                        val exitOffset: (Int) -> Int = { if (forward) -(it * 0.32f).toInt() else (it * 0.32f).toInt() }
                        (fadeIn(tween(220, delayMillis = 40)) +
                            scaleIn(
                                initialScale = 0.92f,
                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                            ) +
                            slideInHorizontally(
                                animationSpec = spring(dampingRatio = 0.84f, stiffness = 380f),
                                initialOffsetX = enterOffset,
                            )) togetherWith (
                            fadeOut(tween(170)) +
                                scaleOut(
                                    targetScale = 0.92f,
                                    animationSpec = tween(190, easing = FastOutSlowInEasing),
                                ) +
                                slideOutHorizontally(
                                    animationSpec = tween(210, easing = FastOutSlowInEasing),
                                    targetOffsetX = exitOffset,
                                )
                            ) using SizeTransform(clip = true)
                    }
                },
                label = "portalBindStage",
            ) { currentStage ->
                when (currentStage) {
                    PortalBindStage.Login -> {
                        val captchaBitmap = remember(captchaBytes) {
                            captchaBytes?.let { bytes ->
                                runCatching {
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                }.getOrNull()
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (!isSheet || sheetExpanded) Modifier.fillMaxHeight() else Modifier)
                                .overScrollVertical()
                                .verticalScroll(rememberScrollState())
                                .imePadding()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = paddingValues.calculateTopPadding(),
                                    bottom = paddingValues.calculateBottomPadding(),
                                ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val canSubmitLogin = !isPreparing && !isSubmitting &&
                                        username.isNotBlank() && password.isNotBlank() &&
                                        (!needCaptcha || captcha.isNotBlank())

                                    fun submitLoginForm() {
                                        if (!canSubmitLogin) return
                                        scope.launch {
                                            isSubmitting = true
                                            nativeError = null
                                            nativeStatus = null
                                            val outcome = nativeBinder.loginAndRegisterPasskey(
                                                username = username,
                                                password = password,
                                                captcha = captcha,
                                            )
                                            isSubmitting = false
                                            finishWithOutcome(outcome)
                                        }
                                    }

                                    TextField(
                                        value = username,
                                        onValueChange = { username = it },
                                        label = "学号 / 工号",
                                        useLabelAsPlaceholder = true,
                                        singleLine = true,
                                        enabled = !isSubmitting,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    NexioPasswordTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        label = "统一身份认证密码",
                                        enabled = !isSubmitting,
                                        imeAction = if (needCaptcha || captchaBitmap != null) ImeAction.Next else ImeAction.Done,
                                        keyboardActions = KeyboardActions(
                                            onDone = { submitLoginForm() },
                                        ),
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
                                                enabled = !isSubmitting,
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
                                                        contentDescription = "刷新图形验证码",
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
                                        text = if (isSubmitting) "登录中…" else "登录并绑定",
                                        onClick = { submitLoginForm() },
                                        enabled = canSubmitLogin,
                                        primary = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    NexioTextButton(
                                        text = "网页 / 微信扫码登录",
                                        onClick = {
                                            openWebViewFallback(
                                                targetUrl = PORTAL_URL,
                                                clearCookies = true,
                                                returnTo = PortalBindStage.Login,
                                            )
                                        },
                                        enabled = !isSubmitting,
                                        primary = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    PortalBindStage.MultiFactor -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (!isSheet || sheetExpanded) Modifier.fillMaxHeight() else Modifier)
                                .overScrollVertical()
                                .verticalScroll(rememberScrollState())
                                .imePadding()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = paddingValues.calculateTopPadding(),
                                    bottom = paddingValues.calculateBottomPadding(),
                                ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (mfaMaskedMobile.isNotBlank()) {
                                        NexioText(
                                            text = "已发送至 $mfaMaskedMobile",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TextField(
                                            value = mfaCode,
                                            onValueChange = { mfaCode = it },
                                            label = "短信验证码",
                                            useLabelAsPlaceholder = true,
                                            singleLine = true,
                                            maxLength = 6,
                                            requestFocus = stage == PortalBindStage.MultiFactor && !mfaVerifying,
                                            enabled = !mfaVerifying,
                                            modifier = Modifier.weight(1f),
                                        )
                                        val resendLabel = when {
                                            mfaSending -> "发送中…"
                                            mfaCountdown > 0 -> "${mfaCountdown}s"
                                            else -> "重发"
                                        }
                                        NexioTextButton(
                                            text = resendLabel,
                                            onClick = { resendMultiFactorCode() },
                                            enabled = !mfaSending && mfaCountdown == 0 && !mfaVerifying,
                                            primary = false,
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        NexioText(
                                            text = "信任此设备",
                                            style = NexioTheme.textStyles.body2,
                                            color = NexioTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Switch(
                                            checked = mfaTrustDevice,
                                            onCheckedChange = {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                mfaTrustDevice = it
                                            },
                                        )
                                    }

                                    if (!mfaError.isNullOrBlank()) {
                                        NexioText(
                                            text = mfaError.orEmpty(),
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.error,
                                        )
                                    } else if (!mfaStatus.isNullOrBlank()) {
                                        NexioText(
                                            text = mfaStatus.orEmpty(),
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }

                                    NexioTextButton(
                                        text = if (mfaVerifying) "验证中…" else "验证并继续",
                                        onClick = {
                                            scope.launch {
                                                mfaVerifying = true
                                                mfaError = null
                                                mfaStatus = null
                                                val result = nativeBinder.submitMultiFactorCode(
                                                    code = mfaCode,
                                                    trustDevice = mfaTrustDevice,
                                                    retryUsername = username,
                                                    retryPassword = pendingRecheckPassword,
                                                )
                                                mfaVerifying = false
                                                when (result) {
                                                    is NativeMultiFactorSubmitResult.Completed -> {
                                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                        finishWithOutcome(result.outcome)
                                                    }
                                                    is NativeMultiFactorSubmitResult.Rejected -> {
                                                        mfaError = result.message
                                                    }
                                                    is NativeMultiFactorSubmitResult.NetworkError -> {
                                                        mfaError = result.message
                                                    }
                                                }
                                            }
                                        },
                                        enabled = !mfaVerifying && !mfaSending && mfaCode.isNotBlank(),
                                        primary = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    NexioTextButton(
                                        text = "网页验证",
                                        onClick = {
                                            openWebViewFallback(
                                                targetUrl = PORTAL_URL,
                                                clearCookies = false,
                                                returnTo = PortalBindStage.Login,
                                            )
                                        },
                                        enabled = !mfaVerifying,
                                        primary = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    PortalBindStage.Recheck -> {
                        val recheckBitmap = remember(recheckCaptchaBytes) {
                            recheckCaptchaBytes?.let { bytes ->
                                runCatching {
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                }.getOrNull()
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (!isSheet || sheetExpanded) Modifier.fillMaxHeight() else Modifier)
                                .overScrollVertical()
                                .verticalScroll(rememberScrollState())
                                .imePadding()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = paddingValues.calculateTopPadding(),
                                    bottom = paddingValues.calculateBottomPadding(),
                                ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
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
                                            requestFocus = stage == PortalBindStage.Recheck && !isSubmittingRecheck,
                                            enabled = !isSubmittingRecheck,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(116.dp)
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(NexioTheme.colorScheme.surfaceContainerHigh)
                                                .clickable(enabled = !isSubmittingRecheck) {
                                                    refreshRecheckCaptchaImage()
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (recheckBitmap != null) {
                                                Image(
                                                    bitmap = recheckBitmap,
                                                    contentDescription = "刷新图形动态码",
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
                                        text = if (isSubmittingRecheck) "验证中…" else "验证并完成",
                                        onClick = {
                                            isSubmittingRecheck = true
                                            recheckError = null
                                            recheckStatus = null
                                            if (isNativeRecheck) {
                                                scope.launch {
                                                    val res = nativeBinder.submitNativeRecheck(
                                                        password = pendingRecheckPassword,
                                                        captcha = recheckCaptcha,
                                                    )
                                                    when (res) {
                                                        is NativeRecheckSubmitResult.Bound -> {
                                                            isSubmittingRecheck = false
                                                            completeNativeBind(res.bundle)
                                                        }
                                                        is NativeRecheckSubmitResult.Rejected -> {
                                                            isSubmittingRecheck = false
                                                            recheckStatus = null
                                                            recheckError = res.message
                                                            recheckCaptcha = ""
                                                            res.freshCaptchaBytes?.takeIf { it.isNotEmpty() }?.let {
                                                                recheckCaptchaBytes = it
                                                            }
                                                        }
                                                        is NativeRecheckSubmitResult.NetworkError -> {
                                                            isSubmittingRecheck = false
                                                            recheckStatus = null
                                                            recheckError = res.message
                                                        }
                                                    }
                                                }
                                            } else {
                                                val js = "window.__nuistSubmitRecheck && window.__nuistSubmitRecheck(" +
                                                    "${JSONObject.quote(pendingRecheckPassword)}, ${JSONObject.quote(recheckCaptcha.trim())});"
                                                webView?.evaluateJavascript(js, null)
                                            }
                                        },
                                        enabled = !isSubmittingRecheck && recheckBitmap != null && recheckCaptcha.isNotBlank(),
                                        primary = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    NexioTextButton(
                                        text = "网页完成",
                                        onClick = {
                                            nativeBinder.syncSessionToWebView()
                                            openWebViewFallback(
                                                targetUrl = PERSON_CENTER_SECURITY_URL,
                                                clearCookies = false,
                                                returnTo = PortalBindStage.Recheck,
                                            )
                                        },
                                        enabled = !isSubmittingRecheck,
                                        primary = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    PortalBindStage.WebFallback -> {
                        // 底层 WebView 已在此时置 VISIBLE，此处只叠加顶部细进度条与错误提示，不遮挡下方网页交互
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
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
                            if (!webError.isNullOrBlank()) {
                                NexioText(
                                    text = webError.orEmpty(),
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

                    PortalBindStage.Success -> {
                        LaunchedEffect(Unit) {
                            delay(1050)
                            onCompleted()
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (!isSheet || sheetExpanded) Modifier.fillMaxHeight() else Modifier.height(300.dp))
                                .padding(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = paddingValues.calculateTopPadding(),
                                    bottom = paddingValues.calculateBottomPadding(),
                                ),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AnimatedCheckmarkBadge(
                                color = BindSuccessGreen,
                                modifier = Modifier.size(76.dp),
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            NexioText(
                                text = "绑定成功",
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }

    if (presentation == PortalBindPresentation.Page) {
        DocumentPageScaffold(
            title = stage.sheetTitle,
            onBack = { handleBackAction() },
            collapsedOnly = true,
            endAction = if (stage == PortalBindStage.Login ||
                stage == PortalBindStage.Recheck ||
                stage == PortalBindStage.WebFallback
            ) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    IconButton(
                        onClick = { handleRefreshAction() },
                        backdrop = backdrop,
                        icon = NexioIcons.Refresh,
                        contentDescription = stringResource(R.string.portal_retry),
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                }
            } else {
                null
            },
        ) { paddingValues, _, _ ->
            bindContent(
                PaddingValues(
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                ),
                true,
            )
        }
    } else {
        BlurBottomSheet(
            show = show,
            title = stage.sheetTitle,
            dimBackground = true,
            onDismissRequest = { dismissFlow() },
            startAction = {
                val backdrop = LocalSheetContentBackdrop.current
                val material = LocalSheetTopBarMaterial.current
                if (backdrop != null) {
                    val isSubStage = stage == PortalBindStage.MultiFactor ||
                        stage == PortalBindStage.Recheck ||
                        stage == PortalBindStage.WebFallback
                    IconButton(
                        onClick = { handleBackAction() },
                        backdrop = backdrop,
                        icon = if (isSubStage) NexioIcons.ChevronBackward else NexioIcons.Close,
                        contentDescription = if (isSubStage) "返回" else "关闭",
                        iconSize = if (isSubStage) 25.dp else 24.dp,
                        iconOffset = if (isSubStage) DpOffset(x = (-2).dp, y = 0.dp) else DpOffset.Zero,
                        backdropAlpha = material.backdropAlpha,
                        shadowAlpha = material.shadowAlpha,
                        modifier = Modifier.padding(start = 16.dp),
                    )
                }
            },
            endAction = if (stage == PortalBindStage.Login ||
                stage == PortalBindStage.Recheck ||
                stage == PortalBindStage.WebFallback
            ) {
                {
                    val backdrop = LocalSheetContentBackdrop.current
                    val material = LocalSheetTopBarMaterial.current
                    if (backdrop != null) {
                        IconButton(
                            onClick = { handleRefreshAction() },
                            backdrop = backdrop,
                            icon = NexioIcons.Refresh,
                            contentDescription = stringResource(R.string.portal_retry),
                            backdropAlpha = material.backdropAlpha,
                            shadowAlpha = material.shadowAlpha,
                            modifier = Modifier.padding(end = 16.dp),
                        )
                    }
                }
            } else {
                null
            },
        ) {
            if (!show) return@BlurBottomSheet
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val expanded = LocalBlurBottomSheetContentExpanded.current
            bindContent(
                PaddingValues(
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
                expanded,
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            clearSecrets()
            destroyWebView()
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
        ?: return update(PortalStatus.WaitingPage, "页面消息格式异常，请重试")
    when (root["type"]?.jsonPrimitive?.content) {
        "log" -> {
            val msg = root["message"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (msg.isNotBlank()) Log.d("PortalPasskey", msg)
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
                repository.save(bundle)
                val profileMessage = when (val result = portalSession.fetchUserProfile(force = true)) {
                    is PortalProfileResult.Success -> {
                        repository.saveProfile(result.profile)
                        null
                    }
                    is PortalProfileResult.NotLoggedIn -> "绑定成功，暂无法读取身份信息"
                    is PortalProfileResult.NetworkError -> "绑定成功，网络异常未同步身份"
                    is PortalProfileResult.Error -> "绑定成功，身份信息读取失败"
                }
                update(PortalStatus.Success, profileMessage)
                onCompleted()
            }
        }
    }
}
