package com.wild0408.nanxinshiguang.feature.report.ui

import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Surface

/**
 * 鸿蒙原生（ohosArm64 / ohosX64）actual：与 `ui-shared/src/skikoMain` 同构，
 * 使用 Skiko `Surface.makeRasterN32Premul` 绘制 1080×1920 液态玻璃学期报告并编码 PNG。
 */
actual fun renderSemesterReportPng(
    report: SemesterReportSnapshot,
    darkTheme: Boolean,
): ByteArray? = runCatching<ByteArray?> {
    val width = 1080
    val height = 1920
    val surface = Surface.makeRasterN32Premul(width, height)
    val canvas = surface.canvas

    val regularTypeface = FontMgr.default.matchFamilyStyleCharacter(null, FontStyle.NORMAL, null, '南'.code)
    val boldTypeface = FontMgr.default.matchFamilyStyleCharacter(null, FontStyle.BOLD, null, '南'.code)
        ?: regularTypeface

    canvas.clear(if (darkTheme) 0xFF0A1228.toInt() else 0xFFEAF3FF.toInt())

    fun drawOrb(cx: Float, cy: Float, radius: Float, color: Int) {
        val p = Paint().apply {
            isAntiAlias = true
            this.color = color
            maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, radius * 0.48f)
        }
        canvas.drawCircle(cx, cy, radius * 0.65f, p)
    }
    if (darkTheme) {
        drawOrb(180f, 260f, 440f, 0x773A86FF)
        drawOrb(920f, 680f, 480f, 0x668B5CF6)
        drawOrb(260f, 1480f, 460f, 0x5506B6D4)
    } else {
        drawOrb(180f, 260f, 440f, 0x6660A5FA)
        drawOrb(920f, 680f, 480f, 0x55A78BFA)
        drawOrb(260f, 1480f, 460f, 0x5538BDF8)
    }

    val textPrimary = if (darkTheme) 0xFFF8FAFC.toInt() else 0xFF0F172A.toInt()
    val textSecondary = if (darkTheme) 0xFFB8C7E0.toInt() else 0xFF475569.toInt()
    val accentBlue = if (darkTheme) 0xFF73CAF8.toInt() else 0xFF1D7FE2.toInt()
    val glassFill = if (darkTheme) 0x26FFFFFF else 0xB8FFFFFF.toInt()
    val glassStroke = if (darkTheme) 0x4DFFFFFF else 0xE6FFFFFF.toInt()

    fun drawGlassCard(left: Float, top: Float, right: Float, bottom: Float, radius: Float = 44f) {
        val rrect = RRect.makeLTRB(left, top, right, bottom, radius)
        canvas.drawRRect(rrect, Paint().apply { isAntiAlias = true; color = glassFill })
        canvas.drawRRect(
            rrect,
            Paint().apply {
                isAntiAlias = true
                mode = PaintMode.STROKE
                strokeWidth = 2.5f
                color = glassStroke
            },
        )
    }

    fun drawText(text: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false, centered: Boolean = false) {
        val font = Font(if (bold) boldTypeface else regularTypeface, size)
        val paint = Paint().apply { isAntiAlias = true; this.color = color }
        val drawX = if (centered) x - font.measureTextWidth(text) / 2f else x
        canvas.drawString(text, drawX, y, font, paint)
    }

    drawText("南信拾光 · 学期报告", 72f, 142f, 34f, accentBlue, bold = true)
    drawText(report.semesterName, 72f, 222f, 56f, textPrimary, bold = true)
    val identity = buildString {
        append(report.studentName)
        if (report.studentId.isNotBlank()) append("  ·  ").append(report.studentId)
    }
    drawText(identity, 72f, 282f, 30f, textSecondary)

    drawGlassCard(64f, 336f, 1016f, 606f, 48f)
    canvas.drawRRect(
        RRect.makeLTRB(108f, 380f, 358f, 434f, 27f),
        Paint().apply { isAntiAlias = true; color = (accentBlue and 0x00FFFFFF) or 0x33000000 },
    )
    drawText("本学期校园画像", 136f, 417f, 26f, accentBlue, bold = true)
    drawText(report.personaTitle, 108f, 514f, 62f, textPrimary, bold = true)
    drawText(report.personaSubtitle, 108f, 568f, 28f, textSecondary)

    val cards = listOf(
        Triple("修读课程", "${report.totalUniqueCourses} 门", "总计 ${report.totalSemesterSessions} 节课时"),
        Triple("早八出勤", "${report.earlyMorningCount} 次", if (report.weekendSessionCount > 0) "周末加练 ${report.weekendSessionCount} 次" else "周末无课，惬意满分"),
        Triple("最常去教学楼", report.topBuilding ?: "暂无记录", if (report.topBuildingVisits > 0) "累计打卡 ${report.topBuildingVisits} 次" else "导入课表后解锁"),
        Triple("最忙星期", report.busiestDayLabel, if (report.busiestDaySessions > 0) "累计排课 ${report.busiestDaySessions} 次" else "日程均衡"),
    )
    val cardW = 460f
    val cardH = 224f
    cards.forEachIndexed { idx, (label, value, sub) ->
        val col = idx % 2
        val row = idx / 2
        val left = 64f + col * (cardW + 32f)
        val top = 642f + row * (cardH + 28f)
        drawGlassCard(left, top, left + cardW, top + cardH, 40f)
        drawText(label, left + 36f, top + 62f, 28f, textSecondary)
        drawText(value, left + 36f, top + 138f, 52f, textPrimary, bold = true)
        drawText(sub, left + 36f, top + 188f, 24f, accentBlue)
    }

    drawGlassCard(64f, 1152f, 1016f, 1470f, 44f)
    drawText("一周课程密度分布", 108f, 1218f, 32f, textPrimary, bold = true)
    val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")
    val maxDay = (report.weeklyDayDistribution.maxOrNull() ?: 1).coerceAtLeast(1)
    val barBaseY = 1404f
    val maxBarH = 136f
    report.weeklyDayDistribution.take(7).forEachIndexed { i, count ->
        val cx = 158f + i * 126f
        val barH = if (count == 0) 14f else (count.toFloat() / maxDay * maxBarH).coerceAtLeast(22f)
        val isBusiest = report.busiestDayOfWeek == i + 1
        canvas.drawRRect(
            RRect.makeLTRB(cx - 26f, barBaseY - barH, cx + 26f, barBaseY, 16f),
            Paint().apply {
                isAntiAlias = true
                color = if (isBusiest) accentBlue else ((accentBlue and 0x00FFFFFF) or 0x55000000)
            },
        )
        if (count > 0) {
            drawText("$count", cx, barBaseY - barH - 12f, 22f, if (isBusiest) accentBlue else textSecondary, bold = isBusiest, centered = true)
        }
        drawText("周${dayNames[i]}", cx, 1442f, 24f, textSecondary, centered = true)
    }

    drawGlassCard(64f, 1506f, 1016f, 1770f, 44f)
    drawText("校园生活足迹", 108f, 1572f, 32f, textPrimary, bold = true)
    val lifeItems = buildList {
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
    if (lifeItems.isEmpty()) {
        drawText("使用一卡通、图书馆、7MA 骑行与成绩中心后，将自动点亮更多足迹", 108f, 1666f, 26f, textSecondary)
    } else {
        lifeItems.take(4).forEachIndexed { idx, (k, v) ->
            val col = idx % 2
            val row = idx / 2
            val x = 108f + col * 448f
            val y = 1636f + row * 72f
            drawText(k, x, y, 24f, textSecondary)
            drawText(v, x, y + 34f, 30f, textPrimary, bold = true)
        }
    }

    val dateSuffix = if (report.generatedDate.isNotBlank()) " · ${report.generatedDate}" else ""
    drawText("南信拾光 · 液态玻璃学期纪念卡$dateSuffix", width / 2f, 1858f, 24f, textSecondary, centered = true)

    surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG, 100)?.bytes
}.getOrNull()
