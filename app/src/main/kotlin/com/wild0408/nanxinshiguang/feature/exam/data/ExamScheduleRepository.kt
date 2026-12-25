package com.wild0408.nanxinshiguang.feature.exam.data

import com.wild0408.nanxinshiguang.core.account.AccountScopedStore
import com.wild0408.nanxinshiguang.feature.portal.data.ExamScheduleResult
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

private const val TAG = "ExamScheduleRepository"
private const val CACHE_FILE_NAME = "exam_schedule_cache.enc.json"

@Serializable
private data class EncryptedExamCacheEnvelope(
    val iv: String,
    val data: String,
)

@Serializable
private data class CachedExamPayload(
    val studentId: String,
    val snapshot: ExamScheduleSnapshot,
)

@Single
class ExamScheduleRepository(
    private val session: PortalSession,
    private val credentials: PortalCredentialRepository,
    private val secureCrypto: SecureCrypto,
    private val fileSystem: FileSystem,
    @Named("FilesDir") private val filesDir: Path,
) : AccountScopedStore {
    override val storeName: String = "ExamScheduleRepository"
    private val json = Json { ignoreUnknownKeys = true }
    private val _state = MutableStateFlow(ExamScheduleState())
    val state = _state.asStateFlow()
    private val _newExamCount = MutableStateFlow<Int?>(null)
    val newExamCount = _newExamCount.asStateFlow()
    private val mutex = Mutex()
    private var initialized = false
    private var account: String? = null
    private var legacyAccount: String? = null

    private val cachePath: Path get() = filesDir / CACHE_FILE_NAME

    fun consumeNewExamNotice() {
        _newExamCount.value = null
    }

    /** Restore only local data. Never hold up startup for a portal request. */
    suspend fun restoreScheduleCache() = mutex.withLock {
        val id = currentAccount()?.takeIf { it.isNotBlank() } ?: return@withLock
        if (initialized && account == id) return@withLock
        val cached = loadCache(id, legacyAccount) ?: return@withLock
        account = id
        initialized = true
        _state.value = ExamScheduleState(
            snapshot = cached,
            status = if (cached.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
        )
    }

    suspend fun initialize(studentId: String?, legacyStudentId: String? = null) = mutex.withLock() {
        if (initialized && account == studentId) return@withLock
        initialized = true
        account = studentId
        legacyAccount = legacyStudentId
        if (studentId.isNullOrBlank()) {
            _state.value = ExamScheduleState(status = ExamScheduleStatus.NotLoggedIn)
            return@withLock
        }
        try {
            val cached = loadCache(studentId, legacyAccount)
            if (cached != null) {
                _state.value = ExamScheduleState(
                    snapshot = cached,
                    loading = false,
                    status = if (cached.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
                )
            } else {
                _state.value = _state.value.copy(loading = true, error = null)
                refreshAccount(studentId)
            }
        } catch (e: CancellationException) {
            initialized = false
            throw e
        } catch (e: Exception) {
            AppLog.e(TAG, "initialize failed: ${e.message}", e)
            _state.value = ExamScheduleState(error = "考试安排读取失败", status = ExamScheduleStatus.Error)
        } finally {
            _state.value = _state.value.copy(loading = false)
        }
    }

    suspend fun refresh() = mutex.withLock {
        val studentId = currentAccount()
        if (studentId.isNullOrBlank()) {
            _state.value = ExamScheduleState(status = ExamScheduleStatus.NotLoggedIn)
            return@withLock
        }
        if (!initialized || account != studentId) {
            initialized = true
            account = studentId
            val cached = loadCache(studentId, legacyAccount)
            if (cached != null) {
                _state.value = ExamScheduleState(
                    snapshot = cached,
                    loading = false,
                    status = if (cached.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
                )
            } else {
                _state.value = ExamScheduleState()
            }
        }
        refreshAccount(studentId)
    }

    private suspend fun refreshAccount(studentId: String) {
        val prev = _state.value.snapshot
        _state.value = _state.value.copy(loading = true, error = null)
        when (val result = session.fetchExamSchedule()) {
            is ExamScheduleResult.Success -> {
                val remoteSnapshot = result.snapshot
                val shouldKeepCachedSnapshot =
                    prev != null &&
                        prev.exams.isNotEmpty() &&
                        remoteSnapshot.exams.isEmpty() &&
                        prev.semesterName == remoteSnapshot.semesterName
                if (shouldKeepCachedSnapshot) {
                    _state.value = _state.value.copy(
                        loading = false,
                        error = "暂未获取到最新考试安排，已保留本地缓存",
                        status = ExamScheduleStatus.Success,
                    )
                } else if (hasSameExamData(prev, remoteSnapshot)) {
                    _state.value = _state.value.copy(
                        loading = false,
                        error = null,
                        status = if (remoteSnapshot.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
                    )
                } else {
                    val newExamCount = prev?.let { previous ->
                        val previousIds = previous.exams.mapTo(hashSetOf()) { it.id }
                        remoteSnapshot.exams.count { it.id !in previousIds }
                    } ?: 0
                    if (newExamCount > 0) _newExamCount.value = newExamCount
                    saveCache(studentId, remoteSnapshot)
                    _state.value = ExamScheduleState(
                        snapshot = remoteSnapshot,
                        loading = false,
                        status = if (remoteSnapshot.exams.isEmpty()) ExamScheduleStatus.Empty else ExamScheduleStatus.Success,
                    )
                }
            }
            is ExamScheduleResult.NotLoggedIn -> {
                _state.value = ExamScheduleState(
                    snapshot = prev,
                    loading = false,
                    error = result.message,
                    status = if (prev != null) ExamScheduleStatus.Success else ExamScheduleStatus.NotLoggedIn,
                )
            }
            is ExamScheduleResult.NetworkError -> {
                _state.value = ExamScheduleState(
                    snapshot = prev,
                    loading = false,
                    error = result.message,
                    status = if (prev != null) ExamScheduleStatus.Success else ExamScheduleStatus.Error,
                )
            }
            is ExamScheduleResult.Error -> {
                _state.value = ExamScheduleState(
                    snapshot = prev,
                    loading = false,
                    error = result.message,
                    status = if (prev != null) ExamScheduleStatus.Success else ExamScheduleStatus.Error,
                )
            }
        }
    }

    private fun hasSameExamData(
        previous: ExamScheduleSnapshot?,
        remote: ExamScheduleSnapshot,
    ): Boolean {
        return previous != null &&
            previous.semesterCode == remote.semesterCode &&
            previous.semesterName == remote.semesterName &&
            previous.exams == remote.exams
    }

    private suspend fun currentAccount(): String? {
        credentials.load()
        val bundle = (credentials.state.value as? PortalBindingState.Bound)?.bundle
        legacyAccount = bundle?.userId
        return bundle?.studentId ?: bundle?.userId
    }

    private suspend fun loadCache(studentId: String, legacyStudentId: String?): ExamScheduleSnapshot? = withContext(Dispatchers.IO) {
        runCatching {
            if (!fileSystem.exists(cachePath)) return@runCatching null
            val raw = fileSystem.read(cachePath) { readUtf8() }
            val env = json.decodeFromString<EncryptedExamCacheEnvelope>(raw)
            val plain = secureCrypto.decrypt(env.data, env.iv) ?: return@runCatching null
            val payload = json.decodeFromString<CachedExamPayload>(plain)
            when {
                payload.studentId == studentId || payload.studentId == legacyStudentId -> payload.snapshot
                studentId.matches(Regex("\\d{6,20}")) && !payload.studentId.matches(Regex("\\d{6,20}")) -> {
                    AppLog.w(TAG, "loaded legacy exam cache after account rebind")
                    payload.snapshot
                }
                else -> {
                    AppLog.w(TAG, "exam cache account mismatch, cached data was kept on disk")
                    null
                }
            }
        }.getOrNull()
    }

    private suspend fun saveCache(studentId: String, snapshot: ExamScheduleSnapshot) = withContext(Dispatchers.IO) {
        runCatching {
            val plain = json.encodeToString(CachedExamPayload(studentId, snapshot))
            val encrypted = secureCrypto.encrypt(plain) ?: return@runCatching
            val raw = json.encodeToString(EncryptedExamCacheEnvelope(encrypted.iv, encrypted.encryptedData))
            fileSystem.write(cachePath) { writeUtf8(raw) }
        }.onFailure { AppLog.e(TAG, "saveCache failed: ${it.message}", it) }
    }

    override suspend fun onAccountSwitched(previousAccountId: String?, newAccountId: String) {
        if (previousAccountId == newAccountId) return
        mutex.withLock {
            initialized = false
            account = null
            legacyAccount = null
            _newExamCount.value = null
            _state.value = ExamScheduleState()
            deleteCacheFile()
        }
    }

    override suspend fun onAccountUnbound() {
        mutex.withLock {
            initialized = false
            account = null
            legacyAccount = null
            _newExamCount.value = null
            _state.value = ExamScheduleState(status = ExamScheduleStatus.NotLoggedIn)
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
