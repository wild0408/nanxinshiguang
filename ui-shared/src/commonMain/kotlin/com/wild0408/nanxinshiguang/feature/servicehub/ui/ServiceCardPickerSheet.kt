package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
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
import com.haooz.softglass.shape.ContinuousCapsule

private enum class PickerFilterTab {
    ALL,
    AVAILABLE,
    ASSETS,
    ACADEMIC,
    CAMPUS_LIFE,
    BULLETIN,
    SECTION,
}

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
                                .clip(ContinuousCapsule)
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
                                        .clip(ContinuousCapsule)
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
