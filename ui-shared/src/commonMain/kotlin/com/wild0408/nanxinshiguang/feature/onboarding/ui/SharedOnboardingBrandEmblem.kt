package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.app_icon
import org.jetbrains.compose.resources.painterResource

/**
 * 跨平台共享应用图标：外层沿用 G2 连续曲率容器与细描边，内层展示真实应用图标。
 */
@Composable
internal fun SharedOnboardingBrandEmblem(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    innerCornerRadius: Dp = cornerRadius * 0.68f,
    borderColor: Color = NexioTheme.colorScheme.outline.copy(alpha = 0.25f),
) {
    val outerShape = remember(cornerRadius) { ContinuousRoundedRectangle(cornerRadius) }

    Box(
        modifier = modifier
            .clip(outerShape)
            .background(NexioTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = outerShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(Res.drawable.app_icon),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}
