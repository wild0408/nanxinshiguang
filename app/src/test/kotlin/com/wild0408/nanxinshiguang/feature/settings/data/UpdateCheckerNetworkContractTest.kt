package com.wild0408.nanxinshiguang.feature.settings.data

import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.head
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * SemVer 版本比较逻辑的确定性单测（离线）。
 */
class UpdateVersionCompareTest {

    private val checker = UpdateChecker()

    @Test
    fun detectsNewerVersionsAcrossSegments() {
        assertTrue(checker.isNewerVersion("1.0.4", "1.0.3"))
        assertTrue(checker.isNewerVersion("1.1.0", "1.0.9"))
        assertTrue(checker.isNewerVersion("2.0.0", "1.99.99"))
        assertTrue(checker.isNewerVersion("1.0.10", "1.0.9"))
        assertTrue(checker.isNewerVersion("1.1", "1.0.9"))
        assertTrue(checker.isNewerVersion("v2.2.2", "v2.2.1"))
    }

    @Test
    fun treatsSameOrOlderVersionsAsLatest() {
        assertFalse(checker.isNewerVersion("1.0.4", "1.0.4"))
        assertFalse(checker.isNewerVersion("1.0.3", "1.0.4"))
        assertFalse(checker.isNewerVersion("1.0.3-rc1", "1.0.4"))
    }

    @Test
    fun comparesPrereleaseVersionsAccordingToSemVer() {
        // 同主版本下：正式版 > 预发布版
        assertFalse(checker.isNewerVersion("2.2.1-rc1", "2.2.1"))
        assertFalse(checker.isNewerVersion("2.2.1-rc.1", "2.2.1"))
        assertTrue(checker.isNewerVersion("2.2.1", "2.2.1-rc1"))
        assertTrue(checker.isNewerVersion("2.2.1", "2.2.1-rc.1"))
        // 预发布之间比较
        assertTrue(checker.isNewerVersion("2.2.1-rc2", "2.2.1-rc1"))
        assertTrue(checker.isNewerVersion("2.2.1-rc.10", "2.2.1-rc.2"))
        assertTrue(checker.isNewerVersion("2.2.1-rc1", "2.2.1-beta2"))
        // 更高主版本的预发布仍高于旧正式版
        assertTrue(checker.isNewerVersion("2.3.0-rc1", "2.2.1"))
        // 忽略 +build 元数据
        assertFalse(checker.isNewerVersion("2.2.1+20261202", "2.2.1"))
    }

    @Test
    fun rejectsMalformedVersionStringsGracefully() {
        assertFalse(checker.isNewerVersion("v", "1.0.4"))
        assertFalse(checker.isNewerVersion("", "1.0.4"))
        assertFalse(checker.isNewerVersion("invalid", "1.0.4"))
    }
}

/**
 * 渠道配置、ABI 选包、路径解析与 Markdown 清洗单测（离线）。
 */
class UpdateFallbackHelpersTest {

    private val checker = UpdateChecker()

    @Test
    fun extractsTagFromRedirectLocationOrHtml() {
        assertEquals(
            "v2.2.1",
            UpdateChecker.parseTagFromReleasePath("https://gitee.com/anonymous-001/nanxinshiguang/releases/tag/v2.2.1"),
        )
        assertEquals(
            "v2.2.1",
            UpdateChecker.parseTagFromReleasePath("https://github.com/wild0408/nanxinshiguang/releases/tag/v2.2.1"),
        )
        assertEquals(
            "v2.2.1",
            UpdateChecker.parseTagFromReleasePath("""<a href="/anonymous-001/nanxinshiguang/releases/tag/v2.2.1">v2.2.1</a>"""),
        )
        assertNull(UpdateChecker.parseTagFromReleasePath(""))
        assertNull(UpdateChecker.parseTagFromReleasePath("https://github.com/wild0408/nanxinshiguang/releases"))
        assertNull(UpdateChecker.parseTagFromReleasePath("https://gitee.com/anonymous-001/nanxinshiguang/releases/tag/"))
    }

    @Test
    fun buildsAssetUrlsForBothGiteeAndGitHub() {
        val giteeAssets = checker.buildReleaseAssetUrls("v2.2.1", UpdateChannelSpec.GITEE)
        assertEquals(3, giteeAssets.size)
        assertEquals(
            "https://gitee.com/anonymous-001/nanxinshiguang/releases/download/v2.2.1/nanxinshiguang-v2.2.1-arm64-v8a-release.apk",
            giteeAssets.first().downloadUrl,
        )

        val githubAssets = checker.buildReleaseAssetUrls("2.2.1", UpdateChannelSpec.GITHUB)
        assertEquals("nanxinshiguang-v2.2.1-arm64-v8a-release.apk", githubAssets.first().name)
        assertEquals(
            "https://github.com/wild0408/nanxinshiguang/releases/download/2.2.1/nanxinshiguang-v2.2.1-arm64-v8a-release.apk",
            githubAssets.first().downloadUrl,
        )
    }

    @Test
    fun selectsAbiByDevicePriorityWithoutCrossArchFallback() {
        val release = ApiReleaseResponse(
            tagName = "v2.2.1",
            assets = listOf(
                ApiAsset("nanxinshiguang-v2.2.1-armeabi-v7a-release.apk", "https://example/v7a.apk", 4_000_000L),
                ApiAsset("nanxinshiguang-v2.2.1-x86_64-release.apk", "https://example/x86_64.apk", 4_500_000L),
            ),
        )

        // 64 位设备缺少 arm64-v8a 时，按设备支持列表降级到 armeabi-v7a
        val matched = PlatformUpdateStrategy.parseTargetAsset(release, listOf("arm64-v8a", "armeabi-v7a"))
        assertEquals("armeabi-v7a", matched?.matchedAbi)
        assertEquals("https://example/v7a.apk", matched?.asset?.downloadUrl)

        // x86 设备无兼容包且无 universal 包时，必须返回 null（绝不误推 armeabi-v7a 或 x86_64）
        val unsupported = PlatformUpdateStrategy.parseTargetAsset(release, listOf("x86"))
        assertNull(unsupported)

        // 含 universal 包时回退到 universal
        val withUniversal = release.copy(
            assets = release.assets + ApiAsset("nanxinshiguang-v2.2.1-universal-release.apk", "https://example/uni.apk"),
        )
        val uniMatched = PlatformUpdateStrategy.parseTargetAsset(withUniversal, listOf("x86"))
        assertEquals("universal", uniMatched?.matchedAbi)
        assertEquals("https://example/uni.apk", uniMatched?.asset?.downloadUrl)
    }

    @Test
    fun cleansMarkdownChangelogForReadableDisplay() {
        val raw = """
            <!-- comment -->
            ## v2.2.1
            ### ✨ 体验优化
            - **周课表优化**：支持 `BlurBottomSheet` 与 [发布页](https://gitee.com/anonymous-001/nanxinshiguang)
        """.trimIndent()
        val cleaned = UpdateChecker.formatChangelogForDisplay(raw)
        assertFalse(cleaned.contains("##"))
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("<!--"))
        assertTrue(cleaned.contains("• 周课表优化：支持 BlurBottomSheet 与 发布页"))
    }
}

/**
 * 离线状态机测试：验证阶梯竞速、立即取消、ETag 304、预发布过滤、探测降级与断网预检。
 */
class UpdateCheckerFlowTest {

    @Test
    fun returnsOfflineErrorImmediatelyWithoutCallingTransport(): Unit = runBlocking {
        val apiCalls = AtomicInteger(0)
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { _, _ ->
                    apiCalls.incrementAndGet()
                    error("should not be called")
                },
            ),
            networkChecker = { false },
        )

        val result = checker.checkUpdate("2.2.0", UpdateSource.GITEE)
        val error = assertIs<UpdateStatus.Error>(result)
        assertEquals(UpdateSource.GITEE, error.source)
        assertEquals(UpdateChannelSpec.GITEE.releasesPageUrl, error.fallbackPageUrl)
        assertEquals(0, apiCalls.get())
    }

    @Test
    fun fastApiSuccessSkipsWebFallbackCompletely(): Unit = runBlocking {
        val webCalls = AtomicInteger(0)
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { _, _ ->
                    ApiFetchResult(
                        release = ApiReleaseResponse(
                            tagName = "v2.3.0",
                            body = "### 新功能\n- **Gitee 更新渠道**",
                            assets = listOf(
                                ApiAsset(
                                    name = "nanxinshiguang-v2.3.0-arm64-v8a-release.apk",
                                    downloadUrl = "https://gitee.com/anonymous-001/nanxinshiguang/releases/download/v2.3.0/nanxinshiguang-v2.3.0-arm64-v8a-release.apk",
                                    size = 5_242_880L,
                                ),
                            ),
                        ),
                        etag = "\"etag-230\"",
                    )
                },
                onWeb = {
                    webCalls.incrementAndGet()
                    "v2.3.0"
                },
            ),
            hedgeDelayMs = 200L,
        )

        val result = checker.checkUpdate("2.2.1", UpdateSource.GITEE)
        val found = assertIs<UpdateStatus.Found>(result)
        assertEquals("v2.3.0", found.versionName)
        assertEquals(UpdateSource.GITEE, found.source)
        assertEquals("arm64-v8a", found.matchedAbi)
        assertEquals(5_242_880L, found.assetSizeBytes)
        assertTrue(found.isDirectDownload)
        assertEquals("https://gitee.com/anonymous-001/nanxinshiguang/releases/tag/v2.3.0", found.releasePageUrl)
        assertEquals(0, webCalls.get(), "主通道快速成功时不应触发回退请求")
    }

    @Test
    fun apiRateLimitFallsBackImmediatelyAndDowngradesToReleasePageWhenProbeFails(): Unit = runBlocking {
        val probeCalls = AtomicInteger(0)
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { spec, _ -> throw UpdateChannelException("${spec.displayName} API HTTP 403") },
                onWeb = { "v2.3.0" },
                onProbe = {
                    probeCalls.incrementAndGet()
                    ProbeResult(available = false)
                },
            ),
            hedgeDelayMs = 5_000L,
        )

        val result = checker.checkUpdate("2.2.1", UpdateSource.GITHUB)
        val found = assertIs<UpdateStatus.Found>(result)
        assertEquals("v2.3.0", found.versionName)
        assertEquals(UpdateSource.GITHUB, found.source)
        assertFalse(found.isDirectDownload)
        assertEquals("https://github.com/wild0408/nanxinshiguang/releases/tag/v2.3.0", found.targetUrl)
        assertEquals(1, probeCalls.get())
    }

    @Test
    fun webFallbackSkipsApkProbeWhenAlreadyLatest(): Unit = runBlocking {
        val probeCalls = AtomicInteger(0)
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { _, _ -> throw UpdateChannelException("API HTTP 403") },
                onWeb = { "v2.2.1" },
                onProbe = {
                    probeCalls.incrementAndGet()
                    ProbeResult(available = true)
                },
            ),
        )

        val result = checker.checkUpdate("2.2.1", UpdateSource.GITEE)
        assertIs<UpdateStatus.Latest>(result)
        assertEquals(0, probeCalls.get(), "当前已是最新版本时不应发 APK 探测请求")
    }

    @Test
    fun slowApiIsSupersededByFasterWebFallbackWithoutWaitingFullTimeout(): Unit = runBlocking {
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { _, _ ->
                    delay(10_000L)
                    ApiFetchResult(ApiReleaseResponse(tagName = "v2.3.0"))
                },
                onWeb = { "v2.3.0" },
                onProbe = { ProbeResult(available = true, contentLength = 4_500_000L) },
            ),
            hedgeDelayMs = 40L,
            apiGraceAfterWebMs = 40L,
        )

        val start = System.currentTimeMillis()
        val result = checker.checkUpdate("2.2.1", UpdateSource.GITEE)
        val elapsed = System.currentTimeMillis() - start

        val found = assertIs<UpdateStatus.Found>(result)
        assertEquals("v2.3.0", found.versionName)
        assertTrue(found.isDirectDownload)
        assertEquals(4_500_000L, found.assetSizeBytes)
        assertTrue(elapsed < 2_000L, "回退先行成功时应立即取消挂起的主通道，实际耗时 ${elapsed}ms")
    }

    @Test
    fun reusesCachedReleaseOnHttp304NotModified(): Unit = runBlocking {
        val seenIfNoneMatch = mutableListOf<String?>()
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { _, ifNoneMatch ->
                    seenIfNoneMatch += ifNoneMatch
                    if (ifNoneMatch == "\"v230\"") {
                        ApiFetchResult(release = null, etag = "\"v230\"", notModified = true)
                    } else {
                        ApiFetchResult(
                            release = ApiReleaseResponse(tagName = "v2.3.0", body = "cached body"),
                            etag = "\"v230\"",
                        )
                    }
                },
            ),
        )

        val first = assertIs<UpdateStatus.Found>(checker.checkUpdate("2.2.1", UpdateSource.GITEE))
        val second = assertIs<UpdateStatus.Found>(checker.checkUpdate("2.2.1", UpdateSource.GITEE))
        assertEquals("v2.3.0", first.versionName)
        assertEquals("v2.3.0", second.versionName)
        assertEquals(listOf(null, "\"v230\""), seenIfNoneMatch)
    }

    @Test
    fun ignoresPrereleaseFromApiChannel(): Unit = runBlocking {
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { _, _ ->
                    ApiFetchResult(
                        release = ApiReleaseResponse(
                            tagName = "v2.3.0-rc1",
                            prerelease = true,
                        ),
                    )
                },
            ),
        )

        val result = checker.checkUpdate("2.2.1", UpdateSource.GITEE)
        assertIs<UpdateStatus.Latest>(result)
    }
}

/**
 * 应用内下载、SHA-256 摘要解析与 APK 安全性校验的离线单元测试。
 */
class UpdateDownloaderAndVerifierTest {

    private val samplePayload = "nanxinshiguang-fake-apk-binary-payload-v2.2.1".toByteArray()

    @Test
    fun parsesSha256FromDigestHeaderAndChecksumFiles() {
        val hex = "3dd6fb5802a2c9c076090086294f21d7350fe03ce456069b16c98713a8464c25"
        assertEquals(hex, UpdateChecker.parseSha256Digest("sha256:$hex"))
        assertEquals(hex, UpdateChecker.parseSha256Digest("SHA256:${hex.uppercase()}"))
        assertNull(UpdateChecker.parseSha256Digest("sha256:not-a-valid-hex"))

        val sums = """
            89cee4f4cd46ea67cb8444c129d44eb8fed52c770cde0488fe23d889a39734cc  nanxinshiguang-v2.2.1-x86_64-release.apk
            $hex  nanxinshiguang-v2.2.1-arm64-v8a-release.apk
        """.trimIndent()
        assertEquals(hex, UpdateChecker.parseSha256FromText(sums, "nanxinshiguang-v2.2.1-arm64-v8a-release.apk"))
        assertEquals(hex, UpdateChecker.parseSha256FromText(hex, "any.apk"))
    }

    @Test
    fun downloadVerifiesSha256AndReusesVerifiedCache(): Unit = runBlocking {
        val tempDir = Files.createTempDirectory("update-dl-pass").toFile()
        try {
            val probeFile = File(tempDir, "probe.bin").apply { writeBytes(samplePayload) }
            val expectedHash = UpdateApkVerifier.computeFileSha256(probeFile)
            probeFile.delete()

            val downloadCalls = AtomicInteger(0)
            val downloader = UpdateDownloader(
                transport = FakeDownloadTransport(
                    onDownload = { _, partFile, _, onProgress ->
                        downloadCalls.incrementAndGet()
                        partFile.writeBytes(samplePayload)
                        onProgress(samplePayload.size.toLong(), samplePayload.size.toLong(), 1024L)
                    },
                ),
                updatesDirProvider = { tempDir },
                packageNameProvider = { "com.wild0408.nanxinshiguang" },
                minVersionCodeProvider = { 15L },
                archiveInspector = ApkArchiveInspector {
                    ApkArchiveInfo("com.wild0408.nanxinshiguang", 16L, "2.2.1")
                },
            )

            val found = UpdateStatus.Found(
                versionName = "v2.2.1",
                changelog = "优化",
                targetUrl = "https://gitee.com/anonymous-001/nanxinshiguang/releases/download/v2.2.1/nanxinshiguang-v2.2.1-arm64-v8a-release.apk",
                releasePageUrl = "https://gitee.com/anonymous-001/nanxinshiguang/releases/tag/v2.2.1",
                isDirectDownload = true,
                source = UpdateSource.GITEE,
                matchedAbi = "arm64-v8a",
                assetSizeBytes = samplePayload.size.toLong(),
                assetFileName = "nanxinshiguang-v2.2.1-arm64-v8a-release.apk",
                expectedSha256 = expectedHash,
            )

            val states = mutableListOf<UpdateDownloadState>()
            val first = assertIs<UpdateDownloadState.ReadyToInstall>(
                downloader.downloadAndVerify(found) { states += it },
            )
            assertTrue(first.sha256Verified)
            assertEquals(expectedHash, first.actualSha256)
            assertTrue(File(first.apkFilePath).exists())
            assertEquals(1, downloadCalls.get())

            // 二次触发应直接命中已校验本地缓存，不再重复下载
            val second = assertIs<UpdateDownloadState.ReadyToInstall>(
                downloader.downloadAndVerify(found) {},
            )
            assertEquals(first.apkFilePath, second.apkFilePath)
            assertEquals(1, downloadCalls.get())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun rejectsTamperedSha256AndDeletesCorruptedFile(): Unit = runBlocking {
        val tempDir = Files.createTempDirectory("update-dl-mismatch").toFile()
        try {
            val downloader = UpdateDownloader(
                transport = FakeDownloadTransport(
                    onDownload = { _, partFile, _, _ -> partFile.writeBytes(samplePayload) },
                ),
                updatesDirProvider = { tempDir },
                archiveInspector = ApkArchiveInspector {
                    ApkArchiveInfo("com.wild0408.nanxinshiguang", 16L, "2.2.1")
                },
            )

            val found = UpdateStatus.Found(
                versionName = "v2.2.1",
                changelog = "",
                targetUrl = "https://example/app.apk",
                releasePageUrl = "https://example/releases",
                isDirectDownload = true,
                assetFileName = "nanxinshiguang-v2.2.1-arm64-v8a-release.apk",
                expectedSha256 = "0".repeat(64),
            )

            val failed = assertIs<UpdateDownloadState.Failed>(downloader.downloadAndVerify(found) {})
            assertTrue(failed.message.contains("SHA-256"))
            assertFalse(File(tempDir, "nanxinshiguang-v2.2.1-arm64-v8a-release.apk").exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun rejectsMismatchedPackageNameOrDowngradeVersionCode(): Unit = runBlocking {
        val tempDir = Files.createTempDirectory("update-dl-pkg").toFile()
        try {
            val wrongPkgDownloader = UpdateDownloader(
                transport = FakeDownloadTransport(
                    onDownload = { _, partFile, _, _ -> partFile.writeBytes(samplePayload) },
                ),
                updatesDirProvider = { tempDir },
                packageNameProvider = { "com.wild0408.nanxinshiguang" },
                minVersionCodeProvider = { 15L },
                archiveInspector = ApkArchiveInspector {
                    ApkArchiveInfo("com.evil.spoof", 99L, "9.9.9")
                },
            )
            val found = UpdateStatus.Found(
                versionName = "v2.2.1",
                changelog = "",
                targetUrl = "https://example/app.apk",
                releasePageUrl = "https://example/releases",
                isDirectDownload = true,
                assetFileName = "nanxinshiguang-v2.2.1-arm64-v8a-release.apk",
            )
            val pkgFail = assertIs<UpdateDownloadState.Failed>(wrongPkgDownloader.downloadAndVerify(found) {})
            assertTrue(pkgFail.message.contains("标识不匹配"))

            val downgradeDownloader = UpdateDownloader(
                transport = FakeDownloadTransport(
                    onDownload = { _, partFile, _, _ -> partFile.writeBytes(samplePayload) },
                ),
                updatesDirProvider = { tempDir },
                packageNameProvider = { "com.wild0408.nanxinshiguang" },
                minVersionCodeProvider = { 16L },
                archiveInspector = ApkArchiveInspector {
                    ApkArchiveInfo("com.wild0408.nanxinshiguang", 15L, "2.2.0")
                },
            )
            val downgradeFail = assertIs<UpdateDownloadState.Failed>(downgradeDownloader.downloadAndVerify(found) {})
            assertTrue(downgradeFail.message.contains("低于当前应用"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun giteeDownloadUsesCrossChannelGitHubDigestWhenAvailable(): Unit = runBlocking {
        val tempDir = Files.createTempDirectory("update-dl-cross").toFile()
        try {
            val probeFile = File(tempDir, "probe.bin").apply { writeBytes(samplePayload) }
            val expectedHash = UpdateApkVerifier.computeFileSha256(probeFile)
            probeFile.delete()

            val downloader = UpdateDownloader(
                transport = FakeDownloadTransport(
                    onDownload = { _, partFile, _, _ -> partFile.writeBytes(samplePayload) },
                    onGitHubDigest = { _, _ -> "sha256:$expectedHash" },
                ),
                updatesDirProvider = { tempDir },
                archiveInspector = ApkArchiveInspector {
                    ApkArchiveInfo("com.wild0408.nanxinshiguang", 16L, "2.2.1")
                },
            )

            val found = UpdateStatus.Found(
                versionName = "v2.2.1",
                changelog = "",
                targetUrl = "https://gitee.com/anonymous-001/nanxinshiguang/releases/download/v2.2.1/nanxinshiguang-v2.2.1-arm64-v8a-release.apk",
                releasePageUrl = "https://gitee.com/anonymous-001/nanxinshiguang/releases/tag/v2.2.1",
                isDirectDownload = true,
                source = UpdateSource.GITEE,
                assetFileName = "nanxinshiguang-v2.2.1-arm64-v8a-release.apk",
            )

            val ready = assertIs<UpdateDownloadState.ReadyToInstall>(downloader.downloadAndVerify(found) {})
            assertTrue(ready.sha256Verified)
            assertEquals(expectedHash, ready.actualSha256)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}

private class FakeDownloadTransport(
    private val onDownload: suspend (String, File, Long, (Long, Long, Long) -> Unit) -> Unit = { _, _, _, _ -> },
    private val onFetchText: suspend (String) -> String? = { null },
    private val onGitHubDigest: suspend (String, String) -> String? = { _, _ -> null },
) : UpdateDownloadTransport {
    override suspend fun downloadToFile(
        url: String,
        partFile: File,
        expectedTotalBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit,
    ) = onDownload(url, partFile, expectedTotalBytes, onProgress)

    override suspend fun fetchTextOrNull(url: String): String? = onFetchText(url)

    override suspend fun fetchGitHubAssetSha256OrNull(tag: String, fileName: String): String? =
        onGitHubDigest(tag, fileName)
}

/**
 * 启动期低频自动检查协调器单测（24h 节流、首次弹窗 + 保留红点、忽略版本、失败静默重试）。
 */
class UpdateCoordinatorAutoCheckTest {

    @Test
    fun autoCheckPromptsOnceKeepsRedDotAndRespects24HourThrottle(): Unit = runBlocking {
        var now = 1_000_000L
        val prefs = InMemoryUpdatePrefsStore()
        val apiCalls = AtomicInteger(0)
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { _, _ ->
                    apiCalls.incrementAndGet()
                    ApiFetchResult(
                        ApiReleaseResponse(
                            tagName = "v2.2.1",
                            body = "更新内容",
                            assets = listOf(
                                ApiAsset("nanxinshiguang-v2.2.1-arm64-v8a-release.apk", "https://gitee.com/test.apk", 1024L),
                            ),
                        ),
                    )
                },
            ),
        )
        val coordinator = UpdateCoordinator(
            prefsStore = prefs,
            updateChecker = checker,
            updateDownloader = UpdateDownloader(),
            nowProvider = { now },
            autoCheckDelayMs = 0L,
        )

        // 1. 首次自动检查：弹出全局面板 + 点亮红点
        coordinator.runAutoCheckInternal("2.2.0")
        assertEquals(1, apiCalls.get())
        assertEquals("v2.2.1", coordinator.autoPromptUpdate.value?.versionName)
        assertEquals("v2.2.1", coordinator.badgeUpdate.value?.versionName)

        // 2. 关闭弹窗（不忽略）：弹窗关闭，但红点保留
        coordinator.dismissAutoPrompt()
        assertNull(coordinator.autoPromptUpdate.value)
        assertEquals("v2.2.1", coordinator.badgeUpdate.value?.versionName)

        // 3. 12 小时内再次触发：命中 24h 节流，不发网络请求
        now += 12L * 60L * 60L * 1000L
        coordinator.runAutoCheckInternal("2.2.0")
        assertEquals(1, apiCalls.get())

        // 4. 超过 24 小时再次触发：发检查，同版本不重复强弹窗，但保持红点
        now += 13L * 60L * 60L * 1000L
        coordinator.runAutoCheckInternal("2.2.0")
        assertEquals(2, apiCalls.get())
        assertNull(coordinator.autoPromptUpdate.value)
        assertEquals("v2.2.1", coordinator.badgeUpdate.value?.versionName)

        // 5. 忽略此版本：清空红点与弹窗，后续自动检查也不再打扰
        coordinator.ignoreVersion("v2.2.1")
        assertNull(coordinator.badgeUpdate.value)
        now += 25L * 60L * 60L * 1000L
        coordinator.runAutoCheckInternal("2.2.0")
        assertNull(coordinator.autoPromptUpdate.value)
        assertNull(coordinator.badgeUpdate.value)
    }

    @Test
    fun autoCheckSkipsWhenDisabledOrRetriesSilentlyAfterNetworkError(): Unit = runBlocking {
        var now = 2_000_000L
        val prefs = InMemoryUpdatePrefsStore(autoCheckEnabled = false)
        val apiCalls = AtomicInteger(0)
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { _, _ ->
                    apiCalls.incrementAndGet()
                    throw UpdateChannelException("HTTP 503")
                },
                onWeb = { throw UpdateChannelException("HTTP 503") },
            ),
        )
        val coordinator = UpdateCoordinator(
            prefsStore = prefs,
            updateChecker = checker,
            updateDownloader = UpdateDownloader(),
            nowProvider = { now },
            autoCheckDelayMs = 0L,
        )

        // 关闭开关时直接跳过
        coordinator.runAutoCheckInternal("2.2.0")
        assertEquals(0, apiCalls.get())

        // 打开开关但网络异常：静默失败，不污染 UI 状态，也不写入节流时间戳以便下次重试
        prefs.setAutoCheckEnabled(true)
        coordinator.runAutoCheckInternal("2.2.0")
        assertEquals(1, apiCalls.get())
        assertIs<UpdateStatus.Idle>(coordinator.updateStatus.value)
        assertEquals(0L, prefs.readSnapshot().lastAutoCheckAtMs)
    }

    @Test
    fun restoresRedDotAcrossColdRestartWithoutRePromptingAndClearsAfterUpgrade(): Unit = runBlocking {
        var now = 3_000_000L
        val prefs = InMemoryUpdatePrefsStore()
        val apiCalls = AtomicInteger(0)
        val checker = UpdateChecker(
            transport = FakeUpdateTransport(
                onApi = { _, _ ->
                    apiCalls.incrementAndGet()
                    ApiFetchResult(
                        ApiReleaseResponse(
                            tagName = "v2.2.1",
                            body = "更新内容",
                            assets = listOf(
                                ApiAsset("nanxinshiguang-v2.2.1-arm64-v8a-release.apk", "https://gitee.com/test.apk", 1024L),
                            ),
                        ),
                    )
                },
            ),
        )

        // 首次冷启动：发现 v2.2.1，弹窗 + 点亮红点 + 持久化缓存
        val firstSession = UpdateCoordinator(prefs, checker, UpdateDownloader(), nowProvider = { now }, autoCheckDelayMs = 0L)
        firstSession.runAutoCheckInternal("2.2.0")
        assertEquals("v2.2.1", firstSession.autoPromptUpdate.value?.versionName)
        assertEquals("v2.2.1", firstSession.badgeUpdate.value?.versionName)
        firstSession.dismissAutoPrompt()

        // 模拟杀进程后 1 小时二次冷启动（新建 Coordinator 实例，内存全空）
        now += 60L * 60L * 1000L
        val secondSession = UpdateCoordinator(prefs, checker, UpdateDownloader(), nowProvider = { now }, autoCheckDelayMs = 0L)
        secondSession.restoreCachedBadgeInternal("2.2.0")
        secondSession.runAutoCheckInternal("2.2.0")
        // 命中 24h 节流，不重发请求、不再强弹窗，但红点与更新详情立即恢复
        assertEquals(1, apiCalls.get())
        assertNull(secondSession.autoPromptUpdate.value)
        assertEquals("v2.2.1", secondSession.badgeUpdate.value?.versionName)
        assertEquals("v2.2.1", (secondSession.updateStatus.value as? UpdateStatus.Found)?.versionName)

        // 模拟用户升级到 v2.2.1 后冷启动：自动清除过期缓存与红点
        val upgradedSession = UpdateCoordinator(prefs, checker, UpdateDownloader(), nowProvider = { now }, autoCheckDelayMs = 0L)
        upgradedSession.restoreCachedBadgeInternal("2.2.1")
        assertNull(upgradedSession.badgeUpdate.value)
        assertEquals("", prefs.readSnapshot().cachedFoundUpdateJson)
    }
}

private class InMemoryUpdatePrefsStore(
    private var source: UpdateSource = UpdateSource.GITEE,
    private var autoCheckEnabled: Boolean = true,
    private var lastAutoCheckAtMs: Long = 0L,
    private var ignoredVersion: String = "",
    private var lastPromptedVersion: String = "",
    private var cachedFoundUpdateJson: String = "",
) : UpdatePrefsStore {
    override suspend fun readSnapshot() = UpdatePrefsSnapshot(
        source = source,
        autoCheckEnabled = autoCheckEnabled,
        lastAutoCheckAtMs = lastAutoCheckAtMs,
        ignoredVersion = ignoredVersion,
        lastPromptedVersion = lastPromptedVersion,
        cachedFoundUpdateJson = cachedFoundUpdateJson,
    )

    override suspend fun setSource(source: UpdateSource) { this.source = source }
    override suspend fun setAutoCheckEnabled(enabled: Boolean) { this.autoCheckEnabled = enabled }
    override suspend fun updateLastAutoCheckAtMs(timestampMs: Long) { this.lastAutoCheckAtMs = timestampMs }
    override suspend fun setIgnoredVersion(versionName: String) { this.ignoredVersion = versionName }
    override suspend fun setLastPromptedVersion(versionName: String) { this.lastPromptedVersion = versionName }
    override suspend fun setCachedFoundUpdateJson(json: String) { this.cachedFoundUpdateJson = json }
}

private class FakeUpdateTransport(
    private val onApi: suspend (UpdateChannelSpec, String?) -> ApiFetchResult = { _, _ ->
        throw UpdateChannelException("api disabled")
    },
    private val onWeb: suspend (UpdateChannelSpec) -> String = {
        throw UpdateChannelException("web disabled")
    },
    private val onProbe: suspend (String) -> ProbeResult = { ProbeResult(available = true) },
) : UpdateTransport {
    override suspend fun fetchLatestApi(spec: UpdateChannelSpec, ifNoneMatch: String?): ApiFetchResult =
        onApi(spec, ifNoneMatch)

    override suspend fun fetchLatestTagViaWebRedirect(spec: UpdateChannelSpec): String =
        onWeb(spec)

    override suspend fun probeDownloadUrl(url: String): ProbeResult =
        onProbe(url)
}

/**
 * 检查更新的网络契约测试（**需要联网**）。
 * 覆盖 Gitee 与 GitHub 两个渠道的 API 与 Web 302 跳转契约。
 * 离线/CI 环境可通过 `-DskipUpdateNetworkTests=true` 或环境变量
 * `SKIP_UPDATE_NETWORK_TESTS=true` 跳过（CI 默认跳过，避免 Gitee 地域访问波动导致门禁抖动）。
 */
class UpdateCheckerNetworkContractTest {

    private fun shouldRun(): Boolean =
        !java.lang.Boolean.getBoolean("skipUpdateNetworkTests") &&
            System.getenv("SKIP_UPDATE_NETWORK_TESTS") != "true"

    @Test
    fun giteeChannelApiAndWebRedirectContractsHold() = runBlocking {
        if (!shouldRun()) return@runBlocking
        val spec = UpdateChannelSpec.GITEE

        val apiResp = UpdateChecker.defaultHttpClient.get(spec.apiLatestUrl) {
            header(HttpHeaders.Accept, spec.apiAcceptHeader)
        }
        assertTrue(
            apiResp.status.value == 200 || apiResp.status.value == 403 || apiResp.status.value == 429,
            "Gitee API 预期 200 或限流状态，实际 ${apiResp.status.value}",
        )
        if (apiResp.status.value == 200) {
            val release = apiResp.body<ApiReleaseResponse>()
            assertTrue(release.tagName.isNotBlank(), "Gitee tag_name 不应为空")
            assertTrue(release.assets.any { it.name.endsWith(".apk") }, "Gitee 发布资产应包含 APK")
        }

        val checker = UpdateChecker(deviceAbisProvider = { listOf("arm64-v8a", "armeabi-v7a") })
        val status = checker.checkUpdate(currentVersionName = "1.0.0", source = UpdateSource.GITEE)
        assertIs<UpdateStatus.Found>(status, "Gitee 渠道从 1.0.0 检查应发现新版本，实际：$status")
        assertTrue(status.isDirectDownload, "Gitee 渠道应匹配到 arm64-v8a 直链")
    }

    @Test
    fun githubChannelApiOrWebFallbackContractsHold() = runBlocking {
        if (!shouldRun()) return@runBlocking
        val spec = UpdateChannelSpec.GITHUB

        val apiResp = UpdateChecker.defaultHttpClient.get(spec.apiLatestUrl) {
            header(HttpHeaders.Accept, spec.apiAcceptHeader)
        }
        assertTrue(
            apiResp.status.value == 200 || apiResp.status.value == 403,
            "GitHub API 预期 200 或被匿名限流时的 403，实际 ${apiResp.status.value}",
        )
        if (apiResp.status.value == 200) {
            val release = apiResp.body<ApiReleaseResponse>()
            assertTrue(release.tagName.isNotBlank(), "GitHub tag_name 不应为空")
            assertTrue(release.assets.any { it.name.endsWith(".apk") }, "GitHub 发布资产应包含 APK")
        }

        val checker = UpdateChecker(deviceAbisProvider = { listOf("arm64-v8a", "armeabi-v7a") })
        val status = checker.checkUpdate(currentVersionName = "1.0.0", source = UpdateSource.GITHUB)
        assertIs<UpdateStatus.Found>(status, "GitHub 渠道从 1.0.0 检查应发现新版本，实际：$status")
    }

    @Test
    fun giteeConstructedApkUrlIsDownloadable() = runBlocking {
        if (!shouldRun()) return@runBlocking
        val checker = UpdateChecker()
        val apiResp = UpdateChecker.defaultHttpClient.get(UpdateChannelSpec.GITEE.apiLatestUrl) {
            header(HttpHeaders.Accept, UpdateChannelSpec.GITEE.apiAcceptHeader)
        }
        if (apiResp.status.value != 200) return@runBlocking
        val tag = apiResp.body<ApiReleaseResponse>().tagName
        val asset = checker.buildReleaseAssetUrls(tag, UpdateChannelSpec.GITEE)
            .first { it.name.contains("arm64-v8a") }
        val probe = UpdateChecker.defaultHttpClient.head(asset.downloadUrl)
        assertTrue(
            probe.status.value in 200..299,
            "Gitee 构造直链应可访问，实际 HTTP ${probe.status.value}：${asset.downloadUrl}",
        )
    }
}
