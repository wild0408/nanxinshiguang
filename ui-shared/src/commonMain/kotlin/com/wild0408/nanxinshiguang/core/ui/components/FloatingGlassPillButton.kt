package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.shadow.Shadow

/**
 * 悬浮玻璃胶囊按钮：使用标准 [CircleShape] 与 `drawBackdrop`（不启用 `ContinuousCapsule` / `melt`），
 * 规避上游 `TextButton` 在 Android HWUI 上出现的底部弧线残缺问题，同时保持柔和玻璃质感与统一阴影。
 */
@Composable
fun FloatingGlassPillButton(
    text: String,
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    minHeight: Dp = 48.dp,
) {
    val colorScheme = NexioTheme.colorScheme
    val isLightTheme = !NexioTheme.isDark
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled()
    val glassBlur = NexioMaterial.glassBlurDp()
    val fillAlpha = if (glassEffectsOn) {
        if (isLightTheme) 0.80f else 0.72f
    } else {
        1f
    }
    val containerColor = colorScheme.primary.copy(alpha = fillAlpha)
    val shadow = remember(colorScheme.primary) {
        Shadow(
            radius = 12.dp,
            color = colorScheme.primary.copy(alpha = 0.28f),
            offset = DpOffset(0.dp, 4.dp),
        )
    }
    val shapeBlock: () -> Shape = remember { { CircleShape } }
    val effectsBlock: GlassEffectScope.() -> Unit = remember(glassEffectsOn, glassBlur) {
        {
            if (glassEffectsOn) {
                blur(glassBlur.dp.toPx())
            }
        }
    }
    val surfaceBlock: DrawScope.() -> Unit = remember(containerColor) {
        { drawRect(containerColor) }
    }

    Box(
        modifier = modifier
            .drawBackdrop(
                backdrop = backdrop,
                shape = shapeBlock,
                effects = effectsBlock,
                shadow = { shadow },
                onDrawSurface = surfaceBlock,
            )
            .pressSpringClickable(
                enabled = enabled,
                pressedScale = 0.96f,
                hapticOnClick = true,
                onClick = onClick,
            )
            .defaultMinSize(minHeight = minHeight)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            style = NexioTheme.textStyles.button,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = if (enabled) 1f else 0.4f),
            textAlign = TextAlign.Center,
        )
    }
}
