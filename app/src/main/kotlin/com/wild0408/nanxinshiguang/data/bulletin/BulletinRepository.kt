package com.wild0408.nanxinshiguang.data.bulletin

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.koin.core.annotation.Single
import java.io.File

@Serializable
private data class BulletinPersistedState(
    val subscription: BulletinSubscriptionConfig = BulletinSubscriptionConfig(),
    val readIds: Set<String> = emptySet(),
    val notifiedIds: Set<String> = emptySet(),
    val cachedPages: Map<String, BulletinPage> = emptyMap(),
)

/**
 * 信息公告仓库：统一管理本地缓存、已读记录、分类/关键词订阅配置与后台刷新协调。
 */
@Single
class BulletinRepository(
    private val context: Context,
    private val client: BulletinClient,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val stateFile: File
        get() = File(context.filesDir, "bulletin_state_v1.json")
    private val attachmentDir: File
        get() = File(context.cacheDir, "bulletin_attachments")
    private val imageCacheDir: File
        get() = File(context.cacheDir, "bulletin_images")

    private val lock = Mutex()
    private var state: BulletinPersistedState = loadInitialState()

    private val _subscription = MutableStateFlow(state.subscription)
    val subscription: StateFlow<BulletinSubscriptionConfig> = _subscription.asStateFlow()

    private val _readIds = MutableStateFlow(state.readIds)
    val readIds: StateFlow<Set<String>> = _readIds.asStateFlow()

    private val _previewItems = MutableStateFlow(computePreviewItems(state))
    val previewItems: StateFlow<List<BulletinItem>> = _previewItems.asStateFlow()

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
        val page = client.fetchList(category, pageUrl)
        if (pageUrl == null && page.items.isNotEmpty()) {
            updateState { current ->
                current.copy(cachedPages = current.cachedPages + (category.id to page))
            }
        }
        return page
    }

    suspend fun fetchSubscribedFeed(): List<BulletinItem> = coroutineScope {
        val cfg = state.subscription
        if (!cfg.hasRules) return@coroutineScope emptyList()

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

        val pages = categoriesToFetch.map { cat ->
            async {
                runCatching { fetchCategoryPage(cat, null) }.getOrNull()
            }
        }.awaitAll().filterNotNull()

        val merged = linkedMapOf<String, BulletinItem>()
        pages.forEach { page ->
            page.items.forEach { item ->
                if (cfg.matches(item)) {
                    merged.putIfAbsent(item.id, item)
                }
            }
        }
        merged.values.sortedByDescending { it.publishDate }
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
        client.downloadAttachment(attachment, attachmentDir)

    suspend fun downloadImage(imageUrl: String): File =
        client.downloadImage(imageUrl, imageCacheDir)

    suspend fun markAsRead(articleId: String) {
        if (articleId in state.readIds) return
        updateState { current ->
            val trimmed = (current.readIds + articleId).toList().takeLast(500).toSet()
            current.copy(readIds = trimmed)
        }
    }

    suspend fun updateSubscription(
        transform: (BulletinSubscriptionConfig) -> BulletinSubscriptionConfig,
    ): BulletinSubscriptionConfig {
        val oldNotify = state.subscription.notifyEnabled
        var updated = state.subscription
        updateState { current ->
            updated = transform(current.subscription)
            // 首次打开通知提醒时，把当前已缓存匹配的公告记入基线，避免瞬间弹出历史通知
            val seededNotified = if (!oldNotify && updated.notifyEnabled) {
                val baseline = current.cachedPages.values
                    .flatMap { it.items }
                    .filter { updated.matches(it) }
                    .map { it.id }
                (current.notifiedIds + baseline).toList().takeLast(600).toSet()
            } else {
                current.notifiedIds
            }
            current.copy(
                subscription = updated,
                notifiedIds = seededNotified,
            )
        }
        return updated
    }

    fun getNotifiedIds(): Set<String> = state.notifiedIds

    suspend fun recordNotifiedIds(ids: Collection<String>) {
        if (ids.isEmpty()) return
        updateState { current ->
            val trimmed = (current.notifiedIds + ids).toList().takeLast(600).toSet()
            current.copy(notifiedIds = trimmed)
        }
    }

    private suspend fun updateState(
        transform: (BulletinPersistedState) -> BulletinPersistedState,
    ) {
        val next = lock.withLock {
            val updated = transform(state)
            state = updated
            updated
        }
        _subscription.value = next.subscription
        _readIds.value = next.readIds
        _previewItems.value = computePreviewItems(next)
        withContext(Dispatchers.IO) {
            runCatching {
                val temp = File(context.filesDir, "bulletin_state_v1.json.tmp")
                temp.writeText(json.encodeToString(next))
                if (!temp.renameTo(stateFile)) {
                    temp.copyTo(stateFile, overwrite = true)
                    temp.delete()
                }
            }
        }
    }

    private fun loadInitialState(): BulletinPersistedState {
        return runCatching {
            if (!stateFile.exists()) return BulletinPersistedState()
            json.decodeFromString<BulletinPersistedState>(stateFile.readText())
        }.getOrDefault(BulletinPersistedState())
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
