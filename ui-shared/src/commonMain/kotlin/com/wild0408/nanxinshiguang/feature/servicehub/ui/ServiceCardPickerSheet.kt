package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformTopSystemBarInset
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardCategory
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutConfig
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutEngine
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutPreset
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceSectionPresets
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.action_close
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_action_reset
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_add_short
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_add_with_span
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_adjust_preview
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_all_added_hint
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_collapse_preview
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_custom_section_add
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_custom_section_dialog_title
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_custom_section_hint
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_import_invalid_toast
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_import_success_toast
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_picker_title
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_applied_toast
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_apply_action
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_balanced
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_balanced_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_confirm_title
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_dashboard
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_dashboard_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_exam
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_exam_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_minimal
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_minimal_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_presets_title
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_remove_from_canvas
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_reset_confirm_summary
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_reset_confirm_title
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_section_header_name
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_section_optional_tag
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_share_copied_toast
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_share_export
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_share_import
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_share_import_dialog_title
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_share_import_hint
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_tab_all
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_tab_available
import com.wild0408.nanxinshiguang.uishared.resources.service_section_academic
import com.wild0408.nanxinshiguang.uishared.resources.service_section_assets
import com.wild0408.nanxinshiguang.uishared.resources.service_section_bulletin
import com.wild0408.nanxinshiguang.uishared.resources.service_section_campus_life
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

private enum class PickerFilterTab {
    ALL,
    AVAILABLE,
    ASSETS,
    ACADEMIC,
    CAMPUS_LIFE,
    BULLETIN,
    SECTION,
}

private data class MiniWireframeBlock(
    val leftFrac: Float,
    val widthFrac: Float,
    val row: Int,
    val rowSpan: Int,
    val isSection: Boolean,
    val color: Color,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServiceCardPickerSheet(
    show: Boolean,
    currentItems: List<ServiceLayoutItem>,
    renderData: ServiceBentoRenderData,
    onDismiss: () -> Unit,
    onAddFunctionalCard: (ServiceCardType, ServiceCardSpan) -> Unit,
    onResizeExistingCard: (id: String, span: ServiceCardSpan) -> Unit,
    onRemoveExistingCard: (id: String) -> Unit,
    onAddSectionHeader: (presetKey: String?, customTitle: String?) -> Unit,
    onApplyPreset: (ServiceLayoutPreset) -> Unit,
    onExportShareCode: () -> String,
    onImportShareCode: (rawCode: String, onResult: (Boolean) -> Unit) -> Unit,
    onResetDefault: () -> Unit,
) {
    val platformHost = LocalPlatformUiHost.current
    val haptic = LocalHapticFeedback.current
    val statusBarTop = rememberPlatformTopSystemBarInset()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val existingByType = remember(currentItems) {
        currentItems.filter { !it.type.isSectionHeader }.associateBy { it.type }
    }
    val activePresetSections = remember(currentItems) {
        currentItems.mapNotNull { it.sectionPresetKey }.toSet()
    }
    val availableCount = remember(existingByType) {
        ServiceCardType.functionalTypes.count { it !in existingByType }
    }

    var selectedTab by remember(show) { mutableStateOf(PickerFilterTab.ALL) }
    var expandedCardType by remember(show) { mutableStateOf<ServiceCardType?>(null) }
    val previewSpans = remember { mutableStateMapOf<ServiceCardType, ServiceCardSpan>() }

    var pendingPreset by remember { mutableStateOf<ServiceLayoutPreset?>(null) }
    var showCustomSectionDialog by remember { mutableStateOf(false) }
    var showImportCodeDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val exportedToast = stringResource(Res.string.service_bento_share_copied_toast)
    val importOkToast = stringResource(Res.string.service_bento_import_success_toast)
    val importFailToast = stringResource(Res.string.service_bento_import_invalid_toast)
    val presetAppliedToast = stringResource(Res.string.service_bento_preset_applied_toast)

    BlurBottomSheet(
        show = show,
        title = stringResource(Res.string.service_bento_picker_title),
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
                    contentDescription = stringResource(Res.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
        endAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = { showResetConfirm = true },
                    backdrop = backdrop,
                    icon = NexioIcons.Refresh,
                    contentDescription = stringResource(Res.string.service_bento_action_reset),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        },
    ) {
        val expanded = LocalBlurBottomSheetContentExpanded.current

        val filteredTypes = remember(selectedTab, existingByType) {
            when (selectedTab) {
                PickerFilterTab.ALL -> ServiceCardType.functionalTypes
                PickerFilterTab.AVAILABLE -> ServiceCardType.functionalTypes.filter { it !in existingByType }
                PickerFilterTab.ASSETS -> ServiceCardType.functionalTypes.filter { it.category == ServiceCardCategory.ASSETS }
                PickerFilterTab.ACADEMIC -> ServiceCardType.functionalTypes.filter { it.category == ServiceCardCategory.ACADEMIC }
                PickerFilterTab.CAMPUS_LIFE -> ServiceCardType.functionalTypes.filter { it.category == ServiceCardCategory.CAMPUS_LIFE }
                PickerFilterTab.BULLETIN -> ServiceCardType.functionalTypes.filter { it.category == ServiceCardCategory.BULLETIN }
                PickerFilterTab.SECTION -> emptyList()
            }
        }

        // 采用 LazyColumn 按需虚拟化组合，避免卡片库长时间停留掉帧
        val listState = rememberLazyListState()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .then(if (expanded) Modifier.fillMaxHeight() else Modifier)
                .desktopWheelScrollAndBounce()
                .scrollEdge(listState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 68.dp,
                bottom = statusBarTop + navBarBottom + 36.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. 一键布局预设画廊 + 布局码分享/导入
            item(key = "presets_block") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SmallTitle(text = stringResource(Res.string.service_bento_presets_title))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompactActionChip(
                                text = stringResource(Res.string.service_bento_share_export),
                                accent = NexioTheme.colorScheme.primary,
                                onClick = {
                                    val code = onExportShareCode()
                                    platformHost.copyText(label = "service_bento_layout", text = code)
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    ToastManager.show(exportedToast)
                                },
                            )
                            CompactActionChip(
                                text = stringResource(Res.string.service_bento_share_import),
                                accent = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                onClick = { showImportCodeDialog = true },
                            )
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(ServiceLayoutPreset.entries, key = { it.name }) { preset ->
                            PresetPreviewCard(
                                preset = preset,
                                onClick = { pendingPreset = preset },
                            )
                        }
                    }
                }
            }

            // 2. 分类筛选胶囊栏
            item(key = "filter_tabs") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    items(PickerFilterTab.entries, key = { it.name }) { tab ->
                        val label = when (tab) {
                            PickerFilterTab.ALL -> stringResource(Res.string.service_bento_tab_all)
                            PickerFilterTab.AVAILABLE -> stringResource(Res.string.service_bento_tab_available, availableCount)
                            PickerFilterTab.ASSETS -> stringResource(Res.string.service_section_assets)
                            PickerFilterTab.ACADEMIC -> stringResource(Res.string.service_section_academic)
                            PickerFilterTab.CAMPUS_LIFE -> stringResource(Res.string.service_section_campus_life)
                            PickerFilterTab.BULLETIN -> stringResource(Res.string.service_section_bulletin)
                            PickerFilterTab.SECTION -> stringResource(Res.string.service_bento_section_header_name)
                        }
                        val active = tab == selectedTab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (active) NexioTheme.colorScheme.primary
                                    else NexioTheme.colorScheme.surfaceContainerHigh,
                                )
                                .clickable { selectedTab = tab }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            NexioText(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (active) {
                                    NexioTheme.colorScheme.onPrimary
                                } else {
                                    NexioTheme.colorScheme.onSurfaceVariantSummary
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // 3. 分区标题条区域
            if (selectedTab == PickerFilterTab.ALL || selectedTab == PickerFilterTab.SECTION) {
                item(key = "section_headers_block") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.service_bento_section_header_name),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = stringResource(Res.string.service_bento_section_optional_tag),
                                    fontSize = 11.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ServiceSectionPresets.allPresetKeys.forEach { presetKey ->
                                    val alreadyAdded = presetKey in activePresetSections
                                    SectionPresetChip(
                                        label = resolvePresetSectionTitle(presetKey),
                                        added = alreadyAdded,
                                        onClick = {
                                            onAddSectionHeader(presetKey, null)
                                            onDismiss()
                                        },
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(NexioTheme.colorScheme.primary.copy(alpha = 0.13f))
                                        .clickable { showCustomSectionDialog = true }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        NexioIcon(
                                            imageVector = NexioIcons.Add,
                                            contentDescription = null,
                                            tint = NexioTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        NexioText(
                                            text = stringResource(Res.string.service_bento_custom_section_add),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NexioTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. 虚拟化业务卡片列表
            if (selectedTab != PickerFilterTab.SECTION) {
                if (filteredTypes.isEmpty()) {
                    item(key = "all_added_empty") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp, horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.service_bento_all_added_hint),
                                    fontSize = 13.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                } else {
                    items(filteredTypes, key = { it.name }) { type ->
                        val existing = existingByType[type]
                        val meta = resolveServiceCardMeta(type, renderData)
                        val activeSpan = previewSpans[type] ?: existing?.normalizedSpan ?: type.defaultSpan
                        val isExpanded = expandedCardType == type

                        LivePreviewPickerCard(
                            type = type,
                            meta = meta,
                            existingItem = existing,
                            renderData = renderData,
                            selectedSpan = activeSpan,
                            isExpanded = isExpanded,
                            onToggleExpand = {
                                expandedCardType = if (isExpanded) null else type
                            },
                            onSelectSpan = { chosen ->
                                previewSpans[type] = chosen
                                if (existing != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onResizeExistingCard(existing.id, chosen)
                                }
                            },
                            onAdd = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onAddFunctionalCard(type, activeSpan)
                                onDismiss()
                            },
                            onRemove = {
                                if (existing != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onRemoveExistingCard(existing.id)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    val presetToApply = pendingPreset
    NexioConfirmDialog(
        show = presetToApply != null,
        title = stringResource(Res.string.service_bento_preset_confirm_title),
        summary = presetToApply?.let { presetSummary(it) },
        confirmText = stringResource(Res.string.service_bento_preset_apply_action),
        onConfirm = {
            if (presetToApply != null) {
                onApplyPreset(presetToApply)
                ToastManager.show(presetAppliedToast)
                onDismiss()
            }
        },
        onDismiss = { pendingPreset = null },
    )

    NexioInputDialog(
        show = showCustomSectionDialog,
        title = stringResource(Res.string.service_bento_custom_section_dialog_title),
        label = stringResource(Res.string.service_bento_custom_section_hint),
        onConfirm = { input ->
            if (input.isNotBlank()) {
                onAddSectionHeader(null, input)
                onDismiss()
            }
        },
        onDismiss = { showCustomSectionDialog = false },
    )

    NexioInputDialog(
        show = showImportCodeDialog,
        title = stringResource(Res.string.service_bento_share_import_dialog_title),
        label = stringResource(Res.string.service_bento_share_import_hint),
        onConfirm = { input ->
            onImportShareCode(input) { ok ->
                if (ok) {
                    ToastManager.show(importOkToast)
                    onDismiss()
                } else {
                    ToastManager.show(importFailToast)
                }
            }
        },
        onDismiss = { showImportCodeDialog = false },
    )

    NexioConfirmDialog(
        show = showResetConfirm,
        title = stringResource(Res.string.service_bento_reset_confirm_title),
        summary = stringResource(Res.string.service_bento_reset_confirm_summary),
        confirmText = stringResource(Res.string.service_bento_action_reset),
        onConfirm = {
            onResetDefault()
            onDismiss()
        },
        onDismiss = { showResetConfirm = false },
    )
}

@Composable
private fun PresetPreviewCard(
    preset: ServiceLayoutPreset,
    onClick: () -> Unit,
) {
    val wireframeBlocks = remember(preset) {
        val presetItems = ServiceLayoutConfig.presetItems(preset)
        val placement = ServiceLayoutEngine.place(presetItems, columns = 4)
        placement.items.take(12).map { placed ->
            MiniWireframeBlock(
                leftFrac = placed.col / 4f,
                widthFrac = placed.colSpan / 4f,
                row = placed.row,
                rowSpan = placed.rowSpan,
                isSection = placed.isSectionHeader,
                color = miniatureColorForType(placed.item.type),
            )
        }
    }
    val dividerRows = remember(preset) {
        ServiceLayoutEngine.place(ServiceLayoutConfig.presetItems(preset), columns = 4).dividerRows
    }

    val shape = remember { ContinuousRoundedRectangle(14.dp) }
    val innerShape = remember { ContinuousRoundedRectangle(9.dp) }
    val title = when (preset) {
        ServiceLayoutPreset.BALANCED -> stringResource(Res.string.service_bento_preset_balanced)
        ServiceLayoutPreset.MINIMAL_ICONS -> stringResource(Res.string.service_bento_preset_minimal)
        ServiceLayoutPreset.DASHBOARD_RICH -> stringResource(Res.string.service_bento_preset_dashboard)
        ServiceLayoutPreset.EXAM_SPRINT -> stringResource(Res.string.service_bento_preset_exam)
    }
    val desc = presetSummary(preset)
    val surfaceBg = NexioTheme.colorScheme.onSurface.copy(alpha = 0.055f)
    val outlineColor = NexioTheme.colorScheme.outline.copy(alpha = 0.24f)

    Card(
        modifier = Modifier
            .width(126.dp)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .clip(innerShape)
                    .background(surfaceBg)
                    .border(0.6.dp, outlineColor, innerShape)
                    .padding(5.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gap = 2.5.dp.toPx()
                    val cellH = 11.dp.toPx()
                    val dividerH = 3.5.dp.toPx()
                    val radius = CornerRadius(2.8.dp.toPx(), 2.8.dp.toPx())

                    fun rowTopY(r: Int): Float {
                        var y = 0f
                        for (i in 0 until r) {
                            y += (if (i in dividerRows) dividerH else cellH) + gap
                        }
                        return y
                    }

                    for (block in wireframeBlocks) {
                        val top = rowTopY(block.row)
                        if (top >= size.height) continue
                        val endRow = block.row + block.rowSpan - 1
                        val bottom = rowTopY(endRow) + if (endRow in dividerRows) dividerH else cellH
                        val clampedH = (bottom.coerceAtMost(size.height) - top).coerceAtLeast(2f)
                        val left = block.leftFrac * size.width + (if (block.leftFrac > 0f) gap * 0.5f else 0f)
                        val right = (block.leftFrac + block.widthFrac) * size.width -
                            (if (block.leftFrac + block.widthFrac < 1f) gap * 0.5f else 0f)
                        val w = (right - left).coerceAtLeast(2f)
                        drawRoundRect(
                            color = block.color.copy(alpha = if (block.isSection) 0.30f else 0.80f),
                            topLeft = Offset(left, top),
                            size = Size(w, clampedH),
                            cornerRadius = radius,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                NexioText(
                    text = title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = desc,
                    fontSize = 10.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun miniatureColorForType(type: ServiceCardType): Color = when (type) {
    ServiceCardType.WEATHER -> WeatherSunAmber
    ServiceCardType.NOW_ACTION -> BentoAcademicIndigo
    ServiceCardType.CAMPUS_CARD -> BentoBoundGreen
    ServiceCardType.ELECTRICITY -> BentoWarmAmber
    ServiceCardType.GRADE -> BentoAcademicIndigo
    ServiceCardType.EXAM -> BentoExamViolet
    ServiceCardType.FREE_CLASSROOM -> BentoRoomTeal
    ServiceCardType.POCKET_UNI -> BentoPocketUniRose
    ServiceCardType.SEVEN_MA -> BentoBusBlue
    ServiceCardType.EXPRESS -> BentoExpressAmber
    ServiceCardType.CAMPUS_MAP -> BentoBoundGreen
    ServiceCardType.BUS_MAP -> BentoBusBlue
    ServiceCardType.BOOKING -> BentoBookingOrange
    ServiceCardType.LIBRARY -> BentoLibraryEmerald
    ServiceCardType.BULLETIN -> BentoBulletinBlue
    ServiceCardType.SECTION_HEADER -> WeatherCloudSlate
}

@Composable
private fun presetSummary(preset: ServiceLayoutPreset): String = when (preset) {
    ServiceLayoutPreset.BALANCED -> stringResource(Res.string.service_bento_preset_balanced_desc)
    ServiceLayoutPreset.MINIMAL_ICONS -> stringResource(Res.string.service_bento_preset_minimal_desc)
    ServiceLayoutPreset.DASHBOARD_RICH -> stringResource(Res.string.service_bento_preset_dashboard_desc)
    ServiceLayoutPreset.EXAM_SPRINT -> stringResource(Res.string.service_bento_preset_exam_desc)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LivePreviewPickerCard(
    type: ServiceCardType,
    meta: ServiceCardMeta,
    existingItem: ServiceLayoutItem?,
    renderData: ServiceBentoRenderData,
    selectedSpan: ServiceCardSpan,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectSpan: (ServiceCardSpan) -> Unit,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    val stageShape = remember { ContinuousRoundedRectangle(14.dp) }
    val previewCardShape = remember { ContinuousRoundedRectangle(18.dp) }
    val primary = NexioTheme.colorScheme.primary
    val stageBg = NexioTheme.colorScheme.onSurface.copy(alpha = 0.065f)
    val stageDotColor = NexioTheme.colorScheme.onSurface.copy(alpha = 0.11f)
    val stageBorderColor = NexioTheme.colorScheme.outline.copy(alpha = 0.22f)
    val previewCardBorder = NexioTheme.colorScheme.outline.copy(alpha = 0.30f)
    val isAdded = existingItem != null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(iconShape)
                        .background(meta.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = vectorResource(meta.icon),
                        contentDescription = null,
                        tint = meta.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NexioText(
                            text = meta.title,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isAdded) {
                            StatusPill(
                                text = existingItem.normalizedSpan.label,
                                color = BentoBoundGreen,
                            )
                        }
                    }
                    NexioText(
                        text = meta.subtitle,
                        fontSize = 11.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isAdded) {
                    CompactActionChip(
                        text = if (isExpanded) {
                            stringResource(Res.string.service_bento_collapse_preview)
                        } else {
                            stringResource(Res.string.service_bento_adjust_preview)
                        },
                        accent = BentoBoundGreen,
                        onClick = onToggleExpand,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(primary)
                            .clickable(onClick = onAdd)
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                    ) {
                        NexioText(
                            text = stringResource(Res.string.service_bento_add_short),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                val targetW = when (selectedSpan) {
                    ServiceCardSpan.ONE_BY_ONE -> 78.dp
                    ServiceCardSpan.TWO_BY_ONE,
                    ServiceCardSpan.TWO_BY_TWO,
                    -> 166.dp
                    else -> 296.dp
                }
                val targetH = when (selectedSpan) {
                    ServiceCardSpan.ONE_BY_ONE,
                    ServiceCardSpan.TWO_BY_ONE,
                    ServiceCardSpan.FOUR_BY_ONE,
                    -> 78.dp
                    ServiceCardSpan.TWO_BY_TWO,
                    ServiceCardSpan.FOUR_BY_TWO,
                    -> 160.dp
                    ServiceCardSpan.FOUR_BY_THREE -> 226.dp
                }
                val animW by animateDpAsState(
                    targetValue = targetW,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                    label = "previewW_${type.name}",
                )
                val animH by animateDpAsState(
                    targetValue = targetH,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                    label = "previewH_${type.name}",
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(stageShape)
                            .background(stageBg)
                            .border(0.75.dp, stageBorderColor, stageShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val step = 14.dp.toPx()
                            val dotR = 1.dp.toPx()
                            var y = step * 0.6f
                            while (y < size.height) {
                                var x = step * 0.6f
                                while (x < size.width) {
                                    drawCircle(color = stageDotColor, radius = dotR, center = Offset(x, y))
                                    x += step
                                }
                                y += step
                            }
                        }

                        Box(
                            modifier = Modifier
                                .padding(vertical = 16.dp, horizontal = 10.dp)
                                .width(animW)
                                .height(animH)
                                .shadow(
                                    elevation = 8.dp,
                                    shape = previewCardShape,
                                    ambientColor = Color.Black.copy(alpha = 0.16f),
                                    spotColor = Color.Black.copy(alpha = 0.16f),
                                )
                                .border(0.85.dp, previewCardBorder, previewCardShape)
                                .clip(previewCardShape),
                        ) {
                            ServiceBentoCardContent(
                                item = ServiceLayoutItem(
                                    id = "preview_${type.name}",
                                    type = type,
                                    span = selectedSpan,
                                ),
                                data = renderData,
                                isEditMode = true,
                                animateWeather = false,
                                onNavigate = {},
                                onMarkExpressPickedUp = {},
                                onBulletinItemClick = {},
                                onBulletinRetry = {},
                            )
                        }
                    }

                    if (type.supportedSpans.size > 1) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            type.supportedSpans.forEach { span ->
                                val active = span == selectedSpan
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (active) primary.copy(alpha = 0.16f)
                                            else NexioTheme.colorScheme.surfaceContainerHigh,
                                        )
                                        .clickable { onSelectSpan(span) }
                                        .padding(horizontal = 11.dp, vertical = 5.dp),
                                ) {
                                    NexioText(
                                        text = span.label,
                                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (active) primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }

                    if (isAdded) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ContinuousRoundedRectangle(11.dp))
                                .background(BentoAlertRed.copy(alpha = 0.11f))
                                .clickable(onClick = onRemove)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = stringResource(Res.string.service_bento_remove_from_canvas),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BentoAlertRed,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ContinuousRoundedRectangle(11.dp))
                                .background(primary)
                                .clickable(onClick = onAdd)
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = stringResource(Res.string.service_bento_add_with_span, selectedSpan.label),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactActionChip(
    text: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        NexioText(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun SectionPresetChip(
    label: String,
    added: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (added) {
        NexioTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    } else {
        NexioTheme.colorScheme.surfaceContainerHigh
    }
    val fg = if (added) {
        NexioTheme.colorScheme.onSurfaceVariantSummary
    } else {
        NexioTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NexioIcon(
                imageVector = NexioIcons.Add,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp),
            )
            NexioText(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = fg,
            )
        }
    }
}
