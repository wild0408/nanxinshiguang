package com.wild0408.nanxinshiguang.feature.campusmap.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.iconbutton.IconButtonDefaults
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.shape.ContinuousCapsule
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusMapGroup
import com.wild0408.nanxinshiguang.feature.campusmap.data.CampusPoi
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import kotlin.math.roundToInt

/**
 * 顶部悬浮控制区：左侧返回 + 右侧单容器弹性形变搜索胶囊 + 分类筛选胶囊 + 搜索结果浮层。
 */
@Composable
internal fun CampusMapTopSearchOverlay(
    searchExpanded: Boolean,
    searchQuery: String,
    searchResults: List<CampusPoi>,
    selectedGroup: CampusMapGroup,
    searchFocusRequester: FocusRequester,
    mapGlassBackdrop: GlassBackdrop,
    onBackClick: () -> Unit,
    onExpandSearch: () -> Unit,
    onCollapseSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearGroupFilter: () -> Unit,
    onSelectSearchResult: (CampusPoi) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val primaryColor = NexioTheme.colorScheme.primary

    LaunchedEffect(searchExpanded) {
        if (searchExpanded) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = onBackClick,
                backdrop = mapGlassBackdrop,
                icon = NexioIcons.ChevronBackward,
                contentDescription = "返回",
                backdropAlpha = 1f,
                shadowAlpha = 1f,
                performHapticFeedback = false,
            )

            BoxWithConstraints(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterEnd,
            ) {
                val pillHeight = IconButtonDefaults.ButtonHeight
                val expandProgress by animateFloatAsState(
                    targetValue = if (searchExpanded) 1f else 0f,
                    animationSpec = spring(
                        dampingRatio = 0.86f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    label = "search_pill_expand_progress",
                )
                val p = expandProgress.coerceIn(0f, 1f)
                val pillWidth = lerpDp(pillHeight, maxWidth, p)
                // 图标与叉号都绑定同一条弹簧进度：收起时输入框/叉号在前半程就原地淡出，绝不硬截断或跳位。
                val innerAlpha = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
                val closeScale = 0.72f + 0.28f * innerAlpha
                // 42dp 正圆中 20dp 图标居中恰好距左 11dp，展开后平滑微调至 14dp，全程紧贴左缘跟随。
                val iconStartPadding = lerpDp(11.dp, 14.dp, p)
                val searchIconTint = lerpColor(
                    NexioTheme.colorScheme.onSurface,
                    NexioTheme.colorScheme.onSurfaceVariantSummary,
                    p,
                )

                // 官方 SearchBar 同款玻璃参数：胶囊形状 + 模糊 + 软玻璃着色
                // drawBackdrop 按引用比较 shape / effects / layerBlock / onDrawSurface，全部 remember 缓存避免动画帧重录。
                val searchPillShape = remember { ContinuousCapsule() }
                val searchPillShapeBlock: () -> Shape = remember(searchPillShape) { { searchPillShape } }
                val searchPillLayerBlock: GraphicsLayerScope.() -> Unit = remember { { alpha = 1f } }
                val searchPillNoSurface: DrawScope.() -> Unit = remember { {} }
                val searchGlassBlur = NexioMaterial.glassBlurDp()
                val searchGlassEffectsOn = NexioMaterial.glassEffectsEnabled()
                val searchGlassStyle = NexioMaterial.chromeGlassStyle(
                    isDark = NexioTheme.isDark,
                    fill = ThemeFill,
                )
                val searchPillEffects: GlassEffectScope.() -> Unit = remember(
                    searchGlassBlur,
                    searchGlassEffectsOn,
                    searchGlassStyle,
                ) {
                    {
                        if (searchGlassEffectsOn) {
                            blur(searchGlassBlur.dp.toPx())
                            runtimeShaderEffect(
                                key = "CampusMapSearchPill",
                                shaderString = SOFT_GLASS_LIVE_SHADER,
                                uniformShaderName = "content",
                            ) {
                                applySoftGlass(
                                    style = searchGlassStyle,
                                    width = size.width,
                                    height = size.height,
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(pillWidth)
                        .height(pillHeight)
                        .clip(searchPillShape)
                        .then(
                            if (NexioMaterial.isNone()) {
                                Modifier
                                    .background(NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.95f))
                                    .border(
                                        width = 0.5.dp,
                                        color = NexioTheme.colorScheme.outline.copy(alpha = 0.16f),
                                        shape = searchPillShape,
                                    )
                            } else {
                                Modifier
                                    .drawBackdrop(
                                        backdrop = mapGlassBackdrop,
                                        shadow = null,
                                        shape = searchPillShapeBlock,
                                        effects = searchPillEffects,
                                        layerBlock = searchPillLayerBlock,
                                        onDrawSurface = searchPillNoSurface,
                                    )
                                    .background(NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.10f))
                            },
                        )
                        .then(
                            if (!searchExpanded) {
                                Modifier.clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onExpandSearch()
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    // 左侧搜索图标：永久锚定在 CenterStart，随胶囊左缘同步平滑移动，收起时恰好落回正圆中心。
                    NexioIcon(
                        imageVector = ImageVector.vectorResource(R.drawable.search_24px),
                        contentDescription = "搜索校园地点",
                        tint = searchIconTint,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = iconStartPadding)
                            .size(20.dp),
                    )

                    // 中间输入区与右侧叉号：透明归零后才移出组合树，且叉号固定锚定右缘 8dp，收起时原地缩放淡出不右跳。
                    if (searchExpanded || innerAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 42.dp, end = 42.dp)
                                .graphicsLayer { alpha = innerAlpha },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (searchQuery.isEmpty()) {
                                NexioText(
                                    text = "搜索校园地点",
                                    fontSize = 14.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                enabled = searchExpanded,
                                textStyle = NexioTheme.textStyles.body1.copy(
                                    fontSize = 14.sp,
                                    color = NexioTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(primaryColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(searchFocusRequester),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 8.dp)
                                .size(28.dp)
                                .graphicsLayer {
                                    alpha = innerAlpha
                                    scaleX = closeScale
                                    scaleY = closeScale
                                }
                                .clip(CircleShape)
                                .clickable(enabled = searchExpanded) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    keyboardController?.hide()
                                    onCollapseSearch()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioIcon(
                                imageVector = NexioIcons.Close,
                                contentDescription = "收起搜索",
                                tint = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        // 若当前在「探索与工具」中激活了分类筛选，顶部仅浮一枚极轻提示胶囊（支持一键取消）
        AnimatedVisibility(
            visible = !searchExpanded && selectedGroup != CampusMapGroup.ALL,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(120)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(primaryColor.copy(alpha = 0.92f))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClearGroupFilter()
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    NexioText(
                        text = "筛选：${selectedGroup.label}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = NexioTheme.colorScheme.onPrimary,
                    )
                    NexioIcon(
                        imageVector = NexioIcons.Close,
                        contentDescription = "取消筛选",
                        tint = NexioTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }

        // 搜索联想结果卡片
        AnimatedVisibility(
            visible = searchQuery.isNotBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
            ) {
                if (searchResults.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioText(
                            text = "未找到匹配的校本部地点",
                            fontSize = 13.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(searchResults, key = { it.id }) { poi ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        keyboardController?.hide()
                                        onSelectSearchResult(poi)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    NexioText(
                                        text = poi.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = NexioTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sub = listOfNotNull(
                                        poi.groupLabel,
                                        poi.address.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ")
                                    NexioText(
                                        text = sub,
                                        fontSize = 12.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                NexioText(
                                    text = "定位",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 选中地点的名称气泡（直接跟随地图红点，拖图时实时同步）。
 */
@Composable
internal fun CampusMapSelectedPoiBubble(
    selectedPoi: CampusPoi?,
    sheetExpanded: Boolean,
    camera: CampusMapCameraState,
) {
    selectedPoi?.let { selPoi ->
        if (!sheetExpanded) {
            val pos = camera.mapToScreen(selPoi.x, selPoi.y)
            if (pos.x in -100f..(camera.viewportWidth + 100f) &&
                pos.y in 80f..(camera.viewportHeight - 80f)
            ) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (pos.x - 90.dp.toPx()).roundToInt(),
                                y = (pos.y - 46.dp.toPx()).roundToInt(),
                            )
                        }
                        .width(180.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .shadow(6.dp, RoundedCornerShape(999.dp))
                            .clip(RoundedCornerShape(999.dp))
                            .background(NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f))
                            .border(
                                width = 0.75.dp,
                                color = PinRed.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(999.dp),
                            )
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        NexioText(
                            text = selPoi.title,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * 右下角悬浮工具列（半屏面板展开时自动上移避让，全屏时淡出隐藏）。
 */
@Composable
internal fun CampusMapFloatingControls(
    activeSheetMode: MapSheetMode,
    sheetExpanded: Boolean,
    halfSheetHeight: Dp,
    isFollowingActive: Boolean,
    mapGlassBackdrop: GlassBackdrop,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onLocateMe: () -> Unit,
    onOpenTools: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val toolBottomOffset by animateDpAsState(
        targetValue = when {
            activeSheetMode == MapSheetMode.NONE -> 20.dp
            !sheetExpanded -> halfSheetHeight - 44.dp
            else -> 20.dp
        },
        animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
        label = "tool_bottom_offset",
    )

    val moreToolsAlpha by animateFloatAsState(
        targetValue = if (activeSheetMode == MapSheetMode.NONE) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "more_tools_alpha",
    )
    val moreToolsScale by animateFloatAsState(
        targetValue = if (activeSheetMode == MapSheetMode.NONE) 1f else 0.82f,
        animationSpec = tween(durationMillis = 180),
        label = "more_tools_scale",
    )

    AnimatedVisibility(
        visible = !sheetExpanded,
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = 14.dp, bottom = toolBottomOffset),
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(120)),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MapToolPill(
                icon = ImageVector.vectorResource(R.drawable.add_24px),
                contentDescription = "放大地图",
                backdrop = mapGlassBackdrop,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onZoomIn()
            }
            MapToolPill(
                icon = ImageVector.vectorResource(R.drawable.remove_24px),
                contentDescription = "缩小地图",
                backdrop = mapGlassBackdrop,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onZoomOut()
            }
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onLocateMe()
                },
                backdrop = mapGlassBackdrop,
                icon = ImageVector.vectorResource(R.drawable.my_location_24px),
                contentDescription = "回正到我的位置并跟随",
                backdropAlpha = 1f,
                shadowAlpha = 1f,
                // 震动已在 onClick 中手动触发，关掉官方内置震动避免连震两下。
                performHapticFeedback = false,
                iconTint = if (isFollowingActive) LocationBlue else NexioTheme.colorScheme.onSurface,
            )
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onOpenTools()
                },
                backdrop = mapGlassBackdrop,
                icon = ImageVector.vectorResource(R.drawable.more_vert_24px),
                contentDescription = "更多地图功能",
                enabled = activeSheetMode == MapSheetMode.NONE,
                backdropAlpha = 1f,
                shadowAlpha = 1f,
                performHapticFeedback = false,
                modifier = Modifier.graphicsLayer {
                    alpha = moreToolsAlpha
                    scaleX = moreToolsScale
                    scaleY = moreToolsScale
                },
            )
        }
    }
}

@Composable
private fun MapToolPill(
    icon: ImageVector,
    contentDescription: String,
    backdrop: GlassBackdrop,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        backdrop = backdrop,
        icon = icon,
        contentDescription = contentDescription,
        backdropAlpha = 1f,
        shadowAlpha = 1f,
        // onClick 内已手动触发震动，关掉官方内置震动避免连震两下。
        performHapticFeedback = false,
    )
}
