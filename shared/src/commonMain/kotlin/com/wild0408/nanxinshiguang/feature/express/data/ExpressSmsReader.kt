package com.wild0408.nanxinshiguang.feature.express.data

/**
 * 跨平台短信收件箱读取契约：
 * - Android 由 `AndroidExpressSmsReader` 查询 `Telephony.Sms.Inbox`；
 * - Desktop / iOS / 鸿蒙使用 [NoOpExpressSmsReader]，支持剪贴板批量粘贴解析与手工录入。
 */
sealed interface ExpressSmsReadResult {
    data class Success(val messages: List<RawSmsMessage>) : ExpressSmsReadResult
    data object PermissionDenied : ExpressSmsReadResult
    data class Failure(val message: String) : ExpressSmsReadResult
}

interface ExpressSmsReader {
    fun hasReadPermission(): Boolean
    suspend fun readInboxSince(sinceMillis: Long, maxCount: Int = 1000): ExpressSmsReadResult
}

object NoOpExpressSmsReader : ExpressSmsReader {
    override fun hasReadPermission(): Boolean = false

    override suspend fun readInboxSince(sinceMillis: Long, maxCount: Int): ExpressSmsReadResult =
        ExpressSmsReadResult.PermissionDenied
}
