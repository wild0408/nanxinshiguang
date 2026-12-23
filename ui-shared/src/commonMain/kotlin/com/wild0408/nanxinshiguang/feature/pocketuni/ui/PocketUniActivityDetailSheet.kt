package com.wild0408.nanxinshiguang.feature.pocketuni.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.AnimatedCheckmarkBadge
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import kotlinx.coroutines.delay

@Composable
internal fun PocketUniActivityDetailSheet(
    sheetState: PocketUniDetailSheetState?,
    actions: PocketUniActions,
    onDismiss: () -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = sheetState != null,
        title = "活动详情",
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
        var confirmDirectCancel by remember(sheet.activityId) { mutableStateOf(false) }
        var showCancelReasonInput by remember(sheet.activityId) { mutableStateOf(false) }
        var cancelReason by remember(sheet.activityId) { mutableStateOf("") }

        AnimatedContent(
            targetState = sheet.successFeedback,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
            label = "puActionSuccessAnim",
        ) { success ->
            if (success != null) {
                PocketUniSuccessStage(
                    title = success.title,
                    subtitle = success.subtitle,
                    bottomInset = statusBarTop + navBarBottom + 36.dp,
                    onFinished = onDismiss,
                )
            } else {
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
                        .imePadding()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            bottom = statusBarTop + navBarBottom + 36.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Spacer(modifier = Modifier.height(68.dp))

                    when {
                        sheet.loading -> {
                            NexioText(
                                text = "正在加载活动详情…",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }

                        !sheet.error.isNullOrBlank() -> {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    NexioText(
                                        text = sheet.error,
                                        style = NexioTheme.textStyles.footnote1,
                                        color = NexioTheme.colorScheme.error,
                                    )
                                    NexioTextButton(
                                        text = "重新加载",
                                        onClick = { actions.onOpenActivityDetail(sheet.activityId, sheet.fallbackTitle) },
                                        primary = false,
                                    )
                                }
                            }
                        }

                        sheet.detail != null -> {
                            val detail = sheet.detail
                            val primary = NexioTheme.colorScheme.primary

                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    NexioText(
                                        text = detail.name.ifBlank { sheet.fallbackTitle },
                                        style = NexioTheme.textStyles.title4,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (detail.statusName.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(primary.copy(alpha = 0.12f))
                                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                            ) {
                                                NexioText(
                                                    text = detail.statusName,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = primary,
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(PuGreen.copy(alpha = 0.12f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            NexioText(
                                                text = "${formatPocketUniCredit(detail.credit)} 学分",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = PuGreen,
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val allowLabel = if (detail.allowUserCount > 0) detail.allowUserCount.toString() else "不限"
                                        PocketUniMetricTile(
                                            label = "已报名 / 上限",
                                            value = "${detail.joinUserCount}/$allowLabel",
                                            accent = primary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        PocketUniMetricTile(
                                            label = "已签到",
                                            value = detail.signInUserCount.toString(),
                                            accent = PuGreen,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (detail.needSignOut) {
                                            PocketUniMetricTile(
                                                label = "已签退",
                                                value = detail.signOutUserCount.toString(),
                                                accent = PuAmber,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }

                                    if (detail.startTime.isNotBlank()) {
                                        PocketUniDetailRow("活动时间", "${detail.startTime} ~ ${detail.endTime}")
                                    }
                                    if (detail.joinStartTime.isNotBlank()) {
                                        PocketUniDetailRow("报名时间", "${detail.joinStartTime} ~ ${detail.joinEndTime}")
                                    }
                                    if (detail.address.isNotBlank()) {
                                        PocketUniDetailRow("活动地点", detail.address)
                                    }
                                    if (detail.categoryName.isNotBlank()) {
                                        PocketUniDetailRow("活动分类", detail.categoryName)
                                    }
                                    if (detail.sponsor.isNotBlank()) {
                                        PocketUniDetailRow("主办单位", detail.sponsor)
                                    }
                                }
                            }

                            if (detail.description.isNotBlank()) {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        NexioText(
                                            text = "活动简介",
                                            style = NexioTheme.textStyles.body2,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexioTheme.colorScheme.onSurface,
                                        )
                                        NexioText(
                                            text = detail.description,
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }

                            if (!sheet.actionMessage.isNullOrBlank()) {
                                NexioText(
                                    text = sheet.actionMessage,
                                    style = NexioTheme.textStyles.footnote1,
                                    color = if (sheet.actionIsError) NexioTheme.colorScheme.error else PuGreen,
                                )
                            }

                            when {
                                detail.canJoin -> {
                                    NexioTextButton(
                                        text = if (sheet.actionLoading) "正在报名…" else detail.buttonName.ifBlank { "立即报名" },
                                        onClick = actions.onJoinCurrentActivity,
                                        enabled = !sheet.actionLoading,
                                        primary = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                detail.canDirectCancel -> {
                                    if (!confirmDirectCancel) {
                                        NexioTextButton(
                                            text = detail.buttonName.ifBlank { "取消报名" },
                                            onClick = { confirmDirectCancel = true },
                                            enabled = !sheet.actionLoading,
                                            primary = false,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        Card(modifier = Modifier.fillMaxWidth()) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                NexioText(
                                                    text = "确定要取消本次活动报名吗？",
                                                    style = NexioTheme.textStyles.body2,
                                                    color = NexioTheme.colorScheme.onSurface,
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    NexioTextButton(
                                                        text = "暂不取消",
                                                        onClick = { confirmDirectCancel = false },
                                                        enabled = !sheet.actionLoading,
                                                        primary = false,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    NexioTextButton(
                                                        text = if (sheet.actionLoading) "提交中…" else "确认取消",
                                                        onClick = {
                                                            confirmDirectCancel = false
                                                            actions.onCancelDirectCurrentActivity()
                                                        },
                                                        enabled = !sheet.actionLoading,
                                                        primary = true,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                detail.canApplyCancel -> {
                                    if (!showCancelReasonInput) {
                                        NexioTextButton(
                                            text = detail.buttonName.ifBlank { "申请取消报名" },
                                            onClick = { showCancelReasonInput = true },
                                            enabled = !sheet.actionLoading,
                                            primary = false,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    } else {
                                        Card(modifier = Modifier.fillMaxWidth()) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                NexioText(
                                                    text = "该活动取消报名需要审核，请填写取消原因（最多 50 字）：",
                                                    style = NexioTheme.textStyles.footnote1,
                                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                                )
                                                TextField(
                                                    value = cancelReason,
                                                    onValueChange = { if (it.length <= 50) cancelReason = it },
                                                    label = "取消原因",
                                                    useLabelAsPlaceholder = true,
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    NexioTextButton(
                                                        text = "返回",
                                                        onClick = { showCancelReasonInput = false },
                                                        enabled = !sheet.actionLoading,
                                                        primary = false,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    NexioTextButton(
                                                        text = if (sheet.actionLoading) "提交中…" else "提交申请",
                                                        onClick = { actions.onCancelApplyCurrentActivity(cancelReason) },
                                                        enabled = !sheet.actionLoading && cancelReason.isNotBlank(),
                                                        primary = true,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                detail.buttonEvent == "signIn" || detail.buttonEvent == "signOut" -> {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        NexioText(
                                            text = "当前处于「${detail.buttonName.ifBlank { "签到/签退" }}」阶段，请前往 PU 口袋校园 App 完成现场定位或扫码签到。",
                                            modifier = Modifier.padding(14.dp),
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }

                                detail.buttonName.isNotBlank() -> {
                                    NexioTextButton(
                                        text = detail.buttonName,
                                        onClick = {},
                                        enabled = false,
                                        primary = false,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PocketUniSuccessStage(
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
            color = PuGreen,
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
