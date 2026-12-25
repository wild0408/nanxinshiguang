package com.wild0408.nanxinshiguang.feature.pocketuni.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.wild0408.nanxinshiguang.core.ui.components.NexioPasswordTextField
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitch
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniConstants
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniUserProfile
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

@Composable
internal fun PocketUniLoginContent(
    uiState: PocketUniUiState,
    invalidHint: String?,
    paddingValues: PaddingValues,
    scrollBehavior: SharedScrollBehavior,
    actions: PocketUniActions,
) {
    val primary = NexioTheme.colorScheme.primary
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .scrollEdge(scrollState, scrollBehavior, overscroll = false)
            .overScrollVertical()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .verticalScroll(scrollState)
            .imePadding()
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = paddingValues.calculateBottomPadding() + 28.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NexioText(
                        text = PocketUniConstants.NUIST_SCHOOL_NAME,
                        style = NexioTheme.textStyles.title4,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .clip(ContinuousCapsule)
                            .background(primary.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        NexioText(
                            text = "独立登录",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = primary,
                        )
                    }
                }
                NexioText(
                    text = "PU 口袋校园不经过学校统一身份认证，也无需校园网 VPN。凭据与令牌仅加密保存在本机。",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (!invalidHint.isNullOrBlank()) {
                    NexioText(
                        text = invalidHint,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.error,
                    )
                }
            }
        }

        if (uiState.smsChallenge == null) {
            PocketUniSegmentedCardSwitcher(
                items = PocketUniLoginMode.entries,
                selected = uiState.loginMode,
                labelOf = { it.label },
                onSelect = actions.onSelectLoginMode,
            )
        }

        when {
            uiState.smsChallenge != null -> {
                val challenge = uiState.smsChallenge
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NexioText(
                            text = "短信安全验证",
                            style = NexioTheme.textStyles.title4,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = "PU 账号开启了手机号二次验证，验证码将发送至 ${challenge.maskedPhone}。",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextField(
                                value = uiState.smsCodeInput,
                                onValueChange = actions.onUpdateSmsCode,
                                label = "短信验证码",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                enabled = !uiState.loginLoading,
                                modifier = Modifier.weight(1f),
                            )
                            NexioTextButton(
                                text = when {
                                    uiState.smsSending -> "发送中"
                                    uiState.smsCooldownSec > 0 -> "${uiState.smsCooldownSec}s"
                                    else -> "重新发送"
                                },
                                onClick = actions.onSendSmsCode,
                                enabled = !uiState.smsSending && uiState.smsCooldownSec == 0,
                                primary = false,
                            )
                        }
                        if (!uiState.loginError.isNullOrBlank()) {
                            NexioText(
                                text = uiState.loginError,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.error,
                            )
                        }
                        NexioTextButton(
                            text = if (uiState.loginLoading) "验证中…" else "验证并登录",
                            onClick = actions.onSubmitSmsVerification,
                            enabled = !uiState.loginLoading && uiState.smsCodeInput.isNotBlank(),
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        NexioTextButton(
                            text = "返回账号密码登录",
                            onClick = actions.onCancelSmsChallenge,
                            enabled = !uiState.loginLoading,
                            primary = false,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            uiState.loginMode == PocketUniLoginMode.PASSWORD -> {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextField(
                            value = uiState.usernameInput,
                            onValueChange = actions.onUpdateUsername,
                            label = "PU 账号（学号）",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            enabled = !uiState.loginLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        NexioPasswordTextField(
                            value = uiState.passwordInput,
                            onValueChange = actions.onUpdatePassword,
                            label = "PU 密码",
                            enabled = !uiState.loginLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                NexioText(
                                    text = "本地加密记住密码",
                                    style = NexioTheme.textStyles.body2,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = "令牌过期时自动无感续期",
                                    fontSize = 11.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            NexioSwitch(
                                checked = uiState.rememberPassword,
                                onCheckedChange = actions.onUpdateRememberPassword,
                                enabled = !uiState.loginLoading,
                            )
                        }
                        if (!uiState.loginError.isNullOrBlank()) {
                            NexioText(
                                text = uiState.loginError,
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.error,
                            )
                        }
                        NexioTextButton(
                            text = if (uiState.loginLoading) "登录中…" else "登录 PU 第二课堂",
                            onClick = actions.onSubmitPasswordLogin,
                            enabled = !uiState.loginLoading &&
                                uiState.usernameInput.isNotBlank() &&
                                uiState.passwordInput.isNotBlank(),
                            primary = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            else -> {
                val qrBitmap = remember(uiState.qrImageBytes) {
                    uiState.qrImageBytes?.let(::decodeImageBitmap)
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(204.dp)
                                .clip(ContinuousRoundedRectangle(16.dp))
                                .background(Color.White)
                                .clickable { actions.onStartQrLogin() }
                                .padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                qrBitmap != null && !uiState.qrExpired -> {
                                    Image(
                                        bitmap = qrBitmap,
                                        contentDescription = "PU 扫码登录二维码",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                uiState.qrLoading -> {
                                    NexioText(
                                        text = "加载中…",
                                        style = NexioTheme.textStyles.footnote1,
                                        color = Color(0xFF666666),
                                    )
                                }

                                else -> {
                                    NexioText(
                                        text = "点击刷新二维码",
                                        style = NexioTheme.textStyles.body2,
                                        fontWeight = FontWeight.Medium,
                                        color = primary,
                                    )
                                }
                            }
                        }
                        NexioText(
                            text = if (!uiState.qrExpired && uiState.qrCountdownSec > 0) {
                                "${uiState.qrStatusText}（${uiState.qrCountdownSec}s）"
                            } else {
                                uiState.qrStatusText
                            },
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                        )
                        NexioTextButton(
                            text = "刷新二维码",
                            onClick = actions.onStartQrLogin,
                            enabled = !uiState.qrLoading,
                            primary = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PocketUniAccountSheet(
    show: Boolean,
    auth: PocketUniAuthState.LoggedIn?,
    profile: PocketUniUserProfile?,
    onDismiss: () -> Unit,
    onLogout: () -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = show,
        title = "PU 账号管理",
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .desktopWheelScrollAndBounce()
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PocketUniDetailRow("姓名", profile?.displayName.orEmpty().ifBlank { "-" })
                    PocketUniDetailRow("学号", profile?.username.orEmpty().ifBlank { auth?.username.orEmpty().ifBlank { "-" } })
                    PocketUniDetailRow("学校", profile?.schoolName.orEmpty().ifBlank { PocketUniConstants.NUIST_SCHOOL_NAME })
                    PocketUniDetailRow("自动续期", if (auth?.hasPassword == true) "已开启（本地加密存储）" else "未开启（扫码登录或未记住密码）")
                }
            }
            NexioTextButton(
                text = "退出 PU 登录",
                onClick = onLogout,
                primary = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
