package com.wild0408.nanxinshiguang.feature.campusmap.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitch
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapPoint
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapProjection
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusWalkRoute
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import java.io.File

/**
 * 校园地图顶部悬浮多图层切换胶囊（7MA 车辆 / 实时公交 / 待取快递驿站）。
 */
@Composable
internal fun CampusMapLayerToggleRow(
    showSevenMa: Boolean,
    sevenMaCount: Int,
    showBus: Boolean,
    busOnlineCount: Int,
    showExpress: Boolean,
    expressCount: Int,
    onToggleSevenMa: () -> Unit,
    onToggleBus: () -> Unit,
    onToggleExpress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    LazyRow(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 64.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "layer_7ma") {
            CampusMapLayerChip(
                label = if (showSevenMa && sevenMaCount > 0) "7MA · $sevenMaCount" else "7MA 车辆",
                accent = Color(0xFF2B8AE2),
                selected = showSevenMa,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleSevenMa()
                },
            )
        }
        item(key = "layer_bus") {
            CampusMapLayerChip(
                label = if (showBus && busOnlineCount > 0) "校车 · $busOnlineCount" else "校园公交",
                accent = Color(0xFF7B5CE6),
                selected = showBus,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleBus()
                },
            )
        }
        if (expressCount > 0) {
            item(key = "layer_express") {
                CampusMapLayerChip(
                    label = "待取快递 · $expressCount",
                    accent = Color(0xFFCF7A1E),
                    selected = showExpress,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleExpress()
                    },
                )
            }
        }
    }
}

@Composable
private fun CampusMapLayerChip(
    label: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) {
        accent.copy(alpha = 0.92f)
    } else {
        NexioTheme.colorScheme.surfaceContainer.copy(alpha = if (NexioTheme.isDark) 0.86f else 0.92f)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(
                width = 0.5.dp,
                color = if (selected) accent else NexioTheme.colorScheme.outline.copy(alpha = 0.22f),
                shape = RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (selected) Color.White else accent),
        )
        NexioText(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Color.White else NexioTheme.colorScheme.onSurface,
        )
    }
}

/**
 * 底部步行路线 / 实时导航状态卡片（有底部面板展开时由外层自动避让隐藏）。
 */
@Composable
internal fun CampusMapRouteStatusCard(
    route: CampusWalkRoute,
    isNavigating: Boolean,
    effectiveRemainingMeters: Int,
    effectiveRemainingMinutes: Int,
    nearbySevenMaMeters: Int?,
    onOpenSevenMa: () -> Unit,
    onToggleNavigation: () -> Unit,
    onClearRoute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val primaryColor = NexioTheme.colorScheme.primary

    Card(
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, bottom = 20.dp, end = 78.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isNavigating) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(RouteGreen),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = if (isNavigating) {
                            "导航中 → ${route.toPoi.title}"
                        } else {
                            "${route.fromLabel} → ${route.toPoi.title}"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    NexioText(
                        text = if (isNavigating) {
                            "剩余约 $effectiveRemainingMeters 米 · 步行约 $effectiveRemainingMinutes 分钟"
                        } else {
                            "校内步行约 ${route.estimatedMinutes} 分钟 · ${route.distanceMeters} 米"
                        },
                        fontSize = 12.sp,
                        color = RouteGreen,
                    )
                }
            }
            if (route.distanceMeters >= 500) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2B8AE2).copy(alpha = 0.12f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onOpenSevenMa()
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    NexioText(
                        text = if (nearbySevenMaMeters != null) {
                            "步行较远 · 附近约 ${nearbySevenMaMeters}m 有 7MA 车辆"
                        } else {
                            "步行超过 500m · 顺路看看附近 7MA 车辆"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF2B8AE2),
                    )
                    NexioText(
                        text = "去骑车 →",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF2B8AE2),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isNavigating) NexioTheme.colorScheme.secondaryContainer
                            else primaryColor,
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onToggleNavigation()
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = if (isNavigating) "暂停导航" else "开始实时导航",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isNavigating) {
                            NexioTheme.colorScheme.onSurface
                        } else {
                            NexioTheme.colorScheme.onPrimary
                        },
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(NexioTheme.colorScheme.secondaryContainer)
                        .clickable(onClick = onClearRoute)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NexioText(
                        text = "结束",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
internal fun CampusMapToolsContent(
    selectedGroup: CampusMapGroup,
    categoryResults: List<Pair<CampusPoi, Int?>>,
    categoryResultsListState: LazyListState,
    nextCourseTarget: NextCourseMapTarget?,
    myLocation: CampusMapPoint?,
    showPoiMarkers: Boolean,
    hasActiveRoute: Boolean,
    onSelectGroup: (CampusMapGroup) -> Unit,
    onFocusPoi: (CampusPoi) -> Unit,
    onRouteToPoi: (CampusPoi) -> Unit,
    onTogglePoiMarkers: (Boolean) -> Unit,
    onResetOverview: () -> Unit,
    onOpenBusMap: () -> Unit,
    onOpenFreeClassroom: () -> Unit,
    onClearRoute: () -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val haptic = LocalHapticFeedback.current
    val primary = NexioTheme.colorScheme.primary
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical()
            .verticalScroll(scrollState)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = MAP_SHEET_CONTENT_TOP_PADDING,
                bottom = navBarBottom + 48.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {

        // 1. 今日下节课一键导航卡片（当天有待上课程且匹配到教学楼时自动出现）
        nextCourseTarget?.let { target ->
            val distText = myLocation?.let { me ->
                val meters = CampusMapProjection.estimateDistanceMeters(
                    me,
                    CampusMapPoint(target.matchedPoi.x, target.matchedPoi.y),
                )
                " · 约 $meters 米"
            }.orEmpty()
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onFocusPoi(target.matchedPoi) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        NexioText(
                            text = "下节课 · ${target.courseName}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        NexioText(
                            text = "${target.startTime} · ${target.rawPosition}$distText",
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(primary)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onRouteToPoi(target.matchedPoi)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        NexioText(
                            text = "去这里",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }

        // 2. 快捷工具一行按钮
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetSecondaryButton(
                label = "全貌复位",
                modifier = Modifier.weight(1f),
                onClick = onResetOverview,
            )
            SheetSecondaryButton(
                label = "实时校车",
                modifier = Modifier.weight(1f),
                onClick = onOpenBusMap,
            )
            SheetSecondaryButton(
                label = "空教室",
                modifier = Modifier.weight(1f),
                onClick = onOpenFreeClassroom,
            )
            if (hasActiveRoute) {
                SheetSecondaryButton(
                    label = "清路线",
                    modifier = Modifier.weight(1f),
                    onClick = onClearRoute,
                )
            }
        }

        // 3. 地点分类筛选 + 弹窗内直接展示筛选结果卡片（按距离由近到远排序）
        SmallTitle(text = "地点分类筛选")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            items(CampusMapGroup.entries, key = { it.id }) { group ->
                val selected = selectedGroup == group
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (selected) primary
                            else NexioTheme.colorScheme.secondaryContainer,
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectGroup(group)
                        }
                        .padding(horizontal = 13.dp, vertical = 7.dp),
                ) {
                    NexioText(
                        text = group.label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) {
                            NexioTheme.colorScheme.onPrimary
                        } else {
                            NexioTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }

        if (selectedGroup == CampusMapGroup.ALL) {
            NexioText(
                text = "选择上方分类，即可在此按距离由近到远查看校内地点卡片",
                fontSize = 12.sp,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(2f),
            ) {
                LazyColumn(
                    state = categoryResultsListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    userScrollEnabled = true,
                ) {
                    items(
                        items = categoryResults,
                        key = { it.first.id },
                    ) { result ->
                        val poi = result.first
                        val distMeters = result.second
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // 独立的地点详情点击区，列表末尾也保持完整的实际命中边界。
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        onFocusPoi(poi)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                NexioText(
                                    text = poi.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = NexioTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = listOfNotNull(
                                    distMeters?.let { "距你约 $it 米" },
                                    poi.address.takeIf { it.isNotBlank() },
                                ).joinToString(" · ").ifBlank { poi.groupLabel }
                                NexioText(
                                    text = meta,
                                    fontSize = 12.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(primary.copy(alpha = 0.12f))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        onRouteToPoi(poi)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                            ) {
                                NexioText(
                                    text = "去这里",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primary,
                                )
                            }
                        }
                        if (poi.id != categoryResults.lastOrNull()?.first?.id) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .height(0.5.dp)
                                    .background(NexioTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            )
                        }
                    }
                }
            }
        }

        // 4. 地图显示设置
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    NexioText(
                        text = "显示地图地点圆点",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NexioText(
                        text = "关闭后可纯净浏览 2.5D 校园地图，长按任意点仍可导航",
                        fontSize = 12.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                NexioSwitch(
                    checked = showPoiMarkers,
                    onCheckedChange = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onTogglePoiMarkers(it)
                    },
                )
            }
        }
    }
}

@Composable
internal fun CampusPoiDetailContent(
    poi: CampusPoi,
    photoFile: File?,
    isRouting: Boolean,
    onPlanRoute: (CampusPoi) -> Unit,
    onSetAsStart: (CampusPoi) -> Unit,
    onOpenExternalNav: (CampusPoi) -> Unit,
    onOpenFreeClassroom: () -> Unit,
    onOpenPano: (String) -> Unit,
) {
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val primary = NexioTheme.colorScheme.primary
    val currentPoi = poi
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .overScrollVertical()
            .verticalScroll(scrollState)
            .padding(
                start = 16.dp,
                end = 16.dp,
                top = MAP_SHEET_CONTENT_TOP_PADDING,
                bottom = navBarBottom + 24.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {

        if (photoFile != null) {
            AsyncImage(
                model = photoFile,
                contentDescription = currentPoi.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(ContinuousRoundedRectangle(16.dp))
                    .background(NexioTheme.colorScheme.secondaryContainer),
            )
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NexioText(
                        text = currentPoi.title,
                        style = NexioTheme.textStyles.title3,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(6.dp))
                            .background(primary.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        NexioText(
                            text = currentPoi.groupLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = primary,
                        )
                    }
                }
                if (currentPoi.address.isNotBlank()) {
                    NexioText(
                        text = "位置：${currentPoi.address}",
                        fontSize = 13.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                if (currentPoi.brief.isNotBlank()) {
                    NexioText(
                        text = currentPoi.brief,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        NexioTextButton(
            text = if (isRouting) "正在规划校内步行路线..." else "到这里去（校内步行路线）",
            onClick = { onPlanRoute(currentPoi) },
            enabled = !isRouting,
            primary = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetSecondaryButton(
                label = "设为起点",
                modifier = Modifier.weight(1f),
                onClick = { onSetAsStart(currentPoi) },
            )
            SheetSecondaryButton(
                label = "外部地图导航",
                modifier = Modifier.weight(1f),
                onClick = { onOpenExternalNav(currentPoi) },
            )
        }

        if (currentPoi.isTeachingBuilding || currentPoi.panoUrl != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (currentPoi.isTeachingBuilding) {
                    SheetSecondaryButton(
                        label = "查空教室",
                        modifier = Modifier.weight(1f),
                        onClick = onOpenFreeClassroom,
                    )
                }
                currentPoi.panoUrl?.let { pano ->
                    SheetSecondaryButton(
                        label = "360° 全景",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenPano(pano) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetSecondaryButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(NexioTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = NexioTheme.colorScheme.onSurface,
        )
    }
}

internal fun openExternalMapSearch(context: Context, title: String) {
    val uri = Uri.parse("geo:32.2063,118.7176?q=${Uri.encode("南京信息工程大学 $title")}")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }.onFailure {
        Toast.makeText(context, "未找到可用的地图导航应用", Toast.LENGTH_SHORT).show()
    }
}
