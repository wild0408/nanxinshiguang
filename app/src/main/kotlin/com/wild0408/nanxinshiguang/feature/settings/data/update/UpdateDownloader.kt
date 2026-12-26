package com.wild0408.nanxinshiguang.feature.settings.data

import android.content.Context
import com.wild0408.nanxinshiguang.BuildConfig
import com.wild0408.nanxinshiguang.core.common.AppLog
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()

    data class Downloading(
        val versionName: String,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long = 0L,
    ) : UpdateDownloadState() {
        val progress: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class Verifying(
        val versionName: String,
    ) : UpdateDownloadState()

    data class ReadyToInstall(
        val versionName: String,
        val apkFilePath: String,
        val actualSha256: String,
        val sha256Verified: Boolean,
        val verificationNote: String,
        val fileSizeBytes: Long,
    ) : UpdateDownloadState()

    data class Failed(
        val versionName: String,
        val message: String,
    ) : UpdateDownloadState()
}

sealed class ApkVerificationResult {
    data class Valid(
        val actualSha256: String,
        val sha256Verified: Boolean,
        val verificationNote: String,
        val fileSizeBytes: Long,
    ) : ApkVerificationResult()

    data class Invalid(val reason: String) : ApkVerificationResult()
}

internal fun interface ApkArchiveInspector {
    fun inspect(file: File): ApkArchiveInfo?
}

internal interface UpdateDownloadTransport {
    suspend fun downloadToFile(
        url: String,
        partFile: File,
        expectedTotalBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit,
    )

    suspend fun fetchTextOrNull(url: String): String?
    suspend fun fetchGitHubAssetSha256OrNull(tag: String, fileName: String): String?
}

object UpdateApkVerifier {

    private const val BUFFER_SIZE = 64 * 1024

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xFF)
        }
    }

    internal fun verifyApkFile(
        apkFile: File,
        expectedSha256: String?,
        expectedPackageName: String,
        minVersionCode: Long,
        inspector: ApkArchiveInspector,
    ): ApkVerificationResult {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return ApkVerificationResult.Invalid("安装包文件为空或不存在")
        }

        val actualSha256 = runCatching { computeFileSha256(apkFile) }
            .getOrElse { return ApkVerificationResult.Invalid("计算 SHA-256 失败：${it.message ?: it::class.simpleName}") }

        val normalizedExpected = UpdateChecker.parseSha256Digest(expectedSha256)
        if (normalizedExpected != null && !actualSha256.equals(normalizedExpected, ignoreCase = true)) {
            return ApkVerificationResult.Invalid(
                "SHA-256 校验不通过（预期 ${shortHash(normalizedExpected)}，实际 ${shortHash(actualSha256)}），已自动删除损坏文件",
            )
        }

        val info = inspector.inspect(apkFile)
            ?: return ApkVerificationResult.Invalid("下载的文件不是有效的 Android 安装包（可能下载中断或被页面拦截）")

        if (expectedPackageName.isNotBlank() && info.packageName != expectedPackageName) {
            return ApkVerificationResult.Invalid("安装包标识不匹配（${info.packageName}），已阻止安装")
        }

        if (minVersionCode > 0L && info.versionCode < minVersionCode) {
            return ApkVerificationResult.Invalid("安装包版本代码（${info.versionCode}）低于当前应用（$minVersionCode）")
        }

        val verified = normalizedExpected != null
        val note = if (verified) {
            "SHA-256 与包体校验已通过"
        } else {
            "包体校验已通过（该发布未附带远端 SHA-256）"
        }
        return ApkVerificationResult.Valid(
            actualSha256 = actualSha256,
            sha256Verified = verified,
            verificationNote = note,
            fileSizeBytes = apkFile.length(),
        )
    }

    fun shortHash(sha256: String): String {
        if (sha256.length <= 16) return sha256
        return "${sha256.take(8)}…${sha256.takeLast(8)}"
    }
}

@Single
class UpdateDownloader() : KoinComponent {

    private var transport: UpdateDownloadTransport = defaultTransport
    private var updatesDirProvider: () -> File = { UpdateApkInstaller.getUpdatesDir(get<Context>()) }
    private var packageNameProvider: () -> String = { get<Context>().packageName }
    private var minVersionCodeProvider: () -> Long = { BuildConfig.VERSION_CODE.toLong() }
    private var archiveInspector: ApkArchiveInspector = ApkArchiveInspector { file ->
        UpdateApkInstaller.inspectApk(get<Context>(), file)
    }

    internal constructor(
        transport: UpdateDownloadTransport,
        updatesDirProvider: () -> File,
        packageNameProvider: () -> String = { "com.wild0408.nanxinshiguang" },
        minVersionCodeProvider: () -> Long = { 1L },
        archiveInspector: ApkArchiveInspector,
    ) : this() {
        this.transport = transport
        this.updatesDirProvider = updatesDirProvider
        this.packageNameProvider = packageNameProvider
        this.minVersionCodeProvider = minVersionCodeProvider
        this.archiveInspector = archiveInspector
    }

    suspend fun downloadAndVerify(
        found: UpdateStatus.Found,
        forceRedownload: Boolean = false,
        onState: (UpdateDownloadState) -> Unit,
    ): UpdateDownloadState = withContext(Dispatchers.IO) {
        if (!found.isDirectDownload || found.targetUrl.isBlank()) {
            val failed = UpdateDownloadState.Failed(
                versionName = found.versionName,
                message = "当前版本没有可用的直链安装包，请前往发布页手动下载",
            )
            onState(failed)
            return@withContext failed
        }

        val dir = updatesDirProvider().apply { if (!exists()) mkdirs() }
        val fileName = sanitizeApkFileName(found)
        val apkFile = File(dir, fileName)
        val partFile = File(dir, "$fileName.part")

        if (forceRedownload) {
            apkFile.delete()
            partFile.delete()
        }

        // 若本地已存在完整缓存包，直接校验复用，避免重复消耗流量
        if (apkFile.isFile && apkFile.length() > 0L) {
            onState(UpdateDownloadState.Verifying(found.versionName))
            val expectedSha256 = resolveExpectedSha256(found, fileName)
            val existingCheck = UpdateApkVerifier.verifyApkFile(
                apkFile = apkFile,
                expectedSha256 = expectedSha256,
                expectedPackageName = packageNameProvider(),
                minVersionCode = minVersionCodeProvider(),
                inspector = archiveInspector,
            )
            if (existingCheck is ApkVerificationResult.Valid) {
                val ready = UpdateDownloadState.ReadyToInstall(
                    versionName = found.versionName,
                    apkFilePath = apkFile.absolutePath,
                    actualSha256 = existingCheck.actualSha256,
                    sha256Verified = existingCheck.sha256Verified,
                    verificationNote = existingCheck.verificationNote,
                    fileSizeBytes = existingCheck.fileSizeBytes,
                )
                onState(ready)
                return@withContext ready
            } else {
                apkFile.delete()
            }
        }

        return@withContext try {
            coroutineScope {
                // 并行拉取远端 SHA-256（如 SHA256SUMS.txt 或跨渠道 digest），不阻塞首字节下载启动
                val expectedSha256Deferred = async { resolveExpectedSha256(found, fileName) }

                val initialDownloaded = if (partFile.isFile) partFile.length() else 0L
                onState(
                    UpdateDownloadState.Downloading(
                        versionName = found.versionName,
                        downloadedBytes = initialDownloaded,
                        totalBytes = found.assetSizeBytes ?: -1L,
                        speedBytesPerSec = 0L,
                    ),
                )

                transport.downloadToFile(
                    url = found.targetUrl,
                    partFile = partFile,
                    expectedTotalBytes = found.assetSizeBytes ?: -1L,
                    onProgress = { downloaded, total, speed ->
                        onState(
                            UpdateDownloadState.Downloading(
                                versionName = found.versionName,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                speedBytesPerSec = speed,
                            ),
                        )
                    },
                )

                if (apkFile.exists()) apkFile.delete()
                if (!partFile.renameTo(apkFile)) {
                    partFile.copyTo(apkFile, overwrite = true)
                    partFile.delete()
                }

                onState(UpdateDownloadState.Verifying(found.versionName))
                val expectedSha256 = expectedSha256Deferred.await()
                val verification = UpdateApkVerifier.verifyApkFile(
                    apkFile = apkFile,
                    expectedSha256 = expectedSha256,
                    expectedPackageName = packageNameProvider(),
                    minVersionCode = minVersionCodeProvider(),
                    inspector = archiveInspector,
                )

                when (verification) {
                    is ApkVerificationResult.Valid -> {
                        val ready = UpdateDownloadState.ReadyToInstall(
                            versionName = found.versionName,
                            apkFilePath = apkFile.absolutePath,
                            actualSha256 = verification.actualSha256,
                            sha256Verified = verification.sha256Verified,
                            verificationNote = verification.verificationNote,
                            fileSizeBytes = verification.fileSizeBytes,
                        )
                        onState(ready)
                        ready
                    }
                    is ApkVerificationResult.Invalid -> {
                        apkFile.delete()
                        partFile.delete()
                        val failed = UpdateDownloadState.Failed(
                            versionName = found.versionName,
                            message = verification.reason,
                        )
                        onState(failed)
                        failed
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.e(TAG, "应用内下载更新失败", e)
            val failed = UpdateDownloadState.Failed(
                versionName = found.versionName,
                message = "下载失败：${e.message ?: e::class.simpleName}",
            )
            onState(failed)
            failed
        }
    }

    /**
     * 解析预期 SHA-256（三级兜底）：
     * 1. 已随 Release API 返回的 `expectedSha256`（如 GitHub 原生 `asset.digest`）；
     * 2. Release 附带的 `SHA256SUMS.txt` / `<apk>.sha256`；
     * 3. 当前选择 Gitee 且该 Release 尚未附带校验文件时，尝试短超时读取 GitHub 同版本 `digest` 作为交叉校验。
     */
    private suspend fun resolveExpectedSha256(found: UpdateStatus.Found, fileName: String): String? {
        UpdateChecker.parseSha256Digest(found.expectedSha256)?.let { return it }

        if (!found.checksumAssetUrl.isNullOrBlank()) {
            val checksumText = runCatching { transport.fetchTextOrNull(found.checksumAssetUrl) }.getOrNull()
            UpdateChecker.parseSha256FromText(checksumText, fileName)?.let { return it }
        }

        if (found.source == UpdateSource.GITEE) {
            val crossDigest = runCatching {
                transport.fetchGitHubAssetSha256OrNull(found.versionName, fileName)
            }.getOrNull()
            UpdateChecker.parseSha256Digest(crossDigest)?.let { return it }
        }

        return null
    }

    private fun sanitizeApkFileName(found: UpdateStatus.Found): String {
        val raw = found.assetFileName?.takeIf { it.lowercase().endsWith(".apk") }
            ?: "nanxinshiguang-${found.versionName}-${found.matchedAbi ?: "release"}.apk"
        return raw.replace(Regex("""[^A-Za-z0-9._-]"""), "_")
    }

    companion object {
        private const val TAG = "UpdateDownloader"
        private const val USER_AGENT = "nanxinshiguang-android"
        private const val DOWNLOAD_BUFFER_SIZE = 64 * 1024
        private const val PROGRESS_THROTTLE_MS = 120L

        private val jsonConfig = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        private val downloadHttpClient by lazy {
            HttpClient {
                install(ContentNegotiation) {
                    json(jsonConfig)
                }
                defaultRequest {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                }
                install(HttpTimeout) {
                    connectTimeoutMillis = 15_000L
                    socketTimeoutMillis = 30_000L
                }
            }
        }

        private val defaultTransport: UpdateDownloadTransport by lazy {
            KtorUpdateDownloadTransport(downloadHttpClient)
        }
    }

    private class KtorUpdateDownloadTransport(
        private val httpClient: HttpClient,
    ) : UpdateDownloadTransport {

        override suspend fun downloadToFile(
            url: String,
            partFile: File,
            expectedTotalBytes: Long,
            onProgress: (downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit,
        ) {
            val existingSize = if (partFile.isFile) partFile.length() else 0L
            val succeeded = attemptDownload(
                url = url,
                partFile = partFile,
                resumeFrom = existingSize,
                expectedTotalBytes = expectedTotalBytes,
                onProgress = onProgress,
            )
            if (!succeeded) {
                // 416 Range Not Satisfiable（例如本地残留字节大于远端文件）：清空后从头重试一次
                partFile.delete()
                val retried = attemptDownload(
                    url = url,
                    partFile = partFile,
                    resumeFrom = 0L,
                    expectedTotalBytes = expectedTotalBytes,
                    onProgress = onProgress,
                )
                if (!retried) {
                    throw IllegalStateException("服务器拒绝断点续传请求")
                }
            }
        }

        private suspend fun attemptDownload(
            url: String,
            partFile: File,
            resumeFrom: Long,
            expectedTotalBytes: Long,
            onProgress: (downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit,
        ): Boolean {
            return httpClient.prepareGet(url) {
                if (resumeFrom > 0L) {
                    header(HttpHeaders.Range, "bytes=$resumeFrom-")
                }
            }.execute { response ->
                if (response.status == HttpStatusCode.RequestedRangeNotSatisfiable && resumeFrom > 0L) {
                    return@execute false
                }
                if (!response.status.isSuccess()) {
                    throw IllegalStateException("HTTP ${response.status.value}")
                }
                val respContentType = response.contentType()
                if (respContentType != null && respContentType.match(ContentType.Text.Html)) {
                    throw IllegalStateException("返回内容为网页而非安装包（可能需要手动在浏览器下载）")
                }

                val isPartial = response.status == HttpStatusCode.PartialContent && resumeFrom > 0L
                val startOffset = if (isPartial) resumeFrom else 0L
                val contentLength = response.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L
                val rangeTotal = UpdateChecker.parseContentRangeTotal(response.headers[HttpHeaders.ContentRange])
                val totalBytes = when {
                    rangeTotal != null && rangeTotal > 0L -> rangeTotal
                    isPartial && contentLength > 0L -> startOffset + contentLength
                    contentLength > 0L -> contentLength
                    expectedTotalBytes > 0L -> expectedTotalBytes
                    else -> -1L
                }

                val channel = response.bodyAsChannel()
                val buffer = ByteArray(DOWNLOAD_BUFFER_SIZE)
                var downloaded = startOffset
                var lastEmitTime = System.currentTimeMillis()
                var lastEmitBytes = downloaded

                onProgress(downloaded, totalBytes, 0L)

                FileOutputStream(partFile, isPartial).use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val bytesRead = channel.readAvailable(buffer, 0, buffer.size)
                        if (bytesRead == -1) break
                        if (bytesRead == 0) continue

                        output.write(buffer, 0, bytesRead)
                        downloaded += bytesRead

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastEmitTime
                        if (elapsed >= PROGRESS_THROTTLE_MS) {
                            val deltaBytes = downloaded - lastEmitBytes
                            val speed = if (elapsed > 0L) (deltaBytes * 1000L) / elapsed else 0L
                            onProgress(downloaded, totalBytes, speed)
                            lastEmitTime = now
                            lastEmitBytes = downloaded
                        }
                    }
                    output.flush()
                }

                onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded, 0L)
                true
            }
        }

        override suspend fun fetchTextOrNull(url: String): String? {
            val response = httpClient.get(url) {
                timeout {
                    connectTimeoutMillis = 5_000L
                    requestTimeoutMillis = 6_000L
                    socketTimeoutMillis = 6_000L
                }
            }
            if (!response.status.isSuccess()) return null
            val text = response.bodyAsText()
            if (text.length > 64 * 1024) return null
            return text
        }

        override suspend fun fetchGitHubAssetSha256OrNull(tag: String, fileName: String): String? {
            val url = "https://api.github.com/repos/wild0408/nanxinshiguang/releases/tags/$tag"
            val response = httpClient.get(url) {
                header(HttpHeaders.Accept, UpdateChannelSpec.GITHUB.apiAcceptHeader)
                timeout {
                    connectTimeoutMillis = 2_500L
                    requestTimeoutMillis = 3_500L
                    socketTimeoutMillis = 3_500L
                }
            }
            if (!response.status.isSuccess()) return null
            val release = response.body<ApiReleaseResponse>()
            val asset = release.assets.firstOrNull { it.name.equals(fileName, ignoreCase = true) }
            return UpdateChecker.parseSha256Digest(asset?.digest)
                ?: UpdateChecker.parseSha256FromText(release.body, fileName)
        }
    }
}
