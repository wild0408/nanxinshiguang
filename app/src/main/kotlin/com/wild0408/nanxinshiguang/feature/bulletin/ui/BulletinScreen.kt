package com.wild0408.nanxinshiguang.feature.bulletin.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.platform.oem.OemLauncherBadgeManager
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.service.notification.BulletinNotificationRenderer
import com.wild0408.nanxinshiguang.service.notification.NotificationChannels
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryGuard
import com.wild0408.nanxinshiguang.service.notification.NotificationDeliveryStatus
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun BulletinScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    initialSubscribedTab: Boolean = false,
    viewModel: BulletinViewModel = koinViewModel(),
) {
    val uiState by viewModel.listState.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var rationaleBeforeRequest by remember { mutableStateOf(false) }
    var deliveryStatus by remember {
        mutableStateOf(
            NotificationDeliveryGuard.checkChannelDelivery(
                context,
                NotificationChannels.BULLETIN_SUBSCRIPTION,
            ),
        )
    }

    fun refreshDeliveryStatus() {
        deliveryStatus = NotificationDeliveryGuard.checkChannelDelivery(
            context,
            NotificationChannels.BULLETIN_SUBSCRIPTION,
        )
    }

    LaunchedEffect(initialSubscribedTab) {
        val target = if (initialSubscribedTab) BULLETIN_TAB_SUBSCRIBED else BulletinCategory.ALL.id
        viewModel.openList(target)
        OemLauncherBadgeManager.clearBadge(context)
    }

    DisposableEffect(lifecycleOwner, uiState.subscriptionSheetVisible) {
        if (uiState.subscriptionSheetVisible) refreshDeliveryStatus()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshDeliveryStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        refreshDeliveryStatus()
        if (granted) {
            viewModel.setNotifyEnabled(true)
        } else {
            val permanentlyDenied = !rationaleBeforeRequest &&
                !NotificationDeliveryGuard.shouldShowNotificationRationale(context)
            if (permanentlyDenied) {
                ToastManager.show("通知权限已被永久拒绝，请在系统设置中开启")
                NotificationDeliveryGuard.openAppNotificationSettings(context)
            } else {
                ToastManager.show("需要通知权限才能接收公告提醒")
            }
        }
    }

    fun handleNotificationGuardRedirect(status: NotificationDeliveryStatus) {
        when (status) {
            NotificationDeliveryStatus.READY -> Unit
            NotificationDeliveryStatus.MISSING_PERMISSION -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    rationaleBeforeRequest = NotificationDeliveryGuard.shouldShowNotificationRationale(context)
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED -> {
                ToastManager.show("应用通知总开关已关闭，请前往系统设置开启")
                NotificationDeliveryGuard.openAppNotificationSettings(context)
            }
            NotificationDeliveryStatus.CHANNEL_DISABLED -> {
                ToastManager.show("校园公告订阅渠道已关闭，请在通知类别中重新开启")
                NotificationDeliveryGuard.openChannelNotificationSettings(
                    context,
                    NotificationChannels.BULLETIN_SUBSCRIPTION,
                )
            }
        }
    }

    val actions = remember(viewModel, onBack, onNavigate, context) {
        BulletinActions(
            onBack = onBack,
            onRefreshCurrentTab = viewModel::refreshCurrentTab,
            onUpdateSearchQuery = viewModel::updateSearchQuery,
            onSetSearchScope = viewModel::setSearchScope,
            onSubmitSearch = viewModel::submitSearch,
            onClearSearch = viewModel::clearSearch,
            onSelectTab = viewModel::selectTab,
            onLoadMore = viewModel::loadMore,
            onOpenArticle = { item ->
                viewModel.markRead(item.id)
                onNavigate(
                    Destination.BulletinDetail(
                        id = item.id,
                        title = item.title,
                        url = item.url,
                        publisher = item.publisher,
                        publishDate = item.publishDate,
                        categoryLabel = item.categoryLabel,
                    ),
                )
            },
            onSetSubscriptionSheetVisible = viewModel::setSubscriptionSheetVisible,
            onToggleCategory = viewModel::toggleCategorySubscription,
            onAddKeyword = viewModel::addKeyword,
            onRemoveKeyword = viewModel::removeKeyword,
            onToggleNotifyEnabled = { checked ->
                if (checked) {
                    refreshDeliveryStatus()
                    if (deliveryStatus != NotificationDeliveryStatus.READY) {
                        handleNotificationGuardRedirect(deliveryStatus)
                        return@BulletinActions
                    }
                }
                viewModel.setNotifyEnabled(checked)
            },
            onFixNotificationDelivery = {
                refreshDeliveryStatus()
                handleNotificationGuardRedirect(deliveryStatus)
            },
            onSetIntervalMinutes = viewModel::setCheckIntervalMinutes,
            onTriggerImmediateCheck = viewModel::triggerImmediateBulletinCheck,
            onSendTestNotification = {
                val res = BulletinNotificationRenderer.showTestNotification(context)
                refreshDeliveryStatus()
                if (res == NotificationDeliveryStatus.READY) {
                    ToastManager.show("测试公告通知已发送")
                } else {
                    handleNotificationGuardRedirect(res)
                }
            },
        )
    }

    BulletinContent(
        uiState = uiState,
        isVpnConnecting = vpnState is CampusVpnGateway.State.Connecting,
        actions = actions,
        supportsBackgroundNotify = true,
        notificationDeliveryState = deliveryStatus.toSharedState(),
    )
}

private fun NotificationDeliveryStatus.toSharedState(): BulletinNotificationDeliveryState = when (this) {
    NotificationDeliveryStatus.READY -> BulletinNotificationDeliveryState.READY
    NotificationDeliveryStatus.MISSING_PERMISSION -> BulletinNotificationDeliveryState.MISSING_PERMISSION
    NotificationDeliveryStatus.APP_NOTIFICATIONS_DISABLED -> BulletinNotificationDeliveryState.APP_NOTIFICATIONS_DISABLED
    NotificationDeliveryStatus.CHANNEL_DISABLED -> BulletinNotificationDeliveryState.CHANNEL_DISABLED
}
