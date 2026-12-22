package com.wild0408.nanxinshiguang.feature.express.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel

private val GroupAmber = Color(0xFFCF7A1E)
private val GroupGreen = Color(0xFF2E9E5B)
private val GroupBlue = Color(0xFF2B8AE2)

/**
 * 通知栏免短信监听状态卡：
 * 支持从菜鸟/微信服务通知/淘宝/拼多多/快递驿站推送中自动识别取件码，无需短信权限。
 */
@Composable
internal fun ExpressNotificationListenerCard(
    enabled: Boolean,
    onOpenSettings: () -> Unit,
) {
    val accent = if (enabled) GroupGreen else GroupBlue
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(ContinuousRoundedRectangle(10.dp))
                    .background(accent.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                NexioIcon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_notification),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = stringResource(
                        if (enabled) R.string.express_notif_listener_enabled_title
                        else R.string.express_notif_listener_disabled_title,
                    ),
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = stringResource(
                        if (enabled) R.string.express_notif_listener_enabled_desc
                        else R.string.express_notif_listener_disabled_desc,
                    ),
                    style = NexioTheme.textStyles.footnote2,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(accent.copy(alpha = 0.13f))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                NexioText(
                    text = stringResource(
                        if (enabled) R.string.express_notif_listener_manage
                        else R.string.express_notif_listener_enable,
                    ),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                )
            }
        }
    }
}

/**
 * 同驿站多件待取包裹聚合卡片：
 * 展示驿站名称、件数、校园地图定位以及一键「全部已取」，内部紧凑列出所有取件码。
 */
@Composable
internal fun ExpressStationGroupCard(
    station: String,
    parcels: List<ExpressParcel>,
    onCopyCode: (ExpressParcel) -> Unit,
    onOpenDetail: (ExpressParcel) -> Unit,
    onTogglePickedUp: (ExpressParcel) -> Unit,
    onMarkAllPickedUp: () -> Unit,
    onOpenMap: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var expanded by remember(station) { mutableStateOf(true) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 顶部驿站聚合栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(ContinuousRoundedRectangle(9.dp))
                            .background(GroupAmber.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = ImageVector.vectorResource(R.drawable.inventory_2_24px),
                            contentDescription = null,
                            tint = GroupAmber,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        NexioText(
                            text = station,
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        NexioText(
                            text = stringResource(R.string.express_station_group_count, parcels.size),
                            style = NexioTheme.textStyles.footnote2,
                            color = GroupAmber,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(GroupBlue.copy(alpha = 0.12f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenMap()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = ImageVector.vectorResource(R.drawable.location_on_24px),
                            contentDescription = stringResource(R.string.express_action_locate_map),
                            tint = GroupBlue,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(GroupGreen.copy(alpha = 0.14f))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onMarkAllPickedUp()
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        NexioText(
                            text = stringResource(R.string.express_station_group_pick_all),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GroupGreen,
                        )
                    }
                }
            }

            // 展开的同驿站取件码紧凑行
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    parcels.forEachIndexed { idx, parcel ->
                        if (idx > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(NexioTheme.colorScheme.outline.copy(alpha = 0.14f)),
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ContinuousRoundedRectangle(10.dp))
                                .clickable { onOpenDetail(parcel) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onCopyCode(parcel) },
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                NexioText(
                                    text = parcel.pickupCode,
                                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = GroupAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = buildString {
                                    append(parcel.carrier.ifBlank { "快递包裹" })
                                    if (parcel.trackingTail.isNotBlank()) {
                                        append(" · 尾号 ")
                                        append(parcel.trackingTail)
                                    }
                                    if (parcel.platform.isNotBlank() && parcel.platform != parcel.carrier) {
                                        append(" · ")
                                        append(parcel.platform)
                                    }
                                }
                                NexioText(
                                    text = meta,
                                    style = NexioTheme.textStyles.footnote2,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(GroupAmber.copy(alpha = 0.12f))
                                        .clickable { onCopyCode(parcel) }
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                ) {
                                    NexioText(
                                        text = stringResource(R.string.express_action_copy_code),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = GroupAmber,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(GroupGreen.copy(alpha = 0.14f))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            onTogglePickedUp(parcel)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    NexioIcon(
                                        imageVector = NexioIcons.Ok,
                                        contentDescription = stringResource(R.string.express_action_mark_picked_up),
                                        tint = GroupGreen,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
