package com.wild0408.nanxinshiguang.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.view.WindowInsetsControllerCompat
import com.haooz.nexioui.material.LocalMaterialNoneEnabled
import com.haooz.nexioui.material.LocalUseFakeProgressiveBlur
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.material.NexioMaterialLevel
import com.haooz.nexioui.navigationback.LocalNexioPredictiveBackEnabled
import com.haooz.nexioui.theme.NexioDarkColorScheme
import com.haooz.nexioui.theme.NexioLightColorScheme
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.GlassEnvironment
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsModel
import com.wild0408.nanxinshiguang.feature.settings.data.AppThemeMode
import com.wild0408.nanxinshiguang.core.platform.oem.OemHapticFeedback
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector

/** 兼容现有共享组件读取深浅色状态（新代码优先直接读取 NexioTheme.isDark）。 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

/** 系统原始深色状态，不受手动覆盖影响。 */
val LocalSystemDarkTheme = staticCompositionLocalOf { false }

/**
 * 南信拾光根主题：纯 NexioUI + SoftGlass 体系（不再嵌套 MaterialTheme）。
 *
 * `NexioTheme` 内部已自动提供：
 * - `LocalNexioColorScheme` / `LocalNexioTextStyles` / `LocalNexioDark` / `LocalNexioDynamicColor`
 * - `LocalIndication`（`NexioIndication` 整块淡色按压反馈）
 * - `LocalOverscrollFactory`（`NexioOverscrollFactory` 弹簧回弹）
 *
 * 本入口额外同步 SoftGlass 运行时环境、全局材质档位与系统栏外观。
 */
@Composable
fun NanxinTheme(
    settings: AppSettingsModel,
    hasWallpaper: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.FOLLOW_SYSTEM -> systemDark
    }

    val nexioColors = if (dark) NexioDarkColorScheme else NexioLightColorScheme

    val context = LocalContext.current
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }

    val romInfo = remember { RomDetector.current() }
    val density = LocalDensity.current
    // HarmonyOS 兼容容器（卓易通等）下的实时模糊与液态玻璃可能出现掉帧/伪影，自动降级为更稳定的材质档位
    val effectiveMaterialLevel = remember(settings.materialLevel, romInfo.isContainerEnvironment) {
        if (romInfo.isContainerEnvironment &&
            (settings.materialLevel == NexioMaterialLevel.Liquid || settings.materialLevel == NexioMaterialLevel.Soft)
        ) {
            NexioMaterialLevel.Frosted
        } else {
            settings.materialLevel
        }
    }
    val effectiveTrueProgressiveBlur = settings.trueProgressiveBlur && !romInfo.isContainerEnvironment

    SideEffect {
        GlassEnvironment.update(
            isDark = dark,
            hasWallpaper = hasWallpaper,
            density = density.density,
        )
        NexioMaterial.level = effectiveMaterialLevel
    }

    val rawHaptic = LocalHapticFeedback.current
    val gatedHaptic = remember(rawHaptic, context, settings.hapticFeedbackEnabled) {
        if (settings.hapticFeedbackEnabled) {
            OemHapticFeedback(context.applicationContext, rawHaptic)
        } else {
            object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
            }
        }
    }

    CompositionLocalProvider(
        LocalHapticFeedback provides gatedHaptic,
        LocalIsDarkTheme provides dark,
        LocalSystemDarkTheme provides systemDark,
        LocalMaterialNoneEnabled provides NexioMaterial.isNone(),
        LocalUseFakeProgressiveBlur provides !effectiveTrueProgressiveBlur,
        LocalNexioPredictiveBackEnabled provides settings.predictiveBackEnabled,
    ) {
        NexioTheme(
            isDark = dark,
            colorScheme = nexioColors,
            isDynamicColor = false,
            content = content,
        )
    }
}
