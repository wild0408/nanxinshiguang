package com.wild0408.nanxinshiguang.feature.bulletin.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wild0408.nanxinshiguang.core.network.CampusVpnGateway
import com.wild0408.nanxinshiguang.feature.bulletin.data.BulletinItem
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun BulletinDetailScreen(
    item: BulletinItem,
    onBack: () -> Unit,
    viewModel: BulletinDetailViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val vpnState by viewModel.vpnState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var attachmentPreview by remember { mutableStateOf<AttachmentPreview?>(null) }
    var decodedImages by remember(item.url) { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }
    var decodedImageBytes by remember(item.url) { mutableStateOf<Map<String, ByteArray>>(emptyMap()) }

    LaunchedEffect(item.url) {
        decodedImages = emptyMap()
        decodedImageBytes = emptyMap()
        viewModel.load(item)
    }

    LaunchedEffect(uiState.imageFiles) {
        val pending = uiState.imageFiles.filterKeys { it !in decodedImages }
        if (pending.isNotEmpty()) {
            val newlyDecoded = withContext(Dispatchers.IO) {
                val bitmaps = LinkedHashMap<String, ImageBitmap>()
                val rawBytes = LinkedHashMap<String, ByteArray>()
                pending.forEach { (url, file) ->
                    runCatching {
                        val bytes = file.readBytes()
                        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        if (bmp != null) {
                            bitmaps[url] = bmp
                            rawBytes[url] = bytes
                        }
                    }
                }
                bitmaps to rawBytes
            }
            if (newlyDecoded.first.isNotEmpty()) {
                decodedImages = decodedImages + newlyDecoded.first
                decodedImageBytes = decodedImageBytes + newlyDecoded.second
            }
        }
    }

    LaunchedEffect(uiState.downloadError) {
        uiState.downloadError?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearDownloadError()
        }
    }

    val screenState = remember(uiState.isLoading, uiState.detail, uiState.errorMessage, uiState.downloadingUrl) {
        BulletinDetailScreenState(
            isLoading = uiState.isLoading,
            detail = uiState.detail,
            errorMessage = uiState.errorMessage,
            downloadingAttachmentUrl = uiState.downloadingUrl,
        )
    }

    val actions = remember(item.url, onBack, viewModel, context) {
        BulletinDetailActions(
            onBack = onBack,
            onRefresh = { viewModel.load(item, force = true) },
            onOpenUrl = { url -> openInBrowser(context, url) },
            onShareArticle = { title, url -> shareBulletinLink(context, title, url) },
            onOpenAttachment = { attachment ->
                attachmentPreview = AttachmentPreview(attachment, null)
                viewModel.downloadAttachment(attachment) { file ->
                    attachmentPreview = AttachmentPreview(attachment, file)
                }
            },
            onShareAttachment = { attachment ->
                viewModel.downloadAttachment(attachment) { file ->
                    shareLocalAttachment(context, file, attachment.name)
                }
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BulletinDetailContent(
            uiState = screenState,
            actions = actions,
            item = item,
            images = decodedImages,
            imageBytes = decodedImageBytes,
            failedImageUrls = uiState.failedImageUrls,
            isVpnConnecting = vpnState is CampusVpnGateway.State.Connecting,
            onSaveImageBytes = { fileName, bytes, onResult ->
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching { saveBulletinImageToGallery(context, fileName, bytes) }.isSuccess
                    }
                    onResult(saved)
                }
            },
        )

        AttachmentPreviewSheet(
            preview = attachmentPreview,
            onDismiss = { attachmentPreview = null },
            onOpenExternal = { file ->
                val ext = attachmentPreview?.attachment?.extension.orEmpty()
                openLocalAttachment(context, file, ext)
            },
            onShare = { file ->
                val title = attachmentPreview?.attachment?.name.orEmpty()
                shareLocalAttachment(context, file, title)
            },
        )
    }
}

private fun saveBulletinImageToGallery(
    context: Context,
    displayName: String,
    bytes: ByteArray,
) {
    val mime = detectImageMime(bytes)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/南信时光")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("无法创建相册文件")
        try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IOException("无法写入相册文件")
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) },
                null,
                null,
            )
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    } else {
        val directory = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            "南信时光",
        )
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("无法创建图片目录")
        }
        val target = File(directory, displayName)
        target.writeBytes(bytes)
        MediaScannerConnection.scanFile(
            context,
            arrayOf(target.absolutePath),
            arrayOf(mime),
            null,
        )
    }
}

private fun detectImageMime(bytes: ByteArray): String {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    return options.outMimeType?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
}

private fun openInBrowser(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "未找到可用的浏览器应用", Toast.LENGTH_SHORT).show()
    }
}

private fun shareBulletinLink(context: Context, title: String, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, "$title\n$url")
    }
    context.startActivity(Intent.createChooser(intent, "分享公告"))
}

private fun openLocalAttachment(context: Context, file: File, ext: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase()) ?: "*/*"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "打开附件"))
    }.onFailure {
        Toast.makeText(context, "未找到可打开该附件的应用", Toast.LENGTH_SHORT).show()
    }
}

private fun shareLocalAttachment(context: Context, file: File, title: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享附件"))
    }.onFailure {
        Toast.makeText(context, "分享附件失败", Toast.LENGTH_SHORT).show()
    }
}
