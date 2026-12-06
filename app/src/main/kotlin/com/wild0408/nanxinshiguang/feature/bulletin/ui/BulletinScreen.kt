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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.navigation.Destination
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinCategory
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinSearchScope
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.core.ui.components.ArrowUpwardIcon
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

private val SubscribedGreen = Color(0xFF2E9E5B)

@Composable
fun BulletinScreen(
    onNavigate: (Destination) -> Unit,
    onBack: () -> Unit,
    initialSubscribedTab: Boolean = false,
    viewModel: BulletinViewModel = koinViewModel(),
) {
    val uiState by viewModel.listState.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    val context = LocalContext.current
    LaunchedEffect(initialSubscribedTab) {
        val target = if (initialSubscribedTab) BULLETIN_TAB_SUBSCRIBED else BulletinCategory.ALL.id
        viewModel.openList(target)
        com.wild0408.nanxinshiguang.core.platform.oem.OemLauncherBadgeManager.clearBadge(context)
    }

    DocumentPageScaffold(
        title = stringResource(R.string.bulletin_title),
        onBack = onBack,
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
                            viewModel.setSubscriptionSheetVisible(true)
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
                            text = stringResource(R.string.bulletin_action_subscribe),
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
                        viewModel.refreshCurrentTab()
                    },
                    backdrop = backdrop,
                    icon = NexioIcons.Refresh,
                    contentDescription = stringResource(R.string.a11y_refresh),
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
            }
        },
        floatingActionButton = { backdrop ->
            val scope = rememberCoroutineScope()
            // 列表滚动离开首屏后出现，点击平滑回到顶部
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
                    contentDescription = stringResource(R.string.bulletin_scroll_top_a11y),
                    backdropAlpha = 1f,
                    shadowAlpha = 1f,
                )
            }
        },
    ) { paddingValues, scrollBehavior, _ ->
        NexioPullRefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = viewModel::refreshCurrentTab,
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
            // 1. 官方全站联网搜索栏（支持按标题 / 发布单位搜索全部历史公告）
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
                                onValueChange = viewModel::updateSearchQuery,
                                label = if (uiState.searchScope == BulletinSearchScope.TITLE) {
                                    stringResource(R.string.bulletin_search_title_hint)
                                } else {
                                    stringResource(R.string.bulletin_search_publisher_hint)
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
                                                    viewModel.clearSearch()
                                                },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            NexioIcon(
                                                imageVector = NexioIcons.Close,
                                                contentDescription = stringResource(R.string.bulletin_search_clear_a11y),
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
                                    viewModel.submitSearch()
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = stringResource(R.string.bulletin_action_search),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onPrimary,
                            )
                        }
                    }

                    // 搜标题 / 搜单位切换 + 搜索态提示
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
                                        viewModel.setSearchScope(scope)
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
                                text = stringResource(R.string.bulletin_action_exit_search),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable {
                                        keyboardController?.hide()
                                        viewModel.clearSearch()
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // 2. 横向分类胶囊栏（首位为「我的订阅」，后接官方 16 分类；搜索态下隐藏）
            if (!uiState.isSearchMode) {
                item(key = "bulletin_category_row") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        item(key = BULLETIN_TAB_SUBSCRIBED) {
                            CategoryFilterPill(
                                label = stringResource(R.string.bulletin_tab_subscribed),
                                selected = uiState.selectedTabId == BULLETIN_TAB_SUBSCRIBED,
                                showDot = uiState.subscription.hasRules,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectTab(BULLETIN_TAB_SUBSCRIBED)
                                },
                            )
                        }
                        items(BulletinCategory.entries, key = { it.id }) { category ->
                            CategoryFilterPill(
                                label = if (category == BulletinCategory.ALL) {
                                    stringResource(R.string.service_bulletin_all)
                                } else {
                                    category.label
                                },
                                selected = uiState.selectedTabId == category.id,
                                showDot = category.id in uiState.subscription.categoryIds,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.selectTab(category.id)
                                },
                            )
                        }
                    }
                }
            }

            // 3. 「我的订阅」未配置规则时的引导卡片
            if (!uiState.isSearchMode && uiState.selectedTabId == BULLETIN_TAB_SUBSCRIBED && !uiState.subscription.hasRules) {
                item(key = "subscription_empty_guide") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            NexioText(
                                text = stringResource(R.string.bulletin_sub_empty_title),
                                style = NexioTheme.textStyles.title4,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = stringResource(R.string.bulletin_sub_empty_desc),
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            NexioTextButton(
                                text = stringResource(R.string.bulletin_sub_empty_action),
                                onClick = { viewModel.setSubscriptionSheetVisible(true) },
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
                                    text = stringResource(R.string.service_action_retry),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.primary,
                                    modifier = Modifier.clickable { viewModel.refreshCurrentTab() },
                                )
                            }
                        }
                    }
                }

                // 5. 骨架占位 / 空状态 / 列表项
                val visibleItems = uiState.items
                if (visibleItems.isEmpty() && uiState.isLoading) {
                    if (vpnState is CampusVpnGateway.State.Connecting) {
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
                                        stringResource(R.string.bulletin_empty_search_format, uiState.activeSearchQuery)
                                    } else {
                                        stringResource(R.string.bulletin_empty_default)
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
                            onClick = {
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
                                        stringResource(R.string.bulletin_loading_more)
                                    } else {
                                        stringResource(R.string.bulletin_load_more)
                                    },
                                    onClick = { viewModel.loadMore() },
                                    enabled = !uiState.isLoadingMore,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            val searchPrefix = if (uiState.isSearchMode) {
                                stringResource(R.string.bulletin_footer_search_prefix, uiState.activeSearchQuery)
                            } else ""
                            val loadedPart = stringResource(R.string.bulletin_footer_loaded_count, visibleItems.size)
                            val totalPart = uiState.totalCount?.takeIf { it >= visibleItems.size }?.let { total ->
                                stringResource(R.string.bulletin_footer_total_count, total)
                            }.orEmpty()
                            val summary = searchPrefix + loadedPart + totalPart
                            NexioText(
                                text = summary,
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

    // 订阅管理底部弹窗（严格遵循全局 BlurBottomSheet 高度与底部安全区规范）
    BulletinSubscriptionSheet(
        visible = uiState.subscriptionSheetVisible,
        config = uiState.subscription,
        onDismiss = { viewModel.setSubscriptionSheetVisible(false) },
        onToggleCategory = viewModel::toggleCategorySubscription,
        onAddKeyword = viewModel::addKeyword,
        onRemoveKeyword = viewModel::removeKeyword,
        onSetNotifyEnabled = viewModel::setNotifyEnabled,
        onSetIntervalMinutes = viewModel::setCheckIntervalMinutes,
        onTriggerImmediateCheck = viewModel::triggerImmediateBulletinCheck,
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

@Composable
internal fun CampusTunnelConnectingHintCard(
    text: String = stringResource(R.string.bulletin_tunnel_connecting_hint),
) {
    val primary = NexioTheme.colorScheme.primary
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(primary),
            )
            NexioText(
                text = text,
                style = NexioTheme.textStyles.footnote1,
                fontWeight = FontWeight.Medium,
                color = primary,
            )
        }
    }
}
