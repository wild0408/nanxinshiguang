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
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.viewinterop.AndroidView
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.switch.Switch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.model.PortalPasskeyBundle
import com.wild0408.nanxinshiguang.data.portal.NativeLoginOutcome
import com.wild0408.nanxinshiguang.data.portal.NativeMultiFactorCodeSent
import com.wild0408.nanxinshiguang.data.portal.NativeMultiFactorSubmitResult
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

private const val PORTAL_RECHECK_CAPTURE_SCRIPT = """
(function() {
  if (window.__shiguangRecheckCaptureInstalled) return;
  window.__shiguangRecheckCaptureInstalled = true;
  var last = "";
  function post(data) {
    if (window.NuistPasskey && window.NuistPasskey.postMessage) {
      window.NuistPasskey.postMessage(JSON.stringify(data));
    }
  }
  function emit(dataUrl) {
    if (!dataUrl || dataUrl === last) return;
    last = dataUrl;
    post({ type: "recheck_captcha", imageDataUrl: dataUrl });
  }
  function capture() {
    var root = document.querySelector(".ivu-modal-wrap:not(.ivu-modal-hidden)") || document.body;
    var images = Array.prototype.slice.call(root.querySelectorAll("img"));
    for (var i = 0; i < images.length; i++) {
      var image = images[i];
      var rect = image.getBoundingClientRect();
      if (rect.width < 24 || rect.height < 12) continue;
      var src = image.currentSrc || image.src || "";
      if (src.indexOf("data:image/") === 0) {
        emit(src);
        return;
      }
    }
    var canvases = Array.prototype.slice.call(root.querySelectorAll("canvas"));
    for (var j = 0; j < canvases.length; j++) {
      var canvas = canvases[j];
      if (canvas.width < 24 || canvas.height < 12) continue;
      try {
        emit(canvas.toDataURL("image/png"));
        return;
      } catch (_) {}
    }
  }
  window.__nuistRefreshRecheckCaptcha = function() {
    last = "";
    capture();
  };
  capture();
  window.__shiguangRecheckCaptureTimer = window.setInterval(capture, 300);
})();
"""

private enum class BindMode {
    Native,
    NativeRecheck,
    WebView,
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
    var bindMode by remember { mutableStateOf(BindMode.Native) }

    // 原生登录表单状态
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var pendingRecheckPassword by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf("") }
    var needCaptcha by remember { mutableStateOf(true) }
    var captchaBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isPreparing by remember { mutableStateOf(true) }
    var isSubmitting by remember { mutableStateOf(false) }
    var showSuccess by remember { mutableStateOf(false) }
    var nativeStatus by remember { mutableStateOf<String?>("正在连接南信大统一身份认证…") }
    var nativeError by remember { mutableStateOf<String?>(null) }

    // 原生二次身份验证状态（复用内存中的密码，仅让用户输入 4 位图形动态码）
    var recheckCaptcha by remember { mutableStateOf("") }
    var recheckCaptchaBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isSubmittingRecheck by remember { mutableStateOf(false) }
    var recheckStatus by remember { mutableStateOf<String?>("正在加载二次验证图形动态码…") }
    var recheckError by remember { mutableStateOf<String?>(null) }

    // 新设备多因素（短信）校验状态
    var mfaVisible by remember { mutableStateOf(false) }
    var mfaCode by remember { mutableStateOf("") }
    var mfaMaskedMobile by remember { mutableStateOf("") }
    var mfaCountdown by remember { mutableIntStateOf(0) }
    var mfaSending by remember { mutableStateOf(false) }
    var mfaVerifying by remember { mutableStateOf(false) }
    var mfaError by remember { mutableStateOf<String?>(null) }
    var mfaStatus by remember { mutableStateOf<String?>(null) }
    var mfaTrustDevice by remember { mutableStateOf(true) }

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

    /** 进入新设备短信校验：自动发一条验证码并开启倒计时。 */
    fun enterMultiFactor() {
        mfaVisible = true
        mfaCode = ""
        mfaError = null
        mfaStatus = "正在发送短信验证码…"
        scope.launch {
            mfaSending = true
            val r = runCatching { nativeBinder.sendMultiFactorCode() }
            mfaSending = false
            r.onSuccess { sent: NativeMultiFactorCodeSent ->
                mfaMaskedMobile = sent.maskedMobile
                mfaCountdown = sent.cooldownSeconds.coerceIn(1, 300)
                mfaStatus = sent.message
            }.onFailure { err ->
                mfaStatus = null
                mfaError = err.message ?: "验证码发送失败，请点击重新获取"
            }
        }
    }

    fun resendMultiFactorCode() {
        if (mfaCountdown > 0 || mfaSending) return
        mfaCode = ""
        mfaError = null
        enterMultiFactor()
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

    /** 多因素通过后统一收尾：写入凭据、拉取身份、结束绑定。 */
    fun finishWithOutcome(outcome: NativeLoginOutcome) {
        when (outcome) {
            is NativeLoginOutcome.BoundNative -> scope.launch {
                mfaVisible = false
                nativeStatus = "通行密钥注册成功，正在同步身份信息…"
                repository.save(outcome.bundle)
                val profileResult = portalSession.fetchUserProfile(force = true)
                if (profileResult is PortalProfileResult.Success) {
                    repository.saveProfile(profileResult.profile)
                }
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                showSuccess = true
                scope.launch {
                    kotlinx.coroutines.delay(720)
                    onCompleted()
                }
            }
            is NativeLoginOutcome.NeedsWebRecheck -> {
                if (password.isNotBlank()) {
                    pendingRecheckPassword = password
                    password = ""
                }
                mfaVisible = false
                openNativeRecheck(targetUrl = outcome.targetUrl)
            }
            is NativeLoginOutcome.FallbackToWebView -> {
                mfaVisible = false
                openWebViewFallback(
                    targetUrl = outcome.targetUrl,
                    notice = outcome.message,
                    clearCookies = false,
                )
            }
            is NativeLoginOutcome.NeedsMultiFactor -> {
                mfaVisible = false
                nativeError = outcome.message
            }
            is NativeLoginOutcome.Failed -> {
                mfaVisible = false
                nativeError = outcome.message
            }
        }
    }

    LaunchedEffect(presentation, show) {
        if (presentation == PortalBindPresentation.Page || show) {
            prepareNativeForm()
        }
    }

    // 多因素验证码倒计时
    LaunchedEffect(mfaCountdown) {
        if (mfaCountdown > 0) {
            kotlinx.coroutines.delay(1_000)
            mfaCountdown -= 1
        }
    }

    BackHandler(enabled = presentation == PortalBindPresentation.Page || show) {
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

    val bindStage = when {
        showSuccess -> "success"
        bindMode == BindMode.NativeRecheck -> "recheck"
        bindMode == BindMode.WebView -> "web"
        mfaVisible -> "mfa"
        else -> "login"
    }

    val bindContent: @Composable (PaddingValues) -> Unit = { paddingValues ->
        AnimatedContent(
            targetState = bindStage,
            transitionSpec = {
                (fadeIn(tween(240)) +
                    scaleIn(initialScale = 0.96f, animationSpec = tween(240)) +
                    slideInHorizontally(
                        animationSpec = tween(280),
                        initialOffsetX = { it / 5 },
                    )) togetherWith (
                    fadeOut(tween(180)) +
                        scaleOut(targetScale = 0.98f, animationSpec = tween(180)) +
                        slideOutHorizontally(
                            animationSpec = tween(180),
                            targetOffsetX = { -it / 5 },
                        )
                )
            },
            label = "portalBindStage",
        ) { _ ->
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
                    .imePadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "native_login_form") {
                    AnimatedVisibility(
                        visible = !mfaVisible,
                        enter = fadeIn(animationSpec = tween(240)) +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(240)) +
                            slideInHorizontally(
                                animationSpec = tween(280),
                                initialOffsetX = { it / 5 },
                            ),
                        exit = fadeOut(animationSpec = tween(180)) +
                            scaleOut(targetScale = 0.98f, animationSpec = tween(180)) +
                            slideOutHorizontally(
                                animationSpec = tween(180),
                                targetOffsetX = { -it / 5 },
                            ),
                    ) {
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
                                                showSuccess = true
                                                scope.launch {
                                                    kotlinx.coroutines.delay(720)
                                                    onCompleted()
                                                }
                                            }
                                            is NativeLoginOutcome.NeedsWebRecheck -> {
                                                 if (password.isNotBlank()) {
                                                     pendingRecheckPassword = password
                                                     password = ""
                                                 }
                                                 openNativeRecheck(targetUrl = outcome.targetUrl)
                                            }
                                            is NativeLoginOutcome.NeedsMultiFactor -> {
                                                    pendingRecheckPassword = password
                                                    password = ""
                                                    nativeStatus = null
                                                    enterMultiFactor()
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
                }

                item(key = "native_multi_factor_card") {
                    AnimatedVisibility(
                        visible = mfaVisible,
                        enter = fadeIn(animationSpec = tween(240)) +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(240)) +
                            slideInHorizontally(
                                animationSpec = tween(280),
                                initialOffsetX = { it / 5 },
                            ),
                        exit = fadeOut(animationSpec = tween(180)) +
                            scaleOut(targetScale = 0.98f, animationSpec = tween(180)) +
                            slideOutHorizontally(
                                animationSpec = tween(180),
                                targetOffsetX = { -it / 5 },
                            ),
                    ) {
                        SmallTitle(text = "新设备验证")
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                NexioText(
                                    text = "检测到本机为首次登录的设备，学校要求先完成一次短信验证。" +
                                        if (mfaMaskedMobile.isNotBlank()) "验证码已发送至 $mfaMaskedMobile。" else "",
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )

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
                                        enabled = !mfaVerifying,
                                        modifier = Modifier.weight(1f),
                                    )
                                    val resendLabel = when {
                                        mfaSending -> "发送中…"
                                        mfaCountdown > 0 -> "${mfaCountdown}s 后重发"
                                        else -> "获取验证码"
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
                                        text = "信任此设备，下次无需验证",
                                        style = NexioTheme.textStyles.footnote1,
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
                                    text = if (mfaVerifying) "正在验证并绑定…" else "验证并继续",
                                    onClick = {
                                        scope.launch {
                                            mfaVerifying = true
                                            mfaError = null
                                            mfaStatus = "正在校验短信验证码…"
                                            val result = nativeBinder.submitMultiFactorCode(
                                                code = mfaCode,
                                                trustDevice = mfaTrustDevice,
                                            )
                                            mfaVerifying = false
                                            when (result) {
                                                is NativeMultiFactorSubmitResult.Completed -> {
                                                    mfaStatus = null
                                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                    finishWithOutcome(result.outcome)
                                                }
                                                is NativeMultiFactorSubmitResult.Rejected -> {
                                                    mfaStatus = null
                                                    mfaError = result.message
                                                }
                                                is NativeMultiFactorSubmitResult.NetworkError -> {
                                                    mfaStatus = null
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
                                    text = "改用网页完成验证",
                                    onClick = {
                                        mfaVisible = false
                                        openWebViewFallback(
                                            targetUrl = PORTAL_URL,
                                            notice = "请在新设备校验页面完成短信验证",
                                            clearCookies = false,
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
                    val bannerText = if (bindMode == BindMode.NativeRecheck) {
                        null
                    } else {
                        error ?: webNotice ?: if (
                            status == PortalStatus.Navigating ||
                            status == PortalStatus.WaitingPage ||
                            status == PortalStatus.Verifying ||
                            status == PortalStatus.Registering
                        ) {
                            stringResource(status.labelRes)
                        } else {
                            null
                        }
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
                        modifier = if (bindMode == BindMode.NativeRecheck) {
                            Modifier
                                .size(0.dp)
                                .alpha(0f)
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .imePadding()
                                .navigationBarsPadding()
                        },
                        factory = {
                            WebView(context).apply {
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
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
                                                showSuccess = true
                                                scope.launch {
                                                    kotlinx.coroutines.delay(720)
                                                    onCompleted()
                                                }
                                            },
                                            onRecheckCaptcha = { dataUrl ->
                                                Log.i("PortalBindScreen", "recheck captcha callback dataUrlPresent=${dataUrl.isNotBlank()} length=${dataUrl.length}")
                                                decodeDataUrlBytes(dataUrl)?.let { bytes ->
                                                    recheckCaptchaBytes = bytes
                                                    recheckStatus = null
                                                    isSubmittingRecheck = false
                                                }
                                            },
                                            onRecheckError = { msg, freshDataUrl ->
                                                Log.i("PortalBindScreen", "recheck error message=${msg.take(120)} freshImage=${!freshDataUrl.isNullOrBlank()}")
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
                                        Log.i("PortalBindScreen", "web page started url=${url?.substringBefore('?')}")
                                        status = PortalStatus.WaitingPage
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        Log.i("PortalBindScreen", "web page finished url=${url?.substringBefore('?')}")
                                        view?.evaluateJavascript(PORTAL_DESKTOP_VIEWPORT_FIX_SCRIPT, null)
                                        view?.evaluateJavascript(PORTAL_MODAL_LAYOUT_FIX_SCRIPT, null)
                                        if (url?.contains("reAuthCheck", ignoreCase = true) == true) {
                                            view?.evaluateJavascript(PORTAL_RECHECK_CAPTURE_SCRIPT, null)
                                        }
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

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                                else Modifier,
                            )
                            .overScrollVertical()
                            .verticalScroll(rememberScrollState())
                            .imePadding()
                            .navigationBarsPadding()
                            .padding(
                                start = 16.dp,
                                end = 16.dp,
                                top = paddingValues.calculateTopPadding() + 8.dp,
                                bottom = paddingValues.calculateBottomPadding() + 24.dp,
                            ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                            SmallTitle(text = "二次身份验证")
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
                                                "${JSONObject.quote(pendingRecheckPassword)}, ${JSONObject.quote(recheckCaptcha.trim())});"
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
                                            webNotice = null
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

    if (presentation == PortalBindPresentation.Page) {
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
    ) { paddingValues, _, _ -> bindContent(paddingValues) }
    } else {
        BlurBottomSheet(
            show = show,
            title = "绑定统一门户",
            dimBackground = true,
            onDismissRequest = onBack,
            startAction = {
                val backdrop = LocalSheetContentBackdrop.current
                val material = LocalSheetTopBarMaterial.current
                if (backdrop != null) {
                    IconButton(
                        onClick = onBack,
                        backdrop = backdrop,
                        icon = NexioIcons.Close,
                        contentDescription = "关闭",
                        backdropAlpha = material.backdropAlpha,
                        shadowAlpha = material.shadowAlpha,
                        modifier = Modifier.padding(start = 16.dp),
                    )
                }
            },
        ) {
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val expanded = LocalBlurBottomSheetContentExpanded.current
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (expanded) Modifier.fillMaxHeight() else Modifier.height(620.dp)),
            ) {
            if (showSuccess) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp)
                        .padding(top = 80.dp, bottom = statusBarTop + navBarBottom + 36.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(animationSpec = tween(240)) +
                            scaleIn(initialScale = 0.82f, animationSpec = tween(420)),
                    ) {
                        AnimatedCheckmarkBadge(
                            color = Color(0xFF2E9E5B),
                            modifier = Modifier.size(76.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    NexioText(
                        text = "绑定成功",
                        style = NexioTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
            } else {
            bindContent(
                PaddingValues(
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            )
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
    fun postMessage(message: String) {
        Log.i("PortalBindScreen", "bridge message received length=${message.length}")
        onMessage(message)
    }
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
