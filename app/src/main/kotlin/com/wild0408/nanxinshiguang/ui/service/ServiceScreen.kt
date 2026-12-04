package com.wild0408.nanxinshiguang.ui.service

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.data.bulletin.BulletinItem
import com.wild0408.nanxinshiguang.data.model.ExamRecord
import com.wild0408.nanxinshiguang.data.network.CampusNetworkDetector
import com.wild0408.nanxinshiguang.data.network.CampusNetworkState
import com.wild0408.nanxinshiguang.data.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniAuthState
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniRepository
import com.wild0408.nanxinshiguang.data.repository.AcademicSummaryRepository
import com.wild0408.nanxinshiguang.data.repository.CampusCardRepository
import com.wild0408.nanxinshiguang.data.repository.ElectricityRepository
import com.wild0408.nanxinshiguang.data.repository.ExamScheduleRepository
import com.wild0408.nanxinshiguang.data.repository.PortalBindingState
import com.wild0408.nanxinshiguang.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.portal.PortalQrScanBottomSheet
import com.wild0408.nanxinshiguang.ui.viewmodel.portal.PortalAccountViewModel
import com.wild0408.nanxinshiguang.ui.viewmodel.service.BulletinViewModel
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.koinInject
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
private val BookingOrange = Color(0xFFE07528)
private val LibraryEmerald = Color(0xFF1F8A70)

private data class CompactServiceItem(
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val accent: Color,
    val destination: Destination,
    val badgeText: String? = null,
    val badgeColor: Color = accent,
)

private data class ServiceAlert(
    val title: String,
    val summary: String,
    val actionLabel: String,
    @DrawableRes val iconRes: Int,
    val color: Color,
    val destination: Destination,
)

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
    pocketUniRepository: PocketUniRepository = koinInject(),
    campusCardRepository: CampusCardRepository = koinInject(),
    electricityRepository: ElectricityRepository = koinInject(),
    academicSummaryRepository: AcademicSummaryRepository = koinInject(),
    examScheduleRepository: ExamScheduleRepository = koinInject(),
    campusNetworkDetector: CampusNetworkDetector = koinInject(),
    campusVpnGateway: CampusVpnGateway = koinInject(),
) {
    val portalState by portalViewModel.state.collectAsStateWithLifecycle()
    val profile by portalViewModel.profile.collectAsStateWithLifecycle()
    val bulletinPreview by bulletinViewModel.previewState.collectAsStateWithLifecycle()
    val puAuthState by pocketUniRepository.authState.collectAsStateWithLifecycle()
    val puCreditSummary by pocketUniRepository.creditSummary.collectAsStateWithLifecycle()
    val cardSummary by campusCardRepository.summaryCacheFlow.collectAsStateWithLifecycle(initialValue = null)
    val electricityConfig by electricityRepository.configFlow.collectAsStateWithLifecycle(initialValue = null)
    val academicSummary by academicSummaryRepository.summary.collectAsStateWithLifecycle()
    val examState by examScheduleRepository.state.collectAsStateWithLifecycle()
    val networkChangeVersion by campusNetworkDetector.networkChangeVersion.collectAsStateWithLifecycle()
    val vpnState by campusVpnGateway.stateFlow.collectAsStateWithLifecycle()
    var networkState by remember { mutableStateOf(CampusNetworkState.Unknown) }
    var networkManualRefreshTick by remember { mutableIntStateOf(0) }
    var networkProbing by remember { mutableStateOf(false) }
    var showQrScanSheet by remember { mutableStateOf(false) }
    val primary = NexioTheme.colorScheme.primary

    // 仅加载本地缓存，不触发额外业务网络请求
    LaunchedEffect(Unit) {
        pocketUniRepository.ensureLoaded()
        academicSummaryRepository.load()
    }

    // 随系统默认网络切换（Wi-Fi ⇄ 流量）或点击手动刷新实时重探校园网状态
    LaunchedEffect(networkChangeVersion, networkManualRefreshTick) {
        networkProbing = true
        val isManual = networkManualRefreshTick > 0
        if (networkChangeVersion > 0L && !isManual) {
            // 等待系统新路由与 DNS 稳定后再探测，同时自动取消上一次在途探测
            delay(450L)
        }
        networkState = runCatching {
            if (networkChangeVersion > 0L || isManual) {
                campusNetworkDetector.refresh()
            } else {
                campusNetworkDetector.detect()
            }
        }.getOrDefault(CampusNetworkState.Unknown)
        networkProbing = false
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

    val gradeSubtitle = remember(academicSummary) {
        val s = academicSummary
        if (s != null) {
            val parts = buildList {
                s.gpa.trim().takeIf { it.isNotBlank() }?.let { add("GPA $it") }
                s.earnedCredits.trim().takeIf { it.isNotBlank() }?.let { add("已修 $it 学分") }
            }
            if (parts.isNotEmpty()) parts.joinToString(" · ") else "成绩、均绩、劳动分与创新学分"
        } else {
            "成绩、均绩、劳动分与创新学分"
        }
    }

    val examSubtitle = remember(upcomingExam) {
        upcomingExam?.let { "${it.record.courseName} · ${it.record.location.ifBlank { it.record.date }}" }
            ?: "排考时间地点与考前倒计时"
    }
    val examBadge = remember(upcomingExam) {
        upcomingExam?.let {
            when (it.daysUntil) {
                0 -> "今天"
                1 -> "明天"
                else -> "${it.daysUntil}天后"
            }
        }
    }

    val puBadge = when {
        puLoggedIn && puCreditSummary != null ->
            "${String.format(Locale.US, "%.1f", puCreditSummary!!.totalCredit)}分"
        puLoggedIn -> "已登录"
        else -> null
    }
    val puSubtitle = when {
        puLoggedIn && puCreditSummary != null ->
            "活动 ${String.format(Locale.US, "%.1f", puCreditSummary!!.activityCredit)} · 成果 ${String.format(Locale.US, "%.1f", puCreditSummary!!.applyCredit)}"
        puLoggedIn -> "二课学分明细与校园活动"
        else -> "二课学分查询与活动报名"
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
            title = "考试安排",
            subtitle = examSubtitle,
            iconRes = R.drawable.calendar_today_24px,
            accent = ExamViolet,
            destination = Destination.ExamSchedule,
            badgeText = examBadge,
            badgeColor = if (upcomingExam != null && upcomingExam.daysUntil <= 3) AlertRed else ExamViolet,
        ),
        CompactServiceItem(
            title = "空教室查询",
            subtitle = "按教学楼与节次查空闲教室",
            iconRes = R.drawable.class_24px,
            accent = RoomTeal,
            destination = Destination.FreeClassroom,
        ),
        CompactServiceItem(
            title = "PU 第二课堂",
            subtitle = puSubtitle,
            iconRes = R.drawable.favorite_24px,
            accent = PocketUniRose,
            destination = Destination.PocketUni,
            badgeText = puBadge,
            badgeColor = if (puLoggedIn) BoundGreen else PocketUniRose,
        ),
    )

    val campusLifeItems = listOf(
        CompactServiceItem(
            title = "校园地图",
            subtitle = "校本部导览与步行路线",
            iconRes = R.drawable.map_24px,
            accent = BoundGreen,
            destination = Destination.CampusMap,
            badgeText = "校本部",
            badgeColor = BoundGreen,
        ),
        CompactServiceItem(
            title = stringResource(R.string.title_bus_map),
            subtitle = "校内班车位置与站点动态",
            iconRes = R.drawable.directions_bus_24px,
            accent = BusBlue,
            destination = Destination.BusMap,
        ),
        CompactServiceItem(
            title = "场馆预约",
            subtitle = "球类场地与功能室在线直约",
            iconRes = R.drawable.event_available_24px,
            accent = BookingOrange,
            destination = Destination.CampusBooking,
            badgeText = "签到码",
            badgeColor = BookingOrange,
        ),
        CompactServiceItem(
            title = "图书馆",
            subtitle = "馆藏图书检索与当前借阅",
            iconRes = R.drawable.local_library_24px,
            accent = LibraryEmerald,
            destination = Destination.Library,
        ),
    )

    val portalBound = portalState is PortalBindingState.Bound
    val serviceAlerts = buildList {
        if (cardSummary?.isLost == true) {
            add(ServiceAlert(
                title = "校园卡已挂失",
                summary = "查看卡片状态与后续处理",
                actionLabel = "查看",
                iconRes = R.drawable.credit_card_24px,
                color = AlertRed,
                destination = Destination.CampusCard,
            ))
        }
        electricityConfig?.cachedBalance?.takeIf { it < 15.0 }?.let { balance ->
            add(ServiceAlert(
                title = "宿舍电费偏低 · ${String.format(Locale.US, "%.1f", balance)} 度",
                summary = "及时充值，避免影响用电",
                actionLabel = "充值",
                iconRes = R.drawable.electricity_24px,
                color = WarmAmber,
                destination = Destination.ElectricityCenter,
            ))
        }
        upcomingExam?.takeIf { it.daysUntil <= 7 }?.let { exam ->
            val whenText = when (exam.daysUntil) {
                0 -> "今天"
                1 -> "明天"
                else -> "${exam.daysUntil} 天后"
            }
            add(ServiceAlert(
                title = whenText + "考试 · " + exam.record.courseName,
                summary = listOf(exam.record.date, exam.record.startTime, exam.record.location)
                    .filter(String::isNotBlank).joinToString(" · "),
                actionLabel = "查看",
                iconRes = R.drawable.calendar_today_24px,
                color = if (exam.daysUntil <= 3) AlertRed else ExamViolet,
                destination = Destination.ExamSchedule,
            ))
        }
    }.take(2)

    Box(modifier = Modifier.fillMaxSize()) {
        MainTabScaffold(
            title = stringResource(R.string.nav_service),
            contentBackdrop = contentBackdrop,
            endAction = if (portalState is PortalBindingState.Bound) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    IconButton(
                        onClick = { showQrScanSheet = true },
                        backdrop = backdrop,
                        icon = ImageVector.vectorResource(R.drawable.qr_code_scanner_24px),
                        contentDescription = "扫码登录电脑端",
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                }
            } else {
                null
            },
        ) { contentPadding, scrollBehavior, _ ->
            LazyColumn(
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
                // 1. 统一门户身份条（紧凑护照风格 + 网络链路态胶囊）
                item(key = "portal_passport_strip") {
                    val bound = portalState as? PortalBindingState.Bound
                    val displayName = when {
                        bound != null -> profile?.name?.ifBlank { bound.bundle.studentId } ?: bound.bundle.studentId.orEmpty()
                        portalState == PortalBindingState.Loading -> stringResource(R.string.status_loading)
                        else -> stringResource(R.string.title_portal_account)
                    }
                    val displaySub = when {
                        bound != null -> listOfNotNull(
                            bound.bundle.studentId?.takeIf { it.isNotBlank() }?.let { "学号 $it" },
                            profile?.departmentName?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ").ifBlank { "统一身份认证已绑定" }
                        portalState == PortalBindingState.Loading -> "正在读取认证状态..."
                        else -> "未绑定，点击登录南信大统一门户"
                    }
                    val avatarText = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "N"

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressSpringClickable(pressedScale = 0.975f) {
                                onNavigate(Destination.PortalAccount)
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = avatarText,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primary,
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
                                        text = displayName,
                                        style = NexioTheme.textStyles.title4,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (bound != null) BoundGreen
                                                else NexioTheme.colorScheme.outline.copy(alpha = 0.5f),
                                            ),
                                    )
                                    if (bound != null && (networkProbing || networkState != CampusNetworkState.Unknown || vpnState !is CampusVpnGateway.State.Disconnected)) {
                                        val isOnCampus = networkState == CampusNetworkState.OnCampus
                                        val pillText = when {
                                            vpnState is CampusVpnGateway.State.Connecting -> "连接校园通道..."
                                            vpnState is CampusVpnGateway.State.Ready && !isOnCampus -> "校园通道已连接"
                                            networkProbing && networkState == CampusNetworkState.Unknown -> "检测网络..."
                                            isOnCampus -> "校内直连"
                                            else -> "校外通道"
                                        }
                                        val pillColor = when {
                                            vpnState is CampusVpnGateway.State.Connecting -> primary
                                            vpnState is CampusVpnGateway.State.Ready && !isOnCampus -> BoundGreen
                                            networkProbing && networkState == CampusNetworkState.Unknown ->
                                                NexioTheme.colorScheme.onSurfaceVariantSummary
                                            isOnCampus -> BoundGreen
                                            else -> primary
                                        }
                                        StatusPill(
                                            text = pillText,
                                            color = pillColor,
                                            modifier = Modifier.clickable {
                                                networkManualRefreshTick += 1
                                            },
                                        )
                                    }
                                }
                                NexioText(
                                    text = displaySub,
                                    fontSize = 12.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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

                // 2. 高频校园资产双栏数据卡（一卡通余额 + 寝室电费，首屏一眼可见）
                item(key = "campus_assets_row") {
                    val activeCardSummary = if (portalState is PortalBindingState.Bound) cardSummary else null
                    val cardIsLost = activeCardSummary?.isLost == true
                    val cardValue = when {
                        activeCardSummary != null -> "¥${String.format(Locale.US, "%.2f", activeCardSummary.elecBalanceYuan)}"
                        else -> "查看余额"
                    }
                    val cardSub = when {
                        cardIsLost -> "卡片已挂失，点击处理"
                        activeCardSummary?.maskedBankAcc != null -> "农行 ${activeCardSummary.maskedBankAcc} · 充值/账单"
                        else -> "余额、账单流水与原生充值"
                    }
                    val cardAccent = if (cardIsLost) AlertRed else BoundGreen

                    val elecBalance = electricityConfig?.cachedBalance
                    val elecLow = elecBalance != null && elecBalance < 15.0
                    val elecValue = when {
                        elecBalance != null -> "${String.format(Locale.US, "%.1f", elecBalance)} 度"
                        electricityConfig != null -> "查询电量"
                        else -> "绑定寝室"
                    }
                    val elecSub = when {
                        electricityConfig != null -> listOf(
                            electricityConfig!!.building.name,
                            electricityConfig!!.room.name,
                        ).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "实时余额与日耗趋势" }
                        else -> "实时余额与日耗趋势"
                    }
                    val elecAccent = if (elecLow) AlertRed else WarmAmber

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AssetMetricCard(
                            title = "校园一卡通",
                            value = cardValue,
                            isNumericValue = activeCardSummary != null,
                            subtitle = cardSub,
                            iconRes = R.drawable.credit_card_24px,
                            accent = cardAccent,
                            badgeText = if (cardIsLost) "已挂失" else null,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(Destination.CampusCard) },
                        )
                        AssetMetricCard(
                            title = stringResource(R.string.title_electricity_center),
                            value = elecValue,
                            isNumericValue = elecBalance != null,
                            subtitle = elecSub,
                            iconRes = R.drawable.electricity_24px,
                            accent = elecAccent,
                            badgeText = if (elecLow) "偏低" else null,
                            modifier = Modifier.weight(1f),
                            onClick = { onNavigate(Destination.ElectricityCenter) },
                        )
                    }
                }

                // 3. 学业与教务（2×2 紧凑卡）
                item(key = "academic_services_grid") {
                    SmallTitle(text = "学业与教务")
                    Spacer(modifier = Modifier.height(6.dp))
                    CompactServiceGrid(
                        items = academicItems,
                        onNavigate = onNavigate,
                    )
                }

                // 4. 校园与出行（2×2 紧凑卡）
                item(key = "campus_life_grid") {
                    SmallTitle(text = "校园与出行")
                    Spacer(modifier = Modifier.height(6.dp))
                    CompactServiceGrid(
                        items = campusLifeItems,
                        onNavigate = onNavigate,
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
                            SmallTitle(text = "信息公告")
                            if (bulletinPreview.hasSubscription) {
                                StatusPill(
                                    text = "已订阅",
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
                                text = "全部",
                                fontSize = 13.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Icon(
                                imageVector = NexioIcons.ChevronForward,
                                contentDescription = "查看全部公告",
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

        PortalQrScanBottomSheet(
            show = showQrScanSheet,
            onDismiss = { showQrScanSheet = false },
        )
    }
}

@Composable
private fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        NexioText(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
private fun ServiceAlertCard(
    alert: ServiceAlert,
    onClick: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(9.dp) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(iconShape)
                    .background(alert.color.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(alert.iconRes),
                    contentDescription = null,
                    tint = alert.color,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = alert.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = alert.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = alert.summary,
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            NexioText(
                text = alert.actionLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = alert.color,
            )
            Icon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = alert.color.copy(alpha = 0.8f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun AssetMetricCard(
    title: String,
    value: String,
    isNumericValue: Boolean,
    subtitle: String,
    @DrawableRes iconRes: Int,
    accent: Color,
    badgeText: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    Card(
        modifier = modifier.pressSpringClickable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(iconShape)
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(iconRes),
                            contentDescription = title,
                            tint = accent,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    NexioText(
                        text = title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (badgeText != null) {
                    StatusPill(text = badgeText, color = accent)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                NexioText(
                    text = value,
                    style = TextStyle(
                        fontSize = if (isNumericValue) 21.sp else 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (badgeText != null) accent else NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CompactServiceGrid(
    items: List<CompactServiceItem>,
    onNavigate: (Destination) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowItems.forEach { item ->
                    CompactServiceCard(
                        item = item,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(item.destination) },
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CompactServiceCard(
    item: CompactServiceItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    Card(
        modifier = modifier.pressSpringClickable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(iconShape)
                        .background(item.accent.copy(alpha = 0.13f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(item.iconRes),
                        contentDescription = item.title,
                        tint = item.accent,
                        modifier = Modifier.size(19.dp),
                    )
                }
                if (item.badgeText != null) {
                    StatusPill(text = item.badgeText, color = item.badgeColor)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                NexioText(
                    text = item.title,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = item.subtitle,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BulletinPreviewCard(
    items: List<BulletinItem>,
    readIds: Set<String>,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onItemClick: (BulletinItem) -> Unit,
    onOpenAll: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val pillShape = remember { ContinuousRoundedRectangle(6.dp) }
    Card(modifier = Modifier.fillMaxWidth()) {
        when {
            items.isEmpty() && isLoading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    repeat(3) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.9f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(NexioTheme.colorScheme.secondaryContainer),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.5f)
                                    .height(11.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(NexioTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)),
                            )
                        }
                    }
                }
            }

            items.isEmpty() && errorMessage != null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    NexioText(
                        text = errorMessage,
                        fontSize = 13.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.weight(1f),
                    )
                    NexioText(
                        text = "重试",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primary,
                        modifier = Modifier
                            .clickable(onClick = onRetry)
                            .padding(start = 12.dp),
                    )
                }
            }

            items.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAll)
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                ) {
                    NexioText(
                        text = "点击查看南信大最新校园公告",
                        fontSize = 13.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            else -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    items.forEachIndexed { index, item ->
                        val isRead = item.id in readIds
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onItemClick(item) }
                                .padding(horizontal = 16.dp, vertical = 13.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            NexioText(
                                text = item.title,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                fontWeight = if (isRead) FontWeight.Normal else FontWeight.Medium,
                                color = if (isRead) {
                                    NexioTheme.colorScheme.onSurfaceVariantSummary
                                } else {
                                    NexioTheme.colorScheme.onSurface
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (item.categoryLabel.isNotBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(pillShape)
                                            .background(primary.copy(alpha = 0.11f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        NexioText(
                                            text = item.categoryLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = primary,
                                        )
                                    }
                                }
                                val meta = listOfNotNull(
                                    item.publisher.takeIf { it.isNotBlank() },
                                    item.publishDate.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                                NexioText(
                                    text = meta,
                                    fontSize = 12.sp,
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
                                    .padding(horizontal = 16.dp)
                                    .height(0.5.dp)
                                    .background(NexioTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            )
                        }
                    }
                }
            }
        }
    }
}
