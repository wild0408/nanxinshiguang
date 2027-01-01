package com.wild0408.nanxinshiguang.feature.servicehub.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardSpan
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceCardType
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutConfig
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutEngine
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutItem
import com.wild0408.nanxinshiguang.feature.servicehub.data.ServiceLayoutPreset
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_add_short
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_add_with_span
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_adjust_preview
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_collapse_preview
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_balanced
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_balanced_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_dashboard
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_dashboard_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_exam
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_exam_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_minimal
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_preset_minimal_desc
import com.wild0408.nanxinshiguang.uishared.resources.service_bento_remove_from_canvas
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource

private data class MiniWireframeBlock(
    val leftFrac: Float,
    val widthFrac: Float,
    val row: Int,
    val rowSpan: Int,
    val isSection: Boolean,
    val color: Color,
)

@Composable
internal fun PresetPreviewCard(
    preset: ServiceLayoutPreset,
    onClick: () -> Unit,
) {
    val wireframeBlocks = remember(preset) {
        val presetItems = ServiceLayoutConfig.presetItems(preset)
        val placement = ServiceLayoutEngine.place(presetItems, columns = 4)
        placement.items.take(12).map { placed ->
            MiniWireframeBlock(
                leftFrac = placed.col / 4f,
                widthFrac = placed.colSpan / 4f,
                row = placed.row,
                rowSpan = placed.rowSpan,
                isSection = placed.isSectionHeader,
                color = miniatureColorForType(placed.item.type),
            )
        }
    }
    val dividerRows = remember(preset) {
        ServiceLayoutEngine.place(ServiceLayoutConfig.presetItems(preset), columns = 4).dividerRows
    }

    val shape = remember { ContinuousRoundedRectangle(14.dp) }
    val innerShape = remember { ContinuousRoundedRectangle(9.dp) }
    val title = when (preset) {
        ServiceLayoutPreset.BALANCED -> stringResource(Res.string.service_bento_preset_balanced)
        ServiceLayoutPreset.MINIMAL_ICONS -> stringResource(Res.string.service_bento_preset_minimal)
        ServiceLayoutPreset.DASHBOARD_RICH -> stringResource(Res.string.service_bento_preset_dashboard)
        ServiceLayoutPreset.EXAM_SPRINT -> stringResource(Res.string.service_bento_preset_exam)
    }
    val desc = presetSummary(preset)
    val surfaceBg = NexioTheme.colorScheme.onSurface.copy(alpha = 0.055f)
    val outlineColor = NexioTheme.colorScheme.outline.copy(alpha = 0.24f)

    Card(
        modifier = Modifier
            .width(126.dp)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(66.dp)
                    .clip(innerShape)
                    .background(surfaceBg)
                    .border(0.6.dp, outlineColor, innerShape)
                    .padding(5.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val gap = 2.5.dp.toPx()
                    val cellH = 11.dp.toPx()
                    val dividerH = 3.5.dp.toPx()
                    val radius = CornerRadius(2.8.dp.toPx(), 2.8.dp.toPx())

                    fun rowTopY(r: Int): Float {
                        var y = 0f
                        for (i in 0 until r) {
                            y += (if (i in dividerRows) dividerH else cellH) + gap
                        }
                        return y
                    }

                    for (block in wireframeBlocks) {
                        val top = rowTopY(block.row)
                        if (top >= size.height) continue
                        val endRow = block.row + block.rowSpan - 1
                        val bottom = rowTopY(endRow) + if (endRow in dividerRows) dividerH else cellH
                        val clampedH = (bottom.coerceAtMost(size.height) - top).coerceAtLeast(2f)
                        val left = block.leftFrac * size.width + (if (block.leftFrac > 0f) gap * 0.5f else 0f)
                        val right = (block.leftFrac + block.widthFrac) * size.width -
                            (if (block.leftFrac + block.widthFrac < 1f) gap * 0.5f else 0f)
                        val w = (right - left).coerceAtLeast(2f)
                        drawRoundRect(
                            color = block.color.copy(alpha = if (block.isSection) 0.30f else 0.80f),
                            topLeft = Offset(left, top),
                            size = Size(w, clampedH),
                            cornerRadius = radius,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                NexioText(
                    text = title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                NexioText(
                    text = desc,
                    fontSize = 10.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun miniatureColorForType(type: ServiceCardType): Color = when (type) {
    ServiceCardType.WEATHER -> WeatherSunAmber
    ServiceCardType.NOW_ACTION -> BentoAcademicIndigo
    ServiceCardType.CAMPUS_CARD -> BentoBoundGreen
    ServiceCardType.ELECTRICITY -> BentoWarmAmber
    ServiceCardType.GRADE -> BentoAcademicIndigo
    ServiceCardType.EXAM -> BentoExamViolet
    ServiceCardType.FREE_CLASSROOM -> BentoRoomTeal
    ServiceCardType.POCKET_UNI -> BentoPocketUniRose
    ServiceCardType.SEVEN_MA -> BentoBusBlue
    ServiceCardType.EXPRESS -> BentoExpressAmber
    ServiceCardType.CAMPUS_MAP -> BentoBoundGreen
    ServiceCardType.BUS_MAP -> BentoBusBlue
    ServiceCardType.BOOKING -> BentoBookingOrange
    ServiceCardType.LIBRARY -> BentoLibraryEmerald
    ServiceCardType.BULLETIN -> BentoBulletinBlue
    ServiceCardType.SECTION_HEADER -> WeatherCloudSlate
}

@Composable
internal fun presetSummary(preset: ServiceLayoutPreset): String = when (preset) {
    ServiceLayoutPreset.BALANCED -> stringResource(Res.string.service_bento_preset_balanced_desc)
    ServiceLayoutPreset.MINIMAL_ICONS -> stringResource(Res.string.service_bento_preset_minimal_desc)
    ServiceLayoutPreset.DASHBOARD_RICH -> stringResource(Res.string.service_bento_preset_dashboard_desc)
    ServiceLayoutPreset.EXAM_SPRINT -> stringResource(Res.string.service_bento_preset_exam_desc)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LivePreviewPickerCard(
    type: ServiceCardType,
    meta: ServiceCardMeta,
    existingItem: ServiceLayoutItem?,
    renderData: ServiceBentoRenderData,
    selectedSpan: ServiceCardSpan,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectSpan: (ServiceCardSpan) -> Unit,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
) {
    val iconShape = remember { ContinuousRoundedRectangle(10.dp) }
    val stageShape = remember { ContinuousRoundedRectangle(14.dp) }
    val previewCardShape = remember { ContinuousRoundedRectangle(18.dp) }
    val primary = NexioTheme.colorScheme.primary
    val stageBg = NexioTheme.colorScheme.onSurface.copy(alpha = 0.065f)
    val stageDotColor = NexioTheme.colorScheme.onSurface.copy(alpha = 0.11f)
    val stageBorderColor = NexioTheme.colorScheme.outline.copy(alpha = 0.22f)
    val previewCardBorder = NexioTheme.colorScheme.outline.copy(alpha = 0.30f)
    val isAdded = existingItem != null

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(iconShape)
                        .background(meta.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioIcon(
                        imageVector = vectorResource(meta.icon),
                        contentDescription = null,
                        tint = meta.accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        NexioText(
                            text = meta.title,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isAdded) {
                            StatusPill(
                                text = existingItem.normalizedSpan.label,
                                color = BentoBoundGreen,
                            )
                        }
                    }
                    NexioText(
                        text = meta.subtitle,
                        fontSize = 11.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (isAdded) {
                    CompactActionChip(
                        text = if (isExpanded) {
                            stringResource(Res.string.service_bento_collapse_preview)
                        } else {
                            stringResource(Res.string.service_bento_adjust_preview)
                        },
                        accent = BentoBoundGreen,
                        onClick = onToggleExpand,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .clip(ContinuousCapsule)
                            .background(primary)
                            .clickable(onClick = onAdd)
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                    ) {
                        NexioText(
                            text = stringResource(Res.string.service_bento_add_short),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                val targetW = when (selectedSpan) {
                    ServiceCardSpan.ONE_BY_ONE -> 78.dp
                    ServiceCardSpan.TWO_BY_ONE,
                    ServiceCardSpan.TWO_BY_TWO,
                    -> 166.dp
                    else -> 296.dp
                }
                val targetH = when (selectedSpan) {
                    ServiceCardSpan.ONE_BY_ONE,
                    ServiceCardSpan.TWO_BY_ONE,
                    ServiceCardSpan.FOUR_BY_ONE,
                    -> 78.dp
                    ServiceCardSpan.TWO_BY_TWO,
                    ServiceCardSpan.FOUR_BY_TWO,
                    -> 160.dp
                    ServiceCardSpan.FOUR_BY_THREE -> 226.dp
                }
                val animW by animateDpAsState(
                    targetValue = targetW,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                    label = "previewW_${type.name}",
                )
                val animH by animateDpAsState(
                    targetValue = targetH,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                    label = "previewH_${type.name}",
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(stageShape)
                            .background(stageBg)
                            .border(0.75.dp, stageBorderColor, stageShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val step = 14.dp.toPx()
                            val dotR = 1.dp.toPx()
                            var y = step * 0.6f
                            while (y < size.height) {
                                var x = step * 0.6f
                                while (x < size.width) {
                                    drawCircle(color = stageDotColor, radius = dotR, center = Offset(x, y))
                                    x += step
                                }
                                y += step
                            }
                        }

                        Box(
                            modifier = Modifier
                                .padding(vertical = 16.dp, horizontal = 10.dp)
                                .width(animW)
                                .height(animH)
                                .shadow(
                                    elevation = 8.dp,
                                    shape = previewCardShape,
                                    ambientColor = Color.Black.copy(alpha = 0.16f),
                                    spotColor = Color.Black.copy(alpha = 0.16f),
                                )
                                .border(0.85.dp, previewCardBorder, previewCardShape)
                                .clip(previewCardShape),
                        ) {
                            ServiceBentoCardContent(
                                item = ServiceLayoutItem(
                                    id = "preview_${type.name}",
                                    type = type,
                                    span = selectedSpan,
                                ),
                                data = renderData,
                                isEditMode = true,
                                animateWeather = false,
                                onNavigate = {},
                                onMarkExpressPickedUp = {},
                                onBulletinItemClick = {},
                                onBulletinRetry = {},
                            )
                        }
                    }

                    if (type.supportedSpans.size > 1) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            type.supportedSpans.forEach { span ->
                                val active = span == selectedSpan
                                Box(
                                    modifier = Modifier
                                        .clip(ContinuousCapsule)
                                        .background(
                                            if (active) primary.copy(alpha = 0.16f)
                                            else NexioTheme.colorScheme.surfaceContainerHigh,
                                        )
                                        .clickable { onSelectSpan(span) }
                                        .padding(horizontal = 11.dp, vertical = 5.dp),
                                ) {
                                    NexioText(
                                        text = span.label,
                                        style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (active) primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }

                    if (isAdded) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ContinuousRoundedRectangle(11.dp))
                                .background(BentoAlertRed.copy(alpha = 0.11f))
                                .clickable(onClick = onRemove)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = stringResource(Res.string.service_bento_remove_from_canvas),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BentoAlertRed,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(ContinuousRoundedRectangle(11.dp))
                                .background(primary)
                                .clickable(onClick = onAdd)
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = stringResource(Res.string.service_bento_add_with_span, selectedSpan.label),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompactActionChip(
    text: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(ContinuousCapsule)
            .background(accent.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        NexioText(
            text = text,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
internal fun SectionPresetChip(
    label: String,
    added: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (added) {
        NexioTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    } else {
        NexioTheme.colorScheme.surfaceContainerHigh
    }
    val fg = if (added) {
        NexioTheme.colorScheme.onSurfaceVariantSummary
    } else {
        NexioTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .clip(ContinuousCapsule)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            NexioIcon(
                imageVector = NexioIcons.Add,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp),
            )
            NexioText(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = fg,
            )
        }
    }
}
