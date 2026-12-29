package com.wild0408.nanxinshiguang.feature.report.ui

import com.wild0408.nanxinshiguang.feature.report.data.SemesterReportSnapshot

/**
 * 跨平台极简杂志风「本学期校园报告」高清长图渲染器（1080×1920 PNG，纯色无渐变）。
 *
 * @param darkTheme `true` 为曜石黑，`false` 为宣纸白
 * @param hidePersonalInfo `true` 时隐藏姓名与学号，仅展示匿名标识
 */
expect fun renderSemesterReportPng(
    report: SemesterReportSnapshot,
    darkTheme: Boolean,
    hidePersonalInfo: Boolean = false,
): ByteArray?
