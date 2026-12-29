package com.wild0408.nanxinshiguang.feature.report.ui

import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Surface

actual fun renderSemesterReportPng(
    report: SemesterReportSnapshot,
    darkTheme: Boolean,
    hidePersonalInfo: Boolean,
): ByteArray? = runCatching<ByteArray?> {
    val width = 1080
    val height = 1920
    val surface = Surface.makeRasterN32Premul(width, height)
    val canvas = surface.canvas

    val regularTypeface = FontMgr.default.matchFamilyStyleCharacter(null, FontStyle.NORMAL, null, '南'.code)
    val boldTypeface = FontMgr.default.matchFamilyStyleCharacter(null, FontStyle.BOLD, null, '南'.code)
        ?: regularTypeface

    // 纯色高反差基底（零渐变）
    val bgColor = if (darkTheme) 0xFF0B0C0E.toInt() else 0xFFF4F4F0.toInt()
    val cardColor = if (darkTheme) 0xFF14161B.toInt() else 0xFFFFFFFF.toInt()
    val cardAltColor = if (darkTheme) 0xFF1B1E26.toInt() else 0xFFECECE6.toInt()
    val borderColor = if (darkTheme) 0xFF262A34.toInt() else 0xFFDFDFD7.toInt()
    val textPrimary = if (darkTheme) 0xFFF6F7F9.toInt() else 0xFF101216.toInt()
    val textMuted = if (darkTheme) 0xFF7C8494.toInt() else 0xFF6B7280.toInt()
    val accentColor = if (darkTheme) 0xFF38BDF8.toInt() else 0xFF0E6CE0.toInt()
    val accentOnColor = if (darkTheme) 0xFF07131D.toInt() else 0xFFFFFFFF.toInt()
    val barInactive = if (darkTheme) 0xFF262B36.toInt() else 0xFFE2E2DA.toInt()

    canvas.clear(bgColor)

    fun drawCard(left: Float, top: Float, right: Float, bottom: Float, fill: Int = cardColor, radius: Float = 44f) {
        val rrect = RRect.makeLTRB(left, top, right, bottom, radius)
        canvas.drawRRect(rrect, Paint().apply { isAntiAlias = true; color = fill })
        canvas.drawRRect(
            rrect,
            Paint().apply {
                isAntiAlias = true
                mode = PaintMode.STROKE
                strokeWidth = 2f
                color = borderColor
            },
        )
    }

    fun makeFont(size: Float, bold: Boolean = false): Font = Font(if (bold) boldTypeface else regularTypeface, size)

    fun drawText(
        text: String,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        bold: Boolean = false,
        align: Int = 0, // 0=left, 1=center, 2=right
    ): Float {
        val font = makeFont(size, bold)
        val w = font.measureTextWidth(text)
        val drawX = when (align) {
            1 -> x - w / 2f
            2 -> x - w
            else -> x
        }
        canvas.drawString(text, drawX, y, font, Paint().apply { isAntiAlias = true; this.color = color })
        return w
    }

    val linePaint = Paint().apply { isAntiAlias = true; color = borderColor; strokeWidth = 2f }

    // 1. 刊头区
    drawText("NUIST · TERM REPORT", 72f, 132f, 26f, textMuted, bold = true)
    val identityText = if (hidePersonalInfo) {
        "NUISTer"
    } else {
        buildString {
            append(report.studentName)
            if (report.studentId.isNotBlank()) append(" · ").append(report.studentId)
        }
    }
    drawText(identityText, width - 72f, 132f, 26f, textPrimary, bold = true, align = 2)
    canvas.drawLine(72f, 168f, width - 72f, 168f, linePaint)
    drawText(report.semesterName, 72f, 242f, 44f, textPrimary, bold = true)

    // 2. 视觉焦点 Hero 大卡
    drawCard(64f, 296f, 1016f, 686f, fill = cardColor, radius = 48f)
    val badgeW = makeFont(28f, bold = true).measureTextWidth(report.personaTag) + 56f
    canvas.drawRRect(
        RRect.makeLTRB(112f, 344f, 112f + badgeW, 404f, 30f),
        Paint().apply { isAntiAlias = true; color = accentColor },
    )
    drawText(report.personaTag, 140f, 384f, 28f, accentOnColor, bold = true)

    val heroW = drawText(report.totalSemesterSessions.toString(), 106f, 594f, 176f, textPrimary, bold = true)
    drawText("课时", 122f + heroW, 590f, 42f, textMuted, bold = true)
    drawText("TOTAL SESSIONS", 112f, 642f, 24f, textMuted, bold = true)

    // 3. 2x2 Bento 精炼数字网格
    val gridItems = listOf(
        Triple("早八出勤", "${report.earlyMorningCount}", "次"),
        Triple("修读课程", "${report.totalUniqueCourses}", "门"),
        Triple("常驻教学楼", report.topBuilding ?: "--", if (report.topBuildingVisits > 0) "${report.topBuildingVisits}次" else ""),
        Triple("最忙星期", report.busiestDayLabel, if (report.busiestDaySessions > 0) "${report.busiestDaySessions}节" else ""),
    )
    val cardW = 460f
    val cardH = 264f
    gridItems.forEachIndexed { idx, (label, value, unit) ->
        val col = idx % 2
        val row = idx / 2
        val left = 64f + col * (cardW + 32f)
        val top = 720f + row * (cardH + 28f)
        drawCard(left, top, left + cardW, top + cardH, fill = cardColor, radius = 42f)
        drawText(label, left + 40f, top + 72f, 28f, textMuted, bold = true)
        if (unit.isNotBlank()) {
            drawText(unit, left + cardW - 40f, top + 72f, 26f, accentColor, bold = true, align = 2)
        }
        val valueSize = if (value.length >= 4) 56f else 84f
        drawText(value, left + 40f, top + 198f, valueSize, textPrimary, bold = true)
    }

    // 4. 一周 7 天节奏柱图卡
    drawCard(64f, 1308f, 1016f, 1684f, fill = cardColor, radius = 46f)
    drawText("周节奏分布", 112f, 1380f, 30f, textPrimary, bold = true)
    drawText("WEEKLY RHYTHM", width - 112f, 1380f, 22f, textMuted, bold = true, align = 2)

    val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val maxDay = (report.weeklyDayDistribution.maxOrNull() ?: 1).coerceAtLeast(1)
    val barBaseY = 1592f
    val maxBarH = 154f
    report.weeklyDayDistribution.take(7).forEachIndexed { i, count ->
        val cx = 160f + i * 126f
        val barH = if (count == 0) 16f else (count.toFloat() / maxDay * maxBarH).coerceAtLeast(28f)
        val isBusiest = report.busiestDayOfWeek == i + 1
        canvas.drawRRect(
            RRect.makeLTRB(cx - 30f, barBaseY - barH, cx + 30f, barBaseY, 16f),
            Paint().apply { isAntiAlias = true; color = if (isBusiest) accentColor else barInactive },
        )
        if (count > 0) {
            drawText("$count", cx, barBaseY - barH - 14f, 24f, if (isBusiest) accentColor else textMuted, bold = isBusiest, align = 1)
        }
        drawText(dayLabels[i], cx, 1640f, 26f, if (isBusiest) textPrimary else textMuted, bold = isBusiest, align = 1)
    }

    // 5. 可选极简足迹条
    val badges = buildList {
        if (report.weekendSessionCount > 0) add("周末 ${report.weekendSessionCount} 次")
        report.libraryLoansCount?.let { add("借阅 $it 本") }
        report.sevenMaRideCount?.let { add("骑行 $it 次") }
    }
    if (badges.isNotEmpty()) {
        var bx = 64f
        val by = 1718f
        badges.take(3).forEach { label ->
            val bw = makeFont(26f, bold = true).measureTextWidth(label) + 56f
            drawCard(bx, by, bx + bw, by + 68f, fill = cardAltColor, radius = 34f)
            drawText(label, bx + 28f, by + 44f, 26f, textPrimary, bold = true)
            bx += bw + 20f
        }
    }

    // 6. 极简页脚
    canvas.drawLine(72f, 1824f, width - 72f, 1824f, linePaint)
    drawText("南信拾光", 72f, 1872f, 26f, textPrimary, bold = true)
    drawText(report.generatedDate.ifBlank { "NUIST" }, width - 72f, 1872f, 24f, textMuted, align = 2)

    surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG, 100)?.bytes
}.getOrNull()
