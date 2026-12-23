package com.wild0408.nanxinshiguang.feature.portal.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.storage.SecureVault
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.Path

private const val PORTAL_REPO_TAG = "PortalCredentialRepository"
private const val PORTAL_CRED_FILE = "portal_credentials_kmp_v1.json"

sealed interface PortalBindingState {
    data object Loading : PortalBindingState
    data object Unbound : PortalBindingState
    data class Bound(val bundle: PortalPasskeyBundle) : PortalBindingState
    data class Invalid(val message: String) : PortalBindingState
    data class Error(val message: String) : PortalBindingState
}

/**
 * 解析绑定凭据对应的规范账号标识：优先使用解密后的学号，缺失时回退至原始 `userId`。
 */
fun PortalPasskeyBundle.resolvedAccountId(): String? =
    studentId?.trim()?.takeIf { it.isNotEmpty() }
        ?: userId.trim().takeIf { it.isNotEmpty() }

interface PortalCredentialRepository {
    val state: StateFlow<PortalBindingState>
    val profile: StateFlow<PortalUserProfile?>
    suspend fun load()
    suspend fun save(bundle: PortalPasskeyBundle)
    suspend fun saveProfile(profile: PortalUserProfile)
    suspend fun clear()
}

@Serializable
private data class EncryptedPortalCredentialsFile(
    val bundleCiphertext: String = "",
    val bundleIv: String = "",
    val profileCiphertext: String = "",
    val profileIv: String = "",
)

/**
 * 跨平台加密门户凭据仓库（Desktop / iOS / HarmonyOS 使用，基于 [SecureVault] + Okio [JsonFileStore] 落盘）。
 */
class FilePortalCredentialRepository(
    filesDir: Path,
    private val secureVault: SecureVault,
    dispatchers: AppDispatchers = DefaultAppDispatchers,
) : PortalCredentialRepository {

    private val json = Json { ignoreUnknownKeys = true }
    private val store = JsonFileStore.fromPath(
        path = filesDir / PORTAL_CRED_FILE,
        serializer = EncryptedPortalCredentialsFile.serializer(),
        dispatchers = dispatchers,
        logTag = PORTAL_REPO_TAG,
    )
    private val mutex = Mutex()

    private val _state = MutableStateFlow<PortalBindingState>(PortalBindingState.Loading)
    override val state: StateFlow<PortalBindingState> = _state.asStateFlow()

    private val _profile = MutableStateFlow<PortalUserProfile?>(null)
    override val profile: StateFlow<PortalUserProfile?> = _profile.asStateFlow()

    override suspend fun load() {
        mutex.withLock {
            val file = store.readOrNull()
            if (file == null || file.bundleCiphertext.isBlank() || file.bundleIv.isBlank()) {
                _profile.value = null
                _state.value = PortalBindingState.Unbound
                return
            }
            val decoded = secureVault.decrypt(file.bundleCiphertext, file.bundleIv)
            if (decoded.isNullOrBlank()) {
                _profile.value = null
                _state.value = PortalBindingState.Invalid("统一门户凭据无法解密，请重新绑定")
                return
            }
            _state.value = runCatching {
                PortalBindingState.Bound(json.decodeFromString<PortalPasskeyBundle>(decoded))
            }.getOrElse {
                PortalBindingState.Invalid("统一门户凭据格式异常，请重新绑定")
            }
            _profile.value = if (file.profileCiphertext.isNotBlank() && file.profileIv.isNotBlank()) {
                secureVault.decrypt(file.profileCiphertext, file.profileIv)?.let { plain ->
                    runCatching { json.decodeFromString<PortalUserProfile>(plain) }.getOrElse { err ->
                        AppLog.w(PORTAL_REPO_TAG, "门户资料缓存解析失败，已按无缓存处理", err)
                        null
                    }
                }
            } else {
                null
            }
        }
    }

    override suspend fun save(bundle: PortalPasskeyBundle) {
        mutex.withLock {
            val encrypted = secureVault.encrypt(json.encodeToString(bundle))
                ?: error("统一门户凭据保存失败")
            store.write(
                EncryptedPortalCredentialsFile(
                    bundleCiphertext = encrypted.encryptedData,
                    bundleIv = encrypted.iv,
                ),
            )
            _profile.value = null
            _state.value = PortalBindingState.Bound(bundle)
        }
    }

    override suspend fun saveProfile(profile: PortalUserProfile) {
        mutex.withLock {
            val existing = store.readOrNull() ?: return
            val encrypted = secureVault.encrypt(json.encodeToString(profile))
                ?: error("统一门户身份信息保存失败")
            store.write(
                existing.copy(
                    profileCiphertext = encrypted.encryptedData,
                    profileIv = encrypted.iv,
                ),
            )
            _profile.value = profile
        }
    }

    override suspend fun clear() {
        mutex.withLock {
            store.delete()
            _profile.value = null
            _state.value = PortalBindingState.Unbound
        }
    }
}
