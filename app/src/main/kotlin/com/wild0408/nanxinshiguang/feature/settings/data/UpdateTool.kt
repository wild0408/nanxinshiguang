package com.wild0408.nanxinshiguang.feature.settings.data

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.net.toUri
import com.wild0408.nanxinshiguang.core.common.AppLog
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import java.util.concurrent.ConcurrentHashMap

data class MatchedApkAsset(
    val asset: ApiAsset,
    val matchedAbi: String,
)

object PlatformUpdateStrategy : KoinComponent {
    private const val TAG = "UpdateTool"
    val isUpdateSupported: Boolean = true

    private val SUPPORTED_ABIS = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86", "universal")

    fun currentDeviceAbis(): List<String> = runCatching {
        Build.SUPPORTED_ABIS?.toList().orEmpty()
    }.getOrDefault(emptyList())

    /**
     * 预检当前设备是否存在可用网络连接。
     * 在单元测试等无 Koin 上下文环境下默认返回 true，避免阻断网络/模拟测试。
     */
    fun isNetworkAvailable(): Boolean = runCatching {
        val context: Context = get()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching true
        val activeNetwork = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(true)

    /**
     * 按设备 ABI 优先级匹配兼容的 APK 资产：
     * 1. 先按 `Build.SUPPORTED_ABIS` 顺序逐个匹配（例如 64 位设备缺少 arm64-v8a 时可降级到 armeabi-v7a）；
     * 2. 若均无匹配，回退到 universal 通用包；
     * 3. 若仍无兼容包，返回 null（由调用方降级为打开发布页，绝不跨架构错配导致无法安装）。
     */
    fun parseTargetAsset(
        response: ApiReleaseResponse,
        deviceAbis: List<String> = currentDeviceAbis(),
    ): MatchedApkAsset? {
        val abiAssetMap = mapAssetsByAbi(response.assets)
        if (abiAssetMap.isEmpty()) return null

        for (abi in deviceAbis) {
            abiAssetMap[abi]?.let { asset ->
                return MatchedApkAsset(asset = asset, matchedAbi = abi)
            }
        }
        abiAssetMap["universal"]?.let { asset ->
            return MatchedApkAsset(asset = asset, matchedAbi = "universal")
        }
        return null
    }

    fun parseTargetUrl(
        response: ApiReleaseResponse,
        deviceAbis: List<String> = currentDeviceAbis(),
    ): String? = parseTargetAsset(response, deviceAbis)?.asset?.downloadUrl

    private fun mapAssetsByAbi(assets: List<ApiAsset>): Map<String, ApiAsset> {
        val strictMap = linkedMapOf<String, ApiAsset>()
        for (asset in assets) {
            val fileName = asset.name.lowercase()
            if (!fileName.endsWith(".apk")) continue

            for (abi in SUPPORTED_ABIS) {
                if (fileName.contains("-$abi-") || fileName.endsWith("-$abi.apk") || fileName.contains("_${abi}_") || fileName.endsWith("_$abi.apk")) {
                    strictMap.putIfAbsent(abi, asset)
                    break
                }
            }
        }
        if (strictMap.isNotEmpty()) return strictMap

        val relaxedMap = linkedMapOf<String, ApiAsset>()
        for (asset in assets) {
            val fileName = asset.name.lowercase()
            if (!fileName.endsWith(".apk")) continue

            for (abi in SUPPORTED_ABIS) {
                if (fileName.contains(abi)) {
                    relaxedMap.putIfAbsent(abi, asset)
                    break
                }
            }
        }
        return relaxedMap
    }

    fun openUrl(url: String): Boolean {
        return try {
            val context: Context = get()
            val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            AppLog.e(TAG, "打开更新链接失败", e)
            false
        }
    }
}

sealed class UpdateStatus {
    data class Found(
        val versionName: String,
        val changelog: String,
        val targetUrl: String,
        val releasePageUrl: String,
        val isDirectDownload: Boolean,
        val source: UpdateSource = UpdateSource.GITEE,
        val matchedAbi: String? = null,
        val assetSizeBytes: Long? = null,
        val assetFileName: String? = null,
        val expectedSha256: String? = null,
        val checksumAssetUrl: String? = null,
    ) : UpdateStatus()

    data class Latest(
        val currentVersion: String,
        val source: UpdateSource = UpdateSource.GITEE,
    ) : UpdateStatus()

    data class Error(
        val message: String,
        val source: UpdateSource = UpdateSource.GITEE,
        val fallbackPageUrl: String = UpdateChannelSpec.forSource(source).releasesPageUrl,
    ) : UpdateStatus()

    data object NotSupported : UpdateStatus()
    data object Checking : UpdateStatus()
    data object Idle : UpdateStatus()
}

@Serializable
data class ApiReleaseResponse(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("body") val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("prerelease") val prerelease: Boolean = false,
    @SerialName("assets") val assets: List<ApiAsset> = emptyList(),
)

@Serializable
data class ApiAsset(
    @SerialName("name") val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = "",
    @SerialName("size") val size: Long = 0L,
    @SerialName("digest") val digest: String? = null,
)

/**
 * 单个更新渠道（Gitee / GitHub）的端点与 URL 构造约定。
 */
data class UpdateChannelSpec(
    val source: UpdateSource,
    val displayName: String,
    val repoPath: String,
    val apiLatestUrl: String,
    val webLatestUrl: String,
    val releasesPageUrl: String,
    val apiAcceptHeader: String,
    private val releaseTagBaseUrl: String,
    private val downloadBaseUrl: String,
) {
    fun releaseTagUrl(tag: String): String = "$releaseTagBaseUrl/$tag"

    fun downloadUrl(tag: String, fileName: String): String = "$downloadBaseUrl/$tag/$fileName"

    companion object {
        val GITEE = UpdateChannelSpec(
            source = UpdateSource.GITEE,
            displayName = "Gitee",
            repoPath = "anonymous-001/nanxinshiguang",
            apiLatestUrl = "https://gitee.com/api/v5/repos/anonymous-001/nanxinshiguang/releases/latest",
            webLatestUrl = "https://gitee.com/anonymous-001/nanxinshiguang/releases/latest",
            releasesPageUrl = "https://gitee.com/anonymous-001/nanxinshiguang/releases",
            apiAcceptHeader = "application/json",
            releaseTagBaseUrl = "https://gitee.com/anonymous-001/nanxinshiguang/releases/tag",
            downloadBaseUrl = "https://gitee.com/anonymous-001/nanxinshiguang/releases/download",
        )

        val GITHUB = UpdateChannelSpec(
            source = UpdateSource.GITHUB,
            displayName = "GitHub",
            repoPath = "wild0408/nanxinshiguang",
            apiLatestUrl = "https://api.github.com/repos/wild0408/nanxinshiguang/releases/latest",
            webLatestUrl = "https://github.com/wild0408/nanxinshiguang/releases/latest",
            releasesPageUrl = "https://github.com/wild0408/nanxinshiguang/releases",
            apiAcceptHeader = "application/vnd.github+json",
            releaseTagBaseUrl = "https://github.com/wild0408/nanxinshiguang/releases/tag",
            downloadBaseUrl = "https://github.com/wild0408/nanxinshiguang/releases/download",
        )

        fun forSource(source: UpdateSource): UpdateChannelSpec = when (source) {
            UpdateSource.GITEE -> GITEE
            UpdateSource.GITHUB -> GITHUB
        }
    }
}

internal data class ApiFetchResult(
    val release: ApiReleaseResponse?,
    val etag: String? = null,
    val notModified: Boolean = false,
)

internal data class ProbeResult(
    val available: Boolean,
    val contentLength: Long? = null,
)

internal interface UpdateTransport {
    suspend fun fetchLatestApi(spec: UpdateChannelSpec, ifNoneMatch: String?): ApiFetchResult
    suspend fun fetchLatestTagViaWebRedirect(spec: UpdateChannelSpec): String
    suspend fun probeDownloadUrl(url: String): ProbeResult
}

private data class CachedApiRelease(
    val etag: String,
    val release: ApiReleaseResponse,
)

/**
 * 添加 @Single 注解，由无参主构造注册为单例，避免未来存在全局 HttpClient 时被意外注入覆盖专用配置。
 */
@Single
class UpdateChecker() {

    private var transport: UpdateTransport = defaultTransport
    private var networkChecker: () -> Boolean = { PlatformUpdateStrategy.isNetworkAvailable() }
    private var deviceAbisProvider: () -> List<String> = { PlatformUpdateStrategy.currentDeviceAbis() }
    private var hedgeDelayMs: Long = DEFAULT_HEDGE_DELAY_MS
    private var apiGraceAfterWebMs: Long = DEFAULT_API_GRACE_AFTER_WEB_MS

    /** ETag 内存缓存：按渠道分别保存，命中 304 Not Modified 时不消耗 GitHub/Gitee 匿名 API 配额。 */
    private val apiCache = ConcurrentHashMap<UpdateSource, CachedApiRelease>()

    internal constructor(
        transport: UpdateTransport = defaultTransport,
        networkChecker: () -> Boolean = { true },
        deviceAbisProvider: () -> List<String> = { listOf("arm64-v8a", "armeabi-v7a") },
        hedgeDelayMs: Long = 50L,
        apiGraceAfterWebMs: Long = 50L,
    ) : this() {
        this.transport = transport
        this.networkChecker = networkChecker
        this.deviceAbisProvider = deviceAbisProvider
        this.hedgeDelayMs = hedgeDelayMs
        this.apiGraceAfterWebMs = apiGraceAfterWebMs
    }

    companion object {
        /** GitHub / Gitee API 均建议携带明确 User-Agent，缺失会被 GitHub 直接返回 403。 */
        private const val USER_AGENT = "nanxinshiguang-android"
        private const val TAG = "UpdateChecker"

        /** 这些包装异常本身不含信息，展示时跳过，往下找更具体的原因。 */
        private val GENERIC_EXCEPTION_NAMES = setOf("Exception", "IOException", "RuntimeException")

        private const val API_CONNECT_TIMEOUT_MS = 8_000L
        private const val API_REQUEST_TIMEOUT_MS = 12_000L
        private const val API_SOCKET_TIMEOUT_MS = 12_000L

        private const val WEB_CONNECT_TIMEOUT_MS = 8_000L
        private const val WEB_REQUEST_TIMEOUT_MS = 12_000L

        private const val PROBE_CONNECT_TIMEOUT_MS = 5_000L
        private const val PROBE_REQUEST_TIMEOUT_MS = 6_000L

        /** 主通道超过该时长仍未返回（或提前失败）时启动 Web 302 回退竞速。 */
        private const val DEFAULT_HEDGE_DELAY_MS = 2_500L

        /** 回退通道先行返回时，给主通道的短暂宽限时间（以尽量获取完整更新日志与准确文件大小）。 */
        private const val DEFAULT_API_GRACE_AFTER_WEB_MS = 1_200L

        private val jsonConfig = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        val defaultHttpClient by lazy {
            HttpClient {
                install(ContentNegotiation) {
                    json(jsonConfig)
                }
                defaultRequest {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                }
                install(HttpTimeout) {
                    connectTimeoutMillis = API_CONNECT_TIMEOUT_MS
                    requestTimeoutMillis = API_REQUEST_TIMEOUT_MS
                    socketTimeoutMillis = API_SOCKET_TIMEOUT_MS
                }
            }
        }

        private val noRedirectHttpClient by lazy {
            HttpClient {
                followRedirects = false
                defaultRequest {
                    header(HttpHeaders.UserAgent, USER_AGENT)
                }
                install(HttpTimeout) {
                    connectTimeoutMillis = WEB_CONNECT_TIMEOUT_MS
                    requestTimeoutMillis = WEB_REQUEST_TIMEOUT_MS
                    socketTimeoutMillis = WEB_REQUEST_TIMEOUT_MS
                }
            }
        }

        private val defaultTransport: UpdateTransport by lazy {
            KtorUpdateTransport(defaultHttpClient, noRedirectHttpClient)
        }

        private val RELEASE_TAG_REGEX = Regex("""/releases/tag/([^"'<>\s/?#]+)""")
        private val CONTENT_RANGE_TOTAL_REGEX = Regex("""/\s*(\d+)$""")
        private val SHA256_HEX_REGEX = Regex("""^[0-9a-fA-F]{64}$""")
        private val SHA256_INLINE_REGEX = Regex("""(?i)\b([0-9a-f]{64})\b""")
        private val HTML_COMMENT_REGEX = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
        private val MARKDOWN_LINK_REGEX = Regex("""\[([^]]+)]\(([^)]+)\)""")
        private val MARKDOWN_HEADING_REGEX = Regex("""(?m)^\s{0,3}#{1,6}\s+""")
        private val MARKDOWN_BULLET_REGEX = Regex("""(?m)^(\s*)[-*+]\s+""")
        private val MARKDOWN_STRONG_REGEX = Regex("""\*\*(.+?)\*\*""")
        private val MARKDOWN_INLINE_CODE_REGEX = Regex("""`([^`]+)`""")
        private val MULTI_BLANK_LINE_REGEX = Regex("""\n{3,}""")

        /** 从 GitHub API `digest`（如 `sha256:abcd...`）或纯 64 位十六进制字符串提取小写 SHA-256。 */
        internal fun parseSha256Digest(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val candidate = raw.trim().removePrefix("sha256:").removePrefix("SHA256:").trim()
            return candidate.lowercase().takeIf { SHA256_HEX_REGEX.matches(it) }
        }

        /**
         * 从 `SHA256SUMS.txt`、`<apk>.sha256` 或 Release 正文中按文件名提取对应的 SHA-256。
         * 支持：
         * - `<64-hex>  <filename>` / `<64-hex> *<filename>`（`sha256sum` 标准格式）
         * - `<filename>: <64-hex>`
         * - 单行纯 `<64-hex>`（独立 `.sha256` 文件）
         */
        internal fun parseSha256FromText(text: String?, targetFileName: String): String? {
            if (text.isNullOrBlank() || targetFileName.isBlank()) return null
            val lowerTarget = targetFileName.lowercase()
            val lines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            for (line in lines) {
                if (line.lowercase().contains(lowerTarget)) {
                    val match = SHA256_INLINE_REGEX.find(line)
                    if (match != null) return match.groupValues[1].lowercase()
                }
            }
            if (lines.size == 1) {
                parseSha256Digest(lines.first())?.let { return it }
            }
            return null
        }

        /** 从 Release 资产列表中查找对应的 SHA-256 校验文件 URL。 */
        internal fun findChecksumAssetUrl(assets: List<ApiAsset>, apkFileName: String): String? {
            if (assets.isEmpty() || apkFileName.isBlank()) return null
            val exactShaFile = "${apkFileName.lowercase()}.sha256"
            assets.firstOrNull { it.name.lowercase() == exactShaFile }?.downloadUrl?.takeIf { it.isNotBlank() }?.let { return it }

            val candidates = setOf("sha256sums.txt", "sha256sums", "checksums.txt", "sha256.txt")
            return assets.firstOrNull { it.name.lowercase() in candidates }
                ?.downloadUrl
                ?.takeIf { it.isNotBlank() }
        }

        /** 从重定向 Location 或网页片段中提取 `/releases/tag/<tag>` 对应的 tag。 */
        internal fun parseTagFromReleasePath(text: String?): String? {
            if (text.isNullOrBlank()) return null
            val match = RELEASE_TAG_REGEX.find(text) ?: return null
            return match.groupValues[1].trim().takeIf { it.isNotBlank() }
        }

        internal fun parseContentRangeTotal(headerValue: String?): Long? {
            if (headerValue.isNullOrBlank()) return null
            return CONTENT_RANGE_TOTAL_REGEX.find(headerValue.trim())?.groupValues?.get(1)?.toLongOrNull()
        }

        /**
         * 将 GitHub / Gitee Release 的 Markdown 正文做轻量清洗，便于纯文本组件展示。
         */
        internal fun formatChangelogForDisplay(raw: String): String {
            if (raw.isBlank()) return ""
            return raw
                .replace("\r\n", "\n")
                .replace(HTML_COMMENT_REGEX, "")
                .replace(MARKDOWN_LINK_REGEX, "$1")
                .replace(MARKDOWN_HEADING_REGEX, "")
                .replace(MARKDOWN_BULLET_REGEX, "$1• ")
                .replace(MARKDOWN_STRONG_REGEX, "$1")
                .replace(MARKDOWN_INLINE_CODE_REGEX, "$1")
                .replace(MULTI_BLANK_LINE_REGEX, "\n\n")
                .trim()
        }
    }

    suspend fun checkUpdate(
        currentVersionName: String,
        source: UpdateSource = UpdateSource.GITEE,
    ): UpdateStatus = withContext(Dispatchers.IO) {
        if (!PlatformUpdateStrategy.isUpdateSupported) {
            return@withContext UpdateStatus.NotSupported
        }
        val spec = UpdateChannelSpec.forSource(source)

        if (!networkChecker()) {
            return@withContext UpdateStatus.Error(
                message = "当前无可用网络连接，请检查网络后重试",
                source = source,
                fallbackPageUrl = spec.releasesPageUrl,
            )
        }

        // 分级阶梯竞速（Hedged Request）：
        // 1. 优先请求 API（支持 ETag 304 省配额，可拿完整更新日志与精确资产列表）；
        // 2. 若 API 快速失败（如 403 限流）或超过 hedgeDelayMs 仍未返回，立即启动 Web `/releases/latest` 302 通道；
        // 3. 任一通道胜出后立即 cancel 未完成协程，消除主通道被回退拖死或回退被主通道超时阻塞的木桶效应。
        return@withContext coroutineScope {
            val apiDeferred = async {
                runCatching { fetchApiWithCache(spec) }
            }

            val webDeferred = async {
                val earlyApi = withTimeoutOrNull(hedgeDelayMs) { apiDeferred.await() }
                if (earlyApi != null && earlyApi.isSuccess) {
                    return@async Result.failure<String>(HedgeSkippedException())
                }
                runCatching { transport.fetchLatestTagViaWebRedirect(spec) }
            }

            val firstWinner = select<ChannelRaceWinner> {
                apiDeferred.onAwait { ChannelRaceWinner.Api(it) }
                webDeferred.onAwait { ChannelRaceWinner.Web(it) }
            }

            when (firstWinner) {
                is ChannelRaceWinner.Api -> {
                    val viaApi = firstWinner.result
                    viaApi.getOrNull()?.let { release ->
                        webDeferred.cancel()
                        return@coroutineScope evaluateApiRelease(release, currentVersionName, spec)
                    }
                    viaApi.exceptionOrNull()?.let { error ->
                        AppLog.e(TAG, "${spec.displayName} API 通道失败: ${error::class.simpleName}", error)
                    }

                    val viaWeb = awaitSafely(webDeferred)
                    viaWeb.getOrNull()?.let { tag ->
                        AppLog.d(TAG, "已通过 ${spec.displayName} Web 302 回退通道取得最新版本 $tag")
                        return@coroutineScope evaluateWebTag(tag, currentVersionName, spec)
                    }
                    viaWeb.exceptionOrNull()?.let { error ->
                        AppLog.e(TAG, "${spec.displayName} Web 回退通道失败: ${error::class.simpleName}", error)
                    }

                    buildErrorStatus(spec, viaApi, viaWeb)
                }

                is ChannelRaceWinner.Web -> {
                    val viaWeb = firstWinner.result
                    val webTag = viaWeb.getOrNull()
                    if (webTag != null) {
                        // 给 API 一个很短的宽限期，若刚好返回则优先用带完整更新日志的 API 数据
                        val lateApi = withTimeoutOrNull(apiGraceAfterWebMs) { apiDeferred.await() }
                        if (lateApi != null && lateApi.isSuccess) {
                            return@coroutineScope evaluateApiRelease(lateApi.getOrThrow(), currentVersionName, spec)
                        }
                        apiDeferred.cancel()
                        AppLog.d(TAG, "已通过 ${spec.displayName} Web 302 回退通道先行取得最新版本 $webTag")
                        return@coroutineScope evaluateWebTag(webTag, currentVersionName, spec)
                    }
                    viaWeb.exceptionOrNull()?.let { error ->
                        if (error !is CancellationException && error !is HedgeSkippedException) {
                            AppLog.e(TAG, "${spec.displayName} Web 回退通道失败: ${error::class.simpleName}", error)
                        }
                    }

                    val viaApi = awaitSafely(apiDeferred)
                    viaApi.getOrNull()?.let { release ->
                        return@coroutineScope evaluateApiRelease(release, currentVersionName, spec)
                    }
                    viaApi.exceptionOrNull()?.let { error ->
                        AppLog.e(TAG, "${spec.displayName} API 通道失败: ${error::class.simpleName}", error)
                    }

                    buildErrorStatus(spec, viaApi, viaWeb)
                }
            }
        }
    }

    private suspend fun <T> awaitSafely(deferred: kotlinx.coroutines.Deferred<Result<T>>): Result<T> {
        return try {
            deferred.await()
        } catch (e: CancellationException) {
            Result.failure(e)
        }
    }

    private suspend fun fetchApiWithCache(spec: UpdateChannelSpec): ApiReleaseResponse {
        val cached = apiCache[spec.source]
        val fetched = transport.fetchLatestApi(spec, ifNoneMatch = cached?.etag)
        if (fetched.notModified && cached != null) {
            AppLog.d(TAG, "${spec.displayName} API 命中 ETag 304 缓存 (${cached.release.tagName})")
            return cached.release
        }
        val release = fetched.release
            ?: throw UpdateChannelException("${spec.displayName} API 未返回有效版本数据")
        if (release.tagName.isBlank()) {
            throw UpdateChannelException("${spec.displayName} API 返回缺少 tag_name")
        }
        if (!fetched.etag.isNullOrBlank()) {
            apiCache[spec.source] = CachedApiRelease(etag = fetched.etag, release = release)
        }
        return release
    }

    private fun evaluateApiRelease(
        release: ApiReleaseResponse,
        currentVersionName: String,
        spec: UpdateChannelSpec,
    ): UpdateStatus {
        if (release.prerelease) {
            return UpdateStatus.Latest(currentVersionName, spec.source)
        }
        val latestVersion = stripVersionPrefix(release.tagName)
        val currentVersion = stripVersionPrefix(currentVersionName)
        if (!isNewerVersion(latestVersion, currentVersion)) {
            return UpdateStatus.Latest(currentVersionName, spec.source)
        }

        val matched = PlatformUpdateStrategy.parseTargetAsset(release, deviceAbisProvider())
        val releasePageUrl = release.htmlUrl.ifBlank { spec.releaseTagUrl(release.tagName) }
        val formattedChangelog = formatChangelogForDisplay(release.body)
            .ifBlank { "（未能获取更新说明，可在发布页面查看）" }

        return if (matched != null && matched.asset.downloadUrl.isNotBlank()) {
            val expectedSha256 = parseSha256Digest(matched.asset.digest)
                ?: parseSha256FromText(release.body, matched.asset.name)
            val checksumAssetUrl = findChecksumAssetUrl(release.assets, matched.asset.name)
            UpdateStatus.Found(
                versionName = release.tagName,
                changelog = formattedChangelog,
                targetUrl = matched.asset.downloadUrl,
                releasePageUrl = releasePageUrl,
                isDirectDownload = true,
                source = spec.source,
                matchedAbi = matched.matchedAbi,
                assetSizeBytes = matched.asset.size.takeIf { it > 0L },
                assetFileName = matched.asset.name.takeIf { it.isNotBlank() },
                expectedSha256 = expectedSha256,
                checksumAssetUrl = checksumAssetUrl,
            )
        } else {
            UpdateStatus.Found(
                versionName = release.tagName,
                changelog = formattedChangelog,
                targetUrl = releasePageUrl,
                releasePageUrl = releasePageUrl,
                isDirectDownload = false,
                source = spec.source,
                matchedAbi = null,
                assetSizeBytes = null,
            )
        }
    }

    /**
     * 回退通道仅拿到 tag：
     * 1. 先比较版本号，若已是最新直接返回 Latest（避免多余的 APK 探测请求）；
     * 2. 若确有新版本，按规则拼直链并做轻量探测；探测失败则优雅降级到发布页，不再报错。
     */
    private suspend fun evaluateWebTag(
        tag: String,
        currentVersionName: String,
        spec: UpdateChannelSpec,
    ): UpdateStatus {
        val latestVersion = stripVersionPrefix(tag)
        val currentVersion = stripVersionPrefix(currentVersionName)
        if (!isNewerVersion(latestVersion, currentVersion)) {
            return UpdateStatus.Latest(currentVersionName, spec.source)
        }

        val releasePageUrl = spec.releaseTagUrl(tag)
        val changelog = "（通过 ${spec.displayName} 备用通道发现新版本，可在发布页面查看完整更新日志）"
        val syntheticAssets = buildReleaseAssetUrls(tag, spec)
        val matched = PlatformUpdateStrategy.parseTargetAsset(
            ApiReleaseResponse(tagName = tag, assets = syntheticAssets),
            deviceAbisProvider(),
        )

        if (matched != null) {
            val probe = runCatching { transport.probeDownloadUrl(matched.asset.downloadUrl) }.getOrNull()
            if (probe?.available == true) {
                return UpdateStatus.Found(
                    versionName = tag,
                    changelog = changelog,
                    targetUrl = matched.asset.downloadUrl,
                    releasePageUrl = releasePageUrl,
                    isDirectDownload = true,
                    source = spec.source,
                    matchedAbi = matched.matchedAbi,
                    assetSizeBytes = probe.contentLength?.takeIf { it > 0L },
                    assetFileName = matched.asset.name.takeIf { it.isNotBlank() },
                    checksumAssetUrl = spec.downloadUrl(tag, "SHA256SUMS.txt"),
                )
            }
            AppLog.d(TAG, "${spec.displayName} 构造直链不可用，降级为发布页：$releasePageUrl")
        }

        return UpdateStatus.Found(
            versionName = tag,
            changelog = changelog,
            targetUrl = releasePageUrl,
            releasePageUrl = releasePageUrl,
            isDirectDownload = false,
            source = spec.source,
            matchedAbi = null,
            assetSizeBytes = null,
        )
    }

    private fun buildErrorStatus(
        spec: UpdateChannelSpec,
        viaApi: Result<*>,
        viaWeb: Result<*>,
    ): UpdateStatus.Error {
        val detail = listOfNotNull(shortReason(viaApi), shortReason(viaWeb))
            .distinct()
            .joinToString(" / ")
        val message = buildString {
            append("无法连接 ${spec.displayName} 更新服务")
            if (detail.isNotEmpty()) append("（").append(detail).append("）")
            append("，可切换更新渠道或前往发布页手动下载")
        }
        return UpdateStatus.Error(
            message = message,
            source = spec.source,
            fallbackPageUrl = spec.releasesPageUrl,
        )
    }

    private fun shortReason(result: Result<*>): String? {
        val error = result.exceptionOrNull() ?: return null
        if (error is CancellationException || error is HedgeSkippedException) return null
        if (error is UpdateChannelException) return error.message
        return generateSequence(error as Throwable?) { it.cause }
            .take(6)
            .mapNotNull { it::class.simpleName }
            .firstOrNull { it !in GENERIC_EXCEPTION_NAMES }
    }

    /**
     * 按发布资产命名规则（`nanxinshiguang-v<version>-<abi>-release.apk`）构造各 ABI 的直链。
     */
    internal fun buildReleaseAssetUrls(
        tag: String,
        spec: UpdateChannelSpec = UpdateChannelSpec.GITHUB,
    ): List<ApiAsset> {
        val version = stripVersionPrefix(tag)
        return listOf("arm64-v8a", "armeabi-v7a", "x86_64").map { abi ->
            val fileName = "nanxinshiguang-v$version-$abi-release.apk"
            ApiAsset(
                name = fileName,
                downloadUrl = spec.downloadUrl(tag, fileName),
            )
        }
    }

    /**
     * SemVer 语义化版本比较：判断 latest 是否严格大于 current。
     *
     * 规则：
     * - 忽略前导 `v`/`V` 与 `+build` 元数据；
     * - 先逐段比较主版本号数值部分（缺失段补 0，如 `1.1` == `1.1.0`）；
     * - 主版本相同时：正式版 > 预发布版（`2.2.1` > `2.2.1-rc1`）；
     * - 两者均为预发布版时，按标识符逐段比较（如 `rc2` > `rc1`，`rc.10` > `rc.2`，`rc1` > `beta1`）。
     */
    internal fun isNewerVersion(latest: String, current: String): Boolean {
        val l = ParsedSemVer.parse(latest) ?: return false
        val c = ParsedSemVer.parse(current) ?: return false
        return l > c
    }

    fun launchUpdate(targetUrl: String): Boolean {
        return PlatformUpdateStrategy.openUrl(targetUrl)
    }

    private fun stripVersionPrefix(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").trim()

    private sealed class ChannelRaceWinner {
        data class Api(val result: Result<ApiReleaseResponse>) : ChannelRaceWinner()
        data class Web(val result: Result<String>) : ChannelRaceWinner()
    }
}

private class KtorUpdateTransport(
    private val httpClient: HttpClient,
    private val noRedirectClient: HttpClient,
) : UpdateTransport {

    override suspend fun fetchLatestApi(spec: UpdateChannelSpec, ifNoneMatch: String?): ApiFetchResult {
        val response: HttpResponse = httpClient.get(spec.apiLatestUrl) {
            header(HttpHeaders.Accept, spec.apiAcceptHeader)
            if (!ifNoneMatch.isNullOrBlank()) {
                header(HttpHeaders.IfNoneMatch, ifNoneMatch)
            }
            timeout {
                connectTimeoutMillis = 8_000L
                requestTimeoutMillis = 12_000L
                socketTimeoutMillis = 12_000L
            }
        }
        val etag = response.headers[HttpHeaders.ETag]
        if (response.status == HttpStatusCode.NotModified) {
            return ApiFetchResult(release = null, etag = etag ?: ifNoneMatch, notModified = true)
        }
        if (!response.status.isSuccess()) {
            throw UpdateChannelException("${spec.displayName} API HTTP ${response.status.value}")
        }
        val release = response.body<ApiReleaseResponse>()
        return ApiFetchResult(release = release, etag = etag)
    }

    override suspend fun fetchLatestTagViaWebRedirect(spec: UpdateChannelSpec): String {
        val headResponse = noRedirectClient.head(spec.webLatestUrl) {
            timeout {
                connectTimeoutMillis = 8_000L
                requestTimeoutMillis = 12_000L
                socketTimeoutMillis = 12_000L
            }
        }
        UpdateChecker.parseTagFromReleasePath(headResponse.headers[HttpHeaders.Location])?.let { return it }

        // 某些节点或代理不支持 HEAD 或直接返回 200 HTML 时，回退 GET 再尝试提取
        val getResponse = noRedirectClient.get(spec.webLatestUrl) {
            timeout {
                connectTimeoutMillis = 8_000L
                requestTimeoutMillis = 12_000L
                socketTimeoutMillis = 12_000L
            }
        }
        UpdateChecker.parseTagFromReleasePath(getResponse.headers[HttpHeaders.Location])?.let { return it }
        if (getResponse.status.isSuccess()) {
            UpdateChecker.parseTagFromReleasePath(getResponse.bodyAsText())?.let { return it }
        }
        throw UpdateChannelException("${spec.displayName} Web HTTP ${getResponse.status.value}")
    }

    override suspend fun probeDownloadUrl(url: String): ProbeResult {
        val headResponse = runCatching {
            httpClient.head(url) {
                timeout {
                    connectTimeoutMillis = 5_000L
                    requestTimeoutMillis = 6_000L
                    socketTimeoutMillis = 6_000L
                }
            }
        }.getOrNull()

        if (headResponse != null && headResponse.status.value in 200..299) {
            return ProbeResult(
                available = true,
                contentLength = headResponse.headers[HttpHeaders.ContentLength]?.toLongOrNull(),
            )
        }

        val rangeResponse = httpClient.get(url) {
            header(HttpHeaders.Range, "bytes=0-0")
            timeout {
                connectTimeoutMillis = 5_000L
                requestTimeoutMillis = 6_000L
                socketTimeoutMillis = 6_000L
            }
        }
        return if (rangeResponse.status.value in 200..299) {
            val size = UpdateChecker.parseContentRangeTotal(rangeResponse.headers[HttpHeaders.ContentRange])
                ?: rangeResponse.headers[HttpHeaders.ContentLength]?.toLongOrNull()
            ProbeResult(available = true, contentLength = size)
        } else {
            ProbeResult(available = false)
        }
    }
}

private data class ParsedSemVer(
    val core: List<Int>,
    val preRelease: List<String>,
) : Comparable<ParsedSemVer> {

    override fun compareTo(other: ParsedSemVer): Int {
        val maxCore = maxOf(core.size, other.core.size)
        for (i in 0 until maxCore) {
            val a = core.getOrElse(i) { 0 }
            val b = other.core.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }

        val thisIsStable = preRelease.isEmpty()
        val otherIsStable = other.preRelease.isEmpty()
        if (thisIsStable && otherIsStable) return 0
        if (thisIsStable) return 1
        if (otherIsStable) return -1

        val maxPre = maxOf(preRelease.size, other.preRelease.size)
        for (i in 0 until maxPre) {
            val a = preRelease.getOrNull(i) ?: return -1
            val b = other.preRelease.getOrNull(i) ?: return 1
            val cmp = comparePreReleaseToken(a, b)
            if (cmp != 0) return cmp
        }
        return 0
    }

    companion object {
        private val TOKEN_SPLIT_REGEX = Regex("""(?<=\D)(?=\d)|(?<=\d)(?=\D)""")

        fun parse(raw: String): ParsedSemVer? {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('+')
                .trim()
            if (cleaned.isEmpty()) return null

            val dashIndex = cleaned.indexOf('-')
            val coreStr = if (dashIndex >= 0) cleaned.substring(0, dashIndex) else cleaned
            val preStr = if (dashIndex >= 0) cleaned.substring(dashIndex + 1) else ""

            val coreParts = coreStr.split('.').map { it.toIntOrNull() ?: return null }
            if (coreParts.isEmpty()) return null

            val preTokens = if (preStr.isBlank()) {
                emptyList()
            } else {
                preStr.split('.', '-')
                    .filter { it.isNotBlank() }
                    .flatMap { it.split(TOKEN_SPLIT_REGEX) }
                    .filter { it.isNotBlank() }
                    .map { it.lowercase() }
            }
            return ParsedSemVer(core = coreParts, preRelease = preTokens)
        }

        private fun comparePreReleaseToken(a: String, b: String): Int {
            val aNum = a.toLongOrNull()
            val bNum = b.toLongOrNull()
            return when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1
                bNum != null -> 1
                else -> a.compareTo(b)
            }
        }
    }
}

/** 单个更新通道不可用；用于触发通道回退，不直接暴露给界面。 */
internal class UpdateChannelException(message: String) : Exception(message)

/** API 通道已在阶梯延迟内成功，内部标记跳过回退请求（避免抛 CancellationException 干扰 select）。 */
private class HedgeSkippedException : Exception("API succeeded before hedge")
