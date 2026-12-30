package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Edit
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.motion.TransitionLayerSnapshot
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveWindowTier
import com.wild0408.nanxinshiguang.core.ui.components.MainTabScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.rememberAdaptiveWindowMetrics
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutPreset
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.nav_service
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_action_add_card
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_action_done
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_custom_section_hint
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_edit_hint
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_edit_title
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_express_picked_toast
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_removed_toast
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_rename_section_title
import org.jetbrains.compose.resources.stringResource

data class ServiceHubActions(
    val onNavigate: (ServiceHubTarget) -> Unit,
    val onNavigateWithMorph: ((ServiceHubTarget, sourceId: String, cardRect: Rect, snapshot: TransitionLayerSnapshot?) -> Unit)? = null,
    val onBulletinItemClick: (BulletinItem) -> Unit,
    val onBulletinRetry: () -> Unit,
    val onMarkExpressPickedUp: (String) -> Unit,
    val onRefreshWeather: () -> Unit,
    val onRefreshAll: (() -> Unit)? = null,
    val onEnsureWeatherRadarLoaded: () -> Unit,
    val onFetchRadarTileBytes: suspend (String) -> ByteArray?,
    val onConsumeLastAddedCardEvent: () -> Unit,
    val onSaveLayoutOrder: (List<ServiceLayoutItem>) -> Unit,
    val onResizeLayoutItem: (id: String, span: ServiceCardSpan) -> Unit,
    val onRemoveLayoutItem: (String) -> Unit,
    val onAddFunctionalCard: (ServiceCardType, ServiceCardSpan) -> Unit,
    val onAddSectionHeader: (presetKey: String?, customTitle: String?) -> Unit,
    val onRenameSectionHeader: (id: String, newTitle: String) -> Unit,
    val onApplyLayoutPreset: (ServiceLayoutPreset) -> Unit,
    val onExportLayoutShareCode: () -> String,
    val onImportLayoutShareCode: (rawCode: String, onResult: (Boolean) -> Unit) -> Unit,
    val onResetLayoutToDefault: () -> Unit,
)

/**
 * 跨平台服务页核心内容：Bento 自由拖拽缩放网格 + 卡片库 + 气象雷达详情弹窗 + 分区标题重命名。
 */
@Composable
fun ServiceContent(
    layoutItems: List<ServiceLayoutItem>,
    renderData: ServiceBentoRenderData,
    lastAddedCardEvent: Pair<String, Long>?,
    contentBackdrop: LayerBackdrop,
    isEditMode: Boolean,
    onEditModeChange: (Boolean) -> Unit,
    actions: ServiceHubActions,
    isTabActive: Boolean = true,
    reselectCounter: Int = 0,
    extraSheetOpen: Boolean = false,
    isRefreshing: Boolean = false,
    idleEndAction: (@Composable (backdropAlpha: Float, shadowAlpha: Float, backdrop: GlassBackdrop) -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    var showWeatherDetailSheet by remember { mutableStateOf(false) }
    var selectedEditItemId by remember { mutableStateOf<String?>(null) }
    var showCardPickerSheet by remember { mutableStateOf(false) }
    var renamingSectionItem by remember { mutableStateOf<ServiceLayoutItem?>(null) }

    LaunchedEffect(isEditMode) {
        if (!isEditMode) {
            selectedEditItemId = null
        }
    }

    val removedToastText = stringResource(Res.string.service_bento_removed_toast)
    val expressPickedToast = stringResource(Res.string.service_bento_express_picked_toast)
    val surfaceColor = NexioTheme.colorScheme.surface
    val scrollState = rememberScrollState()
    val anySheetOpen = showCardPickerSheet || showWeatherDetailSheet || extraSheetOpen
    val backdropRecordKey = remember(
        surfaceColor.value,
        isEditMode,
        selectedEditItemId,
        layoutItems,
        renderData.weatherState.snapshot,
        renderData.cardSummary,
        renderData.electricityBalance,
        renderData.electricityRoomLabel,
        renderData.academicSummary,
        renderData.pendingExpressParcels.size,
        renderData.sevenMaOverviewState,
        renderData.bulletinItems.size,
        renderData.portalBound,
    ) {
        listOf(
            surfaceColor.value,
            isEditMode,
            selectedEditItemId,
            layoutItems,
            renderData.weatherState.snapshot,
            renderData.cardSummary,
            renderData.electricityBalance,
            renderData.electricityRoomLabel,
            renderData.academicSummary,
            renderData.pendingExpressParcels.size,
            renderData.sevenMaOverviewState,
            renderData.bulletinItems.size,
            renderData.portalBound,
        )
    }
    val scrollRecordPredicate = remember(scrollState) {
        var lastScrollValue = Int.MIN_VALUE
        {
            val cur = scrollState.value
            (cur != lastScrollValue).also { lastScrollValue = cur }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MainTabScaffold(
            title = if (isEditMode) {
                stringResource(Res.string.service_bento_edit_title)
            } else {
                stringResource(Res.string.nav_service)
            },
            contentBackdrop = contentBackdrop,
            backdropRecordKey = backdropRecordKey,
            extraMustRecord = scrollRecordPredicate,
            endAction = if (isEditMode) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                selectedEditItemId = null
                                showCardPickerSheet = true
                            },
                            backdrop = backdrop,
                            icon = NexioIcons.Add,
                            contentDescription = stringResource(Res.string.service_bento_action_add_card),
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onEditModeChange(false)
                                selectedEditItemId = null
                            },
                            backdrop = backdrop,
                            icon = NexioIcons.Ok,
                            contentDescription = stringResource(Res.string.service_bento_action_done),
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    }
                }
            } else {
                idleEndAction ?: { backdropAlpha, shadowAlpha, backdrop ->
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onEditModeChange(true)
                            selectedEditItemId = null
                        },
                        backdrop = backdrop,
                        icon = NexioIcons.Edit,
                        contentDescription = stringResource(Res.string.service_bento_edit_title),
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                }
            },
        ) { contentPadding, scrollBehavior, _ ->
            val windowMetrics = rememberAdaptiveWindowMetrics()
            val columns = when (windowMetrics.tier) {
                AdaptiveWindowTier.FREEFORM_COMPACT,
                AdaptiveWindowTier.PHONE,
                -> 4
                AdaptiveWindowTier.MEDIUM_EXPANDED -> 6
                AdaptiveWindowTier.LARGE_TABLET -> 8
            }

            var viewportHeightPx by remember { mutableFloatStateOf(0f) }

            LaunchedEffect(reselectCounter) {
                if (reselectCounter > 0) {
                    if (isEditMode) {
                        onEditModeChange(false)
                        selectedEditItemId = null
                    }
                    scrollBehavior.state.heightOffset = 0f
                    scrollState.animateScrollTo(0)
                }
            }

            AdaptiveContentContainer(metrics = windowMetrics) {
                val refreshAction = actions.onRefreshAll
                val bentoBody: @Composable () -> Unit = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { size -> viewportHeightPx = size.height.toFloat() },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .scrollEdge(scrollState, scrollBehavior, overscroll = false)
                                .overScrollVertical()
                                .nestedScroll(scrollBehavior.nestedScrollConnection)
                                .verticalScroll(scrollState)
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = contentPadding.calculateTopPadding() + 6.dp,
                                    bottom = contentPadding.calculateBottomPadding() + 12.dp,
                                ),
                        ) {
                        AnimatedVisibility(
                            visible = isEditMode,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            EditModeHintBanner(
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                        }

                        if (layoutItems.isEmpty()) {
                            ServiceBentoEmptyCanvas(
                                onOpenPicker = { showCardPickerSheet = true },
                                onResetDefault = actions.onResetLayoutToDefault,
                            )
                        } else {
                            ServiceBentoGrid(
                                items = layoutItems,
                                columns = columns,
                                isEditMode = isEditMode,
                                pauseAnimations = !isTabActive || anySheetOpen,
                                selectedEditItemId = selectedEditItemId,
                                scrollState = scrollState,
                                viewportHeightPx = viewportHeightPx,
                                lastAddedCardEvent = lastAddedCardEvent,
                                onConsumeAddedCardEvent = actions.onConsumeLastAddedCardEvent,
                                onEnterEditMode = {
                                    onEditModeChange(true)
                                    selectedEditItemId = null
                                },
                                onSelectEditItem = { selectedEditItemId = it },
                                onCardClick = { clicked ->
                                    when {
                                        clicked.type.isSectionHeader -> Unit
                                        clicked.type == ServiceCardType.WEATHER -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            if (renderData.weatherState.snapshot == null) {
                                                actions.onRefreshWeather()
                                            }
                                            showWeatherDetailSheet = true
                                        }
                                        clicked.type == ServiceCardType.NOW_ACTION -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            actions.onNavigate(targetForNowChip(renderData.nowBrief.primaryAction))
                                        }
                                        else -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            actions.onNavigate(targetForCardType(clicked.type))
                                        }
                                    }
                                },
                                onCardClickWithBounds = { clicked, bounds, snapshot ->
                                    when {
                                        clicked.type.isSectionHeader -> Unit
                                        clicked.type == ServiceCardType.WEATHER -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            if (renderData.weatherState.snapshot == null) {
                                                actions.onRefreshWeather()
                                            }
                                            showWeatherDetailSheet = true
                                        }
                                        clicked.type == ServiceCardType.NOW_ACTION -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            val target = targetForNowChip(renderData.nowBrief.primaryAction)
                                            actions.onNavigateWithMorph?.invoke(target, clicked.id, bounds, snapshot)
                                                ?: actions.onNavigate(target)
                                        }
                                        else -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            val target = targetForCardType(clicked.type)
                                            actions.onNavigateWithMorph?.invoke(target, clicked.id, bounds, snapshot)
                                                ?: actions.onNavigate(target)
                                        }
                                    }
                                },
                                onSectionRenameRequest = { sectionItem ->
                                    renamingSectionItem = sectionItem
                                },
                                onOrderChange = actions.onSaveLayoutOrder,
                                onResizeItem = actions.onResizeLayoutItem,
                                onRemoveItem = { removed ->
                                    actions.onRemoveLayoutItem(removed.id)
                                    ToastManager.show(removedToastText)
                                },
                                cardContent = { item, editMode, _ ->
                                    ServiceBentoCardContent(
                                        item = item,
                                        data = renderData,
                                        isEditMode = editMode,
                                        animateWeather = isTabActive && !anySheetOpen && !editMode,
                                        onNavigate = actions.onNavigate,
                                        onMarkExpressPickedUp = { parcelId ->
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            actions.onMarkExpressPickedUp(parcelId)
                                            ToastManager.show(expressPickedToast)
                                        },
                                        onBulletinItemClick = actions.onBulletinItemClick,
                                        onBulletinRetry = actions.onBulletinRetry,
                                    )
                                },
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                }
                // 始终保持 NexioPullRefreshBox 节点稳定，避免切换 isEditMode 时销毁重建
                // ServiceBentoGrid 导致进入/退出编辑模式的过渡动画丢失。
                NexioPullRefreshBox(
                    isRefreshing = isRefreshing && refreshAction != null && !isEditMode,
                    onRefresh = {
                        if (refreshAction != null && !isEditMode) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            refreshAction()
                        }
                    },
                    indicatorTopPadding = contentPadding.calculateTopPadding(),
                    enabled = refreshAction != null && !isEditMode,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    bentoBody()
                }
            }
        }

        ServiceCardPickerSheet(
            show = showCardPickerSheet,
            currentItems = layoutItems,
            renderData = renderData,
            onDismiss = { showCardPickerSheet = false },
            onAddFunctionalCard = actions.onAddFunctionalCard,
            onResizeExistingCard = actions.onResizeLayoutItem,
            onRemoveExistingCard = actions.onRemoveLayoutItem,
            onAddSectionHeader = actions.onAddSectionHeader,
            onApplyPreset = actions.onApplyLayoutPreset,
            onExportShareCode = actions.onExportLayoutShareCode,
            onImportShareCode = actions.onImportLayoutShareCode,
            onResetDefault = actions.onResetLayoutToDefault,
        )

        ServiceWeatherDetailSheet(
            show = showWeatherDetailSheet,
            weatherState = renderData.weatherState,
            onDismiss = { showWeatherDetailSheet = false },
            onRefresh = {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                actions.onRefreshWeather()
            },
            onEnsureRadarLoaded = actions.onEnsureWeatherRadarLoaded,
            onFetchRadarTileBytes = actions.onFetchRadarTileBytes,
        )

        val sectionToRename = renamingSectionItem
        NexioInputDialog(
            show = sectionToRename != null,
            title = stringResource(Res.string.service_bento_rename_section_title),
            initialValue = sectionToRename?.let { resolveSectionTitle(it) }.orEmpty(),
            label = stringResource(Res.string.service_bento_custom_section_hint),
            onConfirm = { newTitle ->
                if (sectionToRename != null && newTitle.isNotBlank()) {
                    actions.onRenameSectionHeader(sectionToRename.id, newTitle)
                }
            },
            onDismiss = { renamingSectionItem = null },
        )
    }
}

@Composable
private fun EditModeHintBanner(
    modifier: Modifier = Modifier,
) {
    val shape = remember { ContinuousRoundedRectangle(12.dp) }
    val primary = NexioTheme.colorScheme.primary
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(primary.copy(alpha = 0.10f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        NexioText(
            text = stringResource(Res.string.service_bento_edit_hint),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = primary,
        )
    }
}
