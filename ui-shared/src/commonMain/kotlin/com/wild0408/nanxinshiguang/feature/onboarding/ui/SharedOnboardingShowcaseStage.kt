package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.feature.settings.ui.SharedStartScreen
import kotlin.math.absoluteValue

/**
 * 共享展示页使用的示例课程（共享端引导不依赖真实教务同步数据）。
 */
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

/**
 * 阶段 2 · 活体功能介绍（2 页 HorizontalPager，沿用 Android Showcase 视觉语言）。
 *
 * 第 1 页展示「课表与实况」并支持直接切换默认启动主页（周课表 / 今日）；
 * 第 2 页展示校内一站式 Bento 功能矩阵。
 * 所有翻页视差、景深缩放均在 `graphicsLayer` 期读取 `pagerState`，组合期零逐帧重组。
 */
@Composable
internal fun SharedOnboardingShowcaseStage(
    pagerState: PagerState,
    startScreen: SharedStartScreen,
    onStartScreenChanged: (SharedStartScreen) -> Unit,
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
                    val s = 1f - absOffset * 0.05f
                    scaleX = s
                    scaleY = s
                    alpha = 1f - absOffset * 0.35f
                },
        ) {
            when (page) {
                0 -> ShowcaseScheduleAndLivePage(
                    startScreen = startScreen,
                    pagerOffsetProvider = { pagerState.pageOffsetFor(0) },
                    onStartScreenChanged = onStartScreenChanged,
                )
                else -> ShowcaseCampusBentoPage(
                    pagerOffsetProvider = { pagerState.pageOffsetFor(1) },
                )
            }
        }
    }
}

/**
 * 计算某页相对当前停靠页的偏移距离（正负号仅用于视差方向，绝对值用于景深缩放）。
 */
private fun PagerState.pageOffsetFor(page: Int): Float =
    (currentPage - page) + currentPageOffsetFraction

/**
 * 介绍页 1 · 活体课表与实况提醒 + 默认启动主页选择。
 */
@Composable
private fun ShowcaseScheduleAndLivePage(
    startScreen: SharedStartScreen,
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
        Spacer(modifier = Modifier.height(10.dp))

        // 顶部拟真「超级岛」实况胶囊微件
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = pagerOffsetProvider() * -48f
                }
                .clip(islandShape)
                .background(if (NexioTheme.isDark) Color(0xFF1A1C22) else Color(0xFF16181D))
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
                            .clip(CircleShape)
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
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.primary.copy(alpha = 0.24f))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = "剩 ${(45 * (1f - liveProgress)).toInt().coerceAtLeast(1)} 分",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF8AB8FF),
                    )
                }
            }

            // 拟真上课进度条
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(liveProgress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(NexioTheme.colorScheme.primary),
                )
            }

            NexioText(
                text = "${firstCourse.timeLabel} · ${firstCourse.position}",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 中部活体微缩课表卡片（支持周/日视图预览切换 + 默认启动主页选择）
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = pagerOffsetProvider() * -20f
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    NexioText(
                        text = "课表视图预览",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    NexioText(
                        text = "启动 App 时默认展示的页面",
                        fontSize = 11.sp,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.78f),
                    )
                }

                // 交互选择默认首页：周课表 / 今日
                NexioSegmentedControl(
                    options = listOf(
                        NexioSegmentedOption(label = "周课表"),
                        NexioSegmentedOption(label = "今日"),
                    ),
                    selectedIndex = if (startScreen == SharedStartScreen.COURSE_SCHEDULE) 0 else 1,
                    onSelect = { index ->
                        onStartScreenChanged(
                            if (index == 0) {
                                SharedStartScreen.COURSE_SCHEDULE
                            } else {
                                SharedStartScreen.TODAY_SCHEDULE
                            },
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
                                            .clip(CircleShape)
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
                        // 紧凑周课表三列网格缩略预览
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            displayCourses.take(3).forEachIndexed { idx, course ->
                                val accent = SharedShowcaseCoursePalette[idx % SharedShowcaseCoursePalette.size]
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(106.dp)
                                        .clip(ContinuousRoundedRectangle(14.dp))
                                        .background(
                                            accent.copy(alpha = if (NexioTheme.isDark) 0.22f else 0.13f),
                                        )
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    NexioText(
                                        text = course.name,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (NexioTheme.isDark) Color.White else accent,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Column {
                                        NexioText(
                                            text = course.position,
                                            fontSize = 10.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        NexioText(
                                            text = course.timeLabel.substringAfter("· ").ifBlank { course.timeLabel },
                                            fontSize = 10.sp,
                                            color = NexioTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        NexioText(
            text = "课表与实况，一眼从容",
            style = NexioTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
            color = NexioTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        NexioText(
            text = "课前提醒、上课进度与每日课表一目了然；上方可随手设定偏好的默认首页，之后也能在设置中随时修改。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        )

        Spacer(modifier = Modifier.height(120.dp))
    }
}

/**
 * 介绍页 2 · 校内一站式 Bento 卡片矩阵（带视差与就绪微标）。
 */
@Composable
private fun ShowcaseCampusBentoPage(
    pagerOffsetProvider: () -> Float,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        translationX = pagerOffsetProvider() * -18f
                    },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BentoFeatureCard(
                    title = "教务与第二课堂",
                    subtitle = "课表、成绩、考试、空教室与 PU 二课一站统管",
                    statusTag = "学业教务",
                    highlighted = true,
                    heightDp = 154,
                )
                BentoFeatureCard(
                    title = "场馆、班车与图书",
                    subtitle = "球类场馆在线直约、实时校车、地图与馆藏借阅",
                    statusTag = "校园出行",
                    highlighted = false,
                    heightDp = 136,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        translationX = pagerOffsetProvider() * -42f
                    },
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BentoFeatureCard(
                    title = "一卡通与宿舍电费",
                    subtitle = "校园卡余额账单与充值、宿舍电费随时掌握",
                    statusTag = "校园资产",
                    highlighted = false,
                    heightDp = 136,
                )
                BentoFeatureCard(
                    title = "公告订阅与隧道",
                    subtitle = "分类关键词后台巡检推送，校外无感穿透校内服务",
                    statusTag = "智能路由",
                    highlighted = true,
                    heightDp = 154,
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        NexioText(
            text = "校内校外，一触即达",
            style = NexioTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
            color = NexioTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        NexioText(
            text = "一卡通、场馆、PU 二课、电费、公告与校内班车，都在同一处顺手完成。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        )

        Spacer(modifier = Modifier.height(120.dp))
    }
}

@Composable
private fun BentoFeatureCard(
    title: String,
    subtitle: String,
    statusTag: String,
    highlighted: Boolean,
    heightDp: Int,
) {
    val accent = if (highlighted) {
        NexioTheme.colorScheme.primary
    } else {
        NexioTheme.colorScheme.onSurfaceVariantSummary
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (highlighted) {
                            NexioTheme.colorScheme.primary.copy(alpha = 0.13f)
                        } else {
                            NexioTheme.colorScheme.surfaceContainer
                        },
                    )
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                NexioText(
                    text = statusTag,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = accent,
                    maxLines = 1,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NexioText(
                    text = title,
                    style = NexioTheme.textStyles.body1,
                    fontWeight = FontWeight.SemiBold,
                    color = NexioTheme.colorScheme.onSurface,
                )
                NexioText(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
