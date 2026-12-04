package com.wild0408.nanxinshiguang.ui.service

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.Destination
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardAccount
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardBillItem
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardCategoryStat
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardTrendPoint
import com.wild0408.nanxinshiguang.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.ui.viewmodel.service.CampusCardTab
import com.wild0408.nanxinshiguang.ui.viewmodel.service.CampusCardUiState
import com.wild0408.nanxinshiguang.ui.viewmodel.service.CampusCardViewModel
import org.koin.compose.viewmodel.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatBillSyncTime(timestamp: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

private val IncomeGreen = Color(0xFF2E9E5B)
private val DangerRed = Color(0xFFD93F3C)
private val WarnAmber = Color(0xFFE08A1E)

private val ChartPalette = listOf(
    Color(0xFF2F6FED),
    Color(0xFF2E9E5B),
    Color(0xFFE08A1E),
    Color(0xFF9C51B6),
    Color(0xFF00ACC1),
    Color(0xFFE55353),
)

@Composable
fun CampusCardScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: CampusCardViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    var selectedBill by remember { mutableStateOf<CampusCardBillItem?>(null) }
    var showLostConfirm by remember { mutableStateOf(false) }
    var showLimitSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        ToastManager.show(msg)
        viewModel.consumeToast()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DocumentPageScaffold(
            title = "校园一卡通",
            onBack = onBack,
            endAction = { backdropAlpha, shadowAlpha, backdrop ->
                IconButton(
                    onClick = { viewModel.refreshAll(forceNetwork = true) },
                    backdrop = backdrop,
                    icon = NexioIcons.Refresh,
                    contentDescription = "刷新一卡通数据",
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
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
                    bottom = contentPadding.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (state.notLoggedIn) {
                    item(key = "not_logged_in") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioText(
                                    text = "未绑定南信大统一认证",
                                    style = NexioTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = "绑定后可查看校园卡余额、账单流水、消费统计、一键挂失/解挂及银行卡/微信/支付宝原生充值。",
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = "前往绑定统一认证",
                                    primary = true,
                                    onClick = { onNavigate(Destination.PortalBind) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    return@LazyColumn
                }

                // 1. 顶部实体感校园卡面 + 快捷操作
                item(key = "hero_card") {
                    CampusCardHeroSection(
                        card = state.card,
                        cached = state.cachedSummary,
                        loading = state.loadingOverview,
                        actionLoading = state.actionLoading,
                        onRecharge = viewModel::openRechargeSheet,
                        onElectricityRecharge = viewModel::openElectricityRechargeSheet,
                        onLostOrUnlost = {
                            val card = state.card ?: return@CampusCardHeroSection
                            if (card.isLost) viewModel.openUnlostKeyboard() else showLostConfirm = true
                        },
                        onEditLimit = { showLimitSheet = true },
                    )
                }

                // 错误提示条（不影响缓存展示）
                state.error?.let { err ->
                    item(key = "error_banner") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                NexioText(
                                    text = err,
                                    fontSize = 13.sp,
                                    color = DangerRed,
                                    modifier = Modifier.weight(1f),
                                )
                                NexioText(
                                    text = "重试",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable(onClick = { viewModel.refreshAll(forceNetwork = true) })
                                        .padding(start = 12.dp),
                                )
                            }
                        }
                    }
                }

                // 2. 分段切换：账单流水 / 消费统计
                item(key = "tab_bar") {
                    CampusCardTabSwitch(
                        activeTab = state.activeTab,
                        onSelect = viewModel::switchTab,
                    )
                }

                when (state.activeTab) {
                    CampusCardTab.BILLS -> {
                        item(key = "bill_filters") {
                            BillFilterSection(
                                state = state,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSearchSubmit = viewModel::submitSearch,
                                onSearchClear = viewModel::clearSearch,
                                onSelectType = viewModel::selectTurnoverType,
                                onShiftMonth = viewModel::shiftBillMonth,
                                onToggleMonthFilter = viewModel::toggleFilterByMonth,
                            )
                        }

                        if (state.billSyncing || state.billLastSyncedAt != null) {
                            item(key = "bill_sync_status") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (state.billSyncing) {
                                        CircularProgressIndicator(size = 14.dp)
                                    }
                                    val syncText = when {
                                        state.billSyncing && state.billLastSyncedAt != null ->
                                            "正在更新，当前显示本地账单"
                                        state.billSyncing -> "正在同步账单"
                                        else -> "上次更新 ${formatBillSyncTime(state.billLastSyncedAt!!)}"
                                    }
                                    NexioText(
                                        text = syncText,
                                        fontSize = 12.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }

                        if (state.loadingBills && state.bills.isEmpty()) {
                            item(key = "bills_loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                        } else if (state.bills.isEmpty()) {
                            item(key = "bills_empty") {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 32.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioText(
                                            text = "当前筛选条件下暂无账单记录",
                                            fontSize = 13.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.bills, key = { it.orderId }) { bill ->
                                BillRowCard(
                                    item = bill,
                                    onClick = { selectedBill = bill },
                                )
                            }

                            if (state.billsNextPage > 0 && state.bills.size < state.billsTotal) {
                                item(key = "load_more") {
                                    LaunchedEffect(state.bills.size) {
                                        if (!state.loadingBills && !state.loadingMoreBills) {
                                            viewModel.loadBills(reset = false)
                                        }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(ContinuousRoundedRectangle(14.dp))
                                            .background(NexioTheme.colorScheme.secondaryContainer)
                                            .clickable(enabled = !state.loadingMoreBills) {
                                                viewModel.loadBills(reset = false)
                                            }
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (state.loadingMoreBills) {
                                            CircularProgressIndicator(size = 16.dp)
                                        }
                                        NexioText(
                                            text = if (state.loadingMoreBills) {
                                                "正在加载更多..."
                                            } else {
                                                "加载更多（${state.bills.size}/${state.billsTotal}）"
                                            },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = NexioTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CampusCardTab.STATS -> {
                        item(key = "stats_section") {
                            StatsSection(
                                state = state,
                                onToggleYearly = viewModel::setStatsYearly,
                                onShiftPeriod = viewModel::shiftStatsPeriod,
                            )
                        }
                    }
                }
            }
        }

        // 挂失二次确认弹窗（NexioUI 官方 OverlayDialog）
        NexioConfirmDialog(
            show = showLostConfirm,
            title = "确认挂失校园卡？",
            summary = "挂失后校园卡（账号 ${state.card?.account.orEmpty()}）将立即暂停刷卡消费，后续可通过本页「安全键盘解挂」恢复使用。",
            confirmText = "确认挂失",
            onConfirm = viewModel::lostCard,
            onDismiss = { showLostConfirm = false },
        )

        // 充值 BlurBottomSheet（电子账户充值 + 宿舍电费充值）
        CampusCardRechargeSheet(
            state = state.rechargeSheet,
            onDismiss = viewModel::dismissRechargeSheet,
            onStepBack = viewModel::stepBackRechargeSheet,
            onSelectTarget = viewModel::updateRechargeTarget,
            onAmountChange = viewModel::updateRechargeAmount,
            onStartEditElecRoom = viewModel::startEditingElecRoom,
            onCancelEditElecRoom = viewModel::cancelEditingElecRoom,
            onSelectElecCampus = viewModel::selectElecCampus,
            onSelectElecBuilding = viewModel::selectElecBuilding,
            onSelectElecRoom = viewModel::selectElecRoom,
            onProceedToPayMethod = viewModel::proceedToPayMethod,
            onSelectPayMethod = viewModel::selectPayMethod,
            onConfirmPay = viewModel::confirmCashierPay,
            onCheckPaymentNow = viewModel::checkQrPaymentNow,
        )

        // 安全数字键盘 BlurBottomSheet
        SecureNumberKeyboardSheet(
            state = state.keyboardDialog,
            onDismiss = viewModel::dismissSecureKeyboard,
            onKeyClick = viewModel::onSecureKeyClick,
            onBackspace = viewModel::onSecureKeyBackspace,
            onReload = viewModel::reloadSecureKeyboard,
        )

        // 消费限额 BlurBottomSheet
        PayLimitEditSheet(
            show = showLimitSheet,
            card = state.card,
            saving = state.actionLoading,
            onDismiss = { showLimitSheet = false },
            onSave = { accType, dayLimit, singleLimit, nonPwdLimit ->
                viewModel.modifyPayLimit(accType, dayLimit, singleLimit, nonPwdLimit) {
                    showLimitSheet = false
                }
            },
        )

        // 单笔账单详情 BlurBottomSheet
        BillDetailSheet(
            item = selectedBill,
            onDismiss = { selectedBill = null },
        )
    }
}

@Composable
private fun CampusCardHeroSection(
    card: CampusCardAccount?,
    cached: CampusCardSummaryCache?,
    loading: Boolean,
    actionLoading: Boolean,
    onRecharge: () -> Unit,
    onElectricityRecharge: () -> Unit,
    onLostOrUnlost: () -> Unit,
    onEditLimit: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    // 主显示余额改为电子账户余额（平时实际使用的余额）
    val balance = card?.primaryDisplayBalanceYuan ?: cached?.elecBalanceYuan ?: cached?.totalCardBalanceYuan
    val isLost = card?.isLost ?: cached?.isLost ?: false
    val isFrozen = card?.isFrozen ?: cached?.isFrozen ?: false
    val cardName = card?.cardName ?: cached?.cardName ?: "南京信息工程大学校园卡"
    val accountNo = card?.account ?: cached?.account.orEmpty()
    val bankHint = card?.maskedBankAcc ?: cached?.maskedBankAcc

    val cardShape = remember { ContinuousRoundedRectangle(22.dp) }
    val gradientColors = if (isLost || isFrozen) {
        listOf(Color(0xFF4B5563), Color(0xFF374151))
    } else {
        listOf(primary, primary.copy(alpha = 0.82f))
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(Brush.linearGradient(gradientColors))
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = cardName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                        if (accountNo.isNotBlank()) {
                            NexioText(
                                text = "卡号 $accountNo",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                when {
                                    isLost -> DangerRed.copy(alpha = 0.9f)
                                    isFrozen -> WarnAmber.copy(alpha = 0.9f)
                                    else -> Color.White.copy(alpha = 0.22f)
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        NexioText(
                            text = when {
                                isLost -> "已挂失"
                                isFrozen -> "已冻结"
                                loading -> "同步中"
                                else -> "正常"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NexioText(
                        text = "电子账户余额（元）",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                    NexioText(
                        text = if (balance != null) String.format(Locale.US, "¥%.2f", balance) else "--.--",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val subMeta = listOfNotNull(
                        bankHint?.let { "农行卡 $it" },
                        "统一身份认证直连",
                    ).joinToString(" · ")
                    NexioText(
                        text = subMeta,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.84f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 第一行：一卡通充值 + 缴电费
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeroActionPill(
                label = "充值电子账户",
                accent = primary,
                emphasized = true,
                enabled = card != null && !isLost && !actionLoading,
                modifier = Modifier.weight(1f),
                onClick = onRecharge,
            )
            HeroActionPill(
                label = "缴宿舍电费",
                accent = Color(0xFFE08A1E),
                emphasized = true,
                enabled = !actionLoading,
                modifier = Modifier.weight(1f),
                onClick = onElectricityRecharge,
            )
        }

        // 第二行：挂失/解挂 + 消费限额
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeroActionPill(
                label = if (isLost) "解挂校园卡" else "挂失校园卡",
                accent = if (isLost) IncomeGreen else DangerRed,
                emphasized = false,
                enabled = card != null && !actionLoading,
                modifier = Modifier.weight(1f),
                onClick = onLostOrUnlost,
            )
            HeroActionPill(
                label = "消费限额",
                accent = NexioTheme.colorScheme.onSurface,
                emphasized = false,
                enabled = card != null && !actionLoading,
                modifier = Modifier.weight(1f),
                onClick = onEditLimit,
            )
        }
    }
}

@Composable
private fun HeroActionPill(
    label: String,
    accent: Color,
    emphasized: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = remember { ContinuousRoundedRectangle(14.dp) }
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                when {
                    emphasized && enabled -> accent
                    emphasized -> accent.copy(alpha = 0.45f)
                    else -> NexioTheme.colorScheme.surfaceContainer
                },
            )
            .pressSpringClickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = when {
                emphasized -> NexioTheme.colorScheme.onPrimary
                enabled -> accent
                else -> NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f)
            },
            maxLines = 1,
        )
    }
}

@Composable
private fun CampusCardTabSwitch(
    activeTab: CampusCardTab,
    onSelect: (CampusCardTab) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(CampusCardTab.BILLS to "账单流水", CampusCardTab.STATS to "消费统计").forEach { (tab, title) ->
                val selected = tab == activeTab
                val bg by animateColorAsState(
                    targetValue = if (selected) NexioTheme.colorScheme.primary else Color.Transparent,
                    label = "cardTabBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                    label = "cardTabFg",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = title,
                        style = NexioTheme.textStyles.body2,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun BillFilterSection(
    state: CampusCardUiState,
    onSearchChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSearchClear: () -> Unit,
    onSelectType: (String?) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onToggleMonthFilter: (Boolean) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val hasSearchKeyword = state.searchQuery.trim().isNotEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 搜索栏（与 PocketUniScreen 规范一致：Card + NexioUI TextField + NexioTextButton）
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = state.searchQuery,
                        onValueChange = onSearchChange,
                        label = "搜索商户、食堂或交易摘要",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.searchQuery.isNotEmpty()) {
                        NexioTextButton(
                            text = "清空",
                            onClick = onSearchClear,
                        )
                    }
                    NexioTextButton(
                        text = "搜索",
                        onClick = onSearchSubmit,
                        primary = true,
                    )
                }
                if (hasSearchKeyword) {
                    NexioText(
                        text = "关键词搜索将全局检索所有时间与交易类型",
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        // 月份切换 + 区间汇总
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.surfaceContainer)
                        .clickable { onShiftMonth(-1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NexioIcons.ChevronBackward,
                        contentDescription = "上个月",
                        tint = NexioTheme.colorScheme.onSurface,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (state.filterByMonth) primary.copy(alpha = 0.12f)
                            else NexioTheme.colorScheme.surfaceContainer,
                        )
                        .clickable { onToggleMonthFilter(!state.filterByMonth) }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    NexioText(
                        text = if (state.filterByMonth) state.selectedYearMonth else "全部时间",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.filterByMonth) primary else NexioTheme.colorScheme.onSurface,
                    )
                }
                val canGoNextBillMonth = state.canShiftBillMonthForward
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.surfaceContainer)
                        .clickable(enabled = canGoNextBillMonth) { onShiftMonth(1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = "下个月",
                        tint = if (canGoNextBillMonth) {
                            NexioTheme.colorScheme.onSurface
                        } else {
                            NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.32f)
                        },
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            NexioText(
                text = "支出 ¥${String.format(Locale.US, "%.2f", state.billSummary.expensesYuan)} · 收入 ¥${String.format(Locale.US, "%.2f", state.billSummary.incomeYuan)}",
                fontSize = 11.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }

        // 交易类型横向筛选条
        if (state.turnoverTypes.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChipPill(
                    label = "全部类型",
                    selected = state.selectedTypeId == null,
                    onClick = { onSelectType(null) },
                )
                state.turnoverTypes.forEach { type ->
                    FilterChipPill(
                        label = type.name,
                        selected = state.selectedTypeId == type.id,
                        onClick = { onSelectType(type.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) NexioTheme.colorScheme.primary
                else NexioTheme.colorScheme.surfaceContainer,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        NexioText(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun BillRowCard(
    item: CampusCardBillItem,
    onClick: () -> Unit,
) {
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
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NexioText(
                    text = item.resume,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    item.jnDateTime.takeIf { it.isNotBlank() },
                    item.payName.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                NexioText(
                    text = meta,
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val sign = if (item.isIncome) "+" else "-"
                NexioText(
                    text = "${sign}¥${String.format(Locale.US, "%.2f", item.tranAmtYuan)}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (item.isIncome) IncomeGreen else NexioTheme.colorScheme.onSurface,
                )
                item.cardBalanceYuan?.let { bal ->
                    NexioText(
                        text = "余 ¥${String.format(Locale.US, "%.2f", bal)}",
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsSection(
    state: CampusCardUiState,
    onToggleYearly: (Boolean) -> Unit,
    onShiftPeriod: (Int) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val periodTitle = if (state.statsYearly) {
        "${state.statsYear} 年"
    } else {
        String.format(Locale.US, "%04d 年 %02d 月", state.statsYear, state.statsMonth)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 周期切换栏
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.surfaceContainer)
                        .clickable { onShiftPeriod(-1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NexioIcons.ChevronBackward,
                        contentDescription = "上一周期",
                        tint = NexioTheme.colorScheme.onSurface,
                        modifier = Modifier.size(15.dp),
                    )
                }
                NexioText(
                    text = periodTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                val canGoNextStats = state.canShiftStatsPeriodForward
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.surfaceContainer)
                        .clickable(enabled = canGoNextStats) { onShiftPeriod(1) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = NexioIcons.ChevronForward,
                        contentDescription = "下一周期",
                        tint = if (canGoNextStats) {
                            NexioTheme.colorScheme.onSurface
                        } else {
                            NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.32f)
                        },
                        modifier = Modifier.size(15.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChipPill(label = "按月", selected = !state.statsYearly, onClick = { onToggleYearly(false) })
                FilterChipPill(label = "按年", selected = state.statsYearly, onClick = { onToggleYearly(true) })
            }
        }

        // 收支概览双卡
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NexioText(
                        text = "总支出",
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = "¥${String.format(Locale.US, "%.2f", state.statsSummary.expensesYuan)}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
            }
            Card(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    NexioText(
                        text = "总收入/充值",
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = "¥${String.format(Locale.US, "%.2f", state.statsSummary.incomeYuan)}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = IncomeGreen,
                    )
                }
            }
        }

        if (state.statsLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            return
        }

        // 趋势柱状图
        SmallTitle(text = if (state.statsYearly) "月度支出趋势" else "每日支出趋势")
        Card(modifier = Modifier.fillMaxWidth()) {
            ExpenseBarChart(
                points = state.trendPoints,
                barColor = primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )
        }

        // 分类占比环形图 + 排行
        SmallTitle(text = "消费分类占比")
        Card(modifier = Modifier.fillMaxWidth()) {
            ExpenseCategoryDonutCard(
                categories = state.expenseCategories,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )
        }
    }
}

@Composable
private fun ExpenseBarChart(
    points: List<CampusCardTrendPoint>,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    val maxVal = remember(points) { points.maxOfOrNull { it.expenseYuan }?.coerceAtLeast(1.0) ?: 1.0 }
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    if (points.isEmpty() || points.all { it.expenseYuan <= 0.0 }) {
        Box(
            modifier = modifier.height(120.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = "本周期暂无支出数据",
                fontSize = 13.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        return
    }
    val selectedPoint = selectedIndex?.let { points.getOrNull(it) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (selectedPoint != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = selectedPoint.dateKey,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                val summary = buildString {
                    append("支出 ¥${String.format(Locale.US, "%.2f", selectedPoint.expenseYuan)}")
                    if (selectedPoint.incomeYuan > 0.0) {
                        append(" · 收入 ¥${String.format(Locale.US, "%.2f", selectedPoint.incomeYuan)}")
                    }
                }
                NexioText(
                    text = summary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = barColor,
                )
            }
        }
        val gridColor = NexioTheme.colorScheme.outline.copy(alpha = 0.16f)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val count = points.size
                        if (count <= 0 || size.width <= 0) return@detectTapGestures
                        val idx = ((offset.x / size.width) * count).toInt().coerceIn(0, count - 1)
                        selectedIndex = if (selectedIndex == idx) null else idx
                    }
                },
        ) {
            val count = points.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.56f).coerceIn(4f, 28f)
            // 两条水平参考线
            drawLine(gridColor, Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 1f)
            drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 1f)

            points.forEachIndexed { idx, pt ->
                val ratio = (pt.expenseYuan / maxVal).toFloat().coerceIn(0f, 1f)
                val barH = (size.height - 8f) * ratio
                if (barH > 1f) {
                    val left = idx * slotW + (slotW - barW) / 2f
                    val color = if (selectedIndex == null || selectedIndex == idx) {
                        barColor
                    } else {
                        barColor.copy(alpha = 0.30f)
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, size.height - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = points.first().label,
                fontSize = 11.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = if (selectedPoint == null) {
                    "峰值 ¥${String.format(Locale.US, "%.2f", maxVal)} · 点柱查明细"
                } else {
                    "再次点击取消选中"
                },
                fontSize = 11.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = points.last().label,
                fontSize = 11.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun ExpenseCategoryDonutCard(
    categories: List<CampusCardCategoryStat>,
    modifier: Modifier = Modifier,
) {
    val total = remember(categories) { categories.sumOf { it.amountYuan } }
    if (categories.isEmpty() || total <= 0.0) {
        Box(
            modifier = modifier.height(100.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = "本周期暂无分类支出统计",
                fontSize = 13.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        return
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Canvas(modifier = Modifier.size(116.dp)) {
            val stroke = 20.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            var startAngle = -90f
            categories.forEachIndexed { idx, cat ->
                val sweep = ((cat.amountYuan / total) * 360.0).toFloat()
                if (sweep > 0.5f) {
                    drawArc(
                        color = ChartPalette[idx % ChartPalette.size],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Butt),
                    )
                    startAngle += sweep
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.take(6).forEachIndexed { idx, cat ->
                val pct = (cat.amountYuan / total * 100.0)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ChartPalette[idx % ChartPalette.size]),
                        )
                        NexioText(
                            text = cat.name,
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    NexioText(
                        text = "¥${String.format(Locale.US, "%.1f", cat.amountYuan)} (${String.format(Locale.US, "%.0f", pct)}%)",
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}
