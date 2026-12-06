package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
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
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.portal.data.PortalUserProfile
import com.wild0408.nanxinshiguang.core.network.CampusNetworkState
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.electricity.data.ElectricityConfig
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import java.util.Locale

private val HubBoundGreen = Color(0xFF2E9E5B)
private val HubAlertRed = Color(0xFFD93F3C)
private val HubWarmAmber = Color(0xFFE0821D)

internal data class CompactServiceItem(
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val accent: Color,
    val destination: Destination,
    val badgeText: String? = null,
    val badgeColor: Color = accent,
)

internal data class ServiceAlert(
    val title: String,
    val summary: String,
    val actionLabel: String,
    @DrawableRes val iconRes: Int,
    val color: Color,
    val destination: Destination,
)

@Composable
internal fun PortalPassportCard(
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
            bound.bundle.studentId?.takeIf { it.isNotBlank() }?.let { "学号 $it" },
            profile?.departmentName?.takeIf { it.isNotBlank() },
        ).joinToString(" · ").ifBlank { "统一身份认证已绑定" }
        portalState == PortalBindingState.Loading -> "正在读取认证状态..."
        else -> "未绑定，点击登录南信大统一门户"
    }
    val avatarText = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.975f, onClick = onOpenPortalAccount),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (bound != null) HubBoundGreen
                                else NexioTheme.colorScheme.outline.copy(alpha = 0.5f),
                            ),
                    )
                    if (bound != null && (networkProbing || networkState != CampusNetworkState.Unknown || vpnState !is CampusVpnGateway.State.Disconnected)) {
                        val isOnCampus = networkState == CampusNetworkState.OnCampus
                        val pillText = when {
                            vpnState is CampusVpnGateway.State.Connecting -> "连接校园通道..."
                            vpnState is CampusVpnGateway.State.Ready && !isOnCampus -> "校园通道已连接"
                            networkProbing && networkState == CampusNetworkState.Unknown -> "检测网络..."
                            isOnCampus -> "校内直连"
                            else -> "校外通道"
                        }
                        val pillColor = when {
                            vpnState is CampusVpnGateway.State.Connecting -> primary
                            vpnState is CampusVpnGateway.State.Ready && !isOnCampus -> HubBoundGreen
                            networkProbing && networkState == CampusNetworkState.Unknown ->
                                NexioTheme.colorScheme.onSurfaceVariantSummary
                            isOnCampus -> HubBoundGreen
                            else -> primary
                        }
                        StatusPill(
                            text = pillText,
                            color = pillColor,
                            modifier = Modifier.clickable(onClick = onRefreshNetworkProbe),
                        )
                    }
                }
                NexioText(
                    text = displaySub,
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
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
internal fun CampusAssetsRow(
    portalState: PortalBindingState,
    cardSummary: CampusCardSummaryCache?,
    electricityConfig: ElectricityConfig?,
    onOpenCampusCard: () -> Unit,
    onOpenElectricityCenter: () -> Unit,
) {
    val activeCardSummary = if (portalState is PortalBindingState.Bound) cardSummary else null
    val cardIsLost = activeCardSummary?.isLost == true
    val cardValue = when {
        activeCardSummary != null -> "¥${String.format(Locale.US, "%.2f", activeCardSummary.elecBalanceYuan)}"
        else -> "查看余额"
    }
    val cardSub = when {
        cardIsLost -> "卡片已挂失，点击处理"
        activeCardSummary?.maskedBankAcc != null -> "农行 ${activeCardSummary.maskedBankAcc} · 充值/账单"
        else -> "余额、账单流水与原生充值"
    }
    val cardAccent = if (cardIsLost) HubAlertRed else HubBoundGreen

    val elecBalance = electricityConfig?.cachedBalance
    val elecLow = elecBalance != null && elecBalance < 15.0
    val elecValue = when {
        elecBalance != null -> "${String.format(Locale.US, "%.1f", elecBalance)} 度"
        electricityConfig != null -> "查询电量"
        else -> "绑定寝室"
    }
    val elecSub = when {
        electricityConfig != null -> listOf(
            electricityConfig.building.name,
            electricityConfig.room.name,
        ).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "实时余额与日耗趋势" }
        else -> "实时余额与日耗趋势"
    }
    val elecAccent = if (elecLow) HubAlertRed else HubWarmAmber

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        AssetMetricCard(
            title = "校园一卡通",
            value = cardValue,
            isNumericValue = activeCardSummary != null,
            subtitle = cardSub,
            iconRes = R.drawable.credit_card_24px,
            accent = cardAccent,
            badgeText = if (cardIsLost) "已挂失" else null,
            modifier = Modifier.weight(1f),
            onClick = onOpenCampusCard,
        )
        AssetMetricCard(
            title = stringResource(R.string.title_electricity_center),
            value = elecValue,
            isNumericValue = elecBalance != null,
            subtitle = elecSub,
            iconRes = R.drawable.electricity_24px,
            accent = elecAccent,
            badgeText = if (elecLow) "偏低" else null,
            modifier = Modifier.weight(1f),
            onClick = onOpenElectricityCenter,
        )
    }
}

@Composable
internal fun StatusPill(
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
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
internal fun ServiceAlertCard(
    alert: ServiceAlert,
    onClick: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(9.dp) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(iconShape)
                    .background(alert.color.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                NexioIcon(
                    imageVector = ImageVector.vectorResource(alert.iconRes),
                    contentDescription = null,
                    tint = alert.color,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = alert.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = alert.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = alert.summary,
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NexioText(
                text = alert.actionLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = alert.color,
            )
            NexioIcon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = alert.color.copy(alpha = 0.8f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
internal fun AssetMetricCard(
    title: String,
    value: String,
    isNumericValue: Boolean,
    subtitle: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    badgeText: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    Card(
        modifier = modifier.pressSpringClickable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(iconShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = ImageVector.vectorResource(iconRes),
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    NexioText(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (badgeText != null) {
                    StatusPill(text = badgeText, color = accent)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                NexioText(
                    text = value,
                    style = TextStyle(
                        fontSize = if (isNumericValue) 21.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (badgeText != null) accent else NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun CompactServiceGrid(
    items: List<CompactServiceItem>,
    onNavigate: (Destination) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { item ->
                    CompactServiceCard(
                        item = item,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(item.destination) },
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CompactServiceCard(
    item: CompactServiceItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    Card(
        modifier = modifier.pressSpringClickable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(iconShape)
                        .background(item.accent.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = ImageVector.vectorResource(item.iconRes),
                        contentDescription = item.title,
                        tint = item.accent,
                        modifier = Modifier.size(19.dp),
                    )
                }
                if (item.badgeText != null) {
                    StatusPill(text = item.badgeText, color = item.badgeColor)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                NexioText(
                    text = item.title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = item.subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun BulletinPreviewCard(
    items: List<BulletinItem>,
    readIds: Set<String>,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onItemClick: (BulletinItem) -> Unit,
    onOpenAll: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val pillShape = remember { ContinuousRoundedRectangle(6.dp) }
    Card(modifier = Modifier.fillMaxWidth()) {
        when {
            items.isEmpty() && isLoading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    repeat(3) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(NexioTheme.colorScheme.secondaryContainer),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.5f)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(NexioTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)),
                            )
                        }
                    }
                }
            }

            items.isEmpty() && errorMessage != null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    NexioText(
                        text = errorMessage,
                        fontSize = 13.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.weight(1f),
                    )
                    NexioText(
                        text = "重试",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                        modifier = Modifier
                            .clickable(onClick = onRetry)
                            .padding(start = 12.dp),
                    )
                }
            }

            items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAll)
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                ) {
                    NexioText(
                        text = "点击查看南信大最新校园公告",
                        fontSize = 13.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            else -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    items.forEachIndexed { index, item ->
                        val isRead = item.id in readIds
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onItemClick(item) }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            NexioText(
                                text = item.title,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                fontWeight = if (isRead) FontWeight.Normal else FontWeight.Medium,
                                color = if (isRead) {
                                    NexioTheme.colorScheme.onSurfaceVariantSummary
                                } else {
                                    NexioTheme.colorScheme.onSurface
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (item.categoryLabel.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(pillShape)
                                            .background(primary.copy(alpha = 0.11f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        NexioText(
                                            text = item.categoryLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = primary,
                                        )
                                    }
                                }
                                val meta = listOfNotNull(
                                    item.publisher.takeIf { it.isNotBlank() },
                                    item.publishDate.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                                NexioText(
                                    text = meta,
                                    fontSize = 12.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        if (index < items.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(0.5.dp)
                                    .background(NexioTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            )
                        }
                    }
                }
            }
        }
    }
}
