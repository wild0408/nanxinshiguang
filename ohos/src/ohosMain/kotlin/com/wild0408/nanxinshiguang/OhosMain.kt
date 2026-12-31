package com.wild0408.nanxinshiguang

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.wild0408.nanxinshiguang.app.MultiplatformHostInfo
import com.wild0408.nanxinshiguang.app.NanxinMultiplatformRoot
import com.wild0408.nanxinshiguang.core.common.AppLog
import com.wild0408.nanxinshiguang.core.platform.OhosCryptoBridge
import com.wild0408.nanxinshiguang.core.storage.OhosStorageBridge
import com.wild0408.nanxinshiguang.core.ui.platform.OhosNativeUiBridge
import com.wild0408.nanxinshiguang.core.ui.platform.OhosPlatformUiHost

/**
 * 鸿蒙原生（ohosArm64）宿主注册表与 ArkTS/N-API 初始化入口。
 *
 * 推荐启动顺序（`ohosApp/entry/src/main/ets/entryability/EntryAbility.ets` → N-API）：
 * 1. [initPlatform]：初始化 AppLog，并将 `abilityContext.filesDir / cacheDir` 注入 [OhosStorageBridge]；
 * 2. [installNativeBridge]：注册 ArkTS `OhosPlatformBridge` 的 UI 能力回调；
 * 3. 按需安装 [OhosCryptoBridge] / `OhosSecurityBridge` 的加密委托；
 * 4. 由 `XComponent` 挂载 [NanxinOhosRoot] 渲染共享 Compose 界面。
 *
 * 注意：Kotlin/Native `sharedLib` 不会自动导出本对象的 Kotlin 方法为 C/NAPI 符号；
 * 接入 N-API 时需在 `ohos/` 额外提供 `@CName` 顶层包装函数调用上述入口，再供 ArkTS 侧注册回调。
 */
object OhosHostRegistry {
    /** 由 ArkTS/N-API 注入的 UI 能力桥接实现，未注入时共享层回落到安全空实现。 */
    var nativeBridge: OhosNativeUiBridge? = null

    /** 兼容既有调用：仅初始化日志开关。 */
    fun initPlatform(debugEnabled: Boolean = false) {
        initPlatform(
            debugEnabled = debugEnabled,
            filesDirPath = null,
            cacheDirPath = null,
        )
    }

    /**
     * 完整平台初始化入口：由 ArkTS `EntryAbility.onCreate` 通过 N-API 调用，
     * 注入 `context.filesDir` 与 `context.cacheDir` 供 Okio 存储解析使用。
     *
     * 为 null/空白的路径不会覆盖已安装目录；未注入时 [OhosStorageBridge] 使用鸿蒙沙箱默认路径。
     */
    fun initPlatform(
        debugEnabled: Boolean,
        filesDirPath: String?,
        cacheDirPath: String?,
    ) {
        installStoragePaths(filesDirPath, cacheDirPath)
        AppLog.install(debugEnabled = debugEnabled) { level, tag, message, throwable ->
            val text = if (throwable != null) {
                "$message (${throwable::class.simpleName}: ${throwable.message})"
            } else {
                message
            }
            com.wild0408.nanxinshiguang.core.ui.platform.OhosNativeBridge.hilog(level.ordinal, tag, text)
            println("[$level][$tag] $text")
        }
    }

    /** 写入 / 更新 ArkTS 侧 `abilityContext` 提供的应用私有目录。 */
    fun installStoragePaths(filesDirPath: String?, cacheDirPath: String?) {
        filesDirPath?.takeIf { it.isNotBlank() }?.let { OhosStorageBridge.filesDirPath = it }
        cacheDirPath?.takeIf { it.isNotBlank() }?.let { OhosStorageBridge.cacheDirPath = it }
    }

    /** 安装 ArkTS 侧 `OhosPlatformBridge` 的 N-API 回调实现；传入 null 可卸载。 */
    fun installNativeBridge(bridge: OhosNativeUiBridge?) {
        nativeBridge = bridge
    }

    /**
     * 安装 AES-128-CBC 桥接（由 ArkTS HUKS / OpenSSL N-API 层提供），
     * 对应 [OhosCryptoBridge] 的两个委托点。
     */
    fun installCbcCryptoBridge(
        encrypt: (key: ByteArray, iv: ByteArray, plaintext: ByteArray) -> ByteArray,
        decrypt: (key: ByteArray, iv: ByteArray, ciphertext: ByteArray) -> ByteArray,
    ) {
        OhosCryptoBridge.encryptDelegate = encrypt
        OhosCryptoBridge.decryptDelegate = decrypt
    }
}

@Composable
fun NanxinOhosRoot() {
    val platformHost = remember {
        OhosPlatformUiHost(bridgeProvider = { OhosHostRegistry.nativeBridge })
    }
    NanxinMultiplatformRoot(
        platformHost = platformHost,
        hostInfo = MultiplatformHostInfo(
            platformLabel = "HarmonyOS NEXT · Compose Multiplatform",
        ),
    )
}
