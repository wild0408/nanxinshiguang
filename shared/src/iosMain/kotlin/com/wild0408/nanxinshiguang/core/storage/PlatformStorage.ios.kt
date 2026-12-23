package com.wild0408.nanxinshiguang.core.storage

import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

actual fun defaultPlatformDataDir(): Path {
    val dirs = NSSearchPathForDirectoriesInDomains(
        directory = NSApplicationSupportDirectory,
        domainMask = NSUserDomainMask,
        expandTilde = true,
    )
    val root = (dirs.firstOrNull() as? String)?.takeIf { it.isNotBlank() } ?: "."
    return root.toPath() / "NanxinShiguang" / "data"
}

actual fun defaultPlatformCacheDir(): Path {
    val dirs = NSSearchPathForDirectoriesInDomains(
        directory = NSCachesDirectory,
        domainMask = NSUserDomainMask,
        expandTilde = true,
    )
    val root = (dirs.firstOrNull() as? String)?.takeIf { it.isNotBlank() } ?: "."
    return root.toPath() / "NanxinShiguang"
}
