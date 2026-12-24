package com.wild0408.nanxinshiguang

import androidx.compose.ui.window.ComposeArkUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.initMainHandler
import kotlin.experimental.ExperimentalNativeApi
import platform.ArkTS.ArkTS_Napi_NativeModule.napi_env
import platform.ArkTS.ArkTS_Napi_NativeModule.napi_value

/**
 * HarmonyOS NEXT 端 Compose 根入口：由 libentry.so 的 NAPI 注册并调用，
 * 返回 ArkUI 可挂载的控制器，内部渲染与 Android/iOS/Desktop 完全一致的共享 UI 根。
 */
@OptIn(ExperimentalNativeApi::class, ExperimentalForeignApi::class)
@CName("MainArkUIViewController")
fun MainArkUIViewController(env: napi_env): napi_value {
    initMainHandler(env)
    OhosHostRegistry.initPlatform(debugEnabled = true)
    return ComposeArkUIViewController(env) {
        NanxinOhosRoot()
    }
}
