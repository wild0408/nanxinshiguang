package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.slider.Slider
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.schedule.ui.darkColor
import com.wild0408.nanxinshiguang.feature.schedule.ui.lightColor
import com.wild0408.nanxinshiguang.feature.schedule.ui.resolveCourseCardTextPalette
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.item_style_settings
import org.jetbrains.compose.resources.stringResource

@Immutable
data class StyleSettingsContentActions(
    val onPickWallpaper: () -> Unit = {},
    val onRemoveWallpaper: () -> Unit = {},
    val onUpdateWallpaperDimAlpha: (Float) -> Unit = {},
    val onUpdateWallpaperBlurDp: (Float) -> Unit = {},
    val onUpdateSectionHeight: (Float) -> Unit = {},
    val onUpdateCornerRadius: (Float) -> Unit = {},
    val onUpdateAlpha: (Float) -> Unit = {},
    val onUpdateFontScale: (Float) -> Unit = {},
    val onUpdateHideGridLines: (Boolean) -> Unit = {},
    val onUpdateHideSectionTime: (Boolean) -> Unit = {},
    val onUpdateHideDateUnderDay: (Boolean) -> Unit = {},
    val onUpdateHideLocation: (Boolean) -> Unit = {},
    val onUpdateHideTeacher: (Boolean) -> Unit = {},
    val onUpdateTextAlignCenterHorizontal: (Boolean) -> Unit = {},
    val onResetStyleSettings: () -> Unit = {},
)

@Composable
fun StyleSettingsContent(
    style: ScheduleGridStyleComposed?,
    savedWallpaperDim: Float,
    savedWallpaperBlur: Float,
    wallpaperBitmap: ImageBitmap?,
    showWallpaperSection: Boolean = true,
    actions: StyleSettingsContentActions,
    onBack: () -> Unit,
) {
    DocumentPageScaffold(
        title = stringResource(Res.string.item_style_settings),
        onBack = onBack,
    ) { paddingValues, scrollBehavior, _ ->
        if (style == null) return@DocumentPageScaffold

        var liveSectionHeight by remember { mutableFloatStateOf(style.sectionHeight.value) }
        var liveCornerRadius by remember { mutableFloatStateOf(style.courseBlockCornerRadius.value) }
        var liveAlpha by remember { mutableFloatStateOf(style.courseBlockAlpha) }
        var liveFontScale by remember { mutableFloatStateOf(style.fontScale) }
        var liveWallpaperDim by remember { mutableFloatStateOf(savedWallpaperDim) }
        var liveWallpaperBlur by remember { mutableFloatStateOf(savedWallpaperBlur) }

        var draggingHeight by remember { mutableStateOf(false) }
        var draggingCorner by remember { mutableStateOf(false) }
        var draggingAlpha by remember { mutableStateOf(false) }
        var draggingFont by remember { mutableStateOf(false) }
        var draggingDim by remember { mutableStateOf(false) }
        var draggingBlur by remember { mutableStateOf(false) }

        LaunchedEffect(style.sectionHeight.value) {
            if (!draggingHeight) liveSectionHeight = style.sectionHeight.value
        }
        LaunchedEffect(style.courseBlockCornerRadius.value) {
            if (!draggingCorner) liveCornerRadius = style.courseBlockCornerRadius.value
        }
        LaunchedEffect(style.courseBlockAlpha) {
            if (!draggingAlpha) liveAlpha = style.courseBlockAlpha
        }
        LaunchedEffect(style.fontScale) {
            if (!draggingFont) liveFontScale = style.fontScale
        }
        LaunchedEffect(savedWallpaperDim) {
            if (!draggingDim) liveWallpaperDim = savedWallpaperDim
        }
        LaunchedEffect(savedWallpaperBlur) {
            if (!draggingBlur) liveWallpaperBlur = savedWallpaperBlur
        }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "live_preview") {
                SmallTitle(text = "实时预览")
                StyleLivePreviewCard(
                    style = style,
                    sectionHeightDp = liveSectionHeight,
                    cornerRadiusDp = liveCornerRadius,
                    blockAlpha = liveAlpha,
                    fontScale = liveFontScale,
                    wallpaperBitmap = wallpaperBitmap,
                    wallpaperDimAlpha = liveWallpaperDim,
                    wallpaperBlurDp = liveWallpaperBlur,
                )
            }

            if (showWallpaperSection) {
                item(key = "wallpaper") {
                    SmallTitle(text = "课表背景壁纸")
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ArrowPreference(
                            title = "选择背景壁纸",
                            summary = if (style.backgroundImagePath.isNotBlank()) {
                                "已设置壁纸（课程卡片自动启用半透质感）"
                            } else {
                                "未设置"
                            },
                            onClick = actions.onPickWallpaper,
                        )
                        AnimatedVisibility(
                            visible = style.backgroundImagePath.isNotBlank(),
                            enter = fadeIn(tween(150)) + expandVertically(
                                spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            ),
                            exit = fadeOut(tween(100)) + shrinkVertically(
                                spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium,
                                ),
                            ),
                        ) {
                            Column {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    StyleSliderRow(
                                        label = "背景压暗遮罩",
                                        valueText = { "${(it * 100).toInt()}%" },
                                        value = liveWallpaperDim,
                                        valueRange = 0f..0.75f,
                                        onLiveChange = {
                                            draggingDim = true
                                            liveWallpaperDim = it
                                        },
                                        onCommit = {
                                            draggingDim = false
                                            actions.onUpdateWallpaperDimAlpha(it)
                                        },
                                    )
                                    StyleSliderRow(
                                        label = "背景模糊度",
                                        valueText = { if (it < 0.5f) "关闭" else "${it.toInt()} dp" },
                                        value = liveWallpaperBlur,
                                        valueRange = 0f..24f,
                                        onLiveChange = {
                                            draggingBlur = true
                                            liveWallpaperBlur = it
                                        },
                                        onCommit = {
                                            draggingBlur = false
                                            actions.onUpdateWallpaperBlurDp(it)
                                        },
                                    )
                                }
                                ArrowPreference(
                                    title = "清除背景壁纸",
                                    onClick = {
                                        actions.onRemoveWallpaper()
                                        ToastManager.show("已清除壁纸")
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "sliders") {
                SmallTitle(text = "网格与卡片参数")
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StyleSliderRow(
                            label = "单节高度",
                            valueText = { "${it.toInt()} dp" },
                            value = liveSectionHeight,
                            valueRange = 40f..100f,
                            onLiveChange = {
                                draggingHeight = true
                                liveSectionHeight = it
                            },
                            onCommit = {
                                draggingHeight = false
                                actions.onUpdateSectionHeight(it)
                            },
                        )
                        StyleSliderRow(
                            label = "卡片圆角",
                            valueText = { "${it.toInt()} dp" },
                            value = liveCornerRadius,
                            valueRange = 0f..24f,
                            onLiveChange = {
                                draggingCorner = true
                                liveCornerRadius = it
                            },
                            onCommit = {
                                draggingCorner = false
                                actions.onUpdateCornerRadius(it)
                            },
                        )
                        StyleSliderRow(
                            label = "卡片不透明度",
                            valueText = { "${(it * 100).toInt()}%" },
                            value = liveAlpha,
                            valueRange = 0.15f..1f,
                            onLiveChange = {
                                draggingAlpha = true
                                liveAlpha = it
                            },
                            onCommit = {
                                draggingAlpha = false
                                actions.onUpdateAlpha(it)
                            },
                        )
                        StyleSliderRow(
                            label = "字体缩放",
                            valueText = { "${formatDecimal(it.toDouble(), 2)}x" },
                            value = liveFontScale,
                            valueRange = 0.75f..1.4f,
                            onLiveChange = {
                                draggingFont = true
                                liveFontScale = it
                            },
                            onCommit = {
                                draggingFont = false
                                actions.onUpdateFontScale(it)
                            },
                        )
                    }
                }
            }

            item(key = "switches") {
                SmallTitle(text = "显示选项")
                Card(modifier = Modifier.fillMaxWidth()) {
                    NexioSwitchPreference(
                        checked = style.hideGridLines,
                        onCheckedChange = actions.onUpdateHideGridLines,
                        title = "隐藏网格线",
                    )
                    NexioSwitchPreference(
                        checked = style.hideSectionTime,
                        onCheckedChange = actions.onUpdateHideSectionTime,
                        title = "隐藏节次时间",
                    )
                    NexioSwitchPreference(
                        checked = style.hideDateUnderDay,
                        onCheckedChange = actions.onUpdateHideDateUnderDay,
                        title = "隐藏星期下方日期",
                    )
                    NexioSwitchPreference(
                        checked = style.hideLocation,
                        onCheckedChange = actions.onUpdateHideLocation,
                        title = "隐藏上课地点",
                    )
                    NexioSwitchPreference(
                        checked = style.hideTeacher,
                        onCheckedChange = actions.onUpdateHideTeacher,
                        title = "隐藏授课教师",
                    )
                    NexioSwitchPreference(
                        checked = style.textAlignCenterHorizontal,
                        onCheckedChange = actions.onUpdateTextAlignCenterHorizontal,
                        title = "课程文字水平居中",
                    )
                }
            }

            item(key = "reset") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "恢复默认样式",
                        onClick = {
                            actions.onResetStyleSettings()
                            ToastManager.show("已恢复默认样式")
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StyleLivePreviewCard(
    style: ScheduleGridStyleComposed,
    sectionHeightDp: Float,
    cornerRadiusDp: Float,
    blockAlpha: Float,
    fontScale: Float,
    wallpaperBitmap: ImageBitmap?,
    wallpaperDimAlpha: Float,
    wallpaperBlurDp: Float,
) {
    val isDark = NexioTheme.isDark
    val gridLineColor = NexioTheme.colorScheme.outline.copy(alpha = 0.18f)
    val scaledRowHeight by animateDpAsState(
        targetValue = (sectionHeightDp * 0.88f).coerceIn(36f, 86f).dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "previewRowHeight",
    )
    val previewShape = RoundedCornerShape(18.dp)
    val blockCorner = ContinuousRoundedRectangle(cornerRadiusDp.dp)
    val horizontalAlign = if (style.textAlignCenterHorizontal) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (style.textAlignCenterHorizontal) TextAlign.Center else TextAlign.Start
    val timeColWidth = 30.dp

    val palette = style.courseColorMaps
    val fallbackPrimary = NexioTheme.colorScheme.primary
    fun colorAt(idx: Int): Color {
        val pair = palette.getOrNull(idx % palette.size.coerceAtLeast(1))
        return if (pair != null) {
            if (isDark) pair.darkColor else pair.lightColor
        } else {
            fallbackPrimary
        }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(previewShape)
                .background(NexioTheme.colorScheme.surface),
        ) {
            if (wallpaperBitmap != null) {
                Image(
                    bitmap = wallpaperBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .then(if (wallpaperBlurDp > 0.5f) Modifier.blur(wallpaperBlurDp.dp) else Modifier),
                )
                val dimAlpha = wallpaperDimAlpha.coerceIn(0f, 0.75f)
                if (dimAlpha > 0.005f) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = dimAlpha)),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(modifier = Modifier.width(timeColWidth))
                    listOf(
                        "周一" to "09",
                        "周二" to "10",
                        "周三" to "11",
                        "周四" to "12",
                        "周五" to "13",
                    ).forEach { (day, date) ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            NexioText(
                                text = day,
                                style = NexioTheme.textStyles.footnote2,
                                fontWeight = FontWeight.Medium,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            AnimatedVisibility(visible = !style.hideDateUnderDay) {
                                NexioText(
                                    text = date,
                                    fontSize = 10.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }

                val totalGridHeight = scaledRowHeight * 3
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(totalGridHeight)
                        .drawBehind {
                            if (!style.hideGridLines) {
                                val timeColPx = timeColWidth.toPx()
                                val colW = (size.width - timeColPx) / 5f
                                val rowH = size.height / 3f
                                for (r in 0..3) {
                                    val y = r * rowH
                                    drawLine(gridLineColor, Offset(timeColPx, y), Offset(size.width, y), 1f)
                                }
                                for (c in 0..5) {
                                    val x = timeColPx + c * colW
                                    drawLine(gridLineColor, Offset(x, 0f), Offset(x, size.height), 1f)
                                }
                            }
                        },
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.width(timeColWidth).fillMaxHeight()) {
                            listOf("1" to "08:00", "2" to "08:55", "3" to "10:10").forEach { (num, time) ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(scaledRowHeight),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    NexioText(
                                        text = num,
                                        style = NexioTheme.textStyles.footnote2,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                    AnimatedVisibility(visible = !style.hideSectionTime) {
                                        NexioText(
                                            text = time,
                                            fontSize = 8.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(1.5.dp),
                        ) {
                            PreviewCourseTile(
                                title = "高等数学",
                                location = "明德N204",
                                teacher = "王教授",
                                baseColor = colorAt(0),
                                blockAlpha = blockAlpha,
                                fontScale = fontScale,
                                shape = blockCorner,
                                hideLocation = style.hideLocation,
                                hideTeacher = style.hideTeacher,
                                hasWallpaper = wallpaperBitmap != null,
                                horizontalAlign = horizontalAlign,
                                textAlign = textAlign,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(scaledRowHeight * 2 - 3.dp),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(1.5.dp),
                        ) {
                            Spacer(modifier = Modifier.height(scaledRowHeight))
                            PreviewCourseTile(
                                title = "数据结构",
                                location = "学科B308",
                                teacher = "李老师",
                                baseColor = colorAt(2),
                                blockAlpha = blockAlpha,
                                fontScale = fontScale,
                                shape = blockCorner,
                                hideLocation = style.hideLocation,
                                hideTeacher = style.hideTeacher,
                                hasWallpaper = wallpaperBitmap != null,
                                horizontalAlign = horizontalAlign,
                                textAlign = textAlign,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(scaledRowHeight * 2 - 3.dp),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(1.5.dp),
                        ) {
                            PreviewCourseTile(
                                title = "大学英语",
                                location = "文德S102",
                                teacher = "张老师",
                                baseColor = colorAt(4),
                                blockAlpha = blockAlpha,
                                fontScale = fontScale,
                                shape = blockCorner,
                                hideLocation = style.hideLocation,
                                hideTeacher = style.hideTeacher,
                                hasWallpaper = wallpaperBitmap != null,
                                horizontalAlign = horizontalAlign,
                                textAlign = textAlign,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(scaledRowHeight * 2 - 3.dp),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(1.5.dp),
                        ) {
                            Spacer(modifier = Modifier.height(scaledRowHeight))
                            PreviewCourseTile(
                                title = "计算机网络",
                                location = "长望C105",
                                teacher = "陈老师",
                                baseColor = colorAt(1),
                                blockAlpha = blockAlpha,
                                fontScale = fontScale,
                                shape = blockCorner,
                                hideLocation = style.hideLocation,
                                hideTeacher = style.hideTeacher,
                                hasWallpaper = wallpaperBitmap != null,
                                horizontalAlign = horizontalAlign,
                                textAlign = textAlign,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(scaledRowHeight * 2 - 3.dp),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(1.5.dp),
                        ) {
                            PreviewCourseTile(
                                title = "概率统计",
                                location = "明德N108",
                                teacher = "周老师",
                                baseColor = colorAt(3),
                                blockAlpha = blockAlpha,
                                fontScale = fontScale,
                                shape = blockCorner,
                                hideLocation = style.hideLocation,
                                hideTeacher = style.hideTeacher,
                                hasWallpaper = wallpaperBitmap != null,
                                horizontalAlign = horizontalAlign,
                                textAlign = textAlign,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(scaledRowHeight * 2 - 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewCourseTile(
    title: String,
    location: String,
    teacher: String,
    baseColor: Color,
    blockAlpha: Float,
    fontScale: Float,
    shape: ContinuousRoundedRectangle,
    hideLocation: Boolean,
    hideTeacher: Boolean,
    hasWallpaper: Boolean,
    horizontalAlign: Alignment.Horizontal,
    textAlign: TextAlign,
    modifier: Modifier = Modifier,
) {
    val resolvedAlpha = blockAlpha.coerceIn(0.15f, 1f)
    val bgColor = baseColor.copy(alpha = resolvedAlpha)
    val textPalette = resolveCourseCardTextPalette(
        baseColor = baseColor,
        alpha = resolvedAlpha,
        backdropColor = NexioTheme.colorScheme.surface,
    )
    val borderMod = if (hasWallpaper) {
        Modifier.border(
            0.5.dp,
            if (textPalette.isLightSurface) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.26f),
            shape,
        )
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .then(borderMod)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = horizontalAlign,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        NexioText(
            text = title,
            fontSize = (11.5f * fontScale).sp,
            lineHeight = (14f * fontScale).sp,
            fontWeight = FontWeight.SemiBold,
            color = textPalette.primaryText,
            textAlign = textAlign,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!hideLocation) {
            NexioText(
                text = "@$location",
                fontSize = (10f * fontScale).sp,
                lineHeight = (12f * fontScale).sp,
                color = textPalette.secondaryText,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!hideTeacher) {
            NexioText(
                text = teacher,
                fontSize = (9.5f * fontScale).sp,
                lineHeight = (11.5f * fontScale).sp,
                color = textPalette.tertiaryText,
                textAlign = textAlign,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StyleSliderRow(
    label: String,
    valueText: (Float) -> String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onLiveChange: (Float) -> Unit,
    onCommit: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = label,
                style = NexioTheme.textStyles.body2,
                color = NexioTheme.colorScheme.onSurface,
            )
            NexioText(
                text = valueText(value),
                style = NexioTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = NexioTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value,
            onValueChange = onLiveChange,
            onValueChangeFinished = { onCommit(value) },
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
