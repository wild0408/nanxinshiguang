package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformNotificationPermission
import com.wild0408.nanxinshiguang.feature.bulletin.ui.BulletinNotificationDeliveryState
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.bulletin.data.*
import com.wild0408.nanxinshiguang.feature.bulletin.ui.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 共享公告列表状态控制器：逐项对齐 Android `BulletinViewModel`：
 * - 分类/订阅 Tab 优先回显缓存并随后台刷新；
 * - 全站服务端搜索、分页加载更多、去重合并、错误提示均与 Android 一致；
 * - 订阅规则更新持久化并同步刷新预览/订阅列表。
 */
private class BulletinListController(
    private val repo: SharedBulletinRepository,
    private val scope: CoroutineScope,
    initialTabId: String,
) {
    var state by mutableStateOf(BulletinListUiState(selectedTabId = initialTabId))
        private set

    fun syncSubscription(subscription: BulletinSubscriptionConfig) {
        state = state.copy(subscription = subscription)
    }

    fun syncReadIds(readIds: Set<String>) {
        state = state.copy(readIds = readIds)
    }

    fun setSubscriptionSheetVisible(visible: Boolean) {
        state = state.copy(subscriptionSheetVisible = visible)
    }

    fun refreshCurrentTab() {
        val current = state
        if (current.isSearchMode) {
            submitSearch()
            return
        }
        val tabId = current.selectedTabId
        scope.launch {
            state = state.copy(isLoading = true, errorMessage = null)
            if (tabId == BULLETIN_TAB_SUBSCRIBED) {
                if (!repo.subscription.value.hasRules) {
                    state = state.copy(
                        items = emptyList(),
                        totalCount = null,
                        nextPageUrl = null,
                        isLoading = false,
                    )
                    return@launch
                }
                request { repo.fetchSubscribedFeed() }
                    .onSuccess { feed ->
                        if (state.selectedTabId == BULLETIN_TAB_SUBSCRIBED) {
                            state = state.copy(
                                items = feed,
                                totalCount = feed.size,
                                nextPageUrl = null,
                                isLoading = false,
                                errorMessage = null,
                            )
                        }
                    }
                    .onFailure { err ->
                        if (state.selectedTabId == BULLETIN_TAB_SUBSCRIBED) {
                            state = state.copy(
                                isLoading = false,
                                errorMessage = friendlyErrorMessage(err, "加载订阅公告失败"),
                            )
                        }
                    }
            } else {
                val category = BulletinCategory.fromId(tabId)
                request { repo.fetchCategoryPage(category, null) }
                    .onSuccess { page ->
                        if (state.selectedTabId == category.id) {
                            state = state.copy(
                                items = page.items,
                                totalCount = page.totalCount,
                                nextPageUrl = page.nextPageUrl,
                                isLoading = false,
                                errorMessage = null,
                            )
                        }
                    }
                    .onFailure { err ->
                        if (state.selectedTabId == category.id) {
                            state = state.copy(
                                isLoading = false,
                                errorMessage = friendlyErrorMessage(err, "加载公告失败"),
                            )
                        }
                    }
            }
        }
    }

    fun selectTab(tabId: String) {
        scope.launch {
            if (tabId == BULLETIN_TAB_SUBSCRIBED) {
                val cached = repo.cachedSubscribedItems()
                state = state.copy(
                    selectedTabId = BULLETIN_TAB_SUBSCRIBED,
                    activeSearchQuery = "",
                    items = cached,
                    totalCount = cached.size.takeIf { it > 0 },
                    nextPageUrl = null,
                    errorMessage = null,
                )
            } else {
                val category = BulletinCategory.fromId(tabId)
                val cached = repo.cachedPage(category.id)
                state = state.copy(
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
    }

    fun loadMore() {
        val current = state
        val nextUrl = current.nextPageUrl ?: return
        if (current.isLoadingMore) return
        if (!current.isSearchMode && current.selectedTabId == BULLETIN_TAB_SUBSCRIBED) return
        val inSearchMode = current.isSearchMode
        val activeQuery = current.activeSearchQuery
        val scopeFilter = current.searchScope
        val category = BulletinCategory.fromId(current.selectedTabId)
        scope.launch {
            state = state.copy(isLoadingMore = true)
            val result = if (inSearchMode) {
                request { repo.search(activeQuery, scopeFilter, nextUrl) }
            } else {
                request { repo.fetchCategoryPage(category, nextUrl) }
            }
            result
                .onSuccess { page ->
                    val stillSameContext = if (inSearchMode) {
                        state.isSearchMode && state.activeSearchQuery == activeQuery
                    } else {
                        !state.isSearchMode && state.selectedTabId == category.id
                    }
                    if (stillSameContext) {
                        val existingIds = state.items.mapTo(mutableSetOf()) { it.id }
                        state = state.copy(
                            items = state.items + page.items.filter { it.id !in existingIds },
                            totalCount = page.totalCount ?: state.totalCount,
                            nextPageUrl = page.nextPageUrl,
                            isLoadingMore = false,
                        )
                    } else {
                        state = state.copy(isLoadingMore = false)
                    }
                }
                .onFailure {
                    state = state.copy(isLoadingMore = false)
                }
        }
    }

    fun updateSearchQuery(query: String) {
        state = state.copy(searchQuery = query)
        if (query.isBlank() && state.isSearchMode) {
            clearSearch()
        }
    }

    fun setSearchScope(scopeFilter: BulletinSearchScope) {
        if (state.searchScope == scopeFilter) return
        state = state.copy(searchScope = scopeFilter)
        if (state.isSearchMode) submitSearch()
    }

    fun submitSearch() {
        val query = state.searchQuery.trim()
        if (query.isEmpty()) {
            clearSearch()
            return
        }
        val scopeFilter = state.searchScope
        scope.launch {
            state = state.copy(
                activeSearchQuery = query,
                items = emptyList(),
                totalCount = null,
                nextPageUrl = null,
                isLoading = true,
                errorMessage = null,
            )
            request { repo.search(query, scopeFilter, null) }
                .onSuccess { page ->
                    if (state.activeSearchQuery == query && state.searchScope == scopeFilter) {
                        state = state.copy(
                            items = page.items,
                            totalCount = page.totalCount,
                            nextPageUrl = page.nextPageUrl,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                }
                .onFailure { err ->
                    if (state.activeSearchQuery == query) {
                        state = state.copy(
                            isLoading = false,
                            errorMessage = friendlyErrorMessage(err, "全站搜索失败"),
                        )
                    }
                }
        }
    }

    fun clearSearch() {
        val tabId = state.selectedTabId
        state = state.copy(searchQuery = "", activeSearchQuery = "")
        selectTab(tabId)
    }

    fun updateSubscriptionAndRefresh(
        transform: (BulletinSubscriptionConfig) -> BulletinSubscriptionConfig,
    ) {
        scope.launch {
            request { repo.updateSubscription(transform) }
                .onSuccess { updated ->
                    state = state.copy(subscription = updated)
                    if (state.selectedTabId == BULLETIN_TAB_SUBSCRIBED) {
                        refreshCurrentTab()
                    } else {
                        repo.refreshPreview()
                    }
                }
        }
    }
}

@Composable
fun LiveBulletin(
    services: CampusServices,
    back: () -> Unit,
    onOpenArticle: ((BulletinItem) -> Unit)? = null,
) = key(services) {
    val host = LocalPlatformUiHost.current
    val repo = services.runtime.bulletinRepository
    val scope = rememberCoroutineScope()
    val vpnState by services.vpnState.collectAsState()
    val subscription by repo.subscription.collectAsState()
    val readIds by repo.readIds.collectAsState()
    val initialTabId = remember(services) {
        if (services.openSubscribed) BULLETIN_TAB_SUBSCRIBED else BulletinCategory.ALL.id
    }
    val controller = remember(repo, initialTabId) {
        BulletinListController(repo, scope, initialTabId)
    }
    var notifPermission by remember { mutableStateOf(PlatformNotificationPermission.GRANTED) }
    LaunchedEffect(host) {
        if (host.capabilities.supportsLocalNotifications) {
            host.checkNotificationPermission { notifPermission = it }
        }
    }
    val deliveryState = when (notifPermission) {
        PlatformNotificationPermission.GRANTED -> BulletinNotificationDeliveryState.READY
        PlatformNotificationPermission.NOT_DETERMINED -> BulletinNotificationDeliveryState.MISSING_PERMISSION
        PlatformNotificationPermission.DENIED -> BulletinNotificationDeliveryState.APP_NOTIFICATIONS_DISABLED
        PlatformNotificationPermission.UNSUPPORTED -> BulletinNotificationDeliveryState.READY
    }

    LaunchedEffect(subscription) { controller.syncSubscription(subscription) }
    LaunchedEffect(readIds) { controller.syncReadIds(readIds) }
    LaunchedEffect(repo, initialTabId) { controller.selectTab(initialTabId) }

    BulletinContent(
        uiState = controller.state.copy(subscription = subscription, readIds = readIds),
        isVpnConnecting = vpnState is CampusVpnGateway.State.Connecting,
        supportsBackgroundNotify = host.capabilities.supportsLocalNotifications,
        notificationDeliveryState = deliveryState,
        actions = BulletinActions(
            onBack = back,
            onRefreshCurrentTab = controller::refreshCurrentTab,
            onUpdateSearchQuery = controller::updateSearchQuery,
            onSetSearchScope = controller::setSearchScope,
            onSubmitSearch = controller::submitSearch,
            onClearSearch = controller::clearSearch,
            onSelectTab = controller::selectTab,
            onLoadMore = controller::loadMore,
            onOpenArticle = { item ->
                scope.launch { repo.markAsRead(item.id) }
                val external = onOpenArticle
                if (external != null) external(item) else host.openUrl(item.url)
            },
            onSetSubscriptionSheetVisible = controller::setSubscriptionSheetVisible,
            onToggleCategory = { categoryId ->
                controller.updateSubscriptionAndRefresh { cfg ->
                    val next = if (categoryId in cfg.categoryIds) {
                        cfg.categoryIds - categoryId
                    } else {
                        cfg.categoryIds + categoryId
                    }
                    cfg.copy(categoryIds = next)
                }
            },
            onAddKeyword = { raw ->
                val keyword = raw.trim()
                if (keyword.isNotEmpty()) {
                    controller.updateSubscriptionAndRefresh { cfg ->
                        if (cfg.keywords.any { it.equals(keyword, ignoreCase = true) }) {
                            cfg
                        } else {
                            cfg.copy(keywords = cfg.keywords + keyword)
                        }
                    }
                }
            },
            onRemoveKeyword = { keyword ->
                controller.updateSubscriptionAndRefresh { cfg ->
                    cfg.copy(keywords = cfg.keywords.filterNot { it == keyword })
                }
            },
            onToggleNotifyEnabled = { enabled ->
                controller.updateSubscriptionAndRefresh { cfg -> cfg.copy(notifyEnabled = enabled) }
            },
            onSetIntervalMinutes = { minutes ->
                controller.updateSubscriptionAndRefresh { cfg -> cfg.copy(checkIntervalMinutes = minutes) }
            },
            onFixNotificationDelivery = {
                when (notifPermission) {
                    PlatformNotificationPermission.NOT_DETERMINED -> {
                        host.requestNotificationPermission { granted ->
                            notifPermission = if (granted) {
                                PlatformNotificationPermission.GRANTED
                            } else {
                                PlatformNotificationPermission.DENIED
                            }
                            if (granted) ToastManager.show("已授予通知权限")
                        }
                    }
                    PlatformNotificationPermission.DENIED -> host.openNotificationSettings()
                    else -> Unit
                }
            },
            onSendTestNotification = {
                if (notifPermission != PlatformNotificationPermission.GRANTED) {
                    host.requestNotificationPermission { granted ->
                        notifPermission = if (granted) {
                            PlatformNotificationPermission.GRANTED
                        } else {
                            PlatformNotificationPermission.DENIED
                        }
                        if (granted) {
                            host.sendLocalNotification("校园公告测试通知", "订阅通知通道已就绪")
                            ToastManager.show("测试通知已发送")
                        } else {
                            host.openNotificationSettings()
                        }
                    }
                } else {
                    val sent = host.sendLocalNotification("校园公告测试通知", "订阅通知通道已就绪")
                    ToastManager.show(if (sent) "测试通知已发送" else "发送失败，请检查系统通知设置")
                }
            },
        ),
    )
}
