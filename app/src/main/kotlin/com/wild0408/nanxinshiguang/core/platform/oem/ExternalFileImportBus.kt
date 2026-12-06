package com.wild0408.nanxinshiguang.core.platform.oem

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 外部应用（QQ / 微信 / 文件管理）通过「用其他应用打开」或「分享到南信拾光」传入的文件类型。
 */
enum class IncomingFileKind {
    /** 课表 JSON 文件 */
    SCHEDULE_JSON,

    /** 统一门户加密通行密钥备份文件（.nskey / JSON 密钥包） */
    PORTAL_CREDENTIAL,

    /** 无法识别的文件 */
    UNKNOWN,
}

data class PendingIncomingFile(
    val kind: IncomingFileKind,
    val bytes: ByteArray,
    val displayName: String,
)

/**
 * 接收外部「用其他应用打开 / 分享」文件的单次消费通道。
 */
object ExternalFileImportBus {

    private const val MAX_FILE_BYTES = 4 * 1024 * 1024 // 4MB 安全上限

    private val _pendingScheduleJson = MutableStateFlow<String?>(null)
    val pendingScheduleJson: StateFlow<String?> = _pendingScheduleJson.asStateFlow()

    private val _pendingPortalKeyBytes = MutableStateFlow<ByteArray?>(null)
    val pendingPortalKeyBytes: StateFlow<ByteArray?> = _pendingPortalKeyBytes.asStateFlow()

    fun consumeScheduleJson(): String? {
        val value = _pendingScheduleJson.value
        _pendingScheduleJson.value = null
        return value
    }

    fun consumePortalKeyBytes(): ByteArray? {
        val value = _pendingPortalKeyBytes.value
        _pendingPortalKeyBytes.value = null
        return value
    }

    /**
     * 尝试解析外部传入的 ACTION_VIEW / ACTION_SEND Intent，并分发到对应页面的待导入通道。
     * @return 解析出的文件类型；若不是文件导入 Intent 返回 `null`。
     */
    fun handleIncomingIntent(context: Context, intent: Intent?): IncomingFileKind? {
        if (intent == null) return null
        val uri: Uri = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
            }
            else -> null
        } ?: return null

        val scheme = uri.scheme.orEmpty().lowercase()
        if (scheme != "content" && scheme != "file") return null

        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val data = input.readBytes()
                if (data.size > MAX_FILE_BYTES) null else data
            }
        }.getOrNull() ?: return IncomingFileKind.UNKNOWN

        val kind = classifyPayload(bytes, uri.lastPathSegment.orEmpty())
        when (kind) {
            IncomingFileKind.SCHEDULE_JSON -> {
                _pendingScheduleJson.value = String(bytes, Charsets.UTF_8)
            }
            IncomingFileKind.PORTAL_CREDENTIAL -> {
                _pendingPortalKeyBytes.value = bytes
            }
            IncomingFileKind.UNKNOWN -> Unit
        }
        return kind
    }

    /**
     * 根据文件内容结构与后缀区分「课表 JSON」还是「门户通行密钥备份文件」。
     */
    internal fun classifyPayload(bytes: ByteArray, fileNameHint: String = ""): IncomingFileKind {
        if (bytes.isEmpty()) return IncomingFileKind.UNKNOWN
        val text = runCatching { String(bytes, Charsets.UTF_8).trim() }.getOrNull() ?: return IncomingFileKind.UNKNOWN
        if (!text.startsWith("{")) return IncomingFileKind.UNKNOWN

        val lowerName = fileNameHint.lowercase()
        val looksLikePortalKey = lowerName.endsWith(".nskey") ||
            (text.contains("\"encryptedData\"") && text.contains("\"salt\"") && text.contains("\"iterations\"")) ||
            text.contains("\"passkey\"") && text.contains("\"iv\"")
        if (looksLikePortalKey) return IncomingFileKind.PORTAL_CREDENTIAL

        val looksLikeSchedule = text.contains("\"courses\"") &&
            (text.contains("\"timeSlots\"") || text.contains("\"config\"") || text.contains("\"day\""))
        if (looksLikeSchedule) return IncomingFileKind.SCHEDULE_JSON

        return IncomingFileKind.UNKNOWN
    }
}
