package com.wild0408.nanxinshiguang.feature.settings.data

import com.wild0408.nanxinshiguang.BuildConfig
import com.wild0408.nanxinshiguang.core.common.AppCoroutineScope
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "UpdateCoordinator"

@Serializable
private data class CachedFoundUpdateDto(
    val versionName: String,
    val changelog: String,
    val targetUrl: String,
    val releasePageUrl: String,
    val isDirectDownload: Boolean,
    val source: String,
    val matchedAbi: String? = null,
    val assetSizeBytes: Long? = null,
    val assetFileName: String? = null,
    val expectedSha256: String? = null,
    val checksumAssetUrl: String? = null,
) {
    fun toFound(): UpdateStatus.Found = UpdateStatus.Found(
        versionName = versionName,
        changelog = changelog,
        targetUrl = targetUrl,
        releasePageUrl = releasePageUrl,
        isDirectDownload = isDirectDownload,
        source = UpdateSource.fromString(source),
        matchedAbi = matchedAbi,
        assetSizeBytes = assetSizeBytes,
        assetFileName = assetFileName,
        expectedSha256 = expectedSha256,
        checksumAssetUrl = checksumAssetUrl,
    )

    companion object {
        fun fromFound(found: UpdateStatus.Found): CachedFoundUpdateDto = CachedFoundUpdateDto(
            versionName = found.versionName,
            changelog = found.changelog,
            targetUrl = found.targetUrl,
            releasePageUrl = found.releasePageUrl,
            isDirectDownload = found.isDirectDownload,
            source = found.source.value,
            matchedAbi = found.matchedAbi,
            assetSizeBytes = found.assetSizeBytes,
            assetFileName = found.assetFileName,
            expectedSha256 = found.expectedSha256,
            checksumAssetUrl = found.checksumAssetUrl,
        )
    }
}

internal data class UpdatePrefsSnapshot(
    val source: UpdateSource,
    val autoCheckEnabled: Boolean,
    val lastAutoCheckAtMs: Long,
    val ignoredVersion: String,
    val lastPromptedVersion: String,
    val cachedFoundUpdateJson: String = "",
)

internal interface UpdatePrefsStore {
    suspend fun readSnapshot(): UpdatePrefsSnapshot
    suspend fun setSource(source: UpdateSource)
    suspend fun setAutoCheckEnabled(enabled: Boolean)
    suspend fun updateLastAutoCheckAtMs(timestampMs: Long)
    suspend fun setIgnoredVersion(versionName: String)
    suspend fun setLastPromptedVersion(versionName: String)
    suspend fun setCachedFoundUpdateJson(json: String)
}

internal class RepositoryUpdatePrefsStore(
    private val repository: AppSettingsRepository,
) : UpdatePrefsStore {
    override suspend fun readSnapshot(): UpdatePrefsSnapshot {
        val s = repository.getAppSettingsOnce()
        return UpdatePrefsSnapshot(
            source = s.updateSource,
            autoCheckEnabled = s.autoCheckUpdateEnabled,
            lastAutoCheckAtMs = s.lastAutoUpdateCheckAtMs,
            ignoredVersion = s.ignoredUpdateVersion,
            lastPromptedVersion = s.lastPromptedUpdateVersion,
            cachedFoundUpdateJson = s.cachedFoundUpdateJson,
        )
    }

    override suspend fun setSource(source: UpdateSource) = repository.setUpdateSource(source)
    override suspend fun setAutoCheckEnabled(enabled: Boolean) = repository.setAutoCheckUpdateEnabled(enabled)
    override suspend fun updateLastAutoCheckAtMs(timestampMs: Long) = repository.updateLastAutoUpdateCheckAtMs(timestampMs)
    override suspend fun setIgnoredVersion(versionName: String) = repository.setIgnoredUpdateVersion(versionName)
    override suspend fun setLastPromptedVersion(versionName: String) = repository.setLastPromptedUpdateVersion(versionName)
    override suspend fun setCachedFoundUpdateJson(json: String) = repository.setCachedFoundUpdateJson(json)
}

/**
 * 全局软件更新协调器（由 SharedModule 注册为全局单例）：
 * - 统一管理手动检查、启动静默自动检查、下载校验状态、全局弹窗触发与设置/底栏红点提醒；
 * - 冷启动即刻从 DataStore 恢复未忽略的新版本红点，跨重启不丢失；
 * - 启动网络检查默认每 24 小时最多成功执行一次，冷启动延迟 3 秒后后台静默运行，失败静默跳过；
 * - 发现新版本时：首次自动弹出更新面板，同时点亮红点提醒；关闭弹窗后保留红点直至升级或点击「忽略此版本」。
 */
class UpdateCoordinator internal constructor(
    private val prefsStore: UpdatePrefsStore,
    private val updateChecker: UpdateChecker,
    private val updateDownloader: UpdateDownloader,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val autoCheckDelayMs: Long = DEFAULT_AUTO_CHECK_DELAY_MS,
    private val autoCheckIntervalMs: Long = DEFAULT_AUTO_CHECK_INTERVAL_MS,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val autoCheckRunning = AtomicBoolean(false)
    private var downloadJob: Job? = null
    @Volatile
    private var sessionIgnoredVersion: String? = null

    private val _updateStatus = MutableStateFlow<UpdateStatus>(UpdateStatus.Idle)
    val updateStatus: StateFlow<UpdateStatus> = _updateStatus.asStateFlow()

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    /** 非空时在根容器弹出全局更新面板（启动自动发现新版本触发）。 */
    private val _autoPromptUpdate = MutableStateFlow<UpdateStatus.Found?>(null)
    val autoPromptUpdate: StateFlow<UpdateStatus.Found?> = _autoPromptUpdate.asStateFlow()

    /** 非空时在底栏「设置」与设置页「更多选项」显示红点/新版本提醒。 */
    private val _badgeUpdate = MutableStateFlow<UpdateStatus.Found?>(null)
    val badgeUpdate: StateFlow<UpdateStatus.Found?> = _badgeUpdate.asStateFlow()

    /**
     * 在 `MainActivity.onStart()` 中调用：
     * 1. 立即从本地缓存恢复未忽略的新版本红点（跨冷重启保持红点可见，无需等待网络）；
     * 2. 延迟 3 秒避开冷启动首帧渲染高峰，按 24 小时节流后台静默检查更新。
     */
    fun triggerAutoCheckIfDue(currentVersionName: String = BuildConfig.VERSION_NAME) {
        if (!autoCheckRunning.compareAndSet(false, true)) return
        scope.launch {
            try {
                restoreCachedBadgeInternal(currentVersionName)
                if (autoCheckDelayMs > 0L) delay(autoCheckDelayMs)
                runAutoCheckInternal(currentVersionName)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLog.d(TAG, "Auto update check skipped on exception: ${e.message}")
            } finally {
                autoCheckRunning.set(false)
            }
        }
    }

    internal suspend fun restoreCachedBadgeInternal(currentVersionName: String) {
        val prefs = prefsStore.readSnapshot()
        if (prefs.cachedFoundUpdateJson.isBlank()) return

        val cached = decodeCachedFound(prefs.cachedFoundUpdateJson) ?: run {
            prefsStore.setCachedFoundUpdateJson("")
            return
        }
        val stillNewer = updateChecker.isNewerVersion(cached.versionName, currentVersionName)
        if (!stillNewer) {
            // 用户已升级到该版本或更高版本，自动清除旧缓存与红点
            prefsStore.setCachedFoundUpdateJson("")
            _badgeUpdate.value = null
            return
        }
        val effectiveIgnored = sessionIgnoredVersion ?: prefs.ignoredVersion
        if (cached.versionName == effectiveIgnored) {
            _badgeUpdate.value = null
            return
        }
        _badgeUpdate.value = cached
        if (_updateStatus.value is UpdateStatus.Idle) {
            _updateStatus.value = cached
        }
    }

    internal suspend fun runAutoCheckInternal(currentVersionName: String) {
        if (_updateStatus.value is UpdateStatus.Checking) return
        val prefs = prefsStore.readSnapshot()
        if (!prefs.autoCheckEnabled) return

        val now = nowProvider()
        val elapsed = now - prefs.lastAutoCheckAtMs
        if (prefs.lastAutoCheckAtMs > 0L && elapsed in 0 until autoCheckIntervalMs) {
            restoreCachedBadgeInternal(currentVersionName)
            return
        }

        when (val result = updateChecker.checkUpdate(currentVersionName, source = prefs.source)) {
            is UpdateStatus.Found -> {
                prefsStore.updateLastAutoCheckAtMs(now)
                prefsStore.setCachedFoundUpdateJson(encodeCachedFound(result))
                val effectiveIgnored = sessionIgnoredVersion ?: prefs.ignoredVersion
                if (result.versionName == effectiveIgnored) {
                    AppLog.d(TAG, "Auto update found ignored version ${result.versionName}; suppressing prompt & badge")
                    _badgeUpdate.value = null
                    return
                }
                _updateStatus.value = result
                _badgeUpdate.value = result
                if (result.versionName != prefs.lastPromptedVersion) {
                    prefsStore.setLastPromptedVersion(result.versionName)
                    _autoPromptUpdate.value = result
                }
            }

            is UpdateStatus.Latest -> {
                prefsStore.updateLastAutoCheckAtMs(now)
                prefsStore.setCachedFoundUpdateJson("")
                _badgeUpdate.value = null
            }

            is UpdateStatus.Error,
            is UpdateStatus.NotSupported,
            is UpdateStatus.Checking,
            is UpdateStatus.Idle -> {
                AppLog.d(TAG, "Silent auto update check skipped: $result")
            }
        }
    }

    /**
     * 用户主动点击「检查更新」：忽略 24 小时节流与版本忽略标记，立刻执行并反馈结果。
     */
    fun checkManually(currentVersionName: String = BuildConfig.VERSION_NAME) {
        if (_updateStatus.value is UpdateStatus.Checking) return
        _updateStatus.value = UpdateStatus.Checking
        if (!isDownloadBusy()) {
            _downloadState.value = UpdateDownloadState.Idle
        }
        scope.launch {
            val prefs = prefsStore.readSnapshot()
            val result = try {
                updateChecker.checkUpdate(
                    currentVersionName = currentVersionName,
                    source = prefs.source,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateStatus.Error(
                    message = "检查更新时发生异常：${e.message ?: e::class.simpleName}",
                    source = prefs.source,
                )
            }
            _updateStatus.value = result
            when (result) {
                is UpdateStatus.Found -> {
                    prefsStore.updateLastAutoCheckAtMs(nowProvider())
                    prefsStore.setCachedFoundUpdateJson(encodeCachedFound(result))
                    if (result.versionName == prefs.ignoredVersion || result.versionName == sessionIgnoredVersion) {
                        sessionIgnoredVersion = ""
                        prefsStore.setIgnoredVersion("")
                    }
                    _badgeUpdate.value = result
                    _autoPromptUpdate.value = null
                }
                is UpdateStatus.Latest -> {
                    prefsStore.updateLastAutoCheckAtMs(nowProvider())
                    prefsStore.setCachedFoundUpdateJson("")
                    _badgeUpdate.value = null
                    _autoPromptUpdate.value = null
                }
                else -> Unit
            }
        }
    }

    fun onUpdateSourceChanged(source: UpdateSource) {
        scope.launch {
            prefsStore.setSource(source)
            if (_updateStatus.value !is UpdateStatus.Checking && !isDownloadBusy()) {
                _updateStatus.value = UpdateStatus.Idle
                _downloadState.value = UpdateDownloadState.Idle
            }
        }
    }

    fun onAutoCheckEnabledChanged(enabled: Boolean) {
        scope.launch {
            prefsStore.setAutoCheckEnabled(enabled)
        }
    }

    fun startDownload(found: UpdateStatus.Found, forceRedownload: Boolean = false) {
        if (isDownloadBusy()) return
        downloadJob?.cancel()
        downloadJob = scope.launch {
            updateDownloader.downloadAndVerify(
                found = found,
                forceRedownload = forceRedownload,
                onState = { state -> _downloadState.value = state },
            )
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _downloadState.value = UpdateDownloadState.Idle
    }

    /** 关闭启动自动弹窗（不忽略版本，保留设置与底栏红点提醒）。 */
    fun dismissAutoPrompt() {
        _autoPromptUpdate.value = null
    }

    /** 忽略此版本：关闭弹窗并清除红点，直到发布更新的版本。 */
    fun ignoreVersion(versionName: String) {
        sessionIgnoredVersion = versionName
        _autoPromptUpdate.value = null
        if (_badgeUpdate.value?.versionName == versionName) {
            _badgeUpdate.value = null
        }
        if ((_updateStatus.value as? UpdateStatus.Found)?.versionName == versionName && !isDownloadBusy()) {
            _updateStatus.value = UpdateStatus.Idle
            _downloadState.value = UpdateDownloadState.Idle
        }
        scope.launch {
            prefsStore.setIgnoredVersion(versionName)
        }
    }

    fun acknowledgeLatest() {
        if (_updateStatus.value is UpdateStatus.Latest) {
            _updateStatus.value = UpdateStatus.Idle
        }
    }

    private fun isDownloadBusy(): Boolean {
        val current = _downloadState.value
        return current is UpdateDownloadState.Downloading || current is UpdateDownloadState.Verifying
    }

    companion object {
        private const val DEFAULT_AUTO_CHECK_DELAY_MS = 3_000L
        internal const val DEFAULT_AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

        private val cacheJson = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        private fun encodeCachedFound(found: UpdateStatus.Found): String =
            runCatching { cacheJson.encodeToString(CachedFoundUpdateDto.fromFound(found)) }.getOrDefault("")

        private fun decodeCachedFound(raw: String): UpdateStatus.Found? =
            runCatching { cacheJson.decodeFromString<CachedFoundUpdateDto>(raw).toFound() }.getOrNull()

        fun create(
            appSettingsRepository: AppSettingsRepository,
            updateChecker: UpdateChecker,
            updateDownloader: UpdateDownloader,
            appCoroutineScope: AppCoroutineScope? = null,
        ): UpdateCoordinator = UpdateCoordinator(
            prefsStore = RepositoryUpdatePrefsStore(appSettingsRepository),
            updateChecker = updateChecker,
            updateDownloader = updateDownloader,
            scope = appCoroutineScope ?: CoroutineScope(SupervisorJob() + Dispatchers.IO),
        )
    }
}
