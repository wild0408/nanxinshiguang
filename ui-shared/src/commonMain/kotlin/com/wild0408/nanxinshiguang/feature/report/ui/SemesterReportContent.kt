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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronBackward
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.AdaptiveContentContainer
import com.wild0408.nanxinshiguang.core.ui.components.TabularNumberFontFeature
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot

/**
 * 沉浸式瑞士网格 / 杂志风「本学期校园报告」页面（纯色零渐变、零大段文字、零敏感财务/绩点信息）。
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

    val canvasBg by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF0B0C0E) else Color(0xFFF4F4F0),
        animationSpec = tween(260),
        label = "reportCanvasBg",
    )
    val cardBg by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF14161B) else Color(0xFFFFFFFF),
        animationSpec = tween(260),
        label = "reportCardBg",
    )
    val cardAltBg by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF1B1E26) else Color(0xFFECECE6),
        animationSpec = tween(260),
        label = "reportCardAltBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF262A34) else Color(0xFFDFDFD7),
        animationSpec = tween(260),
        label = "reportBorder",
    )
    val textPrimary by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFFF6F7F9) else Color(0xFF101216),
        animationSpec = tween(260),
        label = "reportTextPrimary",
    )
    val textMuted by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF7C8494) else Color(0xFF6B7280),
        animationSpec = tween(260),
        label = "reportTextMuted",
    )
    val accent by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF38BDF8) else Color(0xFF0E6CE0),
        animationSpec = tween(260),
        label = "reportAccent",
    )
    val accentOn by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF07131D) else Color(0xFFFFFFFF),
        animationSpec = tween(260),
        label = "reportAccentOn",
    )
    val barInactive by animateColorAsState(
        targetValue = if (darkPoster) Color(0xFF262B36) else Color(0xFFE2E2DA),
        animationSpec = tween(260),
        label = "reportBarInactive",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg),
    ) {
        AdaptiveContentContainer {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 78.dp,
                    bottom = 112.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. 瑞士刊头栏
                item(key = "masthead") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(
                                text = "NUIST · TERM REPORT",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp,
                                color = textMuted,
                            )
                            AnimatedContent(
                                targetState = hidePersonalInfo,
                                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                                label = "identityMask",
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
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                        )
                    }
                }

                // 2. Hero 视觉焦点大卡（超大总课时数字 + 实心人格印章）
                item(key = "hero_block") {
                    EditorialCard(bg = cardBg, border = borderColor, radius = 24.dp) {
                        Box(
                            modifier = Modifier
                                .clip(ContinuousCapsule)
                                .background(accent)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            NexioText(
                                text = report.personaTag,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentOn,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NexioText(
                                text = report.totalSemesterSessions.toString(),
                                style = TextStyle(
                                    fontSize = 68.sp,
                                    lineHeight = 70.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFeatureSettings = TabularNumberFontFeature,
                                ),
                                color = textPrimary,
                            )
                            NexioText(
                                text = "课时",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = textMuted,
                                modifier = Modifier.padding(bottom = 10.dp),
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
                }

                // 3. 2x2 Bento 精密数据块
                item(key = "bento_row_1") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MetricTile(
                            label = "早八出勤",
                            value = "${report.earlyMorningCount}",
                            unit = "次",
                            bg = cardBg,
                            border = borderColor,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "修读课程",
                            value = "${report.totalUniqueCourses}",
                            unit = "门",
                            bg = cardBg,
                            border = borderColor,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item(key = "bento_row_2") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MetricTile(
                            label = "常驻教学楼",
                            value = report.topBuilding ?: "--",
                            unit = if (report.topBuildingVisits > 0) "${report.topBuildingVisits}次" else "",
                            bg = cardBg,
                            border = borderColor,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            accent = accent,
                            compactValue = (report.topBuilding?.length ?: 0) >= 4,
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "最忙星期",
                            value = report.busiestDayLabel,
                            unit = if (report.busiestDaySessions > 0) "${report.busiestDaySessions}节" else "",
                            bg = cardBg,
                            border = borderColor,
                            textPrimary = textPrimary,
                            textMuted = textMuted,
                            accent = accent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 4. 一周 7 日节奏柱图（支持点选任意一天查看）
                item(key = "weekly_rhythm") {
                    val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
                    val maxDay = (report.weeklyDayDistribution.maxOrNull() ?: 1).coerceAtLeast(1)
                    EditorialCard(bg = cardBg, border = borderColor, radius = 24.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NexioText(
                                text = "周节奏分布",
                                fontSize = 14.sp,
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
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(118.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            report.weeklyDayDistribution.take(7).forEachIndexed { idx, count ->
                                val isSelected = selectedDayIndex == idx
                                val targetH = if (count == 0) 10.dp else (78f * (count.toFloat() / maxDay)).coerceAtLeast(18f).dp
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
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedDayIndex = idx
                                        }
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom,
                                ) {
                                    if (count > 0) {
                                        NexioText(
                                            text = "$count",
                                            style = TextStyle(
                                                fontSize = 11.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontFeatureSettings = TabularNumberFontFeature,
                                            ),
                                            color = if (isSelected) accent else textMuted,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(22.dp)
                                            .height(animatedH)
                                            .clip(ContinuousRoundedRectangle(7.dp))
                                            .background(barColor),
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    NexioText(
                                        text = dayLabels[idx],
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) textPrimary else textMuted,
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. 可选非敏感足迹印章（无数据时不渲染）
                val badges = buildList {
                    if (report.weekendSessionCount > 0) add("周末 ${report.weekendSessionCount} 次")
                    report.libraryLoansCount?.let { add("借阅 $it 本") }
                    report.sevenMaRideCount?.let { add("骑行 $it 次") }
                }
                if (badges.isNotEmpty()) {
                    item(key = "footprint_badges") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            badges.take(3).forEach { label ->
                                Box(
                                    modifier = Modifier
                                        .clip(ContinuousCapsule)
                                        .background(cardAltBg)
                                        .border(1.dp, borderColor, ContinuousCapsule)
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    NexioText(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                // 6. 极简页脚
                item(key = "footer") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        NexioText(
                            text = "南信拾光",
                            fontSize = 12.sp,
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
        }

        // 顶部极简浮层控制栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(canvasBg.copy(alpha = 0.92f))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(ContinuousCapsule)
                    .background(cardBg)
                    .border(1.dp, borderColor, ContinuousCapsule)
                    .pressSpringClickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    imageVector = NexioIcons.ChevronBackward,
                    contentDescription = "返回",
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(textPrimary),
                    modifier = Modifier.size(18.dp),
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolbarPill(
                    label = if (darkPoster) "曜石黑" else "宣纸白",
                    active = false,
                    bg = cardBg,
                    activeBg = accent,
                    border = borderColor,
                    textColor = textPrimary,
                    activeTextColor = accentOn,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        darkPoster = !darkPoster
                    },
                )
                ToolbarPill(
                    label = if (hidePersonalInfo) "已隐藏信息" else "隐藏信息",
                    active = hidePersonalInfo,
                    bg = cardBg,
                    activeBg = accent,
                    border = borderColor,
                    textColor = textPrimary,
                    activeTextColor = accentOn,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        hidePersonalInfo = !hidePersonalInfo
                    },
                )
            }
        }

        // 底部悬浮操作 Dock
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(canvasBg.copy(alpha = 0.94f))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(ContinuousCapsule)
                    .background(if (exporting) cardAltBg else textPrimary)
                    .pressSpringClickable(
                        enabled = !exporting,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onExportPng(darkPoster, hidePersonalInfo)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = if (exporting) "正在生成..." else "保存高清长图",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (exporting) textMuted else canvasBg,
                )
            }
        }
    }
}

@Composable
private fun ToolbarPill(
    label: String,
    active: Boolean,
    bg: Color,
    activeBg: Color,
    border: Color,
    textColor: Color,
    activeTextColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(38.dp)
            .clip(ContinuousCapsule)
            .background(if (active) activeBg else bg)
            .border(1.dp, if (active) activeBg else border, ContinuousCapsule)
            .pressSpringClickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        NexioText(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) activeTextColor else textColor,
        )
    }
}

@Composable
private fun EditorialCard(
    bg: Color,
    border: Color,
    radius: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(radius))
            .background(bg)
            .border(1.dp, border, ContinuousRoundedRectangle(radius))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun MetricTile(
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
    EditorialCard(bg = bg, border = border, radius = 22.dp, modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = label,
                fontSize = 12.sp,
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
        Spacer(Modifier.height(6.dp))
        NexioText(
            text = value,
            style = TextStyle(
                fontSize = if (compactValue) 24.sp else 36.sp,
                lineHeight = if (compactValue) 30.sp else 40.sp,
                fontWeight = FontWeight.Black,
                fontFeatureSettings = TabularNumberFontFeature,
            ),
            color = textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
