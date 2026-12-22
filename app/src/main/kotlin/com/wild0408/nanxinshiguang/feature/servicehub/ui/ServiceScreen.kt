package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.navigation.LocalTabReselectFlow
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.rememberAdaptiveWindowMetrics
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalQrScanBottomSheet
import com.wild0408.nanxinshiguang.feature.portal.ui.PortalAccountViewModel
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinViewModel
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import java.util.Locale
import kotlin.time.Clock

// 语义色板（低饱和克制，深浅主题统一高可读性）
private val BoundGreen = Color(0xFF2E9E5B)
private val AlertRed = Color(0xFFD93F3C)
private val WarmAmber = Color(0xFFE0821D)
private val AcademicIndigo = Color(0xFF4A6CF7)
private val ExamViolet = Color(0xFF7B5CE6)
private val RoomTeal = Color(0xFF0E9AA7)
private val PocketUniRose = Color(0xFFDC547A)
private val BusBlue = Color(0xFF2B8AE2)
private val ExpressAmber = Color(0xFFCF7A1E)
private val BookingOrange = Color(0xFFE07528)
private val LibraryEmerald = Color(0xFF1F8A70)

private data class UpcomingExamBrief(
    val record: ExamRecord,
    val daysUntil: Int,
)

@Composable
fun ServiceScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    portalViewModel: PortalAccountViewModel = koinViewModel(),
    bulletinViewModel: BulletinViewModel = koinViewModel(),
    overviewViewModel: ServiceOverviewViewModel = koinViewModel(),
) {
    val portalState by portalViewModel.state.collectAsStateWithLifecycle()
    val bulletinPreview by bulletinViewModel.previewState.collectAsStateWithLifecycle()
    val overviewState by overviewViewModel.uiState.collectAsStateWithLifecycle()
    val puAuthState = overviewState.puAuthState
    val puCreditSummary = overviewState.puCreditSummary
    val cardSummary = overviewState.cardSummary
    val electricityConfig = overviewState.electricityConfig
    val academicSummary = overviewState.academicSummary
    val examState = overviewState.examState
    val sevenMaAuthState = overviewState.sevenMaAuthState
    val sevenMaOverviewState = overviewState.sevenMaOverviewState
    val expressState = overviewState.expressState
    var showQrScanSheet by remember { mutableStateOf(false) }

    // 仅加载本地缓存，不触发额外业务网络请求
    LaunchedEffect(Unit) {
        overviewViewModel.loadLocalCaches()
    }

    val upcomingExam = remember(examState.snapshot) {
        val exams = examState.snapshot?.exams.orEmpty()
        if (exams.isEmpty()) return@remember null
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        exams.mapNotNull { record ->
            val date = runCatching { LocalDate.parse(record.date.trim()) }.getOrNull() ?: return@mapNotNull null
            val delta = today.daysUntil(date)
            if (delta >= 0) UpcomingExamBrief(record, delta) else null
        }.minByOrNull { it.daysUntil }
    }

    val puLoggedIn = puAuthState is PocketUniAuthState.LoggedIn

    val gradeDefaultSubtitle = stringResource(R.string.service_grade_default_subtitle)
    val gradeSubtitle = run {
        val s = academicSummary
        if (s != null) {
            val parts = buildList {
                s.gpa.trim().takeIf { it.isNotBlank() }?.let { add(stringResource(R.string.service_gpa_format, it)) }
                s.earnedCredits.trim().takeIf { it.isNotBlank() }?.let { add(stringResource(R.string.service_earned_credits_format, it)) }
            }
            if (parts.isNotEmpty()) parts.joinToString(" · ") else gradeDefaultSubtitle
        } else {
            gradeDefaultSubtitle
        }
    }

    val examSubtitle = upcomingExam?.let { "${it.record.courseName} · ${it.record.location.ifBlank { it.record.date }}" }
        ?: stringResource(R.string.service_exam_default_subtitle)
    val examBadge = upcomingExam?.let {
        when (it.daysUntil) {
            0 -> stringResource(R.string.service_day_today)
            1 -> stringResource(R.string.service_day_tomorrow)
            else -> stringResource(R.string.service_days_later_compact, it.daysUntil)
        }
    }

    val puBadge = when {
        puLoggedIn && puCreditSummary != null ->
            stringResource(R.string.service_pu_credit_badge, String.format(Locale.US, "%.1f", puCreditSummary.totalCredit))
        puLoggedIn -> stringResource(R.string.service_pu_logged_in)
        else -> null
    }
    val puSubtitle = when {
        puLoggedIn && puCreditSummary != null ->
            stringResource(
                R.string.service_pu_credit_subtitle,
                String.format(Locale.US, "%.1f", puCreditSummary.activityCredit),
                String.format(Locale.US, "%.1f", puCreditSummary.applyCredit),
            )
        puLoggedIn -> stringResource(R.string.service_pu_logged_in_subtitle)
        else -> stringResource(R.string.service_pu_default_subtitle)
    }

    val academicItems = listOf(
        CompactServiceItem(
            title = stringResource(R.string.title_grade_center),
            subtitle = gradeSubtitle,
            iconRes = R.drawable.list_alt_24px,
            accent = AcademicIndigo,
            destination = Destination.GradeCenter,
        ),
        CompactServiceItem(
            title = stringResource(R.string.service_exam_title),
            subtitle = examSubtitle,
            iconRes = R.drawable.calendar_today_24px,
            accent = ExamViolet,
            destination = Destination.ExamSchedule,
            badgeText = examBadge,
            badgeColor = if (upcomingExam != null && upcomingExam.daysUntil <= 3) AlertRed else ExamViolet,
        ),
        CompactServiceItem(
            title = stringResource(R.string.service_free_classroom_title),
            subtitle = stringResource(R.string.service_free_classroom_subtitle),
            iconRes = R.drawable.class_24px,
            accent = RoomTeal,
            destination = Destination.FreeClassroom,
        ),
        CompactServiceItem(
            title = stringResource(R.string.service_pocket_uni_title),
            subtitle = puSubtitle,
            iconRes = R.drawable.favorite_24px,
            accent = PocketUniRose,
            destination = Destination.PocketUni,
            badgeText = puBadge,
            badgeColor = if (puLoggedIn) BoundGreen else PocketUniRose,
        ),
    )

    val sevenMaLoggedIn = sevenMaAuthState is SevenMaAuthState.LoggedIn
    val sevenMaAuthority = sevenMaOverviewState.authority
    val sevenMaOrder = sevenMaAuthority?.order
    val sevenMaBadge: String?
    val sevenMaBadgeColor: Color
    val sevenMaSubtitle: String
    when {
        sevenMaLoggedIn && sevenMaAuthority?.isRiding == true -> {
            sevenMaBadge = stringResource(R.string.sevenma_status_riding)
            sevenMaBadgeColor = BoundGreen
            sevenMaSubtitle = sevenMaOrder?.carNumber?.takeIf { it.isNotBlank() }?.let {
                stringResource(R.string.service_sevenma_riding_subtitle, it)
            } ?: stringResource(R.string.service_sevenma_default_subtitle)
        }
        sevenMaLoggedIn && sevenMaAuthority?.hasUnpaidOrder == true && sevenMaOrder != null -> {
            sevenMaBadge = stringResource(R.string.service_sevenma_unpaid_badge, sevenMaOrder.orderAmount)
            sevenMaBadgeColor = AlertRed
            sevenMaSubtitle = stringResource(R.string.service_sevenma_unpaid_subtitle)
        }
        sevenMaLoggedIn -> {
            sevenMaBadge = stringResource(R.string.sevenma_status_logged_in)
            sevenMaBadgeColor = BoundGreen
            val balance = sevenMaOverviewState.profile?.balance?.takeIf { it.isNotBlank() }
            sevenMaSubtitle = if (balance != null) {
                stringResource(R.string.service_sevenma_balance_subtitle, balance)
            } else {
                stringResource(R.string.service_sevenma_default_subtitle)
            }
        }
        else -> {
            sevenMaBadge = null
            sevenMaBadgeColor = BusBlue
            sevenMaSubtitle = stringResource(R.string.service_sevenma_default_subtitle)
        }
    }

    val pendingExpress = remember(expressState.parcels) { expressState.pendingParcels }
    val latestExpress = pendingExpress.firstOrNull()
    val expressBadge = pendingExpress.size.takeIf { it > 0 }?.let {
        stringResource(R.string.service_express_pending_badge, it)
    }
    val expressSubtitle = when {
        latestExpress != null -> "${latestExpress.pickupCode} · ${latestExpress.station}"
        else -> stringResource(R.string.service_express_default_subtitle)
    }

    val campusLifeItems = listOf(
        CompactServiceItem(
            title = stringResource(R.string.sevenma_title),
            subtitle = sevenMaSubtitle,
            iconRes = R.drawable.pedal_bike_24px,
            accent = BusBlue,
            destination = Destination.SevenMa(),
            badgeText = sevenMaBadge,
            badgeColor = sevenMaBadgeColor,
        ),
        CompactServiceItem(
            title = stringResource(R.string.service_express_title),
            subtitle = expressSubtitle,
            iconRes = R.drawable.inventory_2_24px,
            accent = ExpressAmber,
            destination = Destination.ExpressDelivery,
            badgeText = expressBadge,
            badgeColor = ExpressAmber,
        ),
        CompactServiceItem(
            title = stringResource(R.string.service_campus_map_title),
            subtitle = stringResource(R.string.service_campus_map_subtitle),
            iconRes = R.drawable.map_24px,
            accent = BoundGreen,
            destination = Destination.CampusMap(),
            badgeText = stringResource(R.string.service_campus_map_badge),
            badgeColor = BoundGreen,
        ),
        CompactServiceItem(
            title = stringResource(R.string.title_bus_map),
            subtitle = stringResource(R.string.service_bus_subtitle),
            iconRes = R.drawable.directions_bus_24px,
            accent = BusBlue,
            destination = Destination.BusMap,
        ),
        CompactServiceItem(
            title = stringResource(R.string.service_booking_title),
            subtitle = stringResource(R.string.service_booking_subtitle),
            iconRes = R.drawable.event_available_24px,
            accent = BookingOrange,
            destination = Destination.CampusBooking,
            badgeText = stringResource(R.string.service_booking_badge),
            badgeColor = BookingOrange,
        ),
        CompactServiceItem(
            title = stringResource(R.string.service_library_title),
            subtitle = stringResource(R.string.service_library_subtitle),
            iconRes = R.drawable.local_library_24px,
            accent = LibraryEmerald,
            destination = Destination.Library,
        ),
    )

    val portalBound = portalState is PortalBindingState.Bound
    val cardLostAlert = if (cardSummary?.isLost == true) {
        ServiceAlert(
            title = stringResource(R.string.service_alert_card_lost_title),
            summary = stringResource(R.string.service_alert_card_lost_summary),
            actionLabel = stringResource(R.string.service_alert_action_view),
            iconRes = R.drawable.credit_card_24px,
            color = AlertRed,
            destination = Destination.CampusCard,
        )
    } else null
    val elecLowAlert = electricityConfig?.cachedBalance?.takeIf { it < 15.0 }?.let { balance ->
        ServiceAlert(
            title = stringResource(R.string.service_alert_elec_low_title, String.format(Locale.US, "%.1f", balance)),
            summary = stringResource(R.string.service_alert_elec_low_summary),
            actionLabel = stringResource(R.string.service_alert_action_recharge),
            iconRes = R.drawable.electricity_24px,
            color = WarmAmber,
            destination = Destination.ElectricityCenter,
        )
    }
    val examAlert = upcomingExam?.takeIf { it.daysUntil <= 7 }?.let { exam ->
        val whenText = when (exam.daysUntil) {
            0 -> stringResource(R.string.service_day_today)
            1 -> stringResource(R.string.service_day_tomorrow)
            else -> stringResource(R.string.service_days_later_spaced, exam.daysUntil)
        }
        ServiceAlert(
            title = stringResource(R.string.service_alert_exam_title, whenText, exam.record.courseName),
            summary = listOf(exam.record.date, exam.record.startTime, exam.record.location)
                .filter(String::isNotBlank).joinToString(" · "),
            actionLabel = stringResource(R.string.service_alert_action_view),
            iconRes = R.drawable.calendar_today_24px,
            color = if (exam.daysUntil <= 3) AlertRed else ExamViolet,
            destination = Destination.ExamSchedule,
        )
    }
    val serviceAlerts = listOfNotNull(cardLostAlert, elecLowAlert, examAlert).take(2)

    Box(modifier = Modifier.fillMaxSize()) {
        MainTabScaffold(
            title = stringResource(R.string.nav_service),
            contentBackdrop = contentBackdrop,
            endAction = if (portalBound) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    IconButton(
                        onClick = { showQrScanSheet = true },
                        backdrop = backdrop,
                        icon = ImageVector.vectorResource(R.drawable.qr_code_scanner_24px),
                        contentDescription = stringResource(R.string.service_qr_scan_a11y),
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                }
            } else {
                null
            },
        ) { contentPadding, scrollBehavior, _ ->
            val windowMetrics = rememberAdaptiveWindowMetrics()
            val listState = rememberLazyListState()
            val tabReselectFlow = LocalTabReselectFlow.current
            LaunchedEffect(tabReselectFlow, scrollBehavior, listState) {
                tabReselectFlow.collect { tab ->
                    if (tab == Destination.Service) {
                        scrollBehavior.state.heightOffset = 0f
                        listState.animateScrollToItem(0)
                    }
                }
            }
            AdaptiveContentContainer(metrics = windowMetrics) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = contentPadding.calculateTopPadding() + 6.dp,
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 1. 高频校园资产双栏数据卡（一卡通余额 + 寝室电费，首屏一眼可见）
                    item(key = "campus_assets_row") {
                        CampusAssetsRow(
                            portalState = portalState,
                            cardSummary = cardSummary,
                            electricityConfig = electricityConfig,
                            onOpenCampusCard = { onNavigate(Destination.CampusCard) },
                            onOpenElectricityCenter = { onNavigate(Destination.ElectricityCenter) },
                        )
                    }

                    // 3. 学业与教务（自适应紧凑网格）
                    item(key = "academic_services_grid") {
                        SmallTitle(text = stringResource(R.string.service_section_academic))
                        Spacer(modifier = Modifier.height(6.dp))
                        CompactServiceGrid(
                            items = academicItems,
                            onNavigate = onNavigate,
                            windowMetrics = windowMetrics,
                        )
                    }

                    // 4. 校园与出行（自适应紧凑网格）
                    item(key = "campus_life_grid") {
                        SmallTitle(text = stringResource(R.string.service_section_campus_life))
                        Spacer(modifier = Modifier.height(6.dp))
                        CompactServiceGrid(
                            items = campusLifeItems,
                            onNavigate = onNavigate,
                            windowMetrics = windowMetrics,
                        )
                    }

                    // 5. 信息公告实时预览（固定 3 条，支持订阅直达）
                    item(key = "campus_bulletin_preview") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SmallTitle(text = stringResource(R.string.service_section_bulletin))
                                if (bulletinPreview.hasSubscription) {
                                    StatusPill(
                                        text = stringResource(R.string.service_bulletin_subscribed),
                                        color = BoundGreen,
                                        modifier = Modifier.clickable {
                                            onNavigate(Destination.Bulletin(initialSubscribedTab = true))
                                        },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onNavigate(Destination.Bulletin()) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                NexioText(
                                    text = stringResource(R.string.service_bulletin_all),
                                    fontSize = 13.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioIcon(
                                    imageVector = NexioIcons.ChevronForward,
                                    contentDescription = stringResource(R.string.service_bulletin_view_all_a11y),
                                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        BulletinPreviewCard(
                            items = bulletinPreview.items.take(3),
                            readIds = bulletinPreview.readIds,
                            isLoading = bulletinPreview.isLoading,
                            errorMessage = bulletinPreview.errorMessage,
                            onRetry = bulletinViewModel::refreshPreview,
                            onItemClick = { item ->
                                bulletinViewModel.markRead(item.id)
                                onNavigate(
                                    Destination.BulletinDetail(
                                        id = item.id,
                                        title = item.title,
                                        url = item.url,
                                        publisher = item.publisher,
                                        publishDate = item.publishDate,
                                        categoryLabel = item.categoryLabel,
                                    ),
                                )
                            },
                            onOpenAll = { onNavigate(Destination.Bulletin()) },
                        )
                    }
                }
            }
        }

        PortalQrScanBottomSheet(
            show = showQrScanSheet,
            onDismiss = { showQrScanSheet = false },
        )
    }
}
