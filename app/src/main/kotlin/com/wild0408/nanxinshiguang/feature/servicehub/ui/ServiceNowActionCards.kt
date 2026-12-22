package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowActionTarget
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowBriefTone
import com.wild0408.nanxinshiguang.feature.servicehub.data.NowQuickChip
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceNowBrief

internal fun nowBriefAccent(tone: NowBriefTone): Color = when (tone) {
    NowBriefTone.URGENT -> BentoAlertRed
    NowBriefTone.RAIN_ALERT -> WeatherRainBlue
    NowBriefTone.ACTIVE -> BentoAcademicIndigo
    NowBriefTone.EXPRESS -> BentoExpressAmber
    NowBriefTone.CALM -> BentoBoundGreen
}

internal fun destinationForNowChip(chip: NowQuickChip): Destination = when (chip.target) {
    NowActionTarget.TODAY_SCHEDULE -> Destination.TodaySchedule
    NowActionTarget.CAMPUS_MAP_LOCATION -> Destination.CampusMap(initialQuery = chip.locationQuery)
    NowActionTarget.SEVEN_MA_SCAN -> Destination.SevenMa(autoOpenScan = true)
    NowActionTarget.SEVEN_MA_HOME -> Destination.SevenMa()
    NowActionTarget.BUS_MAP -> Destination.BusMap
    NowActionTarget.EXPRESS_DELIVERY -> Destination.ExpressDelivery
    NowActionTarget.ELECTRICITY_CENTER -> Destination.ElectricityCenter
    NowActionTarget.EXAM_SCHEDULE -> Destination.ExamSchedule
}

/**
 * 「此刻行动卡（Now Card）」：课表 × 天气 × 出行 × 快递四联动自适应 Bento 卡片。
 */
@Composable
internal fun NowActionBentoCard(
    span: ServiceCardSpan,
    brief: ServiceNowBrief,
    isEditMode: Boolean,
    onNavigate: (Destination) -> Unit,
) {
    val accent = nowBriefAccent(brief.tone)
    val wash = remember(accent) {
        Brush.linearGradient(
            listOf(accent.copy(alpha = 0.11f), accent.copy(alpha = 0.02f)),
        )
    }

    Card(
        modifier = Modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {},
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(wash),
        ) {
            when (span) {
                ServiceCardSpan.TWO_BY_ONE -> NowCardTwoByOne(brief = brief, accent = accent)
                ServiceCardSpan.TWO_BY_TWO -> NowCardTwoByTwo(
                    brief = brief,
                    accent = accent,
                    isEditMode = isEditMode,
                    onNavigate = onNavigate,
                )
                ServiceCardSpan.FOUR_BY_ONE -> NowCardFourByOne(
                    brief = brief,
                    accent = accent,
                    isEditMode = isEditMode,
                    onNavigate = onNavigate,
                )
                else -> NowCardFourByTwo(
                    brief = brief,
                    accent = accent,
                    isEditMode = isEditMode,
                    onNavigate = onNavigate,
                )
            }
        }
    }
}

@Composable
private fun NowCardTwoByOne(
    brief: ServiceNowBrief,
    accent: Color,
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
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            NexioText(
                text = brief.badge,
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        NexioText(
            text = brief.headline,
            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = NexioTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NowCardTwoByTwo(
    brief: ServiceNowBrief,
    accent: Color,
    isEditMode: Boolean,
    onNavigate: (Destination) -> Unit,
) {
    val pillShape = remember { ContinuousRoundedRectangle(11.dp) }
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
            StatusPill(text = brief.badge, color = accent)
            NexioIcon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.65f),
                modifier = Modifier.size(14.dp),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            NexioText(
                text = brief.headline,
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 15.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            NexioText(
                text = brief.detail,
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 11.sp,
                lineHeight = 14.5.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(pillShape)
                .background(accent.copy(alpha = 0.14f))
                .clickable(enabled = !isEditMode) { onNavigate(destinationForNowChip(brief.primaryAction)) }
                .padding(vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = brief.primaryAction.label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun NowCardFourByOne(
    brief: ServiceNowBrief,
    accent: Color,
    isEditMode: Boolean,
    onNavigate: (Destination) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPill(text = brief.badge, color = accent)
                NexioText(
                    text = brief.headline,
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            NexioText(
                text = brief.detail,
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 11.5.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        QuickActionPill(
            text = brief.primaryAction.label,
            color = accent,
            enabled = !isEditMode,
            onClick = { onNavigate(destinationForNowChip(brief.primaryAction)) },
        )
    }
}

@Composable
private fun NowCardFourByTwo(
    brief: ServiceNowBrief,
    accent: Color,
    isEditMode: Boolean,
    onNavigate: (Destination) -> Unit,
) {
    val actionShape = remember { ContinuousRoundedRectangle(12.dp) }
    val subtleBg = NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 15.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // 顶栏：此刻状态徽标 + 顺路快递角标
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                NexioText(
                    text = stringResource(R.string.service_now_card_title),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                StatusPill(text = brief.badge, color = accent)
            }
            if (brief.expressPendingCount > 0 && brief.tone != NowBriefTone.EXPRESS) {
                StatusPill(
                    text = stringResource(R.string.service_express_pending_badge, brief.expressPendingCount),
                    color = BentoExpressAmber,
                    modifier = Modifier.clickable(enabled = !isEditMode) {
                        onNavigate(Destination.ExpressDelivery)
                    },
                )
            }
        }

        // 中部主文案
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            NexioText(
                text = brief.headline,
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            NexioText(
                text = brief.secondaryHint ?: brief.detail,
                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                fontSize = 12.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 底部双快捷行动按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(actionShape)
                    .background(accent.copy(alpha = 0.15f))
                    .clickable(enabled = !isEditMode) { onNavigate(destinationForNowChip(brief.primaryAction)) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = brief.primaryAction.label,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1,
                )
            }
            val secondary = brief.secondaryAction
            if (secondary != null) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(actionShape)
                        .background(subtleBg)
                        .clickable(enabled = !isEditMode) { onNavigate(destinationForNowChip(secondary)) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = secondary.label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
