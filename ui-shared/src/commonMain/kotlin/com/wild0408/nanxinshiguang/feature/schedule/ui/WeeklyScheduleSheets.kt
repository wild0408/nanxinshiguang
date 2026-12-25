package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.dropdown.DropdownImpl
import com.haooz.nexioui.dropdown.DropdownItem
import com.haooz.nexioui.dropdown.GlassDragPressScale
import com.haooz.nexioui.dropdown.GlassDragStretchRatio
import com.haooz.nexioui.dropdown.GlassDragTranslationDamping
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Add
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.More
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.iconbutton.IconButtonDefaults
import com.haooz.nexioui.interaction.InteractiveHighlight
import com.haooz.nexioui.interaction.ProvideGlassPressLight
import com.haooz.nexioui.material.NexioGlassStyle
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.overlaydialog.LocalOverlayDialogBackdrop
import com.haooz.nexioui.overlaypopup.OverlayPopup
import com.haooz.nexioui.overlaypopup.PopupAlignment
import com.haooz.nexioui.overlaypopup.PopupColumn
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.haooz.nexioui.scrolledge.scrollEdge
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.backdrops.LayerBackdrop
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.backdrop.shadow.glassShadow
import com.haooz.softglass.glass.BrightTone
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.melt.glassTransform
import com.haooz.softglass.melt.rememberGlassMeltBinding
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh
import com.wild0408.nanxinshiguang.core.platform.PlatformKind
import com.wild0408.nanxinshiguang.core.platform.currentPlatformKind
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioNumberPickerDialog
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.rememberDropdownMenuColors
import com.wild0408.nanxinshiguang.feature.exam.data.ExamRecord
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleCourseItem
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleExamDateUtils
import com.wild0408.nanxinshiguang.feature.schedule.data.ScheduleMergedBlock
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.action_add
import com.wild0408.nanxinshiguang.uishared.resources.action_back_to_current_week
import com.wild0408.nanxinshiguang.uishared.resources.action_close
import com.wild0408.nanxinshiguang.uishared.resources.action_edit
import com.wild0408.nanxinshiguang.uishared.resources.action_more
import com.wild0408.nanxinshiguang.uishared.resources.exam_badge_short
import com.wild0408.nanxinshiguang.uishared.resources.exam_detail_title
import com.wild0408.nanxinshiguang.uishared.resources.item_course_table_conversion
import com.wild0408.nanxinshiguang.uishared.resources.item_manage_course_tables
import com.wild0408.nanxinshiguang.uishared.resources.item_style_settings
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun WeeklyScheduleQuickMenuActions(
    showQuickMenu: Boolean,
    onShowQuickMenuChange: (Boolean) -> Unit,
    contentBackdrop: LayerBackdrop,
    backdropAlpha: Float,
    shadowAlpha: Float,
    onBackToCurrentWeek: () -> Unit,
    actions: WeeklyScheduleActions,
) {
    val density = LocalDensity.current
    val menuBackdrop = if (NexioMaterial.isNone()) {
        null
    } else {
        LocalOverlayDialogBackdrop.current ?: contentBackdrop
    }
    val menuColors = rememberDropdownMenuColors(useGlass = menuBackdrop != null)
    val buttonDiameterPx = with(density) { 42.dp.roundToPx() }
    val collapseBtnSize = remember(buttonDiameterPx) {
        IntSize(buttonDiameterPx, buttonDiameterPx)
    }
    var menuFullyDismissed by remember { mutableStateOf(true) }
    LaunchedEffect(showQuickMenu) {
        if (showQuickMenu) {
            withFrameNanos { }
            menuFullyDismissed = false
        }
    }
    val quickMenuItems = listOf(
        DropdownItem(
            text = stringResource(Res.string.action_back_to_current_week),
            onClick = onBackToCurrentWeek,
        ),
        DropdownItem(
            text = stringResource(Res.string.item_course_table_conversion),
            onClick = actions.onOpenConversion,
        ),
        DropdownItem(
            text = stringResource(Res.string.item_style_settings),
            onClick = actions.onOpenStyleSettings,
        ),
        DropdownItem(
            text = stringResource(Res.string.item_manage_course_tables),
            onClick = actions.onOpenManageTables,
        ),
    )

    val useAndroidMeltWorkaround = remember { currentPlatformKind() == PlatformKind.ANDROID }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (useAndroidMeltWorkaround) {
            WeeklyMeltIconButton(
                onClick = { actions.onOpenAddCourse(null) },
                backdrop = contentBackdrop,
                icon = NexioIcons.Add,
                contentDescription = stringResource(Res.string.action_add),
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        } else {
            IconButton(
                onClick = { actions.onOpenAddCourse(null) },
                backdrop = contentBackdrop,
                icon = NexioIcons.Add,
                contentDescription = stringResource(Res.string.action_add),
                backdropAlpha = backdropAlpha,
                shadowAlpha = shadowAlpha,
            )
        }
        Box {
            if (useAndroidMeltWorkaround) {
                WeeklyMeltIconButton(
                    onClick = { onShowQuickMenuChange(true) },
                    backdrop = contentBackdrop,
                    icon = NexioIcons.More,
                    contentDescription = stringResource(Res.string.action_more),
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = if (menuFullyDismissed) shadowAlpha else 0f,
                    contentAlpha = if (menuFullyDismissed) 1f else 0f,
                )
            } else {
                IconButton(
                    onClick = { onShowQuickMenuChange(true) },
                    backdrop = contentBackdrop,
                    icon = NexioIcons.More,
                    contentDescription = stringResource(Res.string.action_more),
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = if (menuFullyDismissed) shadowAlpha else 0f,
                    contentAlpha = if (menuFullyDismissed) 1f else 0f,
                )
            }
            OverlayPopup(
                show = showQuickMenu,
                alignment = PopupAlignment.End,
                anchorOffsetX = 0.dp,
                anchorOffsetY = 0.dp,
                onDismissRequest = { onShowQuickMenuChange(false) },
                onDismissFinished = { menuFullyDismissed = true },
                liquidGlassBackdrop = menuBackdrop,
                collapseSize = collapseBtnSize,
                collapseContent = {
                    Box(
                        modifier = Modifier.size(42.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = NexioIcons.More,
                            contentDescription = null,
                            tint = NexioTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                },
            ) {
                PopupColumn {
                    quickMenuItems.forEachIndexed { idx, item ->
                        DropdownImpl(
                            item = item,
                            optionSize = quickMenuItems.size,
                            isSelected = false,
                            index = idx,
                            dropdownColors = menuColors,
                            onSelectedIndexChange = {
                                onShowQuickMenuChange(false)
                                item.onClick?.invoke()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun WeeklyScheduleWeekPickerDialog(
    show: Boolean,
    displayedWeekIndex: Int?,
    currentWeekNumber: Int?,
    totalWeeks: Int,
    semesterStartDate: LocalDate?,
    firstDayOfWeek: Int,
    currentWeekMonday: LocalDate,
    initialWeekPage: Int,
    onJumpToPage: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    NexioNumberPickerDialog(
        show = show,
        title = "跳转周次",
        initialValue = (displayedWeekIndex ?: currentWeekNumber ?: 1).coerceIn(1, totalWeeks.coerceAtLeast(1)),
        range = 1..totalWeeks.coerceAtLeast(1),
        label = { "第 $it 周" },
        onConfirm = { targetWeek ->
            val startDate = semesterStartDate ?: return@NexioNumberPickerDialog
            val targetIso = DayOfWeek(firstDayOfWeek).isoDayNumber
            val startDiff = (startDate.dayOfWeek.isoDayNumber - targetIso + 7) % 7
            val week1Monday = startDate.minus(startDiff, DateTimeUnit.DAY)
            val targetMonday = week1Monday.plus((targetWeek - 1) * 7, DateTimeUnit.DAY)
            val weekDelta = ((targetMonday.toEpochDays() - currentWeekMonday.toEpochDays()) / 7).toInt()
            val targetPage = (initialWeekPage + weekDelta).coerceIn(0, 999)
            onJumpToPage(targetPage)
        },
        onDismiss = onDismiss,
    )
}

@Composable
internal fun WeeklyScheduleCourseDetailSheet(
    selectedBlock: ScheduleMergedBlock?,
    displayedWeekIndex: Int?,
    style: ScheduleGridStyleComposed,
    isDark: Boolean,
    statusBarTop: Dp,
    examRecordsByCourseId: Map<String, ExamRecord>,
    onDismiss: () -> Unit,
    onSelectExam: (ExamRecord) -> Unit,
    onOpenAddCourse: (String?) -> Unit,
) {
    val detailCourses = remember(selectedBlock) {
        if (selectedBlock == null) emptyList()
        else (selectedBlock.clusterCourses.ifEmpty { selectedBlock.courses }).distinctBy { it.id }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    BlurBottomSheet(
        show = selectedBlock != null,
        title = when {
            detailCourses.size > 1 -> "课程详情（共 ${detailCourses.size} 门）"
            else -> detailCourses.firstOrNull()?.name ?: "课程详情"
        },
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
                    contentDescription = stringResource(Res.string.action_close),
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
                IconButton(
                    onClick = {
                        onDismiss()
                        onOpenAddCourse(null)
                    },
                    backdrop = backdrop,
                    icon = NexioIcons.Add,
                    contentDescription = stringResource(Res.string.action_add),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(end = 16.dp),
                )
            }
        },
    ) {
        val detailScroll = rememberScrollState()
        val viewingWeek = displayedWeekIndex
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .desktopWheelScrollAndBounce()
                .scrollEdge(detailScroll, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(detailScroll)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 80.dp,
                    bottom = statusBarTop + navBarBottom + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            detailCourses.forEach { c: ScheduleCourseItem ->
                val isExamItem = ScheduleExamDateUtils.isExamCourseId(c.id)
                val examRecord = if (isExamItem) examRecordsByCourseId[c.id] else null
                val dual = style.courseColorMaps.getOrNull(c.colorInt)
                val accent = when {
                    isExamItem -> WeeklyExamBadgeBg
                    dual != null -> if (isDark) dual.darkColor else dual.lightColor
                    else -> NexioTheme.colorScheme.primary
                }
                val weekNums = c.weeks.sorted()
                val isActiveThisWeek = isExamItem || viewingWeek == null || viewingWeek in weekNums
                val weekSummary = when {
                    isExamItem -> ""
                    weekNums.isEmpty() -> ""
                    weekNums.size == 1 -> "第 ${weekNums.first()} 周"
                    else -> "第 ${weekNums.first()}–${weekNums.last()} 周（共 ${weekNums.size} 周）"
                }
                val timeDesc = if (c.isCustomTime && !c.customStartTime.isNullOrBlank()) {
                    "${c.customStartTime}-${c.customEndTime.orEmpty()}"
                } else {
                    val s = c.startSection ?: 1
                    val e = c.endSection ?: s
                    if (s == e) "第 $s 节" else "第 $s-$e 节"
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isExamItem && examRecord != null) {
                                Modifier.clickable {
                                    onDismiss()
                                    onSelectExam(examRecord)
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.5.dp)
                                .height(38.dp)
                                .clip(ContinuousRoundedRectangle(2.dp))
                                .background(if (isActiveThisWeek) accent else NexioTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (isExamItem) {
                                    Box(
                                        modifier = Modifier
                                            .clip(ContinuousRoundedRectangle(6.dp))
                                            .background(WeeklyExamBadgeBg)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        NexioText(
                                            text = stringResource(Res.string.exam_badge_short),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                        )
                                    }
                                }
                                NexioText(
                                    text = c.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NexioTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (!isExamItem) {
                                    val primaryColor = NexioTheme.colorScheme.primary
                                    Box(
                                        modifier = Modifier
                                            .clip(ContinuousRoundedRectangle(6.dp))
                                            .background(
                                                if (isActiveThisWeek) primaryColor.copy(alpha = 0.14f)
                                                else NexioTheme.colorScheme.surfaceContainerHigh,
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        NexioText(
                                            text = if (isActiveThisWeek) "本周" else "非本周",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isActiveThisWeek) primaryColor else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                            }
                            val compactMeta = buildList {
                                add(timeDesc)
                                if (weekSummary.isNotBlank()) add(weekSummary)
                                if (c.position.isNotBlank()) add(c.position)
                                if (!isExamItem && c.teacher.isNotBlank()) add(c.teacher)
                            }.joinToString(" · ")
                            NexioText(
                                text = compactMeta,
                                style = TextStyle(fontFeatureSettings = TabularNumberFontFeature),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            c.remark?.takeIf { it.isNotBlank() }?.let { remark ->
                                NexioText(
                                    text = remark,
                                    fontSize = 11.sp,
                                    color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (isExamItem) {
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousRoundedRectangle(10.dp))
                                    .background(WeeklyExamBadgeBg.copy(alpha = 0.14f))
                                    .clickable(enabled = examRecord != null) {
                                        onDismiss()
                                        examRecord?.let(onSelectExam)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.exam_detail_title),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WeeklyExamBadgeBg,
                                )
                            }
                        } else {
                            val editPrimary = NexioTheme.colorScheme.primary
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousRoundedRectangle(10.dp))
                                    .background(
                                        if (isActiveThisWeek) editPrimary.copy(alpha = 0.14f)
                                        else NexioTheme.colorScheme.surfaceContainerHigh,
                                    )
                                    .clickable {
                                        onDismiss()
                                        onOpenAddCourse(c.id)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                NexioText(
                                    text = stringResource(Res.string.action_edit),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isActiveThisWeek) editPrimary else NexioTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val WEEKLY_MELT_ICON_BUTTON_GLASS_KEY = "NexioSoftGlassLiveIconButton"

/**
 * 与 NexioUI `IconButton` 保持完全一致的 SoftGlass 融球玻璃与投影，唯一修正：
 * 在 `drawBackdrop` 的 `layerBlock` 中设置 `CompositingStrategy.ModulateAlpha`。
 *
 * 原因：Android HWUI 对 `0 < alpha < 1` 且默认 `CompositingStrategy.Auto` 的 `RenderNode`
 * 会按节点布局尺寸（42dp×42dp）分配离屏层并硬裁剪，导致两颗相邻按钮在顶栏材质淡入的
 * 前几帧融球连接桥被竖直截断，直到 `alpha == 1f` 才突然恢复（Skiko/鸿蒙端无此裁剪）。
 */
@Composable
private fun WeeklyMeltIconButton(
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    backdropAlpha: Float = 1f,
    shadowAlpha: Float = 1f,
    contentAlpha: Float = 1f,
    buttonHeight: Dp = IconButtonDefaults.ButtonHeight,
    iconSize: Dp = IconButtonDefaults.IconSize,
) {
    val animationScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val colorScheme = NexioTheme.colorScheme
    val isLightTheme = !NexioTheme.isDark
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled()
    val meltBinding = rememberGlassMeltBinding(enabled = glassEffectsOn)
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(
            animationScope = animationScope,
            isDark = { !isLightTheme },
            radiusScale = { 1f },
            pressFrozen = { false },
            useGlassLight = { NexioMaterial.glassEffectsEnabled() },
        )
    }
    val resolvedContainerColor = if (isLightTheme) {
        Color(0xFFFAFAFA).copy(alpha = NexioMaterial.glassSurfaceAlpha(0.76f, true))
    } else {
        colorScheme.surfaceContainer.copy(alpha = NexioMaterial.glassSurfaceAlpha(0.84f, false))
    }
    val iconTint = if (isLightTheme) {
        Color.Black.copy(alpha = 0.85f)
    } else {
        Color.White.copy(alpha = 0.85f)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val glassBlur = NexioMaterial.glassBlurDp()
    val buttonShapeBlock: () -> Shape = remember { { ContinuousCapsule() } }
    val buttonGlassStyle = NexioMaterial.chromeGlassStyle(
        base = NexioGlassStyle,
        isDark = !isLightTheme,
        fill = ThemeFill,
        tone = BrightTone,
    )
    val buttonEffects: GlassEffectScope.() -> Unit = remember(glassBlur, glassEffectsOn, buttonGlassStyle) {
        {
            if (glassEffectsOn) {
                blur(glassBlur.dp.toPx())
                runtimeShaderEffect(
                    key = WEEKLY_MELT_ICON_BUTTON_GLASS_KEY,
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    applySoftGlass(
                        style = buttonGlassStyle,
                        width = size.width,
                        height = size.height,
                    )
                }
            }
        }
    }
    val buttonOnDrawSurface: DrawScope.() -> Unit = remember(resolvedContainerColor) {
        { drawRect(resolvedContainerColor) }
    }

    ProvideGlassPressLight(interactiveHighlight) {
        Box(
            modifier = modifier
                .wrapContentSize()
                .size(buttonHeight)
                .glassTransform(meltBinding) {
                    clip = false
                    val selfH = size.height.coerceAtLeast(1f)
                    val minDim = minOf(size.width, selfH).coerceAtLeast(1f)
                    val pressScaleFactor = 1f + GlassDragPressScale * interactiveHighlight.pressProgress.coerceAtLeast(0f)
                    val offset = interactiveHighlight.offset
                    val angle = atan2(offset.y, offset.x)
                    val penaltyX = (size.width / selfH).coerceAtMost(0.97f)
                    val penaltyY = (selfH / size.width.coerceAtLeast(1f)).coerceAtMost(0.97f)
                    scaleX = pressScaleFactor + GlassDragStretchRatio * abs(cos(angle) * offset.x / minDim) * penaltyX
                    scaleY = pressScaleFactor + GlassDragStretchRatio * abs(sin(angle) * offset.y / minDim) * penaltyY
                    translationX = minDim * tanh(GlassDragTranslationDamping * offset.x / minDim)
                    translationY = minDim * tanh(GlassDragTranslationDamping * offset.y / minDim)
                }
                .glassShadow(
                    binding = meltBinding,
                    glassShape = buttonShapeBlock,
                    radius = 24.dp * shadowAlpha.coerceIn(0f, 1f),
                    color = Color.Black.copy(alpha = if (shadowAlpha > 0.01f) 0.1f else 0f),
                    offset = DpOffset.Zero,
                    spread = 2.dp * shadowAlpha.coerceIn(0f, 1f),
                    padding = 36.dp,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(buttonHeight)
                    .drawBackdrop(
                        backdrop = backdrop,
                        shadow = null,
                        shape = buttonShapeBlock,
                        effects = buttonEffects,
                        layerBlock = {
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                            alpha = backdropAlpha * contentAlpha
                        },
                        onDrawSurface = if (glassEffectsOn) null else buttonOnDrawSurface,
                        melt = glassEffectsOn,
                        meltBinding = meltBinding,
                    )
                    .zIndex(0f),
            )
            Box(
                modifier = Modifier
                    .size(buttonHeight)
                    .clip(ContinuousCapsule())
                    .graphicsLayer { alpha = contentAlpha }
                    .then(interactiveHighlight.modifier)
                    .then(interactiveHighlight.gestureModifier)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            onClick()
                        },
                    )
                    .then(
                        if (contentDescription != null) {
                            Modifier.semantics { this.contentDescription = contentDescription }
                        } else {
                            Modifier
                        },
                    )
                    .zIndex(1f),
            )
            Box(
                modifier = Modifier
                    .graphicsLayer { alpha = contentAlpha }
                    .zIndex(2f),
                contentAlignment = Alignment.Center,
            ) {
                NexioIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}
