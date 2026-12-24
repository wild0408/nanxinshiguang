package com.wild0408.nanxinshiguang.feature.bulletin.data

import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.common.DefaultAppDispatchers
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import okio.SYSTEM
import kotlin.concurrent.Volatile

@Serializable
internal data class BulletinPersistedState(
    val subscription: BulletinSubscriptionConfig = BulletinSubscriptionConfig(),
    val readIds: Set<String> = emptySet(),
    val notifiedIds: Set<String> = emptySet(),
    val cachedPages: Map<String, BulletinPage> = emptyMap(),
    val pendingBaselineRuleKeys: Set<String> = emptySet(),
)

/** 订阅公告拉取结果（与 Android `SubscribedFeedFetchResult` 对齐）。 */
data class BulletinSubscribedFeedResult(
    val items: List<BulletinItem>,
    val fetchedCategoryIds: Set<String>,
    val failedCategoryIds: Set<String>,
)

/**
 * 跨平台信息公告仓库（对齐 Android `BulletinRepository` / `BulletinViewModel` / `BulletinDetailViewModel` 的共享实现）：
 * - 持久化订阅配置、已读记录、各分类首页缓存与待建基线规则；
 * - 预取/订阅信息流合并跨页缓存、失败分类统计；
 * - 图片与附件磁盘缓存（并发上限、重定向与大小限制由 [BulletinPublicClient] 负责）；
 * - 预览条目、已读 ID、订阅配置均以 StateFlow 暴露给共享 UI。
 */
class SharedBulletinRepository(
    private val client: BulletinDataSource,
    filesDir: Path,
    cacheDir: Path,
    private val dispatchers: AppDispatchers = DefaultAppDispatchers,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val stateStore = JsonFileStore.fromPath(
        path = filesDir / STATE_FILE_NAME,
        serializer = BulletinPersistedState.serializer(),
        dispatchers = dispatchers,
        json = json,
        logTag = TAG,
        fileSystem = fileSystem,
    )
    private val legacySubscriptionStore = JsonFileStore.fromPath(
        path = filesDir / LEGACY_SUBSCRIPTION_FILE_NAME,
        serializer = BulletinSubscriptionConfig.serializer(),
        dispatchers = dispatchers,
        json = json,
        logTag = TAG,
        fileSystem = fileSystem,
    )
    private val imageCacheDir = cacheDir / IMAGE_CACHE_DIR_NAME
    private val attachmentCacheDir = cacheDir / ATTACHMENT_CACHE_DIR_NAME

    private val loadLock = Mutex()
    private val stateLock = Mutex()
    private val subscribedFeedLock = Mutex()
    private val imageSemaphore = Semaphore(MAX_CONCURRENT_IMAGE_DOWNLOADS)
    private val attachmentSemaphore = Semaphore(MAX_CONCURRENT_ATTACHMENT_DOWNLOADS)

    @Volatile
    private var loaded = false

    @Volatile
    private var state: BulletinPersistedState = BulletinPersistedState()

    private var lastSubscribedFeedConfig: BulletinSubscriptionConfig? = null
    private var lastSubscribedFeedItems: List<BulletinItem> = emptyList()

    private val _subscription = MutableStateFlow(BulletinSubscriptionConfig())
    val subscription: StateFlow<BulletinSubscriptionConfig> = _subscription.asStateFlow()

    private val _readIds = MutableStateFlow<Set<String>>(emptySet())
    val readIds: StateFlow<Set<String>> = _readIds.asStateFlow()

    private val _previewItems = MutableStateFlow<List<BulletinItem>>(emptyList())
    val previewItems: StateFlow<List<BulletinItem>> = _previewItems.asStateFlow()

    private val _previewLoading = MutableStateFlow(false)
    val previewLoading: StateFlow<Boolean> = _previewLoading.asStateFlow()

    private val _previewError = MutableStateFlow<String?>(null)
    val previewError: StateFlow<String?> = _previewError.asStateFlow()

    suspend fun ensureLoaded() {
        if (loaded) return
        loadLock.withLock {
            if (loaded) return
            val persisted = stateStore.readOrNull()
            val initial = persisted ?: run {
                val legacy = runCatching { legacySubscriptionStore.readOrNull() }.getOrNull()
                BulletinPersistedState(subscription = legacy ?: BulletinSubscriptionConfig())
            }
            stateLock.withLock {
                state = initial
                publishState(initial)
            }
            loaded = true
            if (persisted == null && initial.subscription.hasRules) {
                runCatching { stateStore.write(initial) }
            }
        }
    }

    /** 获取某分类已缓存首页（不存在返回 null）。 */
    suspend fun cachedPage(categoryId: String): BulletinPage? {
        ensureLoaded()
        return state.cachedPages[categoryId]
    }

    /** 获取订阅规则命中的全部已缓存条目（跨页合并去重，按发布日期倒序）。 */
    suspend fun cachedSubscribedItems(): List<BulletinItem> {
        ensureLoaded()
        val cfg = state.subscription
        if (!cfg.hasRules) return emptyList()
        val merged = linkedMapOf<String, BulletinItem>()
        state.cachedPages.values.forEach { page ->
            page.items.forEach { item ->
                if (cfg.matches(item)) {
                    if (item.id !in merged) merged[item.id] = item
                }
            }
        }
        return merged.values.sortedByDescending { it.publishDate }
    }

    suspend fun fetchCategoryPage(
        category: BulletinCategory,
        pageUrl: String? = null,
    ): BulletinPage {
        ensureLoaded()
        val page = client.fetch(category, pageUrl)
        if (pageUrl == null && page.items.isNotEmpty()) {
            updateState { current ->
                current.copy(cachedPages = current.cachedPages + (category.id to page))
            }
        }
        return page
    }

    suspend fun search(
        keyword: String,
        scope: BulletinSearchScope,
        pageUrl: String? = null,
    ): BulletinPage = client.search(keyword, scope, pageUrl)

    suspend fun fetchSubscribedFeed(): List<BulletinItem> =
        fetchSubscribedFeedWithReport().items

    suspend fun fetchSubscribedFeedWithReport(): BulletinSubscribedFeedResult =
        subscribedFeedLock.withLock {
            ensureLoaded()
            coroutineScope {
                val cfg = state.subscription
                if (!cfg.hasRules) {
                    lastSubscribedFeedConfig = cfg
                    lastSubscribedFeedItems = emptyList()
                    return@coroutineScope BulletinSubscribedFeedResult(
                        items = emptyList(),
                        fetchedCategoryIds = emptySet(),
                        failedCategoryIds = emptySet(),
                    )
                }

                // 保留已有缓存中命中项，避免刷新时把跨页缓存收缩成第一页结果。
                val cachedMatches = linkedMapOf<String, BulletinItem>()
                if (lastSubscribedFeedConfig == cfg) {
                    lastSubscribedFeedItems.forEach { item ->
                        if (cfg.matches(item)) {
                            cachedMatches[item.id] = item
                        }
                    }
                }
                state.cachedPages.values.forEach { page ->
                    page.items.forEach { item ->
                        if (cfg.matches(item)) {
                            cachedMatches[item.id] = item
                        }
                    }
                }

                val categoriesToFetch = buildList {
                    if (cfg.keywords.isNotEmpty() || cfg.categoryIds.isEmpty()) {
                        add(BulletinCategory.ALL)
                    }
                    cfg.categoryIds
                        .map { BulletinCategory.fromId(it) }
                        .filter { it != BulletinCategory.ALL }
                        .take(MAX_SUBSCRIBED_CATEGORIES)
                        .forEach { add(it) }
                }.distinct()

                val fetchedPairs = categoriesToFetch.map { cat ->
                    async {
                        cat.id to runCatching { fetchCategoryPage(cat, null) }.getOrNull()
                    }
                }.awaitAll()

                val fetchedIds = mutableSetOf<String>()
                val failedIds = mutableSetOf<String>()
                val merged = linkedMapOf<String, BulletinItem>()
                fetchedPairs.forEach { (catId, page) ->
                    if (page == null) {
                        failedIds += catId
                    } else {
                        fetchedIds += catId
                        page.items.forEach { item ->
                            if (cfg.matches(item)) {
                                merged[item.id] = item
                            }
                        }
                    }
                }
                cachedMatches.forEach { (id, item) ->
                    if (id !in merged) merged[id] = item
                }

                val result = BulletinSubscribedFeedResult(
                    items = merged.values.sortedByDescending { it.publishDate },
                    fetchedCategoryIds = fetchedIds,
                    failedCategoryIds = failedIds,
                )
                lastSubscribedFeedConfig = cfg
                lastSubscribedFeedItems = result.items
                result
            }
        }

    suspend fun refreshPreview() {
        ensureLoaded()
        if (_previewLoading.value) return
        if (_previewItems.value.isEmpty()) _previewLoading.value = true
        _previewError.value = null
        try {
            if (subscription.value.hasRules) {
                fetchSubscribedFeed()
            } else {
                fetchCategoryPage(BulletinCategory.ALL, null)
            }
            _previewError.value = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (_previewItems.value.isEmpty()) {
                _previewError.value = e.message?.takeIf { it.isNotBlank() } ?: "公告加载失败"
            }
        } finally {
            _previewLoading.value = false
        }
    }

    suspend fun fetchDetail(item: BulletinItem): BulletinDetail {
        markAsRead(item.id)
        return client.fetchDetail(item)
    }

    suspend fun markAsRead(articleId: String) {
        ensureLoaded()
        if (articleId in state.readIds) return
        updateState { current ->
            val trimmed = (current.readIds + articleId).toList().takeLast(MAX_READ_IDS).toSet()
            current.copy(readIds = trimmed)
        }
    }

    suspend fun updateSubscription(
        transform: (BulletinSubscriptionConfig) -> BulletinSubscriptionConfig,
    ): BulletinSubscriptionConfig {
        var updated = state.subscription
        updateState { current ->
            val oldCfg = current.subscription
            updated = transform(oldCfg)

            val activeRuleKeys = buildRuleKeys(updated)
            val retainedPending = current.pendingBaselineRuleKeys.intersect(activeRuleKeys)

            val newRuleKeys = if (!updated.notifyEnabled) {
                emptySet()
            } else if (!oldCfg.notifyEnabled) {
                activeRuleKeys
            } else {
                activeRuleKeys - buildRuleKeys(oldCfg)
            }

            val seededIds = if (newRuleKeys.isNotEmpty()) {
                val newOnlyConfig = configForRuleKeys(updated, newRuleKeys)
                current.cachedPages.values
                    .flatMap { it.items }
                    .filter { newOnlyConfig.matches(it) }
                    .map { it.id }
            } else {
                emptyList()
            }

            val uncachedNewRuleKeys = newRuleKeys.filterTo(mutableSetOf()) { key ->
                when {
                    key.startsWith(RULE_KEY_CAT_PREFIX) -> {
                        val catId = key.removePrefix(RULE_KEY_CAT_PREFIX)
                        current.cachedPages[catId]?.items.isNullOrEmpty()
                    }
                    key.startsWith(RULE_KEY_KW_PREFIX) ->
                        current.cachedPages[BulletinCategory.ALL.id]?.items.isNullOrEmpty()
                    else -> false
                }
            }

            val nextNotified = if (seededIds.isNotEmpty()) {
                (current.notifiedIds + seededIds).toList().takeLast(MAX_NOTIFIED_IDS).toSet()
            } else {
                current.notifiedIds
            }

            current.copy(
                subscription = updated,
                notifiedIds = nextNotified,
                pendingBaselineRuleKeys = retainedPending + uncachedNewRuleKeys,
            )
        }
        return updated
    }

    suspend fun consumePendingBaselines(
        matchedItems: List<BulletinItem>,
        fetchedCategoryIds: Set<String>,
    ): Set<String> {
        ensureLoaded()
        val pending = state.pendingBaselineRuleKeys
        if (pending.isEmpty() || fetchedCategoryIds.isEmpty()) return emptySet()
        val completedKeys = pending.filterTo(mutableSetOf()) { key ->
            when {
                key.startsWith(RULE_KEY_CAT_PREFIX) ->
                    key.removePrefix(RULE_KEY_CAT_PREFIX) in fetchedCategoryIds
                key.startsWith(RULE_KEY_KW_PREFIX) ->
                    BulletinCategory.ALL.id in fetchedCategoryIds
                else -> true
            }
        }
        if (completedKeys.isEmpty()) return emptySet()
        val cfg = state.subscription
        val stableRuleKeys = buildRuleKeys(cfg) - pending
        val stableConfig = configForRuleKeys(cfg, stableRuleKeys)
        val baselineOnlyIds = matchedItems
            .filter { item -> !stableConfig.matches(item) }
            .map { it.id }
            .toSet()
        updateState { current ->
            val nextNotified = if (baselineOnlyIds.isNotEmpty()) {
                (current.notifiedIds + baselineOnlyIds).toList().takeLast(MAX_NOTIFIED_IDS).toSet()
            } else {
                current.notifiedIds
            }
            current.copy(
                notifiedIds = nextNotified,
                pendingBaselineRuleKeys = current.pendingBaselineRuleKeys - completedKeys,
            )
        }
        return baselineOnlyIds
    }

    fun getNotifiedIds(): Set<String> = state.notifiedIds

    suspend fun recordNotifiedIds(ids: Collection<String>) {
        if (ids.isEmpty()) return
        updateState { current ->
            val trimmed = (current.notifiedIds + ids).toList().takeLast(MAX_NOTIFIED_IDS).toSet()
            current.copy(notifiedIds = trimmed)
        }
    }

    /**
     * 读取/下载公告图片字节：磁盘缓存命中直接返回，未命中经并发限流下载后原子落盘。
     * 与 Android `BulletinClient.downloadImage` 使用同一缓存文件名规则，失败抛出简短中文错误。
     */
    suspend fun loadImageBytes(imageUrl: String): ByteArray = withContext(dispatchers.io) {
        val normalized = normalizeCacheUrl(imageUrl)
        val cacheFile = imageCacheDir / "img_${normalized.hashCode().toUInt().toString(16)}.bin"
        readCachedBytes(cacheFile)?.let { return@withContext it }
        imageSemaphore.withPermit {
            readCachedBytes(cacheFile)?.let { return@withPermit it }
            val bytes = client.downloadImageBytes(normalized)
            writeCachedBytes(cacheFile, bytes)
            bytes
        }
    }

    /**
     * 读取/下载公告附件字节：按 Android 规则生成缓存文件名并落盘复用。
     */
    suspend fun loadAttachmentBytes(attachment: BulletinAttachment): ByteArray = withContext(dispatchers.io) {
        val cacheFile = attachmentCacheDir / buildSafeAttachmentFileName(attachment)
        readCachedBytes(cacheFile)?.let { return@withContext it }
        attachmentSemaphore.withPermit {
            readCachedBytes(cacheFile)?.let { return@withPermit it }
            val bytes = client.downloadAttachmentBytes(attachment)
            writeCachedBytes(cacheFile, bytes)
            bytes
        }
    }

    private suspend fun updateState(transform: (BulletinPersistedState) -> BulletinPersistedState) {
        ensureLoaded()
        stateLock.withLock {
            val updated = transform(state)
            state = updated
            publishState(updated)
            runCatching { stateStore.write(updated) }.onFailure { err ->
                AppLog.w(TAG, "保存公告本地状态失败: ${err.message}", err)
            }
        }
    }

    private fun publishState(persisted: BulletinPersistedState) {
        _subscription.value = persisted.subscription
        _readIds.value = persisted.readIds
        _previewItems.value = computePreviewItems(persisted)
    }

    private fun computePreviewItems(persisted: BulletinPersistedState): List<BulletinItem> {
        val cfg = persisted.subscription
        if (cfg.hasRules) {
            val matched = linkedMapOf<String, BulletinItem>()
            persisted.cachedPages.values.forEach { page ->
                page.items.forEach { item ->
                    if (cfg.matches(item)) {
                        if (item.id !in matched) matched[item.id] = item
                    }
                }
            }
            val topMatched = matched.values.sortedByDescending { it.publishDate }.take(3)
            if (topMatched.isNotEmpty()) return topMatched
        }
        return persisted.cachedPages[BulletinCategory.ALL.id]?.items?.take(3).orEmpty()
    }

    private suspend fun readCachedBytes(file: Path): ByteArray? = withContext(dispatchers.io) {
        if (!fileSystem.exists(file)) return@withContext null
        val bytes = runCatching { fileSystem.read(file) { readByteArray() } }.getOrNull()
        bytes?.takeIf { it.isNotEmpty() }
    }

    private suspend fun writeCachedBytes(file: Path, bytes: ByteArray) {
        withContext(dispatchers.io) {
            runCatching {
                file.parent?.let { parent ->
                    if (!fileSystem.exists(parent)) fileSystem.createDirectories(parent)
                }
                val tmp = file.parent?.let { it / "${file.name}.part" } ?: file
                fileSystem.write(tmp) { write(bytes) }
                val moved = runCatching {
                    fileSystem.atomicMove(tmp, file)
                    true
                }.getOrDefault(false)
                if (!moved) {
                    fileSystem.write(file) { write(bytes) }
                    runCatching { if (fileSystem.exists(tmp)) fileSystem.delete(tmp) }
                }
            }.onFailure { err ->
                AppLog.w(TAG, "写入公告缓存文件失败 ${file.name}: ${err.message}")
            }
        }
    }

    private fun normalizeCacheUrl(url: String): String {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true)) return trimmed
        val host = trimmed.substringAfter("://", "").substringBefore('/').substringBefore('?')
            .substringBefore('#').substringBefore(':').lowercase()
        return if (host == "nuist.edu.cn" || host.endsWith(".nuist.edu.cn")) {
            "https://" + trimmed.substring(7)
        } else {
            trimmed
        }
    }

    private fun buildSafeAttachmentFileName(attachment: BulletinAttachment): String {
        val hash = attachment.url.hashCode().toUInt().toString(16)
        val safeBase = attachment.name
            .replace(SAFE_NAME_REGEX, "_")
            .trim()
            .take(48)
            .ifEmpty { "attachment" }
        val ext = attachment.extension.lowercase().takeIf { it.isNotBlank() && it != "file" }
        val withExt = if (ext != null && !safeBase.endsWith(".$ext", ignoreCase = true)) {
            "$safeBase.$ext"
        } else {
            safeBase
        }
        return "${hash}_$withExt"
    }

    private companion object {
        const val TAG = "SharedBulletinRepository"
        const val STATE_FILE_NAME = "bulletin_state_v1.json"
        const val LEGACY_SUBSCRIPTION_FILE_NAME = "bulletin_subscriptions.json"
        const val IMAGE_CACHE_DIR_NAME = "bulletin_images"
        const val ATTACHMENT_CACHE_DIR_NAME = "bulletin_attachments"
        const val MAX_READ_IDS = 500
        const val MAX_NOTIFIED_IDS = 600
        const val MAX_SUBSCRIBED_CATEGORIES = 6
        const val MAX_CONCURRENT_IMAGE_DOWNLOADS = 4
        const val MAX_CONCURRENT_ATTACHMENT_DOWNLOADS = 2
        const val RULE_KEY_CAT_PREFIX = "cat:"
        const val RULE_KEY_KW_PREFIX = "kw:"
        val SAFE_NAME_REGEX = Regex("""[\\/:*?"<>|\r\n]""")

        fun buildRuleKeys(config: BulletinSubscriptionConfig): Set<String> = buildSet {
            config.categoryIds.forEach { add("$RULE_KEY_CAT_PREFIX$it") }
            config.keywords
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .forEach { add("$RULE_KEY_KW_PREFIX$it") }
        }

        fun configForRuleKeys(
            source: BulletinSubscriptionConfig,
            ruleKeys: Set<String>,
        ): BulletinSubscriptionConfig {
            val cats = ruleKeys
                .filter { it.startsWith(RULE_KEY_CAT_PREFIX) }
                .mapTo(mutableSetOf()) { it.removePrefix(RULE_KEY_CAT_PREFIX) }
            val kwSet = ruleKeys
                .filter { it.startsWith(RULE_KEY_KW_PREFIX) }
                .mapTo(mutableSetOf()) { it.removePrefix(RULE_KEY_KW_PREFIX) }
            val kws = source.keywords.filter { it.trim().lowercase() in kwSet }
            return source.copy(categoryIds = cats, keywords = kws)
        }
    }
}
