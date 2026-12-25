package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SharedPreviewCourse(
    val name: String,
    val position: String,
    val timeLabel: String,
)

private val SharedSamplePreviewCourses = listOf(
    SharedPreviewCourse("高等数学 A", "明德楼 N101", "周一 · 第 1-2 节"),
    SharedPreviewCourse("大气物理基础", "气象楼 302", "周一 · 第 3-4 节"),
    SharedPreviewCourse("数据结构与算法", "计信楼 S205", "周二 · 第 6-7 节"),
)

private val SharedShowcaseCoursePalette = listOf(
    Color(0xFF3482FF),
    Color(0xFF19C79B),
    Color(0xFFFF9F43),
)

private data class BentoDeckCard(
    val badge: String,
    val title: String,
    val metric: String,
    val subtitle: String,
    val detail: String,
    val accent: Color,
)

private val BentoShowcaseDeck = listOf(
    BentoDeckCard(
        badge = "一卡通",
        title = "余额与消费",
        metric = "¥ 128.60",
        subtitle = "充值 · 流水 · 挂失",
        detail = "实时同步校园卡余额与消费统计，支持一键挂失、限额与在线充值",
        accent = Color(0xFF3482FF),
    ),
    BentoDeckCard(
        badge = "出行",
        title = "校园地图与 7MA",
        metric = "3 辆在途",
        subtitle = "校车轨迹 · 单车扫码",
        detail = "内置南信大高精度校园地图、校车实时位置与 7MA 一键扫码骑行",
        accent = Color(0xFF19C79B),
    ),
    BentoDeckCard(
        badge = "生活",
        title = "宿舍电费与场馆",
        metric = "64.2 kWh",
        subtitle = "电费监控 · 体育预约",
        detail = "随时查看宿舍剩余电量、快速预约体育场馆并聚合管理取件码",
        accent = Color(0xFFFF9F43),
    ),
    BentoDeckCard(
        badge = "教务",
        title = "成绩与公告直览",
        metric = "GPA 4.18",
        subtitle = "双创学分 · 附件预览",
        detail = "成绩绩点、双创劳动学分与校内公告 PDF / Office 附件应用内直览",
        accent = Color(0xFF8B6CFF),
    ),
)

internal const val SHARED_SHOWCASE_PAGE_COUNT = 3

/**
 * 阶段 2/3 · 3 幕全屏液态交互剧场（四端统一实现）：
 * - 页 1：时光与实况 · 悬浮液态玻璃灵动岛 + 弹性形变课表预览；
 * - 页 2：校园 Bento · 3D 扇形叠层液态玻璃卡组（点击任意卡 3D 跃升 C 位）；
 * - 页 3：SoftGlass 液态折射实验室 · 可自由拖动的真实光学透镜 + 实时换肤与材质切换。
 */
@Composable
internal fun SharedOnboardingShowcaseStage(
    pagerState: PagerState,
    auroraBackdrop: GlassBackdrop?,
    startScreen: SharedStartScreen,
    themeMode: SharedThemeMode,
    materialLevel: NexioMaterialLevel,
    courseCount: Int,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
    onThemeModeChanged: (SharedThemeMode) -> Unit,
    onMaterialLevelChanged: (NexioMaterialLevel) -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 2,
        modifier = modifier.fillMaxSize(),
    ) { page ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val pageOffset = pagerState.pageOffsetFor(page)
                    val absOffset = pageOffset.absoluteValue.coerceIn(0f, 1f)
                    val s = 1f - absOffset * 0.06f
                    scaleX = s
                    scaleY = s
                    alpha = 1f - absOffset * 0.42f
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp),
            ) {
                when (page) {
                    0 -> ShowcaseScheduleAndLivePage(
                        auroraBackdrop = auroraBackdrop,
                        startScreen = startScreen,
                        courseCount = courseCount,
                        pagerOffsetProvider = { pagerState.pageOffsetFor(0) },
                        onStartScreenChanged = onStartScreenChanged,
                    )
                    1 -> ShowcaseCampusBentoDeckPage(
                        auroraBackdrop = auroraBackdrop,
                        pagerOffsetProvider = { pagerState.pageOffsetFor(1) },
                    )
                    else -> ShowcaseLiquidLensLabPage(
                        auroraBackdrop = auroraBackdrop,
                        themeMode = themeMode,
                        materialLevel = materialLevel,
                        pagerOffsetProvider = { pagerState.pageOffsetFor(2) },
                        onThemeModeChanged = onThemeModeChanged,
                        onMaterialLevelChanged = onMaterialLevelChanged,
                    )
                }
            }
        }
    }
}

private fun PagerState.pageOffsetFor(page: Int): Float =
    (currentPage - page) + currentPageOffsetFraction

/**
 * 第 1 幕 · 时光与实况（悬浮液态灵动岛 + 形态弹性切换课表舞台）。
 */
@Composable
private fun ShowcaseScheduleAndLivePage(
    auroraBackdrop: GlassBackdrop?,
    startScreen: SharedStartScreen,
    courseCount: Int,
    pagerOffsetProvider: () -> Float,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
) {
    val liveProgress = rememberSimulatedClassProgress()
    val displayCourses = SharedSamplePreviewCourses
    val firstCourse = displayCourses.first()
    val islandShape = remember { ContinuousRoundedRectangle(24.dp) }
    val cardShape = remember { ContinuousRoundedRectangle(24.dp) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // 悬浮发光灵动岛
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = pagerOffsetProvider() * -52f }
                .clip(islandShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF141824), Color(0xFF1C2336)),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f),
                            NexioTheme.colorScheme.primary.copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.12f),
                        ),
                    ),
                    shape = islandShape,
                )
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(ContinuousCapsule)
                            .background(Color(0xFF5AE4A8)),
                    )
                    NexioText(
                        text = firstCourse.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .background(NexioTheme.colorScheme.primary.copy(alpha = 0.30f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = "剩 ${(45 * (1f - liveProgress)).toInt().coerceAtLeast(1)} 分",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF9AC8FF),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.5.dp)
                    .clip(ContinuousCapsule)
                    .background(Color.White.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(liveProgress)
                        .fillMaxHeight()
                        .clip(ContinuousCapsule)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(NexioTheme.colorScheme.primary, Color(0xFF4BE8B0)),
                            ),
                        ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = "${firstCourse.timeLabel} · ${firstCourse.position}",
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (courseCount > 0) {
                    NexioText(
                        text = "已同步 $courseCount 门课程",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF5AE4A8),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 液态玻璃课表形态预览舞台
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = pagerOffsetProvider() * -24f }
                .onboardingLiquidGlass(
                    backdrop = auroraBackdrop,
                    shape = cardShape,
                    borderAlpha = 0.46f,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = "默认启动主页",
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                NexioText(
                    text = if (startScreen == SharedStartScreen.COURSE_SCHEDULE) "全景周课表" else "聚焦今日时间轴",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = NexioTheme.colorScheme.primary,
                )
            }

            NexioSegmentedControl(
                options = listOf(
                    NexioSegmentedOption(label = "周课表"),
                    NexioSegmentedOption(label = "今日"),
                ),
                selectedIndex = if (startScreen == SharedStartScreen.COURSE_SCHEDULE) 0 else 1,
                onSelect = { index ->
                    onStartScreenChanged(
                        if (index == 0) SharedStartScreen.COURSE_SCHEDULE else SharedStartScreen.TODAY_SCHEDULE,
                    )
                },
                style = NexioSegmentedStyle.COMPACT,
                trackColor = NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
            )

            AnimatedContent(
                targetState = startScreen,
                transitionSpec = {
                    (fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.8f))) togetherWith
                        (fadeOut(tween(160)) + scaleOut(targetScale = 0.96f))
                },
                label = "liquidScheduleMorph",
            ) { screenMode ->
                if (screenMode == SharedStartScreen.TODAY_SCHEDULE) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        displayCourses.forEachIndexed { idx, course ->
                            val accent = SharedShowcaseCoursePalette[idx % SharedShowcaseCoursePalette.size]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ContinuousRoundedRectangle(14.dp))
                                    .background(NexioTheme.colorScheme.surface.copy(alpha = if (NexioTheme.isDark) 0.42f else 0.65f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .height(30.dp)
                                        .clip(ContinuousCapsule)
                                        .background(accent),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    NexioText(
                                        text = course.name,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NexioTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    NexioText(
                                        text = "${course.timeLabel} · ${course.position}",
                                        fontSize = 11.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    MiniWeekGridPreview()
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        ShowcasePageHeadline(
            title = "时光与实况，一眼洞悉",
            subtitle = "周视图全景排布与今日时间轴弹性切换，重要课程与考试准时直达",
        )

        Spacer(modifier = Modifier.height(106.dp))
    }
}

@Composable
private fun MiniWeekGridPreview() {
    val days = listOf("一", "二", "三", "四", "五")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(126.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        days.forEachIndexed { dayIndex, dayLabel ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NexioText(
                    text = dayLabel,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (dayIndex == 0) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                val topBlock = (dayIndex % 2 == 0)
                val bottomBlock = (dayIndex != 2)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .background(
                            if (topBlock) {
                                SharedShowcaseCoursePalette[dayIndex % SharedShowcaseCoursePalette.size].copy(alpha = 0.28f)
                            } else {
                                NexioTheme.colorScheme.surface.copy(alpha = 0.30f)
                            },
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(10.dp))
                        .background(
                            if (bottomBlock) {
                                SharedShowcaseCoursePalette[(dayIndex + 1) % SharedShowcaseCoursePalette.size].copy(alpha = 0.24f)
                            } else {
                                NexioTheme.colorScheme.surface.copy(alpha = 0.30f)
                            },
                        ),
                )
            }
        }
    }
}

/**
 * 第 2 幕 · 校园 Bento · 3D 扇形叠层液态玻璃卡组。
 * 点击任意卡片，选中卡以弹簧 3D 旋转跃升至正中央 C 位聚焦，其余卡片退后形成立体扇形景深。
 */
@Composable
private fun ShowcaseCampusBentoDeckPage(
    auroraBackdrop: GlassBackdrop?,
    pagerOffsetProvider: () -> Float,
) {
    var activeIndex by remember { mutableIntStateOf(0) }
    val active = BentoShowcaseDeck[activeIndex]
    val capsuleShape = remember { ContinuousRoundedRectangle(22.dp) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // 3D 扇形叠层液态玻璃卡组舞台
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp)
                .graphicsLayer { translationX = pagerOffsetProvider() * -36f },
            contentAlignment = Alignment.Center,
        ) {
            BentoShowcaseDeck.forEachIndexed { index, card ->
                val rel = ((index - activeIndex + BentoShowcaseDeck.size + 1) % BentoShowcaseDeck.size) - 1
                // rel in -1, 0, 1, 2 -> 0 is C-position, -1 left fan, 1 right fan, 2 back card
                val targetTx = when (rel) {
                    0 -> 0f
                    -1 -> -92f
                    1 -> 92f
                    else -> 0f
                }
                val targetTy = when (rel) {
                    0 -> 0f
                    -1, 1 -> 22f
                    else -> -18f
                }
                val targetRot = when (rel) {
                    0 -> 0f
                    -1 -> -8.5f
                    1 -> 8.5f
                    else -> 0f
                }
                val targetScale = when (rel) {
                    0 -> 1.04f
                    -1, 1 -> 0.86f
                    else -> 0.78f
                }
                val targetAlpha = when (rel) {
                    0 -> 1f
                    -1, 1 -> 0.84f
                    else -> 0.56f
                }
                val zOrder = when (rel) {
                    0 -> 4f
                    -1, 1 -> 2f
                    else -> 1f
                }

                val tx by animateFloatAsState(targetTx, spring(dampingRatio = 0.72f, stiffness = 280f), label = "deckTx$index")
                val ty by animateFloatAsState(targetTy, spring(dampingRatio = 0.72f, stiffness = 280f), label = "deckTy$index")
                val rot by animateFloatAsState(targetRot, spring(dampingRatio = 0.72f, stiffness = 280f), label = "deckRot$index")
                val sc by animateFloatAsState(targetScale, spring(dampingRatio = 0.72f, stiffness = 280f), label = "deckSc$index")
                val al by animateFloatAsState(targetAlpha, tween(240), label = "deckAl$index")

                val deckShape = remember { ContinuousRoundedRectangle(24.dp) }
                Box(
                    modifier = Modifier
                        .zIndex(zOrder)
                        .width(220.dp)
                        .height(176.dp)
                        .graphicsLayer {
                            translationX = tx.dp.toPx()
                            translationY = ty.dp.toPx()
                            rotationZ = rot
                            scaleX = sc
                            scaleY = sc
                            alpha = al
                        }
                        .onboardingLiquidGlass(
                            backdrop = auroraBackdrop,
                            shape = deckShape,
                            tintColor = if (rel == 0) {
                                card.accent.copy(alpha = if (NexioTheme.isDark) 0.24f else 0.14f)
                            } else {
                                Color.Unspecified
                            },
                            borderAlpha = if (rel == 0) 0.65f else 0.32f,
                        )
                        .pressSpringClickable(
                            pressedScale = 0.95f,
                            hapticOnClick = true,
                            onClick = { activeIndex = index },
                        )
                        .padding(18.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousCapsule)
                                    .background(card.accent.copy(alpha = 0.22f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                NexioText(
                                    text = card.badge,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = card.accent,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(ContinuousCapsule)
                                    .background(card.accent),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            NexioText(
                                text = card.metric,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = card.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = NexioTheme.colorScheme.onSurface,
                            )
                            NexioText(
                                text = card.subtitle,
                                fontSize = 11.5.sp,
                                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
        }

        // 快速点选切换指示点 + 液态详情胶囊
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BentoShowcaseDeck.forEachIndexed { idx, item ->
                val selected = idx == activeIndex
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .background(
                            if (selected) item.accent.copy(alpha = 0.22f)
                            else NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
                        )
                        .pressSpringClickable(pressedScale = 0.92f, onClick = { activeIndex = idx })
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    NexioText(
                        text = item.badge,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) item.accent else NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onboardingLiquidGlass(
                    backdrop = auroraBackdrop,
                    shape = capsuleShape,
                    borderAlpha = 0.42f,
                )
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(ContinuousCapsule)
                        .background(active.accent),
                )
                NexioText(
                    text = "${active.title} · 校外自动接通校园 VPN",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
            }
            AnimatedContent(
                targetState = active.detail,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
                label = "bentoDeckDetail",
            ) { text ->
                NexioText(
                    text = text,
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    lineHeight = 18.sp,
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        ShowcasePageHeadline(
            title = "全域校园，形变直达",
            subtitle = "轻触卡片感受 3D 景深聚焦，主界面服务页支持原生 Bento 形变转场",
        )

        Spacer(modifier = Modifier.height(106.dp))
    }
}

/**
 * 第 3 幕 · SoftGlass 液态折射实验室（全场最高潮）：
 * - 独立高对比度光学棱镜画布（`labBackdrop`）绘制流动光带 + 几何光球 + 清晰参考排版；
 * - 上方悬浮一块 **可由鼠标 / 手指自由拖动的真实 SoftGlass 液态光学透镜**，拖动时肉眼直接看见实时折射畸变；
 * - 下方实时切换外观模式与 4 档玻璃材质（默认液态 Liquid）。
 */
@Composable
private fun ShowcaseLiquidLensLabPage(
    auroraBackdrop: GlassBackdrop?,
    themeMode: SharedThemeMode,
    materialLevel: NexioMaterialLevel,
    pagerOffsetProvider: () -> Float,
    onThemeModeChanged: (SharedThemeMode) -> Unit,
    onMaterialLevelChanged: (NexioMaterialLevel) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val isDark = NexioTheme.isDark
    val labBackdrop = rememberLayerBackdrop()
    val prismShape = remember { ContinuousRoundedRectangle(24.dp) }
    val controlShape = remember { ContinuousRoundedRectangle(22.dp) }
    val lensShape = remember { ContinuousCapsule }

    var labWidthPx by remember { mutableFloatStateOf(0f) }
    var labHeightPx by remember { mutableFloatStateOf(0f) }
    var userDragged by remember { mutableStateOf(false) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val infinite = rememberInfiniteTransition(label = "liquidLensLabLoop")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "labWavePhase",
    )

    val density = LocalDensity.current
    val lensWidthPx = with(density) { 172.dp.toPx() }
    val lensHeightPx = with(density) { 68.dp.toPx() }

    val idleX = if (!userDragged) cos(wavePhase.toDouble()).toFloat() * with(density) { 46.dp.toPx() } else dragOffsetX
    val idleY = if (!userDragged) sin(wavePhase.toDouble() * 2.0).toFloat() * with(density) { 18.dp.toPx() } else dragOffsetY

    val materialCaption = when (materialLevel) {
        NexioMaterialLevel.Liquid -> "液态玻璃 · 真实光学边缘折射与高光流溢"
        NexioMaterialLevel.Frosted -> "晶透磨砂 · 温润雾面与高光层次"
        NexioMaterialLevel.Soft -> "柔雾均衡 · 细腻毛玻璃与清晰对比度"
        NexioMaterialLevel.None -> "纯净无模糊 · 零渲染开销与极致省电"
    }

    val wavePath = remember { Path() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // 1. 高对比度棱镜光场 + 可拖动真实 SoftGlass 液态放大镜透镜
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .graphicsLayer { translationX = pagerOffsetProvider() * -40f }
                .clip(prismShape)
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = if (isDark) 0.20f else 0.65f),
                    shape = prismShape,
                )
                .onSizeChanged { size ->
                    labWidthPx = size.width.toFloat()
                    labHeightPx = size.height.toFloat()
                },
            contentAlignment = Alignment.Center,
        ) {
            // 被透镜实时采样的底层光学画布
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (NexioMaterial.isNone()) Modifier
                        else Modifier.layerBackdrop(
                            backdrop = labBackdrop,
                            recordKey = (
                                (wavePhase * 12f).toInt().toLong() * 100L +
                                    materialLevel.ordinal * 10L +
                                    if (isDark) 1L else 0L
                                ),
                        ),
                    )
                    .background(if (isDark) Color(0xFF0E1320) else Color(0xFFEEF4FF)),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height

                    // 高饱和度几何光球（让折射畸变肉眼立即可见）
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF2B7FFF).copy(alpha = 0.92f), Color.Transparent),
                            center = Offset(w * 0.22f, h * 0.34f),
                            radius = h * 0.62f,
                        ),
                        radius = h * 0.62f,
                        center = Offset(w * 0.22f, h * 0.34f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFEC4899).copy(alpha = 0.85f), Color.Transparent),
                            center = Offset(w * 0.78f, h * 0.64f),
                            radius = h * 0.58f,
                        ),
                        radius = h * 0.58f,
                        center = Offset(w * 0.78f, h * 0.64f),
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF10B981).copy(alpha = 0.85f), Color.Transparent),
                            center = Offset(w * 0.52f, h * 0.22f),
                            radius = h * 0.50f,
                        ),
                        radius = h * 0.50f,
                        center = Offset(w * 0.52f, h * 0.22f),
                    )

                    // 锐利光学参考斜纹与流动正弦波，便于直观观察玻璃边缘弯曲
                    val step = 22.dp.toPx()
                    var x = -h
                    val lineColor = if (isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF1E3A8A).copy(alpha = 0.12f)
                    while (x < w + h) {
                        drawLine(
                            color = lineColor,
                            start = Offset(x, 0f),
                            end = Offset(x + h * 0.65f, h),
                            strokeWidth = 1.2.dp.toPx(),
                        )
                        x += step
                    }

                    wavePath.reset()
                    for (i in 0..32) {
                        val t = i / 32f
                        val px = t * w
                        val py = h * 0.5f + sin(t * 2.0 * PI + wavePhase).toFloat() * h * 0.26f
                        if (i == 0) wavePath.moveTo(px, py) else wavePath.lineTo(px, py)
                    }
                    drawPath(
                        path = wavePath,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF60A5FA), Color(0xFFF472B6), Color(0xFF34D399)),
                        ),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                    )
                }

                // 底层参考文字：透镜滑过文字时可以看到真实折射变形
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NexioText(
                        text = "SOFTGLASS · LIQUID",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF0F172A).copy(alpha = 0.86f),
                    )
                    NexioText(
                        text = "拖动悬浮透镜，观察光线实时折射",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDark) Color.White.copy(alpha = 0.65f) else Color(0xFF334155).copy(alpha = 0.78f),
                    )
                }
            }

            // 前景：可自由拖动的真实 SoftGlass 液态透镜
            Box(
                modifier = Modifier
                    .offset { IntOffset(idleX.roundToInt(), idleY.roundToInt()) }
                    .size(width = 172.dp, height = 68.dp)
                    .onboardingLiquidGlass(
                        backdrop = labBackdrop,
                        shape = lensShape,
                        tintColor = if (materialLevel == NexioMaterialLevel.None) {
                            NexioTheme.colorScheme.surface.copy(alpha = 0.95f)
                        } else {
                            Color.White.copy(alpha = if (isDark) 0.08f else 0.16f)
                        },
                        borderAlpha = 0.72f,
                        blurScale = 0.75f,
                    )
                    .pointerInput(labWidthPx, labHeightPx) {
                        detectDragGestures(
                            onDragStart = {
                                if (!userDragged) {
                                    dragOffsetX = idleX
                                    dragOffsetY = idleY
                                    userDragged = true
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val maxX = ((labWidthPx - lensWidthPx) * 0.5f).coerceAtLeast(0f)
                                val maxY = ((labHeightPx - lensHeightPx) * 0.5f).coerceAtLeast(0f)
                                dragOffsetX = (dragOffsetX + dragAmount.x).coerceIn(-maxX, maxX)
                                dragOffsetY = (dragOffsetY + dragAmount.y).coerceIn(-maxY, maxY)
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NexioText(
                        text = "✦ ${materialLevel.name}",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    NexioText(
                        text = if (userDragged) "实时光学折射中" else "按住拖动体验",
                        fontSize = 10.5.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. 液态玻璃材质与外观实时控制台
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = pagerOffsetProvider() * -18f }
                .onboardingLiquidGlass(
                    backdrop = auroraBackdrop,
                    shape = controlShape,
                    borderAlpha = 0.44f,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                NexioText(
                    text = "外观模式",
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                val themeModes = listOf(
                    SharedThemeMode.FOLLOW_SYSTEM to "跟随系统",
                    SharedThemeMode.LIGHT to "浅色",
                    SharedThemeMode.DARK to "深色",
                )
                NexioSegmentedControl(
                    options = themeModes.map { NexioSegmentedOption(label = it.second) },
                    selectedIndex = themeModes.indexOfFirst { it.first == themeMode }.coerceAtLeast(0),
                    onSelect = { idx -> onThemeModeChanged(themeModes[idx].first) },
                    style = NexioSegmentedStyle.COMPACT,
                    trackColor = NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = "玻璃材质层级",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = materialCaption,
                        fontSize = 10.5.sp,
                        color = primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val levels = listOf(
                    NexioMaterialLevel.Liquid to "液态",
                    NexioMaterialLevel.Frosted to "磨砂",
                    NexioMaterialLevel.Soft to "柔雾",
                    NexioMaterialLevel.None to "纯净",
                )
                NexioSegmentedControl(
                    options = levels.map { NexioSegmentedOption(label = it.second) },
                    selectedIndex = levels.indexOfFirst { it.first == materialLevel }.coerceAtLeast(0),
                    onSelect = { idx -> onMaterialLevelChanged(levels[idx].first) },
                    style = NexioSegmentedStyle.COMPACT,
                    trackColor = NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        ShowcasePageHeadline(
            title = "液态玻璃，随光呼吸",
            subtitle = "默认开启 Liquid 液态玻璃，拖动上方透镜即可实时感受光线折射与通透质感",
        )

        Spacer(modifier = Modifier.height(106.dp))
    }
}

@Composable
private fun ShowcasePageHeadline(
    title: String,
    subtitle: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        NexioText(
            text = title,
            style = NexioTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
            color = NexioTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        NexioText(
            text = subtitle,
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp,
        )
    }
}
