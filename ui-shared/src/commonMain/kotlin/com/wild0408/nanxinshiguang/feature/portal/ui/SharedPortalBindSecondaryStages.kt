package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.AnimatedCheckmarkBadge
import com.wild0408.nanxinshiguang.core.ui.components.NexioPasswordTextField
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitch
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import kotlinx.coroutines.delay

@Composable
internal fun SharedPortalMfaStage(
    maskedMobile: String,
    code: String,
    onCodeChange: (String) -> Unit,
    trustDevice: Boolean,
    onTrustDeviceChange: (Boolean) -> Unit,
    sending: Boolean,
    verifying: Boolean,
    countdown: Int,
    errorMsg: String?,
    statusMsg: String?,
    onResend: () -> Unit,
    onSubmit: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (maskedMobile.isNotBlank()) {
                NexioText(
                    text = "已发送至 $maskedMobile",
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
                    value = code,
                    onValueChange = onCodeChange,
                    label = "短信验证码",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    maxLength = 6,
                    enabled = !verifying,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = when {
                        sending -> "发送中…"
                        countdown > 0 -> "${countdown}s"
                        else -> "重发"
                    },
                    onClick = onResend,
                    enabled = !sending && countdown == 0 && !verifying,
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
                    checked = trustDevice,
                    onCheckedChange = onTrustDeviceChange,
                )
            }

            if (!errorMsg.isNullOrBlank()) {
                NexioText(
                    text = errorMsg,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.error,
                )
            } else if (!statusMsg.isNullOrBlank()) {
                NexioText(
                    text = statusMsg,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            NexioTextButton(
                text = if (verifying) "正在校验…" else "验证并继续",
                onClick = onSubmit,
                enabled = !verifying && !sending && code.isNotBlank(),
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun SharedPortalRecheckStage(
    initialPassword: String,
    captchaBytes: ByteArray?,
    captchaText: String,
    onCaptchaTextChange: (String) -> Unit,
    submitting: Boolean,
    errorMsg: String?,
    statusMsg: String?,
    onRefreshCaptcha: () -> Unit,
    onSubmit: (effectivePassword: String) -> Unit,
) {
    val recheckBitmap = remember(captchaBytes) {
        captchaBytes?.let { decodeImageBitmap(it) }
    }
    var recheckPassword by remember(initialPassword) { mutableStateOf(initialPassword) }
    val needManualPassword = initialPassword.isBlank()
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
                    enabled = !submitting,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    value = captchaText,
                    onValueChange = onCaptchaTextChange,
                    label = "图形动态码",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    enabled = !submitting,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .width(116.dp)
                        .height(48.dp)
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(NexioTheme.colorScheme.surfaceContainerHigh)
                        .clickable(enabled = !submitting, onClick = onRefreshCaptcha),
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
                    text = errorMsg,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.error,
                )
            } else if (!statusMsg.isNullOrBlank()) {
                NexioText(
                    text = statusMsg,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            NexioTextButton(
                text = if (submitting) "正在完成注册…" else "验证并完成绑定",
                onClick = { onSubmit(recheckPassword.ifBlank { initialPassword }) },
                enabled = !submitting && recheckBitmap != null && captchaText.isNotBlank() &&
                    (!needManualPassword || recheckPassword.isNotBlank()),
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun SharedPortalBindSuccessStage(
    accentColor: Color,
    onDismiss: () -> Unit,
) {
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
            color = accentColor,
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
