package com.wild0408.nanxinshiguang.feature.settings.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
import com.wild0408.nanxinshiguang.core.common.AppLog
import java.io.File

private const val TAG = "UpdateApkInstaller"
private const val APK_UPDATES_DIR_NAME = "apk_updates"
private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
private const val STALE_PART_AGE_MS = 24L * 60L * 60L * 1000L
private const val STALE_APK_AGE_MS = 7L * 24L * 60L * 60L * 1000L

data class ApkArchiveInfo(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
)

sealed class InstallLaunchResult {
    data object Launched : InstallLaunchResult()
    data object NeedsUnknownSourcesPermission : InstallLaunchResult()
    data class Failed(val message: String) : InstallLaunchResult()
}

object UpdateApkInstaller {

    fun getUpdatesDir(context: Context): File {
        return File(context.cacheDir, APK_UPDATES_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    /**
     * 解析本地 APK 的包名与版本号，用于安装前的包体合法性校验。
     */
    @Suppress("DEPRECATION")
    fun inspectApk(context: Context, apkFile: File): ApkArchiveInfo? {
        if (!apkFile.isFile || apkFile.length() <= 0L) return null
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0L),
                )
            } else {
                pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            } ?: return@runCatching null

            ApkArchiveInfo(
                packageName = info.packageName.orEmpty(),
                versionCode = PackageInfoCompat.getLongVersionCode(info),
                versionName = info.versionName.orEmpty(),
            )
        }.onFailure { error ->
            AppLog.e(TAG, "解析安装包元数据失败: ${apkFile.name}", error)
        }.getOrNull()
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return runCatching {
            context.packageManager.canRequestPackageInstalls()
        }.getOrDefault(true)
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        )
    }

    /**
     * 调起系统安装包安装器。
     * 若未授予「安装未知应用」权限，返回 [InstallLaunchResult.NeedsUnknownSourcesPermission] 由界面引导授权。
     */
    fun launchApkInstaller(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            return InstallLaunchResult.Failed("安装包文件不存在，请重新下载")
        }
        if (!canRequestPackageInstalls(context)) {
            return InstallLaunchResult.NeedsUnknownSourcesPermission
        }
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        } catch (e: Exception) {
            AppLog.e(TAG, "调起系统安装器失败", e)
            InstallLaunchResult.Failed("无法调起系统安装器：${e.message ?: e::class.simpleName}")
        }
    }

    /**
     * 启动时清理过期缓存 APK 与陈旧断点临时文件，避免缓存目录持续增长。
     * 保留仍高于当前版本的近期安装包，以免用户刚下载尚未完成安装即被清理。
     */
    fun cleanupStaleApks(context: Context, currentVersionName: String) {
        runCatching {
            val dir = File(context.cacheDir, APK_UPDATES_DIR_NAME)
            if (!dir.isDirectory) return@runCatching
            val now = System.currentTimeMillis()
            val versionChecker = UpdateChecker()
            dir.listFiles()?.forEach { file ->
                if (!file.isFile) return@forEach
                val ageMs = now - file.lastModified()
                when {
                    file.name.endsWith(".part") -> {
                        if (ageMs > STALE_PART_AGE_MS) file.delete()
                    }
                    file.name.endsWith(".apk") -> {
                        val info = inspectApk(context, file)
                        val isOutdated = info == null ||
                            info.versionName.isBlank() ||
                            !versionChecker.isNewerVersion(info.versionName, currentVersionName)
                        if (isOutdated || ageMs > STALE_APK_AGE_MS) {
                            file.delete()
                        }
                    }
                    else -> {
                        if (ageMs > STALE_PART_AGE_MS) file.delete()
                    }
                }
            }
        }.onFailure { error ->
            AppLog.e(TAG, "清理旧版更新安装包失败", error)
        }
    }
}
