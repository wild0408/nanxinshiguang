package com.wild0408.nanxinshiguang.feature.campuscard.ui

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardBillItem
import com.wild0408.nanxinshiguang.feature.campuscard.data.CampusCardSubAccount
import com.wild0408.nanxinshiguang.feature.campuscard.data.formatAmountYuan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import com.haooz.softglass.shape.ContinuousCapsule

@OptIn(ExperimentalEncodingApi::class)
private fun decodeBase64KeyImage(raw: String): ImageBitmap? = runCatching {
    val pure = raw.substringAfter("base64,", raw).filterNot { it.isWhitespace() }
    val bytes = Base64.decode(pure)
    decodeImageBitmap(bytes)
}.getOrNull()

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
                                    .clip(ContinuousCapsule)
                                    .background(NexioTheme.colorScheme.onSurface),
                            )
                        }
                    }
                }
            }

            state.error?.let { err ->
                NexioText(text = err, fontSize = 12.sp, color = CampusCardDangerRed, textAlign = TextAlign.Center)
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
                val bitmaps by produceState<List<ImageBitmap?>>(initialValue = emptyList(), key1 = kb?.uuid) {
                    value = if (kb != null) {
                        withContext(Dispatchers.Default) {
                            kb.keyImagesBase64.map { decodeBase64KeyImage(it) }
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
    bitmap: ImageBitmap?,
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
            Image(
                bitmap = bitmap,
                contentDescription = "数字键",
                modifier = Modifier.size(28.dp),
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(colors.contentColor),
            )
        }
    }
}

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

                errorMsg?.let { NexioText(text = it, fontSize = 12.sp, color = CampusCardDangerRed) }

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

@Composable
internal fun BillDetailSheet(
    item: CampusCardBillItem?,
    onDismiss: () -> Unit,
) {
    val platformHost = LocalPlatformUiHost.current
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
                            text = "${sign}¥${formatDecimal(item.tranAmtYuan, 2)}",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (item.isIncome) CampusCardIncomeGreen else NexioTheme.colorScheme.onSurface,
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
                        BillDetailRow("交易时间", item.jnDateTime.ifBlank { item.effectDate })
                        if (item.payName.isNotBlank()) BillDetailRow("支付方式", item.payName)
                        if (item.orderId.isNotBlank()) {
                            BillDetailRow(
                                label = "订单编号",
                                value = item.orderId,
                                actionLabel = "复制",
                                onClick = {
                                    platformHost.copyText("订单编号", item.orderId, sensitive = true)
                                    ToastManager.show("已复制订单编号")
                                },
                            )
                        }
                        if (item.remark.isNotBlank()) BillDetailRow("交易摘要", item.remark)
                        if (item.posCode.isNotBlank()) BillDetailRow("终端号", item.posCode)
                        if (item.fromAccount.isNotBlank()) BillDetailRow("付款账户", item.fromAccount)
                        if (item.toAccount.isNotBlank()) BillDetailRow("对方账户", item.toAccount)
                        item.cardBalanceYuan?.let { bal ->
                            BillDetailRow("交易后余额", "¥${formatDecimal(bal, 2)}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillDetailRow(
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
