package com.wild0408.nanxinshiguang.core.storage

import okio.Path

/**
 * 跨平台应用私有数据目录与缓存目录解析：
 * - JVM / Desktop：`%APPDATA%/NanxinShiguang`（Windows）或 `~/.nanxinshiguang`（macOS / Linux）；
 * - iOS：`Application Support/NanxinShiguang` 与 `Caches/NanxinShiguang`；
 * - HarmonyOS：由 ArkTS 侧 `abilityContext.filesDir / cacheDir` 注入；
 * - Android 宿主（`:app`）继续通过 Koin `@Named("FilesDir")` 注入 `context.filesDir`，保证老用户数据路径 100% 不变。
 */
expect fun defaultPlatformDataDir(): Path

expect fun defaultPlatformCacheDir(): Path
