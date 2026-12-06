package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.feature.booking.data.BookingMineItem
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenueAvailabilityPreview
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenuePreset
import com.wild0408.nanxinshiguang.feature.booking.data.CampusBookingCatalog
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import org.koin.compose.viewmodel.koinViewModel
import java.time.DayOfWeek
import java.time.LocalDate

internal val BookingGreen = Color(0xFF2E9E5B)
internal val BookingAmber = Color(0xFFD9822B)

@Composable
fun CampusBookingScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CampusBookingViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(Unit) {
        viewModel.syncBindingState()
    }

    val isViewingVenueDetail =
        uiState.activeTab == CampusBookingTab.VENUES && uiState.selectedVenue != null

    BackHandler(enabled = isViewingVenueDetail) {
        viewModel.closeVenue()
    }

    val pageTitle = if (isViewingVenueDetail) {
        uiState.selectedVenue?.name.orEmpty().ifBlank { "场馆预约" }
    } else {
        "场馆预约"
    }

    DocumentPageScaffold(
        title = pageTitle,
        onBack = {
            if (isViewingVenueDetail) viewModel.closeVenue() else onBack()
        },
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    viewModel.refreshCurrentView()
                },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = "刷新",
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        val isRefreshing = when {
            uiState.activeTab == CampusBookingTab.MY_BOOKINGS -> uiState.myBookingsLoading
            isViewingVenueDetail -> uiState.venueLoading || uiState.venueDayLoading
            else -> uiState.venueLoading || uiState.myBookingsLoading
        }
        NexioPullRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = viewModel::refreshCurrentView,
            indicatorTopPadding = paddingValues.calculateTopPadding(),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            if (!isViewingVenueDetail) {
                item(key = "booking_tab_switcher") {
                    BookingTabSwitcher(
                        activeTab = uiState.activeTab,
                        pendingCount = uiState.pendingBookings.size,
                        onSelectTab = viewModel::selectTab,
                    )
                }
            }

            if (!uiState.portalBound) {
                item(key = "booking_unbound_card") {
                    UnboundPortalCard(
                        onBind = { onNavigate(Destination.PortalBind) },
                    )
                }
            } else {
                when (uiState.activeTab) {
                    CampusBookingTab.VENUES -> {
                        if (isViewingVenueDetail) {
                            venueDetailItems(
                                uiState = uiState,
                                onSelectDate = viewModel::selectDate,
                                onSelectViewMode = viewModel::selectViewMode,
                                onSelectPeriod = viewModel::selectPeriod,
                                onToggleShowUnavailable = viewModel::toggleShowUnavailableSlots,
                                onOpenRulesSheet = viewModel::openRulesSheet,
                                onSlotClick = viewModel::openConfirmSheet,
                                onRetry = viewModel::refreshCurrentView,
                            )
                        } else {
                            venueCatalogItems(
                                uiState = uiState,
                                onSelectVenue = viewModel::openVenue,
                                onOpenPendingDetail = viewModel::openMineDetail,
                                onToggleSecondaryCampus = viewModel::toggleSecondaryCampus,
                            )
                        }
                    }

                    CampusBookingTab.MY_BOOKINGS -> {
                        myBookingsItems(
                            uiState = uiState,
                            onSelectFilter = viewModel::selectMyBookingFilter,
                            onItemClick = viewModel::openMineDetail,
                            onRetry = { viewModel.loadMyBookings() },
                        )
                    }
                }
            }
        }
        }
    }

    VenueRulesBottomSheet(
        viewModel = viewModel,
        onDismiss = viewModel::dismissRulesSheet,
    )

    BookingConfirmBottomSheet(
        viewModel = viewModel,
        onDismiss = viewModel::dismissConfirmSheet,
        onConfirm = viewModel::submitBooking,
    )

    BookingMineDetailBottomSheet(
        viewModel = viewModel,
        onDismiss = viewModel::dismissMineDetail,
        onRequestCancel = viewModel::requestCancelBooking,
    )
}

@Composable
private fun BookingTabSwitcher(
    activeTab: CampusBookingTab,
    pendingCount: Int,
    onSelectTab: (CampusBookingTab) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CampusBookingTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val bg by animateColorAsState(
                    targetValue = if (selected) NexioTheme.colorScheme.primary else Color.Transparent,
                    label = "bookingTabBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) NexioTheme.colorScheme.onPrimary
                    else NexioTheme.colorScheme.onSurfaceVariantSummary,
                    label = "bookingTabFg",
                )
                val label = if (tab == CampusBookingTab.MY_BOOKINGS && pendingCount > 0) {
                    "${tab.label} ($pendingCount)"
                } else {
                    tab.label
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = label,
                        style = NexioTheme.textStyles.body2.copy(
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                    )
                }
            }
        }
    }
}

@Composable
private fun UnboundPortalCard(onBind: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = "请先绑定南信大统一门户",
                style = NexioTheme.textStyles.title4,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.onSurface,
            )
            NexioText(
                text = "场馆与空间预约通过统一身份认证直连校园预约平台，无需连接校园 VPN，绑定后即可实时查看空余时段、快速预约与亮码签到。",
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioTextButton(
                text = "前往绑定统一门户",
                onClick = onBind,
                primary = true,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 首页：待使用快捷亮码 + 固定顺序主校区场馆（带实时余量）+ 折叠金牛湖校区
// ---------------------------------------------------------------------------

private fun LazyListScope.venueCatalogItems(
    uiState: CampusBookingUiState,
    onSelectVenue: (BookingVenuePreset) -> Unit,
    onOpenPendingDetail: (BookingMineItem) -> Unit,
    onToggleSecondaryCampus: () -> Unit,
) {
    val firstPending = uiState.pendingBookings.firstOrNull()
    if (firstPending != null) {
        item(key = "pending_quick_qr_banner") {
            PendingBookingQuickBanner(
                item = firstPending,
                extraCount = (uiState.pendingBookings.size - 1).coerceAtLeast(0),
                onOpenDetail = { onOpenPendingDetail(firstPending) },
            )
        }
    }

    val primaryCategories = CampusBookingCatalog.categories.filterNot { it.collapsedByDefault }
    val secondaryCategories = CampusBookingCatalog.categories.filter { it.collapsedByDefault }

    primaryCategories.forEach { category ->
        item(key = "cat_header_${category.id}") {
            SmallTitle(text = category.title)
        }
        items(category.venues, key = { "${category.id}_${it.eventId}" }) { venue ->
            VenueCatalogCard(
                venue = venue,
                preview = uiState.venuePreviews[venue.eventId],
                onClick = { onSelectVenue(venue) },
            )
        }
    }

    // 金牛湖校区默认折叠在底部，需要时一键展开
    secondaryCategories.forEach { category ->
        item(key = "secondary_toggle_${category.id}") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .pressSpringClickable(pressedScale = 0.985f, onClick = onToggleSecondaryCampus),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = "${category.title}（${category.venues.size}）",
                            style = NexioTheme.textStyles.body2.copy(
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = if (uiState.secondaryCampusExpanded) "点击收起" else "主校区以外场馆，点击展开查看",
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    NexioText(
                        text = if (uiState.secondaryCampusExpanded) "收起 ▲" else "展开 ▼",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.primary,
                    )
                }
            }
        }
        if (uiState.secondaryCampusExpanded) {
            items(category.venues, key = { "sec_${it.eventId}" }) { venue ->
                VenueCatalogCard(
                    venue = venue,
                    preview = uiState.venuePreviews[venue.eventId],
                    onClick = { onSelectVenue(venue) },
                )
            }
        }
    }
}

@Composable
private fun VenueCatalogCard(
    venue: BookingVenuePreset,
    preview: BookingVenueAvailabilityPreview?,
    onClick: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val previewBadge = preview?.badgeText.orEmpty()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    NexioText(
                        text = venue.name,
                        style = NexioTheme.textStyles.body1,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (venue.badge.isNotBlank()) {
                        val tagBg = if (venue.badge.contains("审核")) BookingAmber.copy(alpha = 0.14f)
                        else NexioTheme.colorScheme.secondaryContainer
                        val tagFg = if (venue.badge.contains("审核")) BookingAmber
                        else NexioTheme.colorScheme.onSurfaceVariantSummary
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(tagBg)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            NexioText(
                                text = venue.badge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = tagFg,
                            )
                        }
                    }
                }
                if (venue.subtitle.isNotBlank()) {
                    NexioText(
                        text = venue.subtitle,
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (previewBadge.isNotBlank()) {
                val (pBg, pFg) = when {
                    preview?.hasImmediateAvailability == true -> BookingGreen.copy(alpha = 0.14f) to BookingGreen
                    preview?.hasNextDayAvailability == true -> primary.copy(alpha = 0.13f) to primary
                    else -> NexioTheme.colorScheme.secondaryContainer to NexioTheme.colorScheme.onSurfaceVariantSummary
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(pBg)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    NexioText(
                        text = previewBadge,
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = pFg,
                    )
                }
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

// ---------------------------------------------------------------------------
// 通用共享基础组件与日期格式化工具
// ---------------------------------------------------------------------------

@Composable
internal fun BookingFilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
        else NexioTheme.colorScheme.secondaryContainer,
        label = "bookingPillBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.primary
        else NexioTheme.colorScheme.onSurfaceVariantSummary,
        label = "bookingPillFg",
    )
    Box(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = fg,
        )
    }
}

@Composable
internal fun StatusInfoCard(
    title: String,
    subtitle: String,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NexioText(
                text = title,
                style = NexioTheme.textStyles.body1,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.onSurface,
            )
            NexioText(
                text = subtitle,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
internal fun ErrorRetryCard(
    message: String,
    onRetry: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NexioText(
                text = message,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.error,
            )
            NexioTextButton(
                text = "重试",
                onClick = onRetry,
            )
        }
    }
}

internal fun splitDateLabel(date: String): Pair<String, String> = runCatching {
    val parsed = LocalDate.parse(date)
    val today = LocalDate.now()
    val dayLabel = when (parsed) {
        today -> "今天"
        today.plusDays(1) -> "明天"
        today.plusDays(2) -> "后天"
        else -> when (parsed.dayOfWeek) {
            DayOfWeek.MONDAY -> "周一"
            DayOfWeek.TUESDAY -> "周二"
            DayOfWeek.WEDNESDAY -> "周三"
            DayOfWeek.THURSDAY -> "周四"
            DayOfWeek.FRIDAY -> "周五"
            DayOfWeek.SATURDAY -> "周六"
            DayOfWeek.SUNDAY -> "周日"
        }
    }
    val short = "%02d-%02d".format(parsed.monthValue, parsed.dayOfMonth)
    short to dayLabel
}.getOrElse { date to "日期" }

internal fun formatDateDisplay(date: String): String {
    val (_, dayLabel) = splitDateLabel(date)
    return if (dayLabel == "日期") date else "$date（$dayLabel）"
}
