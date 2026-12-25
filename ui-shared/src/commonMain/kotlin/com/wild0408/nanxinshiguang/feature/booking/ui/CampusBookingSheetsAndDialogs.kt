package com.wild0408.nanxinshiguang.feature.booking.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.AnimatedCheckmarkBadge
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.feature.booking.data.BookingQrCodeRecord
import com.wild0408.nanxinshiguang.feature.booking.data.BookingVenueSnapshot
import kotlinx.coroutines.delay
import com.haooz.softglass.shape.ContinuousRoundedRectangle

@Composable
internal fun VenueRulesBottomSheet(
    show: Boolean,
    snapshot: BookingVenueSnapshot?,
    onDismiss: () -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = show && snapshot != null,
        title = "规则与入场须知",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val currentSnapshot = snapshot ?: return@BlurBottomSheet
        val detail = currentSnapshot.detail
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .desktopWheelScrollAndBounce()
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))

            if (currentSnapshot.rules.isNotEmpty()) {
                SmallTitle(text = "开放与限约规则")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        currentSnapshot.rules.forEach { rule ->
                            NexioText(
                                text = "• ${rule.summary}",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (detail.content.isNotBlank()) {
                SmallTitle(text = "场馆入场须知")
                Card(modifier = Modifier.fillMaxWidth()) {
                    NexioText(
                        text = detail.content,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BookingConfirmBottomSheet(
    sheetState: BookingConfirmSheetState?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = sheetState != null,
        title = if (sheetState?.succeeded == true) "预约成功" else "确认预约",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val sheet = sheetState ?: return@BlurBottomSheet
        val sel = sheet.selection
        val scrollState = rememberScrollState()

        AnimatedContent(
            targetState = sheet.succeeded,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "bookingConfirmSuccessAnim",
        ) { succeeded ->
            if (succeeded) {
                BookingSuccessStage(
                    title = "预约成功",
                    subtitle = "${sel.resourceName} · ${sel.date} ${sel.slot.displayTimeRange}\n可在「我的预约」查看签到码",
                    bottomInset = statusBarTop + navBarBottom + 36.dp,
                    onFinished = onDismiss,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                            else Modifier,
                        )
                        .desktopWheelScrollAndBounce()
                        .scrollEdge(scrollState, overscroll = false)
                        .overScrollVertical(edge = LocalScrollEdgeState.current)
                        .verticalScroll(scrollState)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = statusBarTop + navBarBottom + 36.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(modifier = Modifier.height(68.dp))

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BookingMetaRow("时间", "${formatDateDisplay(sel.date)}  ${sel.slot.displayTimeRange}")
                            BookingMetaRow("场地", sel.resourceName)
                            BookingMetaRow("场馆", sel.eventName)
                            BookingMetaRow("费用", sel.slot.price.ifBlank { "免费" })
                        }
                    }

                    if (!sheet.error.isNullOrBlank()) {
                        NexioText(
                            text = sheet.error,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.error,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NexioTextButton(
                            text = "取消",
                            onClick = onDismiss,
                            enabled = !sheet.submitting,
                            modifier = Modifier.weight(1f),
                        )
                        NexioTextButton(
                            text = if (sheet.submitting) "提交中…" else "确认预约",
                            onClick = onConfirm,
                            enabled = !sheet.submitting,
                            primary = true,
                            modifier = Modifier.weight(1.4f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BookingMineDetailBottomSheet(
    sheetState: BookingMineDetailSheetState?,
    onDismiss: () -> Unit,
    onRequestCancel: () -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val platformHost = LocalPlatformUiHost.current

    BlurBottomSheet(
        show = sheetState != null,
        title = if (sheetState?.cancelSucceeded == true) "取消成功" else "预约详情",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val sheet = sheetState ?: return@BlurBottomSheet
        val mine = sheet.detail?.mine ?: sheet.fallbackItem
        val qrRecords = sheet.detail?.qrRecords.orEmpty()
        val scrollState = rememberScrollState()
        var copiedHint by remember(mine.id) { mutableStateOf<String?>(null) }

        AnimatedContent(
            targetState = sheet.cancelSucceeded,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "bookingCancelSuccessAnim",
        ) { cancelled ->
            if (cancelled) {
                val sub = listOfNotNull(
                    mine.eventName.takeIf { it.isNotBlank() },
                    mine.displayResourceSummary.takeIf { it.isNotBlank() },
                ).joinToString(" · ").ifBlank { sheet.cancelSuccessMessage.orEmpty() }
                BookingSuccessStage(
                    title = "取消成功",
                    subtitle = sub,
                    bottomInset = statusBarTop + navBarBottom + 36.dp,
                    onFinished = onDismiss,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                            else Modifier,
                        )
                        .desktopWheelScrollAndBounce()
                        .scrollEdge(scrollState, overscroll = false)
                        .overScrollVertical(edge = LocalScrollEdgeState.current)
                        .verticalScroll(scrollState)
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = statusBarTop + navBarBottom + 36.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(modifier = Modifier.height(68.dp))

                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            NexioText(
                                text = mine.eventName,
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            BookingMetaRow("状态", mine.statusDesc)
                            if (mine.displayTimeSummary.isNotBlank()) {
                                BookingMetaRow("时段", mine.displayTimeSummary)
                            }
                            if (mine.displayResourceSummary.isNotBlank()) {
                                BookingMetaRow("场地", mine.displayResourceSummary)
                            }
                            if (mine.bookCode.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BookingMetaRow("预约码", mine.bookCode, modifier = Modifier.weight(1f))
                                    NexioText(
                                        text = if (copiedHint == mine.bookCode) "已复制" else "复制",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = NexioTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(ContinuousRoundedRectangle(8.dp))
                                            .clickable {
                                                platformHost.copyText("预约码", mine.bookCode, sensitive = true)
                                                copiedHint = mine.bookCode
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            if (mine.createTime.isNotBlank()) {
                                BookingMetaRow("提交时间", mine.createTime)
                            }
                        }
                    }

                    if (sheet.loading) {
                        NexioText(
                            text = "正在加载签到二维码与场次明细…",
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }

                    if (!sheet.error.isNullOrBlank()) {
                        NexioText(
                            text = sheet.error,
                            style = NexioTheme.textStyles.footnote1,
                            color = NexioTheme.colorScheme.error,
                        )
                    }

                    val validQrRecords = qrRecords.filter { it.qrCode.isNotBlank() }
                    if (validQrRecords.isNotEmpty()) {
                        SmallTitle(text = "入场签到码")
                        validQrRecords.forEach { rec ->
                            QrCodeRecordCard(
                                record = rec,
                                copied = copiedHint == rec.qrCode,
                                onCopy = {
                                    platformHost.copyText("签到码", rec.qrCode, sensitive = true)
                                    copiedHint = rec.qrCode
                                },
                            )
                        }
                    } else if (!sheet.loading && mine.bookCode.isNotBlank() && mine.isPendingUse) {
                        SmallTitle(text = "预约核验码")
                        QrCodeRecordCard(
                            record = BookingQrCodeRecord(
                                resourceName = mine.displayResourceSummary.ifBlank { mine.eventName },
                                bookDate = mine.bookDates.firstOrNull().orEmpty(),
                                slotText = mine.displayTimeSummary,
                                recordNum = mine.bookCode,
                                qrCode = mine.bookCode,
                            ),
                            copied = copiedHint == mine.bookCode,
                            onCopy = {
                                platformHost.copyText("预约码", mine.bookCode, sensitive = true)
                                copiedHint = mine.bookCode
                            },
                        )
                    }

                    val allowCancel = (sheet.detail?.isOpenCancel ?: true) && mine.canCancel
                    if (allowCancel) {
                        NexioTextButton(
                            text = when {
                                sheet.cancelling -> "正在取消…"
                                sheet.confirmCancelArmed -> "再次点击确认取消该预约"
                                else -> "取消预约"
                            },
                            onClick = onRequestCancel,
                            enabled = !sheet.cancelling,
                            primary = sheet.confirmCancelArmed,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingSuccessStage(
    title: String,
    subtitle: String,
    bottomInset: Dp,
    onFinished: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(1100)
        onFinished()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                else Modifier,
            )
            .padding(
                start = 24.dp,
                end = 24.dp,
                top = 88.dp,
                bottom = bottomInset + 28.dp,
            ),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedCheckmarkBadge(
            color = BookingGreen,
            modifier = Modifier.size(76.dp),
        )
        Spacer(modifier = Modifier.height(18.dp))
        NexioText(
            text = title,
            style = NexioTheme.textStyles.title4,
            fontWeight = FontWeight.SemiBold,
            color = NexioTheme.colorScheme.onSurface,
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            NexioText(
                text = subtitle,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun QrCodeRecordCard(
    record: BookingQrCodeRecord,
    copied: Boolean,
    onCopy: () -> Unit,
) {
    val platformHost = LocalPlatformUiHost.current
    val qrBitmap = remember(record.qrCode, platformHost) {
        platformHost.generateQrBitmap(record.qrCode, 480)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val subtitle = listOf(record.resourceName, record.bookDate, record.slotText)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (subtitle.isNotBlank()) {
                NexioText(
                    text = subtitle,
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }

            if (qrBitmap != null) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .clip(ContinuousRoundedRectangle(14.dp))
                        .background(Color.White)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "场馆签到二维码",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NexioText(
                    text = record.recordNum.ifBlank { record.qrCode },
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = if (copied) "已复制" else "复制编码",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(8.dp))
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun BookingMetaRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
        NexioText(
            text = value,
            modifier = Modifier.weight(1f),
            style = NexioTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}
