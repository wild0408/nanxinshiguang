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
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniAuthState
import com.wild0408.nanxinshiguang.data.pocketuni.PocketUniRepository
import com.wild0408.nanxinshiguang.data.repository.CampusCardRepository
import com.wild0408.nanxinshiguang.data.repository.PortalBindingState
import com.wild0408.nanxinshiguang.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.portal.PortalQrScanBottomSheet
import com.wild0408.nanxinshiguang.ui.viewmodel.portal.PortalAccountViewModel
import com.wild0408.nanxinshiguang.ui.viewmodel.service.BulletinViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.util.Locale

private val BoundGreen = Color(0xFF2E9E5B)

private data class ServiceTileItem(
    val title: String,
    val subtitle: String,
    @DrawableRes val iconRes: Int,
    val destination: Destination,
)

@Composable
fun ServiceScreen(
    contentBackdrop: LayerBackdrop,
    onNavigate: (Destination) -> Unit,
    portalViewModel: PortalAccountViewModel = koinViewModel(),
    bulletinViewModel: BulletinViewModel = koinViewModel(),
    pocketUniRepository: PocketUniRepository = koinInject(),
    campusCardRepository: CampusCardRepository = koinInject(),
) {
    val portalState by portalViewModel.state.collectAsStateWithLifecycle()
    val profile by portalViewModel.profile.collectAsStateWithLifecycle()
    val bulletinPreview by bulletinViewModel.previewState.collectAsStateWithLifecycle()
    val puAuthState by pocketUniRepository.authState.collectAsStateWithLifecycle()
    val puCreditSummary by pocketUniRepository.creditSummary.collectAsStateWithLifecycle()
    val cardSummary by campusCardRepository.summaryCacheFlow.collectAsStateWithLifecycle(initialValue = null)
    val primary = NexioTheme.colorScheme.primary
    var showQrScanSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        pocketUniRepository.ensureLoaded()
    }

    val serviceTiles = listOf(
        ServiceTileItem(
            title = stringResource(R.string.title_grade_center),
            subtitle = stringResource(R.string.service_grade_summary),
            iconRes = R.drawable.list_alt_24px,
            destination = Destination.GradeCenter,
        ),
        ServiceTileItem(
            title = "考试安排",
            subtitle = "排考时间地点与考前倒计时",
            iconRes = R.drawable.calendar_today_24px,
            destination = Destination.ExamSchedule,
        ),
        ServiceTileItem(
            title = "空教室查询",
            subtitle = "按教学楼与节次查实时空闲教室",
            iconRes = R.drawable.class_24px,
            destination = Destination.FreeClassroom,
        ),
        ServiceTileItem(
            title = "图书馆",
            subtitle = "馆藏图书检索与当前借阅",
            iconRes = R.drawable.local_library_24px,
            destination = Destination.Library,
        ),
        ServiceTileItem(
            title = stringResource(R.string.title_electricity_center),
            subtitle = stringResource(R.string.service_electricity_summary),
            iconRes = R.drawable.electricity_24px,
            destination = Destination.ElectricityCenter,
        ),
        ServiceTileItem(
            title = stringResource(R.string.title_bus_map),
            subtitle = stringResource(R.string.service_bus_summary),
            iconRes = R.drawable.directions_bus_24px,
            destination = Destination.BusMap,
        ),
    )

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
                top = contentPadding.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. 统一门户身份状态卡（紧凑身份条 + 实时绑定状态点）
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
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = avatarText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = primary,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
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

            // 2. 校园服务可视化磁贴（2 列清爽图标网格 + 弹性按压反馈）
            item(key = "campus_services_grid") {
                SmallTitle(text = "校园服务")
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    serviceTiles.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowItems.forEach { item ->
                                ServiceGridCard(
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

            // 2.25 校园一卡通全宽入口卡片（余额预览 + 账单统计 + 挂失解挂 + 原生充值）
            item(key = "campus_card_banner") {
                val iconShape = remember { ContinuousRoundedRectangle(12.dp) }
                val cardBadgeText = when {
                    cardSummary?.isLost == true -> "已挂失"
                    cardSummary != null -> "¥${String.format(Locale.US, "%.2f", cardSummary!!.elecBalanceYuan)}"
                    else -> "一卡通"
                }
                val cardSubtitle = when {
                    cardSummary != null -> listOfNotNull(
                        cardSummary!!.maskedBankAcc?.let { "农行卡 $it" },
                        "账单统计、挂失解挂与银行卡/扫码充值",
                    ).joinToString(" · ")
                    else -> "查校园卡余额、账单流水、挂失解挂与原生充值"
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSpringClickable(pressedScale = 0.975f) {
                            onNavigate(Destination.CampusCard)
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(iconShape)
                                .background(primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.credit_card_24px),
                                contentDescription = "校园一卡通",
                                tint = primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                NexioText(
                                    text = "校园一卡通",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            when {
                                                cardSummary?.isLost == true -> Color(0xFFD93F3C).copy(alpha = 0.14f)
                                                cardSummary != null -> BoundGreen.copy(alpha = 0.14f)
                                                else -> primary.copy(alpha = 0.11f)
                                            },
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    NexioText(
                                        text = cardBadgeText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = when {
                                            cardSummary?.isLost == true -> Color(0xFFD93F3C)
                                            cardSummary != null -> BoundGreen
                                            else -> primary
                                        },
                                    )
                                }
                            }
                            NexioText(
                                text = cardSubtitle,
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

            // 2.3 校园场馆与空间预约全宽入口卡片
            item(key = "campus_booking_banner") {
                val iconShape = remember { ContinuousRoundedRectangle(12.dp) }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSpringClickable(pressedScale = 0.975f) {
                            onNavigate(Destination.CampusBooking)
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(iconShape)
                                .background(primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.event_available_24px),
                                contentDescription = "场馆预约",
                                tint = primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                NexioText(
                                    text = "场馆预约",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(primary.copy(alpha = 0.11f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    NexioText(
                                        text = "直约 · 签到码",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = primary,
                                    )
                                }
                            }
                            NexioText(
                                text = "羽毛球、网球、乒乓球、台球与功能室在线预约",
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

            // 2.4 PU 第二课堂全宽入口卡片（已登录时直接预览二课总分与分类学分）
            item(key = "pocketuni_banner") {
                val iconShape = remember { ContinuousRoundedRectangle(12.dp) }
                val puLoggedIn = puAuthState is PocketUniAuthState.LoggedIn
                val puBadgeText = when {
                    puLoggedIn && puCreditSummary != null ->
                        "${String.format(Locale.US, "%.2f", puCreditSummary!!.totalCredit)} 学分"
                    puLoggedIn -> "已登录"
                    else -> "口袋校园"
                }
                val puSubtitle = when {
                    puLoggedIn && puCreditSummary != null ->
                        "活动 ${String.format(Locale.US, "%.2f", puCreditSummary!!.activityCredit)} · 成果认定 ${String.format(Locale.US, "%.2f", puCreditSummary!!.applyCredit)} · 校园活动报名"
                    puLoggedIn -> "点击查看二课学分明细与校园活动"
                    else -> "独立账号登录，查二课学分、逛校园活动与报名"
                }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSpringClickable(pressedScale = 0.975f) {
                            onNavigate(Destination.PocketUni)
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(iconShape)
                                .background(primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.favorite_24px),
                                contentDescription = "PU 第二课堂",
                                tint = primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                NexioText(
                                    text = "PU 第二课堂",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (puLoggedIn) BoundGreen.copy(alpha = 0.14f)
                                            else primary.copy(alpha = 0.11f),
                                        )
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    NexioText(
                                        text = puBadgeText,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (puLoggedIn) BoundGreen else primary,
                                    )
                                }
                            }
                            NexioText(
                                text = puSubtitle,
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

            // 2.5 校园地图全宽入口卡片（位于 3×2 服务网格与信息公告之间）
            item(key = "campus_map_banner") {
                val iconShape = remember { ContinuousRoundedRectangle(12.dp) }
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSpringClickable(pressedScale = 0.975f) {
                            onNavigate(Destination.CampusMap)
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(iconShape)
                                .background(primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.map_24px),
                                contentDescription = "校园地图",
                                tint = primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                NexioText(
                                    text = "校园地图",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(primary.copy(alpha = 0.11f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                ) {
                                    NexioText(
                                        text = "校本部",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = primary,
                                    )
                                }
                            }
                            NexioText(
                                text = "高清瓦片导览、400+ 地点检索与校内步行路线",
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

            // 3. 信息公告实时预览（固定 3 条，支持订阅优先展示，点击直达详情或全部列表）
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
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(BoundGreen.copy(alpha = 0.14f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                NexioText(
                                    text = "已订阅",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = BoundGreen,
                                )
                            }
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

@Composable
private fun ServiceGridCard(
    item: ServiceTileItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val iconShape = remember { ContinuousRoundedRectangle(12.dp) }
    Card(
        modifier = modifier.pressSpringClickable(pressedScale = 0.96f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(iconShape)
                    .background(primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(item.iconRes),
                    contentDescription = item.title,
                    tint = primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                NexioText(
                    text = item.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = item.subtitle,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
