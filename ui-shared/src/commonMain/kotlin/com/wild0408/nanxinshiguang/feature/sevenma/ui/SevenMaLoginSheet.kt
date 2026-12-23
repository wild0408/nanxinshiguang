package com.wild0408.nanxinshiguang.feature.sevenma.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.ChevronForward
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.overscroll.overScrollVertical
import com.haooz.nexioui.scrolledge.LocalScrollEdgeState
import com.wild0408.nanxinshiguang.core.ui.components.desktopWheelScrollAndBounce
import com.haooz.nexioui.scrolledge.scrollEdge
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.textfield.TextField
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.platform.currentTimeMillis
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.platform.decodeImageBitmap
import com.wild0408.nanxinshiguang.core.ui.platform.rememberPlatformTopSystemBarInset
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCaptchaChallenge
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaCaptchaPoint
import com.wild0408.nanxinshiguang.uishared.resources.Res
import com.wild0408.nanxinshiguang.uishared.resources.action_close
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_captcha_decode_failed
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_captcha_default_tips
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_captcha_image_a11y
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_captcha_refresh
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_captcha_reset
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_captcha_selected_count
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_captcha_slider_hint
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_captcha_slider_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_captcha_submit
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_logging_in
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_login_button
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_login_sheet_hint
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_login_sheet_title
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_phone_label
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_send_sms
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_sending_sms
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_sms_code_label
import com.wild0408.nanxinshiguang.uishared.resources.sevenma_sms_countdown
import org.jetbrains.compose.resources.stringResource
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.math.roundToInt

private data class CaptchaTapMarker(
    val uiOffset: Offset,
    val point: SevenMaCaptchaPoint,
)

@Composable
fun SevenMaLoginSheet(
    show: Boolean,
    uiState: SevenMaUiState,
    onDismiss: () -> Unit,
    onUpdatePhoneInput: (String) -> Unit,
    onUpdateSmsCodeInput: (String) -> Unit,
    onRequestCaptchaAndSendSms: (String) -> Unit,
    onSubmitCaptchaPoints: (phone: String, points: List<SevenMaCaptchaPoint>, durationMs: Long) -> Unit,
    onLoginWithSms: (phone: String, code: String, onSuccess: () -> Unit) -> Unit,
) {
    val statusBarTop = rememberPlatformTopSystemBarInset()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = show,
        title = stringResource(Res.string.sevenma_login_sheet_title),
        dimBackground = true,
        onDismissRequest = onDismiss,
        startAction = {
            val backdrop = LocalSheetContentBackdrop.current
            val material = LocalSheetTopBarMaterial.current
            if (backdrop != null) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = stringResource(Res.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (LocalBlurBottomSheetContentExpanded.current) Modifier.fillMaxHeight()
                    else Modifier,
                )
                .desktopWheelScrollAndBounce()
                .scrollEdge(scrollState, overscroll = false)
                .overScrollVertical(edge = LocalScrollEdgeState.current)
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = statusBarTop + maxOf(navBarBottom, imeBottom) + 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(modifier = Modifier.height(68.dp))
            NexioText(
                text = stringResource(Res.string.sevenma_login_sheet_hint),
                style = NexioTheme.textStyles.footnote1,
                color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            )

            TextField(
                value = uiState.phoneInput,
                onValueChange = onUpdatePhoneInput,
                label = stringResource(Res.string.sevenma_phone_label),
                useLabelAsPlaceholder = true,
                singleLine = true,
                maxLength = 11,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    value = uiState.smsCodeInput,
                    onValueChange = onUpdateSmsCodeInput,
                    label = stringResource(Res.string.sevenma_sms_code_label),
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    maxLength = 8,
                    modifier = Modifier.weight(1f),
                )
                val smsBtnText = when {
                    uiState.isSendingSms -> stringResource(Res.string.sevenma_sending_sms)
                    uiState.smsCountdownSec > 0 -> stringResource(
                        Res.string.sevenma_sms_countdown,
                        uiState.smsCountdownSec,
                    )
                    else -> stringResource(Res.string.sevenma_send_sms)
                }
                NexioTextButton(
                    text = smsBtnText,
                    onClick = { onRequestCaptchaAndSendSms(uiState.phoneInput) },
                    enabled = !uiState.isSendingSms && uiState.smsCountdownSec == 0,
                    primary = false,
                )
            }

            val challenge = uiState.captchaChallenge
            if (challenge != null && !challenge.skipCaptcha) {
                SevenMaCaptchaPanel(
                    challenge = challenge,
                    submitting = uiState.isSendingSms,
                    loginError = uiState.loginError,
                    onRefresh = { onRequestCaptchaAndSendSms(uiState.phoneInput) },
                    onSubmit = { points, durationMs ->
                        onSubmitCaptchaPoints(uiState.phoneInput, points, durationMs)
                    },
                )
            }

            if (!uiState.loginError.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(ContinuousRoundedRectangle(12.dp))
                        .background(NexioTheme.colorScheme.error.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    NexioText(
                        text = uiState.loginError,
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.error,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            NexioTextButton(
                text = if (uiState.isLoggingIn) {
                    stringResource(Res.string.sevenma_logging_in)
                } else {
                    stringResource(Res.string.sevenma_login_button)
                },
                onClick = {
                    onLoginWithSms(uiState.phoneInput, uiState.smsCodeInput, onDismiss)
                },
                enabled = !uiState.isLoggingIn,
                primary = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SevenMaCaptchaPanel(
    challenge: SevenMaCaptchaChallenge,
    submitting: Boolean,
    loginError: String?,
    onRefresh: () -> Unit,
    onSubmit: (List<SevenMaCaptchaPoint>, Long) -> Unit,
) {
    val isSlider = challenge.type.equals("slider", ignoreCase = true) ||
        (challenge.sliderImageBase64.isNotBlank() && !challenge.type.equals("click", ignoreCase = true))

    val bgBitmap: ImageBitmap? = remember(challenge.token, challenge.backgroundImageBase64) {
        decodeBase64ImageBitmap(challenge.backgroundImageBase64)
    }
    val sliderBitmap: ImageBitmap? = remember(challenge.token, challenge.sliderImageBase64) {
        if (isSlider) decodeBase64ImageBitmap(challenge.sliderImageBase64) else null
    }
    val primaryColor = NexioTheme.colorScheme.primary

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isSlider && bgBitmap != null && sliderBitmap != null) {
                SevenMaSliderCaptchaContent(
                    challenge = challenge,
                    bgBitmap = bgBitmap,
                    sliderBitmap = sliderBitmap,
                    submitting = submitting,
                    loginError = loginError,
                    onRefresh = onRefresh,
                    onSubmit = onSubmit,
                )
            } else if (!isSlider && bgBitmap != null) {
                SevenMaClickCaptchaContent(
                    challenge = challenge,
                    decodedBitmap = bgBitmap,
                    submitting = submitting,
                    primaryColor = primaryColor,
                    onRefresh = onRefresh,
                    onSubmit = onSubmit,
                )
            } else {
                NexioText(
                    text = stringResource(Res.string.sevenma_captcha_decode_failed),
                    style = NexioTheme.textStyles.footnote1,
                    color = NexioTheme.colorScheme.error,
                )
                NexioTextButton(
                    text = stringResource(Res.string.sevenma_captcha_refresh),
                    onClick = onRefresh,
                    enabled = !submitting,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SevenMaSliderCaptchaContent(
    challenge: SevenMaCaptchaChallenge,
    bgBitmap: ImageBitmap,
    sliderBitmap: ImageBitmap,
    submitting: Boolean,
    loginError: String?,
    onRefresh: () -> Unit,
    onSubmit: (List<SevenMaCaptchaPoint>, Long) -> Unit,
) {
    val density = LocalDensity.current
    val primaryColor = NexioTheme.colorScheme.primary
    val currentSubmitting by rememberUpdatedState(submitting)
    val currentOnSubmit by rememberUpdatedState(onSubmit)

    var containerWidthPx by remember(challenge.token) { mutableIntStateOf(0) }
    var trackWidthPx by remember(challenge.token) { mutableIntStateOf(0) }
    var sliderOffsetPx by remember(challenge.token) { mutableFloatStateOf(0f) }

    LaunchedEffect(challenge.token, loginError) {
        sliderOffsetPx = 0f
    }

    val scale = containerWidthPx / bgBitmap.width.toFloat().coerceAtLeast(1f)
    val sliderPieceWidthPx = sliderBitmap.width * scale
    val sliderPieceHeightPx = sliderBitmap.height * scale
    val maxMovePx = (containerWidthPx - sliderPieceWidthPx).coerceAtLeast(1f)
    val progress = (sliderOffsetPx / maxMovePx).coerceIn(0f, 1f)

    val thumbWidthDp = 52.dp
    val thumbHeightDp = 42.dp
    val thumbInsetDp = 2.dp
    val thumbWidthPx = with(density) { thumbWidthDp.toPx() }
    val thumbInsetPx = with(density) { thumbInsetDp.toPx() }
    val effectiveTrackWidthPx = if (trackWidthPx > 0) trackWidthPx.toFloat() else containerWidthPx.toFloat()
    val maxThumbMovePx = (effectiveTrackWidthPx - thumbWidthPx - thumbInsetPx * 2f).coerceAtLeast(0f)
    val thumbOffsetPx = progress * maxThumbMovePx

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexioText(
            text = challenge.tips.ifBlank { stringResource(Res.string.sevenma_captcha_slider_title) },
            style = NexioTheme.textStyles.body2,
            fontWeight = FontWeight.SemiBold,
            color = NexioTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        NexioText(
            text = stringResource(Res.string.sevenma_captcha_refresh),
            style = NexioTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
            color = if (submitting) NexioTheme.colorScheme.onSurfaceVariantSummary else primaryColor,
            modifier = Modifier
                .clip(ContinuousRoundedRectangle(8.dp))
                .clickable(enabled = !submitting) {
                    sliderOffsetPx = 0f
                    onRefresh()
                }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }

    val aspect = bgBitmap.width.toFloat() / bgBitmap.height.toFloat().coerceAtLeast(1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(ContinuousRoundedRectangle(14.dp))
            .background(NexioTheme.colorScheme.secondaryContainer)
            .onSizeChanged { containerWidthPx = it.width },
    ) {
        Image(
            bitmap = bgBitmap,
            contentDescription = stringResource(Res.string.sevenma_captcha_image_a11y),
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
        if (containerWidthPx > 0) {
            val sliderWidthDp = with(density) { sliderPieceWidthPx.toDp() }
            val sliderHeightDp = with(density) { sliderPieceHeightPx.toDp() }
            Image(
                bitmap = sliderBitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            x = sliderOffsetPx.roundToInt(),
                            y = (challenge.sliderY * scale).roundToInt(),
                        )
                    }
                    .size(width = sliderWidthDp, height = sliderHeightDp),
            )
        }
    }

    val fillWidthDp = with(density) { (thumbOffsetPx + thumbWidthPx + thumbInsetPx).toDp() }
    val hintAlpha = (1f - progress * 3f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(ContinuousRoundedRectangle(23.dp))
            .background(NexioTheme.colorScheme.secondaryContainer)
            .onSizeChanged { trackWidthPx = it.width },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (sliderOffsetPx > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(fillWidthDp)
                    .background(primaryColor.copy(alpha = 0.16f)),
            )
        }

        NexioText(
            text = stringResource(Res.string.sevenma_captcha_slider_hint),
            style = NexioTheme.textStyles.footnote1,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(hintAlpha),
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(x = (thumbInsetPx + thumbOffsetPx).roundToInt(), y = 0) }
                .size(width = thumbWidthDp, height = thumbHeightDp)
                .clip(ContinuousRoundedRectangle(21.dp))
                .background(if (submitting) primaryColor.copy(alpha = 0.6f) else primaryColor)
                .pointerInput(challenge.token) {
                    var startTimeMs = 0L
                    val track = mutableListOf<SevenMaCaptchaPoint>()
                    detectHorizontalDragGestures(
                        onDragStart = {
                            if (currentSubmitting || containerWidthPx <= 0) return@detectHorizontalDragGestures
                            startTimeMs = currentTimeMillis()
                            sliderOffsetPx = 0f
                            track.clear()
                            track.add(SevenMaCaptchaPoint(x = 0, y = 0, t = 0L))
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            if (currentSubmitting || containerWidthPx <= 0) return@detectHorizontalDragGestures
                            change.consume()
                            val currentScale = containerWidthPx / bgBitmap.width.toFloat().coerceAtLeast(1f)
                            val currentMaxMove = (containerWidthPx - sliderBitmap.width * currentScale)
                                .coerceAtLeast(1f)
                            sliderOffsetPx = (sliderOffsetPx + dragAmount).coerceIn(0f, currentMaxMove)
                            val elapsed = (currentTimeMillis() - startTimeMs).coerceAtLeast(1L)
                            track.add(
                                SevenMaCaptchaPoint(
                                    x = (sliderOffsetPx / currentScale).roundToInt(),
                                    y = 0,
                                    t = elapsed,
                                ),
                            )
                        },
                        onDragEnd = {
                            if (currentSubmitting || containerWidthPx <= 0) return@detectHorizontalDragGestures
                            val currentScale = containerWidthPx / bgBitmap.width.toFloat().coerceAtLeast(1f)
                            val durationMs = (currentTimeMillis() - startTimeMs).coerceAtLeast(100L)
                            val finalX = (sliderOffsetPx / currentScale).roundToInt()
                            val last = track.lastOrNull()
                            if (last == null || last.x != finalX || last.t != durationMs) {
                                track.add(SevenMaCaptchaPoint(x = finalX, y = 0, t = durationMs))
                            }
                            currentOnSubmit(track.toList(), durationMs)
                        },
                        onDragCancel = {
                            sliderOffsetPx = 0f
                            track.clear()
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            NexioIcon(
                imageVector = NexioIcons.ChevronForward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SevenMaClickCaptchaContent(
    challenge: SevenMaCaptchaChallenge,
    decodedBitmap: ImageBitmap,
    submitting: Boolean,
    primaryColor: Color,
    onRefresh: () -> Unit,
    onSubmit: (List<SevenMaCaptchaPoint>, Long) -> Unit,
) {
    val markers = remember(challenge.token) { mutableStateListOf<CaptchaTapMarker>() }
    var startTimeMs by remember(challenge.token) { mutableLongStateOf(currentTimeMillis()) }
    var renderedSize by remember(challenge.token) { mutableStateOf(IntSize.Zero) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NexioText(
            text = challenge.tips.ifBlank { stringResource(Res.string.sevenma_captcha_default_tips) },
            style = NexioTheme.textStyles.body2,
            fontWeight = FontWeight.SemiBold,
            color = NexioTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        NexioText(
            text = stringResource(Res.string.sevenma_captcha_selected_count, markers.size),
            style = NexioTheme.textStyles.footnote1,
            color = primaryColor,
        )
    }

    val aspect = (decodedBitmap.width.toFloat() / decodedBitmap.height.toFloat())
        .coerceIn(0.6f, 4f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(12.dp))
            .background(NexioTheme.colorScheme.secondaryContainer)
            .onSizeChanged { renderedSize = it }
            .pointerInput(challenge.token, decodedBitmap) {
                detectTapGestures { offset ->
                    if (renderedSize.width <= 0 || renderedSize.height <= 0) return@detectTapGestures
                    if (markers.isEmpty()) {
                        startTimeMs = currentTimeMillis()
                    }
                    val elapsed = (currentTimeMillis() - startTimeMs).coerceAtLeast(1L)
                    val mappedX = (offset.x / renderedSize.width * decodedBitmap.width)
                        .roundToInt()
                        .coerceIn(0, decodedBitmap.width)
                    val mappedY = (offset.y / renderedSize.height * decodedBitmap.height)
                        .roundToInt()
                        .coerceIn(0, decodedBitmap.height)
                    markers.add(
                        CaptchaTapMarker(
                            uiOffset = offset,
                            point = SevenMaCaptchaPoint(
                                x = mappedX,
                                y = mappedY,
                                t = elapsed,
                            ),
                        ),
                    )
                }
            },
    ) {
        Image(
            bitmap = decodedBitmap,
            contentDescription = stringResource(Res.string.sevenma_captcha_image_a11y),
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize(),
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            markers.forEach { marker ->
                drawCircle(
                    color = primaryColor.copy(alpha = 0.28f),
                    radius = 17.dp.toPx(),
                    center = marker.uiOffset,
                )
                drawCircle(
                    color = primaryColor,
                    radius = 12.dp.toPx(),
                    center = marker.uiOffset,
                )
                drawCircle(
                    color = Color.White,
                    radius = 12.dp.toPx(),
                    center = marker.uiOffset,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
        val density = LocalDensity.current
        markers.forEachIndexed { index, marker ->
            val offsetX = with(density) { (marker.uiOffset.x - 10.dp.toPx()).toDp() }
            val offsetY = with(density) { (marker.uiOffset.y - 10.dp.toPx()).toDp() }
            Box(
                modifier = Modifier
                    .padding(start = offsetX.coerceAtLeast(0.dp), top = offsetY.coerceAtLeast(0.dp)),
                contentAlignment = Alignment.Center,
            ) {
                NexioText(
                    text = (index + 1).toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        NexioTextButton(
            text = stringResource(Res.string.sevenma_captcha_reset),
            onClick = {
                markers.clear()
                startTimeMs = currentTimeMillis()
            },
            enabled = !submitting,
            modifier = Modifier.weight(1f),
        )
        NexioTextButton(
            text = stringResource(Res.string.sevenma_captcha_refresh),
            onClick = {
                markers.clear()
                onRefresh()
            },
            enabled = !submitting,
            modifier = Modifier.weight(1f),
        )
        NexioTextButton(
            text = stringResource(Res.string.sevenma_captcha_submit),
            onClick = {
                val totalDuration = (currentTimeMillis() - startTimeMs).coerceAtLeast(300L)
                onSubmit(markers.map { it.point }, totalDuration)
            },
            enabled = !submitting && markers.isNotEmpty(),
            primary = true,
            modifier = Modifier.weight(1.2f),
        )
    }
}

@OptIn(ExperimentalEncodingApi::class)
private fun decodeBase64ImageBitmap(rawBase64: String): ImageBitmap? {
    val cleaned = rawBase64.trim()
        .substringAfter("base64,", rawBase64.trim())
        .replace("\r", "")
        .replace("\n", "")
        .trim()
    if (cleaned.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(cleaned)
        decodeImageBitmap(bytes)
    }.getOrNull()
}
