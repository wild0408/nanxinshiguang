package com.wild0408.nanxinshiguang.core.ui.components

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import com.haooz.nexioui.theme.NexioTheme

/**
 * Pure Compose Foundation icon primitive replacing `androidx.compose.material3.Icon`.
 */
@Composable
fun NexioIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = NexioTheme.colorScheme.onSurface,
) {
    Image(
        imageVector = imageVector,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        colorFilter = tint.takeUnless { it == Color.Unspecified }?.let { ColorFilter.tint(it) },
    )
}

@Composable
fun NexioIcon(
    painter: Painter,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = NexioTheme.colorScheme.onSurface,
) {
    Image(
        painter = painter,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        colorFilter = tint.takeUnless { it == Color.Unspecified }?.let { ColorFilter.tint(it) },
    )
}
