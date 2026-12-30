package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.AnimatedCheckmarkBadge
import com.wild0408.nanxinshiguang.core.ui.components.NexioPasswordTextField
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitch
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformTopSystemBarInset
import com.wild0408.nanxinshiguang.app.friendlyErrorMessage
import com.wild0408.nanxinshiguang.feature.portal.data.KtorPortalNativeBinder
import com.wild0408.nanxinshiguang.feature.portal.data.NativeDynamicCodeSendResult
import com.wild0408.nanxinshiguang.feature.portal.data.NativeLoginOutcome
import com.wild0408.nanxinshiguang.feature.portal.data.NativeMultiFactorSubmitResult
import com.wild0408.nanxinshiguang.feature.portal.data.NativeQrCodeStatus
import com.wild0408.nanxinshiguang.feature.portal.data.NativeRecheckSubmitResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginMethod
import com.wild0408.nanxinshiguang.feature.portal.data.PortalPasskeyBundle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.haooz.softglass.shape.ContinuousRoundedRectangle

private val SharedBindGreen = Color(0xFF2E9E5B)

private enum class SharedBindStage {
    LOGIN,
    MFA,
    RECHECK,
    SUCCESS,
}

/**
 * 跨平台统一门户原生登录与 Passkey 绑定底部弹窗（Desktop / iOS / HarmonyOS 共用，全程零 WebView）。
 */
@Composable
fun SharedPortalBindSheet(
    show: Boolean,
    createBinder: () -> KtorPortalNativeBinder,
    onBound: (PortalPasskeyBundle) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var binder by remember { mutableStateOf<KtorPortalNativeBinder?>(null) }

    var stage by remember { mutableStateOf(SharedBindStage.LOGIN) }
    var loginMethod by remember { mutableStateOf(PortalLoginMethod.PASSWORD) }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var captcha by remember { mutableStateOf("") }
    var needCaptcha by remember { mutableStateOf(false) }
    var captchaBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isPreparing by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // 短信验证码登录状态
    var smsAccount by remember { mutableStateOf("") }
    var smsCode by remember { mutableStateOf("") }
    var smsCountdown by remember { mutableIntStateOf(0) }
    var smsSending by remember { mutableStateOf(false) }

    // 扫码登录状态
    var qrUuid by remember { mutableStateOf<String?>(null) }
    var qrImageBytes by remember { mutableStateOf<ByteArray?>(null) }
    var qrStatus by remember { mutableStateOf(NativeQrCodeStatus.WAITING) }
    var qrLoading by remember { mutableStateOf(false) }
    var qrSubmitting by remember { mutableStateOf(false) }

    // MFA 阶段状态
    var mfaMaskedMobile by remember { mutableStateOf("") }
    var mfaCode by remember { mutableStateOf("") }
    var mfaCountdown by remember { mutableIntStateOf(0) }
    var mfaSending by remember { mutableStateOf(false) }
    var mfaVerifying by remember { mutableStateOf(false) }
    var mfaTrustDevice by remember { mutableStateOf(true) }

    // 二次图形动态码阶段状态
    var recheckCaptcha by remember { mutableStateOf("") }
    var recheckCaptchaBytes by remember { mutableStateOf<ByteArray?>(null) }
    var recheckSubmitting by remember { mutableStateOf(false) }

    fun handleOutcome(outcome: NativeLoginOutcome) {
        when (outcome) {
            is NativeLoginOutcome.BoundNative -> {
                stage = SharedBindStage.SUCCESS
                onBound(outcome.bundle)
            }
            is NativeLoginOutcome.NeedsMultiFactor -> {
                stage = SharedBindStage.MFA
                errorMsg = null
                statusMsg = outcome.message
                mfaCode = ""
                scope.launch {
                    mfaSending = true
                    runCatching { binder?.sendMultiFactorCode() }
                        .onSuccess { sent ->
                            if (sent != null) {
                                mfaMaskedMobile = sent.maskedMobile
                                mfaCountdown = sent.cooldownSeconds.coerceAtLeast(30)
                                statusMsg = sent.message
                            }
                        }
                        .onFailure { err -> errorMsg = friendlyErrorMessage(err, "短信发送失败") }
                    mfaSending = false
                }
            }
            is NativeLoginOutcome.NeedsNativeRecheck -> {
                stage = SharedBindStage.RECHECK
                recheckCaptcha = ""
                recheckCaptchaBytes = outcome.captchaImageBytes
                errorMsg = null
                statusMsg = outcome.message
            }
            is NativeLoginOutcome.RetryNativeLogin -> {
                stage = SharedBindStage.LOGIN
                needCaptcha = outcome.needCaptcha
                captchaBytes = outcome.captchaImageBytes
                captcha = ""
                errorMsg = null
                statusMsg = outcome.message
            }
            is NativeLoginOutcome.Failed -> {
                errorMsg = outcome.message
                if (outcome.captchaImageBytes != null) {
                    needCaptcha = true
                    captchaBytes = outcome.captchaImageBytes
                    captcha = ""
                }
            }
            is NativeLoginOutcome.NeedsWebRecheck -> {
                errorMsg = outcome.message
                statusMsg = null
            }
            is NativeLoginOutcome.FallbackToWebView -> {
                errorMsg = outcome.message
                statusMsg = null
                scope.launch {
                    val prepared = binder?.prepare(username) ?: return@launch
                    prepared.onSuccess { init ->
                        needCaptcha = init.needCaptcha
                        captchaBytes = init.captchaImageBytes
                        captcha = ""
                    }
                }
            }
        }
    }

    LaunchedEffect(show) {
        if (show) {
            stage = SharedBindStage.LOGIN
            loginMethod = PortalLoginMethod.PASSWORD
            captcha = ""
            needCaptcha = false
            captchaBytes = null
            errorMsg = null
            statusMsg = "正在连接统一身份认证…"
            isPreparing = true
            isSubmitting = false
            smsCode = ""
            smsCountdown = 0
            smsSending = false
            qrUuid = null
            qrImageBytes = null
            qrStatus = NativeQrCodeStatus.WAITING
            qrLoading = false
            qrSubmitting = false
            mfaCode = ""
            mfaCountdown = 0
            recheckCaptcha = ""
            recheckCaptchaBytes = null

            binder?.close()
            val fresh = createBinder()
            binder = fresh
            fresh.prepare(username)
                .onSuccess { init ->
                    needCaptcha = init.needCaptcha
                    captchaBytes = init.captchaImageBytes
                    statusMsg = null
                }
                .onFailure { err ->
                    errorMsg = friendlyErrorMessage(err, "无法连接统一身份认证，请检查网络")
                    statusMsg = null
                }
            isPreparing = false
        } else {
            binder?.close()
            binder = null
            password = ""
        }
    }

    fun loadQrCode(previousUuid: String? = null) {
        val activeBinder = binder ?: return
        scope.launch {
            qrLoading = true
            qrSubmitting = false
            errorMsg = null
            statusMsg = null
            activeBinder.fetchQrCode(previousUuid)
                .onSuccess { session ->
                    qrUuid = session.uuid
                    qrImageBytes = session.imageBytes
                    qrStatus = NativeQrCodeStatus.WAITING
                }
                .onFailure { err ->
                    errorMsg = friendlyErrorMessage(err, "获取登录二维码失败，请重试")
                }
            qrLoading = false
        }
    }

    LaunchedEffect(show, stage, loginMethod, isPreparing) {
        if (show && stage == SharedBindStage.LOGIN && loginMethod == PortalLoginMethod.QR_CODE && !isPreparing) {
            if (qrUuid == null || qrStatus == NativeQrCodeStatus.EXPIRED) {
                loadQrCode(qrUuid)
            }
        }
    }

    LaunchedEffect(show, stage, loginMethod, qrUuid) {
        val activeUuid = qrUuid ?: return@LaunchedEffect
        if (!show || stage != SharedBindStage.LOGIN || loginMethod != PortalLoginMethod.QR_CODE) {
            return@LaunchedEffect
        }
        while (isActive) {
            delay(1_200L)
            val currentBinder = binder ?: break
            val statusResult = currentBinder.checkQrCodeStatus(activeUuid)
            val nextStatus = statusResult.getOrNull() ?: continue
            qrStatus = nextStatus
            when (nextStatus) {
                NativeQrCodeStatus.CONFIRMED -> {
                    qrSubmitting = true
                    statusMsg = "扫码已确认，正在签发通行密钥…"
                    errorMsg = null
                    val outcome = currentBinder.loginWithQrCodeAndRegisterPasskey(activeUuid)
                    qrSubmitting = false
                    handleOutcome(outcome)
                    break
                }
                NativeQrCodeStatus.EXPIRED -> {
                    statusMsg = "二维码已过期，请点击刷新"
                    break
                }
                NativeQrCodeStatus.SCANNED -> {
                    statusMsg = "已扫码，请在手机端点击确认登录"
                }
                NativeQrCodeStatus.WAITING -> Unit
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            binder?.close()
            binder = null
        }
    }

    LaunchedEffect(mfaCountdown) {
        if (mfaCountdown > 0) {
            delay(1_000L)
            mfaCountdown -= 1
        }
    }

    LaunchedEffect(smsCountdown) {
        if (smsCountdown > 0) {
            delay(1_000L)
            smsCountdown -= 1
        }
    }

    val title = when (stage) {
        SharedBindStage.LOGIN -> "绑定南信大统一门户"
        SharedBindStage.MFA -> "新设备短信安全验证"
        SharedBindStage.RECHECK -> "个人中心二次图形验证"
        SharedBindStage.SUCCESS -> "通行密钥已就绪"
    }

    BlurBottomSheet(
        show = show,
        title = title,
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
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
        val scrollState = rememberScrollState()
        LaunchedEffect(stage, show) {
            if (show) scrollState.scrollTo(0)
        }
        // BlurBottomSheet 自身已处理 IME 与横向安全区，内容区只需补齐顶栏与底部系统栏，
        // 避免把输入法高度重复叠加到输入框下方。
        val statusBarTop = rememberPlatformTopSystemBarInset()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .scrollEdge(scrollState, overscroll = false)
                .desktopWheelScrollAndBounce()
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 68.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (stage) {
                SharedBindStage.LOGIN -> {
                    val captchaBitmap = remember(captchaBytes) {
                        captchaBytes?.let { decodeImageBitmap(it) }
                    }
                    val methodOptions = remember {
                        listOf(
                            NexioSegmentedOption("账号密码"),
                            NexioSegmentedOption("短信登录"),
                            NexioSegmentedOption("扫码登录"),
                        )
                    }
                    NexioSegmentedControl(
                        options = methodOptions,
                        selectedIndex = loginMethod.ordinal,
                        onSelect = { idx ->
                            val next = PortalLoginMethod.entries.getOrElse(idx) { PortalLoginMethod.PASSWORD }
                            if (next != loginMethod) {
                                loginMethod = next
                                errorMsg = null
                                statusMsg = null
                                if (next == PortalLoginMethod.SMS_CODE && smsAccount.isBlank() && username.isNotBlank()) {
                                    smsAccount = username
                                }
                            }
                        },
                        style = NexioSegmentedStyle.COMPACT,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    AnimatedContent(
                        targetState = loginMethod,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "sharedPortalLoginMethod",
                    ) { activeMethod ->
                        when (activeMethod) {
                            PortalLoginMethod.PASSWORD -> {
                                val canSubmit = !isPreparing && !isSubmitting &&
                                    username.isNotBlank() && password.isNotBlank() &&
                                    (!needCaptcha || captcha.isNotBlank())

                                fun submitLogin() {
                                    if (!canSubmit) return
                                    scope.launch {
                                        isSubmitting = true
                                        errorMsg = null
                                        statusMsg = "正在验证…"
                                        val outcome = binder?.loginAndRegisterPasskey(username, password, captcha)
                                            ?: NativeLoginOutcome.Failed("会话未就绪，请关闭重试", null)
                                        isSubmitting = false
                                        handleOutcome(outcome)
                                    }
                                }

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
                                            enabled = !isSubmitting,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                        NexioPasswordTextField(
                                            value = password,
                                            onValueChange = { password = it },
                                            label = "统一身份认证密码",
                                            enabled = !isSubmitting,
                                            imeAction = if (needCaptcha || captchaBitmap != null) ImeAction.Next else ImeAction.Done,
                                            keyboardActions = KeyboardActions(onDone = { submitLogin() }),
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
                                                        .clip(ContinuousRoundedRectangle(12.dp))
                                                        .background(NexioTheme.colorScheme.surfaceContainerHigh)
                                                        .clickable(enabled = !isPreparing && !isSubmitting) {
                                                            scope.launch { captchaBytes = binder?.refreshCaptcha() }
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

                                        if (!errorMsg.isNullOrBlank()) {
                                            NexioText(
                                                text = errorMsg!!,
                                                style = NexioTheme.textStyles.footnote1,
                                                color = NexioTheme.colorScheme.error,
                                            )
                                        } else if (!statusMsg.isNullOrBlank()) {
                                            NexioText(
                                                text = statusMsg!!,
                                                style = NexioTheme.textStyles.footnote1,
                                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }

                                        NexioTextButton(
                                            text = if (isSubmitting) "正在绑定…" else "登录并绑定通行密钥",
                                            onClick = ::submitLogin,
                                            enabled = canSubmit,
                                            primary = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }

                            PortalLoginMethod.SMS_CODE -> {
                                val canSubmitSms = !isPreparing && !isSubmitting &&
                                    smsAccount.isNotBlank() && smsCode.isNotBlank()

                                fun submitSmsLogin() {
                                    if (!canSubmitSms) return
                                    scope.launch {
                                        isSubmitting = true
                                        errorMsg = null
                                        statusMsg = "正在验证短信动态码…"
                                        val outcome = binder?.loginWithDynamicCodeAndRegisterPasskey(
                                            mobileOrUsername = smsAccount,
                                            dynamicCode = smsCode,
                                            captcha = captcha,
                                        ) ?: NativeLoginOutcome.Failed("会话未就绪，请关闭重试", null)
                                        isSubmitting = false
                                        handleOutcome(outcome)
                                    }
                                }

                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        TextField(
                                            value = smsAccount,
                                            onValueChange = { smsAccount = it },
                                            label = "手机号 / 学号",
                                            useLabelAsPlaceholder = true,
                                            singleLine = true,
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
                                                    enabled = !isSubmitting && !smsSending,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .width(116.dp)
                                                        .height(48.dp)
                                                        .clip(ContinuousRoundedRectangle(12.dp))
                                                        .background(NexioTheme.colorScheme.surfaceContainerHigh)
                                                        .clickable(enabled = !isPreparing && !isSubmitting && !smsSending) {
                                                            scope.launch { captchaBytes = binder?.refreshCaptcha() }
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

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            TextField(
                                                value = smsCode,
                                                onValueChange = { smsCode = it },
                                                label = "短信验证码",
                                                useLabelAsPlaceholder = true,
                                                singleLine = true,
                                                maxLength = 6,
                                                enabled = !isSubmitting,
                                                modifier = Modifier.weight(1f),
                                            )
                                            NexioTextButton(
                                                text = when {
                                                    smsSending -> "发送中…"
                                                    smsCountdown > 0 -> "${smsCountdown}s"
                                                    else -> "获取验证码"
                                                },
                                                onClick = {
                                                    scope.launch {
                                                        smsSending = true
                                                        errorMsg = null
                                                        statusMsg = null
                                                        val res = binder?.sendDynamicLoginCode(smsAccount, captcha)
                                                        smsSending = false
                                                        when (res) {
                                                            is NativeDynamicCodeSendResult.Sent -> {
                                                                smsCountdown = res.cooldownSeconds
                                                                statusMsg = res.message
                                                            }
                                                            is NativeDynamicCodeSendResult.Failed -> {
                                                                errorMsg = res.message
                                                                if (res.needCaptcha || res.freshCaptchaBytes != null) {
                                                                    needCaptcha = true
                                                                    if (res.freshCaptchaBytes != null) {
                                                                        captchaBytes = res.freshCaptchaBytes
                                                                        captcha = ""
                                                                    }
                                                                }
                                                            }
                                                            null -> errorMsg = "会话未就绪，请关闭重试"
                                                        }
                                                    }
                                                },
                                                enabled = !isPreparing && !isSubmitting && !smsSending &&
                                                    smsCountdown == 0 && smsAccount.isNotBlank(),
                                                primary = false,
                                            )
                                        }

                                        if (!errorMsg.isNullOrBlank()) {
                                            NexioText(
                                                text = errorMsg!!,
                                                style = NexioTheme.textStyles.footnote1,
                                                color = NexioTheme.colorScheme.error,
                                            )
                                        } else if (!statusMsg.isNullOrBlank()) {
                                            NexioText(
                                                text = statusMsg!!,
                                                style = NexioTheme.textStyles.footnote1,
                                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            )
                                        }

                                        NexioTextButton(
                                            text = if (isSubmitting) "正在绑定…" else "登录并绑定通行密钥",
                                            onClick = ::submitSmsLogin,
                                            enabled = canSubmitSms,
                                            primary = true,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }

                            PortalLoginMethod.QR_CODE -> {
                                val qrBitmap = remember(qrImageBytes) {
                                    qrImageBytes?.let { decodeImageBitmap(it) }
                                }
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(204.dp)
                                                .clip(ContinuousRoundedRectangle(18.dp))
                                                .background(Color.White)
                                                .clickable(enabled = !qrLoading && !qrSubmitting) {
                                                    loadQrCode(qrUuid)
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (qrBitmap != null) {
                                                Image(
                                                    bitmap = qrBitmap,
                                                    contentDescription = "统一门户登录二维码",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(12.dp),
                                                )
                                            }
                                            if (qrLoading || qrSubmitting) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.White.copy(alpha = 0.82f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    CircularProgressIndicator(size = 28.dp)
                                                }
                                            } else if (qrStatus == NativeQrCodeStatus.EXPIRED || qrBitmap == null) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Black.copy(alpha = 0.56f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    NexioText(
                                                        text = if (qrStatus == NativeQrCodeStatus.EXPIRED) "二维码已失效\n点击刷新" else "点击加载二维码",
                                                        style = NexioTheme.textStyles.footnote1,
                                                        fontWeight = FontWeight.Medium,
                                                        color = Color.White,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                }
                                            } else if (qrStatus == NativeQrCodeStatus.SCANNED) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.White.copy(alpha = 0.88f)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    NexioText(
                                                        text = "已扫码\n请在手机端确认",
                                                        style = NexioTheme.textStyles.body2,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = SharedBindGreen,
                                                        textAlign = TextAlign.Center,
                                                    )
                                                }
                                            }
                                        }

                                        NexioText(
                                            text = when {
                                                qrSubmitting -> "扫码已确认，正在自动绑定通行密钥…"
                                                qrStatus == NativeQrCodeStatus.SCANNED -> "已扫描二维码，请在手机端点击确认登录"
                                                qrStatus == NativeQrCodeStatus.EXPIRED -> "二维码已过期，请点击下方刷新"
                                                else -> "使用已登录的「南信时光」或企业微信扫码即可登录"
                                            },
                                            style = NexioTheme.textStyles.footnote1,
                                            color = if (qrStatus == NativeQrCodeStatus.SCANNED) {
                                                SharedBindGreen
                                            } else {
                                                NexioTheme.colorScheme.onSurfaceVariantSummary
                                            },
                                            textAlign = TextAlign.Center,
                                        )

                                        if (!errorMsg.isNullOrBlank()) {
                                            NexioText(
                                                text = errorMsg!!,
                                                style = NexioTheme.textStyles.footnote1,
                                                color = NexioTheme.colorScheme.error,
                                                textAlign = TextAlign.Center,
                                            )
                                        }

                                        NexioTextButton(
                                            text = if (qrLoading) "正在刷新…" else "刷新二维码",
                                            onClick = { loadQrCode(qrUuid) },
                                            enabled = !qrLoading && !qrSubmitting && !isPreparing,
                                            primary = false,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SharedBindStage.MFA -> {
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
                                    enabled = !mfaVerifying,
                                    modifier = Modifier.weight(1f),
                                )
                                NexioTextButton(
                                    text = when {
                                        mfaSending -> "发送中…"
                                        mfaCountdown > 0 -> "${mfaCountdown}s"
                                        else -> "重发"
                                    },
                                    onClick = {
                                        scope.launch {
                                            mfaSending = true
                                            errorMsg = null
                                            runCatching { binder?.sendMultiFactorCode() }
                                                .onSuccess { sent ->
                                                    if (sent != null) {
                                                        mfaMaskedMobile = sent.maskedMobile
                                                        mfaCountdown = sent.cooldownSeconds.coerceAtLeast(30)
                                                        statusMsg = sent.message
                                                    }
                                                }
                .onFailure { err -> errorMsg = friendlyErrorMessage(err, "重发失败") }
                                            mfaSending = false
                                        }
                                    },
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
                                NexioSwitch(
                                    checked = mfaTrustDevice,
                                    onCheckedChange = { mfaTrustDevice = it },
                                )
                            }

                            if (!errorMsg.isNullOrBlank()) {
                                NexioText(
                                    text = errorMsg!!,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.error,
                                )
                            } else if (!statusMsg.isNullOrBlank()) {
                                NexioText(
                                    text = statusMsg!!,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }

                            NexioTextButton(
                                text = if (mfaVerifying) "正在校验…" else "验证并继续",
                                onClick = {
                                    scope.launch {
                                        mfaVerifying = true
                                        errorMsg = null
                                        val res = binder?.submitMultiFactorCode(
                                            code = mfaCode,
                                            trustDevice = mfaTrustDevice,
                                            retryUsername = username,
                                            retryPassword = password,
                                        )
                                        mfaVerifying = false
                                        when (res) {
                                            is NativeMultiFactorSubmitResult.Completed -> handleOutcome(res.outcome)
                                            is NativeMultiFactorSubmitResult.Rejected -> errorMsg = res.message
                                            is NativeMultiFactorSubmitResult.NetworkError -> errorMsg = res.message
                                            null -> errorMsg = "会话已失效，请重新打开"
                                        }
                                    }
                                },
                                enabled = !mfaVerifying && !mfaSending && mfaCode.isNotBlank(),
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                SharedBindStage.RECHECK -> {
                    val recheckBitmap = remember(recheckCaptchaBytes) {
                        recheckCaptchaBytes?.let { decodeImageBitmap(it) }
                    }
                    var recheckPassword by remember(stage) { mutableStateOf(password) }
                    val needManualPassword = password.isBlank()
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (needManualPassword) {
                                NexioPasswordTextField(
                                    value = recheckPassword,
                                    onValueChange = { recheckPassword = it },
                                    label = "请补填统一身份认证密码以完成二次校验",
                                    enabled = !recheckSubmitting,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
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
                                    enabled = !recheckSubmitting,
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(116.dp)
                                        .height(48.dp)
                                        .clip(ContinuousRoundedRectangle(12.dp))
                                        .background(NexioTheme.colorScheme.surfaceContainerHigh)
                                        .clickable(enabled = !recheckSubmitting) {
                                            scope.launch { recheckCaptchaBytes = binder?.refreshRecheckCaptcha() }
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
                                            text = "点击刷新",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }

                            if (!errorMsg.isNullOrBlank()) {
                                NexioText(
                                    text = errorMsg!!,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.error,
                                )
                            } else if (!statusMsg.isNullOrBlank()) {
                                NexioText(
                                    text = statusMsg!!,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }

                            NexioTextButton(
                                text = if (recheckSubmitting) "正在完成注册…" else "验证并完成绑定",
                                onClick = {
                                    scope.launch {
                                        recheckSubmitting = true
                                        errorMsg = null
                                        val effectivePassword = recheckPassword.ifBlank { password }
                                        val res = binder?.submitNativeRecheck(effectivePassword, recheckCaptcha)
                                        recheckSubmitting = false
                                        when (res) {
                                            is NativeRecheckSubmitResult.Bound -> {
                                                stage = SharedBindStage.SUCCESS
                                                onBound(res.bundle)
                                            }
                                            is NativeRecheckSubmitResult.Rejected -> {
                                                errorMsg = res.message
                                                if (res.freshCaptchaBytes != null) {
                                                    recheckCaptchaBytes = res.freshCaptchaBytes
                                                    recheckCaptcha = ""
                                                }
                                            }
                                            is NativeRecheckSubmitResult.NetworkError -> errorMsg = res.message
                                            null -> errorMsg = "会话已失效，请重新打开"
                                        }
                                    }
                                },
                                enabled = !recheckSubmitting && recheckBitmap != null && recheckCaptcha.isNotBlank() &&
                                    (!needManualPassword || recheckPassword.isNotBlank()),
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                SharedBindStage.SUCCESS -> {
                    LaunchedEffect(Unit) {
                        delay(950L)
                        onDismiss()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AnimatedCheckmarkBadge(
                            color = SharedBindGreen,
                            modifier = Modifier.size(72.dp),
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        NexioText(
                            text = "绑定成功",
                            style = NexioTheme.textStyles.title4,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
