package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.haooz.nexioui.arrowpreference.ArrowPreference
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.slider.Slider
import com.haooz.nexioui.smalltitle.SmallTitle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.sync.WallpaperPreloader
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.feature.schedule.ui.ScheduleGridStyleComposed
import com.wild0408.nanxinshiguang.feature.schedule.ui.darkColor
import com.wild0408.nanxinshiguang.feature.schedule.ui.lightColor
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun StyleSettingsScreen(
    onBack: () -> Unit,
    viewModel: StyleSettingsViewModel = koinViewModel(),
    wallpaperPreloader: WallpaperPreloader = koinInject(),
) {
    val styleState by viewModel.styleState.collectAsStateWithLifecycle()
    val savedWallpaperDim by viewModel.wallpaperDimAlpha.collectAsStateWithLifecycle()
    val savedWallpaperBlur by viewModel.wallpaperBlurDp.collectAsStateWithLifecycle()
    val preloadedWallpaper by wallpaperPreloader.state.collectAsStateWithLifecycle()
    val style = styleState
    val context = LocalContext.current

    val pickWallpaper = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) {
                viewModel.saveCroppedWallpaper(bytes)
                ToastManager.show("壁纸已应用")
            } else {
                ToastManager.show("读取图片失败")
            }
        }
    }

    DocumentPageScaffold(
        title = stringResource(R.string.item_style_settings),
        onBack = onBack,
    ) { paddingValues, scrollBehavior, _ ->
        if (style == null) return@DocumentPageScaffold

        // 实时拖动预览值：拖动滑块期间同步驱动顶部预览卡 120fps 变化，松手后再一次性持久化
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

        val wallpaperAndroidBitmap = if (
            style.backgroundImagePath.isNotBlank() &&
            preloadedWallpaper.path == style.backgroundImagePath
        ) {
            preloadedWallpaper.bitmap
        } else {
            null
        }
        val wallpaperBitmap = remember(wallpaperAndroidBitmap) { wallpaperAndroidBitmap?.asImageBitmap() }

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
                        onClick = { pickWallpaper.launch("image/*") },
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
                                        viewModel.updateWallpaperDimAlpha(it)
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
                                        viewModel.updateWallpaperBlurDp(it)
                                    },
                                )
                            }
                            ArrowPreference(
                                title = "清除背景壁纸",
                                onClick = {
                                    viewModel.removeWallpaper()
                                    ToastManager.show("已清除壁纸")
                                },
                            )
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
                                viewModel.updateSectionHeight(it)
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
                                viewModel.updateCornerRadius(it)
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
                                viewModel.updateAlpha(it)
                            },
                        )
                        StyleSliderRow(
                            label = "字体缩放",
                            valueText = { "${String.format("%.2f", it)}x" },
                            value = liveFontScale,
                            valueRange = 0.75f..1.4f,
                            onLiveChange = {
                                draggingFont = true
                                liveFontScale = it
                            },
                            onCommit = {
                                draggingFont = false
                                viewModel.updateCourseBlockFontScale(it)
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
                        onCheckedChange = viewModel::updateHideGridLines,
                        title = "隐藏网格线",
                    )
                    NexioSwitchPreference(
                        checked = style.hideSectionTime,
                        onCheckedChange = viewModel::updateHideSectionTime,
                        title = "隐藏节次时间",
                    )
                    NexioSwitchPreference(
                        checked = style.hideDateUnderDay,
                        onCheckedChange = viewModel::updateHideDateUnderDay,
                        title = "隐藏星期下方日期",
                    )
                    NexioSwitchPreference(
                        checked = style.hideLocation,
                        onCheckedChange = viewModel::updateHideLocation,
                        title = "隐藏上课地点",
                    )
                    NexioSwitchPreference(
                        checked = style.hideTeacher,
                        onCheckedChange = viewModel::updateHideTeacher,
                        title = "隐藏授课教师",
                    )
                    NexioSwitchPreference(
                        checked = style.textAlignCenterHorizontal,
                        onCheckedChange = viewModel::updateTextAlignCenterHorizontal,
                        title = "课程文字水平居中",
                    )
                }
            }

            item(key = "reset") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "恢复默认样式",
                        onClick = {
                            viewModel.resetStyleSettings()
                            ToastManager.show("已恢复默认样式")
                        },
                    )
                }
            }
        }
    }
}

/**
 * 实时课表样式微缩预览卡：随滑块与开关即时同步变化（单节高度、圆角、透明度、字号、网格线、对齐与壁纸质感）。
 */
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
        targetValue = (sectionHeightDp * 0.88f).coerceIn(36.dp.value, 86.dp.value).dp,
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
                // 顶部微型星期行（5 列还原真实周课表宽高比）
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

                // 微型 3 节 × 5 天课表网格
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
                        // 左侧节次时间列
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

                        // 周一：1-2 节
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

                        // 周二：2-3 节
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

                        // 周三：1-2 节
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

                        // 周四：2-3 节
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

                        // 周五：1-2 节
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
    val textPalette = com.wild0408.nanxinshiguang.feature.schedule.ui.resolveCourseCardTextPalette(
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

/**
 * 样式滑块行：拖动时同步回传本地值驱动实时预览，松手后一次性持久化，避免异步 DataStore 回流打断手势。
 */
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
