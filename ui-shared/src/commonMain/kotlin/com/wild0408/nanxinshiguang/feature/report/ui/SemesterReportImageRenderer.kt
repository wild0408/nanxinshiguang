package com.wild0408.nanxinshiguang.feature.report.ui

import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot

/**
 * 跨平台液态玻璃「本学期校园报告」高清长图渲染器（输出 1080×1920 PNG 字节）。
 *
 * - Android：`android.graphics.Bitmap` + `Canvas` 高清绘制；
 * - Desktop / iOS / 鸿蒙：`org.jetbrains.skia.Surface` + `Canvas` 矢量绘制并编码 PNG。
 */
expect fun renderSemesterReportPng(
    report: SemesterReportSnapshot,
    darkTheme: Boolean,
): ByteArray?
