package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.wild0408.nanxinshiguang.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Immutable
enum class EasterEggWeatherMode(
    @param:StringRes val titleRes: Int,
    @param:StringRes val tabLabelRes: Int,
    val accentColor: Color,
    val secondaryAccent: Color,
) {
    STARRY(
        titleRes = R.string.about_easter_egg_weather_starry,
        tabLabelRes = R.string.about_easter_egg_tab_starry,
        accentColor = Color(0xFF64E8D6),
        secondaryAccent = Color(0xFF8C7BFF),
    ),
    SUNNY(
        titleRes = R.string.about_easter_egg_weather_sunny,
        tabLabelRes = R.string.about_easter_egg_tab_sunny,
        accentColor = Color(0xFFFFD074),
        secondaryAccent = Color(0xFFFF916B),
    ),
    RAINY(
        titleRes = R.string.about_easter_egg_weather_rainy,
        tabLabelRes = R.string.about_easter_egg_tab_rainy,
        accentColor = Color(0xFF7BC8FA),
        secondaryAccent = Color(0xFF6B94FF),
    ),
    SNOWY(
        titleRes = R.string.about_easter_egg_weather_snowy,
        tabLabelRes = R.string.about_easter_egg_tab_snowy,
        accentColor = Color(0xFFB4D8FF),
        secondaryAccent = Color(0xFFE0F0FF),
    ),
    ;

    fun next(): EasterEggWeatherMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

/**
 * Plain state holder updated by accelerometer ticks and read strictly inside
 * `graphicsLayer {}` and `Canvas {}` draw scopes to avoid recomposition.
 */
internal class EasterEggSensorTilt {
    var tiltX by mutableFloatStateOf(0f)
    var tiltY by mutableFloatStateOf(0f)
}

/**
 * Lightweight mutable ring-buffer element for interactive touch stardust and ripples.
 */
internal class TouchParticle {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var bornTime: Float = 0f
    var lifeSeconds: Float = 0.85f
    var baseRadiusPx: Float = 4f
    var isRipple: Boolean = false
    var colorIndex: Int = 0
}

/**
 * Lightweight mutable element for the radial light-burst erupted from the app icon on open.
 */
internal class BurstParticle {
    var active: Boolean = false
    var originX: Float = 0f
    var originY: Float = 0f
    var angle: Float = 0f
    var speedPxPerSec: Float = 0f
    var bornTime: Float = 0f
    var lifeSeconds: Float = 0.72f
    var radiusPx: Float = 3.5f
    var colorIndex: Int = 0
}

internal class EasterEggParticleSystem(
    touchCapacity: Int = 96,
    burstCapacity: Int = 32,
) {
    val touchParticles: Array<TouchParticle> = Array(touchCapacity) { TouchParticle() }
    val burstParticles: Array<BurstParticle> = Array(burstCapacity) { BurstParticle() }

    private var touchCursor: Int = 0
    private var lastDragX: Float = Float.NaN
    private var lastDragY: Float = Float.NaN
    private val rng = Random(20260408)

    var currentTimeSeconds: Float = 0f

    fun triggerOpeningBurst(origin: Offset, density: Float) {
        val now = currentTimeSeconds
        val count = burstParticles.size
        for (i in 0 until count) {
            val p = burstParticles[i]
            val baseAngle = (i.toFloat() / count) * (2f * PI.toFloat())
            p.active = true
            p.originX = origin.x
            p.originY = origin.y
            p.angle = baseAngle + (rng.nextFloat() - 0.5f) * 0.18f
            p.speedPxPerSec = (210f + rng.nextFloat() * 340f) * density
            p.bornTime = now
            p.lifeSeconds = 0.52f + rng.nextFloat() * 0.34f
            p.radiusPx = (2.0f + rng.nextFloat() * 3.4f) * density
            p.colorIndex = i % 3
        }
    }

    fun spawnTapBurst(position: Offset, density: Float) {
        val now = currentTimeSeconds
        val ripple = nextTouchSlot()
        ripple.active = true
        ripple.x = position.x
        ripple.y = position.y
        ripple.vx = 0f
        ripple.vy = 0f
        ripple.bornTime = now
        ripple.lifeSeconds = 0.68f
        ripple.baseRadiusPx = 56f * density
        ripple.isRipple = true
        ripple.colorIndex = 0

        for (i in 0 until 8) {
            val p = nextTouchSlot()
            val angle = (i / 8f) * (2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.4f
            val speed = (38f + rng.nextFloat() * 76f) * density
            p.active = true
            p.x = position.x
            p.y = position.y
            p.vx = cos(angle) * speed
            p.vy = sin(angle) * speed - 14f * density
            p.bornTime = now
            p.lifeSeconds = 0.65f + rng.nextFloat() * 0.45f
            p.baseRadiusPx = (2.0f + rng.nextFloat() * 2.8f) * density
            p.isRipple = false
            p.colorIndex = i % 3
        }
    }

    fun resetDragAnchor() {
        lastDragX = Float.NaN
        lastDragY = Float.NaN
    }

    fun spawnDragTrail(position: Offset, density: Float) {
        val minDistPx = 10f * density
        if (!lastDragX.isNaN()) {
            val dx = position.x - lastDragX
            val dy = position.y - lastDragY
            if (dx * dx + dy * dy < minDistPx * minDistPx) return
        }
        lastDragX = position.x
        lastDragY = position.y

        val now = currentTimeSeconds
        for (i in 0 until 2) {
            val p = nextTouchSlot()
            val jitterAngle = rng.nextFloat() * (2f * PI.toFloat())
            val jitterRadius = rng.nextFloat() * 8f * density
            val driftSpeed = (14f + rng.nextFloat() * 34f) * density
            p.active = true
            p.x = position.x + cos(jitterAngle) * jitterRadius
            p.y = position.y + sin(jitterAngle) * jitterRadius
            p.vx = (rng.nextFloat() - 0.5f) * driftSpeed
            p.vy = -driftSpeed * (0.45f + rng.nextFloat() * 0.55f)
            p.bornTime = now
            p.lifeSeconds = 0.72f + rng.nextFloat() * 0.48f
            p.baseRadiusPx = (1.6f + rng.nextFloat() * 2.8f) * density
            p.isRipple = false
            p.colorIndex = (touchCursor + i) % 3
        }
    }

    private fun nextTouchSlot(): TouchParticle {
        val slot = touchParticles[touchCursor]
        touchCursor = (touchCursor + 1) % touchParticles.size
        return slot
    }
}

@Immutable
private data class WeatherParticleSeed(
    val x: Float,
    val y: Float,
    val speed: Float,
    val size: Float,
    val phase: Float,
    val alpha: Float,
    val tintIndex: Int,
)

private class WeatherCanvasScratch {
    val auroraPathPrimary = Path()
    val auroraPathSecondary = Path()
    val farMountainPath = Path()
    val midMountainPath = Path()
    val nearMountainPath = Path()
}

@Composable
internal fun EasterEggFullScreenWeatherCanvas(
    mode: EasterEggWeatherMode,
    tilt: EasterEggSensorTilt,
    particleSystem: EasterEggParticleSystem,
    revealProgressProvider: () -> Float,
    revealOriginProvider: () -> Offset,
    maxRadiusProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    var timeSeconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var startNanos = -1L
        while (true) {
            withFrameNanos { frameNanos ->
                if (startNanos < 0L) startNanos = frameNanos
                val elapsed = (frameNanos - startNanos) / 1_000_000_000f
                timeSeconds = elapsed
                particleSystem.currentTimeSeconds = elapsed
            }
        }
    }

    val particles = remember {
        val rng = Random(40801)
        List(96) { index ->
            WeatherParticleSeed(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                speed = 0.25f + rng.nextFloat() * 0.75f,
                size = 0.35f + rng.nextFloat() * 0.65f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.35f + rng.nextFloat() * 0.65f,
                tintIndex = index % 3,
            )
        }
    }
    val scratch = remember { WeatherCanvasScratch() }

    Canvas(modifier = modifier) {
        val t = timeSeconds
        val tx = tilt.tiltX
        val ty = tilt.tiltY

        when (mode) {
            EasterEggWeatherMode.STARRY -> drawStarryScene(t, tx, ty, particles, scratch)
            EasterEggWeatherMode.SUNNY -> drawSunnyScene(t, tx, ty, particles, scratch)
            EasterEggWeatherMode.RAINY -> drawRainyScene(t, tx, ty, particles, scratch)
            EasterEggWeatherMode.SNOWY -> drawSnowyScene(t, tx, ty, particles, scratch)
        }

        drawOpeningBurstParticles(t, mode, particleSystem.burstParticles)
        drawTouchParticles(t, mode, particleSystem.touchParticles)

        val reveal = revealProgressProvider()
        if (reveal in 0.004f..0.985f) {
            drawAuroraShockwaveRing(
                origin = revealOriginProvider(),
                radius = maxRadiusProvider() * reveal,
                progress = reveal,
                mode = mode,
            )
        }
    }
}

private fun DrawScope.drawStarryScene(
    t: Float,
    tx: Float,
    ty: Float,
    particles: List<WeatherParticleSeed>,
    scratch: WeatherCanvasScratch,
) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF050816),
                Color(0xFF0C1433),
                Color(0xFF181F4A),
                Color(0xFF232554),
            ),
        ),
    )

    // Subtle diagonal Milky Way nebula haze
    val nebulaCenter = Offset(
        x = size.width * 0.52f + tx * 24.dp.toPx(),
        y = size.height * 0.28f + ty * 16.dp.toPx(),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFF5D6BFF).copy(alpha = 0.16f),
                0.45f to Color(0xFF39C9B8).copy(alpha = 0.09f),
                1.0f to Color.Transparent,
            ),
            center = nebulaCenter,
            radius = size.maxDimension * 0.56f,
        ),
        radius = size.maxDimension * 0.56f,
        center = nebulaCenter,
    )

    // Twin flowing aurora ribbons with gravity parallax
    drawAuroraRibbon(
        path = scratch.auroraPathPrimary,
        baseY = size.height * 0.25f + ty * 14.dp.toPx(),
        thicknessPx = 110.dp.toPx(),
        phaseShift = t * 0.58f + tx * 0.45f,
        freq = 3.8f,
        ampPx = 26.dp.toPx(),
        topColor = Color(0xFF4CF0C8).copy(alpha = 0.24f),
        midColor = Color(0xFF6A8BFF).copy(alpha = 0.13f),
    )
    drawAuroraRibbon(
        path = scratch.auroraPathSecondary,
        baseY = size.height * 0.36f + ty * 20.dp.toPx(),
        thicknessPx = 92.dp.toPx(),
        phaseShift = -t * 0.42f + tx * 0.65f + 1.3f,
        freq = 2.9f,
        ampPx = 22.dp.toPx(),
        topColor = Color(0xFF9E7BFF).copy(alpha = 0.18f),
        midColor = Color(0xFF47D7E8).copy(alpha = 0.08f),
    )

    // 96 twinkling stars with depth parallax and occasional 4-point cross-glints
    val starShiftX = tx * 16.dp.toPx()
    val starShiftY = ty * 12.dp.toPx()
    for (i in particles.indices) {
        val p = particles[i]
        val twinkle = 0.30f + 0.70f * (0.5f + 0.5f * sin(t * (1.6f + p.speed * 2.4f) + p.phase))
        val depth = 0.45f + p.size * 0.8f
        val cx = ((p.x * size.width + starShiftX * depth) % size.width + size.width) % size.width
        val cy = p.y * size.height * 0.76f + starShiftY * depth * 0.5f
        val r = (0.75f + p.size * 1.65f).dp.toPx()
        val starColor = when (p.tintIndex) {
            0 -> Color(0xFFEAF4FF)
            1 -> Color(0xFFC4F5FF)
            else -> Color(0xFFFFEDC8)
        }
        val alpha = (twinkle * p.alpha).coerceIn(0f, 1f)
        drawCircle(
            color = starColor.copy(alpha = alpha),
            radius = r,
            center = Offset(cx, cy),
        )
        if (i % 7 == 0 && twinkle > 0.72f) {
            val glintLen = r * 3.4f
            val glintAlpha = (twinkle - 0.65f) * 1.4f * p.alpha
            drawLine(
                color = starColor.copy(alpha = glintAlpha.coerceIn(0f, 0.75f)),
                start = Offset(cx - glintLen, cy),
                end = Offset(cx + glintLen, cy),
                strokeWidth = 0.9.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = starColor.copy(alpha = glintAlpha.coerceIn(0f, 0.75f)),
                start = Offset(cx, cy - glintLen),
                end = Offset(cx, cy + glintLen),
                strokeWidth = 0.9.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }

    // Twin periodic diagonal shooting stars
    drawShootingStar(t = t, period = 4.2f, offsetFrac = 0.0f, originXFrac = 0.16f, originYFrac = 0.10f)
    drawShootingStar(t = t, period = 6.7f, offsetFrac = 0.55f, originXFrac = 0.44f, originYFrac = 0.06f)

    drawLongwangMountains(
        farColor = Color(0xFF1A2248).copy(alpha = 0.70f),
        midColor = Color(0xFF121936).copy(alpha = 0.86f),
        nearColor = Color(0xFF0A0F24).copy(alpha = 0.96f),
        ridgeHighlight = Color(0xFF64E8D6).copy(alpha = 0.16f),
        showBeacon = true,
        t = t,
        tx = tx,
        ty = ty,
        scratch = scratch,
    )
}

private fun DrawScope.drawAuroraRibbon(
    path: Path,
    baseY: Float,
    thicknessPx: Float,
    phaseShift: Float,
    freq: Float,
    ampPx: Float,
    topColor: Color,
    midColor: Color,
) {
    path.reset()
    val steps = 20
    path.moveTo(0f, baseY)
    for (s in 0..steps) {
        val frac = s / steps.toFloat()
        val x = frac * size.width
        val y = baseY +
            sin(frac * freq + phaseShift) * ampPx +
            cos(frac * (freq * 0.55f) - phaseShift * 0.7f) * (ampPx * 0.5f)
        path.lineTo(x, y)
    }
    path.lineTo(size.width, baseY + thicknessPx)
    path.lineTo(0f, baseY + thicknessPx)
    path.close()

    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(topColor, midColor, Color.Transparent),
            startY = baseY - ampPx,
            endY = baseY + thicknessPx,
        ),
    )
}

private fun DrawScope.drawShootingStar(
    t: Float,
    period: Float,
    offsetFrac: Float,
    originXFrac: Float,
    originYFrac: Float,
) {
    val phase = ((t / period) + offsetFrac) % 1f
    if (phase < 0.22f) {
        val u = phase / 0.22f
        val headX = size.width * (originXFrac + u * 0.54f)
        val headY = size.height * (originYFrac + u * 0.28f)
        val tailLen = 68.dp.toPx()
        val fade = sin(u * PI.toFloat())
        val tailStart = Offset(headX - tailLen, headY - tailLen * 0.52f)
        val head = Offset(headX, headY)
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, Color(0xFFEAF9FF).copy(alpha = 0.92f * fade)),
                start = tailStart,
                end = head,
            ),
            start = tailStart,
            end = head,
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.95f * fade),
            radius = 2.4.dp.toPx(),
            center = head,
        )
    }
}

private fun DrawScope.drawSunnyScene(
    t: Float,
    tx: Float,
    ty: Float,
    particles: List<WeatherParticleSeed>,
    scratch: WeatherCanvasScratch,
) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1F66C2),
                Color(0xFF4F98E2),
                Color(0xFF9AC9EE),
                Color(0xFFF3C284),
            ),
        ),
    )

    val sunCenter = Offset(
        x = size.width * 0.78f + tx * 22.dp.toPx(),
        y = size.height * 0.20f + ty * 14.dp.toPx(),
    )
    val pulse = 1f + 0.055f * sin(t * 1.3f)
    val sunRadius = size.minDimension * 0.62f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to Color(0xFFFFF8D6).copy(alpha = 0.96f),
                0.28f to Color(0xFFFFDC82).copy(alpha = 0.54f),
                0.65f to Color(0xFFFFB86C).copy(alpha = 0.16f),
                1.0f to Color.Transparent,
            ),
            center = sunCenter,
            radius = sunRadius,
        ),
        radius = sunRadius,
        center = sunCenter,
    )

    // Rotating sun rays
    for (i in 0 until 8) {
        val angle = t * 0.11f + i * (PI.toFloat() / 4f)
        val rayLen = size.maxDimension * 0.58f
        val rayEnd = Offset(
            x = sunCenter.x + cos(angle) * rayLen,
            y = sunCenter.y + sin(angle) * rayLen,
        )
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFFFF4C2).copy(alpha = 0.20f), Color.Transparent),
                start = sunCenter,
                end = rayEnd,
            ),
            start = sunCenter,
            end = rayEnd,
            strokeWidth = 22.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    // Soft drifting cirrus clouds
    for (i in 0 until 5) {
        val p = particles[i + 60]
        val cx = ((p.x + t * (0.008f + p.speed * 0.008f)) % 1.3f - 0.15f) * size.width + tx * 12.dp.toPx()
        val cy = (0.14f + p.y * 0.34f) * size.height + ty * 6.dp.toPx()
        val rx = (70f + p.size * 80f).dp.toPx()
        val ry = rx * 0.24f
        drawOval(
            color = Color.White.copy(alpha = 0.15f + p.alpha * 0.10f),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
        )
    }

    // Floating warm golden bokeh motes
    for (i in 0 until 36) {
        val p = particles[i]
        val px = ((p.x + t * 0.015f * p.speed + 0.025f * sin(t + p.phase)) % 1f + 1f) % 1f * size.width
        val py = ((p.y - t * 0.022f * p.speed) % 1f + 1f) % 1f * size.height * 0.88f
        val r = (3.0f + p.size * 7.5f).dp.toPx()
        val a = (0.12f + 0.18f * (0.5f + 0.5f * sin(t * 1.5f + p.phase))) * p.alpha
        drawCircle(
            color = Color(0xFFFFF6D1).copy(alpha = a),
            radius = r,
            center = Offset(px, py),
        )
    }

    drawLongwangMountains(
        farColor = Color(0xFF6B94BE).copy(alpha = 0.44f),
        midColor = Color(0xFF426E9A).copy(alpha = 0.64f),
        nearColor = Color(0xFF23476E).copy(alpha = 0.84f),
        ridgeHighlight = Color(0xFFFFE5A6).copy(alpha = 0.22f),
        showBeacon = false,
        t = t,
        tx = tx,
        ty = ty,
        scratch = scratch,
    )
}

private fun DrawScope.drawRainyScene(
    t: Float,
    tx: Float,
    ty: Float,
    particles: List<WeatherParticleSeed>,
    scratch: WeatherCanvasScratch,
) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF172536),
                Color(0xFF283E54),
                Color(0xFF3E5970),
                Color(0xFF547288),
            ),
        ),
    )

    // Drifting rain-cloud mist near top and valley fog near bottom
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0xFFD6EAF7).copy(alpha = 0.18f)),
            startY = size.height * 0.56f,
            endY = size.height,
        ),
    )

    drawLongwangMountains(
        farColor = Color(0xFF324B61).copy(alpha = 0.48f),
        midColor = Color(0xFF24394C).copy(alpha = 0.72f),
        nearColor = Color(0xFF162636).copy(alpha = 0.88f),
        ridgeHighlight = Color(0xFF9DD6F7).copy(alpha = 0.14f),
        showBeacon = false,
        t = t,
        tx = tx,
        ty = ty,
        scratch = scratch,
    )

    // 82 angled parallax rain streaks influenced slightly by tiltX
    val windSlant = 0.20f - tx * 0.12f
    for (i in 0 until 82) {
        val p = particles[i]
        val fallSpeed = 0.70f + p.speed * 0.95f
        val progress = (p.y + t * fallSpeed) % 1f
        val x = ((p.x - progress * windSlant * 0.8f) % 1f + 1f) % 1f * size.width
        val y = progress * (size.height + 36.dp.toPx()) - 18.dp.toPx()
        val len = (14f + p.size * 22f).dp.toPx()
        drawLine(
            color = Color(0xFFDCEEFB).copy(alpha = 0.18f + 0.34f * p.alpha),
            start = Offset(x, y),
            end = Offset(x - len * windSlant, y + len),
            strokeWidth = (0.75f + p.size * 0.95f).dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    // 10 expanding elliptical raindrop ripples near the lower foreground
    for (i in 0 until 10) {
        val p = particles[i + 82]
        val cycle = (t * (0.52f + p.speed * 0.28f) + p.phase) % 1f
        val cx = (0.08f + p.x * 0.84f) * size.width
        val cy = (0.78f + p.y * 0.16f) * size.height
        val rx = (5f + cycle * 24f).dp.toPx()
        val ry = rx * 0.30f
        drawOval(
            color = Color(0xFFE1F3FF).copy(alpha = (1f - cycle) * 0.34f),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

private fun DrawScope.drawSnowyScene(
    t: Float,
    tx: Float,
    ty: Float,
    particles: List<WeatherParticleSeed>,
    scratch: WeatherCanvasScratch,
) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF111E38),
                Color(0xFF233C66),
                Color(0xFF4B6D9B),
                Color(0xFF83A4C9),
            ),
        ),
    )

    // Soft frost halo near upper horizon
    val frostCenter = Offset(size.width * 0.5f + tx * 16.dp.toPx(), size.height * 0.22f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFD8ECFF).copy(alpha = 0.20f), Color.Transparent),
            center = frostCenter,
            radius = size.minDimension * 0.65f,
        ),
        radius = size.minDimension * 0.65f,
        center = frostCenter,
    )

    drawLongwangMountains(
        farColor = Color(0xFF7D9AC0).copy(alpha = 0.44f),
        midColor = Color(0xFFA9C2DF).copy(alpha = 0.56f),
        nearColor = Color(0xFFDCEAF8).copy(alpha = 0.72f),
        ridgeHighlight = Color.White.copy(alpha = 0.35f),
        showBeacon = false,
        t = t,
        tx = tx,
        ty = ty,
        scratch = scratch,
    )

    // 88 multi-size parallax snowflakes with sine sway + gentle tilt drift
    for (i in 0 until 88) {
        val p = particles[i]
        val fallSpeed = 0.06f + p.speed * 0.13f
        val py = ((p.y + t * fallSpeed) % 1f) * size.height
        val sway = sin(t * (0.8f + p.speed * 0.8f) + p.phase) * (12f + p.size * 14f).dp.toPx()
        val tiltDrift = tx * (18f + p.size * 20f).dp.toPx()
        val px = ((p.x * size.width + sway + tiltDrift) % size.width + size.width) % size.width
        val radius = (1.3f + p.size * 3.1f).dp.toPx()
        drawCircle(
            color = Color.White.copy(alpha = 0.34f + 0.58f * p.alpha),
            radius = radius,
            center = Offset(px, py),
        )
    }
}

private fun DrawScope.drawLongwangMountains(
    farColor: Color,
    midColor: Color,
    nearColor: Color,
    ridgeHighlight: Color,
    showBeacon: Boolean,
    t: Float,
    tx: Float,
    ty: Float,
    scratch: WeatherCanvasScratch,
) {
    val w = size.width
    val h = size.height
    val overscan = 32.dp.toPx()

    // Layer 1: Far distant range
    val farDx = tx * 8.dp.toPx()
    val farDy = ty * 4.dp.toPx()
    scratch.farMountainPath.apply {
        reset()
        moveTo(-overscan, h + overscan)
        lineTo(-overscan, h * 0.74f + farDy)
        quadraticTo(w * 0.22f + farDx, h * 0.62f + farDy, w * 0.48f + farDx, h * 0.71f + farDy)
        quadraticTo(w * 0.76f + farDx, h * 0.59f + farDy, w + overscan, h * 0.69f + farDy)
        lineTo(w + overscan, h + overscan)
        close()
    }
    drawPath(path = scratch.farMountainPath, color = farColor)

    // Layer 2: Mid Longwang ridge
    val midDx = tx * 16.dp.toPx()
    val midDy = ty * 8.dp.toPx()
    scratch.midMountainPath.apply {
        reset()
        moveTo(-overscan, h + overscan)
        lineTo(-overscan, h * 0.80f + midDy)
        quadraticTo(w * 0.26f + midDx, h * 0.68f + midDy, w * 0.55f + midDx, h * 0.78f + midDy)
        quadraticTo(w * 0.80f + midDx, h * 0.65f + midDy, w + overscan, h * 0.76f + midDy)
        lineTo(w + overscan, h + overscan)
        close()
    }
    drawPath(path = scratch.midMountainPath, color = midColor)

    if (showBeacon) {
        // Longwang Observatory dome silhouette + warm pulsing beacon + faint beam
        val domeCenter = Offset(w * 0.78f + midDx, h * 0.706f + midDy)
        val beaconAlpha = 0.48f + 0.52f * sin(t * 2.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFDF8A).copy(alpha = 0.34f * beaconAlpha), Color.Transparent),
                center = Offset(domeCenter.x, domeCenter.y - 7.dp.toPx()),
                radius = 22.dp.toPx(),
            ),
            radius = 22.dp.toPx(),
            center = Offset(domeCenter.x, domeCenter.y - 7.dp.toPx()),
        )
        drawCircle(
            color = Color(0xFF1A2548),
            radius = 6.5.dp.toPx(),
            center = domeCenter,
        )
        drawCircle(
            color = Color(0xFFFFDF8A).copy(alpha = 0.92f * beaconAlpha),
            radius = 2.2.dp.toPx(),
            center = Offset(domeCenter.x, domeCenter.y - 7.dp.toPx()),
        )
    }

    // Layer 3: Foreground silhouette
    val nearDx = tx * 25.dp.toPx()
    val nearDy = ty * 13.dp.toPx()
    scratch.nearMountainPath.apply {
        reset()
        moveTo(-overscan, h + overscan)
        lineTo(-overscan, h * 0.87f + nearDy)
        quadraticTo(w * 0.30f + nearDx, h * 0.77f + nearDy, w * 0.62f + nearDx, h * 0.85f + nearDy)
        quadraticTo(w * 0.86f + nearDx, h * 0.76f + nearDy, w + overscan, h * 0.84f + nearDy)
        lineTo(w + overscan, h + overscan)
        close()
    }
    drawPath(path = scratch.nearMountainPath, color = nearColor)
    drawPath(
        path = scratch.nearMountainPath,
        color = ridgeHighlight,
        style = Stroke(width = 1.dp.toPx()),
    )
}

private fun DrawScope.drawOpeningBurstParticles(
    t: Float,
    mode: EasterEggWeatherMode,
    particles: Array<BurstParticle>,
) {
    for (i in particles.indices) {
        val p = particles[i]
        if (!p.active) continue
        val age = t - p.bornTime
        if (age < 0f || age >= p.lifeSeconds) {
            if (age >= p.lifeSeconds) p.active = false
            continue
        }
        val u = age / p.lifeSeconds
        val eased = 1f - (1f - u) * (1f - u) * (1f - u)
        val dist = p.speedPxPerSec * p.lifeSeconds * eased
        val cx = p.originX + cos(p.angle) * dist
        val cy = p.originY + sin(p.angle) * dist
        val fade = (1f - u) * (1f - u * 0.35f)
        val color = particlePaletteColor(mode, p.colorIndex)

        drawCircle(
            color = color.copy(alpha = (fade * 0.38f).coerceIn(0f, 1f)),
            radius = p.radiusPx * (2.4f - u * 0.8f),
            center = Offset(cx, cy),
        )
        drawCircle(
            color = Color.White.copy(alpha = (fade * 0.92f).coerceIn(0f, 1f)),
            radius = p.radiusPx * (1f - u * 0.45f),
            center = Offset(cx, cy),
        )
    }
}

private fun DrawScope.drawTouchParticles(
    t: Float,
    mode: EasterEggWeatherMode,
    particles: Array<TouchParticle>,
) {
    for (i in particles.indices) {
        val p = particles[i]
        if (!p.active) continue
        val age = t - p.bornTime
        if (age < 0f || age >= p.lifeSeconds) {
            if (age >= p.lifeSeconds) p.active = false
            continue
        }
        val u = age / p.lifeSeconds
        val color = particlePaletteColor(mode, p.colorIndex)
        if (p.isRipple) {
            val eased = 1f - (1f - u) * (1f - u)
            val r = 6.dp.toPx() + p.baseRadiusPx * eased
            val alpha = ((1f - u) * 0.62f).coerceIn(0f, 1f)
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = r,
                center = Offset(p.x, p.y),
                style = Stroke(width = (1.8f * (1f - u * 0.5f)).dp.toPx()),
            )
        } else {
            val drag = 1f - u * 0.38f
            val cx = p.x + p.vx * age * drag
            val cy = p.y + p.vy * age * drag
            val fade = (1f - u) * (1f - u * 0.25f)
            val radius = p.baseRadiusPx * (1.1f - u * 0.6f)
            drawCircle(
                color = color.copy(alpha = (fade * 0.35f).coerceIn(0f, 1f)),
                radius = radius * 2.4f,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color.White.copy(alpha = (fade * 0.92f).coerceIn(0f, 1f)),
                radius = radius,
                center = Offset(cx, cy),
            )
        }
    }
}

private fun DrawScope.drawAuroraShockwaveRing(
    origin: Offset,
    radius: Float,
    progress: Float,
    mode: EasterEggWeatherMode,
) {
    if (radius <= 2f) return
    val ringFade = sin(progress.coerceIn(0f, 1f) * PI.toFloat()).coerceIn(0f, 1f)
    drawCircle(
        color = mode.secondaryAccent.copy(alpha = 0.34f * ringFade),
        radius = radius,
        center = origin,
        style = Stroke(width = 18.dp.toPx()),
    )
    drawCircle(
        color = mode.accentColor.copy(alpha = 0.68f * ringFade),
        radius = radius,
        center = origin,
        style = Stroke(width = 6.dp.toPx()),
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.82f * ringFade),
        radius = radius,
        center = origin,
        style = Stroke(width = 1.8.dp.toPx()),
    )
}

private fun particlePaletteColor(mode: EasterEggWeatherMode, index: Int): Color =
    when (index) {
        0 -> mode.accentColor
        1 -> mode.secondaryAccent
        else -> Color(0xFFFFF4D6)
    }
