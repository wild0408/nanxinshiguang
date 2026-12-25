package com.wild0408.nanxinshiguang.feature.pocketuni.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniActivityItem
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditActivityRecord
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditApplyRecord
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditCategory
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniCreditSummary
import com.wild0408.nanxinshiguang.feature.pocketuni.data.PocketUniUserProfile
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

@Composable
internal fun PocketUniCreditHeroCard(
    profile: PocketUniUserProfile?,
    summary: PocketUniCreditSummary?,
    refreshing: Boolean,
    error: String?,
    onOpenAccount: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val creditUnit = profile?.creditName.orEmpty().ifBlank { "学分" }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(ContinuousRoundedRectangle(10.dp))
                    .clickable(onClick = onOpenAccount)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val avatarChar = profile?.displayName?.firstOrNull()?.uppercaseChar()?.toString() ?: "P"
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(ContinuousCapsule)
                            .background(primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = avatarChar,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = primary,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        NexioText(
                            text = profile?.displayName?.ifBlank { "PU 用户" } ?: "PU 用户",
                            style = NexioTheme.textStyles.body1,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                        val meta = listOfNotNull(
                            profile?.username?.takeIf { it.isNotBlank() },
                            profile?.degreeName?.takeIf { it.isNotBlank() },
                            profile?.roleAliasName?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            NexioText(
                                text = meta,
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontFeatureSettings = TabularNumberFontFeature,
                                ),
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
                NexioText(
                    text = if (refreshing) "同步中…" else "账号",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PocketUniMetricTile(
                    label = "总$creditUnit",
                    value = formatPocketUniCredit(summary?.totalCredit),
                    accent = primary,
                    modifier = Modifier.weight(1f),
                )
                PocketUniMetricTile(
                    label = "活动$creditUnit",
                    value = formatPocketUniCredit(summary?.activityCredit),
                    accent = PuGreen,
                    modifier = Modifier.weight(1f),
                )
                PocketUniMetricTile(
                    label = "成果认定",
                    value = formatPocketUniCredit(summary?.applyCredit),
                    accent = PuAmber,
                    modifier = Modifier.weight(1f),
                )
            }

            if (summary != null && (summary.rank > 0 || summary.level.isNotBlank())) {
                val rankInfo = buildList {
                    if (summary.rank > 0) add("全校排名 #${summary.rank}")
                    if (summary.overPercent > 0.0) add("超越 ${formatPocketUniCredit(summary.overPercent)}%")
                    if (summary.level.isNotBlank()) add("等级 ${summary.level}")
                }.joinToString(" · ")
                if (rankInfo.isNotBlank()) {
                    NexioText(
                        text = rankInfo,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                NexioText(
                    text = error,
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
internal fun PocketUniMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .clip(ContinuousRoundedRectangle(12.dp))
            .background(accent.copy(alpha = 0.09f))
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NexioText(
            text = value,
            style = TextStyle(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = accent,
            maxLines = 1,
        )
        NexioText(
            text = label,
            fontSize = 11.sp,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
        )
    }
}

@Composable
internal fun PocketUniCreditCategoryFilterRow(
    categories: List<PocketUniCreditCategory>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "cat_all") {
            PocketUniFilterPill(
                label = "全部",
                selected = selectedId == null,
                onClick = { onSelect(null) },
            )
        }
        items(
            items = categories.filter { !it.isOther && it.id != null },
            key = { "cat_${it.id}_${it.name}" },
        ) { cat ->
            PocketUniFilterPill(
                label = "${cat.name} (${formatPocketUniCredit(cat.credit)})",
                selected = selectedId == cat.id,
                onClick = { onSelect(cat.id) },
            )
        }
    }
}

@Composable
internal fun PocketUniCreditActivityRecordCard(record: PocketUniCreditActivityRecord) {
    val primary = NexioTheme.colorScheme.primary
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NexioText(
                    text = record.name.ifBlank { "未命名活动" },
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(8.dp))
                        .background(primary.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = "+${formatPocketUniCredit(record.credit)}",
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = primary,
                    )
                }
            }
            val meta = buildList {
                if (record.startTime.isNotBlank()) add(record.startTime.take(16))
                if (record.isSignIn.isNotBlank()) add("签到:${record.isSignIn}")
                if (record.isSignOut.isNotBlank()) add("签退:${record.isSignOut}")
                if (record.statusName.isNotBlank()) add(record.statusName)
            }.joinToString(" · ")
            if (meta.isNotBlank()) {
                NexioText(
                    text = meta,
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun PocketUniCreditApplyRecordCard(record: PocketUniCreditApplyRecord) {
    val statusColor = when (record.status) {
        1 -> PuGreen
        -1 -> PuRed
        0 -> PuAmber
        else -> NexioTheme.colorScheme.onSurfaceVariantSummary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NexioText(
                    text = record.name.ifBlank { record.formName.ifBlank { "成果认定" } },
                    style = NexioTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(8.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = if (record.status == 1) "+${formatPocketUniCredit(record.credit)}" else record.statusText,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = statusColor,
                    )
                }
            }
            val meta = buildList {
                if (record.formName.isNotBlank() && record.formName != record.name) add(record.formName)
                add(record.statusText)
                val time = record.auditTime.ifBlank { record.createdAt }.take(16)
                if (time.isNotBlank()) add(time)
            }.joinToString(" · ")
            NexioText(
                text = meta,
                style = TextStyle(
                    fontSize = 12.sp,
                    fontFeatureSettings = TabularNumberFontFeature,
                ),
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun PocketUniActivityItemCard(
    item: PocketUniActivityItem,
    creditUnit: String,
    onClick: () -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val statusColor = when (item.statusName) {
        "进行中" -> PuGreen
        "未开始" -> PuRed
        else -> NexioTheme.colorScheme.onSurfaceVariantSummary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .pressSpringClickable(pressedScale = 0.98f, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                NexioText(
                    text = item.name.ifBlank { "未命名活动" },
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (item.statusName.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(8.dp))
                            .background(statusColor.copy(alpha = 0.13f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        NexioText(
                            text = item.statusName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = statusColor,
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousRoundedRectangle(6.dp))
                        .background(primary.copy(alpha = 0.11f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    NexioText(
                        text = "${formatPocketUniCredit(item.credit)} $creditUnit",
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = primary,
                    )
                }
                if (item.allowUserCount > 0) {
                    NexioText(
                        text = "限 ${item.allowUserCount} 人",
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (item.startTimeValue.isNotBlank()) {
                    NexioText(
                        text = item.startTimeValue,
                        style = TextStyle(
                            fontSize = 12.sp,
                            fontFeatureSettings = TabularNumberFontFeature,
                        ),
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val timeRange = listOf(item.startTime.take(16), item.endTime.take(16))
                .filter { it.isNotBlank() }
                .joinToString(" ~ ")
            if (timeRange.isNotBlank()) {
                NexioText(
                    text = timeRange,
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
