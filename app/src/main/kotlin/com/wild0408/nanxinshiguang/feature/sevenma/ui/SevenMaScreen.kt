package com.wild0408.nanxinshiguang.feature.sevenma.ui

import android.content.Intent
import android.net.Uri
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCyclingOrder
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOrderRecord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SevenMaScreen(
    onBack: () -> Unit,
    autoOpenScan: Boolean = false,
    viewModel: SevenMaViewModel = koinViewModel(),
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val overviewState by viewModel.overviewState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mapTileRevision by viewModel.mapTileRevision.collectAsStateWithLifecycle()
    val verificationOpenFailed = stringResource(R.string.sevenma_verification_open_failed)
    val verificationMissingKey = stringResource(R.string.sevenma_verification_missing_key)
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var screenResumed by remember { mutableStateOf(false) }
    var verificationOpened by remember { mutableStateOf(false) }
    var showLoginSheet by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var showCarInputDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var returnConfirmOrder by remember { mutableStateOf<SevenMaCyclingOrder?>(null) }
    var finishConfirmOrder by remember { mutableStateOf<SevenMaCyclingOrder?>(null) }
    var hasPromptedLocationPermission by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        scope.launch {
            val (lng, lat) = resolveFreshGcj02Location(context)
            viewModel.loadSurroundingCars(lng, lat)
        }
    }

    val isLoggedIn = authState is SevenMaAuthState.LoggedIn
    var autoScanConsumed by remember(autoOpenScan) { mutableStateOf(false) }

    LaunchedEffect(autoOpenScan, isLoggedIn) {
        if (autoOpenScan && isLoggedIn && !autoScanConsumed) {
            autoScanConsumed = true
            showQrScanner = true
        }
    }

    // 从支付宝或后台返回时自动刷新 7MA 订单与账户状态
    LifecycleResumeEffect(isLoggedIn) {
        screenResumed = true
        viewModel.startRealtime()
        if (isLoggedIn) {
            if (verificationOpened) {
                verificationOpened = false
                viewModel.refreshAfterVerification()
            } else {
                viewModel.refreshOverview(force = true)
            }
        }
        onPauseOrDispose { screenResumed = false; viewModel.stopRealtime() }
    }

    LaunchedEffect(uiState.pendingAlipayOrderInfo) {
        val orderInfo = uiState.pendingAlipayOrderInfo ?: return@LaunchedEffect
        viewModel.consumeAlipayOrderInfo()
        val outcome = launchAlipayOrder(context, orderInfo)
        if (outcome.shouldRefreshOverview) {
            viewModel.refreshOverview(force = true)
        }
    }

    LaunchedEffect(uiState.actionFeedbackMessage) {
        val message = uiState.actionFeedbackMessage ?: return@LaunchedEffect
        viewModel.consumeActionFeedback()
        ToastManager.show(message)
    }

    // 骑行进行中时定时轮询实时状态（每 30 秒）
    val isRiding = overviewState.authority?.isRiding == true
    LaunchedEffect(isLoggedIn, isRiding, overviewState.verificationRequired, screenResumed) {
        if (isLoggedIn && isRiding && !overviewState.verificationRequired && screenResumed) {
            while (true) {
                delay(30_000L)
                viewModel.refreshCyclingOrder()
            }
        }
    }

    // 状态需要同步时在后台静默刷新，加入短防抖避免与恢复页的 refreshOverview 并发重复触发
    LaunchedEffect(isLoggedIn, overviewState.authorityStale, overviewState.verificationRequired, overviewState.isLoading, screenResumed) {
        if (
            isLoggedIn &&
            overviewState.authorityStale &&
            !overviewState.verificationRequired &&
            !overviewState.isLoading &&
            !uiState.isActionLoading &&
            screenResumed
        ) {
            delay(350L)
            if (
                overviewState.authorityStale &&
                !overviewState.verificationRequired &&
                !overviewState.isLoading &&
                !uiState.isActionLoading
            ) {
                viewModel.refreshCyclingOrder()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        DocumentPageScaffold(
            title = stringResource(R.string.sevenma_title),
            onBack = onBack,
            endAction = if (isLoggedIn) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                viewModel.refreshOverview(force = true)
                            },
                            backdrop = backdrop,
                            icon = NexioIcons.Refresh,
                            contentDescription = stringResource(R.string.sevenma_action_refresh),
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                        IconButton(
                            onClick = { showLogoutDialog = true },
                            backdrop = backdrop,
                            icon = ImageVector.vectorResource(R.drawable.person_24px),
                            contentDescription = stringResource(R.string.sevenma_logout_a11y),
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    }
                }
            } else {
                null
            },
        ) { paddingValues, scrollBehavior, _ ->
            when (val auth = authState) {
                SevenMaAuthState.LoggedOut,
                is SevenMaAuthState.SessionKicked,
                -> {
                    SevenMaLoggedOutContent(
                        kickedMessage = (auth as? SevenMaAuthState.SessionKicked)?.message,
                        paddingValues = paddingValues,
                        scrollBehavior = scrollBehavior,
                        onOpenLogin = { showLoginSheet = true },
                    )
                }

                is SevenMaAuthState.LoggedIn -> {
                    SevenMaDashboardContent(
                        auth = auth,
                        overviewState = overviewState,
                        uiState = uiState,
                        paddingValues = paddingValues,
                        scrollBehavior = scrollBehavior,
                        onRefresh = { viewModel.refreshOverview(force = true) },
                        onVerify = {
                            val key = overviewState.verificationLoginKey
                            if (!key.isNullOrBlank()) {
                                val url = Uri.parse("https://h5.7mate.cn/40301/40301.html")
                                    .buildUpon().appendQueryParameter("loginKey", key).build()
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url)) }
                                    .onSuccess { verificationOpened = true }
                                    .onFailure { ToastManager.show(verificationOpenFailed) }
                            } else {
                                ToastManager.show(verificationMissingKey)
                            }
                        },
                        onVerificationRefresh = viewModel::refreshAfterVerification,
                        onScanQr = { showQrScanner = true },
                        onOpenCarInput = { showCarInputDialog = true },
                        onOpenNearby = {
                            if (!hasLocationPermission(context) && !hasPromptedLocationPermission) {
                                hasPromptedLocationPermission = true
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            } else {
                                scope.launch {
                                    val (lng, lat) = resolveFreshGcj02Location(context)
                                    viewModel.loadSurroundingCars(lng, lat)
                                }
                            }
                        },
                        onPayBalance = viewModel::payWithBalance,
                        onPayAlipay = { order, orderType -> viewModel.payWithAlipay(order, orderType) },
                        onTempLock = {
                            scope.launch {
                                val (lng, lat) = resolveFreshGcj02Location(context)
                                viewModel.tempLockRide(lng, lat)
                            }
                        },
                        onUnlockCar = {
                            scope.launch {
                                val (lng, lat) = resolveFreshGcj02Location(context)
                                viewModel.unlockRide(lng, lat)
                            }
                        },
                        onToggleHelmet = viewModel::toggleHelmet,
                        onRingCar = viewModel::ringCar,
                        onRequestReturn = { order -> returnConfirmOrder = order },
                        onRequestFinish = { order -> finishConfirmOrder = order },
                        onRefreshRideStatus = viewModel::refreshCyclingOrder,
                        onSelectOrderType = viewModel::selectOrderType,
                        onLoadMoreOrders = viewModel::loadMoreOrders,
                    )
                }
            }
        }

        SevenMaLoginSheet(
            show = showLoginSheet,
            uiState = uiState,
            onDismiss = { showLoginSheet = false },
            viewModel = viewModel,
        )

        SevenMaQrScanOverlay(
            show = showQrScanner,
            onDismiss = { showQrScanner = false },
            onCarNumberScanned = { carNumber ->
                showQrScanner = false
                viewModel.lookupCar(carNumber, isScan = true)
            },
        )

        SevenMaCarDetailSheet(
            car = uiState.lookedUpCar,
            isActionLoading = uiState.isActionLoading,
            onDismiss = viewModel::dismissCarDetail,
            onConfirmUnlock = { car ->
                scope.launch {
                    val (lng, lat) = resolveFreshGcj02Location(context)
                    viewModel.startRide(car, lng, lat, isScan = uiState.lookedUpCarIsScan)
                }
            },
        )

        SevenMaSurroundingCarsSheet(
            show = uiState.showSurroundingSheet,
            cars = uiState.surroundingCars,
            isLoading = uiState.isLoadingSurrounding,
            originLng = uiState.surroundingOriginLng,
            originLat = uiState.surroundingOriginLat,
            userLng = uiState.userLocationLng,
            userLat = uiState.userLocationLat,
            tileRevision = mapTileRevision,
            peekTileBitmap = viewModel::peekMapTile,
            onRequestTiles = viewModel::requestMapTiles,
            onDismiss = viewModel::dismissSurroundingCars,
            onRefresh = {
                scope.launch {
                    val (lng, lat) = resolveFreshGcj02Location(context)
                    viewModel.loadSurroundingCars(lng, lat, updateUserLocation = true)
                }
            },
            onSearchArea = { lng, lat ->
                viewModel.loadSurroundingCars(lng, lat, updateUserLocation = false)
            },
            onSelectCar = { carNumber ->
                viewModel.lookupCar(carNumber, isScan = false)
            },
        )

        NexioInputDialog(
            show = showCarInputDialog,
            title = stringResource(R.string.sevenma_input_car_title),
            label = stringResource(R.string.sevenma_input_car_placeholder),
            confirmText = stringResource(R.string.sevenma_action_query),
            onConfirm = { input ->
                if (input.isNotBlank()) {
                    viewModel.lookupCar(input, isScan = false)
                }
            },
            onDismiss = { showCarInputDialog = false },
        )

        NexioConfirmDialog(
            show = showLogoutDialog,
            title = stringResource(R.string.sevenma_logout_confirm_title),
            summary = stringResource(R.string.sevenma_logout_confirm_summary),
            confirmText = stringResource(R.string.sevenma_action_logout),
            onConfirm = viewModel::logout,
            onDismiss = { showLogoutDialog = false },
        )

        val pendingReturn = returnConfirmOrder
        if (pendingReturn != null) {
            val summary = if (pendingReturn.backCarMode == 2) {
                stringResource(R.string.sevenma_return_manual_lock_hint, pendingReturn.carNumber)
            } else {
                stringResource(R.string.sevenma_return_confirm_summary, pendingReturn.carNumber)
            }
            NexioConfirmDialog(
                show = true,
                title = stringResource(R.string.sevenma_return_confirm_title),
                summary = summary,
                confirmText = if (pendingReturn.backCarMode == 2) {
                    stringResource(R.string.sevenma_action_refresh_status)
                } else {
                    stringResource(R.string.sevenma_action_confirm_return)
                },
                onConfirm = {
                    if (pendingReturn.backCarMode == 2) {
                        viewModel.refreshCyclingOrder()
                    } else {
                        scope.launch {
                            val (lng, lat) = resolveFreshGcj02Location(context)
                            viewModel.returnEbike(pendingReturn, lng, lat)
                        }
                    }
                },
                onDismiss = { returnConfirmOrder = null },
            )
        }

        val pendingFinish = finishConfirmOrder
        if (pendingFinish != null) {
            NexioConfirmDialog(
                show = true,
                title = stringResource(R.string.sevenma_finish_confirm_title),
                summary = stringResource(R.string.sevenma_finish_confirm_summary, pendingFinish.carNumber),
                confirmText = stringResource(R.string.sevenma_action_finish_order),
                onConfirm = { viewModel.finishRideOrder(pendingFinish) },
                onDismiss = { finishConfirmOrder = null },
            )
        }
    }
}

@Composable
private fun SevenMaLoggedOutContent(
    kickedMessage: String?,
    paddingValues: PaddingValues,
    scrollBehavior: SharedScrollBehavior,
    onOpenLogin: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = paddingValues.calculateTopPadding() + 12.dp,
            bottom = paddingValues.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "sevenma_hero_login") {
            SevenMaLoggedOutHeroStage(
                kickedMessage = kickedMessage,
                onOpenLogin = onOpenLogin,
            )
        }
    }
}

@Composable
private fun SevenMaDashboardContent(
    auth: SevenMaAuthState.LoggedIn,
    onVerify: () -> Unit,
    onVerificationRefresh: () -> Unit,
    overviewState: SevenMaOverviewState,
    uiState: SevenMaUiState,
    paddingValues: PaddingValues,
    scrollBehavior: SharedScrollBehavior,
    onRefresh: () -> Unit,
    onScanQr: () -> Unit,
    onOpenCarInput: () -> Unit,
    onOpenNearby: () -> Unit,
    onPayBalance: (SevenMaCyclingOrder) -> Unit,
    onPayAlipay: (SevenMaCyclingOrder, Int) -> Unit,
    onTempLock: () -> Unit,
    onUnlockCar: () -> Unit,
    onToggleHelmet: (String, Boolean) -> Unit,
    onRingCar: (String) -> Unit,
    onRequestReturn: (SevenMaCyclingOrder) -> Unit,
    onRequestFinish: (SevenMaCyclingOrder) -> Unit,
    onRefreshRideStatus: () -> Unit,
    onSelectOrderType: (Int) -> Unit,
    onLoadMoreOrders: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val heroAuthority = overviewState.authority
    val heroKey = heroAuthority?.order?.let { order ->
        when {
            heroAuthority.hasUnpaidOrder -> order.orderId to "unpaid"
            heroAuthority.isRiding -> order.orderId to "riding"
            else -> null
        }
    }
    LaunchedEffect(heroKey) {
        if (heroKey != null) {
            withFrameNanos { }
            listState.scrollToItem(0)
            scrollBehavior.state.heightOffset = 0f
            scrollBehavior.state.contentOffset = 0f
        }
    }

    var prevOrderTabKey by remember {
        mutableStateOf(overviewState.selectedOrderType to overviewState.orders.size)
    }
    LaunchedEffect(overviewState.selectedOrderType, overviewState.orders.size) {
        val currentKey = overviewState.selectedOrderType to overviewState.orders.size
        if (currentKey != prevOrderTabKey) {
            prevOrderTabKey = currentKey
            if (!listState.canScrollBackward) {
                scrollBehavior.state.heightOffset = 0f
                scrollBehavior.state.contentOffset = 0f
            }
        }
    }

    NexioPullRefreshBox(
        isRefreshing = overviewState.isLoading,
        onRefresh = onRefresh,
        indicatorTopPadding = paddingValues.calculateTopPadding(),
    ) {
        LazyColumn(
            state = listState,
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
            val authority = overviewState.authority
            val activeOrder = authority?.order
            if (overviewState.verificationRequired) {
                item(key = "sevenma_state_guard") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NexioText(
                                text = stringResource(R.string.sevenma_verification_required),
                                style = NexioTheme.textStyles.body2,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioTextButton(
                                    text = stringResource(R.string.sevenma_verification_open),
                                    onClick = onVerify,
                                    primary = true,
                                    modifier = Modifier.weight(1f),
                                )
                                NexioTextButton(
                                    text = stringResource(R.string.sevenma_verification_refresh),
                                    onClick = onVerificationRefresh,
                                    primary = false,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            // 1. 待支付行程警告卡（最高优先级）
            if (authority?.hasUnpaidOrder == true && activeOrder != null) {
                item(key = "sevenma_unpaid_card") {
                    SevenMaUnpaidOrderHeroCard(
                        order = activeOrder,
                        isPaying = uiState.isPaying,
                        onPayBalance = { onPayBalance(activeOrder) },
                        onPayAlipay = { onPayAlipay(activeOrder, 1) },
                    )
                }
            }

            // 2. 骑行中实时控车驾驶舱
            if (authority?.isRiding == true && activeOrder != null) {
                item(key = "sevenma_riding_card") {
                    SevenMaActiveRidingHeroCard(
                        order = activeOrder,
                        isActionLoading = uiState.isActionLoading,
                        onTempLock = onTempLock,
                        onUnlockCar = onUnlockCar,
                        onToggleHelmet = { onToggleHelmet(activeOrder.carNumber, activeOrder.helmetStatus != 1) },
                        onRingCar = { onRingCar(activeOrder.carNumber) },
                        onRequestReturn = { onRequestReturn(activeOrder) },
                        onRequestFinish = { onRequestFinish(activeOrder) },
                        onRefreshStatus = onRefreshRideStatus,
                    )
                }
            }

            // 3. 账户资产与旗舰用车入口
            item(key = "sevenma_idle_hero") {
                SevenMaIdleMobilityHeroCard(
                    auth = auth,
                    overviewState = overviewState,
                    onScanQr = onScanQr,
                    onOpenCarInput = onOpenCarInput,
                    onOpenNearby = onOpenNearby,
                )
            }

            // 4. 我的骑行次卡（含可折叠历史过期卡）
            if (overviewState.cards.isNotEmpty()) {
                item(key = "sevenma_riding_passes") {
                    SevenMaRidingPassesSection(cards = overviewState.cards)
                }
            }

            sevenMaOrderHistorySection(
                overviewState = overviewState,
                onSelectOrderType = onSelectOrderType,
                onLoadMoreOrders = onLoadMoreOrders,
                onUnpaidOrderClick = { record: SevenMaOrderRecord ->
                    if (authority?.hasUnpaidOrder == true && activeOrder != null) {
                        scope.launch { listState.animateScrollToItem(0) }
                    } else {
                        val targetOrderType = record.orderType.takeIf { it in 1..3 }
                            ?: overviewState.selectedOrderType
                        onPayAlipay(
                            SevenMaCyclingOrder(
                                orderId = record.orderId,
                                orderSn = record.orderSn,
                                carNumber = record.carNumber,
                                orderAmount = record.orderAmount,
                                orderState = record.orderState,
                                createdAt = record.createdAt,
                                carStartTime = record.carStartTime,
                            ),
                            targetOrderType,
                        )
                    }
                },
            )
        }
    }
}
