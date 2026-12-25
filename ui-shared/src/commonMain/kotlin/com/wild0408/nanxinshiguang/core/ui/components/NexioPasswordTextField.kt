package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle

/**
 * 视觉 1:1 对齐 NexioUI [com.haooz.nexioui.textfield.TextField] 的密码输入框。
 * 基于 Compose [BasicTextField]，提供掩码显示、密码键盘类型（关闭联想）与明文显隐切换。
 */
@Composable
fun NexioPasswordTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    cornerRadius: Dp = 16.dp,
    imeAction: ImeAction = ImeAction.Done,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }
    val shape = ContinuousRoundedRectangle(cornerRadius)
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) NexioTheme.colorScheme.primary else Color.Transparent,
        label = "passwordFieldBorder",
    )

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        textStyle = NexioTheme.textStyles.body1.copy(
            color = NexioTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(NexioTheme.colorScheme.primary),
        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            autoCorrectEnabled = false,
            imeAction = imeAction,
        ),
        keyboardActions = keyboardActions,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(NexioTheme.colorScheme.secondaryContainer)
                    .border(width = 1.6.dp, color = borderColor, shape = shape)
                    .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        NexioText(
                            text = label,
                            style = NexioTheme.textStyles.body1,
                            color = NexioTheme.colorScheme.onSurfaceVariantActions,
                        )
                    }
                    innerTextField()
                }
                NexioText(
                    text = if (passwordVisible) "隐藏" else "显示",
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(8.dp))
                        .clickable(enabled = enabled) { passwordVisible = !passwordVisible }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        },
    )
}
