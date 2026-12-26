package com.wild0408.nanxinshiguang.feature.bulletin.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinRepository
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSearchScope
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig
import com.wild0408.nanxinshiguang.service.BulletinNotificationScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.annotation.KoinViewModel

@KoinViewModel
class BulletinViewModel(
    private val context: Context,
    private val repository: BulletinRepository,
    campusVpnGateway: CampusVpnGateway,
) : ViewModel() {

    val vpnState: StateFlow<CampusVpnGateway.State> = campusVpnGateway.stateFlow

    private val _previewState = MutableStateFlow(
        BulletinPreviewUiState(
            items = repository.previewItems.value,
            hasSubscription = repository.subscription.value.hasRules,
            readIds = repository.readIds.value,
        ),
    )
    val previewState: StateFlow<BulletinPreviewUiState> = _previewState.asStateFlow()

    private val controller = BulletinController(
        scope = viewModelScope,
        initialTabId = BulletinCategory.ALL.id,
        initialCachedPage = repository.getCachedPage(BulletinCategory.ALL.id),
        dataSource = object : BulletinControllerDataSource {
            override val subscription: StateFlow<BulletinSubscriptionConfig> = repository.subscription
            override val readIds: StateFlow<Set<String>> = repository.readIds
            override suspend fun cachedPage(categoryId: String) = repository.getCachedPage(categoryId)
            override suspend fun cachedSubscribedItems() = repository.getCachedSubscribedItems()
            override suspend fun fetchCategoryPage(category: BulletinCategory, pageUrl: String?) =
                repository.fetchCategoryPage(category, pageUrl)

            override suspend fun fetchSubscribedFeed() = repository.fetchSubscribedFeed()
            override suspend fun search(keyword: String, scope: BulletinSearchScope, pageUrl: String?) =
                repository.search(keyword, scope, pageUrl)

            override suspend fun updateSubscription(
                transform: (BulletinSubscriptionConfig) -> BulletinSubscriptionConfig,
            ) = repository.updateSubscription(transform)

            override suspend fun onSubscriptionUpdated(
                updated: BulletinSubscriptionConfig,
                rulesChanged: Boolean,
                isOnSubscribedTab: Boolean,
            ) {
                BulletinNotificationScheduler.syncSchedule(context, updated)
                if (rulesChanged && !isOnSubscribedTab) {
                    refreshPreview()
                }
            }

            override suspend fun markAsRead(articleId: String) = repository.markAsRead(articleId)
        },
    )

    val listState: StateFlow<BulletinListUiState> = controller.listState

    init {
        viewModelScope.launch {
            repository.previewItems.collect { preview ->
                _previewState.update { it.copy(items = preview) }
            }
        }
        viewModelScope.launch {
            repository.subscription.collect { sub ->
                _previewState.update { it.copy(hasSubscription = sub.hasRules) }
            }
        }
        viewModelScope.launch {
            repository.readIds.collect { read ->
                _previewState.update { it.copy(readIds = read) }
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

    fun openList(initialTabId: String? = null) = controller.openList(initialTabId)
    fun selectTab(tabId: String) = controller.selectTab(tabId)
    fun refreshCurrentTab() = controller.refreshCurrentTab()
    fun loadMore() = controller.loadMore()
    fun updateSearchQuery(query: String) = controller.updateSearchQuery(query)
    fun setSearchScope(scope: BulletinSearchScope) = controller.setSearchScope(scope)
    fun submitSearch() = controller.submitSearch()
    fun clearSearch() = controller.clearSearch()
    fun setSubscriptionSheetVisible(visible: Boolean) = controller.setSubscriptionSheetVisible(visible)
    fun toggleCategorySubscription(categoryId: String) = controller.toggleCategorySubscription(categoryId)
    fun addKeyword(raw: String) = controller.addKeyword(raw)
    fun removeKeyword(keyword: String) = controller.removeKeyword(keyword)
    fun setNotifyEnabled(enabled: Boolean) = controller.setNotifyEnabled(enabled)
    fun setCheckIntervalMinutes(minutes: Int) = controller.setCheckIntervalMinutes(minutes)
    fun triggerImmediateBulletinCheck() = BulletinNotificationScheduler.enqueueImmediateCheck(context)
    fun markRead(articleId: String) = controller.markRead(articleId)
}
