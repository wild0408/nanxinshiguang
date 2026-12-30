package com.wild0408.nanxinshiguang.feature.portal.ui

import android.webkit.CookieManager
import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.wild0408.nanxinshiguang.feature.portal.data.NativeDynamicCodeSendResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginMethod
import com.wild0408.nanxinshiguang.feature.portal.data.PortalPasskeyBundle
import com.wild0408.nanxinshiguang.feature.portal.data.NativeLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.NativeMultiFactorCodeSent
import com.wild0408.nanxinshiguang.feature.portal.data.NativeMultiFactorSubmitResult
import com.wild0408.nanxinshiguang.feature.portal.data.NativeQrCodeStatus
import com.wild0408.nanxinshiguang.feature.portal.data.NativeRecheckSubmitResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal enum class PortalBindStage(val order: Int, val sheetTitle: String) {
    Login(0, "绑定统一门户"),
    MultiFactor(1, "短信验证"),
    Recheck(2, "安全验证"),
    WebFallback(3, "网页登录"),
    Success(4, "绑定成功"),
}

@Composable
internal fun rememberPortalBindController(
    viewModel: PortalBindViewModel,
    onBack: () -> Unit,
): PortalBindController {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val controller = remember(viewModel, scope, haptic) {
        PortalBindController(
            viewModel = viewModel,
            scope = scope,
            haptic = haptic,
            onBack = onBack,
        )
    }
    controller.onBack = onBack
    return controller
}

@Stable
internal class PortalBindController(
    val viewModel: PortalBindViewModel,
    private val scope: CoroutineScope,
    private val haptic: HapticFeedback,
    var onBack: () -> Unit,
) {
    var stage by mutableStateOf(PortalBindStage.Login)
    var webFallbackReturnStage by mutableStateOf(PortalBindStage.Login)

    // 原生登录表单状态
    var loginMethod by mutableStateOf(PortalLoginMethod.PASSWORD)
    var username by mutableStateOf("")
    var password by mutableStateOf("")
    var pendingRecheckPassword by mutableStateOf("")
    var captcha by mutableStateOf("")
    var needCaptcha by mutableStateOf(true)
    var captchaBytes by mutableStateOf<ByteArray?>(null)
    var isPreparing by mutableStateOf(true)
    var isSubmitting by mutableStateOf(false)
    var nativeStatus by mutableStateOf<String?>(null)
    var nativeError by mutableStateOf<String?>(null)

    // 短信验证码登录状态
    var smsAccount by mutableStateOf("")
    var smsCode by mutableStateOf("")
    var smsCountdown by mutableIntStateOf(0)
    var smsSending by mutableStateOf(false)

    // 扫码登录状态
    var qrUuid by mutableStateOf<String?>(null)
    var qrImageBytes by mutableStateOf<ByteArray?>(null)
    var qrStatus by mutableStateOf(NativeQrCodeStatus.WAITING)
    var qrLoading by mutableStateOf(false)
    var qrSubmitting by mutableStateOf(false)

    // 短信多因素状态
    var mfaCode by mutableStateOf("")
    var mfaMaskedMobile by mutableStateOf("")
    var mfaCountdown by mutableIntStateOf(0)
    var mfaSending by mutableStateOf(false)
    var mfaVerifying by mutableStateOf(false)
    var mfaError by mutableStateOf<String?>(null)
    var mfaStatus by mutableStateOf<String?>(null)
    var mfaTrustDevice by mutableStateOf(true)

    // 二次图形动态码状态（自动复用内存中的登录密码；isNativeRecheck=true 时全程零 WebView）
    var isNativeRecheck by mutableStateOf(false)
    var recheckCaptcha by mutableStateOf("")
    var recheckCaptchaBytes by mutableStateOf<ByteArray?>(null)
    var isSubmittingRecheck by mutableStateOf(false)
    var recheckStatus by mutableStateOf<String?>(null)
    var recheckError by mutableStateOf<String?>(null)

    // WebView 底层桥接与网页兜底状态
    var webStartUrl by mutableStateOf(PORTAL_URL)
    var progress by mutableFloatStateOf(0f)
    var status by mutableStateOf(PortalStatus.WaitingPage)
    var webError by mutableStateOf<String?>(null)
    var webView by mutableStateOf<WebView?>(null)

    val keepWebViewAlive: Boolean
        get() = (stage == PortalBindStage.Recheck && !isNativeRecheck) || stage == PortalBindStage.WebFallback

    fun destroyWebView() {
        webView?.destroyPasskeyWebView()
        webView = null
    }

    fun clearSecrets() {
        password = ""
        pendingRecheckPassword = ""
    }

    fun resetSessionState() {
        clearSecrets()
        destroyWebView()
        viewModel.resetNativeBinder()
        stage = PortalBindStage.Login
        loginMethod = PortalLoginMethod.PASSWORD
        webFallbackReturnStage = PortalBindStage.Login
        captcha = ""
        captchaBytes = null
        needCaptcha = true
        isPreparing = true
        isSubmitting = false
        nativeStatus = null
        nativeError = null
        smsCode = ""
        smsCountdown = 0
        smsSending = false
        qrUuid = null
        qrImageBytes = null
        qrStatus = NativeQrCodeStatus.WAITING
        qrLoading = false
        qrSubmitting = false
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
            val result = viewModel.prepareNativeForm(username)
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
            val bytes = viewModel.refreshCaptcha()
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
            val result = viewModel.sendMultiFactorCode()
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
                val bytes = viewModel.refreshRecheckCaptcha()
                recheckStatus = null
                if (bytes != null && bytes.isNotEmpty()) {
                    recheckCaptchaBytes = bytes
                    recheckCaptcha = ""
                } else {
                    recheckError = "图形动态码刷新失败，请重试"
                }
            }
        } else {
            webView?.refreshRecheckCaptchaJs()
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
        viewModel.completeNativeBind(bundle) {
            enterSuccess()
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
                val retryCaptcha = outcome.captchaImageBytes
                if (retryCaptcha != null && retryCaptcha.isNotEmpty()) {
                    captchaBytes = retryCaptcha
                    needCaptcha = true
                }
            }
        }
    }

    fun selectLoginMethod(next: PortalLoginMethod) {
        if (next == loginMethod) return
        loginMethod = next
        nativeError = null
        nativeStatus = null
        if (next == PortalLoginMethod.SMS_CODE && smsAccount.isBlank() && username.isNotBlank()) {
            smsAccount = username
        }
        if (next == PortalLoginMethod.QR_CODE && !isPreparing && (qrUuid == null || qrStatus == NativeQrCodeStatus.EXPIRED)) {
            loadQrCode(qrUuid)
        }
    }

    fun sendDynamicLoginCode() {
        scope.launch {
            smsSending = true
            nativeError = null
            nativeStatus = null
            val res = viewModel.sendDynamicLoginCode(
                mobileOrUsername = smsAccount,
                captcha = captcha,
            )
            smsSending = false
            when (res) {
                is NativeDynamicCodeSendResult.Sent -> {
                    smsCountdown = res.cooldownSeconds
                    nativeStatus = res.message
                }
                is NativeDynamicCodeSendResult.Failed -> {
                    nativeError = res.message
                    if (res.needCaptcha || res.freshCaptchaBytes != null) {
                        needCaptcha = true
                        if (res.freshCaptchaBytes != null) {
                            captchaBytes = res.freshCaptchaBytes
                            captcha = ""
                        }
                    }
                }
            }
        }
    }

    fun submitSmsLoginForm() {
        scope.launch {
            isSubmitting = true
            nativeError = null
            nativeStatus = "正在验证短信动态码…"
            val outcome = viewModel.loginWithDynamicCodeAndRegisterPasskey(
                mobileOrUsername = smsAccount,
                dynamicCode = smsCode,
                captcha = captcha,
            )
            isSubmitting = false
            finishWithOutcome(outcome)
        }
    }

    fun loadQrCode(previousUuid: String? = null) {
        scope.launch {
            qrLoading = true
            qrSubmitting = false
            nativeError = null
            nativeStatus = null
            viewModel.fetchQrCode(previousUuid)
                .onSuccess { session ->
                    qrUuid = session.uuid
                    qrImageBytes = session.imageBytes
                    qrStatus = NativeQrCodeStatus.WAITING
                }
                .onFailure { err ->
                    nativeError = err.message ?: "获取登录二维码失败，请重试"
                }
            qrLoading = false
        }
    }

    suspend fun pollQrCodeOnce(activeUuid: String): Boolean {
        val nextStatus = viewModel.checkQrCodeStatus(activeUuid).getOrNull() ?: return true
        qrStatus = nextStatus
        return when (nextStatus) {
            NativeQrCodeStatus.CONFIRMED -> {
                qrSubmitting = true
                nativeStatus = "扫码已确认，正在签发通行密钥…"
                nativeError = null
                val outcome = viewModel.loginWithQrCodeAndRegisterPasskey(activeUuid)
                qrSubmitting = false
                finishWithOutcome(outcome)
                false
            }
            NativeQrCodeStatus.EXPIRED -> {
                nativeStatus = "二维码已过期，请点击刷新"
                false
            }
            NativeQrCodeStatus.SCANNED -> {
                nativeStatus = "已扫码，请在手机端点击确认登录"
                true
            }
            NativeQrCodeStatus.WAITING -> true
        }
    }

    fun submitLoginForm() {
        scope.launch {
            isSubmitting = true
            nativeError = null
            nativeStatus = null
            val outcome = viewModel.loginAndRegisterPasskey(
                username = username,
                password = password,
                captcha = captcha,
            )
            isSubmitting = false
            finishWithOutcome(outcome)
        }
    }

    fun submitMfaForm() {
        scope.launch {
            mfaVerifying = true
            mfaError = null
            mfaStatus = null
            val result = viewModel.submitMultiFactorCode(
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
    }

    fun submitRecheckForm() {
        isSubmittingRecheck = true
        recheckError = null
        recheckStatus = null
        if (isNativeRecheck) {
            scope.launch {
                val res = viewModel.submitNativeRecheck(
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
            webView?.submitRecheckJs(pendingRecheckPassword, recheckCaptcha)
        }
    }

    fun onRecheckCaptchaCaptured(bytes: ByteArray) {
        recheckCaptchaBytes = bytes
        recheckStatus = null
        isSubmittingRecheck = false
    }

    fun onRecheckError(msg: String, freshBytes: ByteArray?) {
        isSubmittingRecheck = false
        recheckStatus = null
        recheckError = msg
        recheckCaptcha = ""
        if (freshBytes != null) {
            recheckCaptchaBytes = freshBytes
        }
    }

    fun onBridgeStatusUpdate(nextStatus: PortalStatus, nextError: String?) {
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

    fun onScriptLoadError(msg: String) {
        webError = msg
        if (stage == PortalBindStage.Recheck) {
            recheckError = msg
        }
    }

    fun onMainFrameError(msg: String) {
        webError = msg
        if (stage == PortalBindStage.Recheck) {
            recheckError = msg
            recheckStatus = null
        }
    }
}
