package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.feature.booking.data.BookingMineItem
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable

// ---------------------------------------------------------------------------
// 待使用快捷亮码横幅 & 我的预约 Tab
// ---------------------------------------------------------------------------

@Composable
internal fun PendingBookingQuickBanner(
    item: BookingMineItem,
    extraCount: Int,
    onOpenDetail: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.98f, onClick = onOpenDetail),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BookingGreen.copy(alpha = 0.10f))
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(BookingGreen),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NexioText(
                    text = buildString {
                        append("待使用 · ")
                        append(item.eventName)
                        if (extraCount > 0) append(" 等 ${extraCount + 1} 条")
                    },
                    style = NexioTheme.textStyles.body2.copy(
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val info = listOf(item.displayResourceSummary, item.displayTimeSummary)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (info.isNotBlank()) {
                    NexioText(
                        text = info,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(BookingGreen)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
            ) {
                NexioText(
                    text = "出示签到码",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
        }
    }
}

internal fun LazyListScope.myBookingsItems(
    uiState: CampusBookingUiState,
    onSelectFilter: (MyBookingFilter) -> Unit,
    onItemClick: (BookingMineItem) -> Unit,
    onRetry: () -> Unit,
) {
    item(key = "my_bookings_filters") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MyBookingFilter.entries.forEach { filter ->
                BookingFilterPill(
                    text = filter.label,
                    selected = uiState.myBookingFilter == filter,
                    onClick = { onSelectFilter(filter) },
                )
            }
        }
    }

    if (uiState.myBookingsLoading && !uiState.myBookingsLoaded) {
        item(key = "my_bookings_loading") {
            NexioSkeletonListCard(rows = 4)
        }
        return
    }

    if (!uiState.myBookingsError.isNullOrBlank()) {
        item(key = "my_bookings_error") {
            ErrorRetryCard(
                message = uiState.myBookingsError,
                onRetry = onRetry,
            )
        }
    }

    val list = uiState.filteredMyBookings
    if (list.isEmpty()) {
        item(key = "my_bookings_empty") {
            StatusInfoCard(
                title = "暂无预约记录",
                subtitle = if (uiState.myBookingFilter == MyBookingFilter.ALL) {
                    "在「场馆预约」中选好时间与空余场地即可一键提交预约"
                } else {
                    "当前筛选条件下没有记录，可切换「全部」查看"
                },
            )
        }
    } else {
        items(list, key = { it.id }) { item ->
            MyBookingCard(
                item = item,
                onClick = { onItemClick(item) },
            )
        }
    }
}

@Composable
private fun MyBookingCard(
    item: BookingMineItem,
    onClick: () -> Unit,
) {
    val badgeBg = when {
        item.isPendingUse -> BookingGreen.copy(alpha = 0.14f)
        item.isCancelledOrFinished -> NexioTheme.colorScheme.secondaryContainer
        else -> NexioTheme.colorScheme.primary.copy(alpha = 0.12f)
    }
    val badgeFg = when {
        item.isPendingUse -> BookingGreen
        item.isCancelledOrFinished -> NexioTheme.colorScheme.onSurfaceVariantSummary
        else -> NexioTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = item.eventName,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = item.statusDesc,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = badgeFg,
                    )
                }
            }

            if (item.displayTimeSummary.isNotBlank()) {
                NexioText(
                    text = item.displayTimeSummary,
                    style = NexioTheme.textStyles.body2.copy(
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = listOfNotNull(
                        item.displayResourceSummary.takeIf { it.isNotBlank() },
                        item.bookCode.takeIf { it.isNotBlank() }?.let { "码 $it" },
                    ).joinToString(" · "),
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.isPendingUse) {
                    NexioText(
                        text = "亮码 / 取消 ›",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
