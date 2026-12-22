package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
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
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardCategory
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceSectionPresets

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServiceCardPickerSheet(
    show: Boolean,
    currentItems: List<ServiceLayoutItem>,
    renderData: ServiceBentoRenderData,
    onDismiss: () -> Unit,
    onAddFunctionalCard: (ServiceCardType, ServiceCardSpan) -> Unit,
    onAddSectionHeader: (presetKey: String?, customTitle: String?) -> Unit,
    onResetDefault: () -> Unit,
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val activeTypes = remember(currentItems) {
        currentItems.mapTo(HashSet()) { it.type }
    }
    val activePresetSections = remember(currentItems) {
        currentItems.mapNotNull { it.sectionPresetKey }.toSet()
    }
    val chosenSpans = remember { mutableStateMapOf<ServiceCardType, ServiceCardSpan>() }
    var showCustomSectionDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    BlurBottomSheet(
        show = show,
        title = stringResource(R.string.service_bento_picker_title),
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
                    contentDescription = stringResource(R.string.action_close),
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
                    contentDescription = stringResource(R.string.service_bento_action_reset),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        },
    ) {
        if (!show) return@BlurBottomSheet
        val expanded = LocalBlurBottomSheetContentExpanded.current

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (expanded) Modifier.fillMaxHeight() else Modifier)
                .overScrollVertical()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = statusBarTop + 68.dp,
                    bottom = navBarBottom + 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. 分区标题条区域（可添加预置分区或自定义分区标题）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallTitle(text = stringResource(R.string.service_bento_section_header_name))
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NexioText(
                            text = stringResource(R.string.service_bento_section_header_desc),
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ServiceSectionPresets.allPresetKeys.forEach { presetKey ->
                                val alreadyAdded = presetKey in activePresetSections
                                val label = resolvePresetSectionTitle(presetKey)
                                SectionPresetChip(
                                    label = label,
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
                                        text = stringResource(R.string.service_bento_custom_section_add),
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

            // 2. 按原有 4 大分区列出全部业务卡片
            val categorySections = listOf(
                ServiceCardCategory.ASSETS to stringResource(R.string.service_section_assets),
                ServiceCardCategory.ACADEMIC to stringResource(R.string.service_section_academic),
                ServiceCardCategory.CAMPUS_LIFE to stringResource(R.string.service_section_campus_life),
                ServiceCardCategory.BULLETIN to stringResource(R.string.service_section_bulletin),
            )

            categorySections.forEach { (category, sectionLabel) ->
                val cardsInCategory = remember(category) {
                    ServiceCardType.functionalTypes.filter { it.category == category }
                }
                if (cardsInCategory.isEmpty()) return@forEach

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallTitle(text = sectionLabel)
                    cardsInCategory.forEach { type ->
                        val meta = resolveServiceCardMeta(type, renderData)
                        val isAdded = type in activeTypes
                        val selectedSpan = chosenSpans[type] ?: type.defaultSpan

                        PickerCardRow(
                            type = type,
                            meta = meta,
                            isAdded = isAdded,
                            selectedSpan = selectedSpan,
                            onSelectSpan = { chosenSpans[type] = it },
                            onAdd = {
                                onAddFunctionalCard(type, selectedSpan)
                                onDismiss()
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    NexioInputDialog(
        show = showCustomSectionDialog,
        title = stringResource(R.string.service_bento_custom_section_dialog_title),
        label = stringResource(R.string.service_bento_custom_section_hint),
        onConfirm = { input ->
            if (input.isNotBlank()) {
                onAddSectionHeader(null, input)
                onDismiss()
            }
        },
        onDismiss = { showCustomSectionDialog = false },
    )

    NexioConfirmDialog(
        show = showResetConfirm,
        title = stringResource(R.string.service_bento_reset_confirm_title),
        summary = stringResource(R.string.service_bento_reset_confirm_summary),
        confirmText = stringResource(R.string.service_bento_action_reset),
        onConfirm = {
            onResetDefault()
            onDismiss()
        },
        onDismiss = { showResetConfirm = false },
    )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickerCardRow(
    type: ServiceCardType,
    meta: ServiceCardMeta,
    isAdded: Boolean,
    selectedSpan: ServiceCardSpan,
    onSelectSpan: (ServiceCardSpan) -> Unit,
    onAdd: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    val primary = NexioTheme.colorScheme.primary

    Card(modifier = Modifier.fillMaxWidth()) {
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
                        imageVector = ImageVector.vectorResource(meta.iconRes),
                        contentDescription = null,
                        tint = meta.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = meta.title,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    NexioText(
                        text = meta.subtitle,
                        fontSize = 11.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isAdded) {
                    StatusPill(
                        text = stringResource(R.string.service_bento_already_added),
                        color = BentoBoundGreen,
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
                            text = stringResource(R.string.service_bento_add_short),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            if (!isAdded && type.supportedSpans.size > 1) {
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
                                .padding(horizontal = 10.dp, vertical = 4.dp),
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
        }
    }
}
