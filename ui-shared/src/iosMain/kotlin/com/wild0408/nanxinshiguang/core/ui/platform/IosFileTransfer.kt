@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.wild0408.nanxinshiguang.core.ui.platform

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSURL
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSData
import platform.UIKit.UIViewController
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite
import platform.posix.memcpy

private const val FALLBACK_EXPORT_FILE_NAME = "nanxinshiguang-portal-key.json"

/**
 * 清理建议文件名，仅保留安全的文件名部分：
 * 去掉目录片段、控制字符与常见路径/平台非法字符，避免写入临时文件时发生路径穿越。
 */
internal fun sanitizeExportFileName(suggestedFileName: String): String {
    val base = suggestedFileName
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .trim()
    val cleaned = buildString {
        base.forEach { ch ->
            append(
                when {
                    ch.code < 0x20 || ch.code == 0x7F -> '_'
                    ch in "/\\:*?\"<>|" -> '_'
                    else -> ch
                },
            )
        }
    }.trim('.', ' ')
    return cleaned.take(120).ifBlank { FALLBACK_EXPORT_FILE_NAME }
}

/** 将字节写入 NSTemporaryDirectory() 下的临时文件，成功返回绝对路径。 */
internal fun writeTempExportFile(fileName: String, bytes: ByteArray): String? {
    val tempDir = NSTemporaryDirectory().trimEnd('/')
    if (tempDir.isEmpty()) return null
    val path = "$tempDir/$fileName"
    val manager = NSFileManager.defaultManager
    // 先删除同名旧临时文件，避免残留内容或 createFileAtPath 因文件已存在而失败。
    manager.removeItemAtPath(path, null)
    return if (writeBytesToFile(path, bytes)) path else null
}

/** 删除临时文件（失败可忽略）。 */
internal fun deleteTempFile(path: String) {
    runCatching { NSFileManager.defaultManager.removeItemAtPath(path, null) }
}

/**
 * 读取文档选择器返回的 URL。若该 URL 需要安全作用域授权，按系统要求成对调用
 * startAccessingSecurityScopedResource/stopAccessingSecurityScopedResource。
 */
internal fun readBytesFromPickedUrl(url: NSURL): ByteArray? {
    val scopedAccess = url.startAccessingSecurityScopedResource()
    return try {
        val path = url.path ?: return null
        NSFileManager.defaultManager.contentsAtPath(path)?.toByteArray()
    } catch (_: Throwable) {
        null
    } finally {
        if (scopedAccess) {
            url.stopAccessingSecurityScopedResource()
        }
    }
}

private fun writeBytesToFile(path: String, bytes: ByteArray): Boolean {
    val file = fopen(path, "wb") ?: return false
    return try {
        if (bytes.isEmpty()) {
            true
        } else {
            val written = bytes.usePinned { pinned ->
                fwrite(pinned.addressOf(0), 1uL, bytes.size.toULong(), file)
            }
            written == bytes.size.toULong()
        }
    } catch (_: Throwable) {
        false
    } finally {
        fclose(file)
    }
}

private fun NSData.toByteArray(): ByteArray {
    val byteCount = length.toInt()
    if (byteCount <= 0) return ByteArray(0)
    val source = bytes ?: return ByteArray(0)
    val out = ByteArray(byteCount)
    out.usePinned { pinned ->
        memcpy(pinned.addressOf(0), source, length)
    }
    return out
}

/**
 * UIDocumentPickerDelegate 的实现。UIKit 的 `UIDocumentPickerViewController.delegate` 是弱引用，
 * 因此调用方（IosPlatformUiHost）必须持有本对象的强引用直到回调触发；内部用一次性保护避免重复回调。
 */
internal class IosDocumentPickerDelegate(
    private val onResult: (NSURL?) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {
    private var finished = false

    private fun finish(url: NSURL?) {
        if (finished) return
        finished = true
        onResult(url)
    }

    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>,
    ) {
        finish(didPickDocumentsAtURLs.firstOrNull() as? NSURL)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        finish(null)
    }
}

/** 统一切回主线程再触发业务回调（UIKit 回调本身在主线程，此处确保契约一致）。 */
internal fun dispatchOnMain(block: () -> Unit) {
    dispatch_async(dispatch_get_main_queue()) {
        block()
    }
}

/** 从根控制器出发沿 presentedViewController 链找到最顶层可展示的控制器。 */
internal fun UIViewController.topMostPresentedViewController(): UIViewController {
    var current = this
    while (true) {
        current = current.presentedViewController ?: return current
    }
}
