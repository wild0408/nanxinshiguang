package com.wild0408.nanxinshiguang.feature.portal.ui

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.NexioPasswordTextField
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.feature.portal.data.NativeQrCodeStatus
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginMethod
import kotlinx.coroutines.delay
import com.haooz.softglass.shape.ContinuousRoundedRectangle

private val BindSuccessGreen = Color(0xFF2E9E5B)

@Composable
internal fun PortalNativeLoginStage(
    isSheet: Boolean,
    sheetExpanded: Boolean,
    paddingValues: PaddingValues,
    loginMethod: PortalLoginMethod,
    username: String,
    password: String,
    captcha: String,
    needCaptcha: Boolean,
    captchaBytes: ByteArray?,
    smsAccount: String,
    smsCode: String,
    smsCountdown: Int,
    smsSending: Boolean,
    qrImageBytes: ByteArray?,
    qrStatus: NativeQrCodeStatus,
    qrLoading: Boolean,
    qrSubmitting: Boolean,
    isPreparing: Boolean,
    isSubmitting: Boolean,
    nativeStatus: String?,
    nativeError: String?,
    onSelectLoginMethod: (PortalLoginMethod) -> Unit,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onCaptchaChange: (String) -> Unit,
    onSmsAccountChange: (String) -> Unit,
    onSmsCodeChange: (String) -> Unit,
    onSendSmsCode: () -> Unit,
    onSubmitSmsLogin: () -> Unit,
    onRefreshQrCode: () -> Unit,
    onRefreshCaptcha: () -> Unit,
    onSubmitLogin: () -> Unit,
    onOpenWebFallback: () -> Unit,
) {
    val captchaBitmap = remember(captchaBytes) {
        captchaBytes?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val qrBitmap = remember(qrImageBytes) {
        qrImageBytes?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val methodOptions = remember {
        listOf(
            NexioSegmentedOption("账号密码"),
            NexioSegmentedOption("短信登录"),
            NexioSegmentedOption("扫码登录"),
        )
    }

    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!isSheet || sheetExpanded) Modifier.fillMaxHeight() else Modifier)
            .scrollEdge(scrollState, overscroll = false)
            .overScrollVertical(edge = LocalScrollEdgeState.current)
            .verticalScroll(scrollState)
            .imePadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding(),
                bottom = paddingValues.calculateBottomPadding(),
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NexioSegmentedControl(
            options = methodOptions,
            selectedIndex = loginMethod.ordinal,
            onSelect = { idx ->
                val next = PortalLoginMethod.entries.getOrElse(idx) { PortalLoginMethod.PASSWORD }
                onSelectLoginMethod(next)
            },
            style = NexioSegmentedStyle.COMPACT,
            modifier = Modifier.fillMaxWidth(),
        )

        AnimatedContent(
            targetState = loginMethod,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "androidPortalLoginMethod",
        ) { activeMethod ->
            when (activeMethod) {
                PortalLoginMethod.PASSWORD -> {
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

                            TextField(
                                value = username,
                                onValueChange = onUsernameChange,
                                label = "学号 / 工号",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                enabled = !isSubmitting,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            NexioPasswordTextField(
                                value = password,
                                onValueChange = onPasswordChange,
                                label = "统一身份认证密码",
                                enabled = !isSubmitting,
                                imeAction = if (needCaptcha || captchaBitmap != null) ImeAction.Next else ImeAction.Done,
                                keyboardActions = KeyboardActions(
                                    onDone = { if (canSubmitLogin) onSubmitLogin() },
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
                                        onValueChange = onCaptchaChange,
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
                                                onRefreshCaptcha()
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
                                    text = nativeError,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.error,
                                )
                            } else if (!nativeStatus.isNullOrBlank()) {
                                NexioText(
                                    text = nativeStatus,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }

                            NexioTextButton(
                                text = if (isSubmitting) "登录中…" else "登录并绑定",
                                onClick = { if (canSubmitLogin) onSubmitLogin() },
                                enabled = canSubmitLogin,
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            NexioTextButton(
                                text = "网页登录兜底",
                                onClick = onOpenWebFallback,
                                enabled = !isSubmitting,
                                primary = false,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                PortalLoginMethod.SMS_CODE -> {
                    val canSubmitSms = !isPreparing && !isSubmitting &&
                        smsAccount.isNotBlank() && smsCode.isNotBlank()
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TextField(
                                value = smsAccount,
                                onValueChange = onSmsAccountChange,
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
                                        onValueChange = onCaptchaChange,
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
                                                onRefreshCaptcha()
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
                                    onValueChange = onSmsCodeChange,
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
                                    onClick = onSendSmsCode,
                                    enabled = !isPreparing && !isSubmitting && !smsSending &&
                                        smsCountdown == 0 && smsAccount.isNotBlank(),
                                    primary = false,
                                )
                            }

                            if (!nativeError.isNullOrBlank()) {
                                NexioText(
                                    text = nativeError,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.error,
                                )
                            } else if (!nativeStatus.isNullOrBlank()) {
                                NexioText(
                                    text = nativeStatus,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }

                            NexioTextButton(
                                text = if (isSubmitting) "登录中…" else "登录并绑定",
                                onClick = { if (canSubmitSms) onSubmitSmsLogin() },
                                enabled = canSubmitSms,
                                primary = true,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            NexioTextButton(
                                text = "网页登录兜底",
                                onClick = onOpenWebFallback,
                                enabled = !isSubmitting,
                                primary = false,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                PortalLoginMethod.QR_CODE -> {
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
                                        onRefreshQrCode()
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
                                            color = BindSuccessGreen,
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
                                    BindSuccessGreen
                                } else {
                                    NexioTheme.colorScheme.onSurfaceVariantSummary
                                },
                                textAlign = TextAlign.Center,
                            )

                            if (!nativeError.isNullOrBlank()) {
                                NexioText(
                                    text = nativeError,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = NexioTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            NexioTextButton(
                                text = if (qrLoading) "正在刷新…" else "刷新二维码",
                                onClick = onRefreshQrCode,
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
}

@Composable
internal fun PortalMultiFactorStage(
    isSheet: Boolean,
    sheetExpanded: Boolean,
    paddingValues: PaddingValues,
    isActiveStage: Boolean,
    mfaMaskedMobile: String,
    mfaCode: String,
    mfaCountdown: Int,
    mfaSending: Boolean,
    mfaVerifying: Boolean,
    mfaTrustDevice: Boolean,
    mfaError: String?,
    mfaStatus: String?,
    onCodeChange: (String) -> Unit,
    onResendCode: () -> Unit,
    onTrustDeviceChange: (Boolean) -> Unit,
    onSubmitMfa: () -> Unit,
    onOpenWebFallback: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current

    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!isSheet || sheetExpanded) Modifier.fillMaxHeight() else Modifier)
            .scrollEdge(scrollState, overscroll = false)
            .overScrollVertical(edge = LocalScrollEdgeState.current)
            .verticalScroll(scrollState)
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
                        onValueChange = onCodeChange,
                        label = "短信验证码",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        maxLength = 6,
                        requestFocus = isActiveStage && !mfaVerifying,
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
                        onClick = onResendCode,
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
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onTrustDeviceChange(it)
                        },
                    )
                }

                if (!mfaError.isNullOrBlank()) {
                    NexioText(
                        text = mfaError,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.error,
                    )
                } else if (!mfaStatus.isNullOrBlank()) {
                    NexioText(
                        text = mfaStatus,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                NexioTextButton(
                    text = if (mfaVerifying) "验证中…" else "验证并继续",
                    onClick = onSubmitMfa,
                    enabled = !mfaVerifying && !mfaSending && mfaCode.isNotBlank(),
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                NexioTextButton(
                    text = "网页验证",
                    onClick = onOpenWebFallback,
                    enabled = !mfaVerifying,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun PortalRecheckStage(
    isSheet: Boolean,
    sheetExpanded: Boolean,
    paddingValues: PaddingValues,
    isActiveStage: Boolean,
    recheckCaptcha: String,
    recheckCaptchaBytes: ByteArray?,
    isSubmittingRecheck: Boolean,
    recheckError: String?,
    recheckStatus: String?,
    onRecheckCaptchaChange: (String) -> Unit,
    onRefreshRecheckCaptcha: () -> Unit,
    onSubmitRecheck: () -> Unit,
    onOpenWebFallback: () -> Unit,
) {
    val recheckBitmap = remember(recheckCaptchaBytes) {
        recheckCaptchaBytes?.let { bytes ->
            runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!isSheet || sheetExpanded) Modifier.fillMaxHeight() else Modifier)
            .scrollEdge(scrollState, overscroll = false)
            .overScrollVertical(edge = LocalScrollEdgeState.current)
            .verticalScroll(scrollState)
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
                        onValueChange = onRecheckCaptchaChange,
                        label = "图形动态码",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        requestFocus = isActiveStage && !isSubmittingRecheck,
                        enabled = !isSubmittingRecheck,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .width(116.dp)
                            .height(48.dp)
                            .clip(ContinuousRoundedRectangle(12.dp))
                            .background(NexioTheme.colorScheme.surfaceContainerHigh)
                            .clickable(enabled = !isSubmittingRecheck) {
                                onRefreshRecheckCaptcha()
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
                        text = recheckError,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.error,
                    )
                } else if (!recheckStatus.isNullOrBlank()) {
                    NexioText(
                        text = recheckStatus,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                NexioTextButton(
                    text = if (isSubmittingRecheck) "验证中…" else "验证并完成",
                    onClick = onSubmitRecheck,
                    enabled = !isSubmittingRecheck && recheckBitmap != null && recheckCaptcha.isNotBlank(),
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                NexioTextButton(
                    text = "网页完成",
                    onClick = onOpenWebFallback,
                    enabled = !isSubmittingRecheck,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun PortalBindSuccessStage(
    isSheet: Boolean,
    sheetExpanded: Boolean,
    paddingValues: PaddingValues,
    onCompleted: () -> Unit,
) {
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
