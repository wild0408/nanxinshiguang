package com.wild0408.nanxinshiguang.feature.campuscard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.campuscard.data.CashierPayMethod
import com.wild0408.nanxinshiguang.feature.campuscard.data.ElecLocationOption

@Composable
internal fun CampusCardRechargeSheet(
    state: RechargeSheetState,
    onDismiss: () -> Unit,
    onStepBack: () -> Unit,
    onSelectTarget: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onStartEditElecRoom: () -> Unit,
    onCancelEditElecRoom: () -> Unit,
    onSelectElecCampus: (ElecLocationOption) -> Unit,
    onSelectElecBuilding: (ElecLocationOption) -> Unit,
    onSelectElecRoom: (ElecLocationOption) -> Unit,
    onProceedToPayMethod: () -> Unit,
    onSelectPayMethod: (CashierPayMethod) -> Unit,
    onConfirmPay: () -> Unit,
    onCheckPaymentNow: () -> Unit,
    onSaveQrCode: ((qrUrl: String, fileName: String) -> Unit)? = null,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val canStepBack = state.step == RechargeStep.PAY_METHOD || state.step == RechargeStep.QR_CODE

    val sheetTitle = when (state.step) {
        RechargeStep.AMOUNT -> if (state.mode == RechargeMode.ELECTRICITY) "宿舍电费充值" else "电子账户充值"
        RechargeStep.PAY_METHOD -> "选择支付方式"
        RechargeStep.QR_CODE -> state.qrPayMethodName.ifBlank { "扫码支付" }
        RechargeStep.RESULT -> if (state.resultSuccess) "支付结果" else "支付状态"
    }

    BlurBottomSheet(
        show = state.visible,
        title = sheetTitle,
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            if (canStepBack) {
                CampusCardSheetBackAction(onStepBack)
            } else {
                CampusCardSheetCloseAction(onDismiss)
            }
        },
        endAction = if (canStepBack) {
            { CampusCardSheetCloseAction(onDismiss, modifier = Modifier.padding(end = 16.dp)) }
        } else {
            null
        },
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight() else Modifier)
                .desktopWheelScrollAndBounce()
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (state.step) {
                RechargeStep.AMOUNT -> CampusCardRechargeAmountStep(
                    state = state,
                    onSelectTarget = onSelectTarget,
                    onAmountChange = onAmountChange,
                    onStartEditElecRoom = onStartEditElecRoom,
                    onCancelEditElecRoom = onCancelEditElecRoom,
                    onSelectElecCampus = onSelectElecCampus,
                    onSelectElecBuilding = onSelectElecBuilding,
                    onSelectElecRoom = onSelectElecRoom,
                    onProceedToPayMethod = onProceedToPayMethod,
                )

                RechargeStep.PAY_METHOD -> CampusCardRechargePayMethodStep(
                    state = state,
                    onSelectPayMethod = onSelectPayMethod,
                    onConfirmPay = onConfirmPay,
                )

                RechargeStep.QR_CODE -> CampusCardRechargeQrCodeStep(
                    state = state,
                    onCheckPaymentNow = onCheckPaymentNow,
                    onSaveQrCode = onSaveQrCode,
                )

                RechargeStep.RESULT -> CampusCardRechargeResultStep(
                    state = state,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun CampusCardRechargeAmountStep(
    state: RechargeSheetState,
    onSelectTarget: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onStartEditElecRoom: () -> Unit,
    onCancelEditElecRoom: () -> Unit,
    onSelectElecCampus: (ElecLocationOption) -> Unit,
    onSelectElecBuilding: (ElecLocationOption) -> Unit,
    onSelectElecRoom: (ElecLocationOption) -> Unit,
    onProceedToPayMethod: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary

    if (state.mode == RechargeMode.ELECTRICITY) {
        CampusCardElectricityRoomPickerSection(
            state = state,
            onStartEdit = onStartEditElecRoom,
            onCancelEdit = onCancelEditElecRoom,
            onSelectCampus = onSelectElecCampus,
            onSelectBuilding = onSelectElecBuilding,
            onSelectRoom = onSelectElecRoom,
        )
    } else if (state.targets.isNotEmpty()) {
        NexioText(
            text = "充入电子账户",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.targets.forEach { target ->
                val selected = target.id == state.selectedTargetId
                val shape = ContinuousRoundedRectangle(14.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            if (selected) primary.copy(alpha = 0.12f)
                            else NexioTheme.colorScheme.surfaceContainer,
                        )
                        .border(
                            width = if (selected) 1.2.dp else 0.5.dp,
                            color = if (selected) primary else NexioTheme.colorScheme.outline.copy(alpha = 0.2f),
                            shape = shape,
                        )
                        .clickable(enabled = !target.isLost) { onSelectTarget(target.id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        NexioText(
                            text = target.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        NexioText(
                            text = if (target.isLost) "已挂失，暂不可充值" else "当前余额 ¥${formatDecimal(target.balanceYuan, 2)}",
                            fontSize = 12.sp,
                            color = if (target.isLost) CampusCardDangerRed else NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (selected) primary else Color.Transparent)
                            .border(
                                1.5.dp,
                                if (selected) primary else NexioTheme.colorScheme.outline.copy(alpha = 0.5f),
                                CircleShape,
                            ),
                    )
                }
            }
        }
    }

    NexioText(
        text = "充值金额（元）",
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
    )
    if (state.feeConfig == null && state.loading) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(size = 18.dp)
            NexioText(
                text = "正在加载充值档位...",
                fontSize = 13.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    } else {
        val quickAmounts = state.feeConfig?.quickAmounts ?: listOf(10.0, 50.0, 100.0)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            quickAmounts.chunked(4).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { amt ->
                        val amtText = if (amt % 1.0 == 0.0) amt.toLong().toString() else formatDecimal(amt, 2)
                        val selected = state.amountInput == amtText
                        NexioTextButton(
                            text = "¥$amtText",
                            onClick = { onAmountChange(amtText) },
                            primary = selected,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

    if (state.feeConfig?.allowCustomInput != false) {
        TextField(
            value = state.amountInput,
            onValueChange = onAmountChange,
            label = "自定义金额（元）",
            useLabelAsPlaceholder = true,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    state.error?.let { err ->
        NexioText(text = err, fontSize = 13.sp, color = CampusCardDangerRed)
    }

    NexioTextButton(
        text = when {
            state.loading && state.feeConfig == null -> "正在加载配置..."
            state.loading -> "正在生成订单..."
            else -> "下一步：选择支付方式"
        },
        enabled = !state.loading,
        primary = true,
        onClick = onProceedToPayMethod,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun CampusCardRechargePayMethodStep(
    state: RechargeSheetState,
    onSelectPayMethod: (CashierPayMethod) -> Unit,
    onConfirmPay: () -> Unit,
) {
    val platformHost = LocalPlatformUiHost.current
    val primary = NexioTheme.colorScheme.primary
    val order = state.orderInfo ?: return

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NexioText(
                text = order.title,
                fontSize = 13.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            NexioText(
                text = "¥${formatDecimal(order.tranAmtYuan, 2)}",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = NexioTheme.colorScheme.onSurface,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.clickable {
                    platformHost.copyText("订单号", order.orderId, sensitive = true)
                    ToastManager.show("已复制订单号")
                },
            ) {
                NexioText(
                    text = "订单号 ${order.orderId}",
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                NexioText(
                    text = "复制",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = primary,
                )
            }
        }
    }

    NexioText(
        text = "可用支付方式",
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        order.payMethods.forEach { method ->
            val selected = state.selectedPayMethod?.payId == method.payId
            val shape = ContinuousRoundedRectangle(14.dp)
            val tag = when {
                method.isCardOrAccount && !method.noPassword -> "输入密码扣款"
                method.isCardOrAccount -> "余额直接扣款"
                method.isBankCard -> "免跳转直充"
                method.isWeChat || method.isAlipay -> "扫码支付"
                else -> method.feeHint
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        if (selected) primary.copy(alpha = 0.12f)
                        else NexioTheme.colorScheme.surfaceContainer,
                    )
                    .border(
                        width = if (selected) 1.2.dp else 0.5.dp,
                        color = if (selected) primary else NexioTheme.colorScheme.outline.copy(alpha = 0.2f),
                        shape = shape,
                    )
                    .clickable { onSelectPayMethod(method) }
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NexioText(
                            text = method.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        if (!tag.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (method.isBankCard || method.isCardOrAccount) {
                                            CampusCardIncomeGreen.copy(alpha = 0.14f)
                                        } else {
                                            primary.copy(alpha = 0.11f)
                                        },
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                NexioText(
                                    text = tag,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (method.isBankCard || method.isCardOrAccount) CampusCardIncomeGreen else primary,
                                )
                            }
                        }
                    }
                    method.feeHint?.let { hint ->
                        NexioText(
                            text = hint,
                            fontSize = 11.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (selected) primary else Color.Transparent)
                        .border(
                            1.5.dp,
                            if (selected) primary else NexioTheme.colorScheme.outline.copy(alpha = 0.5f),
                            CircleShape,
                        ),
                )
            }
        }
    }

    state.error?.let { err ->
        NexioText(text = err, fontSize = 13.sp, color = CampusCardDangerRed)
    }

    val selectedMethod = state.selectedPayMethod
    val payLabel = when {
        state.loading -> "正在发起支付..."
        selectedMethod == null -> "确认支付"
        selectedMethod.isCardOrAccount && !selectedMethod.noPassword -> "输入支付密码并扣款"
        selectedMethod.isCardOrAccount -> "立即使用${selectedMethod.name}扣款"
        selectedMethod.isBankCard -> "立即银行卡直充"
        selectedMethod.isWeChat || selectedMethod.isAlipay -> "生成${selectedMethod.name}二维码"
        else -> "确认使用${selectedMethod.name}支付"
    }
    NexioTextButton(
        text = payLabel,
        enabled = !state.loading && selectedMethod != null,
        primary = true,
        onClick = onConfirmPay,
        modifier = Modifier.fillMaxWidth(),
    )
}
