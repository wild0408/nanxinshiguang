package com.wild0408.nanxinshiguang.feature.settings.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousCapsule
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.BuildConfig
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.core.ui.components.withTabularNumbers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

private const val SHAKE_G_THRESHOLD = 2.3f
private const val SHAKE_COOLDOWN_MS = 1200L
private const val TILT_LOW_PASS_ALPHA = 0.14f

private class OverlayBoundsRef {
    var size: IntSize = IntSize.Zero
    var burstTriggered: Boolean = false
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutEasterEggOverlay(
    insights: EasterEggScheduleInsights?,
    anchorCenterInRoot: Offset? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val densityValue = density.density
    val scope = rememberCoroutineScope()

    var weatherMode by remember { mutableStateOf(EasterEggWeatherMode.STARRY) }
    var quoteIndex by remember { mutableIntStateOf(0) }
    var isDismissing by remember { mutableStateOf(false) }

    val revealProgress = remember { Animatable(0f) }
    val cardProgress = remember { Animatable(0f) }
    val chromeAlpha = remember { Animatable(0f) }

    val sensorTilt = remember { EasterEggSensorTilt() }
    val particleSystem = remember { EasterEggParticleSystem() }
    val boundsRef = remember { OverlayBoundsRef() }
    val revealClipPath = remember { Path() }

    val revealMarginPx = with(density) { 12.dp.toPx() }
    val cardShiftPx = with(density) { 18.dp.toPx() }
    val tiltTranslateXPx = with(density) { 10.dp.toPx() }
    val tiltTranslateYPx = with(density) { 8.dp.toPx() }

    fun resolveOrigin(width: Float, height: Float): Offset =
        anchorCenterInRoot ?: Offset(width * 0.5f, height * 0.24f)

    fun resolveMaxRadius(origin: Offset, width: Float, height: Float): Float {
        if (width <= 0f || height <= 0f) return 1400f
        val d1 = hypot(origin.x, origin.y)
        val d2 = hypot(width - origin.x, origin.y)
        val d3 = hypot(origin.x, height - origin.y)
        val d4 = hypot(width - origin.x, height - origin.y)
        return max(max(d1, d2), max(d3, d4)) + revealMarginPx
    }

    LaunchedEffect(Unit) {
        if (anchorCenterInRoot != null && !boundsRef.burstTriggered) {
            boundsRef.burstTriggered = true
            particleSystem.triggerOpeningBurst(anchorCenterInRoot, densityValue)
        }
        launch {
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
            )
        }
        launch {
            delay(140L)
            if (!isDismissing) {
                cardProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.80f,
                        stiffness = 320f,
                    ),
                )
            }
        }
        launch {
            delay(160L)
            if (!isDismissing) {
                chromeAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                )
            }
        }
    }

    fun requestDismiss() {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            val cardJob = launch {
                cardProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 160, easing = FastOutLinearInEasing),
                )
            }
            val chromeJob = launch {
                chromeAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 140, easing = FastOutLinearInEasing),
                )
            }
            cardJob.join()
            chromeJob.join()
            revealProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 380, easing = FastOutLinearInEasing),
            )
            onDismiss()
        }
    }

    val cycleWeather: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        weatherMode = weatherMode.next()
    }

    EasterEggAccelerometerController(
        context = context,
        tilt = sensorTilt,
        onShake = cycleWeather,
    )

    val quotes = rememberEasterEggQuotes(insights)
    val safeQuoteIndex = if (quotes.isEmpty()) 0 else quoteIndex % quotes.size
    val currentQuote = quotes.getOrElse(safeQuoteIndex) { "" }
    val pillShape = remember { ContinuousCapsule() }

    Dialog(
        onDismissRequest = { requestDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.apply {
                setDimAmount(0f)
                setWindowAnimations(0)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { measured ->
                    boundsRef.size = measured
                    if (!boundsRef.burstTriggered && measured.width > 0 && measured.height > 0) {
                        boundsRef.burstTriggered = true
                        val origin = resolveOrigin(measured.width.toFloat(), measured.height.toFloat())
                        particleSystem.triggerOpeningBurst(origin, densityValue)
                    }
                }
                .drawWithContent {
                    val progress = revealProgress.value
                    if (progress >= 0.999f) {
                        drawContent()
                    } else if (progress > 0.001f) {
                        val origin = resolveOrigin(size.width, size.height)
                        val radius = resolveMaxRadius(origin, size.width, size.height) * progress
                        revealClipPath.reset()
                        revealClipPath.addOval(
                            Rect(
                                left = origin.x - radius,
                                top = origin.y - radius,
                                right = origin.x + radius,
                                bottom = origin.y + radius,
                            ),
                        )
                        clipPath(revealClipPath) {
                            this@drawWithContent.drawContent()
                        }
                    }
                },
        ) {
            // Layer 1: Full-screen edge-to-edge live weather Canvas + touch stardust collector
            EasterEggFullScreenWeatherCanvas(
                mode = weatherMode,
                tilt = sensorTilt,
                particleSystem = particleSystem,
                revealProgressProvider = { revealProgress.value },
                revealOriginProvider = {
                    val s = boundsRef.size
                    resolveOrigin(s.width.toFloat(), s.height.toFloat())
                },
                maxRadiusProvider = {
                    val s = boundsRef.size
                    val w = s.width.toFloat()
                    val h = s.height.toFloat()
                    resolveMaxRadius(resolveOrigin(w, h), w, h)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(densityValue) {
                        detectTapGestures { offset ->
                            particleSystem.spawnTapBurst(offset, densityValue)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    .pointerInput(densityValue) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                particleSystem.resetDragAnchor()
                                particleSystem.spawnDragTrail(startOffset, densityValue)
                            },
                            onDragEnd = { particleSystem.resetDragAnchor() },
                            onDragCancel = { particleSystem.resetDragAnchor() },
                            onDrag = { change, _ ->
                                change.consume()
                                particleSystem.spawnDragTrail(change.position, densityValue)
                            },
                        )
                    },
            )

            // Layer 2: Safe-area inset-aware floating HUD & 3D holographic glass ticket
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top Bar: Observatory badge + 4 frosted pill weather tabs
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = chromeAlpha.value },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val weatherTitle = stringResource(weatherMode.titleRes)
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(Color(0x660B1120))
                            .border(0.75.dp, Color.White.copy(alpha = 0.22f), pillShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(pillShape)
                                .background(weatherMode.accentColor),
                        )
                        NexioText(
                            text = stringResource(R.string.about_easter_egg_observatory_badge, weatherTitle),
                            style = NexioTheme.textStyles.footnote1,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.94f),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(Color(0x5A0A101E))
                            .border(0.75.dp, Color.White.copy(alpha = 0.18f), pillShape)
                            .padding(horizontal = 5.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (item in EasterEggWeatherMode.entries) {
                            val selected = item == weatherMode
                            Box(
                                modifier = Modifier
                                    .clip(pillShape)
                                    .background(
                                        if (selected) {
                                            item.accentColor.copy(alpha = 0.28f)
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .border(
                                        width = if (selected) 0.75.dp else 0.dp,
                                        color = if (selected) {
                                            item.accentColor.copy(alpha = 0.65f)
                                        } else {
                                            Color.Transparent
                                        },
                                        shape = pillShape,
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = {
                                            if (item != weatherMode) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                weatherMode = item
                                            }
                                        },
                                    )
                                    .padding(horizontal = 13.dp, vertical = 5.dp),
                            ) {
                                NexioText(
                                    text = stringResource(item.tabLabelRes),
                                    style = NexioTheme.textStyles.footnote2,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = Color.White.copy(alpha = if (selected) 0.98f else 0.74f),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Center: Floating 3D Gravity-Parallax Holographic Frosted Glass Ticket Card
                HolographicTicketCard(
                    weatherMode = weatherMode,
                    insights = insights,
                    currentQuote = currentQuote,
                    sensorTilt = sensorTilt,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 356.dp)
                        .graphicsLayer {
                            val p = cardProgress.value
                            val scale = if (!isDismissing) {
                                0.86f + 0.14f * p
                            } else {
                                0.90f + 0.10f * p
                            }
                            scaleX = scale
                            scaleY = scale
                            alpha = p.coerceIn(0f, 1f)
                            cameraDistance = 18f * densityValue
                            rotationY = sensorTilt.tiltX * 9f
                            rotationX = -sensorTilt.tiltY * 7f + (1f - p) * 6f
                            translationX = sensorTilt.tiltX * tiltTranslateXPx
                            translationY = sensorTilt.tiltY * tiltTranslateYPx + (1f - p) * cardShiftPx
                        },
                )

                Spacer(modifier = Modifier.weight(1f))

                // Bottom Bar: Frosted secondary pill + glowing primary pill + hint
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 356.dp)
                        .graphicsLayer { alpha = chromeAlpha.value },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(pillShape)
                                .background(Color(0x7810182B))
                                .border(0.85.dp, Color.White.copy(alpha = 0.24f), pillShape)
                                .pressSpringClickable(
                                    pressedScale = 0.96f,
                                    hapticOnClick = false,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (quotes.isNotEmpty()) {
                                            quoteIndex = (quoteIndex + 1) % quotes.size
                                        }
                                    },
                                )
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = stringResource(R.string.about_easter_egg_action_next_quote),
                                style = NexioTheme.textStyles.body2,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.95f),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(pillShape)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            weatherMode.accentColor.copy(alpha = 0.92f),
                                            weatherMode.secondaryAccent.copy(alpha = 0.92f),
                                        ),
                                    ),
                                )
                                .border(0.85.dp, Color.White.copy(alpha = 0.42f), pillShape)
                                .pressSpringClickable(
                                    pressedScale = 0.96f,
                                    hapticOnClick = true,
                                    onClick = { requestDismiss() },
                                )
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NexioText(
                                text = stringResource(R.string.about_easter_egg_action_close),
                                style = NexioTheme.textStyles.body2,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0A1020),
                            )
                        }
                    }

                    NexioText(
                        text = stringResource(R.string.about_easter_egg_footer_hint),
                        style = NexioTheme.textStyles.footnote2,
                        color = Color.White.copy(alpha = 0.76f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HolographicTicketCard(
    weatherMode: EasterEggWeatherMode,
    insights: EasterEggScheduleInsights?,
    currentQuote: String,
    sensorTilt: EasterEggSensorTilt,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { ContinuousRoundedRectangle(28.dp) }
    val pillShape = remember { ContinuousCapsule() }
    val quoteShape = remember { ContinuousRoundedRectangle(16.dp) }
    val accent = weatherMode.accentColor
    val secondary = weatherMode.secondaryAccent

    Column(
        modifier = modifier
            .clip(cardShape)
            .background(Color(0x960F1524))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.14f),
                        Color.Transparent,
                        secondary.copy(alpha = 0.12f),
                    ),
                ),
            )
            .drawWithContent {
                drawContent()

                // Live shifting holographic diagonal specular sheen driven by tiltX/tiltY
                val tx = sensorTilt.tiltX
                val ty = sensorTilt.tiltY
                val w = size.width
                val h = size.height
                val sheenShiftX = tx * w * 0.48f
                val sheenShiftY = ty * h * 0.36f
                val start = Offset(w * 0.05f + sheenShiftX, -h * 0.15f + sheenShiftY)
                val end = Offset(w * 0.95f + sheenShiftX, h * 1.15f + sheenShiftY)
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.36f to Color.Transparent,
                            0.46f to accent.copy(alpha = 0.12f),
                            0.50f to Color.White.copy(alpha = 0.19f),
                            0.54f to secondary.copy(alpha = 0.11f),
                            0.64f to Color.Transparent,
                            1.0f to Color.Transparent,
                        ),
                        start = start,
                        end = end,
                    ),
                )

                // Live shifting 1.2dp holographic iridescent border
                val borderStroke = 1.2.dp.toPx()
                val inset = borderStroke / 2f
                val corner = 28.dp.toPx()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.44f),
                            accent.copy(alpha = 0.48f),
                            Color.White.copy(alpha = 0.12f),
                            secondary.copy(alpha = 0.46f),
                        ),
                        start = Offset(w * (0.2f + tx * 0.35f), h * (0.0f + ty * 0.25f)),
                        end = Offset(w * (0.8f - tx * 0.35f), h * (1.0f - ty * 0.25f)),
                    ),
                    topLeft = Offset(inset, inset),
                    size = Size(w - borderStroke, h - borderStroke),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = borderStroke),
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .padding(vertical = 18.dp),
    ) {
        // Ticket Upper Section: Header + Schedule Insight Chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NexioText(
                    text = stringResource(R.string.about_easter_egg_archive_title),
                    style = NexioTheme.textStyles.title3,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.96f),
                )
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(accent.copy(alpha = 0.18f))
                        .border(0.75.dp, accent.copy(alpha = 0.44f), pillShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    NexioText(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = NexioTheme.textStyles.footnote2.withTabularNumbers(),
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
            }

            if (insights != null && insights.totalCourses > 0) {
                ScheduleInsightsChips(insights = insights, accentColor = accent)
            }
        }

        // Ticket Stub Dashed Divider with Circular Side Notches
        TicketNotchDivider(
            accentColor = accent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
                .height(16.dp),
        )

        // Ticket Lower Section: Crossfading Quote Block
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .heightIn(min = 82.dp)
                .clip(quoteShape)
                .background(Color.White.copy(alpha = 0.07f))
                .border(0.6.dp, Color.White.copy(alpha = 0.14f), quoteShape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            AnimatedContent(
                targetState = currentQuote,
                transitionSpec = {
                    fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                },
                label = "easter_egg_quote",
            ) { quoteText ->
                NexioText(
                    text = quoteText,
                    style = NexioTheme.textStyles.body2.copy(lineHeight = 21.sp),
                    color = Color.White.copy(alpha = 0.92f),
                )
            }
        }
    }
}

@Composable
private fun TicketNotchDivider(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f) }
    Canvas(modifier = modifier) {
        val midY = size.height * 0.5f
        val notchRadius = 7.dp.toPx()

        drawLine(
            color = Color.White.copy(alpha = 0.24f),
            start = Offset(notchRadius + 6.dp.toPx(), midY),
            end = Offset(size.width - notchRadius - 6.dp.toPx(), midY),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = dashEffect,
        )

        // Subtle circular stub notches on left & right edges
        drawCircle(
            color = Color(0xCC060A16),
            radius = notchRadius,
            center = Offset(0f, midY),
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.34f),
            radius = notchRadius,
            center = Offset(0f, midY),
            style = Stroke(width = 1.dp.toPx()),
        )

        drawCircle(
            color = Color(0xCC060A16),
            radius = notchRadius,
            center = Offset(size.width, midY),
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.34f),
            radius = notchRadius,
            center = Offset(size.width, midY),
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleInsightsChips(
    insights: EasterEggScheduleInsights,
    accentColor: Color,
) {
    val chipShape = remember { ContinuousCapsule() }
    val chipBg = accentColor.copy(alpha = 0.14f)
    val chipBorder = accentColor.copy(alpha = 0.34f)

    val labels = buildList {
        add(stringResource(R.string.about_easter_egg_chip_courses, insights.totalCourses))
        insights.topBuilding?.let { building ->
            add(stringResource(R.string.about_easter_egg_chip_building, building))
        }
        if (insights.earlyMorningCount > 0) {
            add(stringResource(R.string.about_easter_egg_chip_early, insights.earlyMorningCount))
        }
        insights.busiestDayOfWeek?.let { day ->
            val dayLabel = weekdayShortLabel(day)
            if (dayLabel != null) {
                add(stringResource(R.string.about_easter_egg_chip_busiest, dayLabel))
            }
        }
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        for (label in labels) {
            Box(
                modifier = Modifier
                    .clip(chipShape)
                    .background(chipBg)
                    .border(width = 0.6.dp, color = chipBorder, shape = chipShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                NexioText(
                    text = label,
                    style = NexioTheme.textStyles.footnote2.withTabularNumbers(),
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.94f),
                )
            }
        }
    }
}

@Composable
private fun rememberEasterEggQuotes(insights: EasterEggScheduleInsights?): List<String> {
    val personalQuotes = buildList {
        if (insights != null && insights.totalCourses > 0) {
            val building = insights.topBuilding
            if (building != null) {
                add(
                    stringResource(
                        R.string.about_easter_egg_quote_courses_building,
                        insights.totalCourses,
                        building,
                    ),
                )
            } else {
                add(
                    stringResource(
                        R.string.about_easter_egg_quote_courses_only,
                        insights.totalCourses,
                        insights.totalWeeklySessions,
                    ),
                )
            }

            val earliestName = insights.earliestCourseName
            val earliestTime = insights.earliestStartTime
            if (earliestName != null && earliestTime != null) {
                add(
                    stringResource(
                        R.string.about_easter_egg_quote_earliest,
                        earliestTime,
                        earliestName,
                    ),
                )
            }

            if (insights.earlyMorningCount > 0) {
                add(
                    stringResource(
                        R.string.about_easter_egg_quote_early_warrior,
                        insights.earlyMorningCount,
                    ),
                )
            }

            val busiestDay = insights.busiestDayOfWeek
            val dayLabel = busiestDay?.let { weekdayShortLabel(it) }
            if (dayLabel != null && insights.busiestDaySessionCount > 0) {
                add(
                    stringResource(
                        R.string.about_easter_egg_quote_busiest,
                        dayLabel,
                        insights.busiestDaySessionCount,
                    ),
                )
            }
        }
    }

    val dispatches = listOf(
        stringResource(R.string.about_easter_egg_dispatch_1),
        stringResource(R.string.about_easter_egg_dispatch_2),
        stringResource(R.string.about_easter_egg_dispatch_3),
        stringResource(R.string.about_easter_egg_dispatch_4),
        stringResource(R.string.about_easter_egg_dispatch_5),
        stringResource(R.string.about_easter_egg_dispatch_6),
    )

    return personalQuotes + dispatches
}

@Composable
private fun weekdayShortLabel(dayOfWeek: Int): String? {
    val resId = when (dayOfWeek) {
        1 -> R.string.about_easter_egg_day_1
        2 -> R.string.about_easter_egg_day_2
        3 -> R.string.about_easter_egg_day_3
        4 -> R.string.about_easter_egg_day_4
        5 -> R.string.about_easter_egg_day_5
        6 -> R.string.about_easter_egg_day_6
        7 -> R.string.about_easter_egg_day_7
        else -> return null
    }
    return stringResource(resId)
}

@Composable
private fun EasterEggAccelerometerController(
    context: Context,
    tilt: EasterEggSensorTilt,
    onShake: () -> Unit,
) {
    val currentOnShake by rememberUpdatedState(onShake)

    DisposableEffect(context, tilt) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || accelerometer == null) {
            return@DisposableEffect onDispose {}
        }

        var filteredX = 0f
        var filteredY = 0f
        var lastShakeMs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val ax = event.values[0]
                val ay = event.values[1]
                val az = event.values[2]

                // Low-pass filtered tilt in -1f..1f (centered around comfortable ~25 deg viewing tilt)
                val targetX = (-ax / 5.5f).coerceIn(-1f, 1f)
                val targetY = ((ay - 4.0f) / 5.5f).coerceIn(-1f, 1f)
                filteredX += (targetX - filteredX) * TILT_LOW_PASS_ALPHA
                filteredY += (targetY - filteredY) * TILT_LOW_PASS_ALPHA
                tilt.tiltX = filteredX
                tilt.tiltY = filteredY

                // Simultaneous gentle shake detection to cycle weather mode
                val gx = ax / SensorManager.GRAVITY_EARTH
                val gy = ay / SensorManager.GRAVITY_EARTH
                val gz = az / SensorManager.GRAVITY_EARTH
                val gForce = sqrt(gx * gx + gy * gy + gz * gz)
                if (gForce > SHAKE_G_THRESHOLD) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeMs >= SHAKE_COOLDOWN_MS) {
                        lastShakeMs = now
                        currentOnShake()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }
}
