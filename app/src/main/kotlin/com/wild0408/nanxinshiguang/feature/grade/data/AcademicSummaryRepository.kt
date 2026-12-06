package com.wild0408.nanxinshiguang.feature.grade.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.wild0408.nanxinshiguang.core.account.AccountScopedStore
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.storage.SecureCrypto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single

private const val TAG = "AcademicSummaryRepository"

interface AcademicSummaryRepository : AccountScopedStore {
    val summary: StateFlow<AcademicSummary?>
    suspend fun load()
    suspend fun save(value: AcademicSummary)
    suspend fun clear()
}

@Single
class DataStoreAcademicSummaryRepository(
    @Named("AcademicSummary") private val store: DataStore<Preferences>,
    private val secureCrypto: SecureCrypto,
) : AcademicSummaryRepository {
    override val storeName: String = "AcademicSummaryRepository"
    private val _summary = MutableStateFlow<AcademicSummary?>(null)
    override val summary: StateFlow<AcademicSummary?> = _summary.asStateFlow()
    private val encryptedKey = stringPreferencesKey("summary_ciphertext")
    private val ivKey = stringPreferencesKey("summary_iv")
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load() {
        val saved = store.data.first()
        _summary.value = saved[encryptedKey]?.let { ciphertext ->
            saved[ivKey]?.let { iv ->
                secureCrypto.decrypt(ciphertext, iv)?.let { plain ->
                    runCatching { json.decodeFromString<AcademicSummary>(plain) }.getOrElse { error ->
                        // 缓存损坏时以前会静默当成"没有缓存"；至少留下日志，便于区分存储损坏与真的没数据。
                        AppLog.w(TAG, "学业概览缓存解析失败，已按无缓存处理", error)
                        null
                    }
                }
            }
        }
    }

    override suspend fun save(value: AcademicSummary) {
        val encrypted = secureCrypto.encrypt(json.encodeToString(value))
            ?: error("学业概览缓存加密失败")
        store.edit {
            it[encryptedKey] = encrypted.encryptedData
            it[ivKey] = encrypted.iv
        }
        _summary.value = value
    }

    override suspend fun clear() {
        store.edit {
            it.remove(encryptedKey)
            it.remove(ivKey)
        }
        _summary.value = null
    }

    override suspend fun onAccountSwitched(previousAccountId: String?, newAccountId: String) {
        if (previousAccountId == newAccountId) return
        clear()
    }

    override suspend fun onAccountUnbound() {
        clear()
    }
}
