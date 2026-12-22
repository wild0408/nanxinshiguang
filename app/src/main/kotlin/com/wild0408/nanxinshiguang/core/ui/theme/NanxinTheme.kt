package com.wild0408.nanxinshiguang.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.view.WindowInsetsControllerCompat
import com.haooz.nexioui.material.NexioMaterialLevel
import com.wild0408.nanxinshiguang.core.platform.oem.OemHapticFeedback
import com.wild0408.nanxinshiguang.core.platform.oem.RomDetector
import com.wild0408.nanxinshiguang.feature.settings.data.AppSettingsModel
import com.wild0408.nanxinshiguang.feature.settings.data.AppThemeMode

/**
 * Android 宿主主题入口：在共享的 [NanxinBaseTheme] 外叠加系统状态栏外观、OEM 震动与鸿蒙容器材质降级。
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

    val context = LocalContext.current
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }

    val romInfo = remember { RomDetector.current() }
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
    ) {
        NanxinBaseTheme(
            darkTheme = dark,
            systemDarkTheme = systemDark,
            hasWallpaper = hasWallpaper,
            materialLevel = effectiveMaterialLevel,
            trueProgressiveBlur = effectiveTrueProgressiveBlur,
            predictiveBackEnabled = settings.predictiveBackEnabled,
            content = content,
        )
    }
}
