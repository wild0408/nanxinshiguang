package com.wild0408.nanxinshiguang.feature.bulletin.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.ArrowUpwardIcon
import com.wild0408.nanxinshiguang.core.ui.components.CampusTunnelConnectingHintCard
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSearchScope
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.a11y_refresh
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_action_exit_search
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_action_search
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_action_subscribe
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_empty_default
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_empty_search_format
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_footer_loaded_count
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_footer_search_prefix
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_footer_total_count
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_load_more
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_loading_more
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_scroll_top_a11y
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_search_clear_a11y
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_search_publisher_hint
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_search_title_hint
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_sub_empty_action
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_sub_empty_desc
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_sub_empty_title
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_tab_subscribed
import com.wild0408.nanxinshiguang.uishared.resources.bulletin_title
import com.wild0408.nanxinshiguang.uishared.resources.service_action_retry
import com.wild0408.nanxinshiguang.uishared.resources.service_bulletin_all
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private val SubscribedGreen = Color(0xFF2E9E5B)

@Composable
fun BulletinContent(
    uiState: BulletinListUiState,
    isVpnConnecting: Boolean,
    actions: BulletinActions,
    supportsBackgroundNotify: Boolean = true,
    notificationDeliveryState: BulletinNotificationDeliveryState = BulletinNotificationDeliveryState.READY,
) {
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    DocumentPageScaffold(
        title = stringResource(Res.string.bulletin_title),
        onBack = actions.onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (uiState.subscription.hasRules) {
                                NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
                            } else {
                                NexioTheme.colorScheme.secondaryContainer
                            },
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            actions.onSetSubscriptionSheetVisible(true)
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (uiState.subscription.hasRules) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(SubscribedGreen),
                            )
                        }
                        NexioText(
                            text = stringResource(Res.string.bulletin_action_subscribe),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (uiState.subscription.hasRules) {
                                NexioTheme.colorScheme.primary
                            } else {
                                NexioTheme.colorScheme.onSurface
                            },
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        actions.onRefreshCurrentTab()
                    },
                    backdrop = backdrop,
                    icon = NexioIcons.Refresh,
                    contentDescription = stringResource(Res.string.a11y_refresh),
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
            }
        },
        floatingActionButton = { backdrop ->
            val scope = rememberCoroutineScope()
            val showFab by remember(listState) {
                derivedStateOf {
                    listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 240
                }
            }
            if (showFab) {
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        scope.launch { listState.animateScrollToItem(0) }
                    },
                    backdrop = backdrop,
                    icon = ArrowUpwardIcon,
                    contentDescription = stringResource(Res.string.bulletin_scroll_top_a11y),
                    backdropAlpha = 1f,
                    shadowAlpha = 1f,
                )
            }
        },
    ) { paddingValues, scrollBehavior, _ ->
        NexioPullRefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = actions.onRefreshCurrentTab,
            indicatorTopPadding = paddingValues.calculateTopPadding(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = paddingValues.calculateTopPadding() + 8.dp,
                    bottom = paddingValues.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 1. 官方全站联网搜索栏
                item(key = "bulletin_search_bar") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                TextField(
                                    value = uiState.searchQuery,
                                    onValueChange = actions.onUpdateSearchQuery,
                                    label = if (uiState.searchScope == BulletinSearchScope.TITLE) {
                                        stringResource(Res.string.bulletin_search_title_hint)
                                    } else {
                                        stringResource(Res.string.bulletin_search_publisher_hint)
                                    },
                                    singleLine = true,
                                    trailingIcon = if (uiState.searchQuery.isNotEmpty() || uiState.isSearchMode) {
                                        {
                                            Box(
                                                modifier = Modifier
                                                    .padding(end = 10.dp)
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        keyboardController?.hide()
                                                        actions.onClearSearch()
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                NexioIcon(
                                                    imageVector = NexioIcons.Close,
                                                    contentDescription = stringResource(Res.string.bulletin_search_clear_a11y),
                                                    tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(NexioTheme.colorScheme.primary)
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        keyboardController?.hide()
                                        actions.onSubmitSearch()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.bulletin_action_search),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onPrimary,
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BulletinSearchScope.entries.forEach { scope ->
                                val selected = uiState.searchScope == scope
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (selected) NexioTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            else NexioTheme.colorScheme.secondaryContainer,
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            actions.onSetSearchScope(scope)
                                        }
                                        .padding(horizontal = 11.dp, vertical = 5.dp),
                                ) {
                                    NexioText(
                                        text = scope.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) {
                                            NexioTheme.colorScheme.primary
                                        } else {
                                            NexioTheme.colorScheme.onSurfaceVariantSummary
                                        },
                                    )
                                }
                            }
                            if (uiState.isSearchMode) {
                                Spacer(modifier = Modifier.weight(1f))
                                NexioText(
                                    text = stringResource(Res.string.bulletin_action_exit_search),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = NexioTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clickable {
                                            keyboardController?.hide()
                                            actions.onClearSearch()
                                        }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                // 2. 横向分类胶囊栏
                if (!uiState.isSearchMode) {
                    item(key = "bulletin_category_row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 2.dp),
                        ) {
                            item(key = BULLETIN_TAB_SUBSCRIBED) {
                                CategoryFilterPill(
                                    label = stringResource(Res.string.bulletin_tab_subscribed),
                                    selected = uiState.selectedTabId == BULLETIN_TAB_SUBSCRIBED,
                                    showDot = uiState.subscription.hasRules,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        actions.onSelectTab(BULLETIN_TAB_SUBSCRIBED)
                                    },
                                )
                            }
                            items(BulletinCategory.entries, key = { it.id }) { category ->
                                CategoryFilterPill(
                                    label = if (category == BulletinCategory.ALL) {
                                        stringResource(Res.string.service_bulletin_all)
                                    } else {
                                        category.label
                                    },
                                    selected = uiState.selectedTabId == category.id,
                                    showDot = category.id in uiState.subscription.categoryIds,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        actions.onSelectTab(category.id)
                                    },
                                )
                            }
                        }
                    }
                }

                // 3. 「我的订阅」未配置规则时的引导卡片
                if (!uiState.isSearchMode &&
                    uiState.selectedTabId == BULLETIN_TAB_SUBSCRIBED &&
                    !uiState.subscription.hasRules
                ) {
                    item(key = "subscription_empty_guide") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.bulletin_sub_empty_title),
                                    style = NexioTheme.textStyles.title4,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                )
                                NexioText(
                                    text = stringResource(Res.string.bulletin_sub_empty_desc),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                NexioTextButton(
                                    text = stringResource(Res.string.bulletin_sub_empty_action),
                                    onClick = { actions.onSetSubscriptionSheetVisible(true) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                } else {
                    // 4. 错误提示条
                    uiState.errorMessage?.let { err ->
                        item(key = "bulletin_error") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    NexioText(
                                        text = err,
                                        fontSize = 13.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    NexioText(
                                        text = stringResource(Res.string.service_action_retry),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.primary,
                                        modifier = Modifier.clickable(onClick = actions.onRefreshCurrentTab),
                                    )
                                }
                            }
                        }
                    }

                    // 5. 骨架占位 / 空状态 / 列表项
                    val visibleItems = uiState.items
                    if (visibleItems.isEmpty() && uiState.isLoading) {
                        if (isVpnConnecting) {
                            item(key = "bulletin_vpn_connecting") {
                                CampusTunnelConnectingHintCard()
                            }
                        }
                        items(5, key = { "skeleton_$it" }) {
                            BulletinSkeletonCard()
                        }
                    } else if (visibleItems.isEmpty()) {
                        item(key = "bulletin_empty") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp, horizontal = 20.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    NexioText(
                                        text = if (uiState.isSearchMode) {
                                            stringResource(Res.string.bulletin_empty_search_format, uiState.activeSearchQuery)
                                        } else {
                                            stringResource(Res.string.bulletin_empty_default)
                                        },
                                        fontSize = 14.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    } else {
                        items(visibleItems, key = { it.id }) { item ->
                            BulletinItemCard(
                                item = item,
                                isRead = item.id in uiState.readIds,
                                onClick = { actions.onOpenArticle(item) },
                            )
                        }

                        // 6. 分页加载更多
                        item(key = "bulletin_footer") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (uiState.nextPageUrl != null) {
                                    NexioTextButton(
                                        text = if (uiState.isLoadingMore) {
                                            stringResource(Res.string.bulletin_loading_more)
                                        } else {
                                            stringResource(Res.string.bulletin_load_more)
                                        },
                                        onClick = actions.onLoadMore,
                                        enabled = !uiState.isLoadingMore,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                val searchPrefix = if (uiState.isSearchMode) {
                                    stringResource(Res.string.bulletin_footer_search_prefix, uiState.activeSearchQuery)
                                } else {
                                    ""
                                }
                                val loadedPart = stringResource(Res.string.bulletin_footer_loaded_count, visibleItems.size)
                                val totalPart = uiState.totalCount?.takeIf { it >= visibleItems.size }?.let { total ->
                                    stringResource(Res.string.bulletin_footer_total_count, total)
                                }.orEmpty()
                                NexioText(
                                    text = searchPrefix + loadedPart + totalPart,
                                    style = TextStyle(
                                        fontSize = 12.sp,
                                        fontFeatureSettings = TabularNumberFontFeature,
                                    ),
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    BulletinSubscriptionSheet(
        visible = uiState.subscriptionSheetVisible,
        config = uiState.subscription,
        supportsBackgroundNotify = supportsBackgroundNotify,
        notificationDeliveryState = notificationDeliveryState,
        onDismiss = { actions.onSetSubscriptionSheetVisible(false) },
        onToggleCategory = actions.onToggleCategory,
        onAddKeyword = actions.onAddKeyword,
        onRemoveKeyword = actions.onRemoveKeyword,
        onToggleNotifyEnabled = actions.onToggleNotifyEnabled,
        onFixNotificationDelivery = actions.onFixNotificationDelivery,
        onSetIntervalMinutes = actions.onSetIntervalMinutes,
        onTriggerImmediateCheck = actions.onTriggerImmediateCheck,
        onSendTestNotification = actions.onSendTestNotification,
    )
}

@Composable
private fun CategoryFilterPill(
    label: String,
    selected: Boolean,
    showDot: Boolean,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.primary
        } else {
            NexioTheme.colorScheme.surfaceContainer
        },
        label = "cat_bg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            NexioTheme.colorScheme.onPrimary
        } else {
            NexioTheme.colorScheme.onSurface
        },
        label = "cat_fg",
    )
    Box(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (selected) NexioTheme.colorScheme.onPrimary else SubscribedGreen),
                )
            }
            NexioText(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = textColor,
            )
        }
    }
}
