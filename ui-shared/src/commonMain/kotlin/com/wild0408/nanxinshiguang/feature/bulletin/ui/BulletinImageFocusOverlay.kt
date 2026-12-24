package com.wild0408.nanxinshiguang.feature.bulletin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.haooz.nexioui.icon.NexioIcons
import com.haooz.nexioui.icon.extended.Close
import com.haooz.nexioui.icon.extended.Ok
import com.haooz.nexioui.iconbutton.IconButton
import com.haooz.nexioui.progressindicator.CircularProgressIndicator
import com.haooz.nexioui.progressindicator.ProgressIndicatorDefaults
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.GlassBackdrop
import com.haooz.softglass.shape.ContinuousRoundedRectangle
import com.wild0408.nanxinshiguang.core.ui.components.ToastManager
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** 公告图片在共享根坐标系中的测量边界（像素），用于聚焦 / 收起动画的起点。 */
internal data class ImageFocusBounds(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

private enum class ImageSaveState {
    Idle,
    Saving,
    Saved,
    Failed,
}

/**
 * 信息公告图片聚焦预览浮层（对齐 Android `BulletinImageFocusOverlay`，并补充缩放手势）：
 * - 从正文缩略图边界弹簧过渡到屏幕居中适配，关闭时原路收回；
 * - 背景遮罩渐显 + 页面退焦模糊（由外层 `underlayBlur` 驱动）；
 * - 双指缩放 / 双击放大 / 放大后拖动查看，单击图片显隐工具按钮；
 * - 点击遮罩、关闭按钮或系统返回键收起；
 * - 右上角保存 / 分享按钮复用宿主 `saveFileBytes`（iOS 为系统分享面板）。
 */
@Composable
@OptIn(ExperimentalComposeUiApi::class)
internal fun BulletinImageFocusOverlay(
    image: ImageBitmap?,
    imageKey: String?,
    visible: Boolean,
    sourceBounds: ImageFocusBounds?,
    backdrop: GlassBackdrop,
    canSave: Boolean,
    onSave: ((onResult: (Boolean) -> Unit) -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val displayImage = image ?: return
    val density = LocalDensity.current

    var expanded by remember(imageKey) { mutableStateOf(false) }
    var controlsVisible by remember(imageKey) { mutableStateOf(true) }
    var showControls by remember(imageKey) { mutableStateOf(false) }
    var saveState by remember(imageKey) { mutableStateOf(ImageSaveState.Idle) }
    var zoom by remember(imageKey) { mutableFloatStateOf(1f) }
    var pan by remember(imageKey) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(visible, imageKey) {
        expanded = visible
        if (!visible) {
            zoom = 1f
            pan = Offset.Zero
            controlsVisible = true
            saveState = ImageSaveState.Idle
        }
    }
    LaunchedEffect(expanded, imageKey) {
        showControls = false
        if (expanded) {
            delay(80)
            showControls = true
        }
    }
    LaunchedEffect(saveState) {
        when (saveState) {
            ImageSaveState.Saved -> {
                ToastManager.show("图片已保存")
            }
            ImageSaveState.Failed -> {
                ToastManager.show("保存失败，请重试")
                delay(1_200)
                saveState = ImageSaveState.Idle
            }
            else -> Unit
        }
    }
    LaunchedEffect(imageKey) {
        saveState = ImageSaveState.Idle
    }

    BackHandler(enabled = visible) {
        onDismiss()
    }

    fun requestSave() {
        if (saveState == ImageSaveState.Saving || saveState == ImageSaveState.Saved) return
        val save = onSave ?: return
        saveState = ImageSaveState.Saving
        save { ok ->
            saveState = if (ok) ImageSaveState.Saved else ImageSaveState.Failed
        }
    }

    val buttonLabel = when (saveState) {
        ImageSaveState.Idle, ImageSaveState.Failed -> "保存图片"
        ImageSaveState.Saving -> "正在保存图片"
        ImageSaveState.Saved -> "图片已保存"
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = "公告图片聚焦预览" },
    ) {
        val rootWidth = with(density) { maxWidth.toPx() }
        val rootHeight = with(density) { maxHeight.toPx() }
        val horizontalInset = with(density) { 16.dp.toPx() }
        val verticalInset = with(density) { 48.dp.toPx() }
        val availableWidth = (rootWidth - horizontalInset * 2).coerceAtLeast(1f)
        val availableHeight = (rootHeight - verticalInset * 2).coerceAtLeast(1f)
        val bitmapAspect = displayImage.width.toFloat() / displayImage.height.toFloat()
        val imageAspect = bitmapAspect.takeIf { it.isFinite() && it > 0f }
            ?: (availableWidth / availableHeight)
        val targetWidth = minOf(availableWidth, availableHeight * imageAspect)
        val targetHeight = targetWidth / imageAspect
        val targetBounds = ImageFocusBounds(
            left = (rootWidth - targetWidth) / 2f,
            top = (rootHeight - targetHeight) / 2f,
            width = targetWidth,
            height = targetHeight,
        )
        val validSource = sourceBounds?.takeIf { it.width > 0f && it.height > 0f }
        val startBounds = validSource ?: targetBounds

        val transition = updateTransition(targetState = expanded, label = "公告图片聚焦")
        val springSpec: FiniteAnimationSpec<Float> = spring(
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
            if (it) 0.72f else 0f
        }

        // 背景遮罩：点击空白区域收起预览
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(enabled = visible, onClick = onDismiss),
        )

        // 聚焦图片本体：外层负责位置 / 尺寸过渡与裁剪，内层负责缩放与拖动
        Box(
            modifier = Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .size(
                    width = with(density) { width.toDp() },
                    height = with(density) { height.toDp() },
                )
                .clip(ContinuousRoundedRectangle(18.dp))
                .background(NexioTheme.colorScheme.surface.copy(alpha = 0.08f))
                .pointerInput(targetWidth, targetHeight) {
                    detectTransformGestures { _, panChange, zoomChange, _ ->
                        val nextZoom = (zoom * zoomChange).coerceIn(1f, 4f)
                        val maxX = targetWidth * (nextZoom - 1f) / 2f
                        val maxY = targetHeight * (nextZoom - 1f) / 2f
                        pan = Offset(
                            x = (pan.x + panChange.x).coerceIn(-maxX, maxX),
                            y = (pan.y + panChange.y).coerceIn(-maxY, maxY),
                        )
                        zoom = nextZoom
                        if (nextZoom <= 1.001f) {
                            pan = Offset.Zero
                        }
                    }
                }
                .pointerInput(imageKey) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = {
                            if (zoom > 1f) {
                                zoom = 1f
                                pan = Offset.Zero
                            } else {
                                zoom = 2.5f
                                pan = Offset.Zero
                            }
                        },
                    )
                },
        ) {
            Image(
                bitmap = displayImage,
                contentDescription = "公告大图",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = pan.x
                        translationY = pan.y
                    },
            )
        }

        // 顶部工具按钮：关闭（左侧）与保存（右侧）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                ),
        ) {
            AnimatedVisibility(
                visible = showControls && controlsVisible,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                enter = fadeIn() + scaleIn(initialScale = 0.88f) + slideInVertically { -it / 7 },
                exit = fadeOut() + scaleOut(targetScale = 0.88f) + slideOutVertically { -it / 7 },
            ) {
                IconButton(
                    onClick = onDismiss,
                    backdrop = backdrop,
                    icon = NexioIcons.Close,
                    contentDescription = "关闭图片预览",
                    performHapticFeedback = false,
                    backdropAlpha = 1f,
                    shadowAlpha = 1f,
                    modifier = Modifier.size(52.dp),
                )
            }

            if (canSave && onSave != null) {
                AnimatedVisibility(
                    visible = showControls && controlsVisible,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    enter = fadeIn() + scaleIn(initialScale = 0.88f) + slideInVertically { -it / 7 },
                    exit = fadeOut() + scaleOut(targetScale = 0.88f) + slideOutVertically { -it / 7 },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        IconButton(
                            onClick = { requestSave() },
                            backdrop = backdrop,
                            icon = when (saveState) {
                                ImageSaveState.Saved -> NexioIcons.Ok
                                else -> DownloadImageIcon
                            },
                            contentDescription = buttonLabel,
                            enabled = saveState != ImageSaveState.Saving &&
                                saveState != ImageSaveState.Saved,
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
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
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

/**
 * 根据图片字节魔数（优先）与 URL 后缀推断导出文件扩展名。
 */
internal fun detectBulletinImageExtension(url: String, bytes: ByteArray): String {
    fun byteAt(index: Int): Int = bytes[index].toInt() and 0xFF

    if (bytes.size >= 4 &&
        byteAt(0) == 0x89 && byteAt(1) == 0x50 && byteAt(2) == 0x4E && byteAt(3) == 0x47
    ) {
        return "png"
    }
    if (bytes.size >= 3 && byteAt(0) == 0xFF && byteAt(1) == 0xD8 && byteAt(2) == 0xFF) {
        return "jpg"
    }
    if (bytes.size >= 6 &&
        byteAt(0) == 0x47 && byteAt(1) == 0x49 && byteAt(2) == 0x46
    ) {
        return "gif"
    }
    if (bytes.size >= 12 &&
        byteAt(0) == 0x52 && byteAt(1) == 0x49 && byteAt(2) == 0x46 && byteAt(3) == 0x46 &&
        byteAt(8) == 0x57 && byteAt(9) == 0x45 && byteAt(10) == 0x42 && byteAt(11) == 0x50
    ) {
        return "webp"
    }
    if (bytes.size >= 2 && byteAt(0) == 0x42 && byteAt(1) == 0x4D) {
        return "bmp"
    }
    val pathExtension = url
        .substringBefore('#')
        .substringBefore('?')
        .substringAfterLast('/')
        .substringAfterLast('.', "")
        .lowercase()
    return when (pathExtension) {
        "png" -> "png"
        "jpg", "jpeg" -> "jpg"
        "gif" -> "gif"
        "webp" -> "webp"
        "bmp" -> "bmp"
        "heic" -> "heic"
        else -> "jpg"
    }
}

/** 生成公告图片导出文件名（安全、无路径片段，带时间戳避免覆盖）。 */
internal fun bulletinImageExportFileName(
    url: String,
    bytes: ByteArray,
    timestamp: Long,
): String = "nanxinshiguang_bulletin_${timestamp}.${detectBulletinImageExtension(url, bytes)}"
