package com.wild0408.nanxinshiguang.ui.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.button.Button
import com.haooz.nexioui.button.ButtonDefaults
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardAccount
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardBillItem
import com.wild0408.nanxinshiguang.data.api.icard.CampusCardSubAccount
import com.wild0408.nanxinshiguang.data.api.icard.CashierPayMethod
import com.wild0408.nanxinshiguang.data.api.icard.ElecLocationOption
import com.wild0408.nanxinshiguang.data.api.icard.formatAmountYuan
import com.wild0408.nanxinshiguang.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.ui.components.ToastManager
import com.wild0408.nanxinshiguang.ui.viewmodel.service.RechargeMode
import com.wild0408.nanxinshiguang.ui.viewmodel.service.RechargeSheetState
import com.wild0408.nanxinshiguang.ui.viewmodel.service.RechargeStep
import com.wild0408.nanxinshiguang.ui.viewmodel.service.SecureKeyboardDialogState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val CardGreen = Color(0xFF2E9E5B)
private val CardRed = Color(0xFFD93F3C)
private val CardAmber = Color(0xFFE08A1E)

@Composable
internal fun CampusCardSheetCloseAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier.padding(start = 16.dp),
) {
    val backdrop = LocalSheetContentBackdrop.current
    val material = LocalSheetTopBarMaterial.current
    if (backdrop != null) {
        IconButton(
            onClick = onClick,
            backdrop = backdrop,
            icon = NexioIcons.Close,
            contentDescription = "关闭",
            backdropAlpha = material.backdropAlpha,
            shadowAlpha = material.shadowAlpha,
            modifier = modifier,
        )
    }
}

@Composable
internal fun CampusCardSheetBackAction(onClick: () -> Unit) {
    val backdrop = LocalSheetContentBackdrop.current
    val material = LocalSheetTopBarMaterial.current
    if (backdrop != null) {
        IconButton(
            onClick = onClick,
            backdrop = backdrop,
            icon = NexioIcons.ChevronBackward,
            contentDescription = "返回上一步",
            backdropAlpha = material.backdropAlpha,
            shadowAlpha = material.shadowAlpha,
            modifier = Modifier.padding(start = 16.dp),
        )
    }
}

/**
 * 原生充值弹窗（支持电子账户充值与宿舍电费充值；支持电子账户余额扣款 + 银行卡直充 + 微信/支付宝原生二维码）。
 */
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
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val primary = NexioTheme.colorScheme.primary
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight() else Modifier)
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (state.step) {
                RechargeStep.AMOUNT -> {
                    if (state.mode == RechargeMode.ELECTRICITY) {
                        ElectricityRoomPickerSection(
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
                                            text = if (target.isLost) "已挂失，暂不可充值" else "当前余额 ¥${String.format(Locale.US, "%.2f", target.balanceYuan)}",
                                            fontSize = 12.sp,
                                            color = if (target.isLost) CardRed else NexioTheme.colorScheme.onSurfaceVariantSummary,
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

                    // 快捷金额档位（未加载完成前不渲染占位档位，避免从 4 项闪变为真实 3 项）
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
                                        val amtText = if (amt % 1.0 == 0.0) amt.toLong().toString() else String.format(Locale.US, "%.2f", amt)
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

                    // 自定义金额输入（NexioUI 官方 TextField）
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
                        NexioText(text = err, fontSize = 13.sp, color = CardRed)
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

                RechargeStep.PAY_METHOD -> {
                    val order = state.orderInfo
                    if (order != null) {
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
                                    text = "¥${String.format(Locale.US, "%.2f", order.tranAmtYuan)}",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.clickable {
                                        copyTextToClipboard(context, "订单号", order.orderId, "已复制订单号")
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
                                                                CardGreen.copy(alpha = 0.14f)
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
                                                        color = if (method.isBankCard || method.isCardOrAccount) CardGreen else primary,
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
                            NexioText(text = err, fontSize = 13.sp, color = CardRed)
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
                }

                RechargeStep.QR_CODE -> {
                    val qrUrl = state.qrCodeUrl.orEmpty()
                    val qrBitmap by produceState<Bitmap?>(initialValue = null, key1 = qrUrl) {
                        value = if (qrUrl.isNotBlank()) {
                            withContext(Dispatchers.Default) {
                                CampusCardMediaUtils.generateQrBitmap(qrUrl, 560)
                            }
                        } else {
                            null
                        }
                    }
                    val order = state.orderInfo

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (order != null) {
                            NexioText(
                                text = "¥${String.format(Locale.US, "%.2f", order.tranAmtYuan)}",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(228.dp)
                                .clip(ContinuousRoundedRectangle(20.dp))
                                .background(Color.White)
                                .padding(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val renderedQr = qrBitmap
                            if (renderedQr != null) {
                                Image(
                                    bitmap = renderedQr.asImageBitmap(),
                                    contentDescription = "支付二维码",
                                    modifier = Modifier.size(200.dp),
                                    contentScale = ContentScale.Fit,
                                )
                            } else {
                                CircularProgressIndicator()
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (state.qrPolling) {
                                CircularProgressIndicator(size = 16.dp)
                            }
                            NexioText(
                                text = if (state.qrPolling) {
                                    "等待扫码支付中，完成后将自动刷新到账"
                                } else {
                                    "自动轮询已结束，支付后可手动查询结果"
                                },
                                fontSize = 12.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }

                        state.error?.let { err ->
                            NexioText(text = err, fontSize = 12.sp, color = CardRed, textAlign = TextAlign.Center)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NexioTextButton(
                                text = "保存到相册",
                                onClick = {
                                    val bmp = qrBitmap ?: return@NexioTextButton
                                    val name = "icard_pay_${order?.orderId ?: System.currentTimeMillis()}"
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            CampusCardMediaUtils.saveBitmapToGallery(context, bmp, name)
                                        }
                                        res.onSuccess {
                                            ToastManager.show("二维码已保存到相册，可打开扫一扫付款")
                                        }.onFailure {
                                            ToastManager.show(it.message ?: "保存失败")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            if (qrUrl.startsWith("http", ignoreCase = true) || qrUrl.startsWith("alipays://", ignoreCase = true)) {
                                NexioTextButton(
                                    text = "唤起应用支付",
                                    onClick = {
                                        runCatching {
                                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(qrUrl)).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(intent)
                                        }.onFailure {
                                            ToastManager.show("未找到可直接打开的应用，请保存二维码扫码")
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        NexioTextButton(
                            text = if (state.loading) "正在查询..." else "我已完成支付，立即查询",
                            enabled = !state.loading,
                            primary = true,
                            onClick = onCheckPaymentNow,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                RechargeStep.RESULT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.resultSuccess) CardGreen.copy(alpha = 0.14f)
                                    else CardAmber.copy(alpha = 0.14f),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = if (state.resultSuccess) "✓" else "…",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (state.resultSuccess) CardGreen else CardAmber,
                            )
                        }
                        NexioText(
                            text = state.resultTitle,
                            style = NexioTheme.textStyles.title3,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        state.resultAmountYuan?.let { amt ->
                            NexioText(
                                text = "¥${String.format(Locale.US, "%.2f", amt)}",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                color = CardGreen,
                            )
                        }
                        NexioText(
                            text = state.resultMessage,
                            fontSize = 13.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        NexioTextButton(
                            text = "完成",
                            primary = true,
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 原生安全数字键盘弹窗（使用 NexioUI 官方 Button，带深浅色自适应着色与官方按压动效）。
 */
@Composable
internal fun SecureNumberKeyboardSheet(
    state: SecureKeyboardDialogState,
    onDismiss: () -> Unit,
    onKeyClick: (Int) -> Unit,
    onBackspace: () -> Unit,
    onReload: () -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val primary = NexioTheme.colorScheme.primary

    BlurBottomSheet(
        show = state.visible,
        title = state.title.ifBlank { "安全密码验证" },
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = { CampusCardSheetCloseAction(onDismiss) },
        endAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onReload,
                    backdrop = backdrop,
                    icon = NexioIcons.Refresh,
                    contentDescription = "刷新键盘",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight() else Modifier)
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (state.subtitle.isNotBlank()) {
                NexioText(
                    text = state.subtitle,
                    fontSize = 13.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Center,
                )
            }

            // 6 位密码圆点指示器
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(6) { idx ->
                    val filled = idx < state.inputMapped.length
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(ContinuousRoundedRectangle(12.dp))
                            .background(NexioTheme.colorScheme.surfaceContainer)
                            .border(
                                width = if (filled) 1.2.dp else 0.6.dp,
                                color = if (filled) primary else NexioTheme.colorScheme.outline.copy(alpha = 0.28f),
                                shape = ContinuousRoundedRectangle(12.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (filled) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(NexioTheme.colorScheme.onSurface),
                            )
                        }
                    }
                }
            }

            state.error?.let { err ->
                NexioText(text = err, fontSize = 12.sp, color = CardRed, textAlign = TextAlign.Center)
            }

            if (state.loading || state.submitting) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator()
                        NexioText(
                            text = if (state.submitting) "正在校验密码..." else "正在加载安全键盘...",
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            } else {
                val kb = state.keyboard
                val bitmaps by produceState<List<Bitmap?>>(initialValue = emptyList(), key1 = kb?.uuid) {
                    value = if (kb != null) {
                        withContext(Dispatchers.Default) {
                            kb.keyImagesBase64.map { CampusCardMediaUtils.decodeBase64Bitmap(it) }
                        }
                    } else {
                        emptyList()
                    }
                }
                if (kb != null && bitmaps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                } else if (bitmaps.size >= 10) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (row in 0 until 3) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                for (col in 0 until 3) {
                                    val idx = row * 3 + col
                                    SecureKeyButton(
                                        bitmap = bitmaps[idx],
                                        modifier = Modifier.weight(1f),
                                        onClick = { onKeyClick(idx) },
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            SecureKeyButton(
                                bitmap = bitmaps[9],
                                modifier = Modifier.weight(1f),
                                onClick = { onKeyClick(9) },
                            )
                            NexioTextButton(
                                text = "退格",
                                onClick = onBackspace,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecureKeyButton(
    bitmap: android.graphics.Bitmap?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = ButtonDefaults.buttonColors()
    Button(
        onClick = onClick,
        modifier = modifier.height(50.dp),
        colors = colors,
    ) {
        if (bitmap != null) {
            // 服务端返回的键位 PNG 是透明底数字图，使用 ColorFilter.tint(onSurface) 自动适配深浅色主题
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "数字键",
                modifier = Modifier.size(28.dp),
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(colors.contentColor),
            )
        }
    }
}

/**
 * 消费限额修改弹窗（使用 NexioUI TextField + NexioTextButton）。
 */
@Composable
internal fun PayLimitEditSheet(
    show: Boolean,
    card: CampusCardAccount?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (accType: String, dayLimit: Double, singleLimit: Double, nonPwdLimit: Double) -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val subAccounts = card?.subAccounts.orEmpty()
    var selectedSub: CampusCardSubAccount? by remember(show, subAccounts) {
        mutableStateOf(subAccounts.firstOrNull())
    }
    var dayLimitText by remember(selectedSub) {
        mutableStateOf(selectedSub?.let { formatAmountYuan(it.dayCostLimitYuan) } ?: "100")
    }
    var singleLimitText by remember(selectedSub) {
        mutableStateOf(selectedSub?.let { formatAmountYuan(it.singleLimitYuan) } ?: "50")
    }
    var nonPwdLimitText by remember(selectedSub) {
        mutableStateOf(selectedSub?.let { formatAmountYuan(it.nonPwdLimitYuan) } ?: "30")
    }
    var errorMsg by remember(show) { mutableStateOf<String?>(null) }

    BlurBottomSheet(
        show = show,
        title = "消费限额设置",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = { CampusCardSheetCloseAction(onDismiss) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight() else Modifier)
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (subAccounts.isEmpty()) {
                NexioText(
                    text = "当前校园卡未返回可配置限额的电子子账户",
                    fontSize = 13.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                if (subAccounts.size > 1) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        OverlayDropdownMenu(
                            title = "电子子账户",
                            entry = DropdownEntry(
                                items = subAccounts.map { sub ->
                                    DropdownItem(
                                        text = sub.name,
                                        selected = sub.type == selectedSub?.type,
                                        onClick = { selectedSub = sub },
                                    )
                                },
                            ),
                        )
                    }
                }
                TextField(
                    value = dayLimitText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) dayLimitText = filtered
                    },
                    label = "单日累计限额（元）",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = singleLimitText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) singleLimitText = filtered
                    },
                    label = "单笔消费限额（元）",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextField(
                    value = nonPwdLimitText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) nonPwdLimitText = filtered
                    },
                    label = "免密支付限额（元）",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                errorMsg?.let { NexioText(text = it, fontSize = 12.sp, color = CardRed) }

                NexioTextButton(
                    text = if (saving) "正在保存..." else "保存限额设置",
                    enabled = !saving,
                    primary = true,
                    onClick = {
                        val sub = selectedSub ?: return@NexioTextButton
                        val d = dayLimitText.toDoubleOrNull()
                        val s = singleLimitText.toDoubleOrNull()
                        val n = nonPwdLimitText.toDoubleOrNull()
                        if (d == null || s == null || n == null || d < 0 || s < 0 || n < 0) {
                            errorMsg = "请输入有效的非负金额"
                            return@NexioTextButton
                        }
                        if (d > 0 && s > d) {
                            errorMsg = "单笔消费限额不能超过单日累计限额"
                            return@NexioTextButton
                        }
                        if (s > 0 && n > s) {
                            errorMsg = "免密支付限额不能超过单笔消费限额"
                            return@NexioTextButton
                        }
                        errorMsg = null
                        onSave(sub.type, d, s, n)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * 单笔账单详情弹窗。
 */
@Composable
internal fun BillDetailSheet(
    item: CampusCardBillItem?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = item != null,
        title = "账单详情",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = { CampusCardSheetCloseAction(onDismiss) },
    ) {
        if (item != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight() else Modifier)
                    .overScrollVertical()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = 80.dp,
                        bottom = statusBarTop + navBarBottom + 36.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NexioText(
                            text = item.resume,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        val sign = if (item.isIncome) "+" else "-"
                        NexioText(
                            text = "${sign}¥${String.format(Locale.US, "%.2f", item.tranAmtYuan)}",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (item.isIncome) CardGreen else NexioTheme.colorScheme.onSurface,
                        )
                    }
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DetailRow("交易时间", item.jnDateTime.ifBlank { item.effectDate })
                        if (item.payName.isNotBlank()) DetailRow("支付方式", item.payName)
                        if (item.orderId.isNotBlank()) {
                            DetailRow(
                                label = "订单编号",
                                value = item.orderId,
                                actionLabel = "复制",
                                onClick = {
                                    copyTextToClipboard(context, "订单编号", item.orderId, "已复制订单编号")
                                },
                            )
                        }
                        if (item.remark.isNotBlank()) DetailRow("交易摘要", item.remark)
                        if (item.posCode.isNotBlank()) DetailRow("终端号", item.posCode)
                        if (item.fromAccount.isNotBlank()) DetailRow("付款账户", item.fromAccount)
                        if (item.toAccount.isNotBlank()) DetailRow("对方账户", item.toAccount)
                        item.cardBalanceYuan?.let { bal ->
                            DetailRow("交易后余额", "¥${String.format(Locale.US, "%.2f", bal)}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        NexioText(
            text = label,
            fontSize = 13.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = NexioTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (!actionLabel.isNullOrBlank()) {
                NexioText(
                    text = actionLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String, toast: String) {
    com.wild0408.nanxinshiguang.platform.oem.SystemShareAndClipboard.copyText(
        context = context,
        label = label,
        text = text,
        sensitive = true,
    )
    ToastManager.show(toast)
}

/**
 * 宿舍电费充值宿舍选择器：
 * - 默认直接展示电费页已绑定宿舍；
 * - 点击「更改宿舍」后统一使用项目标准的 [OverlayDropdownMenu] 三级下拉（校区 / 楼栋 / 房间），与电费中心页完全一致。
 */
@Composable
private fun ElectricityRoomPickerSection(
    state: RechargeSheetState,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSelectCampus: (ElecLocationOption) -> Unit,
    onSelectBuilding: (ElecLocationOption) -> Unit,
    onSelectRoom: (ElecLocationOption) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val shape = remember { ContinuousRoundedRectangle(14.dp) }
    val sheetBackdrop = LocalSheetContentBackdrop.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = "充值宿舍（默认取电费页绑定）",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (state.elecEditingRoom && state.elecRoom != null) {
                NexioText(
                    text = "完成选择",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = primary,
                    modifier = Modifier.clickable(onClick = onCancelEdit),
                )
            } else if (!state.elecEditingRoom && state.elecRoom != null) {
                NexioText(
                    text = "更改宿舍",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = primary,
                    modifier = Modifier.clickable(onClick = onStartEdit),
                )
            }
        }

        if (!state.elecEditingRoom && state.elecRoom != null) {
            val roomLabel = listOfNotNull(
                state.elecCampus?.name,
                state.elecBuilding?.name,
                state.elecRoom.name,
            ).joinToString(" · ")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(primary.copy(alpha = 0.10f))
                    .border(1.dp, primary.copy(alpha = 0.45f), shape)
                    .clickable(onClick = onStartEdit)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    NexioText(
                        text = roomLabel,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    state.elecRoomBalanceHint?.let { hint ->
                        NexioText(
                            text = hint,
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                NexioText(
                    text = "更换",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = primary,
                )
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (state.elecLocationLoading && state.elecCampuses.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(size = 18.dp)
                            NexioText(
                                text = "正在加载校区列表...",
                                fontSize = 13.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    } else {
                        if (state.elecCampuses.isNotEmpty()) {
                            OverlayDropdownMenu(
                                title = "校区",
                                summary = state.elecCampus?.name ?: "请选择校区",
                                liquidGlassBackdrop = sheetBackdrop,
                                maxHeight = 320.dp,
                                entry = DropdownEntry(
                                    items = state.elecCampuses.map { c ->
                                        DropdownItem(
                                            text = c.name,
                                            selected = state.elecCampus?.value == c.value,
                                            onClick = { onSelectCampus(c) },
                                        )
                                    },
                                ),
                            )
                        }
                        if (state.elecBuildings.isNotEmpty()) {
                            OverlayDropdownMenu(
                                title = "楼栋",
                                summary = state.elecBuilding?.name ?: "请选择楼栋",
                                liquidGlassBackdrop = sheetBackdrop,
                                maxHeight = 320.dp,
                                entry = DropdownEntry(
                                    items = state.elecBuildings.map { b ->
                                        DropdownItem(
                                            text = b.name,
                                            selected = state.elecBuilding?.value == b.value,
                                            onClick = { onSelectBuilding(b) },
                                        )
                                    },
                                ),
                            )
                        }
                        if (state.elecRooms.isNotEmpty()) {
                            OverlayDropdownMenu(
                                title = "房间",
                                summary = state.elecRoom?.name ?: "请选择房间",
                                liquidGlassBackdrop = sheetBackdrop,
                                maxHeight = 360.dp,
                                entry = DropdownEntry(
                                    items = state.elecRooms.map { r ->
                                        DropdownItem(
                                            text = r.name,
                                            selected = state.elecRoom?.value == r.value,
                                            onClick = { onSelectRoom(r) },
                                        )
                                    },
                                ),
                            )
                        }
                        if (state.elecLocationLoading) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(size = 16.dp)
                                NexioText(
                                    text = "正在加载下一级宿舍列表...",
                                    fontSize = 12.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
