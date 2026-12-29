package com.wild0408.nanxinshiguang.feature.express.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioEmptyStateCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioErrorRetryCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioFreshnessChip
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.utils.formatRelativeShortTime
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.feature.express.data.ExpressState
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.content_copy_24px
import com.wild0408.nanxinshiguang.uishared.resources.express_action_clear_picked_up
import com.wild0408.nanxinshiguang.uishared.resources.express_action_copy_code
import com.wild0408.nanxinshiguang.uishared.resources.express_action_grant_sms
import com.wild0408.nanxinshiguang.uishared.resources.express_action_open_settings
import com.wild0408.nanxinshiguang.uishared.resources.express_action_paste_short
import com.wild0408.nanxinshiguang.uishared.resources.express_action_picked_up_short
import com.wild0408.nanxinshiguang.uishared.resources.express_action_restore_short
import com.wild0408.nanxinshiguang.uishared.resources.express_action_show_more
import com.wild0408.nanxinshiguang.uishared.resources.express_action_sync_now
import com.wild0408.nanxinshiguang.uishared.resources.express_add_a11y
import com.wild0408.nanxinshiguang.uishared.resources.express_clear_confirm_summary
import com.wild0408.nanxinshiguang.uishared.resources.express_clear_confirm_title
import com.wild0408.nanxinshiguang.uishared.resources.express_copied_code_toast
import com.wild0408.nanxinshiguang.uishared.resources.express_empty_all_done_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.express_empty_all_done_title
import com.wild0408.nanxinshiguang.uishared.resources.express_empty_no_perm_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.express_empty_no_perm_title
import com.wild0408.nanxinshiguang.uishared.resources.express_empty_picked_up_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.express_empty_picked_up_title
import com.wild0408.nanxinshiguang.uishared.resources.express_empty_sms_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.express_empty_sms_title
import com.wild0408.nanxinshiguang.uishared.resources.express_last_sync_format
import com.wild0408.nanxinshiguang.uishared.resources.express_mode_manual
import com.wild0408.nanxinshiguang.uishared.resources.express_mode_paste_sms
import com.wild0408.nanxinshiguang.uishared.resources.express_no_pending_summary
import com.wild0408.nanxinshiguang.uishared.resources.express_not_synced_yet
import com.wild0408.nanxinshiguang.uishared.resources.express_oem_action_dismiss
import com.wild0408.nanxinshiguang.uishared.resources.express_pending_unit
import com.wild0408.nanxinshiguang.uishared.resources.express_permission_card_subtitle
import com.wild0408.nanxinshiguang.uishared.resources.express_permission_card_title
import com.wild0408.nanxinshiguang.uishared.resources.express_picked_up_badge
import com.wild0408.nanxinshiguang.uishared.resources.express_picked_up_summary
import com.wild0408.nanxinshiguang.uishared.resources.express_scan_days_chip
import com.wild0408.nanxinshiguang.uishared.resources.express_station_all
import com.wild0408.nanxinshiguang.uishared.resources.express_station_count_summary
import com.wild0408.nanxinshiguang.uishared.resources.express_sync_a11y
import com.wild0408.nanxinshiguang.uishared.resources.express_sync_failed_title
import com.wild0408.nanxinshiguang.uishared.resources.express_syncing
import com.wild0408.nanxinshiguang.uishared.resources.express_tab_pending_label
import com.wild0408.nanxinshiguang.uishared.resources.express_tab_picked_up_label
import com.wild0408.nanxinshiguang.uishared.resources.express_title
import com.wild0408.nanxinshiguang.uishared.resources.express_tracking_tail_format
import com.wild0408.nanxinshiguang.uishared.resources.express_yesterday_format
import com.wild0408.nanxinshiguang.uishared.resources.inventory_2_24px
import com.wild0408.nanxinshiguang.uishared.resources.location_on_24px
import com.wild0408.nanxinshiguang.uishared.resources.service_action_retry
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import com.haooz.softglass.shape.ContinuousCapsule

private const val PICKED_UP_PAGE_STEP = 30

@Composable
fun ExpressContent(
    expressState: ExpressState,
    uiState: ExpressContentUiState,
    actions: ExpressActions,
) {
    val platformHost = LocalPlatformUiHost.current
    val capabilities = platformHost.capabilities
    val haptic = LocalHapticFeedback.current

    var showAddSheet by remember { mutableStateOf(false) }
    var addSheetInitialMode by remember { mutableStateOf(ExpressAddMode.PASTE_SMS) }
    var detailParcel by remember { mutableStateOf<ExpressParcel?>(null) }
    var editingParcel by remember { mutableStateOf<ExpressParcel?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val copiedToastTemplate = stringResource(Res.string.express_copied_code_toast, "__CODE__")
    val yesterdayTemplate = stringResource(Res.string.express_yesterday_format, "__TIME__")
    val copyCode: (ExpressParcel) -> Unit = { parcel ->
        platformHost.copyText("express_pickup_code", parcel.pickupCode)
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        ToastManager.show(copiedToastTemplate.replace("__CODE__", parcel.pickupCode))
    }

    val pendingParcels = remember(expressState.parcels) { expressState.pendingParcels }
    val pickedUpParcels = remember(expressState.parcels) { expressState.pickedUpParcels }
    var pickedUpVisibleLimit by remember { mutableIntStateOf(PICKED_UP_PAGE_STEP) }

    LaunchedEffect(uiState.selectedTab) {
        if (uiState.selectedTab == ExpressFilterTab.PENDING) {
            pickedUpVisibleLimit = PICKED_UP_PAGE_STEP
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DocumentPageScaffold(
            title = stringResource(Res.string.express_title),
            onBack = actions.onBack,
            endAction = { backdropAlpha, shadowAlpha, backdrop ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            addSheetInitialMode = ExpressAddMode.PASTE_SMS
                            showAddSheet = true
                        },
                        backdrop = backdrop,
                        icon = NexioIcons.Add,
                        contentDescription = stringResource(Res.string.express_add_a11y),
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                    if (capabilities.supportsSmsExpressSync) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                actions.onRequestSmsSyncOrPermission()
                            },
                            backdrop = backdrop,
                            icon = NexioIcons.Refresh,
                            contentDescription = stringResource(Res.string.express_sync_a11y),
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    }
                }
            },
        ) { paddingValues, scrollBehavior, _ ->
            NexioPullRefreshBox(
                isRefreshing = uiState.isSyncing,
                onRefresh = {
                    if (capabilities.supportsSmsExpressSync) {
                        actions.onRequestSmsSyncOrPermission()
                    }
                },
                indicatorTopPadding = paddingValues.calculateTopPadding(),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = paddingValues.calculateTopPadding() + 8.dp,
                        bottom = paddingValues.calculateBottomPadding() + 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 1. 顶部概览 / 权限引导卡片
                    item(key = "express_header") {
                        if (capabilities.supportsSmsExpressSync && !uiState.hasSmsPermission) {
                            ExpressSmsPermissionCard(
                                permissionRequestedOnce = uiState.permissionRequestedOnce,
                                onGrantPermission = actions.onRequestSmsSyncOrPermission,
                                onOpenPaste = {
                                    addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                    showAddSheet = true
                                },
                                onOpenSettings = actions.onOpenPermissionSettings,
                            )
                        } else {
                            ExpressOverviewCard(
                                pendingCount = pendingParcels.size,
                                stationCount = pendingParcels.map { it.station }.distinct().size,
                                lastSyncMillis = expressState.lastSyncMillis,
                                scanDays = expressState.scanDays,
                                isSyncing = uiState.isSyncing,
                                showSmsScanControls = capabilities.supportsSmsExpressSync,
                                yesterdayTemplate = yesterdayTemplate,
                                onSelectScanDays = actions.onChangeScanDays,
                                onOpenPaste = {
                                    addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                    showAddSheet = true
                                },
                            )
                        }
                    }

                    // 1.5 厂商通知类短信权限引导（仅 Android 端按需传入）
                    val oemBanner = uiState.oemSmsBanner
                    if (oemBanner != null) {
                        item(key = "express_oem_hint") {
                            ExpressOemSmsBannerCard(
                                banner = oemBanner,
                                onPrimaryAction = {
                                    if (oemBanner.opensOemPermissionSettings) {
                                        actions.onOpenPermissionSettings()
                                    } else {
                                        addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                        showAddSheet = true
                                    }
                                },
                                onDismiss = actions.onDismissOemHint,
                            )
                        }
                    }

                    // 1.6 通知栏免短信自动监听状态卡（仅支持通知栏监听的平台显示）
                    if (capabilities.supportsNotificationExpressListener) {
                        item(key = "express_notif_listener") {
                            ExpressNotificationListenerCard(
                                enabled = uiState.notifListenerEnabled,
                                onOpenSettings = actions.onOpenNotifListenerSettings,
                            )
                        }
                    }

                    // 1.7 鸿蒙等系统分享短信导入引导卡（无后台读短信权限平台）
                    if (!capabilities.supportsSmsExpressSync && capabilities.supportsInboundSharedText) {
                        item(key = "express_share_import_tip") {
                            ExpressShareImportTipCard(
                                onOpenPaste = {
                                    addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                    showAddSheet = true
                                },
                            )
                        }
                    }

                    // 2. 错误提示（若有）
                    val errorMsg = uiState.errorMessage
                    if (!errorMsg.isNullOrBlank()) {
                        item(key = "express_error") {
                            NexioErrorRetryCard(
                                title = stringResource(Res.string.express_sync_failed_title),
                                message = errorMsg,
                                retryLabel = stringResource(Res.string.service_action_retry),
                                onRetry = actions.onRequestSmsSyncOrPermission,
                            )
                        }
                    }

                    // 3. 固定全宽的弹簧滑动分段切换栏
                    item(key = "express_tabs") {
                        ExpressSegmentedBar(
                            firstLabel = stringResource(Res.string.express_tab_pending_label),
                            secondLabel = stringResource(Res.string.express_tab_picked_up_label),
                            firstBadge = pendingParcels.size.toString(),
                            secondBadge = pickedUpParcels.size.toString(),
                            firstBadgeAccent = if (pendingParcels.isNotEmpty()) ExpressAmber else null,
                            selectedIndex = if (uiState.selectedTab == ExpressFilterTab.PENDING) 0 else 1,
                            onSelect = { idx ->
                                actions.onSelectTab(
                                    if (idx == 0) ExpressFilterTab.PENDING
                                    else ExpressFilterTab.PICKED_UP,
                                )
                            },
                        )
                    }

                    // 4. Tab 内容区（含驿站筛选、已取件工具栏与包裹列表）
                    item(key = "express_tab_content") {
                        AnimatedContent(
                            targetState = uiState.selectedTab,
                            transitionSpec = {
                                val movingForward = targetState == ExpressFilterTab.PICKED_UP
                                val enterSlide = slideInHorizontally(
                                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                                ) { fullWidth ->
                                    val delta = (fullWidth * 0.14f).toInt()
                                    if (movingForward) delta else -delta
                                }
                                val exitSlide = slideOutHorizontally(
                                    animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
                                ) { fullWidth ->
                                    val delta = (fullWidth * 0.10f).toInt()
                                    if (movingForward) -delta else delta
                                }
                                (enterSlide + fadeIn(tween(durationMillis = 220, delayMillis = 40))) togetherWith
                                    (exitSlide + fadeOut(tween(durationMillis = 130))) using
                                    SizeTransform(clip = false)
                            },
                            label = "expressTabTransition",
                        ) { activeTab ->
                            val tabParcels = if (activeTab == ExpressFilterTab.PENDING) {
                                pendingParcels
                            } else {
                                pickedUpParcels
                            }
                            val tabStations = remember(tabParcels) {
                                tabParcels.map { it.station }.distinct()
                            }
                            val activeStation = if (activeTab == uiState.selectedTab) {
                                uiState.selectedStation?.takeIf { it in tabStations }
                            } else {
                                null
                            }
                            val filteredParcels = remember(tabParcels, activeStation) {
                                if (activeStation == null) tabParcels
                                else tabParcels.filter { it.station == activeStation }
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(11.dp),
                            ) {
                                if (activeTab == ExpressFilterTab.PICKED_UP && pickedUpParcels.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        NexioText(
                                            text = stringResource(
                                                Res.string.express_picked_up_summary,
                                                pickedUpParcels.size,
                                            ),
                                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                            fontSize = 12.5.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(ContinuousCapsule)
                                                .background(Color(0xFFD93F3C).copy(alpha = 0.11f))
                                                .clickable { showClearConfirm = true }
                                                .padding(horizontal = 11.dp, vertical = 5.dp),
                                        ) {
                                            NexioText(
                                                text = stringResource(Res.string.express_action_clear_picked_up),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFFD93F3C),
                                            )
                                        }
                                    }
                                }

                                if (tabStations.size >= 2) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        item(key = "${activeTab}_station_all") {
                                            StationFilterChip(
                                                label = stringResource(Res.string.express_station_all),
                                                selected = activeStation == null,
                                                onClick = { actions.onSelectStation(null) },
                                            )
                                        }
                                        items(tabStations, key = { "${activeTab}_station_$it" }) { station ->
                                            StationFilterChip(
                                                label = station,
                                                selected = activeStation == station,
                                                onClick = { actions.onSelectStation(station) },
                                            )
                                        }
                                    }
                                }

                                AnimatedContent(
                                    targetState = activeStation to filteredParcels,
                                    transitionSpec = {
                                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                                    },
                                    label = "expressStationFilterAnim",
                                ) { (_, listToShow) ->
                                    if (listToShow.isEmpty()) {
                                        when {
                                            activeTab == ExpressFilterTab.PICKED_UP -> {
                                                NexioEmptyStateCard(
                                                    title = stringResource(Res.string.express_empty_picked_up_title),
                                                    subtitle = stringResource(Res.string.express_empty_picked_up_subtitle),
                                                )
                                            }

                                            pickedUpParcels.isNotEmpty() -> {
                                                NexioEmptyStateCard(
                                                    title = stringResource(Res.string.express_empty_all_done_title),
                                                    subtitle = stringResource(Res.string.express_empty_all_done_subtitle),
                                                    actionLabel = if (capabilities.supportsSmsExpressSync) {
                                                        stringResource(Res.string.express_action_sync_now)
                                                    } else {
                                                        stringResource(Res.string.express_mode_paste_sms)
                                                    },
                                                    onAction = {
                                                        if (capabilities.supportsSmsExpressSync) {
                                                            actions.onRequestSmsSyncOrPermission()
                                                        } else {
                                                            addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                                            showAddSheet = true
                                                        }
                                                    },
                                                )
                                            }

                                            capabilities.supportsSmsExpressSync && uiState.hasSmsPermission -> {
                                                NexioEmptyStateCard(
                                                    title = stringResource(Res.string.express_empty_sms_title),
                                                    subtitle = stringResource(
                                                        Res.string.express_empty_sms_subtitle,
                                                        expressState.scanDays,
                                                    ),
                                                    actionLabel = stringResource(Res.string.express_mode_paste_sms),
                                                    onAction = {
                                                        addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                                        showAddSheet = true
                                                    },
                                                )
                                            }

                                            else -> {
                                                NexioEmptyStateCard(
                                                    title = stringResource(Res.string.express_empty_no_perm_title),
                                                    subtitle = stringResource(Res.string.express_empty_no_perm_subtitle),
                                                    actionLabel = stringResource(Res.string.express_mode_manual),
                                                    onAction = {
                                                        addSheetInitialMode = ExpressAddMode.MANUAL
                                                        showAddSheet = true
                                                    },
                                                )
                                            }
                                        }
                                    } else {
                                        val visibleItems = if (activeTab == ExpressFilterTab.PICKED_UP) {
                                            listToShow.take(pickedUpVisibleLimit)
                                        } else {
                                            listToShow
                                        }
                                        val remainingCount = (listToShow.size - visibleItems.size).coerceAtLeast(0)

                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(11.dp),
                                        ) {
                                            if (activeTab == ExpressFilterTab.PENDING) {
                                                val grouped = remember(visibleItems) {
                                                    val map = LinkedHashMap<String, MutableList<ExpressParcel>>()
                                                    visibleItems.forEach { p ->
                                                        map.getOrPut(p.station) { mutableListOf() }.add(p)
                                                    }
                                                    map.entries.map { it.key to it.value.toList() }
                                                }
                                                grouped.forEach { (stationName, groupItems) ->
                                                    if (groupItems.size >= 2) {
                                                        ExpressStationGroupCard(
                                                            station = stationName,
                                                            parcels = groupItems,
                                                            onCopyCode = copyCode,
                                                            onOpenDetail = { detailParcel = it },
                                                            onTogglePickedUp = actions.onTogglePickedUp,
                                                            onMarkAllPickedUp = {
                                                                actions.onMarkStationPickedUp(stationName)
                                                            },
                                                            onOpenMap = { actions.onOpenCampusMap(stationName) },
                                                        )
                                                    } else {
                                                        val parcel = groupItems.first()
                                                        ExpressParcelCard(
                                                            parcel = parcel,
                                                            yesterdayTemplate = yesterdayTemplate,
                                                            onClick = { detailParcel = parcel },
                                                            onCopyCode = { copyCode(parcel) },
                                                            onTogglePickedUp = {
                                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                                actions.onTogglePickedUp(parcel)
                                                            },
                                                        )
                                                    }
                                                }
                                            } else {
                                                visibleItems.forEach { parcel ->
                                                    ExpressParcelCard(
                                                        parcel = parcel,
                                                        yesterdayTemplate = yesterdayTemplate,
                                                        onClick = { detailParcel = parcel },
                                                        onCopyCode = { copyCode(parcel) },
                                                        onTogglePickedUp = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                            actions.onTogglePickedUp(parcel)
                                                        },
                                                    )
                                                }
                                            }
                                            if (remainingCount > 0) {
                                                NexioTextButton(
                                                    text = stringResource(
                                                        Res.string.express_action_show_more,
                                                        remainingCount,
                                                    ),
                                                    onClick = { pickedUpVisibleLimit += PICKED_UP_PAGE_STEP },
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
        }

        ExpressAddOrPasteSheet(
            show = showAddSheet,
            initialMode = addSheetInitialMode,
            onDismiss = { showAddSheet = false },
            onImportSmsText = { raw ->
                actions.onImportSmsText(raw) { success ->
                    if (success) showAddSheet = false
                }
            },
            onAddManual = { code, station, carrier ->
                actions.onAddManualParcel(code, station, carrier) { success ->
                    if (success) showAddSheet = false
                }
            },
        )

        ExpressDetailDialog(
            parcel = detailParcel,
            onDismiss = { detailParcel = null },
            onCopyCode = copyCode,
            onOpenMap = actions.onOpenCampusMap,
            onEdit = { target -> editingParcel = target },
            onTogglePickedUp = { target ->
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                actions.onTogglePickedUp(target)
            },
            onDelete = { target -> actions.onDeleteParcel(target.id) },
        )

        ExpressEditDialog(
            parcel = editingParcel,
            onDismiss = { editingParcel = null },
            onSave = { id, code, station, carrier ->
                actions.onUpdateParcel(id, code, station, carrier)
            },
        )

        NexioConfirmDialog(
            show = showClearConfirm,
            title = stringResource(Res.string.express_clear_confirm_title),
            summary = stringResource(Res.string.express_clear_confirm_summary, pickedUpParcels.size),
            confirmText = stringResource(Res.string.express_action_clear_picked_up),
            onConfirm = actions.onClearPickedUp,
            onDismiss = { showClearConfirm = false },
        )
    }
}

@Composable
private fun ExpressOemSmsBannerCard(
    banner: ExpressOemSmsBannerModel,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = if (banner.isWarning) ExpressAmber else NexioTheme.colorScheme.primary
    val containerShape = remember { ContinuousRoundedRectangle(14.dp) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(containerShape)
                .background(accent.copy(alpha = if (banner.isWarning) 0.08f else 0.05f))
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = banner.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
            NexioText(
                text = banner.body,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .background(accent.copy(alpha = 0.16f))
                        .clickable(onClick = onPrimaryAction)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    NexioText(
                        text = banner.actionLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.express_oem_action_dismiss),
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpressSmsPermissionCard(
    permissionRequestedOnce: Boolean,
    onGrantPermission: () -> Unit,
    onOpenPaste: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(12.dp) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(iconShape)
                        .background(ExpressAmber.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = vectorResource(Res.drawable.inventory_2_24px),
                        contentDescription = null,
                        tint = ExpressAmber,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = stringResource(Res.string.express_permission_card_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NexioText(
                        text = stringResource(Res.string.express_permission_card_subtitle),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NexioTextButton(
                    text = if (permissionRequestedOnce) {
                        stringResource(Res.string.express_action_open_settings)
                    } else {
                        stringResource(Res.string.express_action_grant_sms)
                    },
                    onClick = if (permissionRequestedOnce) onOpenSettings else onGrantPermission,
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = stringResource(Res.string.express_mode_paste_sms),
                    onClick = onOpenPaste,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
