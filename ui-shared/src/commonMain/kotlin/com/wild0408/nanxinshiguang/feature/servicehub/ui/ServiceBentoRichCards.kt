package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.grade.data.AcademicSummary
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.qr_code_scanner_24px
import com.wild0408.nanxinshiguang.uishared.resources.service_action_retry
import com.wild0408.nanxinshiguang.uishared.resources.service_alert_action_recharge
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_action_picked
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_caption_balance
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_caption_power
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_metric_credits
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_metric_gpa
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_sevenma_nearby
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_sevenma_scan
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_view_detail
import com.wild0408.nanxinshiguang.uishared.resources.service_bulletin_all
import com.wild0408.nanxinshiguang.uishared.resources.service_bulletin_empty_hint
import com.wild0408.nanxinshiguang.uishared.resources.service_bulletin_subscribed
import com.wild0408.nanxinshiguang.uishared.resources.service_card_bank_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_card_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_card_lost_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_day_today
import com.wild0408.nanxinshiguang.uishared.resources.service_day_tomorrow
import com.wild0408.nanxinshiguang.uishared.resources.service_days_later_compact
import com.wild0408.nanxinshiguang.uishared.resources.service_elec_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_exam_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_express_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_section_bulletin
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun AssetFourByTwoCard(
    meta: ServiceCardMeta,
    item: ServiceLayoutItem,
    data: ServiceBentoRenderData,
) {
    val iconShape = remember { ContinuousRoundedRectangle(11.dp) }
    val detailSub = when (item.type) {
        ServiceCardType.CAMPUS_CARD -> {
            val active = if (data.portalBound) data.cardSummary else null
            val maskedBankAcc = active?.maskedBankAcc
            when {
                active?.isLost == true -> stringResource(Res.string.service_card_lost_subtitle)
                maskedBankAcc != null -> stringResource(Res.string.service_card_bank_subtitle, maskedBankAcc)
                else -> stringResource(Res.string.service_card_default_subtitle)
            }
        }
        ServiceCardType.ELECTRICITY -> {
            data.electricityRoomLabel?.takeIf { it.isNotBlank() }
                ?: stringResource(Res.string.service_elec_default_subtitle)
        }
        else -> meta.subtitle
    }

    Card(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(iconShape)
                            .background(meta.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = vectorResource(meta.icon),
                            contentDescription = null,
                            tint = meta.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    NexioText(
                        text = meta.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
                if (meta.badgeText != null) {
                    StatusPill(text = meta.badgeText, color = meta.badgeColor)
                } else {
                    NexioIcon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = null,
                        tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NexioText(
                        text = if (item.type == ServiceCardType.ELECTRICITY) {
                            stringResource(Res.string.service_bento_caption_power)
                        } else {
                            stringResource(Res.string.service_bento_caption_balance)
                        },
                        fontSize = 11.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = meta.heroValue,
                        style = TextStyle(
                            fontSize = if (meta.isNumericHero) 28.sp else 19.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = if (meta.badgeColor == BentoAlertRed && meta.badgeText != null) {
                            BentoAlertRed
                        } else {
                            NexioTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(meta.accent.copy(alpha = 0.13f))
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                ) {
                    NexioText(
                        text = if (item.type == ServiceCardType.ELECTRICITY) {
                            stringResource(Res.string.service_alert_action_recharge)
                        } else {
                            stringResource(Res.string.service_bento_view_detail)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = meta.accent,
                    )
                }
            }

            if (item.type == ServiceCardType.ELECTRICITY) {
                val bal = data.electricityBalance
                val isLow = bal != null && bal < 15.0
                val barColor = when {
                    bal == null -> BentoWarmAmber.copy(alpha = 0.45f)
                    isLow -> BentoAlertRed
                    bal < 30.0 -> BentoWarmAmber
                    else -> BentoBoundGreen
                }
                val progress = bal?.let { (it / 100.0).toFloat().coerceIn(0.08f, 1f) } ?: 0.35f
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(barColor.copy(alpha = 0.16f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(999.dp))
                                .background(barColor),
                        )
                    }
                    NexioText(
                        text = detailSub,
                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                        fontSize = 11.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .background(NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    NexioText(
                        text = detailSub,
                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                        fontSize = 11.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    NexioIcon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = null,
                        tint = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun ExpressFourByTwoCard(
    meta: ServiceCardMeta,
    pendingParcels: List<ExpressParcel>,
    isEditMode: Boolean,
    onMarkPickedUp: (String) -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(9.dp) }
    val rowBg = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
    Card(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(iconShape)
                            .background(meta.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = vectorResource(meta.icon),
                            contentDescription = null,
                            tint = meta.accent,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    NexioText(
                        text = meta.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    if (meta.badgeText != null) {
                        StatusPill(text = meta.badgeText, color = meta.badgeColor)
                    }
                }
                NexioIcon(
                    imageVector = NexioIcons.ChevronForward,
                    contentDescription = null,
                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(15.dp),
                )
            }

            if (pendingParcels.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(rowBg),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = stringResource(Res.string.service_express_default_subtitle),
                        fontSize = 12.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    pendingParcels.take(2).forEach { parcel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(ContinuousRoundedRectangle(11.dp))
                                .background(rowBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight(0.7f)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(BentoExpressAmber),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                NexioText(
                                    text = parcel.pickupCode,
                                    style = TextStyle(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = TabularNumberFontFeature,
                                    ),
                                    color = NexioTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                NexioText(
                                    text = parcel.station,
                                    fontSize = 11.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            QuickActionPill(
                                text = stringResource(Res.string.service_bento_action_picked),
                                color = BentoBoundGreen,
                                enabled = !isEditMode,
                                onClick = { onMarkPickedUp(parcel.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SevenMaFourByTwoCard(
    meta: ServiceCardMeta,
    isEditMode: Boolean,
    onOpenScan: (() -> Unit)?,
    onOpenHome: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    Card(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(iconShape)
                            .background(meta.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = vectorResource(meta.icon),
                            contentDescription = null,
                            tint = meta.accent,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                    Column {
                        NexioText(
                            text = meta.title,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = meta.subtitle,
                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                            fontSize = 11.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (meta.badgeText != null) {
                    StatusPill(text = meta.badgeText, color = meta.badgeColor)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onOpenScan != null) Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(BentoBusBlue.copy(alpha = 0.14f))
                        .clickable(enabled = !isEditMode, onClick = onOpenScan)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NexioIcon(
                            imageVector = vectorResource(Res.drawable.qr_code_scanner_24px),
                            contentDescription = null,
                            tint = BentoBusBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        NexioText(
                            text = stringResource(Res.string.service_bento_sevenma_scan),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BentoBusBlue,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(NexioTheme.colorScheme.secondaryContainer)
                        .clickable(enabled = !isEditMode, onClick = onOpenHome)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = if (onOpenScan != null) stringResource(Res.string.service_bento_sevenma_nearby) else "查看 7MA",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GradeFourByTwoCard(
    meta: ServiceCardMeta,
    summary: AcademicSummary?,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    val chipBg = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
    val gpa = summary?.gpa?.trim()?.takeIf { it.isNotBlank() } ?: "--"
    val credits = summary?.earnedCredits?.trim()?.takeIf { it.isNotBlank() } ?: "--"

    Card(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 15.dp, vertical = 13.dp),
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
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(iconShape)
                            .background(meta.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = vectorResource(meta.icon),
                            contentDescription = null,
                            tint = meta.accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    NexioText(
                        text = meta.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
                NexioIcon(
                    imageVector = NexioIcons.ChevronForward,
                    contentDescription = null,
                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(16.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(chipBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.service_bento_metric_gpa),
                        fontSize = 11.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = gpa,
                        style = TextStyle(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = BentoAcademicIndigo,
                        maxLines = 1,
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(chipBg)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.service_bento_metric_credits),
                        fontSize = 11.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = credits,
                        style = TextStyle(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ExamFourByTwoCard(
    meta: ServiceCardMeta,
    exams: List<UpcomingExamBrief>,
) {
    val iconShape = remember { ContinuousRoundedRectangle(9.dp) }
    val rowBg = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f)
    Card(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(iconShape)
                            .background(meta.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = vectorResource(meta.icon),
                            contentDescription = null,
                            tint = meta.accent,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    NexioText(
                        text = meta.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
                if (meta.badgeText != null) {
                    StatusPill(text = meta.badgeText, color = meta.badgeColor)
                }
            }

            if (exams.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(rowBg),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = meta.heroValue,
                        fontSize = 12.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    exams.take(2).forEach { brief ->
                        val whenLabel = when (brief.daysUntil) {
                            0 -> stringResource(Res.string.service_day_today)
                            1 -> stringResource(Res.string.service_day_tomorrow)
                            else -> stringResource(Res.string.service_days_later_compact, brief.daysUntil)
                        }
                        val color = if (brief.daysUntil <= 3) BentoAlertRed else BentoExamViolet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(ContinuousRoundedRectangle(11.dp))
                                .background(rowBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                NexioText(
                                    text = brief.record.courseName,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val detail = listOf(
                                    brief.record.date,
                                    brief.record.startTime,
                                    brief.record.location,
                                ).filter(String::isNotBlank).joinToString(" · ")
                                NexioText(
                                    text = detail,
                                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                    fontSize = 11.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(text = whenLabel, color = color)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BulletinBentoRichCard(
    data: ServiceBentoRenderData,
    maxItems: Int,
    isEditMode: Boolean,
    onItemClick: (BulletinItem) -> Unit,
    onRetry: () -> Unit,
    onOpenAll: () -> Unit,
    onOpenSubscribed: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val pillShape = remember { ContinuousRoundedRectangle(6.dp) }
    val items = data.bulletinItems.take(maxItems)

    Card(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.service_section_bulletin),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    if (data.bulletinHasSubscription) {
                        StatusPill(
                            text = stringResource(Res.string.service_bulletin_subscribed),
                            color = BentoBoundGreen,
                            modifier = Modifier.clickable(enabled = !isEditMode, onClick = onOpenSubscribed),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(enabled = !isEditMode, onClick = onOpenAll)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.service_bulletin_all),
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioIcon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = null,
                        tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            when {
                items.isEmpty() && data.bulletinLoading -> {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        repeat(maxItems) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.88f)
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(NexioTheme.colorScheme.secondaryContainer),
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.48f)
                                        .height(9.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(NexioTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)),
                                )
                            }
                        }
                    }
                }

                items.isEmpty() && data.bulletinError != null -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        NexioText(
                            text = data.bulletinError,
                            fontSize = 12.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 2,
                            modifier = Modifier.weight(1f),
                        )
                        NexioText(
                            text = stringResource(Res.string.service_action_retry),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primary,
                            modifier = Modifier
                                .clickable(enabled = !isEditMode, onClick = onRetry)
                                .padding(start = 10.dp),
                        )
                    }
                }

                items.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        NexioText(
                            text = stringResource(Res.string.service_bulletin_empty_hint),
                            fontSize = 12.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        items.forEachIndexed { index, bulletin ->
                            val isRead = bulletin.id in data.bulletinReadIds
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isEditMode) { onItemClick(bulletin) }
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                NexioText(
                                    text = bulletin.title,
                                    fontSize = 13.sp,
                                    lineHeight = 17.sp,
                                    fontWeight = if (isRead) FontWeight.Normal else FontWeight.Medium,
                                    color = if (isRead) {
                                        NexioTheme.colorScheme.onSurfaceVariantSummary
                                    } else {
                                        NexioTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (bulletin.categoryLabel.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(pillShape)
                                                .background(primary.copy(alpha = 0.11f))
                                                .padding(horizontal = 5.dp, vertical = 1.dp),
                                        ) {
                                            NexioText(
                                                text = bulletin.categoryLabel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = primary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    val metaText = listOfNotNull(
                                        bulletin.publisher.takeIf { it.isNotBlank() },
                                        bulletin.publishDate.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ")
                                    NexioText(
                                        text = metaText,
                                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                        fontSize = 11.sp,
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
                                        .height(0.5.dp)
                                        .background(NexioTheme.colorScheme.outline.copy(alpha = 0.18f)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
