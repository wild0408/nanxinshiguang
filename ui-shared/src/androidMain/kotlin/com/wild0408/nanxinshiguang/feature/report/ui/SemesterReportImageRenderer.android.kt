package com.wild0408.nanxinshiguang.feature.report.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot
import java.io.ByteArrayOutputStream

actual fun renderSemesterReportPng(
    report: SemesterReportSnapshot,
    darkTheme: Boolean,
    hidePersonalInfo: Boolean,
): ByteArray? = runCatching<ByteArray?> {
    val width = 1080
    val height = 1920
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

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

    canvas.drawColor(bgColor)

    fun drawCard(left: Float, top: Float, right: Float, bottom: Float, fill: Int = cardColor, radius: Float = 44f) {
        val rect = RectF(left, top, right, bottom)
        canvas.drawRoundRect(rect, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
        canvas.drawRoundRect(
            rect, radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = borderColor
            },
        )
    }

    fun paintText(size: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            textAlign = align
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    // 1. 刊头区
    canvas.drawText("NUIST · TERM REPORT", 72f, 132f, paintText(26f, textMuted, bold = true))
    val identityText = if (hidePersonalInfo) {
        "NUISTer"
    } else {
        buildString {
            append(report.studentName)
            if (report.studentId.isNotBlank()) append(" · ").append(report.studentId)
        }
    }
    canvas.drawText(identityText, width - 72f, 132f, paintText(26f, textPrimary, bold = true, align = Paint.Align.RIGHT))
    canvas.drawLine(72f, 168f, width - 72f, 168f, Paint().apply { color = borderColor; strokeWidth = 2f })

    canvas.drawText(report.semesterName, 72f, 242f, paintText(44f, textPrimary, bold = true))

    // 2. 视觉焦点 Hero 大卡（超大课时数 + 实心人格印章）
    drawCard(64f, 296f, 1016f, 686f, fill = cardColor, radius = 48f)
    val badgePaint = paintText(28f, accentOnColor, bold = true)
    val badgeW = badgePaint.measureText(report.personaTag) + 56f
    canvas.drawRoundRect(
        RectF(112f, 344f, 112f + badgeW, 404f),
        30f, 30f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor },
    )
    canvas.drawText(report.personaTag, 140f, 384f, badgePaint)

    val heroNumber = report.totalSemesterSessions.toString()
    val heroPaint = paintText(176f, textPrimary, bold = true)
    canvas.drawText(heroNumber, 106f, 594f, heroPaint)
    val heroNumW = heroPaint.measureText(heroNumber)
    canvas.drawText("课时", 122f + heroNumW, 590f, paintText(42f, textMuted, bold = true))
    canvas.drawText("TOTAL SESSIONS", 112f, 642f, paintText(24f, textMuted, bold = true))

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
        canvas.drawText(label, left + 40f, top + 72f, paintText(28f, textMuted, bold = true))
        if (unit.isNotBlank()) {
            canvas.drawText(unit, left + cardW - 40f, top + 72f, paintText(26f, accentColor, bold = true, align = Paint.Align.RIGHT))
        }
        val valueSize = if (value.length >= 4) 56f else 84f
        canvas.drawText(value, left + 40f, top + 198f, paintText(valueSize, textPrimary, bold = true))
    }

    // 4. 一周 7 天节奏柱图卡
    drawCard(64f, 1308f, 1016f, 1684f, fill = cardColor, radius = 46f)
    canvas.drawText("周节奏分布", 112f, 1380f, paintText(30f, textPrimary, bold = true))
    canvas.drawText("WEEKLY RHYTHM", width - 112f, 1380f, paintText(22f, textMuted, bold = true, align = Paint.Align.RIGHT))

    val dayLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val maxDay = (report.weeklyDayDistribution.maxOrNull() ?: 1).coerceAtLeast(1)
    val barBaseY = 1592f
    val maxBarH = 154f
    report.weeklyDayDistribution.take(7).forEachIndexed { i, count ->
        val cx = 160f + i * 126f
        val barH = if (count == 0) 16f else (count.toFloat() / maxDay * maxBarH).coerceAtLeast(28f)
        val isBusiest = report.busiestDayOfWeek == i + 1
        canvas.drawRoundRect(
            RectF(cx - 30f, barBaseY - barH, cx + 30f, barBaseY),
            16f, 16f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isBusiest) accentColor else barInactive },
        )
        if (count > 0) {
            canvas.drawText(
                "$count",
                cx,
                barBaseY - barH - 14f,
                paintText(24f, if (isBusiest) accentColor else textMuted, bold = isBusiest, align = Paint.Align.CENTER),
            )
        }
        canvas.drawText(dayLabels[i], cx, 1640f, paintText(26f, if (isBusiest) textPrimary else textMuted, bold = isBusiest, align = Paint.Align.CENTER))
    }

    // 5. 可选极简足迹条（仅非敏感数据，且无数据时不占位）
    val badges = buildList {
        if (report.weekendSessionCount > 0) add("周末 ${report.weekendSessionCount} 次")
        report.libraryLoansCount?.let { add("借阅 $it 本") }
        report.sevenMaRideCount?.let { add("骑行 $it 次") }
    }
    if (badges.isNotEmpty()) {
        var bx = 64f
        val by = 1718f
        badges.take(3).forEach { label ->
            val tp = paintText(26f, textPrimary, bold = true)
            val bw = tp.measureText(label) + 56f
            drawCard(bx, by, bx + bw, by + 68f, fill = cardAltColor, radius = 34f)
            canvas.drawText(label, bx + 28f, by + 44f, tp)
            bx += bw + 20f
        }
    }

    // 6. 极简页脚
    canvas.drawLine(72f, 1824f, width - 72f, 1824f, Paint().apply { color = borderColor; strokeWidth = 2f })
    canvas.drawText("南信拾光", 72f, 1872f, paintText(26f, textPrimary, bold = true))
    val dateLabel = report.generatedDate.ifBlank { "NUIST" }
    canvas.drawText(dateLabel, width - 72f, 1872f, paintText(24f, textMuted, align = Paint.Align.RIGHT))

    val out = ByteArrayOutputStream()
    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) return@runCatching null
    out.toByteArray()
}.getOrNull()
