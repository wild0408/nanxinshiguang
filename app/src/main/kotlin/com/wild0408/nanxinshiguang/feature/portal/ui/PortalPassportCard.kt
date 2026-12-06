package com.wild0408.nanxinshiguang.feature.portal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.network.CampusNetworkState
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile

private val PassportBoundGreen = Color(0xFF2E9E5B)

@Composable
fun PortalPassportCard(
    portalState: PortalBindingState,
    profile: PortalUserProfile?,
    networkState: CampusNetworkState,
    networkProbing: Boolean,
    vpnState: CampusVpnGateway.State,
    onOpenPortalAccount: () -> Unit,
    onRefreshNetworkProbe: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val bound = portalState as? PortalBindingState.Bound
    val displayName = when {
        bound != null -> profile?.name?.ifBlank { bound.bundle.studentId } ?: bound.bundle.studentId.orEmpty()
        portalState == PortalBindingState.Loading -> stringResource(R.string.status_loading)
        else -> stringResource(R.string.title_portal_account)
    }
    val displaySub = when {
        bound != null -> listOfNotNull(
            bound.bundle.studentId?.takeIf { it.isNotBlank() }?.let { stringResource(R.string.service_portal_student_id_format, it) },
            profile?.departmentName?.takeIf { it.isNotBlank() },
        ).joinToString(" · ").ifBlank { stringResource(R.string.service_portal_bound_fallback) }
        portalState == PortalBindingState.Loading -> stringResource(R.string.service_portal_loading_subtitle)
        else -> stringResource(R.string.service_portal_unbound_subtitle)
    }
    val avatarText = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.975f, onClick = onOpenPortalAccount),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = avatarText,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = primary,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    NexioText(
                        text = displayName,
                        style = NexioTheme.textStyles.title4,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (bound != null) PassportBoundGreen
                                else NexioTheme.colorScheme.outline.copy(alpha = 0.5f),
                            ),
                    )
                    if (bound != null && (networkProbing || networkState != CampusNetworkState.Unknown || vpnState !is CampusVpnGateway.State.Disconnected)) {
                        val isOnCampus = networkState == CampusNetworkState.OnCampus
                        val pillText = when {
                            vpnState is CampusVpnGateway.State.Connecting -> stringResource(R.string.service_net_vpn_connecting)
                            vpnState is CampusVpnGateway.State.Ready && !isOnCampus -> stringResource(R.string.service_net_vpn_ready)
                            networkProbing && networkState == CampusNetworkState.Unknown -> stringResource(R.string.service_net_probing)
                            isOnCampus -> stringResource(R.string.service_net_on_campus)
                            else -> stringResource(R.string.service_net_off_campus)
                        }
                        val pillColor = when {
                            vpnState is CampusVpnGateway.State.Connecting -> primary
                            vpnState is CampusVpnGateway.State.Ready && !isOnCampus -> PassportBoundGreen
                            networkProbing && networkState == CampusNetworkState.Unknown ->
                                NexioTheme.colorScheme.onSurfaceVariantSummary
                            isOnCampus -> PassportBoundGreen
                            else -> primary
                        }
                        PassportStatusPill(
                            text = pillText,
                            color = pillColor,
                            modifier = Modifier.clickable(onClick = onRefreshNetworkProbe),
                        )
                    }
                }
                NexioText(
                    text = displaySub,
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NexioIcon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun PassportStatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        NexioText(
            text = text,
            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = 1,
        )
    }
}
