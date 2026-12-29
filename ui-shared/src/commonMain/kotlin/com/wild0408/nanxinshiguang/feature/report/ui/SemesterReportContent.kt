package com.wild0408.nanxinshiguang.feature.report.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot

@Composable
fun SemesterReportContent(
    report: SemesterReportSnapshot,
    exporting: Boolean,
    onExportPng: (darkTheme: Boolean) -> Unit,
    onBack: () -> Unit,
    initialDarkPoster: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    var darkPoster by remember { mutableStateOf(initialDarkPoster) }

    DocumentPageScaffold(
        title = "本学期校园报告",
        onBack = onBack,
    ) { contentPadding, scrollBehavior, _ ->
        AdaptiveContentContainer {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "theme_switcher") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = "液态玻璃海报风格",
                            style = NexioTheme.textStyles.body2,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Row(
                            modifier = Modifier
                                .clip(ContinuousCapsule)
                                .background(NexioTheme.colorScheme.surfaceContainerHigh)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            PosterThemePill(
                                label = "深空极光",
                                selected = darkPoster,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    darkPoster = true
                                },
                            )
                            PosterThemePill(
                                label = "冰晶浅蓝",
                                selected = !darkPoster,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    darkPoster = false
                                },
                            )
                        }
                    }
                }

                item(key = "poster_preview") {
                    SemesterReportPosterCard(
                        report = report,
                        darkTheme = darkPoster,
                    )
                }

                item(key = "export_action") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        NexioTextButton(
                            text = if (exporting) "正在生成高清长图..." else "保存液态玻璃长图 (1080×1920)",
                            primary = true,
                            enabled = !exporting,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onExportPng(darkPoster)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        NexioText(
                            text = "所有数据仅在本地汇总渲染，可直接分享至 QQ 空间或朋友圈。",
                            fontSize = 12.sp,
                            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosterThemePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) NexioTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(220),
        label = "posterThemePillBg",
    )
    Box(
        modifier = Modifier
            .clip(ContinuousCapsule)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        NexioText(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else NexioTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun SemesterReportPosterCard(
    report: SemesterReportSnapshot,
    darkTheme: Boolean,
) {
    val bgColors = if (darkTheme) {
        listOf(Color(0xFF0A1228), Color(0xFF132245), Color(0xFF091020))
    } else {
        listOf(Color(0xFFEAF3FF), Color(0xFFF3EEFF), Color(0xFFE6F7FF))
    }
    val textPrimary = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondary = if (darkTheme) Color(0xFFB8C7E0) else Color(0xFF475569)
    val accent = if (darkTheme) Color(0xFF73CAF8) else Color(0xFF1D7FE2)
    val glassFill = if (darkTheme) Color(0x26FFFFFF) else Color(0xB8FFFFFF)
    val glassStroke = if (darkTheme) Color(0x4DFFFFFF) else Color(0xE6FFFFFF)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(28.dp))
            .background(Brush.linearGradient(bgColors))
            .border(1.dp, glassStroke, ContinuousRoundedRectangle(28.dp)),
    ) {
        // 液态极光背景光晕球
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (darkTheme) Color(0x553A86FF) else Color(0x4460A5FA),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.16f, size.height * 0.12f),
                    radius = size.width * 0.55f,
                ),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.16f, size.height * 0.12f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (darkTheme) Color(0x448B5CF6) else Color(0x38A78BFA),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.38f),
                    radius = size.width * 0.58f,
                ),
                radius = size.width * 0.58f,
                center = Offset(size.width * 0.88f, size.height * 0.38f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (darkTheme) Color(0x3806B6D4) else Color(0x3338BDF8),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.24f, size.height * 0.82f),
                    radius = size.width * 0.54f,
                ),
                radius = size.width * 0.54f,
                center = Offset(size.width * 0.24f, size.height * 0.82f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 顶部品牌与身份
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NexioText(
                    text = "南信拾光 · 学期报告",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                )
                NexioText(
                    text = report.semesterName,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                )
                val identity = buildString {
                    append(report.studentName)
                    if (report.studentId.isNotBlank()) append("  ·  ").append(report.studentId)
                }
                NexioText(
                    text = identity,
                    fontSize = 13.sp,
                    color = textSecondary,
                )
            }

            // 校园画像主卡
            GlassPanel(fill = glassFill, stroke = glassStroke) {
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .background(accent.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    NexioText(
                        text = "本学期校园画像",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
                NexioText(
                    text = report.personaTitle,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                )
                NexioText(
                    text = report.personaSubtitle,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = textSecondary,
                )
            }

            // 2x2 核心课表统计网格
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ReportMetricGlassCard(
                    label = "修读课程",
                    value = "${report.totalUniqueCourses} 门",
                    sub = "共 ${report.totalSemesterSessions} 节课时",
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    accent = accent,
                    fill = glassFill,
                    stroke = glassStroke,
                    modifier = Modifier.weight(1f),
                )
                ReportMetricGlassCard(
                    label = "早八出勤",
                    value = "${report.earlyMorningCount} 次",
                    sub = if (report.weekendSessionCount > 0) "周末加练 ${report.weekendSessionCount} 次" else "周末无课",
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    accent = accent,
                    fill = glassFill,
                    stroke = glassStroke,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ReportMetricGlassCard(
                    label = "最常去教学楼",
                    value = report.topBuilding ?: "暂无记录",
                    sub = if (report.topBuildingVisits > 0) "累计打卡 ${report.topBuildingVisits} 次" else "导入课表后解锁",
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    accent = accent,
                    fill = glassFill,
                    stroke = glassStroke,
                    modifier = Modifier.weight(1f),
                )
                ReportMetricGlassCard(
                    label = "最忙星期",
                    value = report.busiestDayLabel,
                    sub = if (report.busiestDaySessions > 0) "累计排课 ${report.busiestDaySessions} 次" else "日程均衡",
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    accent = accent,
                    fill = glassFill,
                    stroke = glassStroke,
                    modifier = Modifier.weight(1f),
                )
            }

            // 一周课程密度柱状图
            GlassPanel(fill = glassFill, stroke = glassStroke) {
                NexioText(
                    text = "一周课程密度分布",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")
                val maxDay = (report.weeklyDayDistribution.maxOrNull() ?: 1).coerceAtLeast(1)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    report.weeklyDayDistribution.take(7).forEachIndexed { idx, count ->
                        val isBusiest = report.busiestDayOfWeek == idx + 1
                        val ratio = if (count == 0) 0.1f else (count.toFloat() / maxDay).coerceIn(0.18f, 1f)
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            if (count > 0) {
                                NexioText(
                                    text = "$count",
                                    style = TextStyle(
                                        fontSize = 10.sp,
                                        fontWeight = if (isBusiest) FontWeight.Bold else FontWeight.Normal,
                                        fontFeatureSettings = TabularNumberFontFeature,
                                    ),
                                    color = if (isBusiest) accent else textSecondary,
                                )
                                Spacer(Modifier.height(3.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height((60f * ratio).dp)
                                    .clip(ContinuousRoundedRectangle(6.dp))
                                    .background(if (isBusiest) accent else accent.copy(alpha = 0.36f)),
                            )
                            Spacer(Modifier.height(5.dp))
                            NexioText(
                                text = "周${dayNames[idx]}",
                                fontSize = 11.sp,
                                color = textSecondary,
                            )
                        }
                    }
                }
            }

            // 校园生活足迹卡
            val lifeItems = remember(report) {
                buildList {
                    report.campusCardMonthExpenseYuan?.let { add("本月一卡通消费" to "¥${formatDecimal(it, 1)}") }
                        ?: report.campusCardBalanceYuan?.let { add("一卡通当前余额" to "¥${formatDecimal(it, 2)}") }
                    report.libraryCurrentLoans?.let { loans ->
                        val hist = report.libraryHistoryCount
                        val desc = if (hist != null && hist > 0) "在借 $loans 本 · 累计 $hist 本" else "当前在借 $loans 本"
                        add("图书馆借阅" to desc)
                    }
                    report.sevenMaRideCount?.let { rides ->
                        val km = report.sevenMaTotalKm?.let { " · ${formatDecimal(it, 1)} km" }.orEmpty()
                        add("7MA 校园骑行" to "$rides 次$km")
                    }
                    report.gpa?.let { gpa ->
                        add("平均学分绩点" to formatDecimal(gpa, 2))
                    }
                }
            }
            GlassPanel(fill = glassFill, stroke = glassStroke) {
                NexioText(
                    text = "校园生活足迹",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary,
                )
                if (lifeItems.isEmpty()) {
                    NexioText(
                        text = "浏览一卡通、图书馆、7MA 骑行与成绩中心后，将自动点亮更多校园足迹。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = textSecondary,
                    )
                } else {
                    lifeItems.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            rowItems.forEach { (k, v) ->
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    NexioText(text = k, fontSize = 11.sp, color = textSecondary)
                                    NexioText(
                                        text = v,
                                        style = TextStyle(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = TabularNumberFontFeature,
                                        ),
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // 底部水印
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val dateSuffix = if (report.generatedDate.isNotBlank()) " · ${report.generatedDate}" else ""
                NexioText(
                    text = "南信拾光 · 液态玻璃学期纪念卡$dateSuffix",
                    fontSize = 11.sp,
                    color = textSecondary.copy(alpha = 0.8f),
                )
            }
        }
    }
}

@Composable
private fun GlassPanel(
    fill: Color,
    stroke: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(20.dp))
            .background(fill)
            .border(1.dp, stroke, ContinuousRoundedRectangle(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun ReportMetricGlassCard(
    label: String,
    value: String,
    sub: String,
    textPrimary: Color,
    textSecondary: Color,
    accent: Color,
    fill: Color,
    stroke: Color,
    modifier: Modifier = Modifier,
) {
    GlassPanel(fill = fill, stroke = stroke, modifier = modifier) {
        NexioText(text = label, fontSize = 12.sp, color = textSecondary)
        NexioText(
            text = value,
            style = TextStyle(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        NexioText(
            text = sub,
            fontSize = 11.sp,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
