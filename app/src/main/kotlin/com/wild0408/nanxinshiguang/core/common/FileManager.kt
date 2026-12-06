package com.wild0408.nanxinshiguang.core.common

import android.graphics.BitmapFactory
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "FileManager"

/**
 * 全局统一文件与平台资源管理器接口
 * 负责解耦底层 OS 文件系统，提供简洁的原生风格 API
 */
interface FileManager {
    /**
     * 唤起系统图片选择器
     */
    fun pickImage()

    /**
     * 唤起系统文件导入器（如导入课程表 .json / .ics 备份）
     * @param allowedExtensions 允许的文件后缀名（如 "json", "ics"）
     */
    fun importFile(allowedExtensions: List<String> = emptyList())

    /**
     * 唤起系统文件导出/保存器（如导出备份文件）
     * @param defaultFileName 默认文件名（如 "schedule_backup.json"）
     * @param bytes 要保存的文件二进制数据
     */
    fun exportFile(defaultFileName: String, bytes: ByteArray)
}

/**
 * 平台文件/资源回调监听器
 */
data class FileManagerCallbacks(
    val onImagePicked: ((ImageBitmap?) -> Unit)? = null,
    val onFileImported: ((bytes: ByteArray?, fileName: String?) -> Unit)? = null,
    val onFileExported: ((success: Boolean) -> Unit)? = null
)

class AndroidFileManager(
    private val onPickImage: () -> Unit,
    private val onImportFile: (List<String>) -> Unit,
    private val onExportFile: (String, ByteArray) -> Unit
) : FileManager {
    override fun pickImage() = onPickImage()
    override fun importFile(allowedExtensions: List<String>) = onImportFile(allowedExtensions)
    override fun exportFile(defaultFileName: String, bytes: ByteArray) = onExportFile(defaultFileName, bytes)
}

/**
 * 在 Composable 中 remember 并获取全局 FileManager 实例
 * 业务页面只需调用此函数，传入需要的回调即可
 */
@Composable
fun rememberFileManager(callbacks: FileManagerCallbacks): FileManager {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 使用 rememberUpdatedState 保证在重绘时始终能拿到最新的回调
    val currentCallbacks by rememberUpdatedState(callbacks)

    // 1. 图片选择器 (PickVisualMedia)
    val imageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) {
            currentCallbacks.onImagePicked?.invoke(null)
            return@rememberLauncherForActivityResult
        }
        scope.launch(Dispatchers.IO) {
            val bitmap = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            } catch (e: Exception) {
                AppLog.e(TAG, "文件操作失败", e)
                null
            }
            withContext(Dispatchers.Main) {
                currentCallbacks.onImagePicked?.invoke(bitmap)
            }
        }
    }

    // 2. 文件导入器 (GetContent)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) {
            currentCallbacks.onFileImported?.invoke(null, null)
            return@rememberLauncherForActivityResult
        }
        scope.launch(Dispatchers.IO) {
            val bytes = try {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (e: Exception) {
                AppLog.e(TAG, "文件读取失败", e)
                null
            }
            withContext(Dispatchers.Main) {
                currentCallbacks.onFileImported?.invoke(bytes, uri.lastPathSegment)
            }
        }
    }

    // 3. 文件导出器 (CreateDocument)
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val bytesToWrite = pendingExportBytes
        if (uri == null || bytesToWrite == null) {
            currentCallbacks.onFileExported?.invoke(false)
            return@rememberLauncherForActivityResult
        }
        scope.launch(Dispatchers.IO) {
            val success = try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(bytesToWrite)
                }
                true
            } catch (e: Exception) {
                AppLog.e(TAG, "文件写入失败", e)
                false
            }
            pendingExportBytes = null
            withContext(Dispatchers.Main) {
                currentCallbacks.onFileExported?.invoke(success)
            }
        }
    }

    return remember {
        AndroidFileManager(
            onPickImage = {
                imageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onImportFile = { extensions ->
                // 如果传入了限定后缀（如 json），转换对应的 mimeType，否则降级为 */*
                val mimeType = if (extensions.isNotEmpty()) {
                    MimeTypeMap.getSingleton().getMimeTypeFromExtension(extensions.first().lowercase()) ?: "*/*"
                } else {
                    "*/*"
                }
                importLauncher.launch(mimeType)
            },
            onExportFile = { fileName, bytes ->
                pendingExportBytes = bytes
                exportLauncher.launch(fileName)
            }
        )
    }
}
