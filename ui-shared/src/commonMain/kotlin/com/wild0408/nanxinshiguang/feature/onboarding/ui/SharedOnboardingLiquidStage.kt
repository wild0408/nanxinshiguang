package com.wild0408.nanxinshiguang.feature.onboarding.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.material.NexioGlassStyle
import com.haooz.nexioui.material.NexioMaterial
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.backdrop.GlassEffectScope
import com.haooz.softglass.backdrop.drawBackdrop
import com.haooz.softglass.backdrop.effects.blur
import com.haooz.softglass.backdrop.effects.runtimeShaderEffect
import com.haooz.softglass.glass.BrightTone
import com.haooz.softglass.glass.SOFT_GLASS_LIVE_SHADER
import com.haooz.softglass.glass.ThemeFill
import com.haooz.softglass.glass.applySoftGlass
import com.haooz.softglass.platform.isRenderEffectSupported
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val ONBOARDING_LIQUID_GLASS_KEY = "NanxinOnboardingSoftGlassLive"

/**
 * 引导全流程各幕的极光色域主题：随阶段与翻页平滑插值过渡。
 */
internal enum class OnboardingAuraMood {
    WELCOME,
    SCHEDULE,
    BENTO,
    MATERIAL_LAB,
}

/**
 * 全局动态极光丝绸光域底座（纯 Canvas 绘制，120Hz 零组合开销）。
 *
 * - 3 层体积极光团沿李萨如轨道缓慢呼吸漂移；
 * - 2 条丝绸流光贝塞尔缎带横贯画面，赋予 SoftGlass 液态玻璃极具冲击力的折射底图；
 * - 18 颗缓慢闪烁的光学微尘星点；
 * - 响应指针 / 触控归一化偏移 [pointerParallax]（-1f..1f），产生微妙 3D 视差。
 */
@Composable
internal fun OnboardingKineticAuroraField(
    mood: OnboardingAuraMood,
    pointerParallax: Offset,
    modifier: Modifier = Modifier,
) {
    val isDark = NexioTheme.isDark
    val primary = NexioTheme.colorScheme.primary
    val surface = NexioTheme.colorScheme.surface

    val targetA = when (mood) {
        OnboardingAuraMood.WELCOME -> primary
        OnboardingAuraMood.SCHEDULE -> Color(0xFF2B7FFF)
        OnboardingAuraMood.BENTO -> Color(0xFF14B88A)
        OnboardingAuraMood.MATERIAL_LAB -> Color(0xFF3B82F6)
    }
    val targetB = when (mood) {
        OnboardingAuraMood.WELCOME -> Color(0xFF19C79B)
        OnboardingAuraMood.SCHEDULE -> Color(0xFFFF9F43)
        OnboardingAuraMood.BENTO -> Color(0xFF7B61FF)
        OnboardingAuraMood.MATERIAL_LAB -> Color(0xFFEC4899)
    }
    val targetC = when (mood) {
        OnboardingAuraMood.WELCOME -> Color(0xFF7C6BFF)
        OnboardingAuraMood.SCHEDULE -> Color(0xFF38BDF8)
        OnboardingAuraMood.BENTO -> Color(0xFF3482FF)
        OnboardingAuraMood.MATERIAL_LAB -> Color(0xFF10B981)
    }

    val colorA by animateColorAsState(targetA, tween(700), label = "auroraColorA")
    val colorB by animateColorAsState(targetB, tween(700), label = "auroraColorB")
    val colorC by animateColorAsState(targetC, tween(700), label = "auroraColorC")

    val infinite = rememberInfiniteTransition(label = "kineticAuroraLoop")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "auroraPhase",
    )
    val twinkle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "auroraTwinkle",
    )

    val ribbonPath1 = remember { Path() }
    val ribbonPath2 = remember { Path() }

    Canvas(modifier = modifier.background(surface)) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)
        val px = pointerParallax.x * minDim * 0.06f
        val py = pointerParallax.y * minDim * 0.06f
        val intensity = if (isDark) 1.0f else 0.78f

        // 1. 三枚体积极光漫射光团
        val orb1 = Offset(
            x = w * 0.28f + cos(phase.toDouble()).toFloat() * w * 0.14f + px,
            y = h * 0.24f + sin(phase.toDouble() * 0.8).toFloat() * h * 0.08f + py,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colorA.copy(alpha = 0.42f * intensity), Color.Transparent),
                center = orb1,
                radius = minDim * 0.72f,
            ),
            radius = minDim * 0.72f,
            center = orb1,
        )

        val orb2 = Offset(
            x = w * 0.76f - cos(phase.toDouble() * 0.9 + 1.1).toFloat() * w * 0.14f - px * 0.8f,
            y = h * 0.36f + sin(phase.toDouble() + 0.6).toFloat() * h * 0.09f + py * 0.7f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colorB.copy(alpha = 0.36f * intensity), Color.Transparent),
                center = orb2,
                radius = minDim * 0.66f,
            ),
            radius = minDim * 0.66f,
            center = orb2,
        )

        val orb3 = Offset(
            x = w * 0.50f + sin(phase.toDouble() * 0.7 + 2.2).toFloat() * w * 0.16f + px * 0.5f,
            y = h * 0.68f + cos(phase.toDouble() * 0.6).toFloat() * h * 0.07f - py * 0.5f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(colorC.copy(alpha = 0.30f * intensity), Color.Transparent),
                center = orb3,
                radius = minDim * 0.64f,
            ),
            radius = minDim * 0.64f,
            center = orb3,
        )

        // 2. 双层流动丝绸光带（为 SoftGlass 液态玻璃提供锐利可辨的折射纹理）
        val waveShift1 = sin(phase.toDouble()).toFloat() * h * 0.045f
        val waveShift2 = cos(phase.toDouble() * 1.15).toFloat() * h * 0.055f

        ribbonPath1.reset()
        ribbonPath1.moveTo(-w * 0.1f, h * 0.34f + waveShift1 + py * 0.6f)
        ribbonPath1.cubicTo(
            w * 0.28f, h * 0.18f - waveShift2,
            w * 0.68f, h * 0.52f + waveShift1,
            w * 1.1f, h * 0.28f - waveShift1 - py * 0.5f,
        )
        drawPath(
            path = ribbonPath1,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    colorA.copy(alpha = 0.34f * intensity),
                    colorB.copy(alpha = 0.38f * intensity),
                    Color.Transparent,
                ),
            ),
            style = Stroke(width = minDim * 0.11f, cap = StrokeCap.Round),
        )
        drawPath(
            path = ribbonPath1,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = if (isDark) 0.24f else 0.42f),
                    colorB.copy(alpha = 0.32f * intensity),
                    Color.Transparent,
                ),
            ),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )

        ribbonPath2.reset()
        ribbonPath2.moveTo(-w * 0.1f, h * 0.54f - waveShift2 - py * 0.4f)
        ribbonPath2.cubicTo(
            w * 0.34f, h * 0.66f + waveShift1,
            w * 0.66f, h * 0.32f - waveShift2,
            w * 1.1f, h * 0.48f + waveShift2 + py * 0.4f,
        )
        drawPath(
            path = ribbonPath2,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    colorC.copy(alpha = 0.28f * intensity),
                    colorA.copy(alpha = 0.30f * intensity),
                    Color.Transparent,
                ),
            ),
            style = Stroke(width = minDim * 0.08f, cap = StrokeCap.Round),
        )

        // 3. 18 颗缓慢呼吸的光学星尘微粒
        val moteBaseColor = if (isDark) Color.White else primary
        for (i in 0 until 18) {
            val seed = i * 1.6180339
            val mx = ((seed * 37.0) % 1.0).toFloat() * w
            val my = ((seed * 73.0) % 0.72).toFloat() * h +
                sin(phase.toDouble() + i).toFloat() * 8.dp.toPx()
            val localAlpha = (0.14f + 0.32f * if (i % 2 == 0) twinkle else (1f - twinkle)) *
                (if (isDark) 1f else 0.65f)
            val r = (1.1f + (i % 3) * 0.65f).dp.toPx()
            drawCircle(
                color = moteBaseColor.copy(alpha = localAlpha),
                radius = r,
                center = Offset(mx + px * 0.35f, my + py * 0.35f),
            )
        }
    }
}

/**
 * 真实 SoftGlass 液态玻璃表面修饰符：
 * - 当材质启用（Liquid / Frosted / Soft）且平台支持 RenderEffect 时，使用 `drawBackdrop` +
 *   `SOFT_GLASS_LIVE_SHADER` 实时采样后方极光并产生真实边缘折射与磨砂通透；
 * - 否则自动回退为高对比度纯净卡片底色 + 细腻光学描边。
 */
@Composable
internal fun Modifier.onboardingLiquidGlass(
    backdrop: GlassBackdrop?,
    shape: Shape,
    tintColor: Color = Color.Unspecified,
    borderAlpha: Float = 0.36f,
    blurScale: Float = 1f,
): Modifier {
    val isDark = NexioTheme.isDark
    val glassOn = backdrop != null && isRenderEffectSupported() && NexioMaterial.glassEffectsEnabled()
    val resolvedTint = if (tintColor != Color.Unspecified) {
        tintColor
    } else if (isDark) {
        Color(0xFF151924).copy(alpha = if (glassOn) 0.22f else 0.88f)
    } else {
        Color.White.copy(alpha = if (glassOn) 0.34f else 0.90f)
    }
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) borderAlpha else (borderAlpha * 1.45f).coerceAtMost(0.88f)),
            NexioTheme.colorScheme.primary.copy(alpha = borderAlpha * 0.65f),
            Color.White.copy(alpha = if (isDark) borderAlpha * 0.35f else borderAlpha * 0.7f),
        ),
    )

    if (!glassOn || backdrop == null) {
        return this
            .clip(shape)
            .background(resolvedTint)
            .border(width = 1.dp, brush = rimBrush, shape = shape)
    }

    val glassBlur = (NexioMaterial.glassBlurDp() * blurScale).coerceAtLeast(4f)
    val style = NexioMaterial.chromeGlassStyle(
        base = NexioGlassStyle,
        isDark = isDark,
        fill = ThemeFill,
        tone = BrightTone,
    )
    val shapeBlock: () -> Shape = remember(shape) { { shape } }
    val effects: GlassEffectScope.() -> Unit = remember(glassBlur, style) {
        {
            blur(glassBlur.dp.toPx())
            runtimeShaderEffect(
                key = ONBOARDING_LIQUID_GLASS_KEY,
                shaderString = SOFT_GLASS_LIVE_SHADER,
                uniformShaderName = "content",
            ) {
                applySoftGlass(
                    style = style,
                    width = size.width,
                    height = size.height,
                )
            }
        }
    }
    val surfaceOverlay: DrawScope.() -> Unit = remember(resolvedTint) {
        { drawRect(resolvedTint) }
    }
    return this
        .drawBackdrop(
            backdrop = backdrop,
            shadow = null,
            shape = shapeBlock,
            effects = effects,
            onDrawSurface = surfaceOverlay,
        )
        .border(width = 1.dp, brush = rimBrush, shape = shape)
}
