package com.wild0408.nanxinshiguang.core.storage

import okio.Path
import okio.Path.Companion.toPath

/**
 * 鸿蒙原生目录桥接：由 ArkTS `EntryAbility.onCreate` 注入 `context.filesDir / cacheDir`。
 */
object OhosStorageBridge {
    var filesDirPath: String? = null
    var cacheDirPath: String? = null
}

actual fun defaultPlatformDataDir(): Path =
    (OhosStorageBridge.filesDirPath?.takeIf { it.isNotBlank() } ?: "/data/storage/el2/base/haps/entry/files")
        .toPath() / "nanxin_kmp"

actual fun defaultPlatformCacheDir(): Path =
    (OhosStorageBridge.cacheDirPath?.takeIf { it.isNotBlank() } ?: "/data/storage/el2/base/haps/entry/cache")
        .toPath() / "nanxin_kmp"
