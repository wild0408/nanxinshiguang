package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.overlaydialog.OverlayDialog
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.action_cancel
import com.wild0408.nanxinshiguang.uishared.resources.action_confirm
import org.jetbrains.compose.resources.stringResource

/**
 * 标准 NexioUI 填充文字按钮（包装官方 `com.haooz.nexioui.button.Button`）。
 */
@Composable
fun NexioTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
) {
    val colors = if (primary) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors()
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
    ) {
        NexioText(
            text = text,
            fontWeight = FontWeight.Medium,
            color = if (enabled) colors.contentColor else colors.disabledContentColor,
        )
    }
}

/**
 * 通用确认弹窗（直接使用 NexioUI 官方 OverlayDialog，不外叠自定义背景）。
 */
@Composable
fun NexioConfirmDialog(
    show: Boolean,
    title: String,
    summary: String? = null,
    confirmText: String = stringResource(Res.string.action_confirm),
    cancelText: String = stringResource(Res.string.action_cancel),
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NexioTextButton(
                text = cancelText,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            NexioTextButton(
                text = confirmText,
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                primary = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * 通用单行文本输入弹窗（直接使用 NexioUI 官方 OverlayDialog + TextField）。
 */
@Composable
fun NexioInputDialog(
    show: Boolean,
    title: String,
    initialValue: String = "",
    label: String = "",
    confirmText: String = stringResource(Res.string.action_confirm),
    cancelText: String = stringResource(Res.string.action_cancel),
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(show, initialValue) { mutableStateOf(initialValue) }
    LaunchedEffect(show, initialValue) {
        if (show) text = initialValue
    }

    OverlayDialog(
        show = show,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TextField(
                value = text,
                onValueChange = { text = it },
                label = label,
                useLabelAsPlaceholder = true,
                singleLine = true,
                requestFocus = show,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NexioTextButton(
                    text = cancelText,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = confirmText,
                    onClick = {
                        onConfirm(text.trim())
                        onDismiss()
                    },
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
