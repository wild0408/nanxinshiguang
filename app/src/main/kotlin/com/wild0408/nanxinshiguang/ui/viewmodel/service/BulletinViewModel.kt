package com.wild0408.nanxinshiguang.ui.viewmodel.service

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.data.bulletin.BulletinAttachment
import com.wild0408.nanxinshiguang.data.bulletin.BulletinCategory
import com.wild0408.nanxinshiguang.data.bulletin.BulletinDetail
import com.wild0408.nanxinshiguang.data.bulletin.BulletinItem
import com.wild0408.nanxinshiguang.data.bulletin.BulletinRepository
import com.wild0408.nanxinshiguang.data.bulletin.BulletinSearchScope
import com.wild0408.nanxinshiguang.data.bulletin.BulletinSubscriptionConfig
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel
import java.io.File

const val BULLETIN_TAB_SUBSCRIBED = "subscribed"

data class BulletinPreviewUiState(
    val items: List<BulletinItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasSubscription: Boolean = false,
    val readIds: Set<String> = emptySet(),
)

data class BulletinListUiState(
    val selectedTabId: String = BulletinCategory.ALL.id,
    val items: List<BulletinItem> = emptyList(),
    val totalCount: Int? = null,
    val nextPageUrl: String? = null,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val activeSearchQuery: String = "",
    val searchScope: BulletinSearchScope = BulletinSearchScope.TITLE,
    val subscriptionSheetVisible: Boolean = false,
    val subscription: BulletinSubscriptionConfig = BulletinSubscriptionConfig(),
    val readIds: Set<String> = emptySet(),
) {
    val isSearchMode: Boolean
        get() = activeSearchQuery.isNotBlank()
}

@KoinViewModel
class BulletinViewModel(
    private val context: Context,
    private val repository: BulletinRepository,
) : ViewModel() {

    private val _previewState = MutableStateFlow(
        BulletinPreviewUiState(
            items = repository.previewItems.value,
            hasSubscription = repository.subscription.value.hasRules,
            readIds = repository.readIds.value,
        ),
    )
    val previewState: StateFlow<BulletinPreviewUiState> = _previewState.asStateFlow()

    private val _listState = MutableStateFlow(
        BulletinListUiState(
            selectedTabId = BulletinCategory.ALL.id,
            items = repository.getCachedPage(BulletinCategory.ALL.id)?.items.orEmpty(),
            totalCount = repository.getCachedPage(BulletinCategory.ALL.id)?.totalCount,
            nextPageUrl = repository.getCachedPage(BulletinCategory.ALL.id)?.nextPageUrl,
            subscription = repository.subscription.value,
            readIds = repository.readIds.value,
        ),
    )
    val listState: StateFlow<BulletinListUiState> = _listState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.previewItems.collect { preview ->
                _previewState.update { it.copy(items = preview) }
            }
        }
        viewModelScope.launch {
            repository.subscription.collect { sub ->
                _previewState.update { it.copy(hasSubscription = sub.hasRules) }
                _listState.update { it.copy(subscription = sub) }
            }
        }
        viewModelScope.launch {
            repository.readIds.collect { read ->
                _previewState.update { it.copy(readIds = read) }
                _listState.update { it.copy(readIds = read) }
            }
        }
        refreshPreview()
    }

    fun refreshPreview() {
        viewModelScope.launch {
            if (_previewState.value.items.isEmpty()) {
                _previewState.update { it.copy(isLoading = true, errorMessage = null) }
            }
            runCatching {
                if (repository.subscription.value.hasRules) {
                    repository.fetchSubscribedFeed()
                } else {
                    repository.fetchCategoryPage(BulletinCategory.ALL, null)
                }
            }.onSuccess {
                _previewState.update { it.copy(isLoading = false, errorMessage = null) }
            }.onFailure { err ->
                _previewState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = if (it.items.isEmpty()) (err.message ?: "公告加载失败") else null,
                    )
                }
            }
        }
    }

    fun openList(initialTabId: String? = null) {
        val target = initialTabId ?: _listState.value.selectedTabId
        selectTab(target)
    }

    fun selectTab(tabId: String) {
        if (tabId == BULLETIN_TAB_SUBSCRIBED) {
            val cached = repository.getCachedSubscribedItems()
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
            refreshCurrentTab()
            return
        }

        val category = BulletinCategory.fromId(tabId)
        val cached = repository.getCachedPage(category.id)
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
        refreshCurrentTab()
    }

    fun refreshCurrentTab() {
        val current = _listState.value
        if (current.isSearchMode) {
            submitSearch()
            return
        }
        val tabId = current.selectedTabId
        viewModelScope.launch {
            _listState.update { it.copy(isLoading = true, errorMessage = null) }
            if (tabId == BULLETIN_TAB_SUBSCRIBED) {
                if (!repository.subscription.value.hasRules) {
                    _listState.update {
                        it.copy(items = emptyList(), totalCount = null, nextPageUrl = null, isLoading = false)
                    }
                    return@launch
                }
                runCatching { repository.fetchSubscribedFeed() }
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
                                it.copy(isLoading = false, errorMessage = err.message ?: "加载订阅公告失败")
                            }
                        }
                    }
            } else {
                val category = BulletinCategory.fromId(tabId)
                runCatching { repository.fetchCategoryPage(category, null) }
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
                                it.copy(isLoading = false, errorMessage = err.message ?: "加载公告失败")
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
        val scope = current.searchScope
        val category = BulletinCategory.fromId(current.selectedTabId)
        viewModelScope.launch {
            _listState.update { it.copy(isLoadingMore = true) }
            val result = if (inSearchMode) {
                runCatching { repository.search(activeQuery, scope, nextUrl) }
            } else {
                runCatching { repository.fetchCategoryPage(category, nextUrl) }
            }
            result
                .onSuccess { page ->
                    val stillSameContext = if (inSearchMode) {
                        _listState.value.isSearchMode && _listState.value.activeSearchQuery == activeQuery
                    } else {
                        !_listState.value.isSearchMode && _listState.value.selectedTabId == category.id
                    }
                    if (stillSameContext) {
                        val existingIds = current.items.mapTo(mutableSetOf()) { it.id }
                        val merged = current.items + page.items.filter { it.id !in existingIds }
                        _listState.update {
                            it.copy(
                                items = merged,
                                totalCount = page.totalCount ?: it.totalCount,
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

    fun setSearchScope(scope: BulletinSearchScope) {
        if (_listState.value.searchScope == scope) return
        _listState.update { it.copy(searchScope = scope) }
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
        val scope = _listState.value.searchScope
        viewModelScope.launch {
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
            runCatching { repository.search(query, scope, null) }
                .onSuccess { page ->
                    if (_listState.value.activeSearchQuery == query && _listState.value.searchScope == scope) {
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
                                errorMessage = err.message ?: "全站搜索失败",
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
        viewModelScope.launch {
            val updated = repository.updateSubscription { cfg ->
                val next = if (categoryId in cfg.categoryIds) {
                    cfg.categoryIds - categoryId
                } else {
                    cfg.categoryIds + categoryId
                }
                cfg.copy(categoryIds = next)
            }
            BulletinNotificationScheduler.syncSchedule(context, updated)
            if (_listState.value.selectedTabId == BULLETIN_TAB_SUBSCRIBED) {
                refreshCurrentTab()
            } else {
                refreshPreview()
            }
        }
    }

    fun addKeyword(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val updated = repository.updateSubscription { cfg ->
                if (cfg.keywords.any { it.equals(clean, ignoreCase = true) }) cfg
                else cfg.copy(keywords = cfg.keywords + clean)
            }
            BulletinNotificationScheduler.syncSchedule(context, updated)
            if (_listState.value.selectedTabId == BULLETIN_TAB_SUBSCRIBED) {
                refreshCurrentTab()
            } else {
                refreshPreview()
            }
        }
    }

    fun removeKeyword(keyword: String) {
        viewModelScope.launch {
            val updated = repository.updateSubscription { cfg ->
                cfg.copy(keywords = cfg.keywords.filterNot { it == keyword })
            }
            BulletinNotificationScheduler.syncSchedule(context, updated)
            if (_listState.value.selectedTabId == BULLETIN_TAB_SUBSCRIBED) {
                refreshCurrentTab()
            } else {
                refreshPreview()
            }
        }
    }

    fun setNotifyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val updated = repository.updateSubscription { cfg ->
                cfg.copy(notifyEnabled = enabled)
            }
            BulletinNotificationScheduler.syncSchedule(context, updated)
        }
    }

    fun setCheckIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            val updated = repository.updateSubscription { cfg ->
                cfg.copy(checkIntervalMinutes = minutes)
            }
            BulletinNotificationScheduler.syncSchedule(context, updated)
        }
    }

    fun triggerImmediateBulletinCheck() {
        BulletinNotificationScheduler.enqueueImmediateCheck(context)
    }

    fun markRead(articleId: String) {
        viewModelScope.launch {
            repository.markAsRead(articleId)
        }
    }
}

data class BulletinDetailUiState(
    val isLoading: Boolean = true,
    val detail: BulletinDetail? = null,
    val errorMessage: String? = null,
    val downloadingUrl: String? = null,
    val downloadError: String? = null,
    val imageFiles: Map<String, File> = emptyMap(),
    val failedImageUrls: Set<String> = emptySet(),
)

@KoinViewModel
class BulletinDetailViewModel(
    private val repository: BulletinRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BulletinDetailUiState())
    val uiState: StateFlow<BulletinDetailUiState> = _uiState.asStateFlow()

    private var loadedUrl: String? = null

    fun load(item: BulletinItem, force: Boolean = false) {
        if (!force && loadedUrl == item.url && _uiState.value.detail != null) return
        val isNewArticle = loadedUrl != item.url
        loadedUrl = item.url
        viewModelScope.launch {
            // 切换公告时必须清空上一篇文章的详情与已下载图片，
            // 否则加载期间会继续显示上一篇的内容，等请求返回后才突然替换。
            _uiState.update { state ->
                if (isNewArticle) {
                    state.copy(
                        isLoading = true,
                        errorMessage = null,
                        detail = null,
                        downloadingUrl = null,
                        downloadError = null,
                        imageFiles = emptyMap(),
                        failedImageUrls = emptySet(),
                    )
                } else {
                    state.copy(isLoading = true, errorMessage = null)
                }
            }
            runCatching { repository.fetchDetail(item) }
                .onSuccess { detail ->
                    // 请求返回时用户可能已经切到别的公告，旧结果必须丢弃。
                    if (loadedUrl != item.url) return@onSuccess
                    _uiState.update {
                        it.copy(isLoading = false, detail = detail, errorMessage = null)
                    }
                    prefetchImages(detail)
                }
                .onFailure { err ->
                    if (loadedUrl != item.url) return@onFailure
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = err.message ?: "公告详情加载失败")
                    }
                }
        }
    }

    private fun prefetchImages(detail: BulletinDetail) {
        val imageUrls = detail.blocks
            .filterIsInstance<com.wild0408.nanxinshiguang.data.bulletin.BulletinBlock.Image>()
            .map { it.url }
            .distinct()
        imageUrls.forEach { url ->
            if (_uiState.value.imageFiles.containsKey(url)) return@forEach
            viewModelScope.launch {
                runCatching { repository.downloadImage(url) }
                    .onSuccess { file ->
                        _uiState.update { state ->
                            state.copy(
                                imageFiles = state.imageFiles + (url to file),
                                failedImageUrls = state.failedImageUrls - url,
                            )
                        }
                    }
                    .onFailure {
                        _uiState.update { state ->
                            state.copy(failedImageUrls = state.failedImageUrls + url)
                        }
                    }
            }
        }
    }

    fun downloadAttachment(
        attachment: BulletinAttachment,
        onDownloaded: (File) -> Unit,
    ) {
        if (_uiState.value.downloadingUrl != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(downloadingUrl = attachment.url, downloadError = null) }
            runCatching { repository.downloadAttachment(attachment) }
                .onSuccess { file ->
                    _uiState.update { it.copy(downloadingUrl = null, downloadError = null) }
                    onDownloaded(file)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            downloadingUrl = null,
                            downloadError = err.message ?: "附件下载失败",
                        )
                    }
                }
        }
    }

    fun clearDownloadError() {
        _uiState.update { it.copy(downloadError = null) }
    }
}
