package com.wild0408.nanxinshiguang.app

import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.platform.LocalPlatformUiHost
import com.wild0408.nanxinshiguang.core.ui.platform.PlatformNotificationPermission
import com.wild0408.nanxinshiguang.core.ui.viewmodel.SharedBulletinViewModel
import com.wild0408.nanxinshiguang.core.vpn.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.bulletin.data.*
import com.wild0408.nanxinshiguang.feature.bulletin.ui.*
import kotlinx.coroutines.flow.StateFlow

@Composable
fun LiveBulletin(
    services: CampusServices,
    back: () -> Unit,
    onOpenArticle: ((BulletinItem) -> Unit)? = null,
) = key(services) {
    val host = LocalPlatformUiHost.current
    val repo = services.runtime.bulletinRepository
    val vpnState by services.vpnState.collectAsState()
    val initialTabId = remember(services) {
        if (services.openSubscribed) BULLETIN_TAB_SUBSCRIBED else BulletinCategory.ALL.id
    }
    val vm: SharedBulletinViewModel = viewModel(key = "bulletin_${services.account.orEmpty()}_$initialTabId") {
        SharedBulletinViewModel(
            initialTabId = initialTabId,
            formatError = { err, fallback -> friendlyErrorMessage(err, fallback) },
            dataSource = object : BulletinControllerDataSource {
                override val subscription: StateFlow<BulletinSubscriptionConfig> = repo.subscription
                override val readIds: StateFlow<Set<String>> = repo.readIds
                override suspend fun cachedPage(categoryId: String) = repo.cachedPage(categoryId)
                override suspend fun cachedSubscribedItems() = repo.cachedSubscribedItems()
                override suspend fun fetchCategoryPage(category: BulletinCategory, pageUrl: String?) =
                    repo.fetchCategoryPage(category, pageUrl)

                override suspend fun fetchSubscribedFeed() = repo.fetchSubscribedFeed()
                override suspend fun search(keyword: String, scope: BulletinSearchScope, pageUrl: String?) =
                    repo.search(keyword, scope, pageUrl)

                override suspend fun updateSubscription(
                    transform: (BulletinSubscriptionConfig) -> BulletinSubscriptionConfig,
                ) = repo.updateSubscription(transform)

                override suspend fun onSubscriptionUpdated(
                    updated: BulletinSubscriptionConfig,
                    rulesChanged: Boolean,
                    isOnSubscribedTab: Boolean,
                ) {
                    if (rulesChanged && !isOnSubscribedTab) {
                        repo.refreshPreview()
                    }
                }

                override suspend fun markAsRead(articleId: String) = repo.markAsRead(articleId)
            },
        )
    }
    val controller = vm.controller
    val uiState by vm.listState.collectAsState()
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

    LaunchedEffect(controller, initialTabId) { controller.selectTab(initialTabId) }
    val isVpnReady = vpnState is CampusVpnGateway.State.Ready
    LaunchedEffect(isVpnReady) {
        if (isVpnReady && !uiState.isLoading && (uiState.errorMessage != null || uiState.items.isEmpty())) {
            controller.refreshCurrentTab()
        }
    }

    BulletinContent(
        uiState = uiState,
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
                controller.markRead(item.id)
                val external = onOpenArticle
                if (external != null) external(item) else host.openUrl(item.url)
            },
            onSetSubscriptionSheetVisible = controller::setSubscriptionSheetVisible,
            onToggleCategory = controller::toggleCategorySubscription,
            onAddKeyword = controller::addKeyword,
            onRemoveKeyword = controller::removeKeyword,
            onToggleNotifyEnabled = controller::setNotifyEnabled,
            onSetIntervalMinutes = controller::setCheckIntervalMinutes,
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
