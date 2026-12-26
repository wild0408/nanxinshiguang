package com.wild0408.nanxinshiguang.feature.bulletin.ui

import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinPage
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSearchScope
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

interface BulletinControllerDataSource {
    val subscription: StateFlow<BulletinSubscriptionConfig>
    val readIds: StateFlow<Set<String>>
    suspend fun cachedPage(categoryId: String): BulletinPage?
    suspend fun cachedSubscribedItems(): List<BulletinItem>
    suspend fun fetchCategoryPage(category: BulletinCategory, pageUrl: String?): BulletinPage
    suspend fun fetchSubscribedFeed(): List<BulletinItem>
    suspend fun search(keyword: String, scope: BulletinSearchScope, pageUrl: String?): BulletinPage
    suspend fun updateSubscription(
        transform: (BulletinSubscriptionConfig) -> BulletinSubscriptionConfig,
    ): BulletinSubscriptionConfig

    suspend fun onSubscriptionUpdated(
        updated: BulletinSubscriptionConfig,
        rulesChanged: Boolean,
        isOnSubscribedTab: Boolean,
    )

    suspend fun markAsRead(articleId: String)
}

/**
 * 信息公告列表跨平台共享状态控制器（统一 Android `BulletinViewModel` 与 KMP `LiveBulletin`）：
 * - 分类/订阅 Tab 优先回显本地缓存并随后台刷新；
 * - 支持全站服务端搜索、分页加载更多（自动去重，切换上下文时安全复位 `isLoadingMore`）；
 * - 订阅分类/关键词/开关/轮询周期变更后统一回写持久化并回调平台侧通知调度。
 */
class BulletinController(
    private val scope: CoroutineScope,
    private val dataSource: BulletinControllerDataSource,
    initialTabId: String = BulletinCategory.ALL.id,
    initialCachedPage: BulletinPage? = null,
    private val formatError: (Throwable, String) -> String = { err, fallback -> err.message ?: fallback },
) {
    private val _listState = MutableStateFlow(
        BulletinListUiState(
            selectedTabId = initialTabId,
            items = initialCachedPage?.items.orEmpty(),
            totalCount = initialCachedPage?.totalCount,
            nextPageUrl = initialCachedPage?.nextPageUrl,
            subscription = dataSource.subscription.value,
            readIds = dataSource.readIds.value,
        ),
    )
    val listState: StateFlow<BulletinListUiState> = _listState.asStateFlow()

    init {
        scope.launch {
            dataSource.subscription.collect { sub ->
                _listState.update { it.copy(subscription = sub) }
            }
        }
        scope.launch {
            dataSource.readIds.collect { read ->
                _listState.update { it.copy(readIds = read) }
            }
        }
    }

    fun openList(initialTabId: String? = null) {
        val target = initialTabId ?: _listState.value.selectedTabId
        selectTab(target)
    }

    fun selectTab(tabId: String) {
        scope.launch {
            if (tabId == BULLETIN_TAB_SUBSCRIBED) {
                val cached = dataSource.cachedSubscribedItems()
                _listState.update {
                    it.copy(
                        selectedTabId = BULLETIN_TAB_SUBSCRIBED,
                        activeSearchQuery = "",
                        items = cached,
                        totalCount = cached.size.takeIf { size -> size > 0 },
                        nextPageUrl = null,
                        errorMessage = null,
                    )
                }
            } else {
                val category = BulletinCategory.fromId(tabId)
                val cached = dataSource.cachedPage(category.id)
                _listState.update {
                    it.copy(
                        selectedTabId = category.id,
                        activeSearchQuery = "",
                        items = cached?.items.orEmpty(),
                        totalCount = cached?.totalCount,
                        nextPageUrl = cached?.nextPageUrl,
                        errorMessage = null,
                    )
                }
            }
            refreshCurrentTab()
        }
    }

    fun refreshCurrentTab() {
        val current = _listState.value
        if (current.isSearchMode) {
            submitSearch()
            return
        }
        val tabId = current.selectedTabId
        scope.launch {
            _listState.update { it.copy(isLoading = true, errorMessage = null) }
            if (tabId == BULLETIN_TAB_SUBSCRIBED) {
                if (!dataSource.subscription.value.hasRules) {
                    _listState.update {
                        it.copy(items = emptyList(), totalCount = null, nextPageUrl = null, isLoading = false)
                    }
                    return@launch
                }
                safeCall { dataSource.fetchSubscribedFeed() }
                    .onSuccess { feed ->
                        if (_listState.value.selectedTabId == BULLETIN_TAB_SUBSCRIBED) {
                            _listState.update {
                                it.copy(
                                    items = feed,
                                    totalCount = feed.size,
                                    nextPageUrl = null,
                                    isLoading = false,
                                    errorMessage = null,
                                )
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_listState.value.selectedTabId == BULLETIN_TAB_SUBSCRIBED) {
                            _listState.update {
                                it.copy(
                                    isLoading = false,
                                    errorMessage = formatError(err, "加载订阅公告失败"),
                                )
                            }
                        }
                    }
            } else {
                val category = BulletinCategory.fromId(tabId)
                safeCall { dataSource.fetchCategoryPage(category, null) }
                    .onSuccess { page ->
                        if (_listState.value.selectedTabId == category.id) {
                            _listState.update {
                                it.copy(
                                    items = page.items,
                                    totalCount = page.totalCount,
                                    nextPageUrl = page.nextPageUrl,
                                    isLoading = false,
                                    errorMessage = null,
                                )
                            }
                        }
                    }
                    .onFailure { err ->
                        if (_listState.value.selectedTabId == category.id) {
                            _listState.update {
                                it.copy(
                                    isLoading = false,
                                    errorMessage = formatError(err, "加载公告失败"),
                                )
                            }
                        }
                    }
            }
        }
    }

    fun loadMore() {
        val current = _listState.value
        val nextUrl = current.nextPageUrl ?: return
        if (current.isLoadingMore) return
        if (!current.isSearchMode && current.selectedTabId == BULLETIN_TAB_SUBSCRIBED) return

        val inSearchMode = current.isSearchMode
        val activeQuery = current.activeSearchQuery
        val scopeFilter = current.searchScope
        val category = BulletinCategory.fromId(current.selectedTabId)
        scope.launch {
            _listState.update { it.copy(isLoadingMore = true) }
            val result = if (inSearchMode) {
                safeCall { dataSource.search(activeQuery, scopeFilter, nextUrl) }
            } else {
                safeCall { dataSource.fetchCategoryPage(category, nextUrl) }
            }
            result
                .onSuccess { page ->
                    _listState.update { latest ->
                        val stillSameContext = if (inSearchMode) {
                            latest.isSearchMode && latest.activeSearchQuery == activeQuery
                        } else {
                            !latest.isSearchMode && latest.selectedTabId == category.id
                        }
                        if (!stillSameContext) {
                            latest.copy(isLoadingMore = false)
                        } else {
                            val existingIds = latest.items.mapTo(mutableSetOf()) { it.id }
                            latest.copy(
                                items = latest.items + page.items.filter { it.id !in existingIds },
                                totalCount = page.totalCount ?: latest.totalCount,
                                nextPageUrl = page.nextPageUrl,
                                isLoadingMore = false,
                            )
                        }
                    }
                }
                .onFailure {
                    _listState.update { it.copy(isLoadingMore = false) }
                }
        }
    }

    fun updateSearchQuery(query: String) {
        _listState.update { it.copy(searchQuery = query) }
        if (query.isBlank() && _listState.value.isSearchMode) {
            clearSearch()
        }
    }

    fun setSearchScope(searchScope: BulletinSearchScope) {
        if (_listState.value.searchScope == searchScope) return
        _listState.update { it.copy(searchScope = searchScope) }
        if (_listState.value.isSearchMode) {
            submitSearch()
        }
    }

    fun submitSearch() {
        val query = _listState.value.searchQuery.trim()
        if (query.isEmpty()) {
            clearSearch()
            return
        }
        val scopeFilter = _listState.value.searchScope
        scope.launch {
            _listState.update {
                it.copy(
                    activeSearchQuery = query,
                    items = emptyList(),
                    totalCount = null,
                    nextPageUrl = null,
                    isLoading = true,
                    errorMessage = null,
                )
            }
            safeCall { dataSource.search(query, scopeFilter, null) }
                .onSuccess { page ->
                    if (_listState.value.activeSearchQuery == query && _listState.value.searchScope == scopeFilter) {
                        _listState.update {
                            it.copy(
                                items = page.items,
                                totalCount = page.totalCount,
                                nextPageUrl = page.nextPageUrl,
                                isLoading = false,
                                errorMessage = null,
                            )
                        }
                    }
                }
                .onFailure { err ->
                    if (_listState.value.activeSearchQuery == query) {
                        _listState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = formatError(err, "全站搜索失败"),
                            )
                        }
                    }
                }
        }
    }

    fun clearSearch() {
        val tabId = _listState.value.selectedTabId
        _listState.update { it.copy(searchQuery = "", activeSearchQuery = "") }
        selectTab(tabId)
    }

    fun setSubscriptionSheetVisible(visible: Boolean) {
        _listState.update { it.copy(subscriptionSheetVisible = visible) }
    }

    fun toggleCategorySubscription(categoryId: String) {
        updateSubscription(rulesChanged = true) { cfg ->
            val next = if (categoryId in cfg.categoryIds) {
                cfg.categoryIds - categoryId
            } else {
                cfg.categoryIds + categoryId
            }
            cfg.copy(categoryIds = next)
        }
    }

    fun addKeyword(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) return
        updateSubscription(rulesChanged = true) { cfg ->
            if (cfg.keywords.any { it.equals(clean, ignoreCase = true) }) cfg
            else cfg.copy(keywords = cfg.keywords + clean)
        }
    }

    fun removeKeyword(keyword: String) {
        updateSubscription(rulesChanged = true) { cfg ->
            cfg.copy(keywords = cfg.keywords.filterNot { it == keyword })
        }
    }

    fun setNotifyEnabled(enabled: Boolean) {
        updateSubscription(rulesChanged = false) { cfg ->
            cfg.copy(notifyEnabled = enabled)
        }
    }

    fun setCheckIntervalMinutes(minutes: Int) {
        updateSubscription(rulesChanged = false) { cfg ->
            cfg.copy(checkIntervalMinutes = minutes)
        }
    }

    fun markRead(articleId: String) {
        scope.launch {
            safeCall { dataSource.markAsRead(articleId) }
        }
    }

    private fun updateSubscription(
        rulesChanged: Boolean,
        transform: (BulletinSubscriptionConfig) -> BulletinSubscriptionConfig,
    ) {
        scope.launch {
            safeCall { dataSource.updateSubscription(transform) }
                .onSuccess { updated ->
                    _listState.update { it.copy(subscription = updated) }
                    val onSubscribedTab = _listState.value.selectedTabId == BULLETIN_TAB_SUBSCRIBED
                    safeCall { dataSource.onSubscriptionUpdated(updated, rulesChanged, onSubscribedTab) }
                    if (rulesChanged && onSubscribedTab) {
                        refreshCurrentTab()
                    }
                }
        }
    }

    private suspend inline fun <T> safeCall(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
}
