package com.wild0408.nanxinshiguang.feature.sevenma.ui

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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioInputDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCyclingOrder
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOrderRecord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.person_24px
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_confirm_return
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_finish_order
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_logout
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_query
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_refresh
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_action_refresh_status
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_finish_confirm_summary
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_finish_confirm_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_input_car_placeholder
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_input_car_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_logout_a11y
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_logout_confirm_summary
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_logout_confirm_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_return_confirm_summary
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_return_confirm_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_return_manual_lock_hint
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_verification_open
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_verification_refresh
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_verification_required
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

@Composable
fun SevenMaContent(
    authState: SevenMaAuthState,
    overviewState: SevenMaOverviewState,
    uiState: SevenMaUiState,
    mapTileRevision: Int,
    peekTileImage: (TileCoord) -> ImageBitmap?,
    actions: SevenMaActions,
) {
    val haptic = LocalHapticFeedback.current
    val isLoggedIn = authState is SevenMaAuthState.LoggedIn

    var showLoginSheet by remember { mutableStateOf(false) }
    var showCarInputDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var returnConfirmOrder by remember { mutableStateOf<SevenMaCyclingOrder?>(null) }
    var finishConfirmOrder by remember { mutableStateOf<SevenMaCyclingOrder?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        DocumentPageScaffold(
            title = stringResource(Res.string.sevenma_title),
            onBack = actions.onBack,
            endAction = if (isLoggedIn) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                actions.onRefreshOverview()
                            },
                            backdrop = backdrop,
                            icon = NexioIcons.Refresh,
                            contentDescription = stringResource(Res.string.sevenma_action_refresh),
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                        IconButton(
                            onClick = { showLogoutDialog = true },
                            backdrop = backdrop,
                            icon = vectorResource(Res.drawable.person_24px),
                            contentDescription = stringResource(Res.string.sevenma_logout_a11y),
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    }
                }
            } else {
                null
            },
        ) { paddingValues, scrollBehavior, _ ->
            when (authState) {
                SevenMaAuthState.LoggedOut,
                is SevenMaAuthState.SessionKicked,
                -> {
                    SevenMaLoggedOutContent(
                        kickedMessage = (authState as? SevenMaAuthState.SessionKicked)?.message,
                        paddingValues = paddingValues,
                        scrollBehavior = scrollBehavior,
                        onOpenLogin = { showLoginSheet = true },
                    )
                }

                is SevenMaAuthState.LoggedIn -> {
                    SevenMaDashboardContent(
                        auth = authState,
                        overviewState = overviewState,
                        uiState = uiState,
                        paddingValues = paddingValues,
                        scrollBehavior = scrollBehavior,
                        onRefresh = actions.onRefreshOverview,
                        onVerify = actions.onVerify,
                        onVerificationRefresh = actions.onVerificationRefresh,
                        onScanQr = actions.onScanQr,
                        onOpenCarInput = { showCarInputDialog = true },
                        onOpenNearby = actions.onOpenNearby,
                        onPayBalance = actions.onPayBalance,
                        onPayAlipay = actions.onPayAlipay,
                        onTempLock = actions.onTempLock,
                        onUnlockCar = actions.onUnlockCar,
                        onToggleHelmet = actions.onToggleHelmet,
                        onRingCar = actions.onRingCar,
                        onRequestReturn = { order -> returnConfirmOrder = order },
                        onRequestFinish = { order -> finishConfirmOrder = order },
                        onRefreshRideStatus = actions.onRefreshRideStatus,
                        onSelectOrderType = actions.onSelectOrderType,
                        onLoadMoreOrders = actions.onLoadMoreOrders,
                    )
                }
            }
        }

        SevenMaLoginSheet(
            show = showLoginSheet,
            uiState = uiState,
            onDismiss = { showLoginSheet = false },
            onUpdatePhoneInput = actions.onUpdatePhoneInput,
            onUpdateSmsCodeInput = actions.onUpdateSmsCodeInput,
            onRequestCaptchaAndSendSms = actions.onRequestCaptchaAndSendSms,
            onSubmitCaptchaPoints = actions.onSubmitCaptchaPoints,
            onLoginWithSms = actions.onLoginWithSms,
        )

        SevenMaCarDetailSheet(
            car = uiState.lookedUpCar,
            isActionLoading = uiState.isActionLoading,
            onDismiss = actions.onDismissCarDetail,
            onConfirmUnlock = actions.onConfirmUnlock,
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
            peekTileImage = peekTileImage,
            onRequestTiles = actions.onRequestMapTiles,
            onDismiss = actions.onDismissSurroundingCars,
            onRefresh = actions.onRefreshSurroundingCars,
            onSearchArea = actions.onSearchSurroundingArea,
            onSelectCar = { carNumber -> actions.onLookupCar(carNumber, false) },
        )

        NexioInputDialog(
            show = showCarInputDialog,
            title = stringResource(Res.string.sevenma_input_car_title),
            label = stringResource(Res.string.sevenma_input_car_placeholder),
            confirmText = stringResource(Res.string.sevenma_action_query),
            onConfirm = { input ->
                if (input.isNotBlank()) {
                    actions.onLookupCar(input, false)
                }
            },
            onDismiss = { showCarInputDialog = false },
        )

        NexioConfirmDialog(
            show = showLogoutDialog,
            title = stringResource(Res.string.sevenma_logout_confirm_title),
            summary = stringResource(Res.string.sevenma_logout_confirm_summary),
            confirmText = stringResource(Res.string.sevenma_action_logout),
            onConfirm = actions.onLogout,
            onDismiss = { showLogoutDialog = false },
        )

        val pendingReturn = returnConfirmOrder
        if (pendingReturn != null) {
            val summary = if (pendingReturn.backCarMode == 2) {
                stringResource(Res.string.sevenma_return_manual_lock_hint, pendingReturn.carNumber)
            } else {
                stringResource(Res.string.sevenma_return_confirm_summary, pendingReturn.carNumber)
            }
            NexioConfirmDialog(
                show = true,
                title = stringResource(Res.string.sevenma_return_confirm_title),
                summary = summary,
                confirmText = if (pendingReturn.backCarMode == 2) {
                    stringResource(Res.string.sevenma_action_refresh_status)
                } else {
                    stringResource(Res.string.sevenma_action_confirm_return)
                },
                onConfirm = {
                    if (pendingReturn.backCarMode == 2) {
                        actions.onRefreshRideStatus()
                    } else {
                        actions.onReturnEbike(pendingReturn)
                    }
                },
                onDismiss = { returnConfirmOrder = null },
            )
        }

        val pendingFinish = finishConfirmOrder
        if (pendingFinish != null) {
            NexioConfirmDialog(
                show = true,
                title = stringResource(Res.string.sevenma_finish_confirm_title),
                summary = stringResource(Res.string.sevenma_finish_confirm_summary, pendingFinish.carNumber),
                confirmText = stringResource(Res.string.sevenma_action_finish_order),
                onConfirm = { actions.onFinishRideOrder(pendingFinish) },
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
                                text = stringResource(Res.string.sevenma_verification_required),
                                style = NexioTheme.textStyles.body2,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioTextButton(
                                    text = stringResource(Res.string.sevenma_verification_open),
                                    onClick = onVerify,
                                    primary = true,
                                    modifier = Modifier.weight(1f),
                                )
                                NexioTextButton(
                                    text = stringResource(Res.string.sevenma_verification_refresh),
                                    onClick = onVerificationRefresh,
                                    primary = false,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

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

            item(key = "sevenma_idle_hero") {
                SevenMaIdleMobilityHeroCard(
                    auth = auth,
                    overviewState = overviewState,
                    onScanQr = onScanQr,
                    onOpenCarInput = onOpenCarInput,
                    onOpenNearby = onOpenNearby,
                )
            }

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
