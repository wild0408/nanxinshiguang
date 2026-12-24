package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.bulletin.data.*
import com.wild0408.nanxinshiguang.feature.bulletin.ui.*

@Composable
fun LiveBulletin(
    services: CampusServices,
    back: () -> Unit,
    onOpenArticle: ((BulletinItem) -> Unit)? = null,
) = key(services) {
    val host = LocalPlatformUiHost.current
    val vpnState by services.vpnState.collectAsState()
    var state by remember {
        val tab = if (services.openSubscribed) BULLETIN_TAB_SUBSCRIBED else BulletinCategory.ALL.id
        mutableStateOf(BulletinListUiState(selectedTabId = tab, items = services.bulletin.items))
    }
    var retry by remember { mutableIntStateOf(0) }
    var page by remember { mutableStateOf<String?>(null) }
    val tab = state.selectedTabId
    val rules = services.subscription
    LaunchedEffect(tab, retry, page) {
        val category = BulletinCategory.fromId(tab)
        val more = page != null
        state = state.copy(isLoading = !more, isLoadingMore = more, errorMessage = null)
        request { services.runtime.bulletinClient.fetch(category, page) }
            .onSuccess { result ->
                val items = if (more) (state.items + result.items).distinctBy { it.id } else result.items
                state = state.copy(items = items, isLoading = false, isLoadingMore = false,
                    nextPageUrl = result.nextPageUrl)
                if (!more && category == BulletinCategory.ALL) {
                    services.bulletin = services.bulletin.copy(items = items, errorMessage = null)
                }
            }
            .onFailure { state = state.copy(isLoading = false, isLoadingMore = false,
                errorMessage = "公告加载失败") }
    }
    val displayed = state.items.filter {
        val field = if (state.searchScope == BulletinSearchScope.TITLE) it.title else it.publisher
        (tab != BULLETIN_TAB_SUBSCRIBED || rules.matches(it)) && field.contains(state.activeSearchQuery, true)
    }
    BulletinContent(
        uiState = state.copy(items = displayed, subscription = rules, readIds = services.bulletin.readIds,
            totalCount = displayed.size),
        isVpnConnecting = vpnState is CampusVpnGateway.State.Connecting,
        supportsBackgroundNotify = false,
        actions = BulletinActions(
            onBack = back,
            onRefreshCurrentTab = { page = null; retry++ },
            onLoadMore = { if (!state.isLoading && !state.isLoadingMore) state.nextPageUrl?.let { page = it; retry++ } },
            onUpdateSearchQuery = { state = state.copy(searchQuery = it) },
            onSetSearchScope = { state = state.copy(searchScope = it) },
            onSubmitSearch = { state = state.copy(activeSearchQuery = state.searchQuery.trim()) },
            onClearSearch = { state = state.copy(searchQuery = "", activeSearchQuery = "") },
            onSelectTab = {
                if (tab != it) {
                    page = null
                    state = BulletinListUiState(selectedTabId = it, isLoading = true)
                }
            },
            onOpenArticle = { item ->
                services.markRead(item.id)
                val external = onOpenArticle
                if (external != null) external(item) else host.openUrl(item.url)
            },
            onSetSubscriptionSheetVisible = { state = state.copy(subscriptionSheetVisible = it) },
            onToggleCategory = { id ->
                val ids = rules.categoryIds
                services.subscription = rules.copy(categoryIds = if (id in ids) ids - id else ids + id)
            },
            onAddKeyword = { raw ->
                val keyword = raw.trim()
                if (keyword.isNotEmpty()) services.subscription = rules.copy(keywords = (rules.keywords + keyword).distinct())
            },
            onRemoveKeyword = { services.subscription = rules.copy(keywords = rules.keywords - it) },
        ),
    )
}
