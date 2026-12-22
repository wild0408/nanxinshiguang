package com.wild0408.nanxinshiguang.feature.sevenma.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCaptchaChallenge
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCaptchaPoint
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCarDetail
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCyclingOrder
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar

const val NUIST_CENTER_GCJ_LNG = 118.713566
const val NUIST_CENTER_GCJ_LAT = 32.204628

@Immutable
data class SevenMaUiState(
    val phoneInput: String = "",
    val smsCodeInput: String = "",
    val captchaChallenge: SevenMaCaptchaChallenge? = null,
    val smsCaptchaKey: String = "",
    val smsCountdownSec: Int = 0,
    val isSendingSms: Boolean = false,
    val isLoggingIn: Boolean = false,
    val loginError: String? = null,
    val lookedUpCar: SevenMaCarDetail? = null,
    val lookedUpCarIsScan: Boolean = true,
    val isLookingUpCar: Boolean = false,
    val isActionLoading: Boolean = false,
    val actionFeedbackMessage: String? = null,
    val surroundingCars: List<SevenMaSurroundingCar> = emptyList(),
    val surroundingOriginLng: Double = NUIST_CENTER_GCJ_LNG,
    val surroundingOriginLat: Double = NUIST_CENTER_GCJ_LAT,
    val userLocationLng: Double = NUIST_CENTER_GCJ_LNG,
    val userLocationLat: Double = NUIST_CENTER_GCJ_LAT,
    val showSurroundingSheet: Boolean = false,
    val isLoadingSurrounding: Boolean = false,
    val isPaying: Boolean = false,
    val pendingAlipayOrderInfo: String? = null,
)

@Immutable
data class SevenMaActions(
    val onBack: () -> Unit,
    val onRefreshOverview: () -> Unit = {},
    val onVerify: () -> Unit = {},
    val onVerificationRefresh: () -> Unit = {},
    val onScanQr: () -> Unit = {},
    val onOpenNearby: () -> Unit = {},
    val onLookupCar: (carNumber: String, isScan: Boolean) -> Unit = { _, _ -> },
    val onDismissCarDetail: () -> Unit = {},
    val onConfirmUnlock: (SevenMaCarDetail) -> Unit = {},
    val onDismissSurroundingCars: () -> Unit = {},
    val onRefreshSurroundingCars: () -> Unit = {},
    val onSearchSurroundingArea: (lng: Double, lat: Double) -> Unit = { _, _ -> },
    val onRequestMapTiles: (List<TileCoord>) -> Unit = {},
    val onPayBalance: (SevenMaCyclingOrder) -> Unit = {},
    val onPayAlipay: (SevenMaCyclingOrder, Int) -> Unit = { _, _ -> },
    val onTempLock: () -> Unit = {},
    val onUnlockCar: () -> Unit = {},
    val onToggleHelmet: (String, Boolean) -> Unit = { _, _ -> },
    val onRingCar: (String) -> Unit = {},
    val onReturnEbike: (SevenMaCyclingOrder) -> Unit = {},
    val onFinishRideOrder: (SevenMaCyclingOrder) -> Unit = {},
    val onRefreshRideStatus: () -> Unit = {},
    val onSelectOrderType: (Int) -> Unit = {},
    val onLoadMoreOrders: () -> Unit = {},
    val onUpdatePhoneInput: (String) -> Unit = {},
    val onUpdateSmsCodeInput: (String) -> Unit = {},
    val onRequestCaptchaAndSendSms: (String) -> Unit = {},
    val onSubmitCaptchaPoints: (
        phone: String,
        points: List<SevenMaCaptchaPoint>,
        durationMs: Long,
    ) -> Unit = { _, _, _ -> },
    val onLoginWithSms: (phone: String, code: String, onSuccess: () -> Unit) -> Unit =
        { _, _, _ -> },
    val onLogout: () -> Unit = {},
)
