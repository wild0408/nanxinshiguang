package com.wild0408.nanxinshiguang.ui.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.data.booking.BookingDayPeriod
import com.wild0408.nanxinshiguang.data.booking.BookingEventDetail
import com.wild0408.nanxinshiguang.data.booking.BookingMineItem
import com.wild0408.nanxinshiguang.data.booking.BookingQrCodeRecord
import com.wild0408.nanxinshiguang.data.booking.BookingResourceSlots
import com.wild0408.nanxinshiguang.data.booking.BookingSlotSelection
import com.wild0408.nanxinshiguang.data.booking.BookingSpaceResource
import com.wild0408.nanxinshiguang.data.booking.BookingTimeSlot
import com.wild0408.nanxinshiguang.data.booking.BookingTimeSlotGroup
import com.wild0408.nanxinshiguang.data.booking.BookingVenueAvailabilityPreview
import com.wild0408.nanxinshiguang.data.booking.BookingVenuePreset
import com.wild0408.nanxinshiguang.data.booking.BookingVenueSnapshot
import com.wild0408.nanxinshiguang.data.booking.CampusBookingAggregator
import com.wild0408.nanxinshiguang.data.booking.CampusBookingCatalog
import com.wild0408.nanxinshiguang.data.booking.VenueViewMode
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.portal.AnimatedCheckmarkBadge
import com.wild0408.nanxinshiguang.ui.viewmodel.service.CampusBookingTab
import com.wild0408.nanxinshiguang.ui.viewmodel.service.CampusBookingUiState
import com.wild0408.nanxinshiguang.ui.viewmodel.service.CampusBookingViewModel
import com.wild0408.nanxinshiguang.ui.viewmodel.service.MyBookingFilter
import kotlinx.coroutines.delay
import org.koin.compose.viewmodel.koinViewModel
import java.time.DayOfWeek
import java.time.LocalDate

private val BookingGreen = Color(0xFF2E9E5B)
private val BookingAmber = Color(0xFFD9822B)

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
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = label,
                        style = NexioTheme.textStyles.body2,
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
                            style = NexioTheme.textStyles.body2,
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
private fun PendingBookingQuickBanner(
    item: BookingMineItem,
    extraCount: Int,
    onOpenDetail: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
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
                    style = NexioTheme.textStyles.body2,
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
                        fontSize = 12.sp,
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
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pFg,
                    )
                }
            }

            Icon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 场馆详情页：日期条贴顶 → 单行规则条 → 时段/视角筛选 → 空余时段优先展示
// ---------------------------------------------------------------------------

private fun LazyListScope.venueDetailItems(
    uiState: CampusBookingUiState,
    onSelectDate: (String) -> Unit,
    onSelectViewMode: (VenueViewMode) -> Unit,
    onSelectPeriod: (BookingDayPeriod) -> Unit,
    onToggleShowUnavailable: () -> Unit,
    onOpenRulesSheet: () -> Unit,
    onSlotClick: (BookingSlotSelection) -> Unit,
    onRetry: () -> Unit,
) {
    if (uiState.venueLoading) {
        item(key = "venue_loading") {
            StatusInfoCard(
                title = "正在加载实时余量…",
                subtitle = "正在拉取开放日期与各时段空余场地",
            )
        }
        return
    }

    if (!uiState.venueError.isNullOrBlank() && uiState.venueSnapshot == null) {
        item(key = "venue_error") {
            ErrorRetryCard(
                message = uiState.venueError,
                onRetry = onRetry,
            )
        }
        return
    }

    val snapshot = uiState.venueSnapshot ?: return
    val detail = snapshot.detail

    // 1. 日期切换条直接贴顶（用户第一时间选日期、看余量）
    if (snapshot.visibleDates.isNotEmpty()) {
        item(key = "venue_date_strip") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(snapshot.visibleDates, key = { it }) { date ->
                    DateChip(
                        date = date,
                        selected = snapshot.selectedDate == date,
                        availableCount = uiState.dayAvailableCounts[date],
                        onClick = { onSelectDate(date) },
                    )
                }
            }
        }
    }

    // 2. 紧凑单行规则与须知条（释放首屏空间，点开看完整内容）
    item(key = "venue_compact_rules_strip") {
        CompactRulesStrip(
            summary = snapshot.compactRuleSummary,
            canDirectBook = detail.canDirectBook,
            onClick = onOpenRulesSheet,
        )
    }

    // 3. 仅在受限时展示紧凑提醒
    detail.restrictionNotice?.let { notice ->
        item(key = "venue_restriction_notice") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BookingAmber.copy(alpha = 0.12f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    NexioText(
                        text = notice,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = BookingAmber,
                    )
                }
            }
        }
    }

    if (!uiState.venueError.isNullOrBlank()) {
        item(key = "venue_day_error") {
            ErrorRetryCard(
                message = uiState.venueError,
                onRetry = onRetry,
            )
        }
    }

    if (uiState.venueDayLoading) {
        item(key = "venue_day_loading") {
            StatusInfoCard(
                title = "正在刷新当天空余时段…",
                subtitle = "请稍候",
            )
        }
        return
    }

    val dayData = snapshot.dayData
    if (dayData == null) {
        item(key = "venue_no_dates") {
            StatusInfoCard(
                title = "当前暂无开放预约日期",
                subtitle = "该场馆可能暂未放号或休馆中，可稍后刷新查看",
            )
        }
        return
    }

    // 4. 若当日 0 余量且有下一天，主动展示一键跳到下一天引导卡
    val nextDate = snapshot.visibleDates.firstOrNull { it != snapshot.selectedDate }
    if (dayData.totalAvailableCount == 0 && !nextDate.isNullOrBlank()) {
        val nextCount = uiState.dayAvailableCounts[nextDate]
        item(key = "next_day_shortcut") {
            NextDayShortcutBanner(
                currentDate = dayData.date,
                nextDate = nextDate,
                nextAvailableCount = nextCount,
                onSwitchToNext = { onSelectDate(nextDate) },
            )
        }
    }

    if (dayData.bookWay == 1) {
        // 空间预约：同样优先按时段过滤 + 有空余排最前
        val sortedSpaces = CampusBookingAggregator.sortSpacesByAvailability(
            spaces = dayData.spaceResources,
            period = uiState.selectedPeriod,
        )
        item(key = "space_period_bar") {
            PeriodFilterBar(
                selectedPeriod = uiState.selectedPeriod,
                availableSummary = "可约 ${dayData.totalAvailableCount} 时段",
                onSelectPeriod = onSelectPeriod,
            )
        }
        if (sortedSpaces.isEmpty()) {
            item(key = "space_empty") {
                StatusInfoCard(
                    title = "当天暂无可用空间",
                    subtitle = "可切换上方日期查看其他开放日",
                )
            }
        } else {
            items(sortedSpaces, key = { it.id }) { space ->
                SpaceResourceCard(
                    space = space,
                    detail = detail,
                    selectedDate = dayData.date,
                    selectedPeriod = uiState.selectedPeriod,
                    onSlotClick = onSlotClick,
                )
            }
        }
        return
    }

    // 5. 体育/球类场馆（bookWay == 2）：默认「按时段看空场」，一键切换「按场地看」
    val allCourts = dayData.courtResources
    if (allCourts.isEmpty()) {
        item(key = "court_empty") {
            StatusInfoCard(
                title = "当天暂无开放时段",
                subtitle = "可能尚未到放号时间或当日休馆，可切换上方日期查看",
            )
        }
        return
    }

    item(key = "venue_controls_bar") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ViewModeToggle(
                    mode = uiState.venueViewMode,
                    onSelectMode = onSelectViewMode,
                )
                val countColor = if (dayData.totalAvailableCount > 0) BookingGreen
                else NexioTheme.colorScheme.onSurfaceVariantSummary
                NexioText(
                    text = if (dayData.totalAvailableCount > 0) "共 ${dayData.totalAvailableCount} 个空余" else "当日已满",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = countColor,
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(BookingDayPeriod.entries, key = { it.name }) { period ->
                    FilterPill(
                        text = period.label,
                        selected = uiState.selectedPeriod == period,
                        onClick = { onSelectPeriod(period) },
                    )
                }
            }
        }
    }

    when (uiState.venueViewMode) {
        VenueViewMode.BY_TIME -> {
            val allGroups = CampusBookingAggregator.groupByTimeSlot(allCourts)
            val periodGroups = if (uiState.selectedPeriod == BookingDayPeriod.ALL) {
                allGroups
            } else {
                allGroups.filter { it.period == uiState.selectedPeriod }
            }
            val availableGroups = periodGroups.filter { it.hasAvailable }
            val unavailableGroups = periodGroups.filterNot { it.hasAvailable }

            if (availableGroups.isEmpty()) {
                item(key = "time_no_available") {
                    StatusInfoCard(
                        title = if (uiState.selectedPeriod == BookingDayPeriod.ALL) "当天暂无空余时段"
                        else "${uiState.selectedPeriod.label}暂无空余时段",
                        subtitle = if (uiState.selectedPeriod != BookingDayPeriod.ALL) {
                            "可切回「全部」或切换日期查看其他可约时段"
                        } else {
                            "可展开下方已过/已约满时段确认，或切换上方日期查看"
                        },
                    )
                }
            } else {
                items(availableGroups, key = { "${dayData.date}_avail_${it.slotKey}" }) { group ->
                    TimeSlotGroupCard(
                        group = group,
                        detail = detail,
                        selectedDate = dayData.date,
                        onSlotClick = onSlotClick,
                    )
                }
            }

            if (unavailableGroups.isNotEmpty()) {
                item(key = "toggle_unavailable_slots") {
                    UnavailableCollapseBar(
                        expanded = uiState.showUnavailableSlots,
                        label = "已过 / 已约满时段（${unavailableGroups.size} 个）",
                        onClick = onToggleShowUnavailable,
                    )
                }
                if (uiState.showUnavailableSlots) {
                    item(key = "unavailable_slots_grid") {
                        UnavailableSlotGroupsCard(groups = unavailableGroups)
                    }
                }
            }
        }

        VenueViewMode.BY_COURT -> {
            val sortedCourts = CampusBookingAggregator.sortCourtsByAvailability(allCourts)
            val availableCourts = sortedCourts.filter { court ->
                CampusBookingAggregator.filterSlotsByPeriod(court.slots, uiState.selectedPeriod)
                    .any { it.isAvailable }
            }
            val unavailableCourts = sortedCourts.filterNot { court ->
                CampusBookingAggregator.filterSlotsByPeriod(court.slots, uiState.selectedPeriod)
                    .any { it.isAvailable }
            }

            if (availableCourts.isEmpty()) {
                item(key = "court_no_available") {
                    StatusInfoCard(
                        title = if (uiState.selectedPeriod == BookingDayPeriod.ALL) "当天暂无空余场地"
                        else "${uiState.selectedPeriod.label}暂无空余场地",
                        subtitle = "可切回「全部」或切换上方日期查看",
                    )
                }
            } else {
                items(availableCourts, key = { "${dayData.date}_court_${it.id}" }) { court ->
                    CourtSlotsCard(
                        court = court,
                        detail = detail,
                        selectedDate = dayData.date,
                        selectedPeriod = uiState.selectedPeriod,
                        onlyAvailableSlots = !uiState.showUnavailableSlots,
                        onSlotClick = onSlotClick,
                    )
                }
            }

            if (unavailableCourts.isNotEmpty()) {
                item(key = "toggle_unavailable_courts") {
                    UnavailableCollapseBar(
                        expanded = uiState.showUnavailableSlots,
                        label = "无空余场地（${unavailableCourts.size} 片）",
                        onClick = onToggleShowUnavailable,
                    )
                }
                if (uiState.showUnavailableSlots) {
                    items(unavailableCourts, key = { "${dayData.date}_full_${it.id}" }) { court ->
                        CourtSlotsCard(
                            court = court,
                            detail = detail,
                            selectedDate = dayData.date,
                            selectedPeriod = uiState.selectedPeriod,
                            onlyAvailableSlots = false,
                            onSlotClick = onSlotClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRulesStrip(
    summary: String,
    canDirectBook: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.985f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (canDirectBook) BookingGreen else BookingAmber),
            )
            NexioText(
                text = summary,
                modifier = Modifier.weight(1f),
                fontSize = 12.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            NexioText(
                text = "规则与须知",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = NexioTheme.colorScheme.primary,
            )
            Icon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = NexioTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun NextDayShortcutBanner(
    currentDate: String,
    nextDate: String,
    nextAvailableCount: Int?,
    onSwitchToNext: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val (_, curLabel) = remember(currentDate) { splitDateLabel(currentDate) }
    val (_, nextLabel) = remember(nextDate) { splitDateLabel(nextDate) }
    val actionText = when {
        nextAvailableCount != null && nextAvailableCount > 0 -> "查看$nextLabel（余 $nextAvailableCount 个）"
        else -> "查看$nextLabel"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.98f, onClick = onSwitchToNext),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(primary.copy(alpha = 0.10f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = "${curLabel}已无空余场地",
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = if (nextAvailableCount != null && nextAvailableCount > 0) {
                        "${nextLabel}还有 $nextAvailableCount 个可约时段，点击直达"
                    } else {
                        "一键切换到${nextLabel}查看空余场地"
                    },
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(primary)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
            ) {
                NexioText(
                    text = actionText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}

@Composable
private fun ViewModeToggle(
    mode: VenueViewMode,
    onSelectMode: (VenueViewMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(NexioTheme.colorScheme.secondaryContainer)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        VenueViewMode.entries.forEach { item ->
            val selected = mode == item
            val bg by animateColorAsState(
                targetValue = if (selected) NexioTheme.colorScheme.surface else Color.Transparent,
                label = "viewModeBg",
            )
            val fg by animateColorAsState(
                targetValue = if (selected) NexioTheme.colorScheme.onSurface
                else NexioTheme.colorScheme.onSurfaceVariantSummary,
                label = "viewModeFg",
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(bg)
                    .clickable { onSelectMode(item) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                NexioText(
                    text = item.label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                )
            }
        }
    }
}

@Composable
private fun PeriodFilterBar(
    selectedPeriod: BookingDayPeriod,
    availableSummary: String,
    onSelectPeriod: (BookingDayPeriod) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallTitle(text = "按时段筛选")
            NexioText(
                text = availableSummary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = BookingGreen,
            )
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BookingDayPeriod.entries, key = { it.name }) { period ->
                FilterPill(
                    text = period.label,
                    selected = selectedPeriod == period,
                    onClick = { onSelectPeriod(period) },
                )
            }
        }
    }
}

/**
 * 核心卡片：以「时间段」为主角，下方直接铺开所有空余场地胶囊，点一下直接进入预约确认。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimeSlotGroupCard(
    group: BookingTimeSlotGroup,
    detail: BookingEventDetail,
    selectedDate: String,
    onSlotClick: (BookingSlotSelection) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val quickPick = group.availableCourts.firstOrNull()

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NexioText(
                        text = group.displayTimeRange,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(BookingGreen.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        NexioText(
                            text = "余 ${group.availableCount} 场",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BookingGreen,
                        )
                    }
                }

                if (detail.canDirectBook && quickPick != null && group.availableCount > 1) {
                    NexioText(
                        text = "任选一场 ›",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                onSlotClick(
                                    BookingSlotSelection(
                                        eventId = detail.id,
                                        eventName = detail.name,
                                        resourceId = quickPick.resourceId,
                                        resourceName = quickPick.resourceName,
                                        date = selectedDate,
                                        slot = quickPick.slot,
                                    ),
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                group.availableCourts.forEach { option ->
                    val pillBg = if (detail.canDirectBook) primary.copy(alpha = 0.10f)
                    else BookingGreen.copy(alpha = 0.10f)
                    val pillBorder = if (detail.canDirectBook) primary.copy(alpha = 0.34f)
                    else BookingGreen.copy(alpha = 0.30f)
                    val pillFg = if (detail.canDirectBook) primary else BookingGreen

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pillBg)
                            .border(1.dp, pillBorder, RoundedCornerShape(10.dp))
                            .then(
                                if (detail.canDirectBook) {
                                    Modifier.pressSpringClickable(pressedScale = 0.94f) {
                                        onSlotClick(
                                            BookingSlotSelection(
                                                eventId = detail.id,
                                                eventName = detail.name,
                                                resourceId = option.resourceId,
                                                resourceName = option.resourceName,
                                                date = selectedDate,
                                                slot = option.slot,
                                            ),
                                        )
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        NexioText(
                            text = option.resourceName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pillFg,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UnavailableCollapseBar(
    expanded: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NexioTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexioText(
            text = label,
            fontSize = 12.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = if (expanded) "收起 ▲" else "展开 ▼",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun UnavailableSlotGroupsCard(groups: List<BookingTimeSlotGroup>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { group ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = group.displayTimeRange,
                        fontSize = 13.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = group.unavailableStatusLabel,
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CourtSlotsCard(
    court: BookingResourceSlots,
    detail: BookingEventDetail,
    selectedDate: String,
    selectedPeriod: BookingDayPeriod,
    onlyAvailableSlots: Boolean,
    onSlotClick: (BookingSlotSelection) -> Unit,
) {
    val visibleSlots = remember(court.slots, selectedPeriod, onlyAvailableSlots) {
        val byPeriod = CampusBookingAggregator.filterSlotsByPeriod(court.slots, selectedPeriod)
        if (onlyAvailableSlots) byPeriod.filter { it.isAvailable } else byPeriod
    }
    val availableInView = remember(court.slots, selectedPeriod) {
        CampusBookingAggregator.filterSlotsByPeriod(court.slots, selectedPeriod).count { it.isAvailable }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = court.name,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = if (availableInView > 0) "余 $availableInView 时段" else "已约满",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (availableInView > 0) BookingGreen
                    else NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            if (visibleSlots.isEmpty()) {
                NexioText(
                    text = "该时间段暂无可约槽位",
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleSlots.chunked(2).forEach { rowSlots ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowSlots.forEach { slot ->
                                SlotTile(
                                    slot = slot,
                                    canDirectBook = detail.canDirectBook,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onSlotClick(
                                            BookingSlotSelection(
                                                eventId = detail.id,
                                                eventName = detail.name,
                                                resourceId = court.id,
                                                resourceName = court.name,
                                                date = selectedDate,
                                                slot = slot,
                                            ),
                                        )
                                    },
                                )
                            }
                            if (rowSlots.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpaceResourceCard(
    space: BookingSpaceResource,
    detail: BookingEventDetail,
    selectedDate: String,
    selectedPeriod: BookingDayPeriod,
    onSlotClick: (BookingSlotSelection) -> Unit,
) {
    val filteredSlots = remember(space.slots, selectedPeriod) {
        CampusBookingAggregator.filterSlotsByPeriod(space.slots, selectedPeriod)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = space.name,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (space.capacity > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NexioTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        NexioText(
                            text = "容纳 ${space.capacity} 人",
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            val meta = listOfNotNull(
                space.address.takeIf { it.isNotBlank() },
                space.owner.takeIf { it.isNotBlank() }?.let { "负责人 $it" },
                space.contacts.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (meta.isNotBlank()) {
                NexioText(
                    text = meta,
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            if (space.properties.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    space.properties.forEach { prop ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(NexioTheme.colorScheme.primary.copy(alpha = 0.09f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            NexioText(
                                text = prop,
                                fontSize = 11.sp,
                                color = NexioTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (filteredSlots.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filteredSlots.chunked(2).forEach { rowSlots ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowSlots.forEach { slot ->
                                SlotTile(
                                    slot = slot,
                                    canDirectBook = detail.canDirectBook,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onSlotClick(
                                            BookingSlotSelection(
                                                eventId = detail.id,
                                                eventName = detail.name,
                                                resourceId = space.id,
                                                resourceName = space.name,
                                                date = selectedDate,
                                                slot = slot,
                                            ),
                                        )
                                    },
                                )
                            }
                            if (rowSlots.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotTile(
    slot: BookingTimeSlot,
    canDirectBook: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val clickable = slot.isAvailable && canDirectBook
    val bgColor = when {
        clickable -> primary.copy(alpha = 0.10f)
        slot.isAvailable -> BookingGreen.copy(alpha = 0.09f)
        else -> NexioTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
    }
    val borderColor = when {
        clickable -> primary.copy(alpha = 0.35f)
        slot.isAvailable -> BookingGreen.copy(alpha = 0.28f)
        else -> Color.Transparent
    }
    val titleColor = when {
        clickable -> primary
        slot.isAvailable -> BookingGreen
        else -> NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.75f)
    }
    val subLabel = when {
        clickable -> "可预约"
        slot.isAvailable -> "空闲"
        else -> slot.unavailableLabel
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .then(
                if (clickable) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = slot.displayTimeRange,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        NexioText(
            text = subLabel,
            fontSize = 11.sp,
            color = titleColor.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ---------------------------------------------------------------------------
// 我的预约 Tab
// ---------------------------------------------------------------------------

private fun LazyListScope.myBookingsItems(
    uiState: CampusBookingUiState,
    onSelectFilter: (MyBookingFilter) -> Unit,
    onItemClick: (BookingMineItem) -> Unit,
    onRetry: () -> Unit,
) {
    item(key = "my_bookings_filters") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MyBookingFilter.entries.forEach { filter ->
                FilterPill(
                    text = filter.label,
                    selected = uiState.myBookingFilter == filter,
                    onClick = { onSelectFilter(filter) },
                )
            }
        }
    }

    if (uiState.myBookingsLoading && !uiState.myBookingsLoaded) {
        item(key = "my_bookings_loading") {
            StatusInfoCard(
                title = "正在加载我的预约…",
                subtitle = "正在同步预约记录与签到状态",
            )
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
                    style = NexioTheme.textStyles.body2,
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
                    fontSize = 12.sp,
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

// ---------------------------------------------------------------------------
// 弹窗：场馆规则与须知 / 预约确认 / 预约详情与签到码
// ---------------------------------------------------------------------------

@Composable
private fun VenueRulesBottomSheet(
    viewModel: CampusBookingViewModel,
    onDismiss: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = uiState.showRulesSheet && uiState.venueSnapshot != null,
        title = "规则与入场须知",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val innerState by viewModel.uiState.collectAsStateWithLifecycle()
        val snapshot = innerState.venueSnapshot ?: return@BlurBottomSheet
        val detail = snapshot.detail
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .overScrollVertical()
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))

            if (snapshot.rules.isNotEmpty()) {
                SmallTitle(text = "开放与限约规则")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        snapshot.rules.forEach { rule ->
                            NexioText(
                                text = "• ${rule.summary}",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (detail.content.isNotBlank()) {
                SmallTitle(text = "场馆入场须知")
                Card(modifier = Modifier.fillMaxWidth()) {
                    NexioText(
                        text = detail.content,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun BookingConfirmBottomSheet(
    viewModel: CampusBookingViewModel,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val outerSheet = uiState.confirmSheet
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = outerSheet != null,
        title = if (outerSheet?.succeeded == true) "预约成功" else "确认预约",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val innerUiState by viewModel.uiState.collectAsStateWithLifecycle()
        val sheet = innerUiState.confirmSheet ?: return@BlurBottomSheet
        val sel = sheet.selection
        val scrollState = rememberScrollState()

        AnimatedContent(
            targetState = sheet.succeeded,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "bookingConfirmSuccessAnim",
        ) { succeeded ->
            if (succeeded) {
                BookingSuccessStage(
                    title = "预约成功",
                    subtitle = "${sel.resourceName} · ${sel.date} ${sel.slot.displayTimeRange}\n可在「我的预约」查看签到码",
                    bottomInset = statusBarTop + navBarBottom + 36.dp,
                    onFinished = onDismiss,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                            else Modifier,
                        )
                        .overScrollVertical()
                        .verticalScroll(scrollState)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = statusBarTop + navBarBottom + 36.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(modifier = Modifier.height(68.dp))

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BookingMetaRow("时间", "${formatDateDisplay(sel.date)}  ${sel.slot.displayTimeRange}")
                            BookingMetaRow("场地", sel.resourceName)
                            BookingMetaRow("场馆", sel.eventName)
                            BookingMetaRow("费用", sel.slot.price.ifBlank { "免费" })
                        }
                    }

                    if (!sheet.error.isNullOrBlank()) {
                        NexioText(
                            text = sheet.error,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.error,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NexioTextButton(
                            text = "取消",
                            onClick = onDismiss,
                            enabled = !sheet.submitting,
                            modifier = Modifier.weight(1f),
                        )
                        NexioTextButton(
                            text = if (sheet.submitting) "提交中…" else "确认预约",
                            onClick = onConfirm,
                            enabled = !sheet.submitting,
                            primary = true,
                            modifier = Modifier.weight(1.4f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingMineDetailBottomSheet(
    viewModel: CampusBookingViewModel,
    onDismiss: () -> Unit,
    onRequestCancel: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val outerSheet = uiState.mineDetailSheet
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val context = LocalContext.current

    BlurBottomSheet(
        show = outerSheet != null,
        title = if (outerSheet?.cancelSucceeded == true) "取消成功" else "预约详情",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val innerUiState by viewModel.uiState.collectAsStateWithLifecycle()
        val sheet = innerUiState.mineDetailSheet ?: return@BlurBottomSheet
        val mine = sheet.detail?.mine ?: sheet.fallbackItem
        val qrRecords = sheet.detail?.qrRecords.orEmpty()
        val scrollState = rememberScrollState()
        var copiedHint by remember(mine.id) { mutableStateOf<String?>(null) }

        AnimatedContent(
            targetState = sheet.cancelSucceeded,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "bookingCancelSuccessAnim",
        ) { cancelled ->
            if (cancelled) {
                val sub = listOfNotNull(
                    mine.eventName.takeIf { it.isNotBlank() },
                    mine.displayResourceSummary.takeIf { it.isNotBlank() },
                ).joinToString(" · ").ifBlank { sheet.cancelSuccessMessage.orEmpty() }
                BookingSuccessStage(
                    title = "取消成功",
                    subtitle = sub,
                    bottomInset = statusBarTop + navBarBottom + 36.dp,
                    onFinished = onDismiss,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                            else Modifier,
                        )
                        .overScrollVertical()
                        .verticalScroll(scrollState)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = statusBarTop + navBarBottom + 36.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(modifier = Modifier.height(68.dp))

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            NexioText(
                                text = mine.eventName,
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            BookingMetaRow("状态", mine.statusDesc)
                            if (mine.displayTimeSummary.isNotBlank()) {
                                BookingMetaRow("时段", mine.displayTimeSummary)
                            }
                            if (mine.displayResourceSummary.isNotBlank()) {
                                BookingMetaRow("场地", mine.displayResourceSummary)
                            }
                            if (mine.bookCode.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BookingMetaRow("预约码", mine.bookCode, modifier = Modifier.weight(1f))
                                    NexioText(
                                        text = if (copiedHint == mine.bookCode) "已复制" else "复制",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = NexioTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                copyToClipboard(context, "预约码", mine.bookCode)
                                                copiedHint = mine.bookCode
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            if (mine.createTime.isNotBlank()) {
                                BookingMetaRow("提交时间", mine.createTime)
                            }
                        }
                    }

                    if (sheet.loading) {
                        NexioText(
                            text = "正在加载签到二维码与场次明细…",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }

                    if (!sheet.error.isNullOrBlank()) {
                        NexioText(
                            text = sheet.error,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.error,
                        )
                    }

                    val validQrRecords = qrRecords.filter { it.qrCode.isNotBlank() }
                    if (validQrRecords.isNotEmpty()) {
                        SmallTitle(text = "入场签到码")
                        validQrRecords.forEach { rec ->
                            QrCodeRecordCard(
                                record = rec,
                                copied = copiedHint == rec.qrCode,
                                onCopy = {
                                    copyToClipboard(context, "签到码", rec.qrCode)
                                    copiedHint = rec.qrCode
                                },
                            )
                        }
                    } else if (!sheet.loading && mine.bookCode.isNotBlank() && mine.isPendingUse) {
                        SmallTitle(text = "预约核验码")
                        QrCodeRecordCard(
                            record = BookingQrCodeRecord(
                                resourceName = mine.displayResourceSummary.ifBlank { mine.eventName },
                                bookDate = mine.bookDates.firstOrNull().orEmpty(),
                                slotText = mine.displayTimeSummary,
                                recordNum = mine.bookCode,
                                qrCode = mine.bookCode,
                            ),
                            copied = copiedHint == mine.bookCode,
                            onCopy = {
                                copyToClipboard(context, "预约码", mine.bookCode)
                                copiedHint = mine.bookCode
                            },
                        )
                    }

                    val allowCancel = (sheet.detail?.isOpenCancel ?: true) && mine.canCancel
                    if (allowCancel) {
                        NexioTextButton(
                            text = when {
                                sheet.cancelling -> "正在取消…"
                                sheet.confirmCancelArmed -> "再次点击确认取消该预约"
                                else -> "取消预约"
                            },
                            onClick = onRequestCancel,
                            enabled = !sheet.cancelling,
                            primary = sheet.confirmCancelArmed,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingSuccessStage(
    title: String,
    subtitle: String,
    bottomInset: Dp,
    onFinished: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(1100)
        onFinished()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                else Modifier,
            )
            .padding(
                start = 24.dp,
                end = 24.dp,
                top = 88.dp,
                bottom = bottomInset + 28.dp,
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedCheckmarkBadge(
            color = BookingGreen,
            modifier = Modifier.size(76.dp),
        )
        Spacer(modifier = Modifier.height(18.dp))
        NexioText(
            text = title,
            style = NexioTheme.textStyles.title4,
            fontWeight = FontWeight.SemiBold,
            color = NexioTheme.colorScheme.onSurface,
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            NexioText(
                text = subtitle,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun QrCodeRecordCard(
    record: BookingQrCodeRecord,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    val qrBitmap = remember(record.qrCode) { generateQrImageBitmap(record.qrCode, 480) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val subtitle = listOf(record.resourceName, record.bookDate, record.slotText)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (subtitle.isNotBlank()) {
                NexioText(
                    text = subtitle,
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }

            if (qrBitmap != null) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "场馆签到二维码",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NexioText(
                    text = record.recordNum.ifBlank { record.qrCode },
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = if (copied) "已复制" else "复制编码",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun BookingMetaRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = value,
            modifier = Modifier.weight(1f),
            style = NexioTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun FilterPill(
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
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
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
private fun DateChip(
    date: String,
    selected: Boolean,
    availableCount: Int?,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.primary
        else NexioTheme.colorScheme.secondaryContainer,
        label = "dateChipBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.onPrimary
        else NexioTheme.colorScheme.onSurface,
        label = "dateChipFg",
    )
    val subFg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
        else NexioTheme.colorScheme.onSurfaceVariantSummary,
        label = "dateChipSubFg",
    )
    val (shortDate, dayLabel) = remember(date) { splitDateLabel(date) }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = dayLabel,
            fontSize = 11.sp,
            color = subFg,
        )
        NexioText(
            text = shortDate,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
        )
        if (availableCount != null) {
            val countColor = when {
                selected -> NexioTheme.colorScheme.onPrimary
                availableCount > 0 -> BookingGreen
                else -> NexioTheme.colorScheme.onSurfaceVariantSummary
            }
            NexioText(
                text = if (availableCount > 0) "余 $availableCount" else "已满",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = countColor,
            )
        }
    }
}

@Composable
private fun StatusInfoCard(
    title: String,
    subtitle: String,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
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
private fun ErrorRetryCard(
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

private fun splitDateLabel(date: String): Pair<String, String> = runCatching {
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

private fun formatDateDisplay(date: String): String {
    val (_, dayLabel) = splitDateLabel(date)
    return if (dayLabel == "日期") date else "$date（$dayLabel）"
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

private fun generateQrImageBitmap(content: String, sizePx: Int): ImageBitmap? = runCatching {
    val hints = mapOf(
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.MARGIN to 1,
    )
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val pixels = IntArray(sizePx * sizePx) { index ->
        val x = index % sizePx
        val y = index / sizePx
        if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
    }
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    bmp.setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
    bmp.asImageBitmap()
}.getOrNull()
