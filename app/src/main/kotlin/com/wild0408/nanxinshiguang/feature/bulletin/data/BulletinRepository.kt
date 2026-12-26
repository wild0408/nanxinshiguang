package com.wild0408.nanxinshiguang.feature.bulletin.data

import com.wild0408.nanxinshiguang.core.common.AppCoroutineScope
import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.WidgetRefreshTrigger
import com.wild0408.nanxinshiguang.core.storage.JsonFileStore
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okio.Path
import org.koin.core.annotation.Named
import org.koin.core.annotation.Single
import java.io.File

/**
 * 后台巡检拉取结果，区分成功分类、失败分类与最终命中列表，便于准确做基线消费与日志诊断。
 */
data class SubscribedFeedFetchResult(
    val items: List<BulletinItem>,
    val fetchedCategoryIds: Set<String>,
    val failedCategoryIds: Set<String>,
)

/**
 * 信息公告仓库：统一管理本地缓存、已读记录、分类/关键词订阅配置与后台刷新协调。
 */
@Single
class BulletinRepository(
    @Named("FilesDir") private val filesDir: Path,
    @Named("CacheDir") private val cacheDir: Path,
    private val client: BulletinPublicClient,
    private val widgetRefreshTrigger: WidgetRefreshTrigger,
    private val dispatchers: AppDispatchers,
    private val appCoroutineScope: AppCoroutineScope,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val stateStore = JsonFileStore.fromPath(
        path = filesDir / "bulletin_state_v1.json",
        serializer = BulletinPersistedState.serializer(),
        dispatchers = dispatchers,
        json = json,
        logTag = TAG,
    )
    private val attachmentDir: File
        get() = (cacheDir / "bulletin_attachments").toFile()
    private val imageCacheDir: File
        get() = (cacheDir / "bulletin_images").toFile()

    private val loadLock = Mutex()
    private val lock = Mutex()
    private val subscribedFeedLock = Mutex()
    @Volatile
    private var loaded = false
    @Volatile
    private var state: BulletinPersistedState = BulletinPersistedState()
    private var lastSubscribedFeedConfig: BulletinSubscriptionConfig? = null
    private var lastSubscribedFeedItems: List<BulletinItem> = emptyList()

    private val _subscription = MutableStateFlow(state.subscription)
    val subscription: StateFlow<BulletinSubscriptionConfig> = _subscription.asStateFlow()

    private val _readIds = MutableStateFlow(state.readIds)
    val readIds: StateFlow<Set<String>> = _readIds.asStateFlow()

    private val _previewItems = MutableStateFlow(computePreviewItems(state))
    val previewItems: StateFlow<List<BulletinItem>> = _previewItems.asStateFlow()

    init {
        appCoroutineScope.launch {
            ensureLoaded()
        }
    }

    suspend fun ensureLoaded() {
        if (loaded) return
        loadLock.withLock {
            if (loaded) return
            val persisted = stateStore.readOrNull()
            if (persisted != null) {
                lock.withLock {
                    state = persisted
                    publishState(persisted)
                }
            }
            loaded = true
        }
    }

    fun getCachedPage(categoryId: String): BulletinPage? = state.cachedPages[categoryId]

    fun getCachedSubscribedItems(): List<BulletinItem> {
        val cfg = state.subscription
        if (!cfg.hasRules) return emptyList()
        val merged = linkedMapOf<String, BulletinItem>()
        state.cachedPages.values.forEach { page ->
            page.items.forEach { item ->
                if (cfg.matches(item)) {
                    merged.putIfAbsent(item.id, item)
                }
            }
        }
        return merged.values.sortedByDescending { it.publishDate }
    }

    suspend fun fetchCategoryPage(
        category: BulletinCategory,
        pageUrl: String? = null,
    ): BulletinPage {
        val page = client.fetch(category, pageUrl)
        if (pageUrl == null && page.items.isNotEmpty()) {
            runCatching { widgetRefreshTrigger.recordBulletinLastFetchMs(System.currentTimeMillis()) }
            updateState { current ->
                current.copy(cachedPages = current.cachedPages + (category.id to page))
            }
        }
        return page
    }

    suspend fun fetchSubscribedFeed(): List<BulletinItem> =
        fetchSubscribedFeedWithReport().items

    suspend fun fetchSubscribedFeedWithReport(): SubscribedFeedFetchResult =
        subscribedFeedLock.withLock {
            ensureLoaded()
            coroutineScope {
                val cfg = state.subscription
                if (!cfg.hasRules) {
                    lastSubscribedFeedConfig = cfg
                    lastSubscribedFeedItems = emptyList()
                    return@coroutineScope SubscribedFeedFetchResult(
                        items = emptyList(),
                        fetchedCategoryIds = emptySet(),
                        failedCategoryIds = emptySet(),
                    )
                }

                // 关键词订阅只请求“全部公告”第一页，分类页也只请求各自第一页。
                // 先保留已有缓存中的命中项，避免刷新时把跨页缓存瞬间收缩成第一页结果。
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
                .take(6)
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
                        // 最新网络结果优先于同 ID 的旧缓存记录。
                        merged[item.id] = item
                    }
                }
            }
        }
        cachedMatches.forEach { (id, item) ->
            merged.putIfAbsent(id, item)
        }

                val result = SubscribedFeedFetchResult(
                    items = merged.values.sortedByDescending { it.publishDate },
                    fetchedCategoryIds = fetchedIds,
                    failedCategoryIds = failedIds,
                )
                lastSubscribedFeedConfig = cfg
                lastSubscribedFeedItems = result.items
                result
            }
        }

    suspend fun search(
        keyword: String,
        scope: BulletinSearchScope,
        pageUrl: String? = null,
    ): BulletinPage = client.search(keyword, scope, pageUrl)

    suspend fun fetchDetail(item: BulletinItem): BulletinDetail {
        markAsRead(item.id)
        return client.fetchDetail(item)
    }

    suspend fun downloadAttachment(attachment: BulletinAttachment): File =
        withContext(dispatchers.io) {
            if (!attachmentDir.exists()) attachmentDir.mkdirs()
            val safeName = buildSafeAttachmentFileName(attachment)
            val outFile = File(attachmentDir, safeName)
            if (outFile.exists() && outFile.length() > 0L) return@withContext outFile
            val bytes = client.downloadAttachmentBytes(attachment)
            writeAtomically(outFile, bytes)
        }

    suspend fun downloadImage(imageUrl: String): File =
        withContext(dispatchers.io) {
            if (!imageCacheDir.exists()) imageCacheDir.mkdirs()
            val normalizedUrl = upgradeNuistHttpToHttps(imageUrl)
            val hash = normalizedUrl.hashCode().toUInt().toString(16)
            val outFile = File(imageCacheDir, "img_$hash.bin")
            if (outFile.exists() && outFile.length() > 0L) return@withContext outFile
            val bytes = client.downloadImageBytes(normalizedUrl)
            writeAtomically(outFile, bytes)
        }

    private fun writeAtomically(outFile: File, bytes: ByteArray): File {
        val tempFile = File(outFile.parentFile, "${outFile.name}.part")
        try {
            tempFile.writeBytes(bytes)
            if (!tempFile.renameTo(outFile)) {
                tempFile.copyTo(outFile, overwrite = true)
                tempFile.delete()
            }
            return outFile
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    private fun upgradeNuistHttpToHttps(url: String): String {
        val trimmed = url.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true)) return trimmed
        val host = trimmed.substringAfter("://", "")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .lowercase()
        return if (host == "nuist.edu.cn" || host.endsWith(".nuist.edu.cn")) {
            "https://" + trimmed.substring(7)
        } else {
            trimmed
        }
    }

    private fun buildSafeAttachmentFileName(attachment: BulletinAttachment): String {
        val hash = attachment.url.hashCode().toUInt().toString(16)
        val rawBase = attachment.name
            .replace(Regex("""[\\/:*?"<>|\r\n]"""), "_")
            .trim()
            .take(48)
            .ifEmpty { "attachment" }
        val ext = attachment.extension.lowercase().takeIf { it != "file" && it.isNotBlank() }
        val withExt = if (ext != null && !rawBase.endsWith(".$ext", ignoreCase = true)) {
            "$rawBase.$ext"
        } else {
            rawBase
        }
        return "${hash}_$withExt"
    }

    suspend fun markAsRead(articleId: String) {
        ensureLoaded()
        if (articleId in state.readIds) return
        updateState { current ->
            val trimmed = (current.readIds + articleId).toList().takeLast(500).toSet()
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
            // 仅保留仍然有效的待建基线规则
            val retainedPending = current.pendingBaselineRuleKeys.intersect(activeRuleKeys)

            val newRuleKeys = if (!updated.notifyEnabled) {
                emptySet()
            } else if (!oldCfg.notifyEnabled) {
                // 首次打开通知提醒：当前所有规则均需建立基线，防止历史旧公告刷屏
                activeRuleKeys
            } else {
                // 已开启提醒后新增的分类或关键词：仅对新增规则建基线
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

            // 若新增规则对应的分类页尚未缓存，记入 pendingBaselineRuleKeys，交由首次巡检静默建基线
            val uncachedNewRuleKeys = newRuleKeys.filterTo(mutableSetOf()) { key ->
                when {
                    key.startsWith(RULE_KEY_CAT_PREFIX) -> {
                        val catId = key.removePrefix(RULE_KEY_CAT_PREFIX)
                        current.cachedPages[catId]?.items.isNullOrEmpty()
                    }
                    key.startsWith(RULE_KEY_KW_PREFIX) -> {
                        current.cachedPages[BulletinCategory.ALL.id]?.items.isNullOrEmpty()
                    }
                    else -> false
                }
            }

            val nextNotified = if (seededIds.isNotEmpty()) {
                (current.notifiedIds + seededIds).toList().takeLast(600).toSet()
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

    /**
     * 消费本次后台巡检中已完成首次拉取的新增规则基线：
     * - 仅命中新规则（未命中稳定老规则）的历史公告静默记入 `notifiedIds`，不弹提醒；
     * - 返回本次被基线吸收的公告 ID 集合，供 Worker 从待推送列表中过滤。
     */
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
                (current.notifiedIds + baselineOnlyIds).toList().takeLast(600).toSet()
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
            val trimmed = (current.notifiedIds + ids).toList().takeLast(600).toSet()
            current.copy(notifiedIds = trimmed)
        }
    }

    companion object {
        private const val TAG = "BulletinRepository"
        private const val RULE_KEY_CAT_PREFIX = "cat:"
        private const val RULE_KEY_KW_PREFIX = "kw:"

        internal fun buildRuleKeys(config: BulletinSubscriptionConfig): Set<String> = buildSet {
            config.categoryIds.forEach { add("$RULE_KEY_CAT_PREFIX$it") }
            config.keywords
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .forEach { add("$RULE_KEY_KW_PREFIX$it") }
        }

        internal fun configForRuleKeys(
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

    private suspend fun updateState(
        transform: (BulletinPersistedState) -> BulletinPersistedState,
    ) {
        ensureLoaded()
        lock.withLock {
            val updated = transform(state)
            state = updated
            publishState(updated)
            runCatching {
                stateStore.write(updated)
            }.onFailure { err ->
                AppLog.w(TAG, "保存公告本地状态失败: ${err.message}", err)
            }
        }
        withContext(dispatchers.io) {
            runCatching {
                widgetRefreshTrigger.notifyBulletinUpdated()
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
                        matched.putIfAbsent(item.id, item)
                    }
                }
            }
            val topMatched = matched.values.sortedByDescending { it.publishDate }.take(3)
            if (topMatched.isNotEmpty()) return topMatched
        }
        return persisted.cachedPages[BulletinCategory.ALL.id]?.items?.take(3).orEmpty()
    }
}
