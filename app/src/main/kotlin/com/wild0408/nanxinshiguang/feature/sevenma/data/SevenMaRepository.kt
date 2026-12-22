package com.wild0408.nanxinshiguang.feature.sevenma.data

import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.DeviceProfileProvider
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.storage.SecureCrypto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.Path
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "SevenMaRepository"
private const val SESSION_FILE_NAME = "sevenma_session.json"
private const val OVERVIEW_TTL_MS = 5 * 60 * 1000L

internal data class AuthorityRefreshState<T>(
    val authority: T?,
    val stale: Boolean,
)

internal fun <T> mergeAuthorityRefresh(
    current: AuthorityRefreshState<T>,
    fetchedAuthority: T?,
    refreshSucceeded: Boolean,
    hasNewerRealtimeUpdate: Boolean,
): AuthorityRefreshState<T> = if (hasNewerRealtimeUpdate) {
    current
} else {
    AuthorityRefreshState(
        authority = fetchedAuthority ?: current.authority,
        stale = !refreshSucceeded,
    )
}

/**
 * 7MA（七马校园出行）本地加密会话与业务数据仓库。
 *
 * - 使用 [SecureCrypto] + [JsonFileStore] 将会话加密存储在 `filesDir/sevenma_session.json`；
 * - 与学校统一认证（AccountSessionCoordinator）及 PocketUni 会话完全隔离，仅在显式退出 7MA 或被踢下线时清理；
 * - 所有需要登录态的接口在收到 [SevenMaResult.SessionKicked] 时自动切换 [authState]。
 */
@Single
class SevenMaRepository(
    @Named("FilesDir") filesDir: Path,
    private val secureCrypto: SecureCrypto,
    private val apiClient: SevenMaApiClient,
    private val wsClient: SevenMaWsClient,
) {
    @Serializable
    private data class EncryptedSessionEnvelope(
        val ciphertext: String = "",
        val iv: String = "",
    )

    @Serializable
    private data class PersistedSession(
        val token: String = "",
        val userId: Long = 0L,
        val phoneMasked: String = "",
        val nickname: String = "",
        val schoolName: String = "",
        val deviceId: String = "",
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val sessionStore = JsonFileStore.createForPath<EncryptedSessionEnvelope>(
        path = filesDir / SESSION_FILE_NAME,
        json = json,
        logTag = TAG,
    )

    private val loadMutex = Mutex()
    private val refreshMutex = Mutex()
    private val wsMutex = Mutex()

    @Volatile
    private var loaded = false

    @Volatile
    private var cachedSession: PersistedSession? = null

    private val _authState = MutableStateFlow<SevenMaAuthState>(SevenMaAuthState.LoggedOut)
    val authState: StateFlow<SevenMaAuthState> = _authState.asStateFlow()

    private val _overviewState = MutableStateFlow(SevenMaOverviewState())
    val overviewState: StateFlow<SevenMaOverviewState> = _overviewState.asStateFlow()
    private val realtimeAuthorityVersion = AtomicLong(0)
    private val ordersRequestVersion = AtomicLong(0)

    private val realtimeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        realtimeScope.launch {
            wsClient.lockChanges.collect { epoch ->
                if (!wsClient.acceptsEpoch(epoch)) return@collect
                if (realtimeEnabled && cachedSession != null && !_overviewState.value.verificationRequired) {
                    refreshCyclingOrder()
                }
            }
        }
        realtimeScope.launch {
            wsClient.orderUpdates.collect { update ->
                if (cachedSession == null || !wsClient.acceptsEpoch(update.epoch)) return@collect
                when (val result = update.result) {
                    is SevenMaResult.Success -> if (realtimeEnabled && !_overviewState.value.verificationRequired) {
                        realtimeAuthorityVersion.incrementAndGet()
                        _overviewState.update { it.copy(authority = result.data, authorityStale = false) }
                    }
                    is SevenMaResult.Error -> {
                        if (result.code == 40301) recordVerification(result)
                        else _overviewState.update { it.copy(authorityStale = true, errorMessage = result.message) }
                    }
                    is SevenMaResult.SessionKicked -> handleSessionKicked(result.message)
                }
            }
        }
    }

    @Volatile private var realtimeEnabled = true

    fun startRealtime() { realtimeEnabled = true }

    fun stopRealtime() {
        realtimeEnabled = false
        wsClient.disconnect()
        invalidateAuthority()
    }

    suspend fun ensureLoaded() {
        if (loaded) return
        loadMutex.withLock {
            if (loaded) return
            loadSessionInternal()
            loaded = true
        }
    }

    private suspend fun loadSessionInternal() {
        val envelope = sessionStore.readOrNull()
        if (envelope == null || envelope.ciphertext.isBlank() || envelope.iv.isBlank()) {
            cachedSession = null
            _authState.value = SevenMaAuthState.LoggedOut
            return
        }
        val decrypted = secureCrypto.decrypt(envelope.ciphertext, envelope.iv)
        if (decrypted.isNullOrBlank()) {
            AppLog.w(TAG, "7MA 会话解密失败，需重新登录")
            cachedSession = null
            _authState.value = SevenMaAuthState.LoggedOut
            return
        }
        val session = runCatching { json.decodeFromString<PersistedSession>(decrypted) }.getOrNull()
        if (session == null || session.token.isBlank()) {
            AppLog.w(TAG, "7MA 会话内容无效，已忽略")
            cachedSession = null
            _authState.value = SevenMaAuthState.LoggedOut
            return
        }
        cachedSession = session
        _authState.value = SevenMaAuthState.LoggedIn(
            userId = session.userId,
            phoneMasked = session.phoneMasked,
            nickname = session.nickname,
            schoolName = session.schoolName,
        )
    }

    private fun currentDeviceId(): String =
        cachedSession?.deviceId?.takeIf { it.isNotBlank() }
            ?: DeviceProfileProvider.current().model.ifBlank { "Android" }

    // ───────────────────────────── Auth ─────────────────────────────

    suspend fun generateCaptcha(): SevenMaResult<SevenMaCaptchaChallenge> {
        ensureLoaded()
        return apiClient.generateCaptcha(currentDeviceId())
    }

    suspend fun verifyCaptcha(
        token: String,
        track: List<SevenMaCaptchaPoint>,
        durationMs: Long,
    ): SevenMaResult<String> {
        ensureLoaded()
        return apiClient.verifyCaptcha(
            deviceId = currentDeviceId(),
            token = token,
            track = track,
            durationMs = durationMs,
        )
    }

    suspend fun sendSms(
        phone: String,
        smsCaptchaKey: String,
    ): SevenMaResult<String> {
        ensureLoaded()
        return apiClient.sendSms(
            deviceId = currentDeviceId(),
            phone = phone,
            smsCaptchaKey = smsCaptchaKey,
        )
    }

    suspend fun loginWithSms(
        phone: String,
        code: String,
    ): SevenMaResult<SevenMaAuthState.LoggedIn> {
        ensureLoaded()
        val deviceId = currentDeviceId()
        return when (val result = apiClient.loginWithSms(deviceId, phone, code)) {
            is SevenMaResult.Success -> {
                val payload = result.data
                if (payload.token.isBlank()) {
                    return SevenMaResult.Error("登录成功但未返回有效令牌")
                }
                val session = PersistedSession(
                    token = payload.token,
                    userId = payload.userId,
                    phoneMasked = SevenMaSigner.maskPhone(payload.phone.ifBlank { phone }),
                    nickname = payload.nickname,
                    schoolName = payload.schoolName,
                    deviceId = deviceId,
                )
                wsClient.disconnect()
                _overviewState.value = SevenMaOverviewState()
                persistSession(session)
                val loggedIn = SevenMaAuthState.LoggedIn(
                    userId = session.userId,
                    phoneMasked = session.phoneMasked,
                    nickname = session.nickname,
                    schoolName = session.schoolName,
                )
                _authState.value = loggedIn
                SevenMaResult.Success(loggedIn)
            }
            is SevenMaResult.SessionKicked -> result
            is SevenMaResult.Error -> result
        }
    }

    suspend fun logout() {
        wsClient.disconnect()
        sessionStore.delete()
        cachedSession = null
        loaded = true
        _authState.value = SevenMaAuthState.LoggedOut
        _overviewState.value = SevenMaOverviewState()
    }

    private suspend fun persistSession(session: PersistedSession) {
        val raw = json.encodeToString(PersistedSession.serializer(), session)
        val encrypted = secureCrypto.encrypt(raw)
        if (encrypted != null) {
            sessionStore.write(
                EncryptedSessionEnvelope(
                    ciphertext = encrypted.encryptedData,
                    iv = encrypted.iv,
                ),
            )
        } else {
            AppLog.w(TAG, "7MA 会话加密失败，仅保存在内存")
        }
        cachedSession = session
        loaded = true
    }

    // ───────────────────────────── Overview & Polling ─────────────────────────────

    suspend fun refreshOverview(force: Boolean = false) = coroutineScope {
        ensureLoaded()
        val session = cachedSession ?: return@coroutineScope
        if (_overviewState.value.verificationRequired) return@coroutineScope
        val now = System.currentTimeMillis()
        val current = _overviewState.value
        if (!force && current.lastUpdatedMs > 0L && now - current.lastUpdatedMs < OVERVIEW_TTL_MS) {
            return@coroutineScope
        }

        refreshMutex.withLock {
            val latest = _overviewState.value
            if (!force && latest.lastUpdatedMs > 0L && System.currentTimeMillis() - latest.lastUpdatedMs < OVERVIEW_TTL_MS) {
                return@withLock
            }
            _overviewState.update { it.copy(isLoading = true, errorMessage = null) }
            val orderRequestId = ordersRequestVersion.incrementAndGet()
            val orderState = _overviewState.updateAndGet {
                if (it.isLoadingOrders) it else it.copy(
                    isLoadingOrders = true,
                    ordersErrorMessage = null,
                    ordersRequestId = orderRequestId,
                )
            }
            if (orderState.ordersRequestId == orderRequestId) {
                launch { requestOrderPage(orderState.selectedOrderType, orderRequestId, page = 1) }
            }

            val authorityVersionAtStart = realtimeAuthorityVersion.get()
            val (userRes, creditRes, authorityRes, cardsRes) = coroutineScope {
                val userDef = async { apiClient.getUser(session.token, session.userId, session.deviceId) }
                val creditDef = async { apiClient.getCreditScores(session.token, session.userId, session.deviceId) }
                val authDef = async { queryOrderState() }
                val cardsDef = async { apiClient.getMyCards(session.token, session.userId, session.deviceId) }
                OverviewBatch(
                    user = userDef.await(),
                    credit = creditDef.await(),
                    authority = authDef.await(),
                    cards = cardsDef.await(),
                )
            }

            if (cachedSession?.token != session.token) return@withLock
            val challenge = listOf(userRes, creditRes, authorityRes, cardsRes)
                .filterIsInstance<SevenMaResult.Error>().firstOrNull { it.code == 40301 }
            if (challenge != null) {
                recordVerification(challenge)
                _overviewState.update { it.copy(isLoading = false) }
                return@withLock
            }
            val kicked = listOf(userRes, creditRes, authorityRes, cardsRes)
                .filterIsInstance<SevenMaResult.SessionKicked>()
                .firstOrNull()
            if (kicked != null) {
                handleSessionKicked(kicked.message)
                _overviewState.update { it.copy(isLoading = false, errorMessage = kicked.message) }
                return@withLock
            }

            val creditScore = (creditRes as? SevenMaResult.Success)?.data
            val baseProfile = (userRes as? SevenMaResult.Success)?.data ?: latest.profile
            val profile = baseProfile?.let { p ->
                if (creditScore != null) p.copy(creditScore = creditScore) else p
            }

            if (profile != null &&
                (profile.nickname != session.nickname || profile.schoolName != session.schoolName)
            ) {
                val updatedSession = session.copy(
                    userId = if (profile.userId > 0L) profile.userId else session.userId,
                    nickname = profile.nickname.ifBlank { session.nickname },
                    schoolName = profile.schoolName.ifBlank { session.schoolName },
                )
                persistSession(updatedSession)
                _authState.value = SevenMaAuthState.LoggedIn(
                    userId = updatedSession.userId,
                    phoneMasked = updatedSession.phoneMasked,
                    nickname = updatedSession.nickname,
                    schoolName = updatedSession.schoolName,
                )
            }

            val fetchedAuthority = (authorityRes as? SevenMaResult.Success)?.data
            val cards = (cardsRes as? SevenMaResult.Success)?.data ?: latest.cards

            val firstError = listOf(userRes, authorityRes, cardsRes)
                .filterIsInstance<SevenMaResult.Error>()
                .firstOrNull()?.message

            _overviewState.update {
                val authorityState = mergeAuthorityRefresh(
                    current = AuthorityRefreshState(it.authority, it.authorityStale),
                    fetchedAuthority = fetchedAuthority,
                    refreshSucceeded = authorityRes is SevenMaResult.Success,
                    hasNewerRealtimeUpdate = realtimeAuthorityVersion.get() != authorityVersionAtStart,
                )
                it.copy(
                    isLoading = false,
                    profile = profile,
                    authority = authorityState.authority,
                    authorityStale = it.verificationRequired || authorityState.stale,
                    cards = cards,
                    errorMessage = if (it.verificationRequired) it.errorMessage else firstError,
                    lastUpdatedMs = System.currentTimeMillis(),
                )
            }
        }
    }

    suspend fun selectOrderType(orderType: Int) {
        if (orderType !in 1..3 || _overviewState.value.verificationRequired) return
        val requestId = ordersRequestVersion.incrementAndGet()
        _overviewState.update { it.beginOrderTypeLoad(orderType).copy(ordersRequestId = requestId) }
        requestOrderPage(orderType, requestId, page = 1)
    }

    suspend fun loadMoreOrders() {
        val requestId = ordersRequestVersion.incrementAndGet()
        val state = _overviewState.updateAndGet {
            if (it.verificationRequired || it.isLoadingOrders || !it.ordersHasMore) it
            else it.copy(isLoadingOrders = true, ordersErrorMessage = null, ordersRequestId = requestId)
        }
        if (state.ordersRequestId != requestId) return
        requestOrderPage(state.selectedOrderType, requestId, page = state.ordersPage + 1)
    }

    private suspend fun requestOrderPage(orderType: Int, requestId: Long, page: Int) {
        try {
            val result = withSession { session ->
                apiClient.getOrdersPage(session.token, session.userId, session.deviceId, orderType, page)
            }
            _overviewState.update { state ->
                if (state.ordersRequestId != requestId || state.verificationRequired) return@update state
                when (result) {
                    is SevenMaResult.Success -> state.applyOrderPage(orderType, result.data, append = page > 1)
                    is SevenMaResult.SessionKicked -> state.failOrderPage(orderType, result.message)
                    is SevenMaResult.Error -> state.failOrderPage(orderType, result.message)
                }
            }
        } finally {
            _overviewState.update {
                if (it.ordersRequestId == requestId) it.copy(isLoadingOrders = false) else it
            }
        }
    }

    suspend fun refreshCyclingOrder(): SevenMaResult<SevenMaCarAuthority> {
        val authResult = queryOrderState()
        if (authResult !is SevenMaResult.Success) {
            _overviewState.update { it.copy(authorityStale = true) }
            return authResult
        }

        var authority = authResult.data
        if (authority.isRiding && authority.order == null) {
            val cyclingResult = withSession { s -> apiClient.getCyclingOrder(s.token, s.userId, s.deviceId) }
            if (cyclingResult is SevenMaResult.Success && cyclingResult.data != null) {
                authority = authority.copy(order = cyclingResult.data)
            }
        }
        _overviewState.update { it.copy(authority = authority, authorityStale = false) }
        return SevenMaResult.Success(authority)
    }

    // ───────────────────────────── Bike & Payment Operations ─────────────────────────────

    suspend fun getCarDetail(carNumber: String): SevenMaResult<SevenMaCarDetail> =
        withSession { s -> apiClient.getCarDetail(s.token, s.userId, s.deviceId, carNumber) }

    suspend fun getSurroundingCars(gcjLng: Double, gcjLat: Double): SevenMaResult<List<SevenMaSurroundingCar>> =
        withSession { s -> apiClient.getSurroundingCars(s.token, s.userId, s.deviceId, gcjLng, gcjLat) }

    suspend fun getPayments(orderType: Int, carNumber: String = ""): SevenMaResult<List<SevenMaPaymentMethod>> =
        withSession { s -> apiClient.getPayments(s.token, s.userId, s.deviceId, orderType, carNumber) }

    suspend fun getRechargePrices(): SevenMaResult<List<SevenMaRechargePrice>> =
        withSession { s -> apiClient.getRechargePrices(s.token, s.userId, s.deviceId) }

    suspend fun checkOrderAuthority(
        carNumber: String,
        gcjLng: Double,
        gcjLat: Double,
    ): SevenMaResult<SevenMaCarAuthority> =
        withSession { s -> apiClient.checkOrderAuthority(s.token, s.userId, s.deviceId, carNumber, gcjLng, gcjLat) }

    suspend fun createOrder(
        carNumber: String,
        gcjLng: Double,
        gcjLat: Double,
        isScan: Boolean = true,
    ): SevenMaResult<SevenMaCyclingOrder> = withSharedKey { s, key ->
        val result = wsClient.createCyclingOrder(key, s.deviceId, carNumber, isScan)
        if (result is SevenMaResult.Error && result.code == SevenMaWsClient.ERROR_CODE_TIMEOUT) {
            val authorityResult = apiClient.getCarAuthority(s.token, s.userId, s.deviceId)
            if (authorityResult is SevenMaResult.SessionKicked) return@withSharedKey authorityResult
            if (authorityResult is SevenMaResult.Error && authorityResult.code == 40301) return@withSharedKey authorityResult
            if (authorityResult is SevenMaResult.Success) {
                val order = authorityResult.data.order
                if (authorityResult.data.isRiding && order?.carNumber == carNumber.trim()) {
                    return@withSharedKey SevenMaResult.Success(order)
                }
            }
        }
        result
    }

    suspend fun finishOrder(
        orderId: Long,
        createdAt: String,
    ): SevenMaResult<String> = withSession { s ->
        apiClient.finishOrder(s.token, s.userId, s.deviceId, orderId, createdAt)
    }

    suspend fun unlockCar(
        carmodelId: Int,
        gcjLng: Double,
        gcjLat: Double,
    ): SevenMaResult<String> = withSharedKey { s, sharedKey ->
        wsClient.openCar(
            sharedKey = sharedKey,
            deviceId = s.deviceId,
            gcjLng = gcjLng,
            gcjLat = gcjLat,
            actionType = 1,
        )
    }

    suspend fun resumeFromTempLock(
        gcjLng: Double,
        gcjLat: Double,
    ): SevenMaResult<String> = withSharedKey { s, sharedKey ->
        if (_overviewState.value.authority?.order == null) {
            return@withSharedKey SevenMaResult.Error("当前订单不存在，请刷新")
        }
        if (_overviewState.value.authority?.isRiding != true) {
            return@withSharedKey SevenMaResult.Error("当前行程不在骑行中，请刷新")
        }
        wsClient.openCar(
            sharedKey = sharedKey,
            deviceId = s.deviceId,
            gcjLng = gcjLng,
            gcjLat = gcjLat,
            actionType = 1,
        )
    }

    suspend fun tempLockCar(
        gcjLng: Double,
        gcjLat: Double,
    ): SevenMaResult<String> = withSharedKey { s, sharedKey ->
        if (_overviewState.value.authority?.order == null) {
            return@withSharedKey SevenMaResult.Error("当前订单不存在，请刷新")
        }
        if (_overviewState.value.authority?.isRiding != true) {
            return@withSharedKey SevenMaResult.Error("当前行程不在骑行中，请刷新")
        }
        wsClient.closeCar(
            sharedKey = sharedKey,
            deviceId = s.deviceId,
            gcjLng = gcjLng,
            gcjLat = gcjLat,
            actionType = 1,
        )
    }

    suspend fun lockCar(
        gcjLng: Double,
        gcjLat: Double,
        actionType: Int,
        backType: Int? = null,
    ): SevenMaResult<String> = withSharedKey { s, sharedKey ->
        wsClient.closeCar(
            sharedKey = sharedKey,
            deviceId = s.deviceId,
            gcjLng = gcjLng,
            gcjLat = gcjLat,
            actionType = actionType,
            backType = backType,
        )
    }

    suspend fun reportCarNotification(
        orderSn: String,
        actionType: Int,
        lockStatus: Int,
        backType: Int,
        gcjLng: Double,
        gcjLat: Double,
    ): SevenMaResult<String> = withSharedKey { s, sharedKey ->
        when (val result = wsClient.reportCarNotification(
            sharedKey = sharedKey,
            deviceId = s.deviceId,
            orderSn = orderSn,
            actionType = actionType,
            lockStatus = lockStatus,
            backType = backType,
            gcjLng = gcjLng,
            gcjLat = gcjLat,
        )) {
            is SevenMaResult.Success -> SevenMaResult.Success(
                SevenMaResponseParser.extractMessage(result.data, "状态已同步"),
            )
            is SevenMaResult.SessionKicked -> result
            is SevenMaResult.Error -> result
        }
    }

    suspend fun tempLock(
        gcjLng: Double,
        gcjLat: Double,
        isCurrentlyTempLocked: Boolean,
    ): SevenMaResult<String> = withSharedKey { s, sharedKey ->
        val currentOrder = _overviewState.value.authority?.order
            ?: return@withSharedKey SevenMaResult.Error("当前订单不存在，请刷新")
        if (_overviewState.value.authority?.isRiding != true) {
            return@withSharedKey SevenMaResult.Error("当前行程不在骑行中，请刷新")
        }
        if (currentOrder.temporaryLock == 1) {
            wsClient.openCar(
                sharedKey = sharedKey,
                deviceId = s.deviceId,
                gcjLng = gcjLng,
                gcjLat = gcjLat,
                actionType = 1,
            )
        } else {
            wsClient.closeCar(
                sharedKey = sharedKey,
                deviceId = s.deviceId,
                gcjLng = gcjLng,
                gcjLat = gcjLat,
                actionType = 1,
            )
        }
    }

    suspend fun toggleHelmetLock(carNumber: String, open: Boolean = true): SevenMaResult<String> =
        withSession { s -> apiClient.toggleHelmetLock(s.token, s.userId, s.deviceId, carNumber, open) }

    suspend fun ringCarVoice(carNumber: String): SevenMaResult<String> =
        withSession { s -> apiClient.ringCarVoice(s.token, s.userId, s.deviceId, carNumber) }

    suspend fun payOrder(
        paymentId: Int,
        orderId: Long,
        orderType: Int,
        createdAt: String,
    ): SevenMaResult<SevenMaPayResult> =
        withSession { s ->
            apiClient.payOrder(
                token = s.token,
                userId = s.userId,
                deviceId = s.deviceId,
                paymentId = paymentId,
                orderId = orderId,
                orderType = orderType,
                createdAt = createdAt,
            )
        }

    // ───────────────────────────── Session Guard ─────────────────────────────

    private suspend fun queryOrderState(): SevenMaResult<SevenMaCarAuthority> =
        withSharedKey { s, key -> wsClient.getOrderState(key, s.deviceId) }

    private suspend fun <T> withSharedKey(
        block: suspend (PersistedSession, SevenMaSharedKey) -> SevenMaResult<T>,
    ): SevenMaResult<T> = wsMutex.withLock {
        withSession { s ->
            if (!realtimeEnabled) return@withSession SevenMaResult.Error("页面已暂停，请返回后刷新")
            val reusableKey = wsClient.reusableSharedKey()
            val keyResult = reusableKey?.let { SevenMaResult.Success(it) }
                ?: apiClient.getSharedKey(s.token, s.userId, s.deviceId)
            when (val keyRes = keyResult) {
                is SevenMaResult.Success -> if (realtimeEnabled && !_overviewState.value.verificationRequired && cachedSession?.token == s.token) {
                    block(s, keyRes.data)
                } else SevenMaResult.Error("实时操作已暂停，请先验证或刷新")
                is SevenMaResult.SessionKicked -> keyRes
                is SevenMaResult.Error -> keyRes
            }
        }
    }

    private suspend fun <T> withSession(
        block: suspend (PersistedSession) -> SevenMaResult<T>,
    ): SevenMaResult<T> {
        ensureLoaded()
        val session = cachedSession ?: return SevenMaResult.Error("请先登录 7MA 账号")
        if (_overviewState.value.verificationRequired) {
            return SevenMaResult.Error("请先完成人工验证，再刷新订单状态", 40301)
        }
        val result = block(session)
        if (cachedSession?.token != session.token) return SevenMaResult.Error("会话已切换，请刷新")
        if (result is SevenMaResult.Error && result.code == 40301) recordVerification(result)
        if (result is SevenMaResult.SessionKicked) {
            handleSessionKicked(result.message)
        }
        return result
    }

    private fun recordVerification(error: SevenMaResult.Error) {
        wsClient.disconnect()
        _overviewState.update {
            it.copy(
                verificationRequired = true,
                verificationLoginKey = error.verificationLoginKey ?: it.verificationLoginKey,
                authorityStale = true,
                errorMessage = error.message,
            )
        }
    }

    fun invalidateAuthority() {
        _overviewState.update { it.copy(authorityStale = true) }
    }

    suspend fun refreshAfterVerification() {
        _overviewState.update {
            it.copy(verificationRequired = false, verificationLoginKey = null, authorityStale = true)
        }
        refreshOverview(force = true)
    }

    private suspend fun handleSessionKicked(message: String) {
        wsClient.disconnect()
        AppLog.w(TAG, "7MA 会话已失效: $message")
        sessionStore.delete()
        cachedSession = null
        _authState.value = SevenMaAuthState.SessionKicked(message)
    }

    private data class OverviewBatch(
        val user: SevenMaResult<SevenMaUserProfile>,
        val credit: SevenMaResult<Int>,
        val authority: SevenMaResult<SevenMaCarAuthority>,
        val cards: SevenMaResult<List<SevenMaRidingCard>>,
    )
}
