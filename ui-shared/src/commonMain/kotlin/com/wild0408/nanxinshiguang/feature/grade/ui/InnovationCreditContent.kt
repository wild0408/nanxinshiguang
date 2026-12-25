package com.wild0408.nanxinshiguang.feature.grade.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioPullRefreshBox
import com.wild0408.nanxinshiguang.core.ui.components.NexioSkeletonListCard
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditItem
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditState
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationCreditStatus
import com.wild0408.nanxinshiguang.feature.grade.data.InnovationStatusKind
import com.haooz.softglass.shape.ContinuousRoundedRectangle

private val ApprovedGreen = Color(0xFF2E9E5B)
private val PendingAmber = Color(0xFFD9822B)

@Composable
fun InnovationCreditContent(
    state: InnovationCreditState,
    isTunnelConnecting: Boolean,
    onRefresh: () -> Unit,
    onOpenPortalAccount: () -> Unit,
    onBack: () -> Unit,
) {
    val snapshot = state.snapshot

    DocumentPageScaffold(
        title = "双创学分",
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = { if (!state.loading) onRefresh() },
                backdrop = backdrop,
                icon = NexioIcons.Refresh,
                contentDescription = "刷新双创学分",
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        NexioPullRefreshBox(
            isRefreshing = state.loading,
            onRefresh = { if (!state.loading) onRefresh() },
            indicatorTopPadding = paddingValues.calculateTopPadding(),
            modifier = Modifier.fillMaxSize(),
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
                if (!state.error.isNullOrBlank()) {
                    item(key = "error") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            NexioText(
                                text = state.error.orEmpty(),
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.error,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                }

                when {
                    state.status == InnovationCreditStatus.NotLoggedIn && snapshot == null -> {
                        item(key = "not_logged_in") {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    NexioText(
                                        text = "尚未绑定统一门户",
                                        style = NexioTheme.textStyles.title4,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                    NexioTextButton(
                                        text = "前往绑定",
                                        primary = true,
                                        onClick = onOpenPortalAccount,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }

                    state.loading && snapshot == null -> {
                        if (isTunnelConnecting) {
                            item(key = "vpn_connecting") {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioText(
                                            text = "首次访问正在建立校外加密通道，请稍候…",
                                            style = NexioTheme.textStyles.body2,
                                            color = NexioTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                        item(key = "loading_skeleton") {
                            NexioSkeletonListCard(rows = 4)
                        }
                    }

                    snapshot != null -> {
                        item(key = "hero") {
                            val gradeColor = when (snapshot.gradeKind) {
                                InnovationStatusKind.APPROVED -> ApprovedGreen
                                InnovationStatusKind.REJECTED -> NexioTheme.colorScheme.error
                                else -> NexioTheme.colorScheme.primary
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics(mergeDescendants = true) {},
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        NexioText(
                                            text = "双创总学分",
                                            style = NexioTheme.textStyles.footnote1,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                        NexioText(
                                            text = snapshot.totalScore.ifBlank { "0" },
                                            style = TextStyle(
                                                fontSize = 34.sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = TabularNumberFontFeature,
                                            ),
                                            color = NexioTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (snapshot.gradeText.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(ContinuousRoundedRectangle(10.dp))
                                                    .background(gradeColor.copy(alpha = 0.14f))
                                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                            ) {
                                                NexioText(
                                                    text = snapshot.gradeText,
                                                    style = NexioTheme.textStyles.body2,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = gradeColor,
                                                )
                                            }
                                        }
                                        NexioText(
                                            text = "共 ${snapshot.items.size} 条认定记录",
                                            style = NexioTheme.textStyles.footnote1.copy(
                                                fontFeatureSettings = TabularNumberFontFeature,
                                            ),
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }

                        if (snapshot.items.isEmpty()) {
                            item(key = "empty_items") {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 28.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        NexioText(
                                            text = "暂无双创学分认定明细",
                                            style = NexioTheme.textStyles.body2,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        } else {
                            item(key = "items_title") {
                                SmallTitle(text = "认定明细（${snapshot.items.size}）")
                            }
                            itemsIndexed(snapshot.items, key = { idx, item -> "${idx}_${item.name}_${item.date}" }) { _, item ->
                                InnovationCreditItemCard(item = item)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InnovationCreditItemCard(item: InnovationCreditItem) {
    val statusColor = when (item.statusKind) {
        InnovationStatusKind.APPROVED -> ApprovedGreen
        InnovationStatusKind.REJECTED -> NexioTheme.colorScheme.error
        InnovationStatusKind.PENDING -> PendingAmber
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                NexioText(
                    text = item.name,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.score.isNotBlank()) {
                    NexioText(
                        text = "+${item.score} 分",
                        style = NexioTheme.textStyles.body1.copy(
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
            if (item.categoryPath.isNotBlank()) {
                NexioText(
                    text = item.categoryPath,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = listOf(item.date, item.batch).filter { it.isNotBlank() }.joinToString(" · "),
                    style = NexioTheme.textStyles.footnote2.copy(
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (item.status.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(8.dp))
                            .background(statusColor.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        NexioText(
                            text = item.status,
                            style = NexioTheme.textStyles.footnote2,
                            fontWeight = FontWeight.Medium,
                            color = statusColor,
                        )
                    }
                }
            }
        }
    }
}
