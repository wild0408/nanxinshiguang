package com.wild0408.nanxinshiguang.feature.report.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.wild0408.nanxinshiguang.core.ui.utils.formatDecimal
import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot
import java.io.ByteArrayOutputStream

actual fun renderSemesterReportPng(
    report: SemesterReportSnapshot,
    darkTheme: Boolean,
): ByteArray? = runCatching<ByteArray?> {
    val width = 1080
    val height = 1920
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // 1. 极光渐变背景 + 液态光晕球
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            if (darkTheme) intArrayOf(0xFF0A1228.toInt(), 0xFF132245.toInt(), 0xFF091020.toInt())
            else intArrayOf(0xFFEAF3FF.toInt(), 0xFFF3EEFF.toInt(), 0xFFE6F7FF.toInt()),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    fun drawOrb(cx: Float, cy: Float, radius: Float, centerColor: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius,
                intArrayOf(centerColor, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(cx, cy, radius, p)
    }
    if (darkTheme) {
        drawOrb(180f, 260f, 440f, 0x663A86FF)
        drawOrb(920f, 680f, 480f, 0x558B5CF6)
        drawOrb(260f, 1480f, 460f, 0x4406B6D4)
    } else {
        drawOrb(180f, 260f, 440f, 0x5560A5FA)
        drawOrb(920f, 680f, 480f, 0x44A78BFA)
        drawOrb(260f, 1480f, 460f, 0x4438BDF8)
    }

    val textPrimary = if (darkTheme) 0xFFF8FAFC.toInt() else 0xFF0F172A.toInt()
    val textSecondary = if (darkTheme) 0xFFB8C7E0.toInt() else 0xFF475569.toInt()
    val accentBlue = if (darkTheme) 0xFF73CAF8.toInt() else 0xFF1D7FE2.toInt()
    val glassFill = if (darkTheme) 0x26FFFFFF else 0xB8FFFFFF.toInt()
    val glassStroke = if (darkTheme) 0x4DFFFFFF else 0xE6FFFFFF.toInt()

    fun drawGlassCard(left: Float, top: Float, right: Float, bottom: Float, radius: Float = 44f) {
        val rect = RectF(left, top, right, bottom)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = glassFill }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = glassStroke
        }
        canvas.drawRoundRect(rect, radius, radius, fill)
        canvas.drawRoundRect(rect, radius, radius, stroke)
    }

    fun textPaint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    // 2. 顶部标题区
    canvas.drawText("南信拾光 · 学期报告", 72f, 142f, textPaint(34f, accentBlue, bold = true))
    canvas.drawText(report.semesterName, 72f, 222f, textPaint(56f, textPrimary, bold = true))
    val identity = buildString {
        append(report.studentName)
        if (report.studentId.isNotBlank()) append("  ·  ").append(report.studentId)
    }
    canvas.drawText(identity, 72f, 282f, textPaint(30f, textSecondary))

    // 3. 校园人设主玻璃卡
    drawGlassCard(64f, 336f, 1016f, 606f, 48f)
    val badgeRect = RectF(108f, 380f, 358f, 434f)
    canvas.drawRoundRect(
        badgeRect, 27f, 27f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (accentBlue and 0x00FFFFFF) or 0x33000000 },
    )
    canvas.drawText("本学期校园画像", 136f, 417f, textPaint(26f, accentBlue, bold = true))
    canvas.drawText(report.personaTitle, 108f, 514f, textPaint(62f, textPrimary, bold = true))
    canvas.drawText(report.personaSubtitle, 108f, 568f, textPaint(28f, textSecondary))

    // 4. 2x2 核心课表数据玻璃卡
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
        canvas.drawText(label, left + 36f, top + 62f, textPaint(28f, textSecondary))
        canvas.drawText(value, left + 36f, top + 138f, textPaint(52f, textPrimary, bold = true))
        canvas.drawText(sub, left + 36f, top + 188f, textPaint(24f, accentBlue))
    }

    // 5. 一周课程密度分布柱状图卡
    drawGlassCard(64f, 1152f, 1016f, 1470f, 44f)
    canvas.drawText("一周课程密度分布", 108f, 1218f, textPaint(32f, textPrimary, bold = true))
    val dayNames = listOf("一", "二", "三", "四", "五", "六", "日")
    val maxDay = (report.weeklyDayDistribution.maxOrNull() ?: 1).coerceAtLeast(1)
    val barBaseY = 1404f
    val maxBarH = 136f
    report.weeklyDayDistribution.take(7).forEachIndexed { i, count ->
        val cx = 158f + i * 126f
        val barH = if (count == 0) 14f else (count.toFloat() / maxDay * maxBarH).coerceAtLeast(22f)
        val isBusiest = report.busiestDayOfWeek == i + 1
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isBusiest) accentBlue else ((accentBlue and 0x00FFFFFF) or 0x55000000)
        }
        canvas.drawRoundRect(RectF(cx - 26f, barBaseY - barH, cx + 26f, barBaseY), 16f, 16f, barPaint)
        if (count > 0) {
            val numPaint = textPaint(22f, if (isBusiest) accentBlue else textSecondary, bold = isBusiest).apply {
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("$count", cx, barBaseY - barH - 12f, numPaint)
        }
        val labelPaint = textPaint(24f, textSecondary).apply { textAlign = Paint.Align.CENTER }
        canvas.drawText("周${dayNames[i]}", cx, 1442f, labelPaint)
    }

    // 6. 校园生活足迹卡（一卡通 / 图书馆 / 7MA / 绩点）
    drawGlassCard(64f, 1506f, 1016f, 1770f, 44f)
    canvas.drawText("校园生活足迹", 108f, 1572f, textPaint(32f, textPrimary, bold = true))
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
        canvas.drawText(
            "使用一卡通、图书馆、7MA 骑行与成绩中心后，将自动点亮更多足迹",
            108f, 1666f, textPaint(26f, textSecondary),
        )
    } else {
        lifeItems.take(4).forEachIndexed { idx, (k, v) ->
            val col = idx % 2
            val row = idx / 2
            val x = 108f + col * 448f
            val y = 1636f + row * 72f
            canvas.drawText(k, x, y, textPaint(24f, textSecondary))
            canvas.drawText(v, x, y + 34f, textPaint(30f, textPrimary, bold = true))
        }
    }

    // 7. 底部品牌水印
    val footerPaint = textPaint(24f, textSecondary).apply { textAlign = Paint.Align.CENTER }
    val dateSuffix = if (report.generatedDate.isNotBlank()) " · ${report.generatedDate}" else ""
    canvas.drawText("南信拾光 · 液态玻璃学期纪念卡$dateSuffix", width / 2f, 1858f, footerPaint)

    val out = ByteArrayOutputStream()
    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) return@runCatching null
    out.toByteArray()
}.getOrNull()
