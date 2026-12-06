package com.wild0408.nanxinshiguang.feature.schedule.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

@Immutable
data class CourseCardTextPalette(
    val primaryText: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val badgeBackground: Color,
    val badgeText: Color,
    val isLightSurface: Boolean,
)

/**
 * 基于 WCAG 2.1 相对亮度计算课程卡片在浅色/深色/半透明背景下的自适应高对比文字配色。
 * - 若用户显式设置了 [explicitTextColor]，优先尊重用户设置；
 * - 否则将 [baseColor] 按 [alpha] 与底层背景 [backdropColor] 做 Alpha 合成后再比较对比度：
 *   - 浅色马卡龙卡片 / 浅色底低透明度 → 混入 14% 卡片色相的深墨色（类似 iOS / HyperOS 日历，对比度 ≥ 7:1）；
 *   - 深色 / 高饱和卡片 → 纯白文字。
 */
fun resolveCourseCardTextPalette(
    baseColor: Color,
    alpha: Float,
    backdropColor: Color,
    explicitTextColor: Color? = null,
    isVisualDemoted: Boolean = false,
    demotedFallback: Color = Color(0xFF6E6E73),
): CourseCardTextPalette {
    if (explicitTextColor != null) {
        val isLight = explicitTextColor.luminance() <= 0.5f
        return CourseCardTextPalette(
            primaryText = explicitTextColor,
            secondaryText = explicitTextColor.copy(alpha = 0.88f),
            tertiaryText = explicitTextColor.copy(alpha = 0.78f),
            badgeBackground = if (isLight) {
                explicitTextColor.copy(alpha = 0.14f)
            } else {
                Color.Black.copy(alpha = 0.24f)
            },
            badgeText = explicitTextColor,
            isLightSurface = isLight,
        )
    }
    if (isVisualDemoted) {
        return CourseCardTextPalette(
            primaryText = demotedFallback,
            secondaryText = demotedFallback.copy(alpha = 0.88f),
            tertiaryText = demotedFallback.copy(alpha = 0.78f),
            badgeBackground = demotedFallback.copy(alpha = 0.14f),
            badgeText = demotedFallback,
            isLightSurface = true,
        )
    }

    val effectiveSurface = baseColor.copy(alpha = alpha.coerceIn(0.15f, 1f))
        .compositeOver(backdropColor)
    val darkInk = lerp(Color(0xFF1A1A1E), baseColor.copy(alpha = 1f), 0.14f)
    val whiteContrast = contrastRatio(effectiveSurface, Color.White)
    val darkContrast = contrastRatio(effectiveSurface, darkInk)

    return if (darkContrast > whiteContrast) {
        CourseCardTextPalette(
            primaryText = darkInk,
            secondaryText = darkInk.copy(alpha = 0.78f),
            tertiaryText = darkInk.copy(alpha = 0.66f),
            badgeBackground = darkInk.copy(alpha = 0.12f),
            badgeText = darkInk,
            isLightSurface = true,
        )
    } else {
        CourseCardTextPalette(
            primaryText = Color.White,
            secondaryText = Color.White.copy(alpha = 0.88f),
            tertiaryText = Color.White.copy(alpha = 0.80f),
            badgeBackground = Color.Black.copy(alpha = 0.24f),
            badgeText = Color.White,
            isLightSurface = false,
        )
    }
}

private fun contrastRatio(a: Color, b: Color): Float {
    val l1 = a.luminance()
    val l2 = b.luminance()
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}
