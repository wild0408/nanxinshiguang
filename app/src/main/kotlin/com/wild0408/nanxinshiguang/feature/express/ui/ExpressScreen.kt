package com.wild0408.nanxinshiguang.feature.express.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.common.AppStrings
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.platform.oem.OemSettingsNavigator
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
import com.wild0408.nanxinshiguang.feature.express.data.ExpressOemSmsHint
import com.wild0408.nanxinshiguang.feature.express.data.ExpressParcel
import com.wild0408.nanxinshiguang.service.ExpressNotificationListenerService
import org.koin.compose.viewmodel.koinViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val ExpressAmber = Color(0xFFCF7A1E)
private val ExpressGreen = Color(0xFF2E9E5B)
private val ExpressBlue = Color(0xFF2B8AE2)
private val ExpressViolet = Color(0xFF7B5CE6)
private val ExpressRose = Color(0xFFDC547A)
private val ExpressTeal = Color(0xFF0E9AA7)

private val SCAN_DAY_OPTIONS = listOf(7, 14, 30)
private const val PICKED_UP_PAGE_STEP = 30

@Composable
fun ExpressScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    viewModel: ExpressViewModel = koinViewModel(),
) {
    val expressState by viewModel.expressState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var addSheetInitialMode by remember { mutableStateOf(ExpressAddMode.PASTE_SMS) }
    var detailParcel by remember { mutableStateOf<ExpressParcel?>(null) }
    var editingParcel by remember { mutableStateOf<ExpressParcel?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var notifListenerEnabled by remember {
        mutableStateOf(ExpressNotificationListenerService.isEnabled(context))
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionRequestedOnce = true
        viewModel.onPermissionResult(granted)
    }

    LifecycleResumeEffect(Unit) {
        notifListenerEnabled = ExpressNotificationListenerService.isEnabled(context)
        viewModel.onScreenResumed()
        onPauseOrDispose {}
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        viewModel.consumeFeedback()
        ToastManager.show(message)
    }

    val copiedFormat = stringResource(R.string.express_copied_code_toast)
    val copyCode: (ExpressParcel) -> Unit = { parcel ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("express_pickup_code", parcel.pickupCode))
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        ToastManager.show(String.format(Locale.getDefault(), copiedFormat, parcel.pickupCode))
    }

    val requestSmsSyncOrPermission: () -> Unit = {
        if (uiState.hasSmsPermission) {
            viewModel.syncFromSms(userInitiated = true)
        } else {
            val activity = context.findActivity()
            val permanentlyDenied = permissionRequestedOnce &&
                activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(
                    activity,
                    Manifest.permission.READ_SMS,
                )
            if (permanentlyDenied) {
                openAppPermissionSettings(context)
            } else {
                smsPermissionLauncher.launch(Manifest.permission.READ_SMS)
            }
        }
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
            title = stringResource(R.string.express_title),
            onBack = onBack,
            endAction = { backdropAlpha, shadowAlpha, backdrop ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = {
                            addSheetInitialMode = ExpressAddMode.PASTE_SMS
                            showAddSheet = true
                        },
                        backdrop = backdrop,
                        icon = NexioIcons.Add,
                        contentDescription = stringResource(R.string.express_add_a11y),
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            requestSmsSyncOrPermission()
                        },
                        backdrop = backdrop,
                        icon = NexioIcons.Refresh,
                        contentDescription = stringResource(R.string.express_sync_a11y),
                        backdropAlpha = backdropAlpha,
                        shadowAlpha = shadowAlpha,
                    )
                }
            },
        ) { paddingValues, scrollBehavior, _ ->
            NexioPullRefreshBox(
                isRefreshing = uiState.isSyncing,
                onRefresh = requestSmsSyncOrPermission,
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
                        if (!uiState.hasSmsPermission) {
                            ExpressSmsPermissionCard(
                                permissionRequestedOnce = permissionRequestedOnce,
                                onGrantPermission = requestSmsSyncOrPermission,
                                onOpenPaste = {
                                    addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                    showAddSheet = true
                                },
                                onOpenSettings = { openAppPermissionSettings(context) },
                            )
                        } else {
                            ExpressOverviewCard(
                                pendingCount = pendingParcels.size,
                                stationCount = pendingParcels.map { it.station }.distinct().size,
                                lastSyncMillis = expressState.lastSyncMillis,
                                scanDays = expressState.scanDays,
                                isSyncing = uiState.isSyncing,
                                onSelectScanDays = viewModel::changeScanDays,
                                onOpenPaste = {
                                    addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                    showAddSheet = true
                                },
                            )
                        }
                    }

                    // 1.5 厂商通知类短信权限引导（小米澎湃 OS / ColorOS / OriginOS / 华为荣耀 / 鸿蒙容器 / 原生 Android）
                    val oemHint = uiState.oemSmsHint
                    if (oemHint != null) {
                        item(key = "express_oem_hint") {
                            ExpressOemSmsBannerCard(
                                hint = oemHint,
                                onPrimaryAction = {
                                    if (oemHint.opensOemPermissionSettings) {
                                        openAppPermissionSettings(context)
                                    } else {
                                        addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                        showAddSheet = true
                                    }
                                },
                                onDismiss = viewModel::dismissOemHint,
                            )
                        }
                    }

                    // 1.6 通知栏免短信自动监听状态卡（菜鸟 / 微信 / 淘宝 / 拼多多推送直接解析）
                    item(key = "express_notif_listener") {
                        ExpressNotificationListenerCard(
                            enabled = notifListenerEnabled,
                            onOpenSettings = {
                                ExpressNotificationListenerService.openSettings(context)
                            },
                        )
                    }

                    // 2. 错误提示（若有）
                    val errorMsg = uiState.errorMessage
                    if (!errorMsg.isNullOrBlank()) {
                        item(key = "express_error") {
                            NexioErrorRetryCard(
                                title = stringResource(R.string.express_sync_failed_title),
                                message = errorMsg,
                                retryLabel = stringResource(R.string.service_action_retry),
                                onRetry = requestSmsSyncOrPermission,
                            )
                        }
                    }

                    // 3. 固定全宽的弹簧滑动分段切换栏（切换时宽度不再抖动）
                    item(key = "express_tabs") {
                        ExpressSegmentedBar(
                            firstLabel = stringResource(R.string.express_tab_pending_label),
                            secondLabel = stringResource(R.string.express_tab_picked_up_label),
                            firstBadge = pendingParcels.size.toString(),
                            secondBadge = pickedUpParcels.size.toString(),
                            firstBadgeAccent = if (pendingParcels.isNotEmpty()) ExpressAmber else null,
                            selectedIndex = if (uiState.selectedTab == ExpressFilterTab.PENDING) 0 else 1,
                            onSelect = { idx ->
                                viewModel.selectTab(
                                    if (idx == 0) ExpressFilterTab.PENDING
                                    else ExpressFilterTab.PICKED_UP,
                                )
                            },
                        )
                    }

                    // 4. 带方向性平移与柔和淡入淡出的 Tab 内容区（含驿站筛选、已取件工具栏与包裹列表）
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
                                // 已取件工具栏：置于页面内部，避免挤压顶部分段控件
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
                                                R.string.express_picked_up_summary,
                                                pickedUpParcels.size,
                                            ),
                                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                            fontSize = 12.5.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(Color(0xFFD93F3C).copy(alpha = 0.11f))
                                                .clickable { showClearConfirm = true }
                                                .padding(horizontal = 11.dp, vertical = 5.dp),
                                        ) {
                                            NexioText(
                                                text = stringResource(R.string.express_action_clear_picked_up),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFFD93F3C),
                                            )
                                        }
                                    }
                                }

                                // 驿站快速筛选胶囊
                                if (tabStations.size >= 2) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        item(key = "${activeTab}_station_all") {
                                            StationFilterChip(
                                                label = stringResource(R.string.express_station_all),
                                                selected = activeStation == null,
                                                onClick = { viewModel.selectStation(null) },
                                            )
                                        }
                                        items(tabStations, key = { "${activeTab}_station_$it" }) { station ->
                                            StationFilterChip(
                                                label = station,
                                                selected = activeStation == station,
                                                onClick = { viewModel.selectStation(station) },
                                            )
                                        }
                                    }
                                }

                                // 列表或空状态（驿站筛选切换时柔和淡入淡出）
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
                                                    title = stringResource(R.string.express_empty_picked_up_title),
                                                    subtitle = stringResource(R.string.express_empty_picked_up_subtitle),
                                                )
                                            }

                                            pickedUpParcels.isNotEmpty() -> {
                                                NexioEmptyStateCard(
                                                    title = stringResource(R.string.express_empty_all_done_title),
                                                    subtitle = stringResource(R.string.express_empty_all_done_subtitle),
                                                    actionLabel = stringResource(R.string.express_action_sync_now),
                                                    onAction = requestSmsSyncOrPermission,
                                                )
                                            }

                                            uiState.hasSmsPermission -> {
                                                NexioEmptyStateCard(
                                                    title = stringResource(R.string.express_empty_sms_title),
                                                    subtitle = stringResource(
                                                        R.string.express_empty_sms_subtitle,
                                                        expressState.scanDays,
                                                    ),
                                                    actionLabel = stringResource(R.string.express_mode_paste_sms),
                                                    onAction = {
                                                        addSheetInitialMode = ExpressAddMode.PASTE_SMS
                                                        showAddSheet = true
                                                    },
                                                )
                                            }

                                            else -> {
                                                NexioEmptyStateCard(
                                                    title = stringResource(R.string.express_empty_no_perm_title),
                                                    subtitle = stringResource(R.string.express_empty_no_perm_subtitle),
                                                    actionLabel = stringResource(R.string.express_mode_manual),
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
                                                            onTogglePickedUp = { viewModel.togglePickedUp(it) },
                                                            onMarkAllPickedUp = { viewModel.markStationPickedUp(stationName) },
                                                            onOpenMap = { onNavigate(Destination.CampusMap(initialQuery = stationName)) },
                                                        )
                                                    } else {
                                                        val parcel = groupItems.first()
                                                        ExpressParcelCard(
                                                            parcel = parcel,
                                                            onClick = { detailParcel = parcel },
                                                            onCopyCode = { copyCode(parcel) },
                                                            onTogglePickedUp = {
                                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                                viewModel.togglePickedUp(parcel)
                                                            },
                                                        )
                                                    }
                                                }
                                            } else {
                                                visibleItems.forEach { parcel ->
                                                    ExpressParcelCard(
                                                        parcel = parcel,
                                                        onClick = { detailParcel = parcel },
                                                        onCopyCode = { copyCode(parcel) },
                                                        onTogglePickedUp = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                            viewModel.togglePickedUp(parcel)
                                                        },
                                                    )
                                                }
                                            }
                                            if (remainingCount > 0) {
                                                NexioTextButton(
                                                    text = stringResource(
                                                        R.string.express_action_show_more,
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
                viewModel.importFromSmsText(raw) { success ->
                    if (success) showAddSheet = false
                }
            },
            onAddManual = { code, station, carrier ->
                viewModel.addManualParcel(code, station, carrier) { success ->
                    if (success) showAddSheet = false
                }
            },
        )

        ExpressDetailDialog(
            parcel = detailParcel,
            onDismiss = { detailParcel = null },
            onCopyCode = copyCode,
            onOpenMap = { query ->
                onNavigate(Destination.CampusMap(initialQuery = query))
            },
            onEdit = { target -> editingParcel = target },
            onTogglePickedUp = { target ->
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                viewModel.togglePickedUp(target)
            },
            onDelete = { target -> viewModel.deleteParcel(target.id) },
        )

        ExpressEditDialog(
            parcel = editingParcel,
            onDismiss = { editingParcel = null },
            onSave = { id, code, station, carrier ->
                viewModel.updateParcel(id, code, station, carrier)
            },
        )

        NexioConfirmDialog(
            show = showClearConfirm,
            title = stringResource(R.string.express_clear_confirm_title),
            summary = stringResource(R.string.express_clear_confirm_summary, pickedUpParcels.size),
            confirmText = stringResource(R.string.express_action_clear_picked_up),
            onConfirm = viewModel::clearPickedUp,
            onDismiss = { showClearConfirm = false },
        )
    }
}

@Composable
private fun ExpressOemSmsBannerCard(
    hint: ExpressOemSmsHint,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
) {
    val accent = if (hint.isWarning) ExpressAmber else NexioTheme.colorScheme.primary
    val containerShape = remember { ContinuousRoundedRectangle(14.dp) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(containerShape)
                .background(accent.copy(alpha = if (hint.isWarning) 0.08f else 0.05f))
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NexioText(
                text = stringResource(hint.titleRes),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
            NexioText(
                text = stringResource(hint.bodyRes),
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
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .clickable(onClick = onPrimaryAction)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    NexioText(
                        text = stringResource(hint.actionLabelRes),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    NexioText(
                        text = stringResource(R.string.express_oem_action_dismiss),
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
                        imageVector = ImageVector.vectorResource(R.drawable.inventory_2_24px),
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
                        text = stringResource(R.string.express_permission_card_title),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NexioText(
                        text = stringResource(R.string.express_permission_card_subtitle),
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
                        stringResource(R.string.express_action_open_settings)
                    } else {
                        stringResource(R.string.express_action_grant_sms)
                    },
                    onClick = if (permissionRequestedOnce) onOpenSettings else onGrantPermission,
                    primary = true,
                    modifier = Modifier.weight(1f),
                )
                NexioTextButton(
                    text = stringResource(R.string.express_mode_paste_sms),
                    onClick = onOpenPaste,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ExpressOverviewCard(
    pendingCount: Int,
    stationCount: Int,
    lastSyncMillis: Long,
    scanDays: Int,
    isSyncing: Boolean,
    onSelectScanDays: (Int) -> Unit,
    onOpenPaste: () -> Unit,
) {
    val freshnessText = when {
        isSyncing -> stringResource(R.string.express_syncing)
        lastSyncMillis > 0L -> stringResource(
            R.string.express_last_sync_format,
            formatExpressShortTime(lastSyncMillis),
        )
        else -> stringResource(R.string.express_not_synced_yet)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        NexioText(
                            text = pendingCount.toString(),
                            style = TextStyle(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = if (pendingCount > 0) ExpressAmber else ExpressGreen,
                        )
                        NexioText(
                            text = stringResource(R.string.express_pending_unit),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    }
                    NexioText(
                        text = if (pendingCount > 0 && stationCount > 0) {
                            stringResource(R.string.express_station_count_summary, stationCount)
                        } else {
                            stringResource(R.string.express_no_pending_summary)
                        },
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }

                NexioFreshnessChip(
                    text = freshnessText,
                    isRefreshing = isSyncing,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SCAN_DAY_OPTIONS.forEach { days ->
                        val selected = days == scanDays
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (selected) {
                                        NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    } else {
                                        NexioTheme.colorScheme.secondaryContainer
                                    },
                                )
                                .clickable { onSelectScanDays(days) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            NexioText(
                                text = stringResource(R.string.express_scan_days_chip, days),
                                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) {
                                    NexioTheme.colorScheme.primary
                                } else {
                                    NexioTheme.colorScheme.onSurfaceVariantSummary
                                },
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(ExpressAmber.copy(alpha = 0.13f))
                        .clickable(onClick = onOpenPaste)
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    NexioText(
                        text = stringResource(R.string.express_action_paste_short),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ExpressAmber,
                    )
                }
            }
        }
    }
}

@Composable
private fun StationFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.primary
        } else {
            NexioTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = 180),
        label = "stationChipBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.onPrimary
        } else {
            NexioTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 180),
        label = "stationChipText",
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        NexioText(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExpressParcelCard(
    parcel: ExpressParcel,
    onClick: () -> Unit,
    onCopyCode: () -> Unit,
    onTogglePickedUp: () -> Unit,
) {
    val accent = remember(parcel.carrier) { carrierAccentColor(parcel.carrier) }
    val displayAccent = if (parcel.isPickedUp) {
        NexioTheme.colorScheme.onSurfaceVariantSummary
    } else {
        accent
    }
    val pillShape = remember { ContinuousRoundedRectangle(7.dp) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.985f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = if (parcel.isPickedUp) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (parcel.isPickedUp) 8.dp else 10.dp),
        ) {
            // 顶部标签行：快递公司 + 平台 + 尾号 + 时间
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (parcel.isPickedUp) {
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(ExpressGreen.copy(alpha = 0.13f))
                                .padding(horizontal = 6.dp, vertical = 2.5.dp),
                        ) {
                            NexioText(
                                text = stringResource(R.string.express_picked_up_badge),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ExpressGreen,
                                maxLines = 1,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(displayAccent.copy(alpha = if (parcel.isPickedUp) 0.11f else 0.14f))
                            .padding(horizontal = 7.dp, vertical = 2.5.dp),
                    ) {
                        NexioText(
                            text = parcel.carrier,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = displayAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (parcel.platform.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(NexioTheme.colorScheme.secondaryContainer)
                                .padding(horizontal = 6.dp, vertical = 2.5.dp),
                        ) {
                            NexioText(
                                text = parcel.platform,
                                fontSize = 11.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (parcel.trackingTail.isNotBlank()) {
                        NexioText(
                            text = stringResource(R.string.express_tracking_tail_format, parcel.trackingTail),
                            style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                            fontSize = 11.5.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                NexioText(
                    text = formatExpressShortTime(parcel.receivedAtMillis),
                    style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                    fontSize = 11.5.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }

            // 中部焦点行：取件码 + 复制 + 一键标记已取件/恢复待取
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(8.dp))
                        .clickable(onClick = onCopyCode)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NexioText(
                        text = parcel.pickupCode,
                        style = TextStyle(
                            fontSize = if (parcel.isPickedUp) 20.sp else 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = TabularNumberFontFeature,
                            textDecoration = if (parcel.isPickedUp) TextDecoration.LineThrough else TextDecoration.None,
                        ),
                        color = if (parcel.isPickedUp) {
                            NexioTheme.colorScheme.onSurfaceVariantSummary
                        } else {
                            NexioTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    NexioIcon(
                        imageVector = ImageVector.vectorResource(R.drawable.content_copy_24px),
                        contentDescription = stringResource(R.string.express_action_copy_code),
                        tint = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.7f),
                        modifier = Modifier.size(15.dp),
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (parcel.isPickedUp) {
                                NexioTheme.colorScheme.secondaryContainer
                            } else {
                                ExpressGreen.copy(alpha = 0.14f)
                            },
                        )
                        .clickable(onClick = onTogglePickedUp)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!parcel.isPickedUp) {
                        NexioIcon(
                            imageVector = NexioIcons.Ok,
                            contentDescription = null,
                            tint = ExpressGreen,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    NexioText(
                        text = if (parcel.isPickedUp) {
                            stringResource(R.string.express_action_restore_short)
                        } else {
                            stringResource(R.string.express_action_picked_up_short)
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (parcel.isPickedUp) {
                            NexioTheme.colorScheme.onSurfaceVariantSummary
                        } else {
                            ExpressGreen
                        },
                    )
                }
            }

            // 底部驿站/取件地点行
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                NexioIcon(
                    imageVector = ImageVector.vectorResource(R.drawable.location_on_24px),
                    contentDescription = null,
                    tint = displayAccent.copy(alpha = 0.8f),
                    modifier = Modifier.size(15.dp),
                )
                NexioText(
                    text = parcel.station,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (parcel.isPickedUp) FontWeight.Normal else FontWeight.Medium,
                    color = if (parcel.isPickedUp) {
                        NexioTheme.colorScheme.onSurfaceVariantSummary
                    } else {
                        NexioTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun carrierAccentColor(carrier: String): Color = when {
    carrier.contains("圆通") -> ExpressViolet
    carrier.contains("中通") -> ExpressBlue
    carrier.contains("韵达") -> ExpressAmber
    carrier.contains("申通") -> ExpressAmber
    carrier.contains("顺丰") -> ExpressRose
    carrier.contains("京东") -> ExpressRose
    carrier.contains("邮政") || carrier.contains("EMS") -> ExpressGreen
    carrier.contains("极兔") -> ExpressRose
    carrier.contains("妈妈") -> ExpressTeal
    carrier.contains("驿小哥") -> ExpressBlue
    carrier.contains("菜鸟") -> ExpressBlue
    carrier.contains("丰巢") -> ExpressAmber
    else -> ExpressAmber
}

internal fun formatExpressShortTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    val nowCal = Calendar.getInstance()
    val targetCal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val sameYear = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)
    val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - targetCal.get(Calendar.DAY_OF_YEAR)
    val hm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochMillis))
    return when {
        sameYear && dayDiff == 0 -> hm
        sameYear && dayDiff == 1 -> AppStrings.get(R.string.express_yesterday_format, hm).ifBlank { "昨天 $hm" }
        sameYear -> SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(epochMillis))
        else -> SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(epochMillis))
    }
}

internal fun formatExpressFullTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(epochMillis))
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun openAppPermissionSettings(context: Context) {
    OemSettingsNavigator.openOemAppPermissionSettings(context)
}
