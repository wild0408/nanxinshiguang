package com.wild0408.nanxinshiguang.feature.pocketuni.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.storage.SecureCrypto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

private const val TAG = "PocketUniRepository"

/**
 * PocketUni（第二课堂）本地加密凭据、缓存摘要与自动续期会话仓库。
 * 与学校统一认证（PortalCredentialRepository）完全隔离。
 */
@Single
class PocketUniRepository(
    @Named("PocketUniAuth") private val dataStore: DataStore<Preferences>,
    private val secureCrypto: SecureCrypto,
    private val client: PocketUniClient,
) {
    private object Keys {
        val credsCipher = stringPreferencesKey("pu_creds_ciphertext")
        val credsIv = stringPreferencesKey("pu_creds_iv")
        val profileCipher = stringPreferencesKey("pu_profile_ciphertext")
        val profileIv = stringPreferencesKey("pu_profile_iv")
        val creditCipher = stringPreferencesKey("pu_credit_ciphertext")
        val creditIv = stringPreferencesKey("pu_credit_iv")
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val loadMutex = Mutex()
    private val refreshMutex = Mutex()

    @Volatile
    private var loaded = false

    @Volatile
    private var cachedCredentials: PocketUniCredentials? = null

    private val _authState = MutableStateFlow<PocketUniAuthState>(PocketUniAuthState.Loading)
    val authState: StateFlow<PocketUniAuthState> = _authState.asStateFlow()

    private val _profile = MutableStateFlow<PocketUniUserProfile?>(null)
    val profile: StateFlow<PocketUniUserProfile?> = _profile.asStateFlow()

    private val _creditSummary = MutableStateFlow<PocketUniCreditSummary?>(null)
    val creditSummary: StateFlow<PocketUniCreditSummary?> = _creditSummary.asStateFlow()

    suspend fun ensureLoaded() {
        if (loaded) return
        loadMutex.withLock {
            if (loaded) return
            loadInternal()
            loaded = true
        }
    }

    private suspend fun loadInternal() {
        val prefs = dataStore.data.first()
        val cipher = prefs[Keys.credsCipher]
        val iv = prefs[Keys.credsIv]
        if (cipher.isNullOrBlank() || iv.isNullOrBlank()) {
            cachedCredentials = null
            _profile.value = null
            _creditSummary.value = null
            _authState.value = PocketUniAuthState.LoggedOut
            return
        }
        val decoded = secureCrypto.decrypt(cipher, iv)
        if (decoded.isNullOrBlank()) {
            cachedCredentials = null
            _profile.value = null
            _creditSummary.value = null
            _authState.value = PocketUniAuthState.Invalid("PU 登录凭据无法解密，请重新登录")
            return
        }
        val creds = runCatching { json.decodeFromString<PocketUniCredentials>(decoded) }.getOrNull()
        if (creds == null || creds.token.isBlank()) {
            cachedCredentials = null
            _authState.value = PocketUniAuthState.Invalid("PU 登录凭据格式异常，请重新登录")
            return
        }
        cachedCredentials = creds
        _authState.value = PocketUniAuthState.LoggedIn(
            username = creds.username,
            sid = creds.sid,
            hasPassword = creds.password.isNotBlank(),
        )

        _profile.value = decryptJson<PocketUniUserProfile>(prefs[Keys.profileCipher], prefs[Keys.profileIv])
        _creditSummary.value = decryptJson<PocketUniCreditSummary>(prefs[Keys.creditCipher], prefs[Keys.creditIv])
    }

    private inline fun <reified T> decryptJson(cipher: String?, iv: String?): T? {
        if (cipher.isNullOrBlank() || iv.isNullOrBlank()) return null
        val raw = secureCrypto.decrypt(cipher, iv) ?: return null
        return runCatching { json.decodeFromString<T>(raw) }.getOrElse { error ->
            AppLog.w(TAG, "PU 缓存解析失败，已忽略旧缓存", error)
            null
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
            val profile = runCatching {
                client.fetchCurrentUser(result.token, result.sid)
            }.getOrNull()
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

    private suspend fun saveSession(
        credentials: PocketUniCredentials,
        initialProfile: PocketUniUserProfile? = null,
    ) {
        val encrypted = secureCrypto.encrypt(json.encodeToString(credentials))
            ?: error("PU 登录凭据保存失败")
        dataStore.edit { prefs ->
            prefs[Keys.credsCipher] = encrypted.encryptedData
            prefs[Keys.credsIv] = encrypted.iv
            if (initialProfile != null) {
                secureCrypto.encrypt(json.encodeToString(initialProfile))?.let { encProfile ->
                    prefs[Keys.profileCipher] = encProfile.encryptedData
                    prefs[Keys.profileIv] = encProfile.iv
                }
            }
        }
        cachedCredentials = credentials
        loaded = true
        if (initialProfile != null) {
            _profile.value = initialProfile
        }
        _authState.value = PocketUniAuthState.LoggedIn(
            username = credentials.username,
            sid = credentials.sid,
            hasPassword = credentials.password.isNotBlank(),
        )
    }

    suspend fun refreshProfileAndCredit(): Pair<PocketUniUserProfile, PocketUniCreditSummary> {
        return withValidSession { token, sid ->
            val user = client.fetchCurrentUser(token, sid)
            val credit = client.fetchCreditSummary(token, sid)
            persistProfileAndCredit(user, credit)
            user to credit
        }
    }

    private suspend fun persistProfileAndCredit(
        user: PocketUniUserProfile,
        credit: PocketUniCreditSummary,
    ) {
        val encUser = secureCrypto.encrypt(json.encodeToString(user))
        val encCredit = secureCrypto.encrypt(json.encodeToString(credit))
        dataStore.edit { prefs ->
            if (encUser != null) {
                prefs[Keys.profileCipher] = encUser.encryptedData
                prefs[Keys.profileIv] = encUser.iv
            }
            if (encCredit != null) {
                prefs[Keys.creditCipher] = encCredit.encryptedData
                prefs[Keys.creditIv] = encCredit.iv
            }
        }
        _profile.value = user
        _creditSummary.value = credit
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
        val current = cachedCredentials
        if (current != null && current.token.isNotBlank()) {
            client.logout(current.token, current.sid)
        }
        dataStore.edit { prefs ->
            prefs.remove(Keys.credsCipher)
            prefs.remove(Keys.credsIv)
            prefs.remove(Keys.profileCipher)
            prefs.remove(Keys.profileIv)
            prefs.remove(Keys.creditCipher)
            prefs.remove(Keys.creditIv)
        }
        cachedCredentials = null
        _profile.value = null
        _creditSummary.value = null
        _authState.value = PocketUniAuthState.LoggedOut
    }

    private suspend fun <T> withValidSession(
        block: suspend (token: String, sid: Long) -> T,
    ): T {
        ensureLoaded()
        val creds = cachedCredentials ?: throw PocketUniUnauthorizedException("请先登录 PU 口袋校园账号")
        return try {
            block(creds.token, creds.sid)
        } catch (unauthorized: PocketUniUnauthorizedException) {
            val refreshed = trySilentReLogin(creds)
            if (refreshed != null) {
                block(refreshed.token, refreshed.sid)
            } else {
                _authState.value = PocketUniAuthState.Invalid("PU 登录已过期，请重新登录")
                throw unauthorized
            }
        }
    }

    private suspend fun trySilentReLogin(stale: PocketUniCredentials): PocketUniCredentials? {
        if (stale.username.isBlank() || stale.password.isBlank()) return null
        return refreshMutex.withLock {
            val current = cachedCredentials
            if (current != null && current.token != stale.token && current.token.isNotBlank()) {
                return@withLock current
            }
            val result = runCatching {
                client.loginWithPassword(stale.username, stale.password, stale.sid)
            }.getOrNull()
            if (result is PocketUniLoginResult.Success) {
                val fresh = stale.copy(
                    token = result.token,
                    sid = result.sid,
                    deadline = result.deadline,
                )
                saveSession(fresh, initialProfile = result.user)
                fresh
            } else {
                null
            }
        }
    }
}
