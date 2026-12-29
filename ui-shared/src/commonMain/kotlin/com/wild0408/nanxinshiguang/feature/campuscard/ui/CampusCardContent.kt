package com.wild0408.nanxinshiguang.feature.campuscard.ui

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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.core.ui.utils.formatMonthDayHourMinute
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSummaryCache
import com.wild0408.nanxinshiguang.feature.electricity.data.BalanceForecastEngine
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_account_no_format
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_action_electricity
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_action_limit
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_action_lost
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_action_recharge
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_action_unlost
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_balance_label
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_bank_hint_format
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_bill_last_synced
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_bill_syncing
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_bill_syncing_cached
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_bills_empty
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_default_name
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_load_more_format
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_loading_more
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_lost_dialog_confirm
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_lost_dialog_summary
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_lost_dialog_title
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_portal_direct
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_refresh_a11y
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_status_frozen
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_status_lost
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_status_normal
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_status_syncing
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_tab_bills
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_tab_stats
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_title
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_unbound_action
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_unbound_desc
import com.wild0408.nanxinshiguang.uishared.resources.campus_card_unbound_title
import com.wild0408.nanxinshiguang.uishared.resources.service_action_retry
import org.jetbrains.compose.resources.stringResource
import com.haooz.softglass.shape.ContinuousCapsule

internal val CampusCardIncomeGreen = Color(0xFF2E9E5B)
internal val CampusCardDangerRed = Color(0xFFD93F3C)
internal val CampusCardWarnAmber = Color(0xFFE08A1E)

@Composable
fun CampusCardContent(
    state: CampusCardUiState,
    actions: CampusCardActions,
    onOpenPortalBind: () -> Unit,
    onBack: () -> Unit,
    onManageExternally: (() -> Unit)? = null,
    lowThresholdYuan: Double = 20.0,
    onLowThresholdChanged: ((Double) -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    var selectedBill by remember { mutableStateOf<CampusCardBillItem?>(null) }
    var showLostConfirm by remember { mutableStateOf(false) }
    var showLimitSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        ToastManager.show(msg)
        actions.onConsumeToast()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DocumentPageScaffold(
            title = stringResource(Res.string.campus_card_title),
            onBack = onBack,
            endAction = { backdropAlpha, shadowAlpha, backdrop ->
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.onRefreshAll(true)
                    },
                    backdrop = backdrop,
                    icon = NexioIcons.Refresh,
                    contentDescription = stringResource(Res.string.campus_card_refresh_a11y),
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
            },
        ) { contentPadding, scrollBehavior, _ ->
            NexioPullRefreshBox(
                isRefreshing = state.loadingOverview || state.billSyncing,
                onRefresh = { actions.onRefreshAll(true) },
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
                                        text = stringResource(Res.string.campus_card_unbound_title),
                                        style = NexioTheme.textStyles.title4,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                    NexioText(
                                        text = stringResource(Res.string.campus_card_unbound_desc),
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    NexioTextButton(
                                        text = stringResource(Res.string.campus_card_unbound_action),
                                        primary = true,
                                        onClick = onOpenPortalBind,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        return@LazyColumn
                    }

                    item(key = "hero_card") {
                        CampusCardHeroSection(
                            card = state.card,
                            cached = state.cachedSummary,
                            loading = state.loadingOverview,
                            actionLoading = state.actionLoading,
                            onRecharge = actions.onOpenRechargeSheet,
                            onElectricityRecharge = actions.onOpenElectricityRechargeSheet,
                            onLostOrUnlost = {
                                val card = state.card ?: return@CampusCardHeroSection
                                if (onManageExternally != null) onManageExternally()
                                else if (card.isLost) actions.onOpenUnlostKeyboard() else showLostConfirm = true
                            },
                            onEditLimit = onManageExternally ?: { showLimitSheet = true },
                        )
                    }

                    val activeBalance: Double? = state.card?.primaryDisplayBalanceYuan ?: state.cachedSummary?.elecBalanceYuan
                    val cardAlert = activeBalance?.let { bal ->
                        BalanceForecastEngine.evaluateCampusCardAlert(
                            currentBalanceYuan = bal,
                            thresholdYuan = lowThresholdYuan,
                        )
                    }
                    if (cardAlert?.isLowBalance == true || onLowThresholdChanged != null) {
                        item(key = "balance_alert_panel") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (cardAlert?.isLowBalance == true && activeBalance != null) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(ContinuousRoundedRectangle(12.dp))
                                                .background(CampusCardWarnAmber.copy(alpha = 0.12f))
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            NexioText(
                                                text = "余额 ¥${formatDecimal(activeBalance, 2)} 低于 ¥${formatDecimal(lowThresholdYuan, 0)} 预警线",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = CampusCardWarnAmber,
                                                modifier = Modifier.weight(1f),
                                            )
                                            NexioText(
                                                text = "去充值",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = CampusCardWarnAmber,
                                                modifier = Modifier
                                                    .clip(ContinuousCapsule)
                                                    .background(CampusCardWarnAmber.copy(alpha = 0.18f))
                                                    .clickable(onClick = actions.onOpenRechargeSheet)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                    if (onLowThresholdChanged != null) {
                                        val presets = listOf(0.0 to "关闭", 10.0 to "¥10", 20.0 to "¥20", 30.0 to "¥30", 50.0 to "¥50")
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            NexioText(
                                                text = "低余额预警",
                                                fontSize = 11.sp,
                                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                                modifier = Modifier.padding(end = 2.dp),
                                            )
                                            presets.forEach { (value, label) ->
                                                val selected = kotlin.math.abs(lowThresholdYuan - value) < 0.5
                                                Box(
                                                    modifier = Modifier
                                                        .clip(ContinuousCapsule)
                                                        .background(
                                                            if (selected) NexioTheme.colorScheme.primary.copy(alpha = 0.18f)
                                                            else NexioTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                                                        )
                                                        .clickable {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onLowThresholdChanged(value)
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                                ) {
                                                    NexioText(
                                                        text = label,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (selected) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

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
                                        text = stringResource(Res.string.service_action_retry),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable(onClick = { actions.onRefreshAll(true) })
                                            .padding(start = 12.dp),
                                    )
                                }
                            }
                        }
                    }

                    item(key = "tab_bar") {
                        CampusCardTabSwitch(
                            activeTab = state.activeTab,
                            onSelect = actions.onSwitchTab,
                        )
                    }

                    when (state.activeTab) {
                        CampusCardTab.BILLS -> {
                            item(key = "bill_filters") {
                                CampusCardBillFilterSection(
                                    state = state,
                                    onSearchChange = actions.onUpdateSearchQuery,
                                    onSearchSubmit = actions.onSubmitSearch,
                                    onSearchClear = actions.onClearSearch,
                                    onSelectType = actions.onSelectTurnoverType,
                                    onShiftMonth = actions.onShiftBillMonth,
                                    onToggleMonthFilter = actions.onToggleFilterByMonth,
                                )
                            }

                            val lastSyncedAt = state.billLastSyncedAt
                            if (state.billSyncing || lastSyncedAt != null) {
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
                                            state.billSyncing && lastSyncedAt != null ->
                                                stringResource(Res.string.campus_card_bill_syncing_cached)
                                            state.billSyncing -> stringResource(Res.string.campus_card_bill_syncing)
                                            lastSyncedAt != null -> stringResource(
                                                Res.string.campus_card_bill_last_synced,
                                                formatMonthDayHourMinute(lastSyncedAt),
                                            )
                                            else -> ""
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
                                                text = stringResource(Res.string.campus_card_bills_empty),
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
                                                actions.onLoadMoreBills()
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(ContinuousRoundedRectangle(14.dp))
                                                .background(NexioTheme.colorScheme.secondaryContainer)
                                                .clickable(enabled = !state.loadingMoreBills) {
                                                    actions.onLoadMoreBills()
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
                                                    stringResource(Res.string.campus_card_loading_more)
                                                } else {
                                                    stringResource(Res.string.campus_card_load_more_format, state.bills.size, state.billsTotal)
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
                                    onToggleYearly = actions.onSetStatsYearly,
                                    onShiftPeriod = actions.onShiftStatsPeriod,
                                )
                            }
                        }
                    }
                }
            }
        }

        NexioConfirmDialog(
            show = showLostConfirm,
            title = stringResource(Res.string.campus_card_lost_dialog_title),
            summary = stringResource(Res.string.campus_card_lost_dialog_summary, state.card?.account.orEmpty()),
            confirmText = stringResource(Res.string.campus_card_lost_dialog_confirm),
            onConfirm = actions.onLostCard,
            onDismiss = { showLostConfirm = false },
        )

        CampusCardRechargeSheet(
            state = state.rechargeSheet,
            onDismiss = actions.onDismissRechargeSheet,
            onStepBack = actions.onStepBackRechargeSheet,
            onSelectTarget = actions.onUpdateRechargeTarget,
            onAmountChange = actions.onUpdateRechargeAmount,
            onStartEditElecRoom = actions.onStartEditingElecRoom,
            onCancelEditElecRoom = actions.onCancelEditingElecRoom,
            onSelectElecCampus = actions.onSelectElecCampus,
            onSelectElecBuilding = actions.onSelectElecBuilding,
            onSelectElecRoom = actions.onSelectElecRoom,
            onProceedToPayMethod = actions.onProceedToPayMethod,
            onSelectPayMethod = actions.onSelectPayMethod,
            onConfirmPay = actions.onConfirmCashierPay,
            onCheckPaymentNow = actions.onCheckQrPaymentNow,
            onSaveQrCode = actions.onSaveQrCode,
        )

        SecureNumberKeyboardSheet(
            state = state.keyboardDialog,
            onDismiss = actions.onDismissSecureKeyboard,
            onKeyClick = actions.onSecureKeyClick,
            onBackspace = actions.onSecureKeyBackspace,
            onReload = actions.onReloadSecureKeyboard,
        )

        PayLimitEditSheet(
            show = showLimitSheet,
            card = state.card,
            saving = state.actionLoading,
            onDismiss = { showLimitSheet = false },
            onSave = { accType, dayLimit, singleLimit, nonPwdLimit ->
                actions.onModifyPayLimit(accType, dayLimit, singleLimit, nonPwdLimit) {
                    showLimitSheet = false
                }
            },
        )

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
    val balance = card?.primaryDisplayBalanceYuan ?: cached?.elecBalanceYuan ?: cached?.totalCardBalanceYuan
    val isLost = card?.isLost ?: cached?.isLost ?: false
    val isFrozen = card?.isFrozen ?: cached?.isFrozen ?: false
    val cardName = card?.cardName ?: cached?.cardName ?: stringResource(Res.string.campus_card_default_name)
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
                                text = stringResource(Res.string.campus_card_account_no_format, accountNo),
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
                            .clip(ContinuousCapsule)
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
                                isLost -> stringResource(Res.string.campus_card_status_lost)
                                isFrozen -> stringResource(Res.string.campus_card_status_frozen)
                                loading -> stringResource(Res.string.campus_card_status_syncing)
                                else -> stringResource(Res.string.campus_card_status_normal)
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NexioText(
                        text = stringResource(Res.string.campus_card_balance_label),
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                    NexioText(
                        text = if (balance != null) "¥${formatDecimal(balance, 2)}" else "--.--",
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
                        bankHint?.let { stringResource(Res.string.campus_card_bank_hint_format, it) },
                        stringResource(Res.string.campus_card_portal_direct),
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeroActionPill(
                label = stringResource(Res.string.campus_card_action_recharge),
                accent = primary,
                emphasized = true,
                enabled = card != null && !isLost && !actionLoading,
                modifier = Modifier.weight(1f),
                onClick = onRecharge,
            )
            HeroActionPill(
                label = stringResource(Res.string.campus_card_action_electricity),
                accent = CampusCardWarnAmber,
                emphasized = true,
                enabled = !actionLoading,
                modifier = Modifier.weight(1f),
                onClick = onElectricityRecharge,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HeroActionPill(
                label = if (isLost) stringResource(Res.string.campus_card_action_unlost) else stringResource(Res.string.campus_card_action_lost),
                accent = if (isLost) CampusCardIncomeGreen else CampusCardDangerRed,
                emphasized = false,
                enabled = card != null && !actionLoading,
                modifier = Modifier.weight(1f),
                onClick = onLostOrUnlost,
            )
            HeroActionPill(
                label = stringResource(Res.string.campus_card_action_limit),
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
    val tabs = listOf(
        CampusCardTab.BILLS to stringResource(Res.string.campus_card_tab_bills),
        CampusCardTab.STATS to stringResource(Res.string.campus_card_tab_stats),
    )
    NexioSegmentedControl(
        options = tabs.map { (_, title) -> NexioSegmentedOption(label = title) },
        selectedIndex = tabs.indexOfFirst { it.first == activeTab }.coerceAtLeast(0),
        onSelect = { idx -> tabs.getOrNull(idx)?.first?.let(onSelect) },
    )
}
