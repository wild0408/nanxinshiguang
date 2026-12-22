package com.wild0408.nanxinshiguang.feature.sevenma.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import java.util.concurrent.ConcurrentHashMap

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
    val scope = rememberCoroutineScope()

    var screenResumed by remember { mutableStateOf(false) }
    var verificationOpened by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var hasPromptedLocationPermission by remember { mutableStateOf(false) }

    val overviewImageCache = remember { ConcurrentHashMap<String, ImageBitmap>() }
    val detailImageCache = remember { object : LruCache<String, ImageBitmap>(160) {} }
    val peekTileImage: (TileCoord) -> ImageBitmap? = remember(viewModel) {
        { coord ->
            val key = coord.cacheKey
            val cached = if (coord.z == CampusMapProjection.MIN_ZOOM) {
                overviewImageCache[key]
            } else {
                detailImageCache.get(key)
            }
            cached ?: viewModel.peekMapTile(coord)?.asImageBitmap()?.also { img ->
                if (coord.z == CampusMapProjection.MIN_ZOOM) {
                    overviewImageCache[key] = img
                } else {
                    detailImageCache.put(key, img)
                }
            }
        }
    }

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
        onPauseOrDispose {
            screenResumed = false
            viewModel.stopRealtime()
        }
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

    val isRiding = overviewState.authority?.isRiding == true
    LaunchedEffect(isLoggedIn, isRiding, overviewState.verificationRequired, screenResumed) {
        if (isLoggedIn && isRiding && !overviewState.verificationRequired && screenResumed) {
            while (true) {
                delay(30_000L)
                viewModel.refreshCyclingOrder()
            }
        }
    }

    LaunchedEffect(
        isLoggedIn,
        overviewState.authorityStale,
        overviewState.verificationRequired,
        overviewState.isLoading,
        screenResumed,
    ) {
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

    val actions = remember(
        viewModel,
        onBack,
        context,
        scope,
        overviewState.verificationLoginKey,
        uiState.lookedUpCarIsScan,
        verificationOpenFailed,
        verificationMissingKey,
    ) {
        SevenMaActions(
            onBack = onBack,
            onRefreshOverview = { viewModel.refreshOverview(force = true) },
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
            onLookupCar = viewModel::lookupCar,
            onDismissCarDetail = viewModel::dismissCarDetail,
            onConfirmUnlock = { car ->
                scope.launch {
                    val (lng, lat) = resolveFreshGcj02Location(context)
                    viewModel.startRide(car, lng, lat, isScan = uiState.lookedUpCarIsScan)
                }
            },
            onDismissSurroundingCars = viewModel::dismissSurroundingCars,
            onRefreshSurroundingCars = {
                scope.launch {
                    val (lng, lat) = resolveFreshGcj02Location(context)
                    viewModel.loadSurroundingCars(lng, lat, updateUserLocation = true)
                }
            },
            onSearchSurroundingArea = { lng, lat ->
                viewModel.loadSurroundingCars(lng, lat, updateUserLocation = false)
            },
            onRequestMapTiles = viewModel::requestMapTiles,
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
            onReturnEbike = { order ->
                scope.launch {
                    val (lng, lat) = resolveFreshGcj02Location(context)
                    viewModel.returnEbike(order, lng, lat)
                }
            },
            onFinishRideOrder = viewModel::finishRideOrder,
            onRefreshRideStatus = viewModel::refreshCyclingOrder,
            onSelectOrderType = viewModel::selectOrderType,
            onLoadMoreOrders = viewModel::loadMoreOrders,
            onUpdatePhoneInput = viewModel::updatePhoneInput,
            onUpdateSmsCodeInput = viewModel::updateSmsCodeInput,
            onRequestCaptchaAndSendSms = viewModel::requestCaptchaAndSendSms,
            onSubmitCaptchaPoints = viewModel::submitCaptchaPoints,
            onLoginWithSms = viewModel::loginWithSms,
            onLogout = viewModel::logout,
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SevenMaContent(
            authState = authState,
            overviewState = overviewState,
            uiState = uiState,
            mapTileRevision = mapTileRevision,
            peekTileImage = peekTileImage,
            actions = actions,
        )

        SevenMaQrScanOverlay(
            show = showQrScanner,
            onDismiss = { showQrScanner = false },
            onCarNumberScanned = { carNumber ->
                showQrScanner = false
                viewModel.lookupCar(carNumber, isScan = true)
            },
        )
    }
}
