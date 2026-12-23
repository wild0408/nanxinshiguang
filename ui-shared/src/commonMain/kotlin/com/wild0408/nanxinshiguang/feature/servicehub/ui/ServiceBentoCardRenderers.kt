package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.qr_code_scanner_24px
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_action_picked
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_caption_balance
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_caption_next_exam
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_caption_pickup_code
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_caption_power
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_caption_pu_total
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_metric_credits
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_metric_gpa
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_no_upcoming
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_sevenma_scan
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_tap_rename
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_view_detail
import com.wild0408.nanxinshiguang.uishared.resources.service_card_bank_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_card_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_card_lost_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_elec_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_exam_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_express_default_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.service_pu_credit_badge
import com.wild0408.nanxinshiguang.uishared.resources.service_sevenma_unpaid_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_status_riding
import com.wild0408.nanxinshiguang.uishared.resources.view_agenda_24px
import com.wild0408.nanxinshiguang.uishared.resources.widget_express_empty_title
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
internal fun ServiceBentoCardContent(
    item: ServiceLayoutItem,
    data: ServiceBentoRenderData,
    isEditMode: Boolean,
    animateWeather: Boolean = true,
    onNavigate: (ServiceHubTarget) -> Unit,
    onMarkExpressPickedUp: (String) -> Unit,
    onBulletinItemClick: (BulletinItem) -> Unit,
    onBulletinRetry: () -> Unit,
) {
    if (item.type.isSectionHeader) {
        SectionHeaderBentoRow(
            title = resolveSectionTitle(item),
            isEditMode = isEditMode,
        )
        return
    }

    val meta = resolveServiceCardMeta(item.type, data)
    val span = item.normalizedSpan

    AnimatedContent(
        targetState = span,
        transitionSpec = {
            (fadeIn(tween(180)) + scaleIn(initialScale = 0.94f, animationSpec = tween(180)))
                .togetherWith(fadeOut(tween(110)))
        },
        label = "bentoSpanContent_${item.id}",
        modifier = Modifier.fillMaxSize(),
    ) { activeSpan ->
        when {
            item.type == ServiceCardType.WEATHER -> {
                WeatherBentoCard(
                    span = activeSpan,
                    weatherState = data.weatherState,
                    animate = animateWeather,
                )
            }

            item.type == ServiceCardType.NOW_ACTION -> {
                NowActionBentoCard(
                    span = activeSpan,
                    brief = data.nowBrief,
                    isEditMode = isEditMode,
                    onNavigate = onNavigate,
                )
            }

            item.type == ServiceCardType.BULLETIN &&
                (activeSpan == ServiceCardSpan.FOUR_BY_TWO || activeSpan == ServiceCardSpan.FOUR_BY_THREE) -> {
                BulletinBentoRichCard(
                    data = data,
                    maxItems = if (activeSpan == ServiceCardSpan.FOUR_BY_THREE) 3 else 2,
                    isEditMode = isEditMode,
                    onItemClick = onBulletinItemClick,
                    onRetry = onBulletinRetry,
                    onOpenAll = { onNavigate(ServiceHubTarget.Bulletin()) },
                    onOpenSubscribed = { onNavigate(ServiceHubTarget.Bulletin(initialSubscribedTab = true)) },
                )
            }

            item.type == ServiceCardType.EXPRESS && activeSpan == ServiceCardSpan.FOUR_BY_TWO -> {
                ExpressFourByTwoCard(
                    meta = meta,
                    pendingParcels = data.pendingExpressParcels,
                    isEditMode = isEditMode,
                    onMarkPickedUp = onMarkExpressPickedUp,
                )
            }

            item.type == ServiceCardType.SEVEN_MA && activeSpan == ServiceCardSpan.FOUR_BY_TWO -> {
                SevenMaFourByTwoCard(
                    meta = meta,
                    isEditMode = isEditMode,
                    onOpenScan = if (data.supportsRideScan) ({ onNavigate(ServiceHubTarget.SevenMa(autoOpenScan = true)) }) else null,
                    onOpenHome = { onNavigate(ServiceHubTarget.SevenMa()) },
                )
            }

            item.type == ServiceCardType.GRADE && activeSpan == ServiceCardSpan.FOUR_BY_TWO -> {
                GradeFourByTwoCard(
                    meta = meta,
                    summary = data.academicSummary,
                )
            }

            item.type == ServiceCardType.EXAM && activeSpan == ServiceCardSpan.FOUR_BY_TWO -> {
                ExamFourByTwoCard(
                    meta = meta,
                    exams = data.upcomingExams,
                )
            }

            activeSpan == ServiceCardSpan.ONE_BY_ONE -> OneByOneIconCard(meta = meta)
            activeSpan == ServiceCardSpan.TWO_BY_ONE -> TwoByOneCompactCard(meta = meta)
            activeSpan == ServiceCardSpan.TWO_BY_TWO -> TwoByTwoRichCard(
                item = item,
                meta = meta,
                data = data,
                isEditMode = isEditMode,
                onNavigate = onNavigate,
            )
            activeSpan == ServiceCardSpan.FOUR_BY_ONE -> FourByOneStripCard(
                item = item,
                meta = meta,
                data = data,
                isEditMode = isEditMode,
                onNavigate = onNavigate,
                onMarkExpressPickedUp = onMarkExpressPickedUp,
            )
            else -> AssetFourByTwoCard(meta = meta, item = item, data = data)
        }
    }
}

@Composable
private fun SectionHeaderBentoRow(
    title: String,
    isEditMode: Boolean,
) {
    val shape = remember { ContinuousRoundedRectangle(12.dp) }
    val bgColor = if (isEditMode) {
        NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
    } else {
        Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(bgColor)
            .padding(horizontal = if (isEditMode) 12.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (isEditMode) {
                NexioIcon(
                    imageVector = vectorResource(Res.drawable.view_agenda_24px),
                    contentDescription = null,
                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp),
                )
            }
            NexioText(
                text = title,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isEditMode) {
                    NexioTheme.colorScheme.onSurface
                } else {
                    NexioTheme.colorScheme.onSurfaceVariantSummary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isEditMode) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                NexioIcon(
                    imageVector = NexioIcons.Edit,
                    contentDescription = null,
                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(13.dp),
                )
                NexioText(
                    text = stringResource(Res.string.service_bento_tap_rename),
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun OneByOneIconCard(meta: ServiceCardMeta) {
    val iconShape = remember { ContinuousRoundedRectangle(11.dp) }
    Card(
        modifier = Modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {},
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(5.dp),
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(iconShape)
                        .background(meta.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = vectorResource(meta.icon),
                        contentDescription = null,
                        tint = meta.accent,
                        modifier = Modifier.size(19.dp),
                    )
                }
                NexioText(
                    text = meta.shortTitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            if (meta.tinyBadge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(999.dp))
                        .background(meta.badgeColor)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    NexioText(
                        text = meta.tinyBadge,
                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 2×1 紧凑横卡：上下双行布局，标题独占上行全宽（不与状态角标争抢宽度），确保中文长标题 100% 完整显示。
 */
@Composable
private fun TwoByOneCompactCard(meta: ServiceCardMeta) {
    val iconShape = remember { ContinuousRoundedRectangle(8.dp) }
    Card(
        modifier = Modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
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
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NexioText(
                    text = meta.subtitle,
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (meta.badgeText != null) {
                    StatusPill(text = meta.badgeText, color = meta.badgeColor)
                }
            }
        }
    }
}

/**
 * 2×2 标准数据方卡：统一采用「顶栏标识 + 中部核心指标/可视化 + 底部轻质感信息条」三段式，彻底消除中间大块留白。
 */
@Composable
private fun TwoByTwoRichCard(
    item: ServiceLayoutItem,
    meta: ServiceCardMeta,
    data: ServiceBentoRenderData,
    isEditMode: Boolean,
    onNavigate: (ServiceHubTarget) -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(9.dp) }
    val panelShape = remember { ContinuousRoundedRectangle(11.dp) }
    val panelBg = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)

    Card(
        modifier = Modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 13.dp, vertical = 12.dp),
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
                    modifier = Modifier.weight(1f, fill = false),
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
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (meta.badgeText != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    StatusPill(text = meta.badgeText, color = meta.badgeColor)
                }
            }

            when (item.type) {
                ServiceCardType.ELECTRICITY -> {
                    val bal = data.electricityBalance
                    val isLow = bal != null && bal < 15.0
                    val barColor = when {
                        bal == null -> BentoWarmAmber.copy(alpha = 0.45f)
                        isLow -> BentoAlertRed
                        bal < 30.0 -> BentoWarmAmber
                        else -> BentoBoundGreen
                    }
                    val progress = bal?.let { (it / 100.0).toFloat().coerceIn(0.08f, 1f) } ?: 0.35f
                    val roomText = data.electricityRoomLabel?.takeIf { it.isNotBlank() }
                        ?: stringResource(Res.string.service_elec_default_subtitle)

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        NexioText(
                            text = stringResource(Res.string.service_bento_caption_power),
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = meta.heroValue,
                            style = TextStyle(
                                fontSize = if (bal != null) 25.sp else 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = if (isLow) BentoAlertRed else NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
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
                    }

                    TwoByTwoFooterPill(
                        text = roomText,
                        shape = panelShape,
                        bg = panelBg,
                    )
                }

                ServiceCardType.CAMPUS_CARD -> {
                    val active = if (data.portalBound) data.cardSummary else null
                    val isLost = active?.isLost == true
                    val maskedBankAcc = active?.maskedBankAcc
                    val footerText = when {
                        isLost -> stringResource(Res.string.service_card_lost_subtitle)
                        maskedBankAcc != null -> stringResource(Res.string.service_card_bank_subtitle, maskedBankAcc)
                        else -> stringResource(Res.string.service_card_default_subtitle)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        NexioText(
                            text = stringResource(Res.string.service_bento_caption_balance),
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = meta.heroValue,
                            style = TextStyle(
                                fontSize = if (active != null) 26.sp else 18.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = if (isLost) BentoAlertRed else NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    TwoByTwoFooterPill(
                        text = footerText,
                        shape = panelShape,
                        bg = panelBg,
                    )
                }

                ServiceCardType.EXPRESS -> {
                    val pending = data.pendingExpressParcels
                    val latest = pending.firstOrNull()
                    if (latest != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(panelShape)
                                .background(BentoExpressAmber.copy(alpha = 0.10f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            NexioText(
                                text = latest.carrier.ifBlank { stringResource(Res.string.service_bento_caption_pickup_code) },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = BentoExpressAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            NexioText(
                                text = latest.pickupCode,
                                style = TextStyle(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = TabularNumberFontFeature,
                                ),
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TwoByTwoFooterPill(
                            text = latest.station,
                            shape = panelShape,
                            bg = panelBg,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            NexioText(
                                text = stringResource(Res.string.widget_express_empty_title),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            NexioText(
                                text = stringResource(Res.string.service_express_default_subtitle),
                                fontSize = 11.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TwoByTwoFooterPill(
                            text = stringResource(Res.string.service_bento_view_detail),
                            shape = panelShape,
                            bg = panelBg,
                        )
                    }
                }

                ServiceCardType.SEVEN_MA -> {
                    val auth = data.sevenMaOverviewState.authority
                    val caption = when {
                        auth?.isRiding == true -> stringResource(Res.string.sevenma_status_riding)
                        auth?.hasUnpaidOrder == true -> stringResource(Res.string.service_sevenma_unpaid_subtitle)
                        else -> stringResource(Res.string.service_bento_caption_balance)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = caption,
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        NexioText(
                            text = meta.heroValue,
                            style = TextStyle(
                                fontSize = if (meta.isNumericHero) 24.sp else 17.sp,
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(panelShape)
                            .background(BentoBusBlue.copy(alpha = 0.14f))
                            .clickable(enabled = !isEditMode) {
                                onNavigate(ServiceHubTarget.SevenMa(autoOpenScan = true))
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        NexioIcon(
                            imageVector = vectorResource(Res.drawable.qr_code_scanner_24px),
                            contentDescription = null,
                            tint = BentoBusBlue,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        NexioText(
                            text = stringResource(Res.string.service_bento_sevenma_scan),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BentoBusBlue,
                            maxLines = 1,
                        )
                    }
                }

                ServiceCardType.GRADE -> {
                    val gpa = data.academicSummary?.gpa?.trim()?.takeIf { it.isNotBlank() }
                    val credits = data.academicSummary?.earnedCredits?.trim()?.takeIf { it.isNotBlank() }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = stringResource(Res.string.service_bento_metric_gpa),
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = gpa ?: "--",
                            style = TextStyle(
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = BentoAcademicIndigo,
                            maxLines = 1,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(panelShape)
                            .background(panelBg)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        NexioText(
                            text = stringResource(Res.string.service_bento_metric_credits),
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                        )
                        NexioText(
                            text = credits ?: "--",
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }

                ServiceCardType.EXAM -> {
                    val next = data.upcomingExams.firstOrNull()
                    if (next != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            NexioText(
                                text = stringResource(Res.string.service_bento_caption_next_exam),
                                fontSize = 11.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            NexioText(
                                text = next.record.courseName,
                                fontSize = 15.5.sp,
                                lineHeight = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = NexioTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val detail = listOf(next.record.date, next.record.startTime, next.record.location)
                            .filter(String::isNotBlank)
                            .joinToString(" · ")
                        TwoByTwoFooterPill(
                            text = detail.ifBlank { stringResource(Res.string.service_exam_default_subtitle) },
                            shape = panelShape,
                            bg = panelBg,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            NexioText(
                                text = stringResource(Res.string.service_bento_no_upcoming),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = stringResource(Res.string.service_exam_default_subtitle),
                                fontSize = 11.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TwoByTwoFooterPill(
                            text = stringResource(Res.string.service_bento_view_detail),
                            shape = panelShape,
                            bg = panelBg,
                        )
                    }
                }

                ServiceCardType.POCKET_UNI -> {
                    val loggedIn = data.puAuthState is PocketUniAuthState.LoggedIn
                    val summary = data.puCreditSummary
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = stringResource(Res.string.service_bento_caption_pu_total),
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioText(
                            text = if (loggedIn && summary != null) {
                                stringResource(Res.string.service_pu_credit_badge, formatDecimal(summary.totalCredit, 1))
                            } else {
                                stringResource(Res.string.service_bento_view_detail)
                            },
                            style = TextStyle(
                                fontSize = if (loggedIn && summary != null) 25.sp else 17.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = if (loggedIn && summary != null) BentoPocketUniRose else NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                    TwoByTwoFooterPill(
                        text = meta.subtitle,
                        shape = panelShape,
                        bg = panelBg,
                    )
                }

                else -> {
                    NexioText(
                        text = meta.heroValue,
                        style = TextStyle(
                            fontSize = if (meta.isNumericHero) 24.sp else 17.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TwoByTwoFooterPill(
                        text = meta.subtitle,
                        shape = panelShape,
                        bg = panelBg,
                    )
                }
            }
        }
    }
}

@Composable
private fun TwoByTwoFooterPill(
    text: String,
    shape: ContinuousRoundedRectangle,
    bg: Color,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        NexioText(
            text = text,
            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
            fontSize = 11.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        NexioIcon(
            imageVector = NexioIcons.ChevronForward,
            contentDescription = null,
            tint = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f),
            modifier = Modifier.size(13.dp),
        )
    }
}

@Composable
private fun FourByOneStripCard(
    item: ServiceLayoutItem,
    meta: ServiceCardMeta,
    data: ServiceBentoRenderData,
    isEditMode: Boolean,
    onNavigate: (ServiceHubTarget) -> Unit,
    onMarkExpressPickedUp: (String) -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    Card(
        modifier = Modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {},
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(iconShape)
                    .background(meta.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                NexioIcon(
                    imageVector = vectorResource(meta.icon),
                    contentDescription = null,
                    tint = meta.accent,
                    modifier = Modifier.size(20.dp),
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
                        text = meta.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (meta.badgeText != null) {
                        StatusPill(text = meta.badgeText, color = meta.badgeColor)
                    }
                }
                NexioText(
                    text = meta.subtitle,
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            when {
                item.type == ServiceCardType.EXPRESS && data.pendingExpressParcels.isNotEmpty() -> {
                    val latest = data.pendingExpressParcels.first()
                    QuickActionPill(
                        text = stringResource(Res.string.service_bento_action_picked),
                        color = BentoBoundGreen,
                        enabled = !isEditMode,
                        onClick = { onMarkExpressPickedUp(latest.id) },
                    )
                }
                item.type == ServiceCardType.SEVEN_MA -> {
                    QuickActionPill(
                        text = stringResource(Res.string.service_bento_sevenma_scan),
                        color = BentoBusBlue,
                        enabled = !isEditMode,
                        onClick = { onNavigate(ServiceHubTarget.SevenMa(autoOpenScan = true)) },
                    )
                }
                meta.isNumericHero -> {
                    NexioText(
                        text = meta.heroValue,
                        style = TextStyle(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = if (meta.badgeColor == BentoAlertRed && meta.badgeText != null) {
                            BentoAlertRed
                        } else {
                            NexioTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                }
                else -> {
                    NexioIcon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = null,
                        tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
