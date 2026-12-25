package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.compose.runtime.Composable
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.softglass.backdrop.GlassBackdrop
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.qr_code_scanner_24px
import com.wild0408.nanxinshiguang.uishared.resources.service_qr_scan_a11y
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
fun PortalScanButton(
    backdropAlpha: Float,
    shadowAlpha: Float,
    backdrop: GlassBackdrop,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        backdrop = backdrop,
        icon = vectorResource(Res.drawable.qr_code_scanner_24px),
        contentDescription = stringResource(Res.string.service_qr_scan_a11y),
        backdropAlpha = backdropAlpha,
        shadowAlpha = shadowAlpha,
    )
}
