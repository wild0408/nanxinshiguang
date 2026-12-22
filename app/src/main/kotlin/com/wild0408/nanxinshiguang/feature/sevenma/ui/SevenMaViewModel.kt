package com.wild0408.nanxinshiguang.feature.sevenma.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapRepository
import com.wild0408.nanxinshiguang.feature.campusmap.data.TileCoord
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaAuthState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCaptchaChallenge
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCaptchaPoint
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCarDetail
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCyclingOrder
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaOverviewState
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaRepository
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaResult
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSigner
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSurroundingCar
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import java.util.concurrent.atomic.AtomicInteger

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

@KoinViewModel
class SevenMaViewModel(
    private val repository: SevenMaRepository,
    private val campusMapRepository: CampusMapRepository,
) : ViewModel() {

    val authState: StateFlow<SevenMaAuthState> = repository.authState
    val overviewState: StateFlow<SevenMaOverviewState> = repository.overviewState

    private val _uiState = MutableStateFlow(SevenMaUiState())
    val uiState: StateFlow<SevenMaUiState> = _uiState.asStateFlow()

    private val tileRevisionCounter = AtomicInteger(0)
    private val _mapTileRevision = MutableStateFlow(0)
    val mapTileRevision: StateFlow<Int> = _mapTileRevision.asStateFlow()

    private var smsTimerJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureLoaded()
        }
    }

    // ───────────────────────────── Login & Captcha ─────────────────────────────

    fun updatePhoneInput(value: String) {
        val filtered = value.filter { it.isDigit() }.take(11)
        _uiState.update { it.copy(phoneInput = filtered, loginError = null) }
    }

    fun updateSmsCodeInput(value: String) {
        val filtered = value.filter { it.isDigit() }.take(8)
        _uiState.update { it.copy(smsCodeInput = filtered, loginError = null) }
    }

    fun dismissCaptcha() {
        _uiState.update { it.copy(captchaChallenge = null) }
    }

    fun requestCaptchaAndSendSms(phone: String = _uiState.value.phoneInput) {
        val trimmed = phone.trim()
        if (trimmed.length != 11 || !trimmed.startsWith("1")) {
            _uiState.update { it.copy(loginError = "请输入 11 位中国大陆手机号") }
            return
        }
        val state = _uiState.value
        if (state.isSendingSms || state.smsCountdownSec > 0) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSendingSms = true, loginError = null) }
            when (val res = repository.generateCaptcha()) {
                is SevenMaResult.Success -> {
                    val challenge = res.data
                    if (challenge.skipCaptcha) {
                        _uiState.update { it.copy(captchaChallenge = null) }
                        sendSmsInternal(trimmed, "")
                    } else {
                        _uiState.update {
                            it.copy(
                                isSendingSms = false,
                                captchaChallenge = challenge,
                                loginError = null,
                            )
                        }
                    }
                }

                is SevenMaResult.SessionKicked -> {
                    _uiState.update { it.copy(isSendingSms = false, loginError = res.message) }
                }

                is SevenMaResult.Error -> {
                    _uiState.update { it.copy(isSendingSms = false, loginError = res.message) }
                }
            }
        }
    }

    fun submitCaptchaPoints(
        phone: String,
        points: List<SevenMaCaptchaPoint>,
        durationMs: Long,
    ) {
        val challenge = _uiState.value.captchaChallenge ?: return
        if (points.isEmpty()) {
            _uiState.update { it.copy(loginError = "请先按提示依次点击图中文字") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingSms = true, loginError = null) }
            when (val verify = repository.verifyCaptcha(challenge.token, points, durationMs)) {
                is SevenMaResult.Success -> {
                    val captchaKey = verify.data
                    _uiState.update {
                        it.copy(
                            smsCaptchaKey = captchaKey,
                            captchaChallenge = null,
                            loginError = null,
                        )
                    }
                    sendSmsInternal(phone.trim(), captchaKey)
                }

                is SevenMaResult.SessionKicked -> {
                    _uiState.update {
                        it.copy(
                            isSendingSms = false,
                            captchaChallenge = null,
                            loginError = verify.message,
                        )
                    }
                }

                is SevenMaResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSendingSms = false,
                            loginError = verify.message,
                        )
                    }
                    // 校验失败后自动刷新一张新验证码，避免旧 token 重复失败
                    refreshCaptchaSilent()
                }
            }
        }
    }

    private suspend fun refreshCaptchaSilent() {
        val res = repository.generateCaptcha()
        if (res is SevenMaResult.Success && !res.data.skipCaptcha) {
            _uiState.update { it.copy(captchaChallenge = res.data) }
        }
    }

    private suspend fun sendSmsInternal(phone: String, smsCaptchaKey: String) {
        when (val smsRes = repository.sendSms(phone, smsCaptchaKey)) {
            is SevenMaResult.Success -> {
                _uiState.update {
                    it.copy(
                        isSendingSms = false,
                        smsCountdownSec = 60,
                        loginError = null,
                        actionFeedbackMessage = smsRes.data.ifBlank { "短信验证码已发送" },
                    )
                }
                startSmsCountdown()
            }

            is SevenMaResult.SessionKicked -> {
                _uiState.update { it.copy(isSendingSms = false, loginError = smsRes.message) }
            }

            is SevenMaResult.Error -> {
                _uiState.update { it.copy(isSendingSms = false, loginError = smsRes.message) }
            }
        }
    }

    private fun startSmsCountdown() {
        smsTimerJob?.cancel()
        smsTimerJob = viewModelScope.launch {
            while (isActive && _uiState.value.smsCountdownSec > 0) {
                delay(1000L)
                _uiState.update {
                    it.copy(smsCountdownSec = (it.smsCountdownSec - 1).coerceAtLeast(0))
                }
            }
        }
    }

    fun loginWithSms(
        phone: String = _uiState.value.phoneInput,
        code: String = _uiState.value.smsCodeInput,
        onSuccess: () -> Unit = {},
    ) {
        val trimmedPhone = phone.trim()
        val trimmedCode = code.trim()
        if (trimmedPhone.length != 11 || !trimmedPhone.startsWith("1")) {
            _uiState.update { it.copy(loginError = "请输入 11 位手机号") }
            return
        }
        if (trimmedCode.length < 4) {
            _uiState.update { it.copy(loginError = "请输入短信验证码") }
            return
        }
        if (_uiState.value.isLoggingIn) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingIn = true, loginError = null) }
            when (val res = repository.loginWithSms(trimmedPhone, trimmedCode)) {
                is SevenMaResult.Success -> {
                    smsTimerJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isLoggingIn = false,
                            loginError = null,
                            smsCodeInput = "",
                            captchaChallenge = null,
                            smsCaptchaKey = "",
                            smsCountdownSec = 0,
                            actionFeedbackMessage = "7MA 登录成功",
                        )
                    }
                    onSuccess()
                }

                is SevenMaResult.SessionKicked -> {
                    _uiState.update { it.copy(isLoggingIn = false, loginError = res.message) }
                }

                is SevenMaResult.Error -> {
                    _uiState.update { it.copy(isLoggingIn = false, loginError = res.message) }
                }
            }
        }
    }

    fun logout() {
        smsTimerJob?.cancel()
        viewModelScope.launch {
            repository.logout()
            _uiState.update {
                SevenMaUiState(actionFeedbackMessage = "已退出 7MA 账号")
            }
        }
    }

    // ───────────────────────────── Overview & Orders ─────────────────────────────

    fun refreshOverview(force: Boolean = false) {
        viewModelScope.launch {
            repository.refreshOverview(force = force)
        }
    }

    fun selectOrderType(type: Int) {
        viewModelScope.launch { repository.selectOrderType(type) }
    }

    fun loadMoreOrders() {
        viewModelScope.launch { repository.loadMoreOrders() }
    }

    fun startRealtime() = repository.startRealtime()

    fun stopRealtime() = repository.stopRealtime()

    fun refreshAfterVerification() {
        viewModelScope.launch { repository.refreshAfterVerification() }
    }

    fun refreshCyclingOrder() {
        viewModelScope.launch {
            repository.refreshCyclingOrder()
        }
    }

    // ───────────────────────────── Bike Lookup & Nearby ─────────────────────────────

    fun lookupCar(rawInput: String, isScan: Boolean = true) {
        val carNumber = SevenMaSigner.extractCarNumber(rawInput)
        if (carNumber == null) {
            _uiState.update { it.copy(actionFeedbackMessage = "未能识别有效车号，请扫描 7MA 二维码或输入 6–12 位数字编号") }
            return
        }
        if (_uiState.value.isLookingUpCar) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLookingUpCar = true,
                    showSurroundingSheet = false,
                )
            }
            when (val res = repository.getCarDetail(carNumber)) {
                is SevenMaResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLookingUpCar = false,
                            lookedUpCar = res.data,
                            lookedUpCarIsScan = isScan,
                        )
                    }
                }

                is SevenMaResult.SessionKicked -> {
                    _uiState.update {
                        it.copy(
                            isLookingUpCar = false,
                            actionFeedbackMessage = res.message,
                        )
                    }
                }

                is SevenMaResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLookingUpCar = false,
                            actionFeedbackMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    fun dismissCarDetail() {
        _uiState.update { it.copy(lookedUpCar = null) }
    }

    private var overviewTilesPrewarmed = false

    fun peekMapTile(coord: TileCoord): Bitmap? = campusMapRepository.peekTileBitmap(coord)

    fun requestMapTiles(coords: List<TileCoord>) {
        coords.forEach { coord ->
            if (campusMapRepository.peekTileBitmap(coord) != null ||
                campusMapRepository.isTileKnownMissing(coord)
            ) {
                return@forEach
            }
            viewModelScope.launch {
                val bmp = campusMapRepository.loadTileBitmap(coord)
                if (bmp != null) {
                    _mapTileRevision.value = tileRevisionCounter.incrementAndGet()
                }
            }
        }
    }

    private fun prewarmCampusOverviewTiles() {
        if (overviewTilesPrewarmed) return
        overviewTilesPrewarmed = true
        val overviewCoords = buildList {
            for (tx in 2..9) {
                for (ty in 7..11) {
                    add(TileCoord(CampusMapProjection.MIN_ZOOM, tx, ty))
                }
            }
        }
        requestMapTiles(overviewCoords)
    }

    fun loadSurroundingCars(
        gcjLng: Double = NUIST_CENTER_GCJ_LNG,
        gcjLat: Double = NUIST_CENTER_GCJ_LAT,
        updateUserLocation: Boolean = true,
    ) {
        prewarmCampusOverviewTiles()
        if (_uiState.value.isLoadingSurrounding) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingSurrounding = true,
                    showSurroundingSheet = true,
                    surroundingOriginLng = gcjLng,
                    surroundingOriginLat = gcjLat,
                    userLocationLng = if (updateUserLocation) gcjLng else it.userLocationLng,
                    userLocationLat = if (updateUserLocation) gcjLat else it.userLocationLat,
                )
            }
            when (val res = repository.getSurroundingCars(gcjLng, gcjLat)) {
                is SevenMaResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoadingSurrounding = false,
                            surroundingCars = res.data,
                        )
                    }
                }

                is SevenMaResult.SessionKicked -> {
                    _uiState.update {
                        it.copy(
                            isLoadingSurrounding = false,
                            showSurroundingSheet = false,
                            actionFeedbackMessage = res.message,
                        )
                    }
                }

                is SevenMaResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingSurrounding = false,
                            actionFeedbackMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    fun dismissSurroundingCars() {
        _uiState.update { it.copy(showSurroundingSheet = false) }
    }

    // ───────────────────────────── Riding Controls ─────────────────────────────

    fun startRide(
        car: SevenMaCarDetail,
        gcjLng: Double = NUIST_CENTER_GCJ_LNG,
        gcjLat: Double = NUIST_CENTER_GCJ_LAT,
        isScan: Boolean = _uiState.value.lookedUpCarIsScan,
    ) {
        if (car.isLowPowerBlocked) {
            val batteryText = car.electricity.trim().let {
                if (it.isBlank()) "--" else if (it.endsWith("%")) it else "$it%"
            }
            _uiState.update {
                it.copy(
                    actionFeedbackMessage = "当前车辆电量过低（$batteryText，安全阈值 ${car.lowPowerThreshold}%），暂不可开锁，请更换其他车辆",
                )
            }
            return
        }
        if (_uiState.value.isActionLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isActionLoading = true) }

            when (val authCheck = repository.checkOrderAuthority(car.number, gcjLng, gcjLat)) {
                is SevenMaResult.Success -> {
                    val authority = authCheck.data
                    if (authority.hasUnpaidOrder) {
                        _uiState.update {
                            it.copy(
                                isActionLoading = false,
                                lookedUpCar = null,
                                actionFeedbackMessage = "您有待支付行程，请先完成支付后再用车",
                            )
                        }
                        repository.refreshOverview(force = true)
                        return@launch
                    }
                    if (authority.isRiding) {
                        _uiState.update {
                            it.copy(
                                isActionLoading = false,
                                lookedUpCar = null,
                                actionFeedbackMessage = "当前已有进行中的骑行订单",
                            )
                        }
                        repository.refreshOverview(force = true)
                        return@launch
                    }
                    if (authority.code != 0 || authority.unauthorizedCode != 0) {
                        val errorCode = if (authority.code != 0) authority.code else authority.unauthorizedCode
                        _uiState.update {
                            it.copy(
                                isActionLoading = false,
                                actionFeedbackMessage = authority.message.ifBlank {
                                    "车辆当前不可用或账号存在未完成限制（代码 $errorCode）"
                                },
                            )
                        }
                        return@launch
                    }
                }

                is SevenMaResult.SessionKicked -> {
                    _uiState.update {
                        it.copy(
                            isActionLoading = false,
                            lookedUpCar = null,
                            actionFeedbackMessage = authCheck.message,
                        )
                    }
                    return@launch
                }

                is SevenMaResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isActionLoading = false,
                            actionFeedbackMessage = authCheck.message,
                        )
                    }
                    return@launch
                }
            }

            when (val orderRes = repository.createOrder(car.number, gcjLng, gcjLat, isScan = isScan)) {
                is SevenMaResult.Success -> {
                    // WS order_create 已在服务端自动完成开锁，无需再调用 POST /api/v1/car/unlock
                    _uiState.update {
                        it.copy(
                            isActionLoading = false,
                            lookedUpCar = null,
                            actionFeedbackMessage = "下单并开锁成功",
                        )
                    }
                    repository.refreshOverview(force = true)
                }

                is SevenMaResult.SessionKicked -> {
                    _uiState.update {
                        it.copy(
                            isActionLoading = false,
                            lookedUpCar = null,
                            actionFeedbackMessage = orderRes.message,
                        )
                    }
                }

                is SevenMaResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isActionLoading = false,
                            actionFeedbackMessage = orderRes.message,
                        )
                    }
                }
            }
        }
    }

    fun returnEbike(
        order: SevenMaCyclingOrder,
        gcjLng: Double = NUIST_CENTER_GCJ_LNG,
        gcjLat: Double = NUIST_CENTER_GCJ_LAT,
    ) {
        runRideAction(
            defaultSuccess = "已提交还车落锁（车辆 ${order.carNumber}）",
            refreshOverview = true,
        ) {
            // 让服务端按当前车辆/围栏状态判定；不把本地缓存位置当作停车点结论。
            repository.lockCar(gcjLng, gcjLat, actionType = 2, backType = null)
        }
    }

    fun finishRideOrder(order: SevenMaCyclingOrder) {
        runRideAction(
            defaultSuccess = "行程已结束（车辆 ${order.carNumber}）",
            refreshOverview = true,
        ) {
            repository.finishOrder(order.orderId, order.createdAt)
        }
    }

    fun tempLockRide(
        gcjLng: Double = NUIST_CENTER_GCJ_LNG,
        gcjLat: Double = NUIST_CENTER_GCJ_LAT,
    ) {
        runRideAction(
            defaultSuccess = "临时锁车成功",
            refreshOverview = true,
            refreshCycling = true,
        ) {
            repository.tempLockCar(gcjLng, gcjLat)
        }
    }

    fun unlockRide(
        gcjLng: Double = NUIST_CENTER_GCJ_LNG,
        gcjLat: Double = NUIST_CENTER_GCJ_LAT,
    ) {
        runRideAction(
            defaultSuccess = "开锁成功",
            refreshOverview = true,
            refreshCycling = true,
        ) {
            repository.resumeFromTempLock(gcjLng, gcjLat)
        }
    }

    fun toggleHelmet(carNumber: String, open: Boolean = true) {
        runRideAction(
            defaultSuccess = if (open) "头盔锁开启指令已发送" else "头盔锁关闭指令已发送",
            refreshCycling = true,
        ) {
            repository.toggleHelmetLock(carNumber, open)
        }
    }

    fun ringCar(carNumber: String) {
        runRideAction(defaultSuccess = "已触发寻车响铃", requiresActiveRide = false) {
            repository.ringCarVoice(carNumber)
        }
    }

    private fun runRideAction(
        defaultSuccess: String,
        refreshOverview: Boolean = false,
        refreshCycling: Boolean = false,
        requiresActiveRide: Boolean = true,
        action: suspend () -> SevenMaResult<String>,
    ) {
        if (_uiState.value.isActionLoading) return
        if (requiresActiveRide && overviewState.value.verificationRequired) {
            _uiState.update { it.copy(actionFeedbackMessage = "请先完成人工验证后再操作车辆") }
            return
        }
        _uiState.update { it.copy(isActionLoading = true) }
        viewModelScope.launch {
            try {
                if (requiresActiveRide && !overviewState.value.canControlRide) {
                    val synced = repository.refreshCyclingOrder()
                    if (synced !is SevenMaResult.Success || !overviewState.value.canControlRide) {
                        val msg = when (synced) {
                            is SevenMaResult.Error -> synced.message
                            is SevenMaResult.SessionKicked -> synced.message
                            is SevenMaResult.Success -> "当前行程不在骑行中，已刷新最新状态"
                        }
                        _uiState.update { it.copy(actionFeedbackMessage = msg) }
                        return@launch
                    }
                }
                when (val res = action()) {
                    is SevenMaResult.Success -> {
                        _uiState.update {
                            it.copy(actionFeedbackMessage = res.data.ifBlank { defaultSuccess })
                        }
                        if (refreshOverview) {
                            repository.refreshOverview(force = true)
                        } else {
                            repository.refreshCyclingOrder()
                        }
                    }
                    is SevenMaResult.SessionKicked -> {
                        _uiState.update { it.copy(actionFeedbackMessage = res.message) }
                    }
                    is SevenMaResult.Error -> {
                        _uiState.update { it.copy(actionFeedbackMessage = res.message) }
                    }
                }
            } finally {
                _uiState.update { it.copy(isActionLoading = false) }
            }
        }
    }

    // ───────────────────────────── Payment ─────────────────────────────

    fun payWithBalance(order: SevenMaCyclingOrder) {
        if (_uiState.value.isPaying) return
        viewModelScope.launch {
            _uiState.update { it.copy(isPaying = true) }
            when (
                val res = repository.payOrder(
                    paymentId = 1,
                    orderId = order.orderId,
                    orderType = 1,
                    createdAt = order.createdAt,
                )
            ) {
                is SevenMaResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isPaying = false,
                            actionFeedbackMessage = res.data.message.ifBlank { "余额支付成功" },
                        )
                    }
                    repository.refreshOverview(force = true)
                }

                is SevenMaResult.SessionKicked -> {
                    _uiState.update { it.copy(isPaying = false, actionFeedbackMessage = res.message) }
                }

                is SevenMaResult.Error -> {
                    _uiState.update { it.copy(isPaying = false, actionFeedbackMessage = res.message) }
                }
            }
        }
    }

    fun payWithAlipay(order: SevenMaCyclingOrder, orderType: Int = 1) {
        if (_uiState.value.isPaying) return
        val effectiveOrderType = orderType.takeIf { it in 1..3 } ?: 1
        viewModelScope.launch {
            _uiState.update { it.copy(isPaying = true) }
            when (
                val res = repository.payOrder(
                    paymentId = 3,
                    orderId = order.orderId,
                    orderType = effectiveOrderType,
                    createdAt = order.createdAt,
                )
            ) {
                is SevenMaResult.Success -> {
                    val info = res.data.alipayOrderInfo
                    if (!info.isNullOrBlank()) {
                        _uiState.update {
                            it.copy(
                                isPaying = false,
                                pendingAlipayOrderInfo = info,
                            )
                        }
                    } else if (res.data.paidDirectly) {
                        _uiState.update {
                            it.copy(
                                isPaying = false,
                                actionFeedbackMessage = res.data.message.ifBlank { "订单已完成支付" },
                            )
                        }
                        repository.refreshOverview(force = true)
                    } else {
                        _uiState.update {
                            it.copy(
                                isPaying = false,
                                actionFeedbackMessage = res.data.message.ifBlank { "未获取到支付宝支付参数" },
                            )
                        }
                    }
                }

                is SevenMaResult.SessionKicked -> {
                    _uiState.update { it.copy(isPaying = false, actionFeedbackMessage = res.message) }
                }

                is SevenMaResult.Error -> {
                    _uiState.update { it.copy(isPaying = false, actionFeedbackMessage = res.message) }
                }
            }
        }
    }

    fun consumeAlipayOrderInfo() {
        _uiState.update { it.copy(pendingAlipayOrderInfo = null) }
    }

    fun consumeActionFeedback() {
        _uiState.update { it.copy(actionFeedbackMessage = null) }
    }

    override fun onCleared() {
        smsTimerJob?.cancel()
        super.onCleared()
    }
}
