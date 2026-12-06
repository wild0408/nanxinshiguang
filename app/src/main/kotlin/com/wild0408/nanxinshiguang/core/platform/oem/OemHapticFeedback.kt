package com.wild0408.nanxinshiguang.core.platform.oem

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.core.content.getSystemService

/**
 * 线性马达触感自适应桥接器。
 *
 * 在支持 `VibrationEffect.Composition` 的旗舰国产机型（HyperOS / ColorOS / OriginOS / HarmonyOS 等
 * X 轴线性马达）上，将高频轻交互映射为硬件原语（`PRIMITIVE_LOW_TICK` / `PRIMITIVE_TICK` / `PRIMITIVE_CLICK`），
 * 获得接近系统原生 Haptics / O-Haptics 的干脆反馈；不支持硬件原语时无缝回退至 Compose 默认触感。
 */
class OemHapticFeedback(
    context: Context,
    private val fallback: HapticFeedback,
) : HapticFeedback {

    private val vibrator: Vibrator? = resolveVibrator(context)
    private val supportsTick: Boolean
    private val supportsLowTick: Boolean
    private val supportsClick: Boolean

    init {
        val vib = vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vib != null && vib.hasVibrator()) {
            val supported = runCatching {
                val primitives = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    intArrayOf(
                        VibrationEffect.Composition.PRIMITIVE_TICK,
                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                        VibrationEffect.Composition.PRIMITIVE_CLICK,
                    )
                } else {
                    intArrayOf(
                        VibrationEffect.Composition.PRIMITIVE_TICK,
                        VibrationEffect.Composition.PRIMITIVE_CLICK,
                    )
                }
                primitives.map { vib.areAllPrimitivesSupported(it) }
            }.getOrNull()

            if (supported != null) {
                supportsTick = supported.getOrElse(0) { false }
                supportsLowTick = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    supported.getOrElse(1) { false }
                } else {
                    false
                }
                supportsClick = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    supported.getOrElse(2) { false }
                } else {
                    supported.getOrElse(1) { false }
                }
            } else {
                supportsTick = false
                supportsLowTick = false
                supportsClick = false
            }
        } else {
            supportsTick = false
            supportsLowTick = false
            supportsClick = false
        }
    }

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vibrator != null) {
            val handled = when (hapticFeedbackType) {
                HapticFeedbackType.TextHandleMove -> triggerPrimitive(
                    primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsLowTick) {
                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                    } else if (supportsTick) {
                        VibrationEffect.Composition.PRIMITIVE_TICK
                    } else {
                        null
                    },
                    scale = 0.55f,
                )

                HapticFeedbackType.Confirm -> triggerPrimitive(
                    primary = if (supportsClick) {
                        VibrationEffect.Composition.PRIMITIVE_CLICK
                    } else if (supportsTick) {
                        VibrationEffect.Composition.PRIMITIVE_TICK
                    } else {
                        null
                    },
                    scale = 0.65f,
                )

                else -> false
            }
            if (handled) return
        }
        fallback.performHapticFeedback(hapticFeedbackType)
    }

    private fun triggerPrimitive(primary: Int?, scale: Float): Boolean {
        if (primary == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val vib = vibrator ?: return false
        return runCatching {
            val effect = VibrationEffect.startComposition()
                .addPrimitive(primary, scale.coerceIn(0.1f, 1f))
                .compose()
            vib.vibrate(effect)
            true
        }.getOrDefault(false)
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService<VibratorManager>()?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService<Vibrator>()
            }
        }.getOrNull()
    }
}
