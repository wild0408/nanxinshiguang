package com.wild0408.nanxinshiguang.feature.sevenma.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ExpandMore
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOrderRecord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRidingCard
import com.wild0408.nanxinshiguang.feature.sevenma.data.shouldShowOrdersPlaceholder
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.credit_card_24px
import com.wild0408.nanxinshiguang.uishared.resources.list_alt_24px
import com.wild0408.nanxinshiguang.uishared.resources.pedal_bike_24px
import com.wild0408.nanxinshiguang.uishared.resources.service_action_retry
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_car_number_prefix
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_card_default_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_card_expire_format
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_card_status_active
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_card_status_expired
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_cards_expired_hide
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_cards_expired_toggle
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_order_card_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_order_default_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_order_recharge_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_order_status_completed
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_order_status_unpaid
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_order_tab_card
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_order_tab_recharge
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_order_tab_riding
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_orders_empty
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_orders_empty_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_orders_load_more
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_section_my_cards
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_section_orders
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_status_riding
import com.wild0408.nanxinshiguang.uishared.resources.status_loading
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

private val ZeroRemainingCardRegex = Regex("""\b0\b|剩余\s*0\s*[次天]""")

fun isSevenMaCardExpired(card: SevenMaRidingCard): Boolean {
    val status = card.statusText.trim()
    if (status.contains("过期") ||
        status.contains("過期") ||
        status.contains("用完") ||
        status.contains("失效") ||
        status.contains("Expired", ignoreCase = true)
    ) {
        return true
    }
    val remain = card.remainTimes.trim()
    return remain == "0" || ZeroRemainingCardRegex.containsMatchIn(remain)
}

@Composable
internal fun SevenMaRidingPassesSection(cards: List<SevenMaRidingCard>) {
    if (cards.isEmpty()) return

    val activeCards = remember(cards) { cards.filterNot(::isSevenMaCardExpired) }
    val expiredCards = remember(cards) { cards.filter(::isSevenMaCardExpired) }
    var showExpired by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SmallTitle(text = stringResource(Res.string.sevenma_section_my_cards))

        activeCards.forEach { card ->
            SevenMaActivePassCard(card = card)
        }

        if (expiredCards.isNotEmpty()) {
            val chevronRotation by animateFloatAsState(
                targetValue = if (showExpired) 180f else 0f,
                label = "sevenMaExpiredChevron",
            )
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showExpired = !showExpired }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = stringResource(
                                if (showExpired) {
                                    Res.string.sevenma_cards_expired_hide
                                } else {
                                    Res.string.sevenma_cards_expired_toggle
                                },
                                expiredCards.size,
                            ),
                            style = NexioTheme.textStyles.body2,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        NexioIcon(
                            imageVector = NexioIcons.ExpandMore,
                            contentDescription = null,
                            tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(chevronRotation),
                        )
                    }

                    AnimatedVisibility(
                        visible = showExpired,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            expiredCards.forEach { card ->
                                SevenMaListDivider()
                                SevenMaExpiredPassRow(card = card)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SevenMaActivePassCard(card: SevenMaRidingCard) {
    val cardShape = remember { ContinuousRoundedRectangle(16.dp) }
    val activeStatus = card.statusText.ifBlank {
        stringResource(Res.string.sevenma_card_status_active)
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(SevenMaBlue.copy(alpha = 0.06f))
                .border(1.dp, SevenMaBlue.copy(alpha = 0.16f), cardShape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = card.title.ifBlank { stringResource(Res.string.sevenma_card_default_title) },
                    modifier = Modifier.weight(1f),
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(8.dp))
                SevenMaBadgePill(
                    text = activeStatus,
                    color = SevenMaGreen,
                )
            }

            if (card.expireTime.isNotBlank() || card.remainTimes.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = if (card.expireTime.isNotBlank()) {
                            stringResource(Res.string.sevenma_card_expire_format, card.expireTime)
                        } else {
                            ""
                        },
                        modifier = Modifier.weight(1f),
                        style = NexioTheme.textStyles.footnote1.copy(
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (card.remainTimes.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        NexioText(
                            text = card.remainTimes,
                            style = NexioTheme.textStyles.title4.copy(
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            fontWeight = FontWeight.Bold,
                            color = SevenMaBlue,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SevenMaExpiredPassRow(card: SevenMaRidingCard) {
    val badgeText = card.statusText.trim().takeIf {
        it.contains("过期") ||
            it.contains("過期") ||
            it.contains("用完") ||
            it.contains("失效") ||
            it.contains("Expired", ignoreCase = true)
    } ?: stringResource(Res.string.sevenma_card_status_expired)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            NexioText(
                text = card.title.ifBlank { stringResource(Res.string.sevenma_card_default_title) },
                style = NexioTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (card.expireTime.isNotBlank()) {
                NexioText(
                    text = stringResource(Res.string.sevenma_card_expire_format, card.expireTime),
                    style = NexioTheme.textStyles.footnote2.copy(
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.72f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        SevenMaBadgePill(
            text = badgeText,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

internal fun LazyListScope.sevenMaOrderHistorySection(
    overviewState: SevenMaOverviewState,
    onSelectOrderType: (Int) -> Unit,
    onLoadMoreOrders: () -> Unit,
    onUnpaidOrderClick: (SevenMaOrderRecord) -> Unit,
) {
    val activeType = overviewState.selectedOrderType
    item(key = "sevenma_order_history") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SmallTitle(text = stringResource(Res.string.sevenma_section_orders))
            SevenMaOrderTypeFilterRow(selectedType = activeType, onSelect = onSelectOrderType)
        }
    }
    when {
        overviewState.shouldShowOrdersPlaceholder() -> item(key = "sevenma_orders_loading") {
            NexioSkeletonListCard(rows = 3)
        }
        overviewState.orders.isNotEmpty() -> items(
            items = overviewState.orders,
            key = { "order_${it.orderId}_${it.orderSn}_${it.createdAt}" },
        ) { record ->
            Card(modifier = Modifier.fillMaxWidth()) {
                SevenMaOrderHistoryRow(
                    record = record,
                    selectedTab = activeType,
                    onUnpaidClick = { onUnpaidOrderClick(record) },
                )
            }
        }
        overviewState.ordersErrorMessage == null -> item(key = "sevenma_orders_empty") {
            SevenMaOrdersEmptyCard()
        }
    }

    val error = overviewState.ordersErrorMessage
    if (!overviewState.verificationRequired && (overviewState.ordersHasMore || error != null)) {
        item(key = "sevenma_order_pagination") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (error != null) NexioText(text = error)
                NexioTextButton(
                    text = stringResource(
                        when {
                            overviewState.isLoadingOrders -> Res.string.status_loading
                            error != null -> Res.string.service_action_retry
                            else -> Res.string.sevenma_orders_load_more
                        },
                    ),
                    onClick = if (overviewState.ordersHasMore) onLoadMoreOrders else {
                        { onSelectOrderType(activeType) }
                    },
                    enabled = !overviewState.isLoadingOrders,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SevenMaOrderTypeFilterRow(
    selectedType: Int,
    onSelect: (Int) -> Unit,
) {
    val options = listOf(
        1 to stringResource(Res.string.sevenma_order_tab_riding),
        2 to stringResource(Res.string.sevenma_order_tab_card),
        3 to stringResource(Res.string.sevenma_order_tab_recharge),
    )
    NexioSegmentedControl(
        options = options.map { (_, label) -> NexioSegmentedOption(label = label) },
        selectedIndex = options.indexOfFirst { it.first == selectedType }.coerceAtLeast(0),
        onSelect = { idx -> options.getOrNull(idx)?.first?.let(onSelect) },
        selectedTextColor = NexioTheme.colorScheme.primary,
    )
}

@Composable
private fun SevenMaOrdersEmptyCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(ContinuousRoundedRectangle(12.dp))
                    .background(NexioTheme.colorScheme.onSurface.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center,
            ) {
                NexioIcon(
                    imageVector = vectorResource(Res.drawable.list_alt_24px),
                    contentDescription = null,
                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(20.dp),
                )
            }
            NexioText(
                text = stringResource(Res.string.sevenma_orders_empty),
                style = NexioTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = NexioTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            NexioText(
                text = stringResource(Res.string.sevenma_orders_empty_subtitle),
                style = NexioTheme.textStyles.footnote2,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

fun isSevenMaOrderUnpaid(record: SevenMaOrderRecord, activeOrderType: Int): Boolean {
    val effectiveType = record.orderType.takeIf { it in 1..3 } ?: activeOrderType
    return when (effectiveType) {
        1 -> record.orderState == 30 && record.paymentName.isBlank()
        2 -> record.orderState == 10 && record.paymentName.isBlank()
        3 -> record.orderState == 10 && record.paymentName.isBlank()
        else -> false
    }
}

fun isSevenMaOrderRiding(record: SevenMaOrderRecord, activeOrderType: Int): Boolean {
    val effectiveType = record.orderType.takeIf { it in 1..3 } ?: activeOrderType
    return effectiveType == 1 && record.orderState == 10
}

@Composable
private fun SevenMaOrderHistoryRow(
    record: SevenMaOrderRecord,
    selectedTab: Int,
    onUnpaidClick: () -> Unit,
) {
    val isUnpaid = isSevenMaOrderUnpaid(record, selectedTab)
    val isRiding = isSevenMaOrderRiding(record, selectedTab)
    val statusText = when {
        isUnpaid -> stringResource(Res.string.sevenma_order_status_unpaid)
        isRiding -> stringResource(Res.string.sevenma_status_riding)
        else -> stringResource(Res.string.sevenma_order_status_completed)
    }
    val statusColor = when {
        isUnpaid -> SevenMaRed
        isRiding -> SevenMaGreen
        else -> SevenMaGreen
    }

    val (iconRes, iconTint) = when (selectedTab) {
        2 -> Res.drawable.credit_card_24px to SevenMaGreen
        3 -> Res.drawable.list_alt_24px to SevenMaAmber
        else -> Res.drawable.pedal_bike_24px to SevenMaBlue
    }

    val title = when {
        record.carNumber.isNotBlank() ->
            stringResource(Res.string.sevenma_car_number_prefix, record.carNumber)
        selectedTab == 2 -> stringResource(Res.string.sevenma_order_card_title)
        selectedTab == 3 -> stringResource(Res.string.sevenma_order_recharge_title)
        record.orderSn.isNotBlank() -> record.orderSn
        else -> stringResource(Res.string.sevenma_order_default_title)
    }

    val timestamp = record.createdAt.ifBlank { record.carStartTime }
    val subtitle = listOfNotNull(
        timestamp.takeIf { it.isNotBlank() },
        record.paymentName.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isUnpaid) {
                    Modifier.clickable(onClick = onUnpaidClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(ContinuousRoundedRectangle(10.dp))
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            NexioIcon(
                imageVector = vectorResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.body1.copy(
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                NexioText(
                    text = subtitle,
                    style = NexioTheme.textStyles.footnote1.copy(
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NexioText(
                text = "¥${record.orderAmount}",
                style = NexioTheme.textStyles.body1.copy(
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                fontWeight = FontWeight.Bold,
                color = if (isUnpaid) SevenMaRed else NexioTheme.colorScheme.onSurface,
            )
            SevenMaBadgePill(
                text = statusText,
                color = statusColor,
            )
        }
    }
}

@Composable
private fun SevenMaListDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(NexioTheme.colorScheme.outline.copy(alpha = 0.14f)),
    )
}
