package com.wild0408.nanxinshiguang.feature.portal.ui

import android.annotation.SuppressLint
import com.wild0408.nanxinshiguang.core.ui.components.PlatformBackHandler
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.feature.portal.data.NativeQrCodeStatus
import com.wild0408.nanxinshiguang.feature.portal.data.PortalLoginMethod
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.koin.compose.viewmodel.koinViewModel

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
    viewModel: PortalBindViewModel = koinViewModel(),
) {
    val controller = rememberPortalBindController(
        viewModel = viewModel,
        onBack = onBack,
    )

    // 打开时初始化并清空旧状态；Sheet 收起时立即清理内存密码与后台 WebView
    LaunchedEffect(presentation, show) {
        if (presentation == PortalBindPresentation.Page || show) {
            controller.resetSessionState()
            controller.prepareNativeForm()
        } else {
            controller.resetSessionState()
        }
    }

    LaunchedEffect(controller.mfaCountdown) {
        if (controller.mfaCountdown > 0) {
            delay(1_000)
            controller.mfaCountdown -= 1
        }
    }

    val keepWebViewAlive = controller.keepWebViewAlive
    DisposableEffect(keepWebViewAlive) {
        onDispose {
            if (!keepWebViewAlive) {
                controller.destroyWebView()
            }
        }
    }

    LaunchedEffect(controller.smsCountdown) {
        if (controller.smsCountdown > 0) {
            delay(1_000L)
            controller.smsCountdown = (controller.smsCountdown - 1).coerceAtLeast(0)
        }
    }

    LaunchedEffect(show, presentation, controller.stage, controller.loginMethod, controller.isPreparing) {
        val visible = presentation == PortalBindPresentation.Page || show
        if (visible &&
            controller.stage == PortalBindStage.Login &&
            controller.loginMethod == PortalLoginMethod.QR_CODE &&
            !controller.isPreparing &&
            (controller.qrUuid == null || controller.qrStatus == NativeQrCodeStatus.EXPIRED)
        ) {
            controller.loadQrCode(controller.qrUuid)
        }
    }

    LaunchedEffect(show, presentation, controller.stage, controller.loginMethod, controller.qrUuid) {
        val visible = presentation == PortalBindPresentation.Page || show
        val activeUuid = controller.qrUuid ?: return@LaunchedEffect
        if (!visible ||
            controller.stage != PortalBindStage.Login ||
            controller.loginMethod != PortalLoginMethod.QR_CODE
        ) {
            return@LaunchedEffect
        }
        while (isActive) {
            delay(1_200L)
            val keepPolling = controller.pollQrCodeOnce(activeUuid)
            if (!keepPolling) break
        }
    }

    PlatformBackHandler(enabled = presentation == PortalBindPresentation.Page || show) {
        controller.handleBackAction()
    }

    val bindContent: @Composable (PaddingValues, Boolean) -> Unit = { paddingValues, sheetExpanded ->
        val isSheet = presentation == PortalBindPresentation.Sheet
        val stage = controller.stage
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
                val webViewModifier = if (stage == PortalBindStage.WebFallback) {
                    Modifier
                        .fillMaxWidth()
                        .then(if (!isSheet || sheetExpanded) Modifier.fillMaxHeight() else Modifier.height(580.dp))
                        .padding(top = webTopPadding, bottom = webBottomPadding)
                        .imePadding()
                } else {
                    Modifier.matchParentSize()
                }
                PortalPasskeyWebView(
                    stage = stage,
                    webStartUrl = controller.webStartUrl,
                    modifier = webViewModifier,
                    savePasskeyBundle = viewModel::saveWebPasskeyBundle,
                    onWebViewChanged = { controller.webView = it },
                    onProgressChanged = { controller.progress = it },
                    onStatusChanged = { controller.status = it },
                    onCompleted = controller::enterSuccess,
                    onRecheckCaptchaCaptured = controller::onRecheckCaptchaCaptured,
                    onRecheckError = controller::onRecheckError,
                    onBridgeStatusUpdate = controller::onBridgeStatusUpdate,
                    onScriptLoadError = controller::onScriptLoadError,
                    onMainFrameError = controller::onMainFrameError,
                    onAutoRevealWebFallback = { controller.stage = PortalBindStage.WebFallback },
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
                    PortalBindStage.Login -> PortalNativeLoginStage(
                        isSheet = isSheet,
                        sheetExpanded = sheetExpanded,
                        paddingValues = paddingValues,
                        loginMethod = controller.loginMethod,
                        username = controller.username,
                        password = controller.password,
                        captcha = controller.captcha,
                        needCaptcha = controller.needCaptcha,
                        captchaBytes = controller.captchaBytes,
                        smsAccount = controller.smsAccount,
                        smsCode = controller.smsCode,
                        smsCountdown = controller.smsCountdown,
                        smsSending = controller.smsSending,
                        qrImageBytes = controller.qrImageBytes,
                        qrStatus = controller.qrStatus,
                        qrLoading = controller.qrLoading,
                        qrSubmitting = controller.qrSubmitting,
                        isPreparing = controller.isPreparing,
                        isSubmitting = controller.isSubmitting,
                        nativeStatus = controller.nativeStatus,
                        nativeError = controller.nativeError,
                        onSelectLoginMethod = controller::selectLoginMethod,
                        onUsernameChange = { controller.username = it },
                        onPasswordChange = { controller.password = it },
                        onCaptchaChange = { controller.captcha = it },
                        onSmsAccountChange = { controller.smsAccount = it },
                        onSmsCodeChange = { controller.smsCode = it },
                        onSendSmsCode = controller::sendDynamicLoginCode,
                        onSubmitSmsLogin = controller::submitSmsLoginForm,
                        onRefreshQrCode = { controller.loadQrCode(controller.qrUuid) },
                        onRefreshCaptcha = controller::refreshCaptchaImage,
                        onSubmitLogin = controller::submitLoginForm,
                        onOpenWebFallback = {
                            controller.openWebViewFallback(
                                targetUrl = PORTAL_URL,
                                clearCookies = true,
                                returnTo = PortalBindStage.Login,
                            )
                        },
                    )

                    PortalBindStage.MultiFactor -> PortalMultiFactorStage(
                        isSheet = isSheet,
                        sheetExpanded = sheetExpanded,
                        paddingValues = paddingValues,
                        isActiveStage = stage == PortalBindStage.MultiFactor,
                        mfaMaskedMobile = controller.mfaMaskedMobile,
                        mfaCode = controller.mfaCode,
                        mfaCountdown = controller.mfaCountdown,
                        mfaSending = controller.mfaSending,
                        mfaVerifying = controller.mfaVerifying,
                        mfaTrustDevice = controller.mfaTrustDevice,
                        mfaError = controller.mfaError,
                        mfaStatus = controller.mfaStatus,
                        onCodeChange = { controller.mfaCode = it },
                        onResendCode = controller::resendMultiFactorCode,
                        onTrustDeviceChange = { controller.mfaTrustDevice = it },
                        onSubmitMfa = controller::submitMfaForm,
                        onOpenWebFallback = {
                            controller.openWebViewFallback(
                                targetUrl = PORTAL_URL,
                                clearCookies = false,
                                returnTo = PortalBindStage.Login,
                            )
                        },
                    )

                    PortalBindStage.Recheck -> PortalRecheckStage(
                        isSheet = isSheet,
                        sheetExpanded = sheetExpanded,
                        paddingValues = paddingValues,
                        isActiveStage = stage == PortalBindStage.Recheck,
                        recheckCaptcha = controller.recheckCaptcha,
                        recheckCaptchaBytes = controller.recheckCaptchaBytes,
                        isSubmittingRecheck = controller.isSubmittingRecheck,
                        recheckError = controller.recheckError,
                        recheckStatus = controller.recheckStatus,
                        onRecheckCaptchaChange = { controller.recheckCaptcha = it },
                        onRefreshRecheckCaptcha = controller::refreshRecheckCaptchaImage,
                        onSubmitRecheck = controller::submitRecheckForm,
                        onOpenWebFallback = {
                            viewModel.syncSessionToWebView()
                            controller.openWebViewFallback(
                                targetUrl = PERSON_CENTER_SECURITY_URL,
                                clearCookies = false,
                                returnTo = PortalBindStage.Recheck,
                            )
                        },
                    )

                    PortalBindStage.WebFallback -> PortalWebFallbackOverlay(
                        progress = controller.progress,
                        webError = controller.webError,
                        topPadding = paddingValues.calculateTopPadding(),
                    )

                    PortalBindStage.Success -> PortalBindSuccessStage(
                        isSheet = isSheet,
                        sheetExpanded = sheetExpanded,
                        paddingValues = paddingValues,
                        onCompleted = onCompleted,
                    )
                }
            }
        }
    }

    val stage = controller.stage
    if (presentation == PortalBindPresentation.Page) {
        DocumentPageScaffold(
            title = stage.sheetTitle,
            onBack = controller::handleBackAction,
            collapsedOnly = true,
            endAction = if (stage == PortalBindStage.Login ||
                stage == PortalBindStage.Recheck ||
                stage == PortalBindStage.WebFallback
            ) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    IconButton(
                        onClick = controller::handleRefreshAction,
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
            onDismissRequest = controller::dismissFlow,
            startAction = {
                val backdrop = LocalSheetContentBackdrop.current
                val material = LocalSheetTopBarMaterial.current
                if (backdrop != null) {
                    val isSubStage = stage == PortalBindStage.MultiFactor ||
                        stage == PortalBindStage.Recheck ||
                        stage == PortalBindStage.WebFallback
                    IconButton(
                        onClick = controller::handleBackAction,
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
                            onClick = controller::handleRefreshAction,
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
            controller.clearSecrets()
            controller.destroyWebView()
        }
    }
}
