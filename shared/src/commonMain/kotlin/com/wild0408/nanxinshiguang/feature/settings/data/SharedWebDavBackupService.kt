package com.wild0408.nanxinshiguang.feature.settings.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.storage.SecureVault
import com.wild0408.nanxinshiguang.feature.schedule.data.CourseImportExport
import com.wild0408.nanxinshiguang.feature.schedule.data.MultiplatformScheduleRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.concurrent.Volatile
import kotlin.time.Clock

private const val WEBDAV_CONFIG_FILE = "webdav_config_kmp_v1.enc"
private const val WEBDAV_BACKUP_DIR = "Backup"
private const val WEBDAV_MODULE_COURSE = "course"

@Serializable
internal data class SharedBackupMeta(
    val backupTimestamp: Long,
    val appVersionCode: Int,
    val appVersionName: String,
    val modules: List<SharedBackupModuleInfo>,
)

@Serializable
internal data class SharedBackupModuleInfo(
    val key: String,
    val schemaVersion: Int,
)

@Serializable
private data class PersistedWebDavConfig(
    val baseUrl: String,
    val username: String,
    val password: String,
    val rootPath: String,
)

@Serializable
private data class EncryptedWebDavRecord(
    val encryptedData: String,
    val iv: String,
)

/**
 * 跨平台 WebDAV 云端备份与恢复服务（Desktop / iOS / HarmonyOS 共用）。
 *
 * - WebDAV 账号与密码使用 [SecureVault] 加密落盘，不在磁盘保存明文密码；
 * - 远端目录结构与 Android `BackupViewModel` 保持 100% 一致（`Backup/meta.json` + `Backup/course.cbor`），
 *   四端备份文件可互相恢复。
 */
class SharedWebDavBackupService(
    private val filesDir: Path,
    private val cacheDir: Path,
    private val secureVault: SecureVault,
    private val scheduleRepository: MultiplatformScheduleRepository,
    private val dispatchers: AppDispatchers = DefaultAppDispatchers,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val mutex = Mutex()

    @Volatile
    private var loaded = false

    private val _config = MutableStateFlow<WebDavConfig?>(null)
    val config: StateFlow<WebDavConfig?> = _config.asStateFlow()

    private val configPath: Path
        get() = filesDir / WEBDAV_CONFIG_FILE

    suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            _config.value = withContext(dispatchers.io) { readConfigOrNull() }
            loaded = true
        }
    }

    suspend fun testAndSave(
        baseUrl: String,
        username: String,
        password: String,
        rootPath: String,
    ): Result<WebDavConfig> {
        ensureLoaded()
        val trimmedUrl = baseUrl.trim()
        val trimmedUser = username.trim()
        val resolvedPassword = password.trim().ifEmpty { _config.value?.password.orEmpty() }
        val cleanRoot = rootPath.trim().removeSuffix("/").ifBlank { "ShiguangSchedule" }
        if (trimmedUrl.isBlank()) {
            return Result.failure(IllegalArgumentException("请输入 WebDAV 服务器地址"))
        }
        if (resolvedPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("请输入 WebDAV 密码或应用密码"))
        }
        val candidate = WebDavConfig(
            baseUrl = trimmedUrl,
            username = trimmedUser,
            password = resolvedPassword,
            rootPath = cleanRoot,
        )
        val ok = withContext(dispatchers.io) {
            val client = WebDavClient(candidate)
            try {
                client.ensureRootDirectoryExists()
            } finally {
                client.close()
            }
        }
        if (!ok) {
            return Result.failure(IllegalStateException("无法连接到 WebDAV 服务器，请检查地址与账号密码"))
        }
        mutex.withLock {
            withContext(dispatchers.io) { writeConfig(candidate) }
            _config.value = candidate
        }
        return Result.success(candidate)
    }

    suspend fun disconnect() {
        ensureLoaded()
        mutex.withLock {
            withContext(dispatchers.io) {
                runCatching { FileSystem.SYSTEM.delete(configPath) }
            }
            _config.value = null
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun backupToWebDav(
        appVersionCode: Int,
        appVersionName: String,
    ): Result<Int> {
        ensureLoaded()
        val cfg = _config.value ?: return Result.failure(IllegalStateException("请先配置并测试 WebDAV 连接"))
        val envelope = scheduleRepository.exportAllTablesBackupEnvelope()
            ?: return Result.failure(IllegalStateException("当前没有可备份的课表数据"))

        val courseBytes = CourseImportExport.cbor.encodeToByteArray(
            CourseImportExport.TotalAppBackupEnvelope.serializer(),
            envelope,
        )
        val meta = SharedBackupMeta(
            backupTimestamp = Clock.System.now().toEpochMilliseconds(),
            appVersionCode = appVersionCode,
            appVersionName = appVersionName,
            modules = listOf(
                SharedBackupModuleInfo(
                    key = WEBDAV_MODULE_COURSE,
                    schemaVersion = CourseImportExport.COURSE_SCHEMA_VERSION,
                ),
            ),
        )
        val metaJson = json.encodeToString(SharedBackupMeta.serializer(), meta)

        return withContext(dispatchers.io) {
            val workDir = cacheDir / "webdav_tmp"
            FileSystem.SYSTEM.createDirectories(workDir)
            val metaFile = workDir / "meta.json"
            val courseFile = workDir / "$WEBDAV_MODULE_COURSE.cbor"
            val client = WebDavClient(cfg)
            try {
                FileSystem.SYSTEM.write(metaFile) { writeUtf8(metaJson) }
                FileSystem.SYSTEM.write(courseFile) { write(courseBytes) }
                if (!client.uploadFile(metaFile, "$WEBDAV_BACKUP_DIR/meta.json")) {
                    return@withContext Result.failure(IllegalStateException("上传备份元数据失败"))
                }
                if (!client.uploadFile(courseFile, "$WEBDAV_BACKUP_DIR/$WEBDAV_MODULE_COURSE.cbor")) {
                    return@withContext Result.failure(IllegalStateException("上传课表数据失败"))
                }
                Result.success(envelope.allTables.size)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                client.close()
                runCatching { FileSystem.SYSTEM.delete(metaFile) }
                runCatching { FileSystem.SYSTEM.delete(courseFile) }
            }
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    suspend fun restoreFromWebDav(): Result<Int> {
        ensureLoaded()
        val cfg = _config.value ?: return Result.failure(IllegalStateException("请先配置并测试 WebDAV 连接"))

        val courseBytesResult = withContext(dispatchers.io) {
            val workDir = cacheDir / "webdav_tmp"
            FileSystem.SYSTEM.createDirectories(workDir)
            val metaFile = workDir / "meta_restore.json"
            val courseFile = workDir / "${WEBDAV_MODULE_COURSE}_restore.cbor"
            val client = WebDavClient(cfg)
            try {
                if (!client.downloadFile("$WEBDAV_BACKUP_DIR/meta.json", metaFile)) {
                    return@withContext Result.failure<ByteArray>(IllegalStateException("云端未找到有效备份元数据"))
                }
                val metaText = FileSystem.SYSTEM.read(metaFile) { readUtf8() }
                val meta = json.decodeFromString(SharedBackupMeta.serializer(), metaText)
                val courseInfo = meta.modules.firstOrNull { it.key == WEBDAV_MODULE_COURSE }
                    ?: return@withContext Result.failure(IllegalStateException("云端备份不包含课表模块"))
                if (courseInfo.schemaVersion > CourseImportExport.COURSE_SCHEMA_VERSION) {
                    return@withContext Result.failure(IllegalStateException("云端备份版本高于当前应用，请先升级应用"))
                }
                if (!client.downloadFile("$WEBDAV_BACKUP_DIR/$WEBDAV_MODULE_COURSE.cbor", courseFile)) {
                    return@withContext Result.failure(IllegalStateException("下载云端课表数据失败"))
                }
                val bytes = FileSystem.SYSTEM.read(courseFile) { readByteArray() }
                Result.success(bytes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                client.close()
                runCatching { FileSystem.SYSTEM.delete(metaFile) }
                runCatching { FileSystem.SYSTEM.delete(courseFile) }
            }
        }

        val bytes = courseBytesResult.getOrElse { return Result.failure(it) }
        return try {
            val envelope = CourseImportExport.cbor.decodeFromByteArray(
                CourseImportExport.TotalAppBackupEnvelope.serializer(),
                bytes,
            )
            scheduleRepository.restoreAllTablesBackupEnvelope(envelope)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("解析云端备份失败：${e.message ?: "格式异常"}", e))
        }
    }

    private fun readConfigOrNull(): WebDavConfig? {
        if (!FileSystem.SYSTEM.exists(configPath)) return null
        return runCatching {
            val raw = FileSystem.SYSTEM.read(configPath) { readUtf8() }
            val record = json.decodeFromString(EncryptedWebDavRecord.serializer(), raw)
            val plain = secureVault.decrypt(record.encryptedData, record.iv) ?: return null
            val persisted = json.decodeFromString(PersistedWebDavConfig.serializer(), plain)
            WebDavConfig(
                baseUrl = persisted.baseUrl,
                username = persisted.username,
                password = persisted.password,
                rootPath = persisted.rootPath,
            )
        }.getOrNull()
    }

    private fun writeConfig(config: WebDavConfig) {
        configPath.parent?.let { FileSystem.SYSTEM.createDirectories(it) }
        val payload = json.encodeToString(
            PersistedWebDavConfig.serializer(),
            PersistedWebDavConfig(
                baseUrl = config.baseUrl,
                username = config.username,
                password = config.password,
                rootPath = config.rootPath,
            ),
        )
        val encrypted = secureVault.encrypt(payload)
            ?: error("WebDAV 凭据加密失败")
        val recordJson = json.encodeToString(
            EncryptedWebDavRecord.serializer(),
            EncryptedWebDavRecord(
                encryptedData = encrypted.encryptedData,
                iv = encrypted.iv,
            ),
        )
        FileSystem.SYSTEM.write(configPath) { writeUtf8(recordJson) }
    }
}
