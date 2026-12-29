package com.wild0408.nanxinshiguang.feature.express.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioFreshnessChip
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.utils.formatRelativeShortTime
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.content_copy_24px
import com.wild0408.nanxinshiguang.uishared.resources.express_action_copy_code
import com.wild0408.nanxinshiguang.uishared.resources.express_action_paste_short
import com.wild0408.nanxinshiguang.uishared.resources.express_action_picked_up_short
import com.wild0408.nanxinshiguang.uishared.resources.express_action_restore_short
import com.wild0408.nanxinshiguang.uishared.resources.express_last_sync_format
import com.wild0408.nanxinshiguang.uishared.resources.express_no_pending_summary
import com.wild0408.nanxinshiguang.uishared.resources.express_not_synced_yet
import com.wild0408.nanxinshiguang.uishared.resources.express_pending_unit
import com.wild0408.nanxinshiguang.uishared.resources.express_picked_up_badge
import com.wild0408.nanxinshiguang.uishared.resources.express_scan_days_chip
import com.wild0408.nanxinshiguang.uishared.resources.express_station_count_summary
import com.wild0408.nanxinshiguang.uishared.resources.express_syncing
import com.wild0408.nanxinshiguang.uishared.resources.express_tracking_tail_format
import com.wild0408.nanxinshiguang.uishared.resources.location_on_24px
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

internal val ExpressAmber = Color(0xFFCF7A1E)
internal val ExpressGreen = Color(0xFF2E9E5B)
internal val ExpressBlue = Color(0xFF2B8AE2)
internal val ExpressViolet = Color(0xFF7B5CE6)
internal val ExpressRose = Color(0xFFDC547A)
internal val ExpressTeal = Color(0xFF0E9AA7)

internal val SCAN_DAY_OPTIONS = listOf(7, 14, 30)

@Composable
internal fun ExpressOverviewCard(
    pendingCount: Int,
    stationCount: Int,
    lastSyncMillis: Long,
    scanDays: Int,
    isSyncing: Boolean,
    showSmsScanControls: Boolean,
    yesterdayTemplate: String,
    onSelectScanDays: (Int) -> Unit,
    onOpenPaste: () -> Unit,
) {
    val freshnessText = when {
        isSyncing -> stringResource(Res.string.express_syncing)
        lastSyncMillis > 0L -> stringResource(
            Res.string.express_last_sync_format,
            formatRelativeShortTime(lastSyncMillis, yesterdayTemplate),
        )
        else -> stringResource(Res.string.express_not_synced_yet)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        NexioText(
                            text = pendingCount.toString(),
                            style = TextStyle(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = if (pendingCount > 0) ExpressAmber else ExpressGreen,
                        )
                        NexioText(
                            text = stringResource(Res.string.express_pending_unit),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    NexioText(
                        text = if (pendingCount > 0 && stationCount > 0) {
                            stringResource(Res.string.express_station_count_summary, stationCount)
                        } else {
                            stringResource(Res.string.express_no_pending_summary)
                        },
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                if (showSmsScanControls) {
                    NexioFreshnessChip(
                        text = freshnessText,
                        isRefreshing = isSyncing,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .clip(ContinuousCapsule)
                            .background(ExpressAmber.copy(alpha = 0.13f))
                            .clickable(onClick = onOpenPaste)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        NexioText(
                            text = stringResource(Res.string.express_action_paste_short),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ExpressAmber,
                        )
                    }
                }
            }

            if (showSmsScanControls) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SCAN_DAY_OPTIONS.forEach { days ->
                            val selected = days == scanDays
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousCapsule)
                                    .background(
                                        if (selected) {
                                            NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        } else {
                                            NexioTheme.colorScheme.secondaryContainer
                                        },
                                    )
                                    .clickable { onSelectScanDays(days) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.express_scan_days_chip, days),
                                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) {
                                        NexioTheme.colorScheme.primary
                                    } else {
                                        NexioTheme.colorScheme.onSurfaceVariantSummary
                                    },
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(ContinuousCapsule)
                            .background(ExpressAmber.copy(alpha = 0.13f))
                            .clickable(onClick = onOpenPaste)
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        NexioText(
                            text = stringResource(Res.string.express_action_paste_short),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ExpressAmber,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StationFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.primary
        } else {
            NexioTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = 180),
        label = "stationChipBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.onPrimary
        } else {
            NexioTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 180),
        label = "stationChipText",
    )
    Box(
        modifier = Modifier
            .clip(ContinuousCapsule)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        NexioText(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ExpressParcelCard(
    parcel: ExpressParcel,
    yesterdayTemplate: String,
    onClick: () -> Unit,
    onCopyCode: () -> Unit,
    onTogglePickedUp: () -> Unit,
) {
    val accent = remember(parcel.carrier) { carrierAccentColor(parcel.carrier) }
    val displayAccent = if (parcel.isPickedUp) {
        NexioTheme.colorScheme.onSurfaceVariantSummary
    } else {
        accent
    }
    val pillShape = remember { ContinuousRoundedRectangle(7.dp) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.985f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = if (parcel.isPickedUp) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (parcel.isPickedUp) 8.dp else 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (parcel.isPickedUp) {
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(ExpressGreen.copy(alpha = 0.13f))
                                .padding(horizontal = 6.dp, vertical = 2.5.dp),
                        ) {
                            NexioText(
                                text = stringResource(Res.string.express_picked_up_badge),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ExpressGreen,
                                maxLines = 1,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(displayAccent.copy(alpha = if (parcel.isPickedUp) 0.11f else 0.14f))
                            .padding(horizontal = 7.dp, vertical = 2.5.dp),
                    ) {
                        NexioText(
                            text = parcel.carrier,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = displayAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (parcel.platform.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(NexioTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.5.dp),
                        ) {
                            NexioText(
                                text = parcel.platform,
                                fontSize = 11.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (parcel.trackingTail.isNotBlank()) {
                        NexioText(
                            text = stringResource(Res.string.express_tracking_tail_format, parcel.trackingTail),
                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                            fontSize = 11.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                NexioText(
                    text = formatRelativeShortTime(parcel.receivedAtMillis, yesterdayTemplate),
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(8.dp))
                        .clickable(onClick = onCopyCode)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NexioText(
                        text = parcel.pickupCode,
                        style = TextStyle(
                            fontSize = if (parcel.isPickedUp) 20.sp else 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                            textDecoration = if (parcel.isPickedUp) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        color = if (parcel.isPickedUp) {
                            NexioTheme.colorScheme.onSurfaceVariantSummary
                        } else {
                            NexioTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    NexioIcon(
                        imageVector = vectorResource(Res.drawable.content_copy_24px),
                        contentDescription = stringResource(Res.string.express_action_copy_code),
                        tint = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                        modifier = Modifier.size(15.dp),
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Row(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .background(
                            if (parcel.isPickedUp) {
                                NexioTheme.colorScheme.secondaryContainer
                            } else {
                                ExpressGreen.copy(alpha = 0.14f)
                            },
                        )
                        .clickable(onClick = onTogglePickedUp)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!parcel.isPickedUp) {
                        NexioIcon(
                            imageVector = NexioIcons.Ok,
                            contentDescription = null,
                            tint = ExpressGreen,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    NexioText(
                        text = if (parcel.isPickedUp) {
                            stringResource(Res.string.express_action_restore_short)
                        } else {
                            stringResource(Res.string.express_action_picked_up_short)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (parcel.isPickedUp) {
                            NexioTheme.colorScheme.onSurfaceVariantSummary
                        } else {
                            ExpressGreen
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                NexioIcon(
                    imageVector = vectorResource(Res.drawable.location_on_24px),
                    contentDescription = null,
                    tint = displayAccent.copy(alpha = 0.8f),
                    modifier = Modifier.size(15.dp),
                )
                NexioText(
                    text = parcel.station,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (parcel.isPickedUp) FontWeight.Normal else FontWeight.Medium,
                    color = if (parcel.isPickedUp) {
                        NexioTheme.colorScheme.onSurfaceVariantSummary
                    } else {
                        NexioTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun ExpressShareImportTipCard(
    onOpenPaste: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NexioText(
                    text = "支持短信分享自动识别",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = "在系统「信息」中长按取件短信 →「分享」→ 选择「南信时光」，即可自动提取取件码；也可复制短信后点右侧粘贴导入。",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            NexioTextButton(
                text = "粘贴短信",
                onClick = onOpenPaste,
            )
        }
    }
}

internal fun carrierAccentColor(carrier: String): Color = when {
    carrier.contains("圆通") -> ExpressViolet
    carrier.contains("中通") -> ExpressBlue
    carrier.contains("韵达") -> ExpressAmber
    carrier.contains("申通") -> ExpressAmber
    carrier.contains("顺丰") -> ExpressRose
    carrier.contains("京东") -> ExpressRose
    carrier.contains("邮政") || carrier.contains("EMS") -> ExpressGreen
    carrier.contains("极兔") -> ExpressRose
    carrier.contains("妈妈") -> ExpressTeal
    carrier.contains("驿小哥") -> ExpressBlue
    carrier.contains("菜鸟") -> ExpressBlue
    carrier.contains("丰巢") -> ExpressAmber
    else -> ExpressAmber
}
