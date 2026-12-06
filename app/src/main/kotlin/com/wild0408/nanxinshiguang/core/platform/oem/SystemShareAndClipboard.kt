package com.wild0408.nanxinshiguang.core.platform.oem

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import androidx.core.content.FileProvider
import java.io.File

/**
 * 系统剪贴板与跨设备分享（互传联盟 / 华为分享 / 系统分享面板）统一封装。
 */
object SystemShareAndClipboard {

    private const val SHARE_TEMP_DIR = "share_temp"

    /**
     * 写入系统剪贴板。
     *
     * 当 [sensitive] 为 `true` 时，在 Android 13+ 标记 `ClipDescription.EXTRA_IS_SENSITIVE`，
     * 避免 HyperOS / ColorOS / OriginOS / HarmonyOS 的剪贴板悬浮气泡及跨设备云剪贴板明文泄露敏感文本。
     */
    fun copyText(
        context: Context,
        label: String,
        text: String,
        sensitive: Boolean = false,
    ): Boolean {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        val clip = ClipData.newPlainText(label, text)
        if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        return runCatching {
            cm.setPrimaryClip(clip)
            true
        }.getOrDefault(false)
    }

    /**
     * 将文本内容写入应用私有分享缓存并通过 FileProvider 拉起系统分享面板。
     *
     * 天然兼容小米互传、OPPO 互传、vivo 互传、华为分享以及微信/QQ 发送。
     */
    fun shareTextFile(
        context: Context,
        fileName: String,
        mimeType: String,
        content: String,
        chooserTitle: String,
    ): Boolean {
        return runCatching {
            val dir = File(context.cacheDir, SHARE_TEMP_DIR).apply {
                if (!exists()) mkdirs()
            }
            // 清理 24 小时前的历史临时分享文件
            val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
            dir.listFiles()?.forEach { old ->
                if (old.isFile && old.lastModified() < cutoff) old.delete()
            }
            val file = File(dir, fileName)
            file.writeText(content, Charsets.UTF_8)

            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
