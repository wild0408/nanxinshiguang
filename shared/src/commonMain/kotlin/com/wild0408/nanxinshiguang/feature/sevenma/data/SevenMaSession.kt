package com.wild0408.nanxinshiguang.feature.sevenma.data

import com.wild0408.nanxinshiguang.core.platform.DeviceProfileProvider
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.storage.SecureVault
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.Path

@Serializable
internal data class SevenMaCredentials(val login: SevenMaLoginPayload, val deviceId: String) {
    fun identity() = SevenMaAuthState.LoggedIn(
        login.userId, login.phone, login.nickname, login.schoolName,
    )
}

@Serializable
private data class SevenMaEnvelope(val encrypted: String, val iv: String)

internal class SevenMaCredentialStore(filesDir: Path, private val vault: SecureVault) {
    private val file = JsonFileStore(filesDir / "sevenma_session_kmp_v1.json", SevenMaEnvelope.serializer())

    suspend fun read(): SevenMaCredentials? = withContext(platformIoDispatcher) {
        val value = file.readOrNull() ?: return@withContext null
        runCatching {
            val raw = vault.decrypt(value.encrypted, value.iv) ?: return@runCatching null
            Json.decodeFromString(SevenMaCredentials.serializer(), raw).takeIf {
                it.login.token.isNotBlank() && it.deviceId.isNotBlank()
            }
        }.getOrNull()
    }

    suspend fun save(value: SevenMaCredentials) = withContext(platformIoDispatcher) {
        val raw = Json.encodeToString(SevenMaCredentials.serializer(), value)
        val encoded = checkNotNull(vault.encrypt(raw))
        file.write(SevenMaEnvelope(encoded.encryptedData, encoded.iv))
    }

    suspend fun delete() = file.delete()
}

class SevenMaSession(
    private val client: SevenMaApiClient,
    filesDir: Path,
    vault: SecureVault,
) {
    private val store = SevenMaCredentialStore(filesDir, vault)
    private val lock = Mutex()
    private val refreshLock = Mutex()
    private val identity = MutableStateFlow<SevenMaAuthState>(SevenMaAuthState.LoggedOut)
    private val state = MutableStateFlow(SevenMaOverviewState())
    val auth = identity.asStateFlow()
    val overview = state.asStateFlow()
    private var loaded = false
    private var current: SevenMaCredentials? = null
    private val device by lazy { DeviceProfileProvider.current().model.ifBlank { "Desktop" } }

    suspend fun load() = lock.withLock {
        if (!loaded) {
            current = store.read()
            identity.value = current?.identity() ?: SevenMaAuthState.LoggedOut
            loaded = true
        }
    }

    suspend fun captcha() = request { client.generateCaptcha(device) }

    suspend fun sendSms(
        phone: String,
        challenge: SevenMaCaptchaChallenge,
        points: List<SevenMaCaptchaPoint> = emptyList(),
        duration: Long = 0,
    ): SevenMaResult<String> = request {
        val key = if (challenge.skipCaptcha) "" else {
            if (points.isEmpty()) return@request SevenMaResult.Error("请先完成验证")
            when (val result = client.verifyCaptcha(device, challenge.token, points, duration)) {
                is SevenMaResult.Error -> return@request result
                is SevenMaResult.SessionKicked -> return@request result
                is SevenMaResult.Success -> result.data
            }
        }
        client.sendSms(device, phone, key)
    }

    suspend fun login(phone: String, code: String): SevenMaResult<Unit> {
        load()
        return when (val result = request { client.loginWithSms(device, phone, code) }) {
            is SevenMaResult.Error -> result
            is SevenMaResult.SessionKicked -> result
            is SevenMaResult.Success -> {
                if (result.data.token.isBlank()) return SevenMaResult.Error("7MA 未返回登录令牌")
                val masked = SevenMaSigner.maskPhone(result.data.phone.ifBlank { phone })
                val session = SevenMaCredentials(result.data.copy(phone = masked), device)
                lock.withLock {
                    withContext(NonCancellable) {
                        try {
                            store.save(session)
                            current = session
                            state.value = SevenMaOverviewState()
                            identity.value = session.identity()
                            SevenMaResult.Success(Unit)
                        } catch (_: Exception) {
                            SevenMaResult.Error("无法安全保存 7MA 登录信息")
                        }
                    }
                }
            }
        }
    }

    suspend fun logout() = lock.withLock { clear(SevenMaAuthState.LoggedOut) }

    private suspend fun clear(next: SevenMaAuthState) = withContext(NonCancellable) {
        loaded = true
        current = null
        state.value = SevenMaOverviewState()
        identity.value = next
        store.delete()
    }

    private suspend fun <T> request(operation: suspend () -> SevenMaResult<T>): SevenMaResult<T> =
        try {
            operation()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            SevenMaResult.Error("无法读取 7MA 数据，请重试")
        }

    // 只在发起请求时的会话仍有效时发布结果。避免退出登录后旧响应覆盖新账户。
    private suspend fun <T> query(
        session: SevenMaCredentials,
        call: suspend (String, Long, String) -> SevenMaResult<T>,
    ): SevenMaResult<T> {
        val res = request { call(session.login.token, session.login.userId, session.deviceId) }
        return lock.withLock {
            if (current !== session) return@withLock SevenMaResult.Error("登录状态已变更")
            if (res is SevenMaResult.SessionKicked) clear(SevenMaAuthState.SessionKicked(res.message))
            if (res is SevenMaResult.Error && res.code == 40301) {
                state.value = state.value.copy(
                    authorityStale = true,
                    verificationRequired = true,
                    verificationLoginKey = res.verificationLoginKey ?: state.value.verificationLoginKey,
                    errorMessage = res.message,
                )
            }
            res
        }
    }

    fun verificationUrl(): String? = state.value.verificationLoginKey?.takeIf { it.isNotBlank() }?.let {
        "https://h5.7mate.cn/40301/40301.html?loginKey=" + it.encodeURLParameter()
    }

    suspend fun refresh(force: Boolean = false) {
        load()
        refreshLock.withLock {
            val session = lock.withLock {
                val snapshot = state.value
                if (!force && (snapshot.verificationRequired ||
                    (snapshot.lastUpdatedMs > 0 && currentTimeMillis() - snapshot.lastUpdatedMs in 0L..59_999L))
                ) return
                val active = current ?: return
                state.value = snapshot.copy(
                    isLoading = true, errorMessage = null, verificationRequired = false, verificationLoginKey = null,
                )
                active
            }
            try {
                coroutineScope {
                    launch { orders(session, null, false) }
                    val user = async { query(session, client::getUser) }
                    val credit = async { query(session, client::getCreditScores) }
                    val cards = async { query(session, client::getMyCards) }
                    val authority = async { query(session, client::getCarAuthority) }
                    val userResult = user.await()
                    val creditResult = credit.await()
                    val cardsResult = cards.await()
                    val authorityResult = authority.await()
                    val permission = (authorityResult as? SevenMaResult.Success)?.data
                    val cycling = if (permission?.isRiding == true && permission.order == null) {
                        query(session, client::getCyclingOrder)
                    } else null
                    val failure = listOf(userResult, authorityResult, cycling, cardsResult, creditResult)
                        .filterIsInstance<SevenMaResult.Error>().firstOrNull()
                    lock.withLock {
                        if (current !== session || state.value.verificationRequired) return@coroutineScope
                        val old = state.value
                        val profile = (userResult as? SevenMaResult.Success)?.data ?: old.profile
                        val score = (creditResult as? SevenMaResult.Success)?.data
                        val activeOrder = (cycling as? SevenMaResult.Success)?.data
                        state.value = old.copy(
                            profile = if (score == null) profile else profile?.copy(creditScore = score),
                            cards = (cardsResult as? SevenMaResult.Success)?.data ?: old.cards,
                            authority = if (activeOrder != null) permission?.copy(order = activeOrder) else permission,
                            authorityStale = permission == null || cycling is SevenMaResult.Error,
                            errorMessage = failure?.message,
                            lastUpdatedMs = if (failure == null) currentTimeMillis() else 0L,
                        )
                    }
                }
            } finally {
                withContext(NonCancellable) {
                    lock.withLock {
                        if (current === session) state.value = state.value.copy(isLoading = false)
                    }
                }
            }
        }
    }

    suspend fun selectOrderType(type: Int) { orders(lock.withLock { current } ?: return, type, false) }
    suspend fun moreOrders() { orders(lock.withLock { current } ?: return, null, true) }

    private suspend fun orders(session: SevenMaCredentials, type: Int?, more: Boolean) {
        val start = lock.withLock {
            val old = state.value
            if (current !== session || (more && (!old.ordersHasMore || old.isLoadingOrders))) return
            val selected = if (type == null) old else old.beginOrderTypeLoad(type)
            selected.copy(
                ordersRequestId = old.ordersRequestId + 1, isLoadingOrders = true, ordersErrorMessage = null,
            ).also { state.value = it }
        }
        val kind = start.selectedOrderType
        val page = if (more) start.ordersPage + 1 else 1
        var outcome: SevenMaResult<SevenMaOrderPage>? = null
        try {
            outcome = query(session) { token, id, deviceId ->
                client.getOrdersPage(token, id, deviceId, kind, page)
            }
        } finally {
            withContext(NonCancellable) {
                lock.withLock {
                    val active = state.value
                    if (current === session && active.ordersRequestId == start.ordersRequestId) {
                        state.value = when (val result = outcome) {
                            is SevenMaResult.Success -> active.applyOrderPage(kind, result.data, more)
                            is SevenMaResult.Error -> active.failOrderPage(kind, result.message)
                            else -> active.copy(isLoadingOrders = false)
                        }
                    }
                }
            }
        }
    }

    suspend fun detail(input: String): SevenMaResult<SevenMaCarDetail> {
        val number = SevenMaSigner.extractCarNumber(input) ?: return SevenMaResult.Error("请输入 6–12 位车号或二维码链接")
        val session = lock.withLock { current } ?: return SevenMaResult.Error("请先登录 7MA")
        return query(session) { token, id, deviceId -> client.getCarDetail(token, id, deviceId, number) }
    }

    suspend fun nearby(lng: Double, lat: Double): SevenMaResult<List<SevenMaSurroundingCar>> {
        val session = lock.withLock { current } ?: return SevenMaResult.Error("请先登录 7MA")
        return query(session) { token, id, deviceId -> client.getSurroundingCars(token, id, deviceId, lng, lat) }
    }
}
