package com.wild0408.nanxinshiguang.feature.grade.data

import com.wild0408.nanxinshiguang.core.account.AccountScopedStore
import com.wild0408.nanxinshiguang.feature.portal.data.InnovationCreditResult
import com.wild0408.nanxinshiguang.feature.portal.data.PortalSession
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.storage.SecureCrypto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import com.wild0408.nanxinshiguang.feature.portal.data.PortalBindingState
import com.wild0408.nanxinshiguang.feature.portal.data.PortalCredentialRepository

private const val TAG = "InnovationCreditRepo"
private const val CACHE_FILE = "innovation_credit_cache.enc.json"

enum class InnovationCreditStatus { Idle, Loading, Success, Empty, NotLoggedIn, Error }

data class InnovationCreditState(
    val snapshot: InnovationCreditSnapshot? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val status: InnovationCreditStatus = InnovationCreditStatus.Idle,
)

@Serializable
private data class EncryptedInnovationEnvelope(val iv: String, val data: String)

@Serializable
private data class CachedInnovationPayload(val studentId: String, val snapshot: InnovationCreditSnapshot)

@Single
class InnovationCreditRepository(
    private val session: PortalSession,
    private val credentials: PortalCredentialRepository,
    private val secureCrypto: SecureCrypto,
    private val fileSystem: FileSystem,
    @Named("FilesDir") private val filesDir: Path,
) : AccountScopedStore {
    override val storeName: String = "InnovationCreditRepository"
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(InnovationCreditState())
    val state = _state.asStateFlow()
    private val mutex = Mutex()
    private var initialized = false
    private var account: String? = null
    private var legacyAccount: String? = null

    private val cachePath: Path get() = filesDir / CACHE_FILE

    suspend fun initialize(studentId: String?, legacyStudentId: String? = null) = mutex.withLock {
        if (initialized && account == studentId) return@withLock
        initialized = true
        account = studentId
        legacyAccount = legacyStudentId
        if (studentId.isNullOrBlank()) {
            _state.value = InnovationCreditState(status = InnovationCreditStatus.NotLoggedIn)
            return@withLock
        }
        _state.value = _state.value.copy(loading = true, error = null)
        try {
            val cached = loadCache(studentId, legacyAccount)
            if (cached != null) {
                _state.value = InnovationCreditState(
                    snapshot = cached,
                    loading = false,
                    status = if (cached.items.isEmpty() && cached.totalScore == "0") {
                        InnovationCreditStatus.Empty
                    } else {
                        InnovationCreditStatus.Success
                    },
                )
            } else {
                refreshAccount(studentId)
            }
        } catch (e: CancellationException) {
            initialized = false
            throw e
        } catch (e: Exception) {
            AppLog.e(TAG, "initialize failed: ${e.message}", e)
            _state.value = InnovationCreditState(error = "双创学分缓存读取失败", status = InnovationCreditStatus.Error)
        } finally {
            _state.value = _state.value.copy(loading = false)
        }
    }

    suspend fun refresh() {
        if (!mutex.tryLock()) return
        try {
            val studentId = currentAccount()
            if (studentId.isNullOrBlank()) {
                _state.value = InnovationCreditState(status = InnovationCreditStatus.NotLoggedIn)
                return
            }
            if (account != studentId) {
                account = studentId
                initialized = true
                _state.value = InnovationCreditState()
            }
            refreshAccount(studentId)
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun refreshAccount(studentId: String) {
        val prev = _state.value.snapshot
        _state.value = _state.value.copy(loading = true, error = null)
        when (val result = session.fetchInnovationCredit()) {
            is InnovationCreditResult.Success -> {
                saveCache(studentId, result.snapshot)
                _state.value = InnovationCreditState(
                    snapshot = result.snapshot,
                    loading = false,
                    status = if (result.snapshot.items.isEmpty() && result.snapshot.totalScore == "0") {
                        InnovationCreditStatus.Empty
                    } else {
                        InnovationCreditStatus.Success
                    },
                )
            }
            is InnovationCreditResult.NotLoggedIn -> {
                _state.value = InnovationCreditState(
                    snapshot = prev,
                    loading = false,
                    error = result.message,
                    status = if (prev != null) InnovationCreditStatus.Success else InnovationCreditStatus.NotLoggedIn,
                )
            }
            is InnovationCreditResult.NetworkError -> {
                _state.value = InnovationCreditState(
                    snapshot = prev,
                    loading = false,
                    error = result.message,
                    status = if (prev != null) InnovationCreditStatus.Success else InnovationCreditStatus.Error,
                )
            }
            is InnovationCreditResult.Error -> {
                _state.value = InnovationCreditState(
                    snapshot = prev,
                    loading = false,
                    error = result.message,
                    status = if (prev != null) InnovationCreditStatus.Success else InnovationCreditStatus.Error,
                )
            }
        }
    }

    private suspend fun currentAccount(): String? {
        credentials.load()
        val bundle = (credentials.state.value as? PortalBindingState.Bound)?.bundle
        legacyAccount = bundle?.userId
        return bundle?.studentId ?: bundle?.userId
    }

    private suspend fun loadCache(studentId: String, legacyStudentId: String?): InnovationCreditSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            if (!fileSystem.exists(cachePath)) return@runCatching null
            val raw = fileSystem.read(cachePath) { readUtf8() }
            val env = json.decodeFromString<EncryptedInnovationEnvelope>(raw)
            val plain = secureCrypto.decrypt(env.data, env.iv) ?: return@runCatching null
            val payload = json.decodeFromString<CachedInnovationPayload>(plain)
            when {
                payload.studentId == studentId || payload.studentId == legacyStudentId -> payload.snapshot
                studentId.matches(Regex("\\d{6,20}")) && !payload.studentId.matches(Regex("\\d{6,20}")) -> {
                    AppLog.w(TAG, "loaded legacy innovation cache after account rebind")
                    payload.snapshot
                }
                else -> null
            }
        }.getOrNull()
    }

    private suspend fun saveCache(studentId: String, snapshot: InnovationCreditSnapshot) = withContext(Dispatchers.IO) {
        runCatching {
            val plain = json.encodeToString(CachedInnovationPayload(studentId, snapshot))
            val encrypted = secureCrypto.encrypt(plain) ?: return@runCatching
            val raw = json.encodeToString(EncryptedInnovationEnvelope(encrypted.iv, encrypted.encryptedData))
            fileSystem.write(cachePath) { writeUtf8(raw) }
        }.onFailure { AppLog.e(TAG, "saveCache failed: ${it.message}", it) }
    }

    override suspend fun onAccountSwitched(previousAccountId: String?, newAccountId: String) {
        if (previousAccountId == newAccountId) return
        mutex.withLock {
            initialized = false
            account = null
            legacyAccount = null
            _state.value = InnovationCreditState()
            deleteCacheFile()
        }
    }

    override suspend fun onAccountUnbound() {
        mutex.withLock {
            initialized = false
            account = null
            legacyAccount = null
            _state.value = InnovationCreditState(status = InnovationCreditStatus.NotLoggedIn)
        }
    }

    private suspend fun deleteCacheFile() = withContext(Dispatchers.IO) {
        runCatching {
            if (fileSystem.exists(cachePath)) {
                fileSystem.delete(cachePath, mustExist = false)
            }
        }.onFailure { AppLog.w(TAG, "deleteCacheFile failed: ${it.message}", it) }
    }
}
