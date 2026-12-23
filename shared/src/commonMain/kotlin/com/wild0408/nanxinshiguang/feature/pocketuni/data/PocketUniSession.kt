package com.wild0408.nanxinshiguang.feature.pocketuni.data

import com.wild0408.nanxinshiguang.core.platform.platformIoDispatcher
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.storage.SecureVault
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.Path

@Serializable
data class PocketUniCipher(val data: String, val iv: String)

@Serializable
data class PocketUniSnapshot(
    val credentials: PocketUniCipher,
    val profile: PocketUniCipher?,
    val credit: PocketUniCipher?,
)

interface PocketUniStore {
    suspend fun read(): PocketUniSnapshot?
    suspend fun write(snapshot: PocketUniSnapshot?)
}

private class FilePocketUniStore(filesDir: Path) : PocketUniStore {
    private val store = JsonFileStore.createForPath<PocketUniSnapshot>(filesDir / "pocketuni_v1.json")
    override suspend fun read() = store.readOrNull()
    override suspend fun write(snapshot: PocketUniSnapshot?) {
        if (snapshot == null) store.delete() else store.write(snapshot)
    }
}

/** 独立于统一门户的 PU 会话。持久化适配器只接触密文。 */
open class PocketUniSession(
    private val client: PocketUniClient,
    private val store: PocketUniStore,
    private val vault: SecureVault,
) {
    constructor(client: PocketUniClient, filesDir: Path, vault: SecureVault) :
        this(client, FilePocketUniStore(filesDir), vault)

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Mutex()
    private val refreshMutex = Mutex()
    private var current: PocketUniCredentials? = null
    private var generation = 0L
    private val _auth = MutableStateFlow<PocketUniAuthState>(PocketUniAuthState.Loading)
    private val _profile = MutableStateFlow<PocketUniUserProfile?>(null)
    private val _credit = MutableStateFlow<PocketUniCreditSummary?>(null)
    val auth = _auth.asStateFlow()
    val profile = _profile.asStateFlow()
    val credit = _credit.asStateFlow()

    private inline fun <reified T> encrypt(value: T): PocketUniCipher {
        val cipher = vault.encrypt(json.encodeToString(value)) ?: error("PU 数据加密失败")
        return PocketUniCipher(cipher.encryptedData, cipher.iv)
    }

    private inline fun <reified T> decrypt(cipher: PocketUniCipher?): T? {
        if (cipher == null) return null
        val raw = vault.decrypt(cipher.data, cipher.iv) ?: return null
        return runCatching { json.decodeFromString<T>(raw) }.getOrNull()
    }

    suspend fun load() = lock.withLock {
        if (_auth.value != PocketUniAuthState.Loading) return@withLock
        try {
            withContext(platformIoDispatcher) {
                val data = store.read()
                if (data == null) {
                    _auth.value = PocketUniAuthState.LoggedOut
                } else {
                    val creds = decrypt<PocketUniCredentials>(data.credentials)
                    require(creds != null && creds.token.isNotBlank())
                    publish(creds, decrypt(data.profile), decrypt(data.credit))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _auth.value = PocketUniAuthState.Invalid("PU 登录凭据读取失败，请重新登录")
        }
    }

    private fun publish(
        creds: PocketUniCredentials,
        user: PocketUniUserProfile?,
        summary: PocketUniCreditSummary?,
    ) {
        current = creds
        _profile.value = user
        _credit.value = summary
        _auth.value = PocketUniAuthState.LoggedIn(creds.username, creds.sid, creds.password.isNotBlank())
    }

    private suspend fun persistLocked(
        creds: PocketUniCredentials,
        user: PocketUniUserProfile?,
        summary: PocketUniCreditSummary?,
    ) {
        withContext(NonCancellable + platformIoDispatcher) {
            store.write(PocketUniSnapshot(encrypt(creds), user?.let { encrypt(it) }, summary?.let { encrypt(it) }))
            publish(creds, user, summary)
        }
    }

    internal suspend fun saveSession(credentials: PocketUniCredentials, initialProfile: PocketUniUserProfile?) {
        currentCoroutineContext().ensureActive()
        require(credentials.token.isNotBlank()) { "PU 未返回登录凭据" }
        lock.withLock {
            generation++
            persistLocked(credentials, initialProfile, null)
        }
    }

    suspend fun loginWithPassword(
        username: String,
        password: String,
        rememberPassword: Boolean = true,
        sid: Long = PocketUniConstants.NUIST_SID,
    ): PocketUniLoginResult {
        val result = client.loginWithPassword(username = username, password = password, sid = sid)
        if (result is PocketUniLoginResult.Success) {
            saveSession(
                PocketUniCredentials(
                    username = username.trim(),
                    password = if (rememberPassword) password else "",
                    sid = result.sid,
                    token = result.token,
                    deadline = result.deadline,
                    loginMethod = "password",
                ),
                initialProfile = result.user,
            )
        }
        return result
    }

    suspend fun sendSmsCode(phone: String) {
        client.sendSmsCode(phone)
    }

    suspend fun verifySmsLogin(
        username: String,
        password: String,
        phone: String,
        code: String,
        rememberPassword: Boolean = true,
        sid: Long = PocketUniConstants.NUIST_SID,
    ): PocketUniLoginResult {
        val result = client.verifySmsLogin(
            username = username,
            phone = phone,
            code = code,
            sid = sid,
        )
        if (result is PocketUniLoginResult.Success) {
            saveSession(
                PocketUniCredentials(
                    username = username.trim(),
                    password = if (rememberPassword) password else "",
                    sid = result.sid,
                    token = result.token,
                    deadline = result.deadline,
                    loginMethod = "password_sms",
                ),
                initialProfile = result.user,
            )
        }
        return result
    }

    suspend fun fetchQrCode(sid: Long = PocketUniConstants.NUIST_SID): PocketUniQrCode =
        client.fetchQrCode(sid)

    suspend fun pollQrLogin(qrcodeId: String): PocketUniQrPollResult {
        val result = client.pollQrLogin(qrcodeId)
        if (result is PocketUniQrPollResult.Confirmed) {
            val profile = client.fetchCurrentUser(result.token, result.sid)
            saveSession(
                PocketUniCredentials(
                    username = profile?.username.orEmpty(),
                    password = "",
                    sid = result.sid,
                    token = result.token,
                    deadline = result.deadline,
                    loginMethod = "qrcode",
                ),
                initialProfile = profile,
            )
        }
        return result
    }

    suspend fun refreshProfileAndCredit(): Pair<PocketUniUserProfile, PocketUniCreditSummary> =
        withValidSession { token, sid ->
            val user = client.fetchCurrentUser(token, sid)
            val summary = client.fetchCreditSummary(token, sid)
            lock.withLock {
                val creds = current
                if (creds != null && creds.token == token && creds.sid == sid) {
                    persistLocked(creds, user, summary)
                }
            }
            user to summary
        }

    suspend fun fetchCreditActivityCategories(): List<PocketUniCreditCategory> =
        withValidSession { token, sid -> client.fetchCreditActivityCategories(token, sid) }

    suspend fun fetchCreditActivityList(
        page: Int = 1,
        limit: Int = 15,
        name: String = "",
        categoryIds: List<Long> = emptyList(),
    ): PocketUniPageResult<PocketUniCreditActivityRecord> =
        withValidSession { token, sid ->
            client.fetchCreditActivityList(token, sid, page = page, limit = limit, name = name, categoryIds = categoryIds)
        }

    suspend fun fetchCreditApplyCategories(): List<PocketUniCreditCategory> =
        withValidSession { token, sid -> client.fetchCreditApplyCategories(token, sid) }

    suspend fun fetchCreditApplyList(
        page: Int = 1,
        limit: Int = 15,
        name: String = "",
        categoryIds: List<Long> = emptyList(),
    ): PocketUniPageResult<PocketUniCreditApplyRecord> =
        withValidSession { token, sid ->
            client.fetchCreditApplyList(token, sid, page = page, limit = limit, name = name, categoryIds = categoryIds)
        }

    suspend fun fetchActivityList(
        page: Int = 1,
        limit: Int = 12,
        sort: PocketUniActivitySort = PocketUniActivitySort.DEFAULT,
        title: String = "",
    ): PocketUniPageResult<PocketUniActivityItem> =
        withValidSession { token, sid ->
            client.fetchActivityList(token, sid, page = page, limit = limit, sort = sort, title = title)
        }

    suspend fun fetchMyActivities(
        type: PocketUniMyActivityType = PocketUniMyActivityType.APPROVED,
        page: Int = 1,
        limit: Int = 12,
    ): PocketUniPageResult<PocketUniActivityItem> =
        withValidSession { token, sid ->
            client.fetchMyActivities(token, sid, type = type, page = page, limit = limit)
        }

    suspend fun fetchActivityDetail(activityId: Long): PocketUniActivityDetail =
        withValidSession { token, sid ->
            client.fetchActivityDetail(token, sid, activityId = activityId)
        }

    suspend fun joinActivity(activityId: Long): String =
        withValidSession { token, sid ->
            client.joinActivity(token, sid, activityId = activityId)
        }

    suspend fun cancelJoinActivity(activityId: Long): String =
        withValidSession { token, sid ->
            client.cancelJoinActivity(token, sid, activityId = activityId)
        }

    suspend fun cancelApplyActivity(activityId: Long, reason: String): String =
        withValidSession { token, sid ->
            client.cancelApplyActivity(token, sid, activityId = activityId, reason = reason)
        }

    suspend fun logout() {
        val previous = lock.withLock {
            val creds = current
            clearLocked(PocketUniAuthState.LoggedOut)
            creds
        }
        if (previous != null) client.logout(previous.token, previous.sid)
    }

    private suspend fun clearLocked(state: PocketUniAuthState) {
        withContext(NonCancellable) {
            store.write(null)
            generation++
            current = null
            _profile.value = null
            _credit.value = null
            _auth.value = state
        }
    }

    private suspend fun <T> withValidSession(block: suspend (String, Long) -> T): T {
        load()
        val (creds, epoch) = lock.withLock {
            val active = current ?: throw PocketUniUnauthorizedException("请先登录 PU 口袋校园账号")
            active to generation
        }
        val result = try {
            block(creds.token, creds.sid)
        } catch (unauthorized: PocketUniUnauthorizedException) {
            val refreshed = renew(creds, epoch) ?: throw unauthorized
            try {
                block(refreshed.token, refreshed.sid)
            } catch (again: PocketUniUnauthorizedException) {
                lock.withLock { if (epoch == generation && current == refreshed) invalidateLocked() }
                throw again
            }
        }
        lock.withLock { if (epoch != generation) throw CancellationException("PU 账号已变更") }
        return result
    }

    private suspend fun invalidateLocked() {
        clearLocked(PocketUniAuthState.Invalid("PU 登录已过期，请重新登录"))
    }

    // 并发请求仅续期一次，旧请求不能在退出后恢复登录或使用另一个账号重放。
    private suspend fun renew(stale: PocketUniCredentials, epoch: Long): PocketUniCredentials? =
        refreshMutex.withLock {
            lock.withLock {
                if (epoch != generation) return null
                if (current != stale) return current
            }
            val result = if (stale.username.isBlank() || stale.password.isBlank()) null else {
                try {
                    client.loginWithPassword(stale.username, stale.password, stale.sid)
                } catch (_: PocketUniUnauthorizedException) {
                    null
                }
            }
            lock.withLock {
                if (epoch != generation) return null
                if (result is PocketUniLoginResult.Success && result.token.isNotBlank()) {
                    val fresh = stale.copy(token = result.token, sid = result.sid, deadline = result.deadline)
                    persistLocked(fresh, result.user ?: _profile.value, _credit.value)
                    fresh
                } else {
                    invalidateLocked()
                    null
                }
            }
        }
}
