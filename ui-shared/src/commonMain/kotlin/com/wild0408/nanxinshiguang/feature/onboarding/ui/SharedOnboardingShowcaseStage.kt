package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedThemeMode
import kotlin.math.absoluteValue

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
    Color(0xFF2E9E5B),
    Color(0xFFE68A1E),
)

private data class BentoFeatureTile(
    val badge: String,
    val title: String,
    val subtitle: String,
    val detail: String,
    val accent: Color,
)

private val BentoShowcaseTiles = listOf(
    BentoFeatureTile("一卡通", "余额与消费", "充值 / 流水 / 挂失", "支持校园卡余额实时同步、消费流水统计与一键挂失限额", Color(0xFF3482FF)),
    BentoFeatureTile("出行", "地图与 7MA", "校车 / 单车 / 定位", "内置南信大校园地图、校车实时轨迹与 7MA 扫码骑行", Color(0xFF2E9E5B)),
    BentoFeatureTile("生活", "电费与场馆", "宿舍电费 / 预约", "一键查询宿舍剩余电量、预约体育场馆与跟踪取件码", Color(0xFFE68A1E)),
    BentoFeatureTile("教务", "成绩与公告", "学分 / 附件直览", "成绩绩点、双创劳动学分与校内公告附件应用内直览", Color(0xFF8B6CFF)),
)

internal const val SHARED_SHOWCASE_PAGE_COUNT = 3

/**
 * 阶段 2/3 · 活体交互功能展示（3 页 HorizontalPager，四端统一实现）：
 * - 第 1 页：课表与实时实况 + 默认启动主页切换（周课表 / 今日）
 * - 第 2 页：全域校园 Bento 卡片生态 + 交互触控高亮
 * - 第 3 页：SoftGlass 液态玻璃材质实验室（外观模式 + 玻璃通透度实时预览）
 */
@Composable
internal fun SharedOnboardingShowcaseStage(
    pagerState: PagerState,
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
                    val s = 1f - absOffset * 0.055f
                    scaleX = s
                    scaleY = s
                    alpha = 1f - absOffset * 0.38f
                },
        ) {
            when (page) {
                0 -> ShowcaseScheduleAndLivePage(
                    startScreen = startScreen,
                    courseCount = courseCount,
                    pagerOffsetProvider = { pagerState.pageOffsetFor(0) },
                    onStartScreenChanged = onStartScreenChanged,
                )
                1 -> ShowcaseCampusBentoPage(
                    pagerOffsetProvider = { pagerState.pageOffsetFor(1) },
                )
                else -> ShowcaseMaterialLabPage(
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

private fun PagerState.pageOffsetFor(page: Int): Float =
    (currentPage - page) + currentPageOffsetFraction

/**
 * 介绍页 1 · 活体课表与实况提醒 + 默认启动主页选择。
 */
@Composable
private fun ShowcaseScheduleAndLivePage(
    startScreen: SharedStartScreen,
    courseCount: Int,
    pagerOffsetProvider: () -> Float,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
) {
    val liveProgress = rememberSimulatedClassProgress()
    val displayCourses = SharedSamplePreviewCourses
    val firstCourse = displayCourses.first()
    val islandShape = remember { ContinuousRoundedRectangle(22.dp) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // 顶部拟真「超级岛」实况胶囊微件
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = pagerOffsetProvider() * -48f }
                .clip(islandShape)
                .background(if (NexioTheme.isDark) Color(0xFF1A1D24) else Color(0xFF15181F))
                .border(
                    width = 0.75.dp,
                    color = Color.White.copy(alpha = 0.14f),
                    shape = islandShape,
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(ContinuousCapsule)
                            .background(NexioTheme.colorScheme.primary),
                    )
                    NexioText(
                        text = firstCourse.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .background(NexioTheme.colorScheme.primary.copy(alpha = 0.26f))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = "剩 ${(45 * (1f - liveProgress)).toInt().coerceAtLeast(1)} 分",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF8EC0FF),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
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
                                colors = listOf(NexioTheme.colorScheme.primary, Color(0xFF5AE4A8)),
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
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (courseCount > 0) {
                    NexioText(
                        text = "已载入 $courseCount 门",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF5AE4A8),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 中部活体微缩课表卡片（支持周/日视图预览切换 + 默认启动主页选择）
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = pagerOffsetProvider() * -20f },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NexioText(
                    text = "选择你的默认启动主页",
                    style = NexioTheme.textStyles.footnote1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )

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
                    trackColor = NexioTheme.colorScheme.surfaceContainer,
                )

                AnimatedContent(
                    targetState = startScreen,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                    label = "sharedSchedulePreviewMorph",
                ) { screenMode ->
                    if (screenMode == SharedStartScreen.TODAY_SCHEDULE) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            displayCourses.take(3).forEachIndexed { idx, course ->
                                val accent = SharedShowcaseCoursePalette[idx % SharedShowcaseCoursePalette.size]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(ContinuousRoundedRectangle(12.dp))
                                        .background(NexioTheme.colorScheme.surfaceContainer)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(28.dp)
                                            .clip(ContinuousCapsule)
                                            .background(accent),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        NexioText(
                                            text = course.name,
                                            fontSize = 13.sp,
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
        }

        Spacer(modifier = Modifier.weight(1f))

        ShowcasePageHeadline(
            title = "课表与实况，一眼洞悉",
            subtitle = "周视图全景排布与今日时间轴自由切换，重要课程与考试准时提醒",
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
            .height(112.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        days.forEachIndexed { dayIndex, dayLabel ->
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                NexioText(
                    text = dayLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (dayIndex == 0) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
                val topBlock = (dayIndex % 2 == 0)
                val bottomBlock = (dayIndex != 2)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(9.dp))
                        .background(
                            if (topBlock) {
                                SharedShowcaseCoursePalette[dayIndex % SharedShowcaseCoursePalette.size].copy(alpha = 0.20f)
                            } else {
                                NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
                            },
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(ContinuousRoundedRectangle(9.dp))
                        .background(
                            if (bottomBlock) {
                                SharedShowcaseCoursePalette[(dayIndex + 1) % SharedShowcaseCoursePalette.size].copy(alpha = 0.18f)
                            } else {
                                NexioTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f)
                            },
                        ),
                )
            }
        }
    }
}

/**
 * 介绍页 2 · 全域校园 Bento 卡片生态（支持点击任意卡片弹性高亮查看详情）。
 */
@Composable
private fun ShowcaseCampusBentoPage(
    pagerOffsetProvider: () -> Float,
) {
    var selectedTile by remember { mutableIntStateOf(0) }
    val active = BentoShowcaseTiles[selectedTile]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // 2x2 交互式 Bento 矩阵
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = pagerOffsetProvider() * -32f },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (rowIndex in 0..1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for (colIndex in 0..1) {
                        val index = rowIndex * 2 + colIndex
                        val tile = BentoShowcaseTiles[index]
                        val isSelected = selectedTile == index
                        val borderColor by animateColorAsState(
                            targetValue = if (isSelected) tile.accent.copy(alpha = 0.65f) else Color.Transparent,
                            animationSpec = spring(stiffness = 380f),
                            label = "bentoBorder$index",
                        )
                        val tileScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.02f else 0.99f,
                            animationSpec = spring(dampingRatio = 0.68f, stiffness = 360f),
                            label = "bentoScale$index",
                        )
                        val shape = remember { ContinuousRoundedRectangle(20.dp) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(106.dp)
                                .graphicsLayer {
                                    scaleX = tileScale
                                    scaleY = tileScale
                                }
                                .clip(shape)
                                .background(
                                    if (isSelected) tile.accent.copy(alpha = if (NexioTheme.isDark) 0.18f else 0.11f)
                                    else NexioTheme.colorScheme.surfaceContainer,
                                )
                                .border(width = 1.2.dp, color = borderColor, shape = shape)
                                .pressSpringClickable(
                                    pressedScale = 0.95f,
                                    hapticOnClick = true,
                                    onClick = { selectedTile = index },
                                )
                                .padding(14.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(ContinuousCapsule)
                                        .background(tile.accent.copy(alpha = 0.18f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    NexioText(
                                        text = tile.badge,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tile.accent,
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    NexioText(
                                        text = tile.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NexioTheme.colorScheme.onSurface,
                                    )
                                    NexioText(
                                        text = tile.subtitle,
                                        fontSize = 11.sp,
                                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 底部通栏：校园自动 VPN 隧道 + 选中卡片动态说明
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(ContinuousCapsule)
                                .background(active.accent),
                        )
                        NexioText(
                            text = "${active.badge} · ${active.title}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NexioTheme.colorScheme.onSurface,
                        )
                    }
                    AnimatedContent(
                        targetState = active.detail,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "bentoDetailCaption",
                    ) { detailText ->
                        NexioText(
                            text = detailText,
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        ShowcasePageHeadline(
            title = "全域校园，卡片形变直达",
            subtitle = "轻触即可感受 Bento 形变转场，校外自动接通校园隧道，四端体验如一",
        )

        Spacer(modifier = Modifier.height(106.dp))
    }
}

/**
 * 介绍页 3 · SoftGlass 液态玻璃材质实验室（实时换肤与玻璃通透度调节）。
 */
@Composable
private fun ShowcaseMaterialLabPage(
    themeMode: SharedThemeMode,
    materialLevel: NexioMaterialLevel,
    pagerOffsetProvider: () -> Float,
    onThemeModeChanged: (SharedThemeMode) -> Unit,
    onMaterialLevelChanged: (NexioMaterialLevel) -> Unit,
) {
    val primary = NexioTheme.colorScheme.primary
    val isDark = NexioTheme.isDark
    val prismShape = remember { ContinuousRoundedRectangle(22.dp) }
    val glassPillShape = remember { ContinuousCapsule }

    val glassAlpha = when (materialLevel) {
        NexioMaterialLevel.Liquid -> if (isDark) 0.28f else 0.42f
        NexioMaterialLevel.Frosted -> if (isDark) 0.44f else 0.58f
        NexioMaterialLevel.Soft -> if (isDark) 0.58f else 0.74f
        NexioMaterialLevel.None -> 0.96f
    }
    val materialCaption = when (materialLevel) {
        NexioMaterialLevel.Liquid -> "极致通透 · 液态玻璃折射与高光流溢"
        NexioMaterialLevel.Frosted -> "晶透磨砂 · 温润雾面与高光层次"
        NexioMaterialLevel.Soft -> "柔雾均衡 · 细腻毛玻璃与清晰对比度"
        NexioMaterialLevel.None -> "纯净零模糊 · 极速省电与高对比度"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // 顶部光学折射实时预览盒
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
                .graphicsLayer { translationX = pagerOffsetProvider() * -38f }
                .clip(prismShape)
                .background(NexioTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.72f), Color.Transparent),
                        center = Offset(size.width * 0.24f, size.height * 0.35f),
                        radius = size.height * 0.85f,
                    ),
                    radius = size.height * 0.85f,
                    center = Offset(size.width * 0.24f, size.height * 0.35f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2ED58A).copy(alpha = 0.60f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.65f),
                        radius = size.height * 0.80f,
                    ),
                    radius = size.height * 0.80f,
                    center = Offset(size.width * 0.78f, size.height * 0.65f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF8B7CFF).copy(alpha = 0.45f), Color.Transparent),
                        center = Offset(size.width * 0.52f, size.height * 0.18f),
                        radius = size.height * 0.65f,
                    ),
                    radius = size.height * 0.65f,
                    center = Offset(size.width * 0.52f, size.height * 0.18f),
                )
            }

            // 悬浮玻璃样本胶囊
            Column(
                modifier = Modifier
                    .padding(horizontal = 18.dp)
                    .clip(glassPillShape)
                    .background(NexioTheme.colorScheme.surface.copy(alpha = glassAlpha))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (isDark) 0.26f else 0.72f),
                        shape = glassPillShape,
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NexioText(
                    text = "SoftGlass · ${materialLevel.name}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = materialCaption,
                    fontSize = 11.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 实时换肤与材质调节控制卡
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = pagerOffsetProvider() * -18f },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        trackColor = NexioTheme.colorScheme.surfaceContainer,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NexioText(
                        text = "玻璃材质层级",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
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
                        trackColor = NexioTheme.colorScheme.surfaceContainer,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        ShowcasePageHeadline(
            title = "液态玻璃，随光呼吸",
            subtitle = "所见即所得实时调节明暗与材质通透度，后续随时可在设置中微调",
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

