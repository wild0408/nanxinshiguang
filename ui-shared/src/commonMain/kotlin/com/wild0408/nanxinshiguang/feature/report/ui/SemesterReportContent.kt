package com.wild0408.nanxinshiguang.feature.report.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.DocumentPageScaffold
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedControl
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedOption
import com.wild0408.nanxinshiguang.core.ui.components.NexioSegmentedStyle
import com.wild0408.nanxinshiguang.core.ui.components.NexioSwitchPreference
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot

/**
 * 基于正统 NexioUI 组件体系构建的「学期报告」页面：
 * - 页面骨架、玻璃顶栏、分段滑块、开关与按钮均采用 NexioUI 原生组件；
 * - 海报画布采用纯色瑞士杂志风（零渐变、零大段文字、零财务/绩点等敏感信息）。
 */
@Composable
fun SemesterReportContent(
    report: SemesterReportSnapshot,
    exporting: Boolean,
    onExportPng: (darkTheme: Boolean, hidePersonalInfo: Boolean) -> Unit,
    onBack: () -> Unit,
    initialDarkPoster: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    var darkPoster by remember { mutableStateOf(initialDarkPoster) }
    var hidePersonalInfo by remember { mutableStateOf(false) }
    var selectedDayIndex by remember(report.busiestDayOfWeek) {
        mutableStateOf((report.busiestDayOfWeek ?: 1) - 1)
    }

    val themeOptions = remember {
        listOf(
            NexioSegmentedOption(label = "曜石黑"),
            NexioSegmentedOption(label = "宣纸白"),
        )
    }

    DocumentPageScaffold(
        title = "学期报告",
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. NexioUI 原生控制区（可拖动分段滑块 + 原生隐私开关）
                item(key = "controls") {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                            ) {
                                NexioSegmentedControl(
                                    options = themeOptions,
                                    selectedIndex = if (darkPoster) 0 else 1,
                                    onSelect = { idx -> darkPoster = (idx == 0) },
                                    style = NexioSegmentedStyle.COMPACT,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            NexioSwitchPreference(
                                checked = hidePersonalInfo,
                                onCheckedChange = { hidePersonalInfo = it },
                                title = "隐藏个人信息",
                            )
                        }
                    }
                }

                // 2. 纯色瑞士杂志风长海报预览（与导出 1080×1920 PNG 100% 同构）
                item(key = "poster_preview") {
                    EditorialReportPoster(
                        report = report,
                        darkPoster = darkPoster,
                        hidePersonalInfo = hidePersonalInfo,
                        selectedDayIndex = selectedDayIndex,
                        onSelectDay = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedDayIndex = idx
                        },
                    )
                }

                // 3. NexioUI 主操作按钮
                item(key = "export_button") {
                    NexioTextButton(
                        text = if (exporting) "正在生成..." else "保存高清长图",
                        primary = true,
                        enabled = !exporting,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onExportPng(darkPoster, hidePersonalInfo)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorialReportPoster(
    report: SemesterReportSnapshot,
    darkPoster: Boolean,
    hidePersonalInfo: Boolean,
    selectedDayIndex: Int,
    onSelectDay: (Int) -> Unit,
) {
    val posterBg by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF0B0C0E) else Color(0xFFF4F4F0),
        animationSpec = tween(240),
        label = "posterBg",
    )
    val tileBg by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF14161B) else Color(0xFFFFFFFF),
        animationSpec = tween(240),
        label = "posterTileBg",
    )
    val tileAltBg by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF1B1E26) else Color(0xFFECECE6),
        animationSpec = tween(240),
        label = "posterTileAltBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF262A34) else Color(0xFFDFDFD7),
        animationSpec = tween(240),
        label = "posterBorder",
    )
    val textPrimary by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFFF6F7F9) else Color(0xFF101216),
        animationSpec = tween(240),
        label = "posterTextPrimary",
    )
    val textMuted by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF7C8494) else Color(0xFF6B7280),
        animationSpec = tween(240),
        label = "posterTextMuted",
    )
    val accent by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF38BDF8) else Color(0xFF0E6CE0),
        animationSpec = tween(240),
        label = "posterAccent",
    )
    val accentOn by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF07131D) else Color(0xFFFFFFFF),
        animationSpec = tween(240),
        label = "posterAccentOn",
    )
    val barInactive by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF262B36) else Color(0xFFE2E2DA),
        animationSpec = tween(240),
        label = "posterBarInactive",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(26.dp))
            .background(posterBg)
            .border(1.dp, borderColor, ContinuousRoundedRectangle(26.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 刊头
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = "NUIST · TERM REPORT",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                color = textMuted,
            )
            AnimatedContent(
                targetState = hidePersonalInfo,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "posterIdentity",
            ) { hidden ->
                val identity = if (hidden) {
                    "NUISTer"
                } else {
                    buildString {
                        append(report.studentName)
                        if (report.studentId.isNotBlank()) append(" · ").append(report.studentId)
                    }
                }
                NexioText(
                    text = identity,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(borderColor),
        )
        NexioText(
            text = report.semesterName,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary,
        )

        // Hero 主数字卡
        PosterTile(bg = tileBg, border = borderColor, radius = 22.dp) {
            Box(
                modifier = Modifier
                    .clip(ContinuousCapsule)
                    .background(accent)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                NexioText(
                    text = report.personaTag,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentOn,
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NexioText(
                    text = report.totalSemesterSessions.toString(),
                    style = TextStyle(
                        fontSize = 62.sp,
                        lineHeight = 64.sp,
                        fontWeight = FontWeight.Black,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = textPrimary,
                )
                NexioText(
                    text = "课时",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = textMuted,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            NexioText(
                text = "TOTAL SESSIONS",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = textMuted,
            )
        }

        // 2x2 Bento 精密数据块
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PosterMetricTile(
                label = "早八出勤",
                value = "${report.earlyMorningCount}",
                unit = "次",
                bg = tileBg,
                border = borderColor,
                textPrimary = textPrimary,
                textMuted = textMuted,
                accent = accent,
                modifier = Modifier.weight(1f),
            )
            PosterMetricTile(
                label = "修读课程",
                value = "${report.totalUniqueCourses}",
                unit = "门",
                bg = tileBg,
                border = borderColor,
                textPrimary = textPrimary,
                textMuted = textMuted,
                accent = accent,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PosterMetricTile(
                label = "常驻教学楼",
                value = report.topBuilding ?: "--",
                unit = if (report.topBuildingVisits > 0) "${report.topBuildingVisits}次" else "",
                bg = tileBg,
                border = borderColor,
                textPrimary = textPrimary,
                textMuted = textMuted,
                accent = accent,
                compactValue = (report.topBuilding?.length ?: 0) >= 4,
                modifier = Modifier.weight(1f),
            )
            PosterMetricTile(
                label = "最忙星期",
                value = report.busiestDayLabel,
                unit = if (report.busiestDaySessions > 0) "${report.busiestDaySessions}节" else "",
                bg = tileBg,
                border = borderColor,
                textPrimary = textPrimary,
                textMuted = textMuted,
                accent = accent,
                modifier = Modifier.weight(1f),
            )
        }

        // 7 天节奏柱图（可点选切换高亮）
        val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
        val maxDay = (report.weeklyDayDistribution.maxOrNull() ?: 1).coerceAtLeast(1)
        PosterTile(bg = tileBg, border = borderColor, radius = 22.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = "周节奏分布",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary,
                )
                val activeCount = report.weeklyDayDistribution.getOrNull(selectedDayIndex) ?: 0
                val activeDayLabel = dayLabels.getOrNull(selectedDayIndex) ?: "一"
                NexioText(
                    text = "周$activeDayLabel · ${activeCount} 节",
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = TabularNumberFontFeature,
                    ),
                    color = accent,
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                report.weeklyDayDistribution.take(7).forEachIndexed { idx, count ->
                    val isSelected = selectedDayIndex == idx
                    val targetH = if (count == 0) 10.dp else (72f * (count.toFloat() / maxDay)).coerceAtLeast(18f).dp
                    val animatedH by animateDpAsState(
                        targetValue = targetH,
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
                        label = "barH_$idx",
                    )
                    val barColor by animateColorAsState(
                        targetValue = if (isSelected) accent else barInactive,
                        animationSpec = tween(200),
                        label = "barColor_$idx",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(ContinuousRoundedRectangle(10.dp))
                            .clickable { onSelectDay(idx) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        if (count > 0) {
                            NexioText(
                                text = "$count",
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontFeatureSettings = TabularNumberFontFeature,
                                ),
                                color = if (isSelected) accent else textMuted,
                            )
                            Spacer(Modifier.height(3.dp))
                        }
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(animatedH)
                                .clip(ContinuousRoundedRectangle(6.dp))
                                .background(barColor),
                        )
                        Spacer(Modifier.height(5.dp))
                        NexioText(
                            text = dayLabels[idx],
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) textPrimary else textMuted,
                        )
                    }
                }
            }
        }

        // 可选非敏感足迹印章
        val badges = buildList {
            if (report.weekendSessionCount > 0) add("周末 ${report.weekendSessionCount} 次")
            report.libraryLoansCount?.let { add("借阅 $it 本") }
            report.sevenMaRideCount?.let { add("骑行 $it 次") }
        }
        if (badges.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                badges.take(3).forEach { label ->
                    Box(
                        modifier = Modifier
                            .clip(ContinuousCapsule)
                            .background(tileAltBg)
                            .border(1.dp, borderColor, ContinuousCapsule)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        NexioText(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                        )
                    }
                }
            }
        }

        // 页脚
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = "南信拾光",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
            )
            NexioText(
                text = report.generatedDate.ifBlank { "NUIST" },
                fontSize = 11.sp,
                color = textMuted,
            )
        }
    }
}

@Composable
private fun PosterTile(
    bg: Color,
    border: Color,
    radius: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(radius))
            .background(bg)
            .border(1.dp, border, ContinuousRoundedRectangle(radius))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        content()
    }
}

@Composable
private fun PosterMetricTile(
    label: String,
    value: String,
    unit: String,
    bg: Color,
    border: Color,
    textPrimary: Color,
    textMuted: Color,
    accent: Color,
    compactValue: Boolean = false,
    modifier: Modifier = Modifier,
) {
    PosterTile(bg = bg, border = border, radius = 20.dp, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = textMuted,
            )
            if (unit.isNotBlank()) {
                NexioText(
                    text = unit,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        NexioText(
            text = value,
            style = TextStyle(
                fontSize = if (compactValue) 22.sp else 32.sp,
                lineHeight = if (compactValue) 28.sp else 36.sp,
                fontWeight = FontWeight.Black,
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
