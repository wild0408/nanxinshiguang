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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.wild0408.nanxinshiguang.data.booking.BookingEventDetail
import com.wild0408.nanxinshiguang.data.booking.BookingMineItem
import com.wild0408.nanxinshiguang.data.booking.BookingQrCodeRecord
import com.wild0408.nanxinshiguang.data.booking.BookingResourceSlots
import com.wild0408.nanxinshiguang.data.booking.BookingSlotSelection
import com.wild0408.nanxinshiguang.data.booking.BookingSpaceResource
import com.wild0408.nanxinshiguang.data.booking.BookingTimeSlot
import com.wild0408.nanxinshiguang.data.booking.BookingVenuePreset
import com.wild0408.nanxinshiguang.data.booking.BookingVenueSnapshot
import com.wild0408.nanxinshiguang.data.booking.CampusBookingCatalog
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
                        onSelectTab = viewModel::selectTab,
                    )
                }
            }

            if (!uiState.feedbackBanner.isNullOrBlank()) {
                item(key = "booking_feedback_banner") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BookingGreen.copy(alpha = 0.12f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NexioText(
                                text = uiState.feedbackBanner.orEmpty(),
                                modifier = Modifier.weight(1f),
                                style = NexioTheme.textStyles.footnote1,
                                fontWeight = FontWeight.Medium,
                                color = BookingGreen,
                            )
                            NexioText(
                                text = "关闭",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = BookingGreen,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.dismissFeedbackBanner() }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                    }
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
                                onSelectCourt = viewModel::selectCourtFilter,
                                onToggleOnlyAvailable = viewModel::toggleOnlyAvailable,
                                onSlotClick = viewModel::openConfirmSheet,
                                onRetry = viewModel::refreshCurrentView,
                            )
                        } else {
                            venueCatalogItems(
                                uiState = uiState,
                                onSelectCategory = viewModel::selectCategory,
                                onSelectVenue = viewModel::openVenue,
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
                        text = tab.label,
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
                text = "场馆与空间预约通过统一身份认证直连校园预约平台，无需连接校园 VPN，绑定后即可实时查询空余场地、提交预约与展示签到码。",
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

private fun androidx.compose.foundation.lazy.LazyListScope.venueCatalogItems(
    uiState: CampusBookingUiState,
    onSelectCategory: (String?) -> Unit,
    onSelectVenue: (BookingVenuePreset) -> Unit,
) {
    uiState.loginUser?.let { user ->
        item(key = "booking_user_bar") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = listOf(user.userName, user.account)
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    if (user.deptName.isNotBlank()) {
                        NexioText(
                            text = user.deptName,
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    item(key = "booking_category_pills") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "cat_all") {
                FilterPill(
                    text = "全部场馆",
                    selected = uiState.selectedCategoryId == null,
                    onClick = { onSelectCategory(null) },
                )
            }
            items(CampusBookingCatalog.categories, key = { it.id }) { cat ->
                FilterPill(
                    text = shortCategoryTitle(cat.id, cat.title),
                    selected = uiState.selectedCategoryId == cat.id,
                    onClick = { onSelectCategory(cat.id) },
                )
            }
        }
    }

    val visibleCategories = CampusBookingCatalog.categories.filter {
        uiState.selectedCategoryId == null || it.id == uiState.selectedCategoryId
    }

    visibleCategories.forEach { category ->
        item(key = "cat_header_${category.id}") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SmallTitle(text = category.title)
                if (category.subtitle.isNotBlank()) {
                    NexioText(
                        text = category.subtitle,
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
        items(category.venues, key = { "${category.id}_${it.eventId}" }) { venue ->
            VenueCatalogCard(
                venue = venue,
                onClick = { onSelectVenue(venue) },
            )
        }
    }
}

@Composable
private fun VenueCatalogCard(
    venue: BookingVenuePreset,
    onClick: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val badgeBg = when {
        venue.isTeacherOnlyHint -> NexioTheme.colorScheme.secondaryContainer
        venue.badge.contains("审核") -> BookingAmber.copy(alpha = 0.14f)
        else -> primary.copy(alpha = 0.12f)
    }
    val badgeFg = when {
        venue.isTeacherOnlyHint -> NexioTheme.colorScheme.onSurfaceVariantSummary
        venue.badge.contains("审核") -> BookingAmber
        else -> primary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(badgeBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            NexioText(
                                text = venue.badge,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = badgeFg,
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
            Icon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.venueDetailItems(
    uiState: CampusBookingUiState,
    onSelectDate: (String) -> Unit,
    onSelectCourt: (String?) -> Unit,
    onToggleOnlyAvailable: () -> Unit,
    onSlotClick: (BookingSlotSelection) -> Unit,
    onRetry: () -> Unit,
) {
    if (uiState.venueLoading) {
        item(key = "venue_loading") {
            StatusInfoCard(
                title = "正在加载场馆实时信息…",
                subtitle = "正在拉取开放日期、预约规则与当前时段余量",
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

    item(key = "venue_header_info") {
        VenueHeaderCard(snapshot = snapshot)
    }

    detail.restrictionNotice?.let { notice ->
        item(key = "venue_restriction_notice") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(BookingAmber.copy(alpha = 0.12f))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    NexioText(
                        text = notice,
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.Medium,
                        color = BookingAmber,
                    )
                }
            }
        }
    }

    if (snapshot.visibleDates.isNotEmpty()) {
        item(key = "venue_date_selector") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallTitle(text = "选择日期")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(snapshot.visibleDates, key = { it }) { date ->
                        DateChip(
                            date = date,
                            selected = snapshot.selectedDate == date,
                            onClick = { onSelectDate(date) },
                        )
                    }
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
                title = "正在刷新当天时段…",
                subtitle = "请稍候",
            )
        }
        return
    }

    val dayData = snapshot.dayData
    if (dayData == null) {
        item(key = "venue_no_dates") {
            StatusInfoCard(
                title = "当前暂无可查看日期",
                subtitle = "该场馆可能暂未开放预约时段，请稍后刷新查看",
            )
        }
        return
    }

    if (dayData.bookWay == 1) {
        val spaces = dayData.spaceResources
        if (spaces.isEmpty()) {
            item(key = "space_empty") {
                StatusInfoCard(
                    title = "当天暂无可用空间",
                    subtitle = "可切换其他日期查看",
                )
            }
        } else {
            item(key = "space_title") {
                SmallTitle(text = "可选空间（${spaces.size} 间）")
            }
            items(spaces, key = { it.id }) { space ->
                SpaceResourceCard(
                    space = space,
                    detail = detail,
                    selectedDate = dayData.date,
                    onSlotClick = onSlotClick,
                )
            }
        }
    } else {
        val allCourts = dayData.courtResources
        val totalAvailable = allCourts.sumOf { it.availableCount }

        if (allCourts.isEmpty()) {
            item(key = "court_empty") {
                StatusInfoCard(
                    title = "当天暂无开放场地时段",
                    subtitle = "可能尚未到放号时间或当日休馆，可切换其他日期查看",
                )
            }
        } else {
            item(key = "court_toolbar") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SmallTitle(text = "场地与时段（可约 $totalAvailable 个）")
                        FilterPill(
                            text = if (uiState.onlyShowAvailable) "仅看可约 ✓" else "仅看可约",
                            selected = uiState.onlyShowAvailable,
                            onClick = onToggleOnlyAvailable,
                        )
                    }
                    if (allCourts.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item(key = "court_all") {
                                FilterPill(
                                    text = "全部场地",
                                    selected = uiState.selectedCourtId == null,
                                    onClick = { onSelectCourt(null) },
                                )
                            }
                            items(allCourts, key = { it.id }) { court ->
                                FilterPill(
                                    text = "${court.name} (${court.availableCount})",
                                    selected = uiState.selectedCourtId == court.id,
                                    onClick = { onSelectCourt(court.id) },
                                )
                            }
                        }
                    }
                }
            }

            val filteredCourts = allCourts
                .filter { uiState.selectedCourtId == null || it.id == uiState.selectedCourtId }
                .filter { !uiState.onlyShowAvailable || it.availableCount > 0 }

            if (filteredCourts.isEmpty()) {
                item(key = "court_filtered_empty") {
                    StatusInfoCard(
                        title = "当前筛选下暂无可约时段",
                        subtitle = "关闭「仅看可约」或切换日期可查看全部时段状态",
                    )
                }
            } else {
                items(filteredCourts, key = { "${dayData.date}_${it.id}" }) { court ->
                    CourtSlotsCard(
                        court = court,
                        detail = detail,
                        selectedDate = dayData.date,
                        onlyShowAvailable = uiState.onlyShowAvailable,
                        onSlotClick = onSlotClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun VenueHeaderCard(snapshot: BookingVenueSnapshot) {
    val detail = snapshot.detail
    var expandDesc by remember(detail.id) { mutableStateOf(false) }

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
                    text = detail.name.ifBlank { snapshot.preset.name },
                    style = NexioTheme.textStyles.title4,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                val permBg = if (detail.canDirectBook) BookingGreen.copy(alpha = 0.14f)
                else if (detail.hasPermission) BookingAmber.copy(alpha = 0.14f)
                else NexioTheme.colorScheme.secondaryContainer
                val permFg = if (detail.canDirectBook) BookingGreen
                else if (detail.hasPermission) BookingAmber
                else NexioTheme.colorScheme.onSurfaceVariantSummary
                val permLabel = when {
                    detail.canDirectBook -> "支持直约"
                    !detail.hasPermission -> "无预约权限"
                    detail.needApproval || detail.needForm -> "需审批"
                    detail.needPay -> "需缴费"
                    else -> "只读"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(permBg)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = permLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = permFg,
                    )
                }
            }

            if (snapshot.rules.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    snapshot.rules.take(6).forEach { rule ->
                        NexioText(
                            text = "• ${rule.summary}",
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            if (detail.content.isNotBlank()) {
                NexioText(
                    text = detail.content,
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = if (expandDesc) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { expandDesc = !expandDesc },
                )
            }
        }
    }
}

@Composable
private fun CourtSlotsCard(
    court: BookingResourceSlots,
    detail: BookingEventDetail,
    selectedDate: String,
    onlyShowAvailable: Boolean,
    onSlotClick: (BookingSlotSelection) -> Unit,
) {
    val visibleSlots = remember(court.slots, onlyShowAvailable) {
        if (onlyShowAvailable) court.slots.filter { it.isAvailable } else court.slots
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
                    text = if (court.availableCount > 0) "余 ${court.availableCount} 时段" else "已约满",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (court.availableCount > 0) BookingGreen
                    else NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpaceResourceCard(
    space: BookingSpaceResource,
    detail: BookingEventDetail,
    selectedDate: String,
    onSlotClick: (BookingSlotSelection) -> Unit,
) {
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

            if (space.slots.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    space.slots.chunked(2).forEach { rowSlots ->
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

private fun androidx.compose.foundation.lazy.LazyListScope.myBookingsItems(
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
                    "在「场馆预约」中选择合适的场馆与时段即可提交预约"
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

            if (item.displayResourceSummary.isNotBlank()) {
                NexioText(
                    text = "场地：${item.displayResourceSummary}",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }

            if (item.displayTimeSummary.isNotBlank()) {
                NexioText(
                    text = "时段：${item.displayTimeSummary}",
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            if (item.bookCode.isNotBlank()) {
                NexioText(
                    text = "预约码 ${item.bookCode}  ·  点击查看签到码与详情",
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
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
                            BookingMetaRow("场馆", sel.eventName)
                            BookingMetaRow("场地", sel.resourceName)
                            BookingMetaRow("日期", formatDateDisplay(sel.date))
                            BookingMetaRow("时段", sel.slot.displayTimeRange)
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
                            if (mine.displayResourceSummary.isNotBlank()) {
                                BookingMetaRow("场地", mine.displayResourceSummary)
                            }
                            if (mine.displayTimeSummary.isNotBlank()) {
                                BookingMetaRow("时段", mine.displayTimeSummary)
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
    bottomInset: androidx.compose.ui.unit.Dp,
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

private fun shortCategoryTitle(id: String, fallback: String): String = when (id) {
    "sports" -> "体育场地"
    "activity_student" -> "活动中心(学生)"
    "space" -> "空间预约"
    "jinniuhu" -> "金牛湖"
    "activity_teacher" -> "活动中心(教师)"
    else -> fallback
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
