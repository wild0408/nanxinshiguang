package com.wild0408.nanxinshiguang.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import com.haooz.nexioui.material.LocalMaterialNoneEnabled
import com.haooz.nexioui.material.LocalUseFakeProgressiveBlur
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.navigationback.LocalNexioPredictiveBackEnabled
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.GlassEnvironment

/** 兼容现有共享组件读取深浅色状态（新代码优先直接读取 NexioTheme.isDark）。 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

/** 系统原始深色状态，不受手动覆盖影响。 */
val LocalSystemDarkTheme = staticCompositionLocalOf { false }

/**
 * 跨平台基础主题（Android / Desktop / iOS / HarmonyOS 共用）：
 * 统一挂载 NexioUI 配色、SoftGlass 运行时环境、全局材质档位与预测性返回开关。
 */
@Composable
fun NanxinBaseTheme(
    darkTheme: Boolean,
    systemDarkTheme: Boolean = isSystemInDarkTheme(),
    hasWallpaper: Boolean = false,
    materialLevel: NexioMaterialLevel = NexioMaterialLevel.Liquid,
    trueProgressiveBlur: Boolean = true,
    predictiveBackEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val nexioColors = if (darkTheme) NexioDarkColorScheme else NexioLightColorScheme
    val density = LocalDensity.current

    SideEffect {
        GlassEnvironment.update(
            isDark = darkTheme,
            hasWallpaper = hasWallpaper,
            density = density.density,
        )
        NexioMaterial.level = materialLevel
    }

    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalSystemDarkTheme provides systemDarkTheme,
        LocalMaterialNoneEnabled provides NexioMaterial.isNone(),
        LocalUseFakeProgressiveBlur provides !trueProgressiveBlur,
        LocalNexioPredictiveBackEnabled provides predictiveBackEnabled,
    ) {
        NexioTheme(
            isDark = darkTheme,
            colorScheme = nexioColors,
            isDynamicColor = false,
            content = content,
        )
    }
}
