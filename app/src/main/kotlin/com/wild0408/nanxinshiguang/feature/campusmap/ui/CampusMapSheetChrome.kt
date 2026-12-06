package com.wild0408.nanxinshiguang.feature.campusmap.ui

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.haooz.nexioui.iconbutton.IconButtonDefaults
import com.haooz.nexioui.interaction.InteractiveHighlight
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
import com.haooz.softglass.platform.asComposeShader
import com.haooz.softglass.platform.createGlassRuntimeShader
import com.haooz.softglass.platform.isRuntimeShaderSupported
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import kotlinx.coroutines.launch

internal enum class MapSheetMode {
    NONE,
    TOOLS,
    POI_DETAIL,
}

internal val MAP_SHEET_HEADER_HEIGHT = 76.dp
internal val MAP_SHEET_CONTENT_TOP_PADDING = 80.dp
internal val MAP_SHEET_CORNER_RADIUS = 36.dp
internal val MAP_SHEET_TABLET_MAX_WIDTH = 560.dp
internal val MapSheetEnterEasing = CubicBezierEasing(0.34f, 1.12f, 0.3f, 1f)
internal val MapSheetExitEasing = CubicBezierEasing(0.34f, 1f, 0.3f, 1f)

/** 官方 BlurBottomSheet 同款边缘高光着色器（仅沿 2.2dp 边缘与圆角走光）。 */
private const val MAP_SHEET_RIM_SHADER = """
uniform float2 uSize;
uniform float uRadius;
uniform float uEdgePx;
uniform float uTopAlpha;
uniform float uBottomAlpha;
uniform float2 uLight;
uniform float uFlat;
uniform float uCornerScale;

float sdRoundRect(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float2 normalAt(float2 p, float2 b, float r) {
    float e = 0.75;
    float dx = sdRoundRect(p + float2(e, 0.0), b, r) - sdRoundRect(p - float2(e, 0.0), b, r);
    float dy = sdRoundRect(p + float2(0.0, e), b, r) - sdRoundRect(p - float2(0.0, e), b, r);
    float2 g = float2(dx, dy);
    float len = length(g);
    return len > 1e-5 ? g / len : float2(0.0, -1.0);
}

half4 main(float2 fragCoord) {
    float2 hs = uSize * 0.5;
    float2 p = fragCoord - hs;
    float sd = sdRoundRect(p, hs, uRadius);
    if (sd > 0.0) {
        return half4(0.0);
    }
    float d = -sd;
    float2 n = normalAt(p, hs, uRadius);
    float ndl = dot(n, normalize(uLight));
    float2 qc = abs(p) - (hs - uRadius);
    float cornerness = smoothstep(0.0, uRadius * 0.55, min(qc.x, qc.y));
    float edge = uEdgePx * mix(1.0, uCornerScale, cornerness);
    float t = clamp(d / max(edge, 0.001), 0.0, 1.0);
    float f = 1.0 - smoothstep(uFlat, 1.0, t);
    float fromTop = p.y + hs.y;
    float fromBottom = hs.y - p.y;
    float topAmt = 1.0 - smoothstep(uRadius * 0.35, uRadius * 1.55, fromTop);
    float bottomAmt = clamp(-ndl, 0.0, 1.0) * (1.0 - smoothstep(0.0, uRadius * 1.3, fromBottom));
    float amount = topAmt * uTopAlpha + bottomAmt * uBottomAlpha;
    float a = clamp(f * amount, 0.0, 1.0);
    return half4(half3(1.0) * half(a), half(a));
}
"""

/** 弹窗上下方向的高光描边，复刻官方 BlurBottomSheet 边缘光效。 */
@Composable
internal fun Modifier.mapSheetRimHighlight(
    isDark: Boolean,
    cornerRadius: Dp,
    fallbackShape: Shape,
): Modifier {
    if (!isRuntimeShaderSupported()) {
        return this.drawWithCache {
            val outline = fallbackShape.createOutline(size, layoutDirection, this)
            val stroke = Stroke(width = 1.dp.toPx())
            val strokeColor = Color.White.copy(alpha = if (isDark) 0.14f else 0.55f)
            onDrawWithContent {
                drawContent()
                drawOutline(outline = outline, color = strokeColor, style = stroke)
            }
        }
    }
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadius.toPx() }
    val edgePx = with(density) { 2.2.dp.toPx() }
    val flat = if (isDark) 0f else 0.45f
    val topAlpha = if (isDark) 0.28f else 1f
    val bottomAlpha = if (isDark) 0.09f else 0.55f
    val shader = remember(radiusPx, edgePx, topAlpha, bottomAlpha, flat) {
        createGlassRuntimeShader(MAP_SHEET_RIM_SHADER).apply {
            setFloatUniform("uRadius", radiusPx)
            setFloatUniform("uEdgePx", edgePx)
            setFloatUniform("uTopAlpha", topAlpha)
            setFloatUniform("uBottomAlpha", bottomAlpha)
            setFloatUniform("uLight", 0f, -1f)
            setFloatUniform("uFlat", flat)
            setFloatUniform("uCornerScale", 1f)
        }
    }
    val brush = remember(shader) { ShaderBrush(shader.asComposeShader()) }
    return this.drawWithContent {
        drawContent()
        shader.setFloatUniform("uSize", size.width, size.height)
        drawRect(brush = brush)
    }
}

/** 内容顶部随滚动渐隐的离屏遮罩（与官方 sheetTopOpacityMask 同款 BlendMode.DstOut）。 */
internal fun Modifier.mapSheetTopOpacityMask(
    height: Dp,
    strength: () -> Float,
): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithCache {
    val maskHeight = height.toPx()
    val brush = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to Color.White.copy(alpha = 0.85f),
            0.45f to Color.White.copy(alpha = 0.55f),
            0.7f to Color.White.copy(alpha = 0.32f),
            0.85f to Color.White.copy(alpha = 0.14f),
            0.93f to Color.White.copy(alpha = 0.05f),
            1f to Color.Transparent,
        ),
        startY = 0f,
        endY = maskHeight,
    )
    onDrawWithContent {
        drawContent()
        val progress = strength().coerceIn(0f, 1f)
        if (progress > 0f) {
            drawRect(
                brush = brush,
                size = Size(size.width, maskHeight),
                alpha = progress,
                blendMode = BlendMode.DstOut,
            )
        }
    }
}

/**
 * 弹窗内容滚动追踪状态：向下滚动为负、回到顶部归零，驱动标题栏玻璃与顶缘消隐显隐。
 */
@Stable
internal class MapSheetScrollState {
    var contentOffset by mutableFloatStateOf(0f)
        private set
    var overScrollOffset by mutableFloatStateOf(0f)
        private set

    val showTopBarMaterial: Boolean
        get() = contentOffset < -1f || overScrollOffset < -1f

    fun reset() {
        contentOffset = 0f
        overScrollOffset = 0f
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput && available.y < 0f) {
                overScrollOffset = available.y
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (consumed.y != 0f) {
                contentOffset = (contentOffset + consumed.y).coerceAtMost(0f)
            }
            return Offset.Zero
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            overScrollOffset = 0f
            return Velocity.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            overScrollOffset = 0f
            return Velocity.Zero
        }
    }
}

/** 顶部拖拽把手（与官方 BlurBottomSheetDragHandle 同款尺寸、色值与按压放大反馈）。 */
@Composable
internal fun MapSheetDragHandle(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val pressScale = remember { Animatable(1f) }
    val pressWidth = remember { Animatable(45f) }
    var isPressing by remember { mutableStateOf(false) }
    val handleShape = remember { ContinuousRoundedRectangle(2.dp) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressing = true
                        scope.launch {
                            launch { pressScale.animateTo(1.15f, tween(100)) }
                            launch { pressWidth.animateTo(55f, tween(100)) }
                        }
                        while (awaitPointerEvent().changes.any { it.pressed }) {
                            // 保持按压态直至抬手
                        }
                        isPressing = false
                        scope.launch {
                            launch { pressScale.animateTo(1f, tween(150)) }
                            launch { pressWidth.animateTo(45f, tween(150)) }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(pressWidth.value.dp)
                .height(4.dp)
                .graphicsLayer { scaleY = pressScale.value }
                .clip(handleShape)
                .background(
                    NexioTheme.colorScheme.onSurfaceVariantSummary.copy(
                        alpha = 0.20f + if (isPressing) 0.15f else 0f,
                    ),
                ),
        )
    }
}

/**
 * 与官方 IconButton 同款玻璃材质、按压高光与弹性形变的旋转图标按钮。
 * 将旋转图标放进按压形变层内部，避免按住拖动时玻璃底板缩放位移而箭头静止脱节。
 */
@Composable
internal fun MapRotatingGlassIconButton(
    onClick: () -> Unit,
    backdrop: GlassBackdrop,
    icon: ImageVector,
    iconRotation: Float,
    contentDescription: String?,
    backdropAlphaProvider: () -> Float,
    shadowAlphaProvider: () -> Float,
    modifier: Modifier = Modifier,
    iconSize: Dp = IconButtonDefaults.IconSize,
    buttonHeight: Dp = IconButtonDefaults.ButtonHeight,
) {
    val animationScope = rememberCoroutineScope()
    val colorScheme = NexioTheme.colorScheme
    val isLightTheme = !NexioTheme.isDark
    val latestIsLight by rememberUpdatedState(isLightTheme)
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(
            animationScope = animationScope,
            isDark = { !latestIsLight },
        )
    }
    val resolvedContainerColor = if (isLightTheme) {
        Color(0xFFFAFAFA).copy(alpha = NexioMaterial.glassSurfaceAlpha(0.76f, true))
    } else {
        colorScheme.surfaceContainer.copy(alpha = NexioMaterial.glassSurfaceAlpha(0.84f, false))
    }
    val shadowColor = if (isLightTheme) Color(0x12000000) else Color(0x20000000)
    val interactionSource = remember { MutableInteractionSource() }

    val glassBlur = NexioMaterial.glassBlurDp()
    val glassEffectsOn = NexioMaterial.glassEffectsEnabled()
    val buttonShape = remember { ContinuousCapsule() }
    val buttonShapeBlock: () -> Shape = remember(buttonShape) { { buttonShape } }
    val buttonGlassStyle = NexioMaterial.chromeGlassStyle(
        base = NexioGlassStyle,
        isDark = !isLightTheme,
        fill = ThemeFill,
        tone = BrightTone,
    )
    val buttonEffects: GlassEffectScope.() -> Unit = remember(glassBlur, glassEffectsOn, buttonGlassStyle) {
        {
            if (glassEffectsOn) {
                blur(glassBlur.dp.toPx())
                runtimeShaderEffect(
                    key = "MapRotatingGlassIconButton",
                    shaderString = SOFT_GLASS_LIVE_SHADER,
                    uniformShaderName = "content",
                ) {
                    applySoftGlass(
                        style = buttonGlassStyle,
                        width = size.width,
                        height = size.height,
                    )
                }
            }
        }
    }
    val buttonOnDrawSurface: DrawScope.() -> Unit = remember(resolvedContainerColor) {
        { drawRect(resolvedContainerColor) }
    }
    val shadowPaint = remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            style = android.graphics.Paint.Style.FILL
        }
    }
    val shadowRingPath = remember { Path() }

    Box(
        modifier = modifier
            .wrapContentSize()
            .size(buttonHeight)
            .graphicsLayer {
                clip = false
                val p = interactiveHighlight.pressProgress.coerceIn(0f, 1f)
                val o = interactiveHighlight.offset
                val minDim = size.minDimension.coerceAtLeast(1f)
                val pressScale = 1f + p * (2.dp.toPx() / minDim)
                val stretchX = (kotlin.math.abs(o.x) / size.width.coerceAtLeast(1f)).coerceAtMost(0.35f) * 0.08f
                val stretchY = (kotlin.math.abs(o.y) / size.height.coerceAtLeast(1f)).coerceAtMost(0.35f) * 0.08f
                scaleX = pressScale + stretchX - stretchY * 0.5f
                scaleY = pressScale + stretchY - stretchX * 0.5f
                translationX = o.x * 0.14f
                translationY = o.y * 0.14f
            }
            .drawBehind {
                val sa = shadowAlphaProvider()
                if (sa > 0.01f) {
                    val blurRadius = (10f * density * sa).coerceAtLeast(0.5f)
                    val shadowSpread = 2f * density * sa
                    val outerRadius = size.minDimension / 2f + shadowSpread
                    val innerRadius = size.minDimension / 2f
                    shadowRingPath.reset()
                    shadowRingPath.addOval(
                        Rect(
                            center.x - outerRadius,
                            center.y - outerRadius,
                            center.x + outerRadius,
                            center.y + outerRadius,
                        ),
                        Path.Direction.Clockwise,
                    )
                    shadowRingPath.addOval(
                        Rect(
                            center.x - innerRadius,
                            center.y - innerRadius,
                            center.x + innerRadius,
                            center.y + innerRadius,
                        ),
                        Path.Direction.CounterClockwise,
                    )
                    shadowPaint.color = shadowColor.copy(alpha = (shadowColor.alpha * 3.2f * sa).coerceAtMost(1f)).toArgb()
                    shadowPaint.maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawPath(shadowRingPath.asAndroidPath(), shadowPaint)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(buttonHeight)
                .drawBackdrop(
                    backdrop = backdrop,
                    shadow = null,
                    shape = buttonShapeBlock,
                    effects = buttonEffects,
                    layerBlock = { alpha = backdropAlphaProvider() },
                    onDrawSurface = if (glassEffectsOn) null else buttonOnDrawSurface,
                )
                .zIndex(0f),
        )
        Box(
            modifier = Modifier
                .size(buttonHeight)
                .clip(buttonShape)
                .then(interactiveHighlight.modifier)
                .then(interactiveHighlight.gestureModifier)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .zIndex(1f),
        )
        NexioIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer { rotationZ = iconRotation }
                .zIndex(2f),
            tint = if (isLightTheme) {
                Color.Black.copy(alpha = 0.85f)
            } else {
                Color.White.copy(alpha = 0.85f)
            },
        )
    }
}
