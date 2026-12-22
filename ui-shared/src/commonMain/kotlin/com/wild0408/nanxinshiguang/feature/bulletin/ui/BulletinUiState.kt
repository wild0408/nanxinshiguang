package com.wild0408.nanxinshiguang.feature.bulletin.ui

import androidx.compose.runtime.Immutable
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSearchScope
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSubscriptionConfig

const val BULLETIN_TAB_SUBSCRIBED = "subscribed"

/** 跨平台公告通知投递就绪状态（与 Android NotificationDeliveryStatus 解耦）。 */
enum class BulletinNotificationDeliveryState {
    READY,
    MISSING_PERMISSION,
    APP_NOTIFICATIONS_DISABLED,
    CHANNEL_DISABLED,
}

@Immutable
data class BulletinPreviewUiState(
    val items: List<BulletinItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasSubscription: Boolean = false,
    val readIds: Set<String> = emptySet(),
)

@Immutable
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

@Immutable
data class BulletinActions(
    val onBack: () -> Unit,
    val onRefreshCurrentTab: () -> Unit = {},
    val onUpdateSearchQuery: (String) -> Unit = {},
    val onSetSearchScope: (BulletinSearchScope) -> Unit = {},
    val onSubmitSearch: () -> Unit = {},
    val onClearSearch: () -> Unit = {},
    val onSelectTab: (String) -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onOpenArticle: (BulletinItem) -> Unit = {},
    val onSetSubscriptionSheetVisible: (Boolean) -> Unit = {},
    val onToggleCategory: (String) -> Unit = {},
    val onAddKeyword: (String) -> Unit = {},
    val onRemoveKeyword: (String) -> Unit = {},
    val onToggleNotifyEnabled: (Boolean) -> Unit = {},
    val onFixNotificationDelivery: () -> Unit = {},
    val onSetIntervalMinutes: (Int) -> Unit = {},
    val onTriggerImmediateCheck: () -> Unit = {},
    val onSendTestNotification: () -> Unit = {},
)
