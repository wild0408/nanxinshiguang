package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textbutton.TextButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.layerBackdrop
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsModel
import com.wild0408.nanxinshiguang.feature.settings.data.AppThemeMode
import com.wild0408.nanxinshiguang.feature.settings.data.StartScreen
import com.wild0408.nanxinshiguang.feature.onboarding.data.OnboardingPreviewCourse
import com.wild0408.nanxinshiguang.feature.onboarding.data.OnboardingSyncModule
import com.wild0408.nanxinshiguang.feature.onboarding.data.OnboardingSyncSnapshot
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import kotlin.math.absoluteValue

private val SamplePreviewCourses = listOf(
    OnboardingPreviewCourse("高等数学 A", "明德楼 N101", "周一 · 第 1-2 节", "张老师"),
    OnboardingPreviewCourse("大气物理基础", "气象楼 302", "周一 · 第 3-4 节", "李老师"),
    OnboardingPreviewCourse("数据结构与算法", "计信楼 S205", "周二 · 第 6-7 节", "王老师"),
)

private val ShowcaseCoursePalette = listOf(
    Color(0xFF3482FF),
    Color(0xFF2E9E5B),
    Color(0xFFE68A1E),
)

/**
 * 阶段 3 · 活体功能介绍与 SoftGlass 质感实验室（3 页 HorizontalPager）。
 *
 * 所有翻页视差、景深缩放均在 `graphicsLayer` 期读取 `pagerState`，组合期零逐帧重组。
 */
@Composable
fun OnboardingShowcaseStage(
    pagerState: PagerState,
    settings: AppSettingsModel,
    syncSnapshot: OnboardingSyncSnapshot,
    onStartScreenChanged: (StartScreen) -> Unit,
    onMaterialLevelChanged: (NexioMaterialLevel) -> Unit,
    onThemeModeChanged: (AppThemeMode) -> Unit,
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
                    val pageOffset = pagerState.getOffsetDistanceInPages(page)
                    val absOffset = pageOffset.absoluteValue.coerceIn(0f, 1f)
                    val s = 1f - absOffset * 0.05f
                    scaleX = s
                    scaleY = s
                    alpha = 1f - absOffset * 0.35f
                },
        ) {
            when (page) {
                0 -> ShowcaseScheduleAndLivePage(
                    startScreen = settings.startScreen,
                    syncSnapshot = syncSnapshot,
                    pagerOffsetProvider = { pagerState.getOffsetDistanceInPages(0) },
                    onStartScreenChanged = onStartScreenChanged,
                )
                1 -> ShowcaseCampusBentoPage(
                    syncSnapshot = syncSnapshot,
                    pagerOffsetProvider = { pagerState.getOffsetDistanceInPages(1) },
                )
                else -> ShowcaseMaterialLabPage(
                    materialLevel = settings.materialLevel,
                    themeMode = settings.themeMode,
                    pagerOffsetProvider = { pagerState.getOffsetDistanceInPages(2) },
                    onMaterialLevelChanged = onMaterialLevelChanged,
                    onThemeModeChanged = onThemeModeChanged,
                )
            }
        }
    }
}

/**
 * 介绍页 1 · 活体课表与实况提醒（后台同步完后直接喂入真实课表！）。
 */
@Composable
private fun ShowcaseScheduleAndLivePage(
    startScreen: StartScreen,
    syncSnapshot: OnboardingSyncSnapshot,
    pagerOffsetProvider: () -> Float,
    onStartScreenChanged: (StartScreen) -> Unit,
) {
    val liveProgress = rememberSimulatedClassProgress()
    val displayCourses = if (syncSnapshot.previewCourses.isNotEmpty()) {
        syncSnapshot.previewCourses
    } else {
        SamplePreviewCourses
    }
    val isRealData = syncSnapshot.previewCourses.isNotEmpty()
    val firstCourse = displayCourses.first()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // 顶部拟真「超级岛」实况胶囊微件
        val islandShape = ContinuousRoundedRectangle(22.dp)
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

            // 拟真 Android 16+ ProgressStyle 进度条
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

        // 中部活体微缩课表卡片（支持真实课表无缝替换 + 周/日视图交互形变）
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NexioText(
                        text = if (isRealData) "已载入你的本学期课表" else "课表视图预览",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isRealData) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    // 交互切换默认首页：周课表 / 今日课表
                    Row(
                        modifier = Modifier
                            .clip(ContinuousRoundedRectangle(10.dp))
                            .background(NexioTheme.colorScheme.surfaceContainer)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        listOf(
                            StartScreen.COURSE_SCHEDULE to "周课表",
                            StartScreen.TODAY_SCHEDULE to "今日",
                        ).forEach { (mode, label) ->
                            val selected = startScreen == mode
                            val bg by animateColorAsState(
                                targetValue = if (selected) NexioTheme.colorScheme.primary else Color.Transparent,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "startScreenBg",
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "startScreenFg",
                            )
                            Box(
                                modifier = Modifier
                                    .clip(ContinuousRoundedRectangle(8.dp))
                                    .background(bg)
                                    .pressSpringClickable(
                                        pressedScale = 0.94f,
                                        hapticOnClick = true,
                                        onClick = { onStartScreenChanged(mode) },
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                NexioText(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = fg,
                                )
                            }
                        }
                    }
                }

                AnimatedContent(
                    targetState = startScreen to displayCourses,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                    },
                    label = "schedulePreviewMorph",
                ) { (screenMode, courses) ->
                    if (screenMode == StartScreen.TODAY_SCHEDULE) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            courses.take(3).forEachIndexed { idx, course ->
                                val accent = ShowcaseCoursePalette[idx % ShowcaseCoursePalette.size]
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
                            courses.take(3).forEachIndexed { idx, course ->
                                val accent = ShowcaseCoursePalette[idx % ShowcaseCoursePalette.size]
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(106.dp)
                                        .clip(ContinuousRoundedRectangle(14.dp))
                                        .background(accent.copy(alpha = if (NexioTheme.isDark) 0.22f else 0.13f))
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
        )
        Spacer(modifier = Modifier.height(8.dp))
        NexioText(
            text = "课前准时提醒，上课实时上岛显示进度，下课自动归位；上方可顺手设定你偏好的默认首页。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        Spacer(modifier = Modifier.height(126.dp))
    }
}

/**
 * 介绍页 2 · 校内一站式 Bento 卡片矩阵（带视差与实时就绪微标）。
 */
@Composable
private fun ShowcaseCampusBentoPage(
    syncSnapshot: OnboardingSyncSnapshot,
    pagerOffsetProvider: () -> Float,
) {
    val modules = syncSnapshot.syncedModules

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
                    statusTag = if (OnboardingSyncModule.SCHEDULE in modules) {
                        if (syncSnapshot.courseCount > 0) "已导入 ${syncSnapshot.courseCount} 门" else "已同步"
                    } else {
                        "学业教务"
                    },
                    highlighted = OnboardingSyncModule.SCHEDULE in modules,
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
                    subtitle = "校园卡余额账单与原生充值、宿舍电费桌面微件",
                    statusTag = syncSnapshot.cardBalanceText?.let { "余额 $it" }
                        ?: if (OnboardingSyncModule.CAMPUS_CARD in modules) "一卡通已就绪" else "校园资产",
                    highlighted = OnboardingSyncModule.CAMPUS_CARD in modules,
                    heightDp = 136,
                )
                BentoFeatureCard(
                    title = "公告订阅与隧道",
                    subtitle = "分类关键词后台巡检推送，校外无感穿透校内服务",
                    statusTag = if (OnboardingSyncModule.BULLETIN in modules) "公告已就绪" else "智能路由",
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
        )
        Spacer(modifier = Modifier.height(8.dp))
        NexioText(
            text = "一卡通充值、场馆直约、PU 二课、电费、公告与校内班车，都在同一处顺手完成。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        Spacer(modifier = Modifier.height(126.dp))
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
    val accent = if (highlighted) NexioTheme.colorScheme.primary else NexioTheme.colorScheme.onSurfaceVariantSummary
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
                        if (highlighted) NexioTheme.colorScheme.primary.copy(alpha = 0.13f)
                        else NexioTheme.colorScheme.surfaceContainer,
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

/**
 * 介绍页 3 · SoftGlass 实时质感实验室（现场拨动玻璃档位与深浅色，全页实时响应）。
 */
@Composable
private fun ShowcaseMaterialLabPage(
    materialLevel: NexioMaterialLevel,
    themeMode: AppThemeMode,
    pagerOffsetProvider: () -> Float,
    onMaterialLevelChanged: (NexioMaterialLevel) -> Unit,
    onThemeModeChanged: (AppThemeMode) -> Unit,
) {
    val labPreviewBackdrop = rememberLayerBackdrop()
    val labSurface = NexioTheme.colorScheme.surfaceContainerHigh
    val labShape = ContinuousRoundedRectangle(22.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // 实时 SoftGlass 光学折射预览窗口（严格遵循 layerBackdrop -> background 顺序，玻璃按钮位于兄弟层）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .graphicsLayer {
                    translationX = pagerOffsetProvider() * -24f
                }
                .clip(labShape)
                .border(
                    width = 0.8.dp,
                    color = NexioTheme.colorScheme.outline.copy(alpha = 0.18f),
                    shape = labShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            // 底层被采样色块网格
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (NexioMaterial.isNone()) Modifier
                        else Modifier.layerBackdrop(
                            backdrop = labPreviewBackdrop,
                            recordKey = (materialLevel.ordinal * 31 + if (NexioTheme.isDark) 1 else 0).toLong(),
                        ),
                    )
                    .background(labSurface)
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val blocks = listOf(
                        Color(0xFF3482FF) to "高数 A",
                        Color(0xFF2E9E5B) to "物理实验",
                        Color(0xFFE68A1E) to "程序设计",
                    )
                    blocks.forEach { (color, text) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(ContinuousRoundedRectangle(14.dp))
                                .background(color.copy(alpha = if (NexioTheme.isDark) 0.42f else 0.28f))
                                .padding(10.dp),
                            contentAlignment = Alignment.BottomStart,
                        ) {
                            NexioText(
                                text = text,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (NexioTheme.isDark) Color.White else color,
                            )
                        }
                    }
                }
            }

            // 上层真实 SoftGlass 玻璃胶囊（直接消费 labPreviewBackdrop，无采样环）
            TextButton(
                text = when (materialLevel) {
                    NexioMaterialLevel.Soft -> "柔光玻璃 · SoftGlass"
                    NexioMaterialLevel.Liquid -> "液态玻璃 · 光学折射"
                    NexioMaterialLevel.Frosted -> "磨砂玻璃 · 柔和雾面"
                    NexioMaterialLevel.None -> "纯净无材质 · 极致流畅"
                },
                onClick = {
                    val next = NexioMaterialLevel.entries[(materialLevel.ordinal + 1) % NexioMaterialLevel.entries.size]
                    onMaterialLevelChanged(next)
                },
                backdrop = labPreviewBackdrop,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 质感档位与深浅模式实时切换卡片
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NexioText(
                        text = "玻璃材质档位",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    SegmentedPillRow(
                        items = listOf(
                            NexioMaterialLevel.Soft to "柔光",
                            NexioMaterialLevel.Liquid to "液态",
                            NexioMaterialLevel.Frosted to "磨砂",
                            NexioMaterialLevel.None to "纯净",
                        ),
                        selected = materialLevel,
                        onSelect = onMaterialLevelChanged,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NexioText(
                        text = "界面外观",
                        style = NexioTheme.textStyles.footnote1,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    SegmentedPillRow(
                        items = listOf(
                            AppThemeMode.FOLLOW_SYSTEM to "跟随系统",
                            AppThemeMode.LIGHT to "浅色",
                            AppThemeMode.DARK to "深色",
                        ),
                        selected = themeMode,
                        onSelect = onThemeModeChanged,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        NexioText(
            text = "选你喜欢的质感",
            style = NexioTheme.textStyles.title2,
            fontWeight = FontWeight.Bold,
            color = NexioTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        NexioText(
            text = "实时预览 SoftGlass 液态玻璃与深浅主题，一切已就绪，点击下方启程进入拾光。",
            style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(horizontal = 8.dp),
        )

        Spacer(modifier = Modifier.height(126.dp))
    }
}

@Composable
private fun <T> SegmentedPillRow(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(13.dp))
            .background(NexioTheme.colorScheme.surfaceContainer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { (value, label) ->
            val isSelected = value == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) NexioTheme.colorScheme.primary else Color.Transparent,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "segBg",
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) NexioTheme.colorScheme.onPrimary else NexioTheme.colorScheme.onSurfaceVariantSummary,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "segFg",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(ContinuousRoundedRectangle(10.dp))
                    .background(bg)
                    .pressSpringClickable(
                        pressedScale = 0.95f,
                        hapticOnClick = true,
                        onClick = { onSelect(value) },
                    )
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}
