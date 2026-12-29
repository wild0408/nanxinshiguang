package com.wild0408.nanxinshiguang.feature.report.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Refresh
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.text.NexioText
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
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class ReportStage {
    READY,
    GENERATING,
    REVEALED,
}

/**
 * 基于正统 NexioUI 组件体系的「学期报告」三幕连续演出页面：
 * 1. READY（待命封面）：配置风格与隐私开关，点击「生成学期报告」触发演出；
 * 2. GENERATING（连续汇聚）：同一画布平滑展开，7 柱节律波浪共振 + 主数字冲刺滚数 + 单线进度推进；
 * 3. REVEALED（瀑布揭晓）：零跳切原地展开完整纯色瑞士杂志风长海报（零渐变、零大段文字、零敏感余额/GPA）。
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
    var stage by remember { mutableStateOf(ReportStage.READY) }
    var generationToken by remember { mutableIntStateOf(0) }
    var generationStep by remember { mutableIntStateOf(0) }
    var revealLayer by remember { mutableIntStateOf(0) }
    var selectedDayIndex by remember(report.busiestDayOfWeek) {
        mutableStateOf((report.busiestDayOfWeek ?: 1) - 1)
    }

    val synthesisProgress = remember { Animatable(0f) }
    val heroNumberAnim = remember { Animatable(0f) }
    val earlyNumberAnim = remember { Animatable(0f) }
    val courseNumberAnim = remember { Animatable(0f) }

    // 连续三幕状态编排（点击「生成学期报告」或顶栏「重播」时驱动）
    LaunchedEffect(generationToken) {
        if (generationToken == 0) return@LaunchedEffect
        stage = ReportStage.GENERATING
        generationStep = 0
        revealLayer = 0
        synthesisProgress.snapTo(0f)
        heroNumberAnim.snapTo(0f)
        earlyNumberAnim.snapTo(0f)
        courseNumberAnim.snapTo(0f)

        // 阶段 1：课表节律扫描
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        synthesisProgress.animateTo(0.36f, tween(380, easing = FastOutSlowInEasing))
        generationStep = 1

        // 阶段 2：早八与教学楼统计
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        synthesisProgress.animateTo(0.74f, tween(420, easing = FastOutSlowInEasing))
        generationStep = 2

        // 阶段 3：画像定格
        synthesisProgress.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

        // 无缝切入揭晓态并触发错峰瀑布入场 + 数字滚定
        stage = ReportStage.REVEALED
        revealLayer = 1
        delay(85)
        revealLayer = 2
        delay(85)
        revealLayer = 3
        delay(85)
        revealLayer = 4
    }

    // 揭晓态数字丝滑滚动定格
    LaunchedEffect(stage, report.totalSemesterSessions, report.earlyMorningCount, report.totalUniqueCourses) {
        if (stage == ReportStage.REVEALED) {
            heroNumberAnim.animateTo(
                targetValue = report.totalSemesterSessions.toFloat(),
                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            )
        }
    }
    LaunchedEffect(revealLayer, report.earlyMorningCount, report.totalUniqueCourses) {
        if (stage == ReportStage.REVEALED && revealLayer >= 2) {
            earlyNumberAnim.animateTo(
                targetValue = report.earlyMorningCount.toFloat(),
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            )
        }
    }
    LaunchedEffect(revealLayer, report.totalUniqueCourses) {
        if (stage == ReportStage.REVEALED && revealLayer >= 2) {
            courseNumberAnim.animateTo(
                targetValue = report.totalUniqueCourses.toFloat(),
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            )
        }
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
        endAction = if (stage == ReportStage.REVEALED) {
            { backdropAlpha, shadowAlpha, backdrop ->
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        generationToken += 1
                    },
                    backdrop = backdrop,
                    icon = NexioIcons.Refresh,
                    contentDescription = "重播生成动画",
                    backdropAlpha = backdropAlpha,
                    shadowAlpha = shadowAlpha,
                )
            }
        } else {
            null
        },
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
                // 1. NexioUI 原生控制区（全程实时可调，零打断）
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

                // 2. 连续演进的主海报舞台（Cover → Live Synthesis → Full Editorial Poster）
                item(key = "stage_poster") {
                    ContinuousEditorialStage(
                        stage = stage,
                        report = report,
                        darkPoster = darkPoster,
                        hidePersonalInfo = hidePersonalInfo,
                        synthesisProgress = synthesisProgress.value,
                        generationStep = generationStep,
                        revealLayer = revealLayer,
                        heroDisplayValue = heroNumberAnim.value.roundToInt(),
                        earlyDisplayValue = earlyNumberAnim.value.roundToInt(),
                        courseDisplayValue = courseNumberAnim.value.roundToInt(),
                        selectedDayIndex = selectedDayIndex,
                        onSelectDay = { idx ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedDayIndex = idx
                        },
                    )
                }

                // 3. NexioUI 连续主行动按钮（生成报告 → 生成中 → 保存高清长图）
                item(key = "primary_cta") {
                    val buttonText = when (stage) {
                        ReportStage.READY -> "生成学期报告"
                        ReportStage.GENERATING -> "正在生成..."
                        ReportStage.REVEALED -> if (exporting) "正在保存..." else "保存高清长图"
                    }
                    val buttonEnabled = when (stage) {
                        ReportStage.READY -> true
                        ReportStage.GENERATING -> false
                        ReportStage.REVEALED -> !exporting
                    }
                    NexioTextButton(
                        text = buttonText,
                        primary = true,
                        enabled = buttonEnabled,
                        onClick = {
                            when (stage) {
                                ReportStage.READY -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    generationToken += 1
                                }
                                ReportStage.GENERATING -> Unit
                                ReportStage.REVEALED -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onExportPng(darkPoster, hidePersonalInfo)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinuousEditorialStage(
    stage: ReportStage,
    report: SemesterReportSnapshot,
    darkPoster: Boolean,
    hidePersonalInfo: Boolean,
    synthesisProgress: Float,
    generationStep: Int,
    revealLayer: Int,
    heroDisplayValue: Int,
    earlyDisplayValue: Int,
    courseDisplayValue: Int,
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

    // 连续波浪相位（用于待命微呼吸 & 生成态高能共振）
    val infiniteTransition = rememberInfiniteTransition(label = "reportWave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (stage == ReportStage.GENERATING) 760 else 2400,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ContinuousRoundedRectangle(26.dp))
            .background(posterBg)
            .border(1.dp, borderColor, ContinuousRoundedRectangle(26.dp))
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessLow,
                ),
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 刊头（全三幕常驻锚点，零跳变）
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NexioText(
                text = report.semesterName,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = textPrimary,
            )
            AnimatedVisibility(
                visible = stage == ReportStage.GENERATING,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160)),
            ) {
                val stepText = when (generationStep) {
                    0 -> "课表节律"
                    1 -> "早八与楼栋"
                    else -> "画像定格"
                }
                Box(
                    modifier = Modifier
                        .clip(ContinuousCapsule)
                        .background(tileAltBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    NexioText(
                        text = stepText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
            }
        }

        // 第一幕 & 第二幕：连续演进封面/共振舞台（揭晓后平滑收起）
        AnimatedVisibility(
            visible = stage != ReportStage.REVEALED,
            enter = fadeIn(tween(240)) + expandVertically(spring(dampingRatio = 0.86f, stiffness = 320f)),
            exit = fadeOut(tween(200)) + shrinkVertically(spring(dampingRatio = 0.88f, stiffness = 360f)),
        ) {
            PosterTile(bg = tileBg, border = borderColor, radius = 22.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // 7 根连续律动柱条（待命轻微呼吸 → 生成态高能波浪共振）
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        for (i in 0 until 7) {
                            val wave = ((sin(wavePhase + i * 0.72f) + 1f) * 0.5f)
                            val targetH = if (stage == ReportStage.GENERATING) {
                                (22f + wave * 74f).dp
                            } else {
                                (18f + wave * 34f).dp
                            }
                            val barH by animateDpAsState(
                                targetValue = targetH,
                                animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
                                label = "stageWave_$i",
                            )
                            val activeWave = stage == ReportStage.GENERATING && wave > 0.62f
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(barH)
                                    .clip(ContinuousRoundedRectangle(6.dp))
                                    .background(if (activeWave || i == 3) accent else barInactive),
                            )
                        }
                    }

                    // 生成态主数字预冲刺 / 待命态年份极简标
                    if (stage == ReportStage.GENERATING) {
                        val previewNum = (report.totalSemesterSessions * synthesisProgress).roundToInt()
                        NexioText(
                            text = previewNum.toString(),
                            style = TextStyle(
                                fontSize = 54.sp,
                                lineHeight = 56.sp,
                                fontWeight = FontWeight.Black,
                                fontFeatureSettings = TabularNumberFontFeature,
                            ),
                            color = textPrimary,
                        )
                        // 纯色单线进度轨
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(ContinuousCapsule)
                                .background(barInactive),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(synthesisProgress.coerceIn(0.04f, 1f))
                                    .height(4.dp)
                                    .clip(ContinuousCapsule)
                                    .background(accent),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(ContinuousCapsule)
                                .background(tileAltBg)
                                .border(1.dp, borderColor, ContinuousCapsule)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            NexioText(
                                text = "READY",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.8.sp,
                                color = textMuted,
                            )
                        }
                    }
                }
            }
        }

        // 第三幕：错峰瀑布弹簧揭晓完整杂志长海报
        AnimatedVisibility(
            visible = stage == ReportStage.REVEALED && revealLayer >= 1,
            enter = fadeIn(tween(260)) + slideInVertically(
                initialOffsetY = { it / 6 },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
            ),
            exit = fadeOut(tween(150)),
        ) {
            val heroScale by animateFloatAsState(
                targetValue = if (revealLayer >= 1) 1f else 0.94f,
                animationSpec = spring(dampingRatio = 0.76f, stiffness = 340f),
                label = "heroScale",
            )
            PosterTile(
                bg = tileBg,
                border = borderColor,
                radius = 22.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = heroScale
                    scaleY = heroScale
                },
            ) {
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
                        text = heroDisplayValue.toString(),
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
        }

        AnimatedVisibility(
            visible = stage == ReportStage.REVEALED && revealLayer >= 2,
            enter = fadeIn(tween(260)) + slideInVertically(
                initialOffsetY = { it / 5 },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
            ),
            exit = fadeOut(tween(150)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PosterMetricTile(
                        label = "早八出勤",
                        value = "$earlyDisplayValue",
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
                        value = "$courseDisplayValue",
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
            }
        }

        AnimatedVisibility(
            visible = stage == ReportStage.REVEALED && revealLayer >= 3,
            enter = fadeIn(tween(260)) + slideInVertically(
                initialOffsetY = { it / 5 },
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
            ),
            exit = fadeOut(tween(150)),
        ) {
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
                            targetValue = if (revealLayer >= 3) targetH else 8.dp,
                            animationSpec = spring(dampingRatio = 0.74f, stiffness = 320f),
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
        }

        AnimatedVisibility(
            visible = stage == ReportStage.REVEALED && revealLayer >= 4,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(140)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
