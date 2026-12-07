package com.wild0408.nanxinshiguang.feature.sevenma.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.haooz.nexioui.blurbottomsheet.BlurBottomSheet
import com.haooz.nexioui.blurbottomsheet.LocalBlurBottomSheetContentExpanded
import com.haooz.nexioui.blurbottomsheet.LocalSheetContentBackdrop
import com.haooz.nexioui.blurbottomsheet.LocalSheetTopBarMaterial
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.text.NexioText
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.R
import com.wild0408.nanxinshiguang.core.ui.components.NexioIcon
import com.wild0408.nanxinshiguang.core.ui.components.NexioTextButton
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import com.wild0408.nanxinshiguang.core.ui.components.pressSpringClickable
import com.wild0408.nanxinshiguang.feature.sevenma.data.SevenMaSigner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun SevenMaQrScanOverlay(
    show: Boolean,
    onDismiss: () -> Unit,
    onCarNumberScanned: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val scanLock = remember { AtomicBoolean(false) }

    val invalidQrToast = stringResource(R.string.sevenma_qr_invalid)
    val galleryNotFoundToast = stringResource(R.string.sevenma_qr_gallery_not_found)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(show) {
        if (show) {
            scanLock.set(false)
            torchEnabled = false
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
            hasCameraPermission = granted
            if (!granted) {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        } else {
            torchEnabled = false
            boundCamera?.cameraControl?.enableTorch(false)
        }
    }

    fun handleQrPayload(rawText: String) {
        val carNumber = SevenMaSigner.extractCarNumber(rawText)
        if (carNumber == null) {
            ToastManager.show(invalidQrToast)
            scanLock.set(false)
            return
        }
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        torchEnabled = false
        boundCamera?.cameraControl?.enableTorch(false)
        onCarNumberScanned(carNumber)
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val decoded = withContext(Dispatchers.Default) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.let(::decodeSevenMaQrFromBitmap)
                    }
                }.getOrNull()
            }
            if (decoded.isNullOrBlank()) {
                ToastManager.show(galleryNotFoundToast)
            } else {
                scanLock.set(true)
                handleQrPayload(decoded)
            }
        }
    }

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BlurBottomSheet(
        show = show,
        title = stringResource(R.string.sevenma_qr_scan_title),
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
                    contentDescription = stringResource(R.string.action_close),
                    backdropAlpha = material.backdropAlpha,
                    shadowAlpha = material.shadowAlpha,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
    ) {
        if (!show) return@BlurBottomSheet
        val expanded = LocalBlurBottomSheetContentExpanded.current

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (expanded) Modifier.fillMaxHeight() else Modifier.height(500.dp)),
        ) {
            if (hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0E0E10)),
                ) {
                    SevenMaQrCameraPreview(
                        lifecycleOwner = lifecycleOwner,
                        onCameraBound = { boundCamera = it },
                        onQrDetected = { raw ->
                            if (scanLock.compareAndSet(false, true)) {
                                scope.launch { handleQrPayload(raw) }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )

                    SevenMaQrViewfinderOverlay(
                        accentColor = NexioTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxSize(),
                    )

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp)
                            .padding(bottom = statusBarTop + navBarBottom + 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val torchBg by animateColorAsState(
                            targetValue = if (torchEnabled) NexioTheme.colorScheme.primary
                            else Color.Black.copy(alpha = 0.56f),
                            animationSpec = tween(200),
                            label = "sevenMaTorchBg",
                        )
                        SevenMaScannerPillButton(
                            iconRes = R.drawable.electricity_24px,
                            label = stringResource(
                                if (torchEnabled) R.string.sevenma_qr_torch_off else R.string.sevenma_qr_torch_on,
                            ),
                            containerColor = torchBg,
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                boundCamera?.cameraControl?.enableTorch(next)
                            },
                        )
                        SevenMaScannerPillButton(
                            iconRes = R.drawable.image_24px,
                            label = stringResource(R.string.sevenma_qr_gallery),
                            containerColor = Color.Black.copy(alpha = 0.56f),
                            onClick = { galleryLauncher.launch("image/*") },
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(NexioTheme.colorScheme.surface)
                        .padding(horizontal = 24.dp)
                        .padding(top = 80.dp, bottom = navBarBottom + 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(NexioTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NexioIcon(
                            imageVector = ImageVector.vectorResource(R.drawable.qr_code_scanner_24px),
                            contentDescription = null,
                            tint = NexioTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    NexioText(
                        text = stringResource(R.string.sevenma_qr_permission_title),
                        style = NexioTheme.textStyles.title4,
                        fontWeight = FontWeight.SemiBold,
                        color = NexioTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    NexioText(
                        text = stringResource(R.string.sevenma_qr_permission_desc),
                        style = NexioTheme.textStyles.footnote1,
                        color = NexioTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    NexioTextButton(
                        text = stringResource(R.string.sevenma_qr_grant_camera),
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        primary = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    NexioTextButton(
                        text = stringResource(R.string.sevenma_qr_gallery),
                        onClick = { galleryLauncher.launch("image/*") },
                        primary = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SevenMaScannerPillButton(
    iconRes: Int,
    label: String,
    containerColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(ContinuousRoundedRectangle(22.dp))
            .background(containerColor)
            .pressSpringClickable(pressedScale = 0.94f, hapticOnClick = true, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        NexioIcon(
            imageVector = ImageVector.vectorResource(iconRes),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(17.dp),
        )
        NexioText(
            text = label,
            style = NexioTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            color = Color.White,
        )
    }
}

@Composable
private fun SevenMaQrViewfinderOverlay(
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "sevenMaQrScanLine")
    val scanProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sevenMaQrLinePos",
    )

    Canvas(
        modifier = modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        val frameSize = 216.dp.toPx().coerceAtMost(size.minDimension * 0.62f)
        val left = (size.width - frameSize) / 2f
        val top = (size.height - frameSize) / 2f - 10.dp.toPx()
        val cornerRadius = 22.dp.toPx()

        drawRect(color = Color.Black.copy(alpha = 0.44f))
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(frameSize, frameSize),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            blendMode = BlendMode.Clear,
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(left, top),
            size = Size(frameSize, frameSize),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = 1.dp.toPx()),
        )

        val strokeW = 3.dp.toPx()
        val seg = 20.dp.toPx()
        val inset = 1.dp.toPx()
        val r = left + frameSize
        val b = top + frameSize

        drawLine(accentColor, Offset(left + cornerRadius, top + inset), Offset(left + cornerRadius + seg, top + inset), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(left + inset, top + cornerRadius), Offset(left + inset, top + cornerRadius + seg), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(r - cornerRadius - seg, top + inset), Offset(r - cornerRadius, top + inset), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(r - inset, top + cornerRadius), Offset(r - inset, top + cornerRadius + seg), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(left + cornerRadius, b - inset), Offset(left + cornerRadius + seg, b - inset), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(left + inset, b - cornerRadius - seg), Offset(left + inset, b - cornerRadius), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(r - cornerRadius - seg, b - inset), Offset(r - cornerRadius, b - inset), strokeW, StrokeCap.Round)
        drawLine(accentColor, Offset(r - inset, b - cornerRadius - seg), Offset(r - inset, b - cornerRadius), strokeW, StrokeCap.Round)

        val lineMargin = 18.dp.toPx()
        val scanY = top + lineMargin + (frameSize - lineMargin * 2) * scanProgress
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    accentColor.copy(alpha = 0.85f),
                    Color.White.copy(alpha = 0.95f),
                    accentColor.copy(alpha = 0.85f),
                    Color.Transparent,
                ),
                startX = left + lineMargin,
                endX = r - lineMargin,
            ),
            start = Offset(left + lineMargin, scanY),
            end = Offset(r - lineMargin, scanY),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun SevenMaQrCameraPreview(
    lifecycleOwner: LifecycleOwner,
    onCameraBound: (Camera) -> Unit,
    onQrDetected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val reader = remember {
        MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
        }
    }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener(
                {
                    runCatching {
                        val cameraProvider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                            .also { imageAnalysis ->
                                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                    decodeSevenMaQrFromImageProxy(imageProxy, reader)?.let(onQrDetected)
                                    imageProxy.close()
                                }
                            }
                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            analysis,
                        )
                        onCameraBound(camera)
                    }
                },
                ContextCompat.getMainExecutor(ctx),
            )
            previewView
        },
    )
}

private fun decodeSevenMaQrFromImageProxy(image: ImageProxy, reader: MultiFormatReader): String? {
    val plane = image.planes.firstOrNull() ?: return null
    val buffer = plane.buffer
    val data = ByteArray(buffer.remaining())
    buffer.get(data)
    val rowStride = plane.rowStride
    val width = image.width
    val height = image.height
    val yData = if (rowStride == width) {
        data
    } else {
        ByteArray(width * height).also { dst ->
            for (row in 0 until height) {
                val srcOffset = row * rowStride
                if (srcOffset + width <= data.size) {
                    System.arraycopy(data, srcOffset, dst, row * width, width)
                }
            }
        }
    }
    return try {
        val source = PlanarYUVLuminanceSource(yData, width, height, 0, 0, width, height, false)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decodeWithState(bitmap)?.text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
    }
}

private fun decodeSevenMaQrFromBitmap(bitmap: Bitmap): String? {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    val reader = MultiFormatReader().apply {
        setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
    }
    return try {
        val source = RGBLuminanceSource(width, height, pixels)
        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source)))?.text
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
    }
}
