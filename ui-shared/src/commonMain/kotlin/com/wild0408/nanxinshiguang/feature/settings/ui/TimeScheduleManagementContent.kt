package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.item_time_schedule_management
import org.jetbrains.compose.resources.stringResource
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.haooz.softglass.shape.ContinuousCapsule

enum class SharedScheduleType {
    EXCLUSIVE,
    PUBLIC,
    COMBO,
}

@Immutable
data class TimeScheduleOptionItem(
    val id: String,
    val name: String?,
    val type: SharedScheduleType,
    val isSelected: Boolean,
    val isEditable: Boolean,
    val createdAtFormatted: String? = null,
)

@Composable
fun TimeScheduleManagementContent(
    items: List<TimeScheduleOptionItem>,
    onBindTimeSchedule: (TimeScheduleOptionItem) -> Unit,
    onEditSingleSchedule: (tableId: String?, isPublic: Boolean, copyFromId: String?) -> Unit,
    onEditComboSchedule: (comboId: String?, copyFromId: String?) -> Unit,
    onBack: () -> Unit,
) {
    DocumentPageScaffold(
        title = stringResource(Res.string.item_time_schedule_management),
        onBack = onBack,
        endAction = { backdropAlpha, shadowAlpha, backdrop ->
            IconButton(
                onClick = { onEditSingleSchedule(null, true, null) },
                backdrop = backdrop,
                icon = NexioIcons.Add,
                contentDescription = "新建作息方案",
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        },
    ) { paddingValues, scrollBehavior, _ ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = paddingValues.calculateTopPadding() + 8.dp,
                bottom = paddingValues.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "schedule_hint") {
                SmallTitle(text = "共 ${items.size} 套作息方案 · 轻触卡片即可启用")
            }

            items(items, key = { "${it.type.name}_${it.id}" }) { item ->
                val primary = NexioTheme.colorScheme.primary
                val borderColor by animateColorAsState(
                    targetValue = if (item.isSelected) primary.copy(alpha = 0.55f) else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "timeScheduleBorder",
                )
                val dotColor by animateColorAsState(
                    targetValue = if (item.isSelected) primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "timeScheduleDot",
                )
                val typeLabel = when (item.type) {
                    SharedScheduleType.EXCLUSIVE -> "专属"
                    SharedScheduleType.PUBLIC -> "公共"
                    SharedScheduleType.COMBO -> "组合"
                }
                val displayName = item.name ?: when (item.type) {
                    SharedScheduleType.EXCLUSIVE -> "课表专属作息"
                    SharedScheduleType.PUBLIC -> "公共作息"
                    SharedScheduleType.COMBO -> "组合作息"
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            placementSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                        .border(1.5.dp, borderColor, ContinuousRoundedRectangle(18.dp))
                        .pressSpringClickable(
                            pressedScale = 0.985f,
                            hapticOnClick = !item.isSelected,
                            onClick = {
                                if (!item.isSelected) onBindTimeSchedule(item)
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(ContinuousCapsule)
                                .background(if (item.isSelected) primary else dotColor.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = item.isSelected,
                                enter = fadeIn() + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                                exit = fadeOut() + scaleOut(),
                            ) {
                                NexioText(
                                    text = "✓",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NexioTheme.colorScheme.onPrimary,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                NexioText(
                                    text = displayName,
                                    style = NexioTheme.textStyles.body1,
                                    fontWeight = if (item.isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = NexioTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(ContinuousRoundedRectangle(6.dp))
                                        .background(NexioTheme.colorScheme.surfaceContainer)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    NexioText(
                                        text = typeLabel,
                                        fontSize = 10.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                            NexioText(
                                text = when {
                                    item.isSelected -> "当前启用中"
                                    !item.createdAtFormatted.isNullOrBlank() -> item.createdAtFormatted
                                    else -> "轻触启用此作息"
                                },
                                style = NexioTheme.textStyles.footnote1,
                                color = if (item.isSelected) primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }

                        if (item.isEditable) {
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousRoundedRectangle(10.dp))
                                    .background(NexioTheme.colorScheme.surfaceContainer)
                                    .pressSpringClickable(
                                        pressedScale = 0.94f,
                                        hapticOnClick = true,
                                        onClick = {
                                            when (item.type) {
                                                SharedScheduleType.COMBO -> onEditComboSchedule(item.id, null)
                                                SharedScheduleType.PUBLIC -> onEditSingleSchedule(item.id, true, null)
                                                SharedScheduleType.EXCLUSIVE -> onEditSingleSchedule(item.id, false, null)
                                            }
                                        },
                                    )
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                    NexioText(
                                        text = "编辑",
                                        style = NexioTheme.textStyles.footnote1,
                                        fontWeight = FontWeight.Medium,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "create_combo_schedule") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressSpringClickable(
                            pressedScale = 0.985f,
                            hapticOnClick = true,
                            onClick = { onEditComboSchedule(null, null) },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            NexioText(
                                text = "新建组合作息",
                                style = NexioTheme.textStyles.body1,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.primary,
                            )
                            NexioText(
                                text = "按基础作息与规则组合多套作息方案",
                                style = NexioTheme.textStyles.footnote1,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        NexioText(
                            text = "+",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
