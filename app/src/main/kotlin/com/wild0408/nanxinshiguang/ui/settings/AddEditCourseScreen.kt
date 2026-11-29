package com.wild0408.nanxinshiguang.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.fillMaxHeight
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Delete
import com.haooz.nexioui.icon.extended.ExpandMore
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.course.AddEditCourseViewModel
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.course.CourseScheme
import com.wild0408.nanxinshiguang.ui.viewmodel.settings.course.UiEvent
import org.koin.compose.viewmodel.koinViewModel

private enum class SchemePanel {
    NONE,
    TIME,
    WEEKS,
}

@Composable
fun AddEditCourseSheet(
    show: Boolean,
    courseId: String?,
    requestToken: Int,
    onDismiss: () -> Unit,
    viewModel: AddEditCourseViewModel = koinViewModel(),
) {
    LaunchedEffect(show, courseId, requestToken) {
        if (show) {
            viewModel.initWithId(courseId)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                UiEvent.SaveSuccess, UiEvent.DeleteSuccess, UiEvent.Cancel -> onDismiss()
            }
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var colorPickerExpanded by remember(requestToken) { mutableStateOf(false) }

    BlurBottomSheet(
        show = show,
        title = if (uiState.isEditing) "编辑课程" else "添加课程",
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭",
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
        endAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                Row(
                    modifier = Modifier.padding(end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (uiState.isEditing) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            backdrop = backdrop,
                            icon = NexioIcons.Delete,
                            contentDescription = "删除课程",
                            backdropAlpha = material.backdropAlpha,
                            shadowAlpha = material.shadowAlpha,
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            viewModel.onSave()
                        },
                        backdrop = backdrop,
                        icon = NexioIcons.Ok,
                        contentDescription = "保存课程",
                        enabled = uiState.name.isNotBlank() && uiState.schemes.isNotEmpty(),
                        backdropAlpha = material.backdropAlpha,
                        shadowAlpha = material.shadowAlpha,
                    )
                }
            }
        },
    ) {
        val scrollState = rememberScrollState()
        val isDark = NexioTheme.isDark
        val activeColorIdx = uiState.schemes.firstOrNull()?.colorIndex ?: 0
        val activeDual = uiState.courseColorMaps.getOrNull(activeColorIdx)
        val activeColor = when {
            activeDual != null -> if (isDark) activeDual.dark else activeDual.light
            else -> NexioTheme.colorScheme.primary
        }
        val animatedAccent by animateColorAsState(
            targetValue = activeColor,
            animationSpec = tween(220),
            label = "courseAccent",
        )
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val dividerColor = NexioTheme.colorScheme.outline.copy(alpha = 0.14f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .overScrollVertical()
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. 课程基础信息卡：名称 + 左侧点选色标（点击丝滑展开色卡）
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(animatedAccent)
                                .border(
                                    width = if (colorPickerExpanded) 2.dp else 0.dp,
                                    color = if (colorPickerExpanded) NexioTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    colorPickerExpanded = !colorPickerExpanded
                                },
                        )
                        TextField(
                            value = uiState.name,
                            onValueChange = viewModel::onNameChange,
                            label = "课程名称",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    AnimatedVisibility(
                        visible = colorPickerExpanded && uiState.courseColorMaps.isNotEmpty(),
                        enter = expandVertically(
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                        ) + fadeIn(tween(180)),
                        exit = shrinkVertically(
                            animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                        ) + fadeOut(tween(140)),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(dividerColor),
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 4.dp),
                            ) {
                                itemsIndexed(uiState.courseColorMaps) { idx, dual ->
                                    val swatch = if (isDark) dual.dark else dual.light
                                    val selected = idx == activeColorIdx
                                    val scale by animateFloatAsState(
                                        targetValue = if (selected) 1.12f else 1f,
                                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
                                        label = "swatchScale",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .graphicsLayer {
                                                scaleX = scale
                                                scaleY = scale
                                            }
                                            .clip(CircleShape)
                                            .background(swatch)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                viewModel.updateAllSchemesColor(idx)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = NexioIcons.Ok,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. 上课时间安排卡片（控件交互色统一用主题主色，仅色标圆点随课程色卡变化）
            val themePrimary = NexioTheme.colorScheme.primary
            uiState.schemes.forEachIndexed { idx, scheme ->
                ElegantSchemeCard(
                    index = idx,
                    scheme = scheme,
                    accentColor = themePrimary,
                    maxSlot = uiState.timeSlots.size.coerceAtLeast(12),
                    totalWeeks = uiState.semesterTotalWeeks.coerceAtLeast(1),
                    canRemove = uiState.schemes.size > 1,
                    defaultOpenPanel = if (!uiState.isEditing && idx == 0) SchemePanel.TIME else SchemePanel.NONE,
                    onUpdate = { transform -> viewModel.updateScheme(scheme.id, transform) },
                    onRemove = { viewModel.removeScheme(scheme.id) },
                )
            }

            // 3. 轻量追加时间段入口
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        viewModel.addScheme()
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 15.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = NexioIcons.Add,
                        contentDescription = null,
                        tint = themePrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    NexioText(
                        text = "添加其他上课时间",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = themePrimary,
                    )
                }
            }
        }
    }

    NexioConfirmDialog(
        show = showDeleteConfirm,
        title = "删除课程",
        summary = "确认删除课程「${uiState.name}」吗？",
        onConfirm = { viewModel.onDelete() },
        onDismiss = { showDeleteConfirm = false },
    )
}

@Composable
private fun ElegantSchemeCard(
    index: Int,
    scheme: CourseScheme,
    accentColor: Color,
    maxSlot: Int,
    totalWeeks: Int,
    canRemove: Boolean,
    defaultOpenPanel: SchemePanel,
    onUpdate: ((CourseScheme) -> CourseScheme) -> Unit,
    onRemove: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val dayShort = listOf("一", "二", "三", "四", "五", "六", "日")
    val dividerColor = NexioTheme.colorScheme.outline.copy(alpha = 0.14f)

    var openPanel by remember(scheme.id) { mutableStateOf(defaultOpenPanel) }
    // 节次区间点选：记录是否等待选择结束节次
    var awaitingEndSection by remember(scheme.id) { mutableStateOf(false) }

    val dayLabel = dayNames.getOrElse(scheme.day - 1) { "周一" }
    val sectionLabel = if (scheme.startSection == scheme.endSection) {
        "第 ${scheme.startSection} 节"
    } else {
        "第 ${scheme.startSection}–${scheme.endSection} 节"
    }
    val weekLabel = remember(scheme.weeks, totalWeeks) {
        formatWeeksCompact(scheme.weeks, totalWeeks)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallTitle(text = if (canRemove) "时间段 ${index + 1}" else "上课安排")
            if (canRemove) {
                NexioText(
                    text = "移除",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.error,
                    modifier = Modifier
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            onRemove()
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 地点与教师输入区
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextField(
                        value = scheme.position,
                        onValueChange = { v -> onUpdate { it.copy(position = v) } },
                        label = "上课地点（选填）",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextField(
                        value = scheme.teacher,
                        onValueChange = { v -> onUpdate { it.copy(teacher = v) } },
                        label = "授课教师（选填）",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(0.5.dp)
                        .background(dividerColor),
                )

                // 时间摘要行（点击丝滑展开星期与节次选择器）
                ExpandableFormRow(
                    title = "上课时间",
                    value = "$dayLabel · $sectionLabel",
                    expanded = openPanel == SchemePanel.TIME,
                    accentColor = accentColor,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        awaitingEndSection = false
                        openPanel = if (openPanel == SchemePanel.TIME) SchemePanel.NONE else SchemePanel.TIME
                    },
                )

                AnimatedVisibility(
                    visible = openPanel == SchemePanel.TIME,
                    enter = expandVertically(
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                    ) + fadeIn(tween(180)),
                    exit = shrinkVertically(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                    ) + fadeOut(tween(140)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // 星期 7 选 1 药丸
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val pillShape = ContinuousRoundedRectangle(10.dp)
                            dayShort.forEachIndexed { dIdx, label ->
                                val selected = scheme.day == dIdx + 1
                                val bg by animateColorAsState(
                                    targetValue = if (selected) accentColor else NexioTheme.colorScheme.surfaceContainerHigh,
                                    animationSpec = tween(160),
                                    label = "dayBg",
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (selected) Color.White else NexioTheme.colorScheme.onSurface,
                                    animationSpec = tween(160),
                                    label = "dayFg",
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(pillShape)
                                        .background(bg)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                            onUpdate { it.copy(day = dIdx + 1) }
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    NexioText(
                                        text = label,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = fg,
                                    )
                                }
                            }
                        }

                        // 节次区间直选网格（点一下起点、再点一下终点，连片高亮）
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            NexioText(
                                text = if (awaitingEndSection) "再点一节设为结束节次" else "点选开始与结束节次",
                                fontSize = 11.sp,
                                color = if (awaitingEndSection) accentColor else NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            val secShape = ContinuousRoundedRectangle(9.dp)
                            val allSections = (1..maxSlot).toList()
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                allSections.chunked(6).forEach { rowSecs ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        rowSecs.forEach { sec ->
                                            val inRange = sec in scheme.startSection..scheme.endSection
                                            val isEdge = sec == scheme.startSection || sec == scheme.endSection
                                            val bg by animateColorAsState(
                                                targetValue = when {
                                                    isEdge -> accentColor
                                                    inRange -> accentColor.copy(alpha = 0.22f)
                                                    else -> NexioTheme.colorScheme.surfaceContainerHigh
                                                },
                                                animationSpec = tween(150),
                                                label = "secBg",
                                            )
                                            val fg by animateColorAsState(
                                                targetValue = when {
                                                    isEdge -> Color.White
                                                    inRange -> accentColor
                                                    else -> NexioTheme.colorScheme.onSurface
                                                },
                                                animationSpec = tween(150),
                                                label = "secFg",
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(secShape)
                                                    .background(bg)
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                        if (!awaitingEndSection) {
                                                            onUpdate { it.copy(startSection = sec, endSection = sec) }
                                                            awaitingEndSection = true
                                                        } else {
                                                            val s = minOf(scheme.startSection, sec)
                                                            val e = maxOf(scheme.startSection, sec)
                                                            onUpdate { it.copy(startSection = s, endSection = e) }
                                                            awaitingEndSection = false
                                                        }
                                                    }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                NexioText(
                                                    text = "$sec",
                                                    fontSize = 13.sp,
                                                    fontWeight = if (inRange) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = fg,
                                                )
                                            }
                                        }
                                        repeat(6 - rowSecs.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(0.5.dp)
                        .background(dividerColor),
                )

                // 周次摘要行（点击丝滑展开周次面板）
                ExpandableFormRow(
                    title = "上课周次",
                    value = weekLabel,
                    expanded = openPanel == SchemePanel.WEEKS,
                    accentColor = accentColor,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        openPanel = if (openPanel == SchemePanel.WEEKS) SchemePanel.NONE else SchemePanel.WEEKS
                    },
                )

                AnimatedVisibility(
                    visible = openPanel == SchemePanel.WEEKS,
                    enter = expandVertically(
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                    ) + fadeIn(tween(180)),
                    exit = shrinkVertically(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                    ) + fadeOut(tween(140)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val fullSet = (1..totalWeeks).toSet()
                            val oddSet = (1..totalWeeks step 2).toSet()
                            val evenSet = (2..totalWeeks step 2).toSet()
                            WeekPresetChip("全周", scheme.weeks == fullSet, accentColor, Modifier.weight(1f)) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onUpdate { it.copy(weeks = fullSet) }
                            }
                            WeekPresetChip("单周", scheme.weeks == oddSet, accentColor, Modifier.weight(1f)) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onUpdate { it.copy(weeks = oddSet) }
                            }
                            WeekPresetChip("双周", scheme.weeks == evenSet, accentColor, Modifier.weight(1f)) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onUpdate { it.copy(weeks = evenSet) }
                            }
                        }

                        val weekShape = ContinuousRoundedRectangle(9.dp)
                        val allWeeks = (1..totalWeeks).toList()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            allWeeks.chunked(5).forEach { rowWeeks ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    rowWeeks.forEach { week ->
                                        val checked = week in scheme.weeks
                                        val bg by animateColorAsState(
                                            targetValue = if (checked) accentColor else NexioTheme.colorScheme.surfaceContainerHigh,
                                            animationSpec = tween(140),
                                            label = "weekBg",
                                        )
                                        val fg by animateColorAsState(
                                            targetValue = if (checked) Color.White else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            animationSpec = tween(140),
                                            label = "weekFg",
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(weekShape)
                                                .background(bg)
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                    onUpdate {
                                                        val next = if (checked) it.weeks - week else it.weeks + week
                                                        it.copy(weeks = next.ifEmpty { setOf(week) })
                                                    }
                                                }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            NexioText(
                                                text = "$week",
                                                fontSize = 13.sp,
                                                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                                                color = fg,
                                            )
                                        }
                                    }
                                    repeat(5 - rowWeeks.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableFormRow(
    title: String,
    value: String,
    expanded: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "arrowRot",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        NexioText(
            text = title,
            style = NexioTheme.textStyles.body1,
            color = NexioTheme.colorScheme.onSurface,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NexioText(
                text = value,
                fontSize = 14.sp,
                fontWeight = if (expanded) FontWeight.SemiBold else FontWeight.Medium,
                color = if (expanded) accentColor else NexioTheme.colorScheme.onSurfaceVariantSummary,
            )
            Icon(
                imageVector = NexioIcons.ExpandMore,
                contentDescription = null,
                tint = if (expanded) accentColor else NexioTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = arrowRotation },
            )
        }
    }
}

@Composable
private fun WeekPresetChip(
    text: String,
    selected: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.16f) else NexioTheme.colorScheme.surfaceContainerHigh,
        animationSpec = tween(150),
        label = "presetBg",
    )
    Box(
        modifier = modifier
            .clip(ContinuousRoundedRectangle(9.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = text,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) accentColor else NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

private fun formatWeeksCompact(weeks: Set<Int>, totalWeeks: Int): String {
    if (weeks.isEmpty()) return "未选择"
    val sorted = weeks.sorted()
    val fullSet = (1..totalWeeks).toSet()
    val oddSet = (1..totalWeeks step 2).toSet()
    val evenSet = (2..totalWeeks step 2).toSet()
    return when (weeks) {
        fullSet -> "第 1–$totalWeeks 周（全周）"
        oddSet -> "第 1–${oddSet.max()} 周（单周）"
        evenSet -> "第 2–${evenSet.max()} 周（双周）"
        else -> {
            if (sorted.size == 1) "第 ${sorted.first()} 周"
            else "第 ${sorted.first()}–${sorted.last()} 周（共 ${sorted.size} 周）"
        }
    }
}

/** 保留兜底路由入口（正常路径已由 NanxinApp 拦截为 AddEditCourseSheet 底部弹窗）。 */
@Composable
fun AddEditCourseScreen(
    onBack: () -> Unit,
    courseId: String?,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        AddEditCourseSheet(
            show = true,
            courseId = courseId,
            requestToken = 0,
            onDismiss = onBack,
        )
    }
}
