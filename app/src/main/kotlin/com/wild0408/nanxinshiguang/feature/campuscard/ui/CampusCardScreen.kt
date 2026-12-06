package com.wild0408.nanxinshiguang.feature.campuscard.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import org.koin.compose.viewmodel.koinViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatBillSyncTime(timestamp: Long): String =
    SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

internal val CampusCardIncomeGreen = Color(0xFF2E9E5B)
internal val CampusCardDangerRed = Color(0xFFD93F3C)
internal val CampusCardWarnAmber = Color(0xFFE08A1E)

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

    LifecycleResumeEffect(Unit) {
        viewModel.refreshOverviewOnResume()
        onPauseOrDispose {}
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        ToastManager.show(msg)
        viewModel.consumeToast()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DocumentPageScaffold(
            title = stringResource(R.string.campus_card_title),
            onBack = onBack,
            endAction = { backdropAlpha, shadowAlpha, backdrop ->
                IconButton(
                    onClick = { viewModel.refreshAll(forceNetwork = true) },
                    backdrop = backdrop,
                    icon = NexioIcons.Refresh,
                    contentDescription = stringResource(R.string.campus_card_refresh_a11y),
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
            },
        ) { contentPadding, scrollBehavior, _ ->
            NexioPullRefreshBox(
                isRefreshing = state.loadingOverview || state.billSyncing,
                onRefresh = { viewModel.refreshAll(forceNetwork = true) },
                indicatorTopPadding = contentPadding.calculateTopPadding(),
                modifier = Modifier.fillMaxSize(),
            ) {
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
                                    text = stringResource(R.string.campus_card_unbound_title),
                                    style = NexioTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = stringResource(R.string.campus_card_unbound_desc),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = stringResource(R.string.campus_card_unbound_action),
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
                                    color = CampusCardDangerRed,
                                    modifier = Modifier.weight(1f),
                                )
                                NexioText(
                                    text = stringResource(R.string.service_action_retry),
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
                            CampusCardBillFilterSection(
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
                                            stringResource(R.string.campus_card_bill_syncing_cached)
                                        state.billSyncing -> stringResource(R.string.campus_card_bill_syncing)
                                        else -> stringResource(R.string.campus_card_bill_last_synced, formatBillSyncTime(state.billLastSyncedAt!!))
                                    }
                                    NexioText(
                                        text = syncText,
                                        style = TextStyle(
                                            fontSize = 12.sp,
                                            fontFeatureSettings = TabularNumberFontFeature,
                                        ),
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }

                        if ((state.loadingBills || state.billSyncing) && state.bills.isEmpty()) {
                            item(key = "bills_loading") {
                                NexioSkeletonListCard(rows = 4)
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
                                            text = stringResource(R.string.campus_card_bills_empty),
                                            fontSize = 13.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        } else {
                            items(state.bills, key = { it.orderId }) { bill ->
                                CampusCardBillRowCard(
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
                                                stringResource(R.string.campus_card_loading_more)
                                            } else {
                                                stringResource(R.string.campus_card_load_more_format, state.bills.size, state.billsTotal)
                                            },
                                            style = TextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = TabularNumberFontFeature,
                                            ),
                                            color = NexioTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CampusCardTab.STATS -> {
                        item(key = "stats_section") {
                            CampusCardStatsSection(
                                state = state,
                                onToggleYearly = viewModel::setStatsYearly,
                                onShiftPeriod = viewModel::shiftStatsPeriod,
                            )
                        }
                    }
                }
            }
            }
        }

        // 挂失二次确认弹窗（NexioUI 官方 OverlayDialog）
        NexioConfirmDialog(
            show = showLostConfirm,
            title = stringResource(R.string.campus_card_lost_dialog_title),
            summary = stringResource(R.string.campus_card_lost_dialog_summary, state.card?.account.orEmpty()),
            confirmText = stringResource(R.string.campus_card_lost_dialog_confirm),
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
    val cardName = card?.cardName ?: cached?.cardName ?: stringResource(R.string.campus_card_default_name)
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
                .semantics(mergeDescendants = true) {}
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
                                text = stringResource(R.string.campus_card_account_no_format, accountNo),
                                style = TextStyle(
                                    fontSize = 12.sp,
                                    fontFeatureSettings = TabularNumberFontFeature,
                                ),
                                color = Color.White.copy(alpha = 0.78f),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                when {
                                    isLost -> CampusCardDangerRed.copy(alpha = 0.9f)
                                    isFrozen -> CampusCardWarnAmber.copy(alpha = 0.9f)
                                    else -> Color.White.copy(alpha = 0.22f)
                                },
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        NexioText(
                            text = when {
                                isLost -> stringResource(R.string.campus_card_status_lost)
                                isFrozen -> stringResource(R.string.campus_card_status_frozen)
                                loading -> stringResource(R.string.campus_card_status_syncing)
                                else -> stringResource(R.string.campus_card_status_normal)
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NexioText(
                        text = stringResource(R.string.campus_card_balance_label),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                    NexioText(
                        text = if (balance != null) String.format(Locale.US, "¥%.2f", balance) else "--.--",
                        style = TextStyle(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = Color.White,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val subMeta = listOfNotNull(
                        bankHint?.let { stringResource(R.string.campus_card_bank_hint_format, it) },
                        stringResource(R.string.campus_card_portal_direct),
                    ).joinToString(" · ")
                    NexioText(
                        text = subMeta,
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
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
                label = stringResource(R.string.campus_card_action_recharge),
                accent = primary,
                emphasized = true,
                enabled = card != null && !isLost && !actionLoading,
                modifier = Modifier.weight(1f),
                onClick = onRecharge,
            )
            HeroActionPill(
                label = stringResource(R.string.campus_card_action_electricity),
                accent = CampusCardWarnAmber,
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
                label = if (isLost) stringResource(R.string.campus_card_action_unlost) else stringResource(R.string.campus_card_action_lost),
                accent = if (isLost) CampusCardIncomeGreen else CampusCardDangerRed,
                emphasized = false,
                enabled = card != null && !actionLoading,
                modifier = Modifier.weight(1f),
                onClick = onLostOrUnlost,
            )
            HeroActionPill(
                label = stringResource(R.string.campus_card_action_limit),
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
    val haptic = LocalHapticFeedback.current
    val tabs = listOf(
        CampusCardTab.BILLS to stringResource(R.string.campus_card_tab_bills),
        CampusCardTab.STATS to stringResource(R.string.campus_card_tab_stats),
    )
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            tabs.forEach { (tab, title) ->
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
                        .clickable {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelect(tab)
                        }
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
