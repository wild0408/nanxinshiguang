package com.wild0408.nanxinshiguang.core.storage

import okio.Path
import okio.Path.Companion.toPath

actual fun defaultPlatformDataDir(): Path {
    val osName = System.getProperty("os.name").orEmpty().lowercase()
    val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() }
    val userHome = System.getProperty("user.home").orEmpty().ifBlank { "." }
    val base = when {
        osName.contains("win") && appData != null -> appData.toPath() / "NanxinShiguang"
        osName.contains("mac") -> userHome.toPath() / "Library" / "Application Support" / "NanxinShiguang"
        else -> userHome.toPath() / ".nanxinshiguang"
    }
    return base / "data"
}

actual fun defaultPlatformCacheDir(): Path {
    val osName = System.getProperty("os.name").orEmpty().lowercase()
    val localAppData = System.getenv("LOCALAPPDATA")?.takeIf { it.isNotBlank() }
    val userHome = System.getProperty("user.home").orEmpty().ifBlank { "." }
    return when {
        osName.contains("win") && localAppData != null -> localAppData.toPath() / "NanxinShiguang" / "cache"
        osName.contains("mac") -> userHome.toPath() / "Library" / "Caches" / "NanxinShiguang"
        else -> userHome.toPath() / ".cache" / "nanxinshiguang"
    }
}
