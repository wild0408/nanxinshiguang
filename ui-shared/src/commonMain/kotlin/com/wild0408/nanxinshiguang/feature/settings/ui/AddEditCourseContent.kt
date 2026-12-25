package com.wild0408.nanxinshiguang.feature.settings.ui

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.smalltitle.SmallTitle
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioConfirmDialog
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformTopSystemBarInset
import com.wild0408.nanxinshiguang.feature.schedule.data.DualColor
import com.wild0408.nanxinshiguang.feature.schedule.ui.darkColor
import com.wild0408.nanxinshiguang.feature.schedule.ui.lightColor
import com.haooz.softglass.shape.ContinuousCapsule

private enum class SchemePanel {
    NONE,
    TIME,
    WEEKS,
}

@Immutable
data class SharedCourseScheme(
    val id: String,
    val teacher: String = "",
    val position: String = "",
    val day: Int = 1,
    val startSection: Int = 1,
    val endSection: Int = 2,
    val weeks: Set<Int> = emptySet(),
    val colorIndex: Int = 0,
)

@Immutable
data class AddEditCourseContentState(
    val isEditing: Boolean = false,
    val name: String = "",
    val schemes: List<SharedCourseScheme> = emptyList(),
    val courseColorMaps: List<DualColor> = emptyList(),
    val maxSlot: Int = 12,
    val semesterTotalWeeks: Int = 20,
)

@Immutable
data class AddEditCourseContentActions(
    val onNameChange: (String) -> Unit = {},
    val onUpdateAllSchemesColor: (Int) -> Unit = {},
    val onUpdateScheme: (schemeId: String, transform: (SharedCourseScheme) -> SharedCourseScheme) -> Unit = { _, _ -> },
    val onRemoveScheme: (String) -> Unit = {},
    val onAddScheme: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onDelete: () -> Unit = {},
)

@Composable
fun AddEditCourseSheetContent(
    show: Boolean,
    requestToken: Int,
    state: AddEditCourseContentState,
    actions: AddEditCourseContentActions,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var colorPickerExpanded by remember(requestToken) { mutableStateOf(false) }

    BlurBottomSheet(
        show = show,
        title = if (state.isEditing) "编辑课程" else "添加课程",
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
                    if (state.isEditing) {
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
                            actions.onSave()
                        },
                        backdrop = backdrop,
                        icon = NexioIcons.Ok,
                        contentDescription = "保存课程",
                        enabled = state.name.isNotBlank() && state.schemes.isNotEmpty(),
                        backdropAlpha = material.backdropAlpha,
                        shadowAlpha = material.shadowAlpha,
                    )
                }
            }
        },
    ) {
        val scrollState = rememberScrollState()
        val isDark = NexioTheme.isDark
        val activeColorIdx = state.schemes.firstOrNull()?.colorIndex ?: 0
        val activeDual = state.courseColorMaps.getOrNull(activeColorIdx)
        val activeColor = when {
            activeDual != null -> if (isDark) activeDual.darkColor else activeDual.lightColor
            else -> NexioTheme.colorScheme.primary
        }
        val animatedAccent by animateColorAsState(
            targetValue = activeColor,
            animationSpec = tween(220),
            label = "courseAccent",
        )
        val statusBarTop = rememberPlatformTopSystemBarInset()
        val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val dividerColor = NexioTheme.colorScheme.outline.copy(alpha = 0.14f)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .desktopWheelScrollAndBounce()
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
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
                                .clip(ContinuousCapsule)
                                .background(animatedAccent)
                                .border(
                                    width = if (colorPickerExpanded) 2.dp else 0.dp,
                                    color = if (colorPickerExpanded) NexioTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = ContinuousCapsule,
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    colorPickerExpanded = !colorPickerExpanded
                                },
                        )
                        TextField(
                            value = state.name,
                            onValueChange = actions.onNameChange,
                            label = "课程名称",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    AnimatedVisibility(
                        visible = colorPickerExpanded && state.courseColorMaps.isNotEmpty(),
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
                                itemsIndexed(state.courseColorMaps) { idx, dual ->
                                    val swatch = if (isDark) dual.darkColor else dual.lightColor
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
                                            .clip(ContinuousCapsule)
                                            .background(swatch)
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                actions.onUpdateAllSchemesColor(idx)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            NexioIcon(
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

            val themePrimary = NexioTheme.colorScheme.primary
            state.schemes.forEachIndexed { idx, scheme ->
                ElegantSchemeCard(
                    index = idx,
                    scheme = scheme,
                    accentColor = themePrimary,
                    maxSlot = state.maxSlot.coerceAtLeast(12),
                    totalWeeks = state.semesterTotalWeeks.coerceAtLeast(1),
                    canRemove = state.schemes.size > 1,
                    defaultOpenPanel = if (!state.isEditing && idx == 0) SchemePanel.TIME else SchemePanel.NONE,
                    onUpdate = { transform -> actions.onUpdateScheme(scheme.id, transform) },
                    onRemove = { actions.onRemoveScheme(scheme.id) },
                )
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        actions.onAddScheme()
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 15.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioIcon(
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
        summary = "确认删除课程「${state.name}」吗？",
        onConfirm = actions.onDelete,
        onDismiss = { showDeleteConfirm = false },
    )
}

@Composable
private fun ElegantSchemeCard(
    index: Int,
    scheme: SharedCourseScheme,
    accentColor: Color,
    maxSlot: Int,
    totalWeeks: Int,
    canRemove: Boolean,
    defaultOpenPanel: SchemePanel,
    onUpdate: ((SharedCourseScheme) -> SharedCourseScheme) -> Unit,
    onRemove: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    val dayShort = listOf("一", "二", "三", "四", "五", "六", "日")
    val dividerColor = NexioTheme.colorScheme.outline.copy(alpha = 0.14f)

    var openPanel by remember(scheme.id) { mutableStateOf(defaultOpenPanel) }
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
            NexioIcon(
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
