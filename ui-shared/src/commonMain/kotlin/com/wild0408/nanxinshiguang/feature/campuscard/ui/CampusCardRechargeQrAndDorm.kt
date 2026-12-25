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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownEntry
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.OverlayDropdownMenu
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.campuscard.data.ElecLocationOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.haooz.softglass.shape.ContinuousCapsule

@Composable
internal fun CampusCardRechargeQrCodeStep(
    state: RechargeSheetState,
    onCheckPaymentNow: () -> Unit,
    onSaveQrCode: ((qrUrl: String, fileName: String) -> Unit)? = null,
) {
    val platformHost = LocalPlatformUiHost.current
    val qrUrl = state.qrCodeUrl.orEmpty()
    val qrBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = qrUrl, key2 = platformHost) {
        value = if (qrUrl.isNotBlank()) {
            withContext(Dispatchers.Default) {
                platformHost.generateQrBitmap(qrUrl, 560)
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
                text = "¥${formatDecimal(order.tranAmtYuan, 2)}",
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
                    bitmap = renderedQr,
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
            NexioText(text = err, fontSize = 12.sp, color = CampusCardDangerRed, textAlign = TextAlign.Center)
        }

        val canLaunchAppPay = qrUrl.startsWith("http", ignoreCase = true) ||
            (platformHost.capabilities.supportsAlipayAppPay && qrUrl.startsWith("alipays://", ignoreCase = true))
        if (onSaveQrCode != null || canLaunchAppPay) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (onSaveQrCode != null) {
                    NexioTextButton(
                        text = "保存到相册",
                        onClick = {
                            if (qrUrl.isNotBlank()) {
                                val name = "icard_pay_${order?.orderId ?: currentTimeMillis()}"
                                onSaveQrCode(qrUrl, name)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (canLaunchAppPay) {
                    NexioTextButton(
                        text = "唤起应用支付",
                        onClick = { platformHost.openUrl(qrUrl) },
                        modifier = Modifier.weight(1f),
                    )
                }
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

@Composable
internal fun CampusCardRechargeResultStep(
    state: RechargeSheetState,
    onDismiss: () -> Unit,
) {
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
                .clip(ContinuousCapsule)
                .background(
                    if (state.resultSuccess) CampusCardIncomeGreen.copy(alpha = 0.14f)
                    else CampusCardWarnAmber.copy(alpha = 0.14f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = if (state.resultSuccess) "✓" else "…",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = if (state.resultSuccess) CampusCardIncomeGreen else CampusCardWarnAmber,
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
                text = "¥${formatDecimal(amt, 2)}",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = CampusCardIncomeGreen,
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

@Composable
internal fun CampusCardElectricityRoomPickerSection(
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
