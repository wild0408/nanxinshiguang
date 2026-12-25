package com.wild0408.nanxinshiguang.feature.bulletin.ui.image

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.roundToInt

/** Image bounds in the shared Compose root, measured in pixels. */
internal data class ImageFocusBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

@Composable
internal fun BulletinImageFocusOverlay(
    file: File?,
    visible: Boolean,
    sourceBounds: ImageFocusBounds?,
    backdrop: GlassBackdrop,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val displayFile = file ?: return

    var expanded by remember(displayFile) { mutableStateOf(false) }
    var showSaveButton by remember(displayFile) { mutableStateOf(false) }
    var saveState by remember(displayFile) { mutableStateOf(ImageSaveState.Idle) }

    LaunchedEffect(visible, displayFile) {
        expanded = visible
    }
    LaunchedEffect(expanded, displayFile) {
        showSaveButton = false
        if (expanded) {
            delay(80)
            showSaveButton = true
        }
    }
    LaunchedEffect(saveState) {
        when (saveState) {
            ImageSaveState.Saved -> Toast.makeText(context, "已保存到相册", Toast.LENGTH_SHORT).show()
            ImageSaveState.Failed -> {
                Toast.makeText(context, "保存失败，请重试", Toast.LENGTH_SHORT).show()
                delay(1_200)
                saveState = ImageSaveState.Idle
            }
            else -> Unit
        }
    }

    BackHandler(enabled = visible) {
        onDismiss()
    }

    fun performSave() {
        if (saveState == ImageSaveState.Saving || saveState == ImageSaveState.Saved) return
        saveState = ImageSaveState.Saving
        scope.launch {
            runCatching { saveBulletinImageToGallery(context, displayFile) }
                .onSuccess {
                    saveState = ImageSaveState.Saved
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                }
                .onFailure {
                    saveState = ImageSaveState.Failed
                }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) performSave() else saveState = ImageSaveState.Failed
    }

    fun requestSave() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            performSave()
        }
    }

    val buttonLabel = when (saveState) {
        ImageSaveState.Idle, ImageSaveState.Failed -> "保存图片"
        ImageSaveState.Saving -> "正在保存图片"
        ImageSaveState.Saved -> "图片已保存"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val rootWidth = with(density) { maxWidth.toPx() }
        val rootHeight = with(density) { maxHeight.toPx() }
        val horizontalInset = with(density) { 16.dp.toPx() }
        val verticalInset = with(density) { 48.dp.toPx() }
        val availableWidth = (rootWidth - horizontalInset * 2).coerceAtLeast(1f)
        val availableHeight = (rootHeight - verticalInset * 2).coerceAtLeast(1f)
        val validSource = sourceBounds?.takeIf { it.width > 0f && it.height > 0f }
        val imageAspect = validSource?.let { it.width / it.height }
            ?.takeIf { it.isFinite() && it > 0f }
            ?: (availableWidth / availableHeight)
        val targetWidth = minOf(availableWidth, availableHeight * imageAspect)
        val targetHeight = targetWidth / imageAspect
        val targetBounds = ImageFocusBounds(
            left = (rootWidth - targetWidth) / 2f,
            top = (rootHeight - targetHeight) / 2f,
            width = targetWidth,
            height = targetHeight,
        )
        val startBounds = validSource ?: targetBounds

        val transition = updateTransition(targetState = expanded, label = "iOS 风格图片聚焦")
        val springSpec: androidx.compose.animation.core.FiniteAnimationSpec<Float> = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        )
        val left by transition.animateFloat(
            transitionSpec = { springSpec },
            label = "聚焦图片横向位置",
        ) {
            if (it) targetBounds.left else startBounds.left
        }
        val top by transition.animateFloat(
            transitionSpec = { springSpec },
            label = "聚焦图片纵向位置",
        ) {
            if (it) targetBounds.top else startBounds.top
        }
        val width by transition.animateFloat(
            transitionSpec = { springSpec },
            label = "聚焦图片宽度",
        ) {
            if (it) targetBounds.width else startBounds.width
        }
        val height by transition.animateFloat(
            transitionSpec = { springSpec },
            label = "聚焦图片高度",
        ) {
            if (it) targetBounds.height else startBounds.height
        }
        val scrimAlpha by transition.animateFloat(
            transitionSpec = { springSpec },
            label = "聚焦背景遮罩",
        ) {
            if (it) 0.62f else 0f
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(enabled = visible, onClick = onDismiss),
        )

        Box(
            modifier = Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .size(
                    width = with(density) { width.toDp() },
                    height = with(density) { height.toDp() },
                )
                .clip(ContinuousRoundedRectangle(18.dp))
                .background(NexioTheme.colorScheme.surface.copy(alpha = 0.08f))
                .semantics { contentDescription = "公告图片聚焦预览" },
        ) {
            AsyncImage(
                model = displayFile,
                contentDescription = "公告大图",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )

            AnimatedVisibility(
                visible = showSaveButton,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
                enter = fadeIn() + scaleIn(initialScale = 0.88f) +
                    slideInVertically { -it / 7 },
                exit = fadeOut() + scaleOut(targetScale = 0.88f) +
                    slideOutVertically { -it / 7 },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            requestSave()
                        },
                        backdrop = backdrop,
                        icon = when (saveState) {
                            ImageSaveState.Saved -> NexioIcons.Ok
                            else -> DownloadImageIcon
                        },
                        contentDescription = buttonLabel,
                        enabled = saveState != ImageSaveState.Saving && saveState != ImageSaveState.Saved,
                        performHapticFeedback = false,
                        backdropAlpha = 1f,
                        shadowAlpha = 1f,
                        modifier = Modifier.size(52.dp),
                    )
                    if (saveState == ImageSaveState.Saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(1.dp),
                            size = 27.dp,
                            strokeWidth = 2.dp,
                            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                                foregroundColor = NexioTheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            }
        }
    }
}

private enum class ImageSaveState {
    Idle,
    Saving,
    Saved,
    Failed,
}

private suspend fun saveBulletinImageToGallery(
    context: Context,
    source: File,
): Uri = withContext(Dispatchers.IO) {
    val mime = detectImageMime(source)
    val extension = MimeTypeMap.getSingleton()
        .getExtensionFromMimeType(mime)
        ?.lowercase()
        ?: "jpg"
    val displayName = "nanxinshiguang_${System.currentTimeMillis()}.$extension"
    val resolver = context.contentResolver

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/南信时光",
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("无法创建相册文件")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IOException("无法写入相册文件")
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                null,
                null,
            )
            uri
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    } else {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("未获得保存图片权限")
        }
        val directory = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "南信时光",
        )
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("无法创建图片目录")
        }
        val target = File(directory, displayName)
        source.inputStream().use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(target.absolutePath),
            arrayOf(mime),
            null,
        )
        Uri.fromFile(target)
    }
}

private fun detectImageMime(file: File): String {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, options)
    return options.outMimeType?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
}

private val DownloadImageIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DownloadImage",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
        ) {
            moveTo(12f, 4f)
            lineTo(12f, 14f)
            moveTo(8f, 11f)
            lineTo(12f, 15f)
            lineTo(16f, 11f)
            moveTo(5f, 19f)
            lineTo(19f, 19f)
        }
    }.build()
}
