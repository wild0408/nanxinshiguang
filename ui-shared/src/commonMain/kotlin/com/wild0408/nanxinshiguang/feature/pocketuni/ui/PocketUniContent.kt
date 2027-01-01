package com.wild0408.nanxinshiguang.feature.pocketuni.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.nexioui.topappbar.SharedScrollBehavior
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivitySort
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniAuthState
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditSummary
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniMyActivityType
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniUserProfile
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.person_24px
import org.jetbrains.compose.resources.vectorResource
import com.haooz.softglass.shape.ContinuousCapsule

internal val PuGreen = Color(0xFF2E9E5B)
internal val PuRed = Color(0xFFE05252)
internal val PuAmber = Color(0xFFD9822B)

@Composable
fun PocketUniContent(
    authState: PocketUniAuthState,
    profile: PocketUniUserProfile?,
    creditSummary: PocketUniCreditSummary?,
    uiState: PocketUniUiState,
    actions: PocketUniActions,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var showAccountSheet by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { actions.onStopQrPolling() }
    }

    val isLoggedIn = authState is PocketUniAuthState.LoggedIn

    Box(modifier = Modifier.fillMaxSize()) {
        DocumentPageScaffold(
            title = "PU 第二课堂",
            onBack = onBack,
            endAction = if (isLoggedIn) {
                { backdropAlpha, shadowAlpha, backdrop ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { showAccountSheet = true },
                            backdrop = backdrop,
                            icon = vectorResource(Res.drawable.person_24px),
                            contentDescription = "PU 账号管理",
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                actions.onRefreshCurrentTab()
                            },
                            backdrop = backdrop,
                            icon = NexioIcons.Refresh,
                            contentDescription = "刷新",
                            backdropAlpha = backdropAlpha,
                            shadowAlpha = shadowAlpha,
                        )
                    }
                }
            } else {
                null
            },
        ) { paddingValues, scrollBehavior, _ ->
            when (val auth = authState) {
                PocketUniAuthState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = "正在读取 PU 登录状态…",
                            style = NexioTheme.textStyles.body2,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }

                PocketUniAuthState.LoggedOut,
                is PocketUniAuthState.Invalid,
                -> {
                    PocketUniLoginContent(
                        uiState = uiState,
                        invalidHint = (auth as? PocketUniAuthState.Invalid)?.message,
                        paddingValues = paddingValues,
                        scrollBehavior = scrollBehavior,
                        actions = actions,
                    )
                }

                is PocketUniAuthState.LoggedIn -> {
                    PocketUniDashboardContent(
                        uiState = uiState,
                        profile = profile,
                        creditSummary = creditSummary,
                        paddingValues = paddingValues,
                        scrollBehavior = scrollBehavior,
                        actions = actions,
                        onOpenAccountSheet = { showAccountSheet = true },
                    )
                }
            }
        }

        PocketUniActivityDetailSheet(
            sheetState = uiState.detailSheet,
            actions = actions,
            onDismiss = actions.onDismissActivityDetail,
        )

        PocketUniAccountSheet(
            show = showAccountSheet && isLoggedIn,
            auth = authState as? PocketUniAuthState.LoggedIn,
            profile = profile,
            onDismiss = { showAccountSheet = false },
            onLogout = {
                showAccountSheet = false
                actions.onLogout()
            },
        )
    }
}

@Composable
private fun PocketUniDashboardContent(
    uiState: PocketUniUiState,
    profile: PocketUniUserProfile?,
    creditSummary: PocketUniCreditSummary?,
    paddingValues: PaddingValues,
    scrollBehavior: SharedScrollBehavior,
    actions: PocketUniActions,
    onOpenAccountSheet: () -> Unit,
) {
    val isRefreshing = when (uiState.activeTab) {
        PocketUniTab.CREDIT -> uiState.refreshingOverview || uiState.creditDetailLoading
        PocketUniTab.ACTIVITIES -> uiState.activitiesLoading
        PocketUniTab.MY_ACTIVITIES -> uiState.myActivitiesLoading
    }
    NexioPullRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = actions.onRefreshCurrentTab,
        indicatorTopPadding = paddingValues.calculateTopPadding(),
    ) {
        LazyColumn(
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "pu_tab_switcher") {
                PocketUniSegmentedCardSwitcher(
                    items = PocketUniTab.entries,
                    selected = uiState.activeTab,
                    labelOf = { it.label },
                    onSelect = actions.onSelectTab,
                )
            }

            when (uiState.activeTab) {
                PocketUniTab.CREDIT -> {
                    item(key = "pu_credit_hero") {
                        PocketUniCreditHeroCard(
                            profile = profile,
                            summary = creditSummary,
                            refreshing = uiState.refreshingOverview,
                            error = uiState.overviewError,
                            onOpenAccount = onOpenAccountSheet,
                        )
                    }

                    item(key = "pu_credit_sub_tabs") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallTitle(text = "学分明细")
                            PocketUniSegmentedCardSwitcher(
                                items = PocketUniCreditSubTab.entries,
                                selected = uiState.creditSubTab,
                                labelOf = { it.label },
                                onSelect = actions.onSelectCreditSubTab,
                            )
                        }
                    }

                    val categories = if (uiState.creditSubTab == PocketUniCreditSubTab.ACTIVITY) {
                        uiState.activityCategories
                    } else {
                        uiState.applyCategories
                    }
                    val selectedCategoryId = if (uiState.creditSubTab == PocketUniCreditSubTab.ACTIVITY) {
                        uiState.selectedActivityCategoryId
                    } else {
                        uiState.selectedApplyCategoryId
                    }
                    if (categories.isNotEmpty()) {
                        item(key = "pu_credit_categories") {
                            PocketUniCreditCategoryFilterRow(
                                categories = categories,
                                selectedId = selectedCategoryId,
                                onSelect = actions.onSelectCreditCategory,
                            )
                        }
                    }

                    if (!uiState.creditDetailError.isNullOrBlank()) {
                        item(key = "pu_credit_error") {
                            PocketUniErrorRetryCard(
                                message = uiState.creditDetailError,
                                onRetry = { actions.onLoadCreditDetails(true) },
                            )
                        }
                    }

                    if (uiState.creditSubTab == PocketUniCreditSubTab.ACTIVITY) {
                        if (uiState.activityCreditRecords.isEmpty()) {
                            item(key = "pu_credit_act_empty") {
                                if (uiState.creditDetailLoading) {
                                    NexioSkeletonListCard(rows = 4)
                                } else {
                                    PocketUniEmptyStateCard(text = "暂无活动学分记录")
                                }
                            }
                        } else {
                            items(
                                items = uiState.activityCreditRecords,
                                key = { "credit_act_${it.id}_${it.name}" },
                            ) { record ->
                                PocketUniCreditActivityRecordCard(record = record)
                            }
                            if (uiState.activityCreditHasMore) {
                                item(key = "pu_credit_act_more") {
                                    PocketUniLoadMoreRow(
                                        loading = uiState.creditDetailLoading,
                                        onLoadMore = { actions.onLoadCreditDetails(false) },
                                    )
                                }
                            }
                        }
                    } else {
                        if (uiState.applyCreditRecords.isEmpty()) {
                            item(key = "pu_credit_apply_empty") {
                                if (uiState.creditDetailLoading) {
                                    NexioSkeletonListCard(rows = 4)
                                } else {
                                    PocketUniEmptyStateCard(text = "暂无成果认定记录")
                                }
                            }
                        } else {
                            items(
                                items = uiState.applyCreditRecords,
                                key = { "credit_apply_${it.id}_${it.name}" },
                            ) { record ->
                                PocketUniCreditApplyRecordCard(record = record)
                            }
                            if (uiState.applyCreditHasMore) {
                                item(key = "pu_credit_apply_more") {
                                    PocketUniLoadMoreRow(
                                        loading = uiState.creditDetailLoading,
                                        onLoadMore = { actions.onLoadCreditDetails(false) },
                                    )
                                }
                            }
                        }
                    }
                }

                PocketUniTab.ACTIVITIES -> {
                    item(key = "pu_activity_search_bar") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextField(
                                        value = uiState.activityQuery,
                                        onValueChange = actions.onUpdateActivityQuery,
                                        label = "搜索校园活动名称",
                                        useLabelAsPlaceholder = true,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    NexioTextButton(
                                        text = "搜索",
                                        onClick = { actions.onLoadActivities(true) },
                                        primary = true,
                                    )
                                }
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(PocketUniActivitySort.entries, key = { it.name }) { sort ->
                                        PocketUniFilterPill(
                                            label = sort.label,
                                            selected = uiState.activitySort == sort,
                                            onClick = { actions.onSelectActivitySort(sort) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!uiState.activitiesError.isNullOrBlank()) {
                        item(key = "pu_act_err") {
                            PocketUniErrorRetryCard(
                                message = uiState.activitiesError,
                                onRetry = { actions.onLoadActivities(true) },
                            )
                        }
                    }

                    if (uiState.activities.isEmpty()) {
                        item(key = "pu_act_empty") {
                            if (uiState.activitiesLoading) {
                                NexioSkeletonListCard(rows = 4)
                            } else {
                                PocketUniEmptyStateCard(text = "暂无符合条件的校园活动")
                            }
                        }
                    } else {
                        if (uiState.activitiesTotal > 0) {
                            item(key = "pu_act_count") {
                                SmallTitle(text = "共 ${uiState.activitiesTotal} 场活动")
                            }
                        }
                        items(
                            items = uiState.activities,
                            key = { "act_${it.id}" },
                        ) { item ->
                            PocketUniActivityItemCard(
                                item = item,
                                creditUnit = profile?.creditName.orEmpty().ifBlank { "学分" },
                                onClick = { actions.onOpenActivityDetail(item.id, item.name) },
                            )
                        }
                        if (uiState.activitiesHasMore) {
                            item(key = "pu_act_more") {
                                PocketUniLoadMoreRow(
                                    loading = uiState.activitiesLoading,
                                    onLoadMore = { actions.onLoadActivities(false) },
                                )
                            }
                        }
                    }
                }

                PocketUniTab.MY_ACTIVITIES -> {
                    item(key = "pu_my_filter") {
                        PocketUniSegmentedCardSwitcher(
                            items = PocketUniMyActivityType.entries,
                            selected = uiState.myActivityType,
                            labelOf = { it.label },
                            onSelect = actions.onSelectMyActivityType,
                        )
                    }

                    if (!uiState.myActivitiesError.isNullOrBlank()) {
                        item(key = "pu_my_err") {
                            PocketUniErrorRetryCard(
                                message = uiState.myActivitiesError,
                                onRetry = { actions.onLoadMyActivities(true) },
                            )
                        }
                    }

                    if (uiState.myActivities.isEmpty()) {
                        item(key = "pu_my_empty") {
                            if (uiState.myActivitiesLoading) {
                                NexioSkeletonListCard(rows = 4)
                            } else {
                                PocketUniEmptyStateCard(text = "暂无「${uiState.myActivityType.label}」活动")
                            }
                        }
                    } else {
                        if (uiState.myActivitiesTotal > 0) {
                            item(key = "pu_my_count") {
                                SmallTitle(text = "${uiState.myActivityType.label}（${uiState.myActivitiesTotal}）")
                            }
                        }
                        items(
                            items = uiState.myActivities,
                            key = { "my_act_${uiState.myActivityType.code}_${it.id}" },
                        ) { item ->
                            PocketUniActivityItemCard(
                                item = item,
                                creditUnit = profile?.creditName.orEmpty().ifBlank { "学分" },
                                onClick = { actions.onOpenActivityDetail(item.id, item.name) },
                            )
                        }
                        if (uiState.myActivitiesHasMore) {
                            item(key = "pu_my_more") {
                                PocketUniLoadMoreRow(
                                    loading = uiState.myActivitiesLoading,
                                    onLoadMore = { actions.onLoadMyActivities(false) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun <T> PocketUniSegmentedCardSwitcher(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    NexioSegmentedControl(
        options = items.map { NexioSegmentedOption(label = labelOf(it)) },
        selectedIndex = items.indexOf(selected).coerceAtLeast(0),
        onSelect = { idx -> items.getOrNull(idx)?.let(onSelect) },
    )
}

@Composable
internal fun PocketUniFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.secondaryContainer
    val fg = if (selected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurfaceVariantSummary
    Box(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(ContinuousCapsule)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = label,
            style = TextStyle(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = fg,
        )
    }
}

@Composable
internal fun PocketUniDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        NexioText(
            text = label,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.width(64.dp),
        )
        NexioText(
            text = value,
            style = NexioTheme.textStyles.footnote1.copy(
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = NexioTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
internal fun PocketUniEmptyStateCard(text: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            NexioText(
                text = text,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
internal fun PocketUniErrorRetryCard(
    message: String,
    onRetry: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            NexioText(
                text = message,
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            NexioText(
                text = "重试",
                style = NexioTheme.textStyles.body2,
                fontWeight = FontWeight.SemiBold,
                color = NexioTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onRetry)
                    .padding(start = 12.dp),
            )
        }
    }
}

@Composable
internal fun PocketUniLoadMoreRow(
    loading: Boolean,
    onLoadMore: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        NexioTextButton(
            text = if (loading) "加载中…" else "加载更多",
            onClick = onLoadMore,
            enabled = !loading,
            primary = false,
        )
    }
}

internal fun formatPocketUniCredit(value: Double?): String {
    if (value == null) return "--"
    return formatDecimal(value, 2)
}
